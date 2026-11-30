package com.santhoshveer.buzzit.data

import com.santhoshveer.buzzit.model.BuzzNotificationItem
import com.santhoshveer.buzzit.model.GadgetbridgeIntentMode
import com.santhoshveer.buzzit.model.LabAppSettings
import com.santhoshveer.buzzit.model.ScheduleType
import com.santhoshveer.buzzit.model.VibrationIntensity
import com.santhoshveer.buzzit.util.InputValidator
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

data class ParsedBuzzBackup(
    val items: List<BuzzNotificationItem>,
    val settings: LabAppSettings?,
    val exportedAt: Long
)

object BackupManager {
    const val MAX_BACKUP_BYTES = 2 * 1024 * 1024
    private const val MAX_ITEMS_IMPORT = 3_000
    private const val APP_IDENTIFIER = "buzzit"
    private const val FORMAT_VERSION_V1 = 1
    private const val FORMAT_VERSION_V2 = 2
    private const val FORMAT_VERSION_V3 = 3

    fun createBackupJson(
        items: List<BuzzNotificationItem>,
        settings: LabAppSettings
    ): String {
        val now = System.currentTimeMillis()
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("title", item.title)
                put("description", item.description)
                put("reminderEnabled", item.reminderEnabled)
                put("scheduleType", item.scheduleType.key)
                put("reminderHour", item.reminderHour.coerceIn(0, 23))
                put("reminderMinute", item.reminderMinute.coerceIn(0, 59))
                if (item.reminderDateMillis != null) put("reminderDateMillis", item.reminderDateMillis)
                else put("reminderDateMillis", JSONObject.NULL)
                put("reminderDaysMask", item.reminderDaysMask and BuzzNotificationItem.ALL_DAYS_MASK)
                put("vibrationEnabled", item.vibrationEnabled)
                put("vibrationIntensity", item.vibrationIntensity.key)
                put("createdAt", item.createdAt)
                put("updatedAt", item.updatedAt)
            }
            array.put(obj)
        }

        val cleanSettings = sanitizeSettings(settings)
        val settingsObj = JSONObject().apply {
            put("watchName", cleanSettings.watchName)
            put("phoneMirrorEnabled", cleanSettings.phoneMirrorEnabled)
            put("intentMode", cleanSettings.intentMode.key)
            put("testTitle", cleanSettings.testTitle)
            put("testMessage", cleanSettings.testMessage)
            put("testVibrationEnabled", cleanSettings.testVibrationEnabled)
            put("testVibrationIntensity", cleanSettings.testVibrationIntensity.key)
        }

        val payload = JSONObject().apply {
            put("notifications", array)
            put("settings", settingsObj)
        }
        val digestHex = sha256Hex(canonicalizeV3(items, cleanSettings))
        val envelope = JSONObject().apply {
            put("app", APP_IDENTIFIER)
            put("formatVersion", FORMAT_VERSION_V3)
            put("exportedAt", now)
            put("sha256", digestHex)
            put("payload", payload)
        }
        return envelope.toString(2)
    }

    fun parseAndVerifyBackup(rawJson: String): Result<ParsedBuzzBackup> {
        if (rawJson.isBlank()) {
            return Result.failure(IllegalArgumentException("The selected backup file is empty."))
        }
        val rawBytes = rawJson.toByteArray(StandardCharsets.UTF_8)
        if (rawBytes.size > MAX_BACKUP_BYTES) {
            return Result.failure(IllegalArgumentException("Backup file exceeds the 2 MB safety limit."))
        }
        return runCatching {
            val root = JSONObject(rawJson)
            if (root.optString("app", "") != APP_IDENTIFIER) {
                throw IllegalArgumentException("This file is not a valid buzzit backup.")
            }
            val version = root.optInt("formatVersion", -1)
            if (version != FORMAT_VERSION_V1 && version != FORMAT_VERSION_V2 && version != FORMAT_VERSION_V3) {
                throw IllegalArgumentException("Unsupported backup version ($version).")
            }
            val expectedHash = root.optString("sha256", "").trim().lowercase()
            if (expectedHash.length != 64 || !expectedHash.all { it in '0'..'9' || it in 'a'..'f' }) {
                throw IllegalArgumentException("Backup integrity signature is missing or invalid.")
            }
            val payload = root.optJSONObject("payload")
                ?: throw IllegalArgumentException("Backup file is missing notification data.")
            val arr = payload.optJSONArray("notifications")
                ?: throw IllegalArgumentException("Backup file is missing notification list.")
            if (arr.length() > MAX_ITEMS_IMPORT) {
                throw IllegalArgumentException("Backup contains too many entries to import safely.")
            }

            val parsed = ArrayList<BuzzNotificationItem>(arr.length())
            val now = System.currentTimeMillis()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val cleanTitle = InputValidator.sanitizeSingleLine(
                    obj.optString("title", ""),
                    InputValidator.MAX_TITLE_LENGTH
                )
                if (cleanTitle.isEmpty()) continue
                val cleanDesc = InputValidator.sanitizeMultiLine(
                    obj.optString("description", ""),
                    InputValidator.MAX_DESCRIPTION_LENGTH
                )
                val dateMillis = if (obj.isNull("reminderDateMillis")) null
                else obj.optLong("reminderDateMillis", 0L).takeIf { it > 0L }

                parsed.add(
                    BuzzNotificationItem(
                        id = 0L,
                        title = cleanTitle,
                        description = cleanDesc,
                        reminderEnabled = obj.optBoolean("reminderEnabled", true),
                        scheduleType = ScheduleType.fromKey(obj.optString("scheduleType", ScheduleType.DAILY.key)),
                        reminderHour = obj.optInt("reminderHour", 9).coerceIn(0, 23),
                        reminderMinute = obj.optInt("reminderMinute", 0).coerceIn(0, 59),
                        reminderDateMillis = dateMillis,
                        reminderDaysMask = obj.optInt("reminderDaysMask", BuzzNotificationItem.ALL_DAYS_MASK) and BuzzNotificationItem.ALL_DAYS_MASK,
                        vibrationEnabled = obj.optBoolean("vibrationEnabled", false),
                        vibrationIntensity = VibrationIntensity.fromKey(obj.optString("vibrationIntensity", VibrationIntensity.MEDIUM.key)),
                        createdAt = obj.optLong("createdAt", now).coerceAtLeast(1L),
                        updatedAt = obj.optLong("updatedAt", now).coerceAtLeast(1L)
                    )
                )
            }

            val restoredSettings: LabAppSettings? = if (version >= FORMAT_VERSION_V2) {
                val sObj = payload.optJSONObject("settings")
                    ?: throw IllegalArgumentException("Backup file is missing lab settings.")
                sanitizeSettings(
                    LabAppSettings(
                        watchName = sObj.optString("watchName", LabAppSettings.DEFAULT_WATCH_NAME),
                        bridgeLinked = false,
                        phoneMirrorEnabled = if (version >= FORMAT_VERSION_V3) sObj.optBoolean("phoneMirrorEnabled", false) else false,
                        intentMode = GadgetbridgeIntentMode.fromKey(sObj.optString("intentMode", GadgetbridgeIntentMode.CUSTOM_INTENT.key)),
                        testTitle = sObj.optString("testTitle", LabAppSettings.DEFAULT_TEST_TITLE),
                        testMessage = sObj.optString("testMessage", LabAppSettings.DEFAULT_TEST_MESSAGE),
                        testVibrationEnabled = sObj.optBoolean("testVibrationEnabled", true),
                        testVibrationIntensity = VibrationIntensity.fromKey(
                            sObj.optString("testVibrationIntensity", VibrationIntensity.MEDIUM.key)
                        )
                    )
                )
            } else {
                null
            }

            val actualHash = when {
                version == FORMAT_VERSION_V3 && restoredSettings != null -> sha256Hex(canonicalizeV3(parsed, restoredSettings))
                version == FORMAT_VERSION_V2 && restoredSettings != null -> sha256Hex(canonicalizeV2(parsed, restoredSettings))
                else -> sha256Hex(canonicalizeV1(parsed))
            }

            if (!MessageDigest.isEqual(
                    expectedHash.toByteArray(StandardCharsets.UTF_8),
                    actualHash.toByteArray(StandardCharsets.UTF_8)
                )
            ) {
                throw IllegalArgumentException("Backup check failed. File may have been modified or damaged.")
            }

            ParsedBuzzBackup(
                items = parsed,
                settings = restoredSettings,
                exportedAt = root.optLong("exportedAt", now)
            )
        }
    }

    private fun sanitizeSettings(raw: LabAppSettings): LabAppSettings = raw.copy(
        watchName = InputValidator.sanitizeSingleLine(raw.watchName, InputValidator.MAX_WATCH_NAME_LENGTH)
            .ifEmpty { LabAppSettings.DEFAULT_WATCH_NAME },
        testTitle = InputValidator.sanitizeSingleLine(raw.testTitle, InputValidator.MAX_TITLE_LENGTH)
            .ifEmpty { LabAppSettings.DEFAULT_TEST_TITLE },
        testMessage = InputValidator.sanitizeMultiLine(raw.testMessage, InputValidator.MAX_DESCRIPTION_LENGTH)
            .ifEmpty { LabAppSettings.DEFAULT_TEST_MESSAGE }
    )

    private fun canonicalizeV1(items: List<BuzzNotificationItem>): String {
        val sb = StringBuilder(items.size * 96)
        sb.append("buzzit|v1|count=").append(items.size).append('|')
        appendItems(sb, items)
        return sb.toString()
    }

    private fun canonicalizeV2(items: List<BuzzNotificationItem>, settings: LabAppSettings): String {
        val sb = StringBuilder(items.size * 96 + 160)
        sb.append("buzzit|v2|settings=")
            .append(settings.watchName).append('\u001F')
            .append(settings.intentMode.key).append('\u001F')
            .append(settings.testTitle).append('\u001F')
            .append(settings.testMessage).append('\u001F')
            .append(if (settings.testVibrationEnabled) '1' else '0').append('\u001F')
            .append(settings.testVibrationIntensity.key).append('|')
            .append("count=").append(items.size).append('|')
        appendItems(sb, items)
        return sb.toString()
    }

    private fun canonicalizeV3(items: List<BuzzNotificationItem>, settings: LabAppSettings): String {
        val sb = StringBuilder(items.size * 96 + 180)
        sb.append("buzzit|v3|settings=")
            .append(settings.watchName).append('\u001F')
            .append(if (settings.phoneMirrorEnabled) '1' else '0').append('\u001F')
            .append(settings.intentMode.key).append('\u001F')
            .append(settings.testTitle).append('\u001F')
            .append(settings.testMessage).append('\u001F')
            .append(if (settings.testVibrationEnabled) '1' else '0').append('\u001F')
            .append(settings.testVibrationIntensity.key).append('|')
            .append("count=").append(items.size).append('|')
        appendItems(sb, items)
        return sb.toString()
    }

    private fun appendItems(sb: StringBuilder, items: List<BuzzNotificationItem>) {
        for (item in items) {
            sb.append(item.title).append('\u001F')
                .append(item.description).append('\u001F')
                .append(if (item.reminderEnabled) '1' else '0').append('\u001F')
                .append(item.scheduleType.key).append('\u001F')
                .append(item.reminderHour).append('\u001F')
                .append(item.reminderMinute).append('\u001F')
                .append(item.reminderDateMillis ?: -1L).append('\u001F')
                .append(item.reminderDaysMask and BuzzNotificationItem.ALL_DAYS_MASK).append('\u001F')
                .append(if (item.vibrationEnabled) '1' else '0').append('\u001F')
                .append(item.vibrationIntensity.key).append('\u001F')
                .append(item.createdAt).append('\u001F')
                .append(item.updatedAt).append('\u001E')
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(StandardCharsets.UTF_8))
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) hex.append(String.format("%02x", b))
        return hex.toString()
    }
}
