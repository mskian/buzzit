package com.santhoshveer.buzzit.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.santhoshveer.buzzit.model.BuzzNotificationItem
import com.santhoshveer.buzzit.model.DeliveryStats
import com.santhoshveer.buzzit.model.GadgetbridgeIntentMode
import com.santhoshveer.buzzit.model.LabAppSettings
import com.santhoshveer.buzzit.model.ScheduleType
import com.santhoshveer.buzzit.model.VibrationIntensity
import com.santhoshveer.buzzit.util.InputValidator

class BuzzDatabase private constructor(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION
) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
        db.enableWriteAheadLogging()
        runCatching {
            db.rawQuery("PRAGMA secure_delete = ON", null).use { it.moveToFirst() }
            db.rawQuery("PRAGMA synchronous = NORMAL", null).use { it.moveToFirst() }
            db.rawQuery("PRAGMA temp_store = MEMORY", null).use { it.moveToFirst() }
            db.rawQuery("PRAGMA cache_size = -2000", null).use { it.moveToFirst() }
            db.rawQuery("PRAGMA busy_timeout = 3000", null).use { it.moveToFirst() }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_BUZZES (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TITLE TEXT NOT NULL CHECK(length($COL_TITLE) > 0 AND length($COL_TITLE) <= ${InputValidator.MAX_TITLE_LENGTH}),
                $COL_DESCRIPTION TEXT NOT NULL DEFAULT '' CHECK(length($COL_DESCRIPTION) <= ${InputValidator.MAX_DESCRIPTION_LENGTH}),
                $COL_REMINDER_ENABLED INTEGER NOT NULL DEFAULT 1 CHECK($COL_REMINDER_ENABLED IN (0, 1)),
                $COL_SCHEDULE_TYPE TEXT NOT NULL DEFAULT 'daily' CHECK($COL_SCHEDULE_TYPE IN ('daily', 'days', 'date')),
                $COL_HOUR INTEGER NOT NULL DEFAULT 9 CHECK($COL_HOUR BETWEEN 0 AND 23),
                $COL_MINUTE INTEGER NOT NULL DEFAULT 0 CHECK($COL_MINUTE BETWEEN 0 AND 59),
                $COL_DATE_MILLIS INTEGER,
                $COL_DAYS_MASK INTEGER NOT NULL DEFAULT ${BuzzNotificationItem.ALL_DAYS_MASK} CHECK($COL_DAYS_MASK BETWEEN 0 AND 127),
                $COL_VIBRATION_ENABLED INTEGER NOT NULL DEFAULT 0 CHECK($COL_VIBRATION_ENABLED IN (0, 1)),
                $COL_VIBRATION_INTENSITY TEXT NOT NULL DEFAULT 'medium' CHECK($COL_VIBRATION_INTENSITY IN ('medium', 'strong')),
                $COL_CREATED_AT INTEGER NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL,
                $COL_LAST_TRIGGERED_AT INTEGER NOT NULL DEFAULT 0 CHECK($COL_LAST_TRIGGERED_AT >= 0)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_buzzes_updated ON $TABLE_BUZZES ($COL_UPDATED_AT DESC, $COL_ID DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_buzzes_enabled ON $TABLE_BUZZES ($COL_REMINDER_ENABLED)")
        createDeliveryStatsTable(db)
        createAppSettingsTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            runCatching {
                db.execSQL("ALTER TABLE $TABLE_BUZZES ADD COLUMN $COL_LAST_TRIGGERED_AT INTEGER NOT NULL DEFAULT 0")
            }
            createDeliveryStatsTable(db)
        }
        if (oldVersion < 3) {
            createAppSettingsTable(db)
        }
        if (oldVersion < 4) {
            runCatching {
                db.execSQL("ALTER TABLE $TABLE_SETTINGS ADD COLUMN $COL_PHONE_MIRROR INTEGER NOT NULL DEFAULT 0")
            }
            runCatching {
                db.execSQL("ALTER TABLE $TABLE_SETTINGS ADD COLUMN $COL_WATCH_CONNECTED INTEGER NOT NULL DEFAULT 1")
            }
        }
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_buzzes_updated ON $TABLE_BUZZES ($COL_UPDATED_AT DESC, $COL_ID DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_buzzes_enabled ON $TABLE_BUZZES ($COL_REMINDER_ENABLED)")
    }

    private fun createDeliveryStatsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_STATS (
                $COL_STATS_ID INTEGER PRIMARY KEY CHECK($COL_STATS_ID = 1),
                $COL_TOTAL_SENT INTEGER NOT NULL DEFAULT 0 CHECK($COL_TOTAL_SENT >= 0),
                $COL_WATCH_SENT INTEGER NOT NULL DEFAULT 0 CHECK($COL_WATCH_SENT >= 0),
                $COL_PHONE_SENT INTEGER NOT NULL DEFAULT 0 CHECK($COL_PHONE_SENT >= 0),
                $COL_LAST_SENT_AT INTEGER NOT NULL DEFAULT 0 CHECK($COL_LAST_SENT_AT >= 0)
            )
            """.trimIndent()
        )
        db.execSQL(
            "INSERT OR IGNORE INTO $TABLE_STATS ($COL_STATS_ID, $COL_TOTAL_SENT, $COL_WATCH_SENT, $COL_PHONE_SENT, $COL_LAST_SENT_AT) VALUES (1, 0, 0, 0, 0)"
        )
    }

    private fun createAppSettingsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_SETTINGS (
                $COL_SETTINGS_ID INTEGER PRIMARY KEY CHECK($COL_SETTINGS_ID = 1),
                $COL_WATCH_NAME TEXT NOT NULL CHECK(length($COL_WATCH_NAME) > 0 AND length($COL_WATCH_NAME) <= ${InputValidator.MAX_WATCH_NAME_LENGTH}),
                $COL_BRIDGE_LINKED INTEGER NOT NULL DEFAULT 0 CHECK($COL_BRIDGE_LINKED IN (0, 1)),
                $COL_INTENT_MODE TEXT NOT NULL DEFAULT 'custom' CHECK($COL_INTENT_MODE IN ('custom', 'pebblekit', 'both')),
                $COL_TEST_TITLE TEXT NOT NULL CHECK(length($COL_TEST_TITLE) > 0 AND length($COL_TEST_TITLE) <= ${InputValidator.MAX_TITLE_LENGTH}),
                $COL_TEST_MESSAGE TEXT NOT NULL CHECK(length($COL_TEST_MESSAGE) > 0 AND length($COL_TEST_MESSAGE) <= ${InputValidator.MAX_DESCRIPTION_LENGTH}),
                $COL_TEST_VIB_ENABLED INTEGER NOT NULL DEFAULT 1 CHECK($COL_TEST_VIB_ENABLED IN (0, 1)),
                $COL_TEST_VIB_INTENSITY TEXT NOT NULL DEFAULT 'medium' CHECK($COL_TEST_VIB_INTENSITY IN ('medium', 'strong')),
                $COL_SETTINGS_UPDATED_AT INTEGER NOT NULL DEFAULT 0 CHECK($COL_SETTINGS_UPDATED_AT >= 0),
                $COL_PHONE_MIRROR INTEGER NOT NULL DEFAULT 0 CHECK($COL_PHONE_MIRROR IN (0, 1)),
                $COL_WATCH_CONNECTED INTEGER NOT NULL DEFAULT 1 CHECK($COL_WATCH_CONNECTED IN (0, 1))
            )
            """.trimIndent()
        )
        val cv = defaultSettingsValues(0L)
        db.insertWithOnConflict(TABLE_SETTINGS, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
    }

    private fun defaultSettingsValues(now: Long): ContentValues = ContentValues(11).apply {
        put(COL_SETTINGS_ID, 1)
        put(COL_WATCH_NAME, LabAppSettings.DEFAULT_WATCH_NAME)
        put(COL_BRIDGE_LINKED, 0)
        put(COL_INTENT_MODE, GadgetbridgeIntentMode.CUSTOM_INTENT.key)
        put(COL_TEST_TITLE, LabAppSettings.DEFAULT_TEST_TITLE)
        put(COL_TEST_MESSAGE, LabAppSettings.DEFAULT_TEST_MESSAGE)
        put(COL_TEST_VIB_ENABLED, 1)
        put(COL_TEST_VIB_INTENSITY, VibrationIntensity.MEDIUM.key)
        put(COL_SETTINGS_UPDATED_AT, now.coerceAtLeast(0L))
        put(COL_PHONE_MIRROR, 0)
        put(COL_WATCH_CONNECTED, 1)
    }

    private fun sanitizeSettingsForStorage(settings: LabAppSettings, now: Long): ContentValues {
        val safeWatchName = InputValidator.sanitizeSingleLine(
            settings.watchName,
            InputValidator.MAX_WATCH_NAME_LENGTH
        ).ifEmpty { LabAppSettings.DEFAULT_WATCH_NAME }
        val safeTestTitle = InputValidator.sanitizeSingleLine(
            settings.testTitle,
            InputValidator.MAX_TITLE_LENGTH
        ).ifEmpty { LabAppSettings.DEFAULT_TEST_TITLE }
        val safeTestMessage = InputValidator.sanitizeMultiLine(
            settings.testMessage,
            InputValidator.MAX_DESCRIPTION_LENGTH
        ).ifEmpty { LabAppSettings.DEFAULT_TEST_MESSAGE }

        return ContentValues(10).apply {
            put(COL_WATCH_NAME, safeWatchName)
            put(COL_BRIDGE_LINKED, if (settings.bridgeLinked) 1 else 0)
            put(COL_INTENT_MODE, settings.intentMode.key)
            put(COL_TEST_TITLE, safeTestTitle)
            put(COL_TEST_MESSAGE, safeTestMessage)
            put(COL_TEST_VIB_ENABLED, if (settings.testVibrationEnabled) 1 else 0)
            put(COL_TEST_VIB_INTENSITY, settings.testVibrationIntensity.key)
            put(COL_SETTINGS_UPDATED_AT, now.coerceAtLeast(0L))
            put(COL_PHONE_MIRROR, if (settings.phoneMirrorEnabled) 1 else 0)
            put(COL_WATCH_CONNECTED, if (settings.watchConnected) 1 else 0)
        }
    }

    fun getAppSettings(): LabAppSettings = runCatching {
        readableDatabase.query(
            TABLE_SETTINGS,
            SETTINGS_COLUMNS,
            "$COL_SETTINGS_ID = ?",
            arrayOf("1"),
            null, null, null, "1"
        ).use { c ->
            if (c.moveToFirst()) {
                val safeWatch = InputValidator.sanitizeSingleLine(c.getString(0).orEmpty(), InputValidator.MAX_WATCH_NAME_LENGTH)
                    .ifEmpty { LabAppSettings.DEFAULT_WATCH_NAME }
                val safeTitle = InputValidator.sanitizeSingleLine(c.getString(3).orEmpty(), InputValidator.MAX_TITLE_LENGTH)
                    .ifEmpty { LabAppSettings.DEFAULT_TEST_TITLE }
                val safeMsg = InputValidator.sanitizeMultiLine(c.getString(4).orEmpty(), InputValidator.MAX_DESCRIPTION_LENGTH)
                    .ifEmpty { LabAppSettings.DEFAULT_TEST_MESSAGE }

                LabAppSettings(
                    watchName = safeWatch,
                    bridgeLinked = c.getInt(1) == 1,
                    intentMode = GadgetbridgeIntentMode.fromKey(c.getString(2)),
                    testTitle = safeTitle,
                    testMessage = safeMsg,
                    testVibrationEnabled = c.getInt(5) == 1,
                    testVibrationIntensity = VibrationIntensity.fromKey(c.getString(6)),
                    updatedAt = c.getLong(7).coerceAtLeast(0L),
                    phoneMirrorEnabled = c.getInt(8) == 1,
                    watchConnected = c.getInt(9) == 1
                )
            } else {
                LabAppSettings()
            }
        }
    }.getOrDefault(LabAppSettings())

    fun saveAppSettings(settings: LabAppSettings): LabAppSettings {
        val now = System.currentTimeMillis()
        runCatching {
            val db = writableDatabase
            db.beginTransaction()
            try {
                createAppSettingsTable(db)
                db.update(
                    TABLE_SETTINGS,
                    sanitizeSettingsForStorage(settings, now),
                    "$COL_SETTINGS_ID = ?",
                    arrayOf("1")
                )
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        return getAppSettings()
    }

    fun seedSettingsIfDefault(
        legacyWatchName: String?,
        legacyLinked: Boolean,
        legacyIntentKey: String?
    ) {
        runCatching {
            val current = getAppSettings()
            if (current.updatedAt > 0L) return
            val merged = current.copy(
                watchName = InputValidator.sanitizeSingleLine(
                    legacyWatchName.orEmpty(),
                    InputValidator.MAX_WATCH_NAME_LENGTH
                ).ifEmpty { LabAppSettings.DEFAULT_WATCH_NAME },
                bridgeLinked = legacyLinked,
                intentMode = GadgetbridgeIntentMode.fromKey(legacyIntentKey)
            )
            saveAppSettings(merged)
        }
    }

    private fun readItem(cursor: Cursor): BuzzNotificationItem {
        val dateIdx = cursor.getColumnIndexOrThrow(COL_DATE_MILLIS)
        val dateVal = if (cursor.isNull(dateIdx)) null else cursor.getLong(dateIdx)
        val trigIdx = cursor.getColumnIndex(COL_LAST_TRIGGERED_AT)
        val lastTrig = if (trigIdx >= 0 && !cursor.isNull(trigIdx)) cursor.getLong(trigIdx).coerceAtLeast(0L) else 0L
        return BuzzNotificationItem(
            id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
            title = cursor.getString(cursor.getColumnIndexOrThrow(COL_TITLE)),
            description = cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
            reminderEnabled = cursor.getInt(cursor.getColumnIndexOrThrow(COL_REMINDER_ENABLED)) == 1,
            scheduleType = ScheduleType.fromKey(cursor.getString(cursor.getColumnIndexOrThrow(COL_SCHEDULE_TYPE))),
            reminderHour = cursor.getInt(cursor.getColumnIndexOrThrow(COL_HOUR)).coerceIn(0, 23),
            reminderMinute = cursor.getInt(cursor.getColumnIndexOrThrow(COL_MINUTE)).coerceIn(0, 59),
            reminderDateMillis = dateVal,
            reminderDaysMask = cursor.getInt(cursor.getColumnIndexOrThrow(COL_DAYS_MASK)) and BuzzNotificationItem.ALL_DAYS_MASK,
            vibrationEnabled = cursor.getInt(cursor.getColumnIndexOrThrow(COL_VIBRATION_ENABLED)) == 1,
            vibrationIntensity = VibrationIntensity.fromKey(cursor.getString(cursor.getColumnIndexOrThrow(COL_VIBRATION_INTENSITY))),
            createdAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CREATED_AT)),
            updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_UPDATED_AT)),
            lastTriggeredAt = lastTrig
        )
    }

    private fun toContentValues(item: BuzzNotificationItem): ContentValues {
        val cleanTitle = InputValidator.sanitizeSingleLine(item.title, InputValidator.MAX_TITLE_LENGTH)
        require(cleanTitle.isNotEmpty()) { "Notification title cannot be empty." }
        val cleanDesc = InputValidator.sanitizeMultiLine(item.description, InputValidator.MAX_DESCRIPTION_LENGTH)
        return ContentValues(13).apply {
            put(COL_TITLE, cleanTitle)
            put(COL_DESCRIPTION, cleanDesc)
            put(COL_REMINDER_ENABLED, if (item.reminderEnabled) 1 else 0)
            put(COL_SCHEDULE_TYPE, item.scheduleType.key)
            put(COL_HOUR, item.reminderHour.coerceIn(0, 23))
            put(COL_MINUTE, item.reminderMinute.coerceIn(0, 59))
            if (item.reminderDateMillis != null && item.reminderDateMillis > 0L) {
                put(COL_DATE_MILLIS, item.reminderDateMillis)
            } else {
                putNull(COL_DATE_MILLIS)
            }
            put(COL_DAYS_MASK, item.reminderDaysMask and BuzzNotificationItem.ALL_DAYS_MASK)
            put(COL_VIBRATION_ENABLED, if (item.vibrationEnabled) 1 else 0)
            put(COL_VIBRATION_INTENSITY, item.vibrationIntensity.key)
            put(COL_CREATED_AT, item.createdAt.coerceAtLeast(0L))
            put(COL_UPDATED_AT, item.updatedAt.coerceAtLeast(0L))
            put(COL_LAST_TRIGGERED_AT, item.lastTriggeredAt.coerceAtLeast(0L))
        }
    }

    fun getDeliveryStats(): DeliveryStats = runCatching {
        readableDatabase.query(
            TABLE_STATS,
            STATS_COLUMNS,
            "$COL_STATS_ID = ?",
            arrayOf("1"),
            null, null, null, "1"
        ).use { c ->
            if (c.moveToFirst()) {
                DeliveryStats(
                    totalSent = c.getLong(0).coerceAtLeast(0L),
                    watchSent = c.getLong(1).coerceAtLeast(0L),
                    phoneSent = c.getLong(2).coerceAtLeast(0L),
                    lastSentAt = c.getLong(3).coerceAtLeast(0L)
                )
            } else {
                DeliveryStats()
            }
        }
    }.getOrDefault(DeliveryStats())

    fun seedDeliveryStatsIfEmpty(legacyTotalSent: Long, legacyLastSentAt: Long) {
        val safeTotal = legacyTotalSent.coerceIn(0L, MAX_STAT_COUNT)
        val safeTs = legacyLastSentAt.coerceAtLeast(0L)
        if (safeTotal <= 0L && safeTs <= 0L) return
        runCatching {
            val db = writableDatabase
            db.beginTransaction()
            try {
                createDeliveryStatsTable(db)
                val current = getDeliveryStats()
                if (current.totalSent == 0L) {
                    val cv = ContentValues(4).apply {
                        put(COL_TOTAL_SENT, safeTotal)
                        put(COL_WATCH_SENT, safeTotal)
                        put(COL_PHONE_SENT, 0L)
                        put(COL_LAST_SENT_AT, safeTs)
                    }
                    db.update(TABLE_STATS, cv, "$COL_STATS_ID = ?", arrayOf("1"))
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    fun recordDelivery(
        totalDelta: Int = 1,
        watchDelta: Int = 0,
        phoneDelta: Int = 0,
        timestampMillis: Long = System.currentTimeMillis()
    ): DeliveryStats {
        val safeTotalDelta = totalDelta.coerceIn(0, 10_000).toLong()
        val safeWatchDelta = watchDelta.coerceIn(0, 10_000).toLong()
        val safePhoneDelta = phoneDelta.coerceIn(0, 10_000).toLong()
        val safeTs = timestampMillis.coerceAtLeast(0L)
        if (safeTotalDelta == 0L && safeWatchDelta == 0L && safePhoneDelta == 0L) {
            return getDeliveryStats()
        }
        return runCatching {
            val db = writableDatabase
            db.beginTransaction()
            try {
                createDeliveryStatsTable(db)
                val current = getDeliveryStats()
                val nextTotal = (current.totalSent + safeTotalDelta).coerceAtMost(MAX_STAT_COUNT)
                val nextWatch = (current.watchSent + safeWatchDelta).coerceAtMost(MAX_STAT_COUNT)
                val nextPhone = (current.phoneSent + safePhoneDelta).coerceAtMost(MAX_STAT_COUNT)
                val nextLastTs = maxOf(current.lastSentAt, safeTs)
                val cv = ContentValues(4).apply {
                    put(COL_TOTAL_SENT, nextTotal)
                    put(COL_WATCH_SENT, nextWatch)
                    put(COL_PHONE_SENT, nextPhone)
                    put(COL_LAST_SENT_AT, nextLastTs)
                }
                db.update(TABLE_STATS, cv, "$COL_STATS_ID = ?", arrayOf("1"))
                db.setTransactionSuccessful()
                DeliveryStats(nextTotal, nextWatch, nextPhone, nextLastTs)
            } finally {
                db.endTransaction()
            }
        }.getOrElse { getDeliveryStats() }
    }

    fun countAll(): Int = runCatching {
        DatabaseUtils.queryNumEntries(readableDatabase, TABLE_BUZZES).toInt()
    }.getOrDefault(0)

    fun countEnabled(): Int = runCatching {
        DatabaseUtils.queryNumEntries(readableDatabase, TABLE_BUZZES, "$COL_REMINDER_ENABLED = ?", arrayOf("1")).toInt()
    }.getOrDefault(0)

    fun getPage(limit: Int, offset: Int): List<BuzzNotificationItem> = runCatching {
        val safeLimit = limit.coerceIn(1, 50)
        val safeOffset = offset.coerceAtLeast(0)
        val result = ArrayList<BuzzNotificationItem>(safeLimit)
        readableDatabase.query(
            TABLE_BUZZES, ALL_COLUMNS, null, null, null, null,
            "$COL_UPDATED_AT DESC, $COL_ID DESC", "$safeOffset,$safeLimit"
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(readItem(cursor))
        }
        result
    }.getOrDefault(emptyList())

    fun getAll(): List<BuzzNotificationItem> = runCatching {
        val result = mutableListOf<BuzzNotificationItem>()
        readableDatabase.query(
            TABLE_BUZZES, ALL_COLUMNS, null, null, null, null,
            "$COL_UPDATED_AT DESC, $COL_ID DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(readItem(cursor))
        }
        result
    }.getOrDefault(emptyList())

    fun getEnabledReminders(): List<BuzzNotificationItem> = runCatching {
        val result = mutableListOf<BuzzNotificationItem>()
        readableDatabase.query(
            TABLE_BUZZES, ALL_COLUMNS, "$COL_REMINDER_ENABLED = ?", arrayOf("1"),
            null, null, "$COL_ID ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(readItem(cursor))
        }
        result
    }.getOrDefault(emptyList())

    fun insert(item: BuzzNotificationItem): Long = writableDatabase.insertOrThrow(TABLE_BUZZES, null, toContentValues(item))

    fun update(item: BuzzNotificationItem): Int {
        require(item.id > 0L) { "Invalid item id" }
        return writableDatabase.update(TABLE_BUZZES, toContentValues(item), "$COL_ID = ?", arrayOf(item.id.toString()))
    }

    fun setReminderEnabled(id: Long, enabled: Boolean, updatedAt: Long): Int {
        val cv = ContentValues(3).apply {
            put(COL_REMINDER_ENABLED, if (enabled) 1 else 0)
            put(COL_UPDATED_AT, updatedAt.coerceAtLeast(0L))
            if (enabled) {
                put(COL_LAST_TRIGGERED_AT, 0L)
            }
        }
        return writableDatabase.update(TABLE_BUZZES, cv, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun markTriggered(id: Long, triggeredAt: Long): Int {
        val cv = ContentValues(1).apply {
            put(COL_LAST_TRIGGERED_AT, triggeredAt.coerceAtLeast(0L))
        }
        return writableDatabase.update(TABLE_BUZZES, cv, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun deleteById(id: Long): Int = writableDatabase.delete(TABLE_BUZZES, "$COL_ID = ?", arrayOf(id.toString()))

    fun restoreAtomically(
        items: List<BuzzNotificationItem>,
        restoredSettings: LabAppSettings?,
        keepCurrentLinkState: Boolean
    ) {
        val now = System.currentTimeMillis()
        val currentSettings = getAppSettings()
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_BUZZES, null, null)
            for (item in items) {
                db.insertOrThrow(TABLE_BUZZES, null, toContentValues(item))
            }
            if (restoredSettings != null) {
                createAppSettingsTable(db)
                val effective = restoredSettings.copy(
                    bridgeLinked = if (keepCurrentLinkState) currentSettings.bridgeLinked else false,
                    watchConnected = currentSettings.watchConnected
                )
                db.update(
                    TABLE_SETTINGS,
                    sanitizeSettingsForStorage(effective, now),
                    "$COL_SETTINGS_ID = ?",
                    arrayOf("1")
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clearAll() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_BUZZES, null, null)
            createDeliveryStatsTable(db)
            val resetStats = ContentValues(4).apply {
                put(COL_TOTAL_SENT, 0L)
                put(COL_WATCH_SENT, 0L)
                put(COL_PHONE_SENT, 0L)
                put(COL_LAST_SENT_AT, 0L)
            }
            db.update(TABLE_STATS, resetStats, "$COL_STATS_ID = ?", arrayOf("1"))

            createAppSettingsTable(db)
            val resetSettings = defaultSettingsValues(0L).apply { remove(COL_SETTINGS_ID) }
            db.update(TABLE_SETTINGS, resetSettings, "$COL_SETTINGS_ID = ?", arrayOf("1"))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: BuzzDatabase? = null

        fun getInstance(context: Context): BuzzDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: BuzzDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private const val DB_NAME = "buzzit.db"
        private const val DB_VERSION = 4
        private const val MAX_STAT_COUNT = 999_999_999_999L

        private const val TABLE_BUZZES = "buzz_notifications"
        private const val COL_ID = "id"
        private const val COL_TITLE = "title"
        private const val COL_DESCRIPTION = "description"
        private const val COL_REMINDER_ENABLED = "reminder_enabled"
        private const val COL_SCHEDULE_TYPE = "schedule_type"
        private const val COL_HOUR = "reminder_hour"
        private const val COL_MINUTE = "reminder_minute"
        private const val COL_DATE_MILLIS = "reminder_date_millis"
        private const val COL_DAYS_MASK = "reminder_days_mask"
        private const val COL_VIBRATION_ENABLED = "vibration_enabled"
        private const val COL_VIBRATION_INTENSITY = "vibration_intensity"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_UPDATED_AT = "updated_at"
        private const val COL_LAST_TRIGGERED_AT = "last_triggered_at"

        private const val TABLE_STATS = "delivery_stats"
        private const val COL_STATS_ID = "id"
        private const val COL_TOTAL_SENT = "total_sent"
        private const val COL_WATCH_SENT = "watch_sent"
        private const val COL_PHONE_SENT = "phone_sent"
        private const val COL_LAST_SENT_AT = "last_sent_at"

        private const val TABLE_SETTINGS = "app_settings"
        private const val COL_SETTINGS_ID = "id"
        private const val COL_WATCH_NAME = "watch_name"
        private const val COL_BRIDGE_LINKED = "bridge_linked"
        private const val COL_INTENT_MODE = "intent_mode"
        private const val COL_TEST_TITLE = "test_title"
        private const val COL_TEST_MESSAGE = "test_message"
        private const val COL_TEST_VIB_ENABLED = "test_vib_enabled"
        private const val COL_TEST_VIB_INTENSITY = "test_vib_intensity"
        private const val COL_SETTINGS_UPDATED_AT = "updated_at"
        private const val COL_PHONE_MIRROR = "phone_mirror_enabled"
        private const val COL_WATCH_CONNECTED = "watch_connected"

        private val ALL_COLUMNS = arrayOf(
            COL_ID, COL_TITLE, COL_DESCRIPTION, COL_REMINDER_ENABLED,
            COL_SCHEDULE_TYPE, COL_HOUR, COL_MINUTE, COL_DATE_MILLIS,
            COL_DAYS_MASK, COL_VIBRATION_ENABLED, COL_VIBRATION_INTENSITY,
            COL_CREATED_AT, COL_UPDATED_AT, COL_LAST_TRIGGERED_AT
        )

        private val STATS_COLUMNS = arrayOf(
            COL_TOTAL_SENT, COL_WATCH_SENT, COL_PHONE_SENT, COL_LAST_SENT_AT
        )

        private val SETTINGS_COLUMNS = arrayOf(
            COL_WATCH_NAME,
            COL_BRIDGE_LINKED,
            COL_INTENT_MODE,
            COL_TEST_TITLE,
            COL_TEST_MESSAGE,
            COL_TEST_VIB_ENABLED,
            COL_TEST_VIB_INTENSITY,
            COL_SETTINGS_UPDATED_AT,
            COL_PHONE_MIRROR,
            COL_WATCH_CONNECTED
        )
    }
}
