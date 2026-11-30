package com.santhoshveer.buzzit.util

import com.santhoshveer.buzzit.model.BuzzNotificationItem
import com.santhoshveer.buzzit.model.ScheduleType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object InputValidator {
    const val MAX_TITLE_LENGTH = 80
    const val MAX_DESCRIPTION_LENGTH = 300
    const val MAX_WATCH_NAME_LENGTH = 40

    private val HTML_COMMENT_REGEX = Regex("""<!--.*?-->""", setOf(RegexOption.DOT_MATCHES_ALL))
    private val SCRIPT_BLOCK_REGEX =
        Regex("""(?is)<(script|style|iframe|object|embed|svg|math|form|template|noscript)[^>]*>.*?</\1>""")
    private val HTML_TAG_REGEX = Regex("""</?[a-zA-Z][^>]*>""")
    private val DANGEROUS_SCHEME_REGEX =
        Regex("""(?i)\b(javascript|vbscript|file|blob|data\s*:\s*text/(html|javascript)|data\s*:\s*application/javascript)\s*:""")
    private val INLINE_EVENT_REGEX = Regex("""(?i)\bon[a-z]{2,24}\s*=""")
    private val CSS_EXPRESSION_REGEX = Regex("""(?i)expression\s*\(""")
    private val HTML_ENTITY_HEX_REGEX = Regex("""(?i)&#x?[0-9a-f]{1,8};?""")
    private val NAMED_ANGLE_ENTITY_REGEX = Regex("""(?i)&(lt|gt|quot|apos);""")
    private val UNSAFE_PROBE_REGEX = Regex(
        """(?is)(<\s*/?\s*(script|iframe|svg|object|embed|style|img|body|form)|\b(javascript|vbscript)\s*:|\bon[a-z]{2,20}\s*=|&#x?3c;?)"""
    )

    private val DAY_LABELS = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    fun containsUnsafeMarkup(raw: String): Boolean {
        if (raw.isEmpty()) return false
        return UNSAFE_PROBE_REGEX.containsMatchIn(raw) || raw.contains('\u0000')
    }

    private fun stripUnsafeMarkupAndBidi(raw: String): String {
        var text = raw.replace("\u0000", "")
        repeat(2) {
            text = HTML_COMMENT_REGEX.replace(text, "")
            text = SCRIPT_BLOCK_REGEX.replace(text, "")
            text = HTML_TAG_REGEX.replace(text, "")
            text = DANGEROUS_SCHEME_REGEX.replace(text, "")
            text = INLINE_EVENT_REGEX.replace(text, "")
            text = CSS_EXPRESSION_REGEX.replace(text, "")
            text = HTML_ENTITY_HEX_REGEX.replace(text, "")
            text = NAMED_ANGLE_ENTITY_REGEX.replace(text, "")
        }
        return buildString(text.length) {
            for (ch in text) {
                val code = ch.code
                val isBidiOrZeroWidth = (code in 0x200B..0x200F) ||
                    (code in 0x202A..0x202E) ||
                    (code in 0x2060..0x206F) ||
                    code == 0xFEFF
                val isC1Control = code in 0x007F..0x009F
                if (!isBidiOrZeroWidth && !isC1Control && ch != '<' && ch != '>') {
                    append(ch)
                }
            }
        }
    }

    fun sanitizeSingleLine(raw: String, maxLen: Int): String {
        val safe = stripUnsafeMarkupAndBidi(raw)
        val cleaned = buildString(safe.length.coerceAtMost(maxLen)) {
            var prevSpace = false
            for (ch in safe) {
                if (ch.isISOControl()) {
                    if (!prevSpace && isNotEmpty()) {
                        append(' ')
                        prevSpace = true
                    }
                    continue
                }
                if (ch.isWhitespace()) {
                    if (!prevSpace && isNotEmpty()) {
                        append(' ')
                        prevSpace = true
                    }
                } else {
                    append(ch)
                    prevSpace = false
                }
                if (length >= maxLen) break
            }
        }
        return cleaned.trim()
    }

    fun sanitizeMultiLine(raw: String, maxLen: Int): String {
        val normalized = stripUnsafeMarkupAndBidi(
            raw.replace("\r\n", "\n").replace("\r", "\n")
        )
        val cleaned = buildString(normalized.length.coerceAtMost(maxLen)) {
            var consecutiveNewlines = 0
            for (ch in normalized) {
                if (ch == '\n') {
                    if (consecutiveNewlines < 2 && isNotEmpty()) {
                        append('\n')
                        consecutiveNewlines++
                    }
                } else if (!ch.isISOControl()) {
                    append(ch)
                    consecutiveNewlines = 0
                }
                if (length >= maxLen) break
            }
        }
        return cleaned.trim()
    }

    fun validateTestNotification(title: String, message: String): String? {
        if (containsUnsafeMarkup(title) || containsUnsafeMarkup(message)) {
            return "HTML tags, scripts, or unsafe links are not allowed. Please use plain text."
        }
        val cleanTitle = sanitizeSingleLine(title, MAX_TITLE_LENGTH)
        if (cleanTitle.isEmpty()) return "Please enter a valid test notification title."
        if (cleanTitle.length > MAX_TITLE_LENGTH) return "Test title must be $MAX_TITLE_LENGTH characters or fewer."
        val cleanMsg = sanitizeMultiLine(message, MAX_DESCRIPTION_LENGTH)
        if (cleanMsg.isEmpty()) return "Please enter a valid test notification message."
        if (cleanMsg.length > MAX_DESCRIPTION_LENGTH) return "Test message must be $MAX_DESCRIPTION_LENGTH characters or fewer."
        return null
    }

    fun validateWatchName(raw: String): String? {
        if (containsUnsafeMarkup(raw)) {
            return "Watch label contains unsupported HTML or script characters."
        }
        val clean = sanitizeSingleLine(raw, MAX_WATCH_NAME_LENGTH)
        if (clean.isEmpty()) return "Please enter a watch label."
        if (clean.length > MAX_WATCH_NAME_LENGTH) return "Watch label must be $MAX_WATCH_NAME_LENGTH characters or fewer."
        return null
    }

    fun validateBuzzInput(
        title: String,
        description: String,
        reminderEnabled: Boolean,
        scheduleType: ScheduleType,
        hour: Int,
        minute: Int,
        reminderDateMillis: Long?,
        reminderDaysMask: Int,
        requireFutureDate: Boolean = true
    ): String? {
        if (containsUnsafeMarkup(title) || containsUnsafeMarkup(description)) {
            return "HTML tags, scripts, or unsafe links are not allowed. Please enter plain text."
        }
        val cleanTitle = sanitizeSingleLine(title, MAX_TITLE_LENGTH)
        if (cleanTitle.isEmpty()) return "Please enter a valid notification title."
        if (cleanTitle.length > MAX_TITLE_LENGTH) return "Title must be $MAX_TITLE_LENGTH characters or fewer."
        val cleanDesc = sanitizeMultiLine(description, MAX_DESCRIPTION_LENGTH)
        if (cleanDesc.length > MAX_DESCRIPTION_LENGTH) return "Description must be $MAX_DESCRIPTION_LENGTH characters or fewer."
        if (hour !in 0..23 || minute !in 0..59) return "Please choose a valid reminder time."
        if (reminderEnabled) {
            when (scheduleType) {
                ScheduleType.SINGLE_DATE -> {
                    if (reminderDateMillis == null || reminderDateMillis <= 0L) {
                        return "Please choose a reminder date."
                    }
                    if (requireFutureDate) {
                        val combined = combineDateAndTime(reminderDateMillis, hour, minute)
                        if (combined <= System.currentTimeMillis() + 5_000L) {
                            return "Please pick a date and time in the future."
                        }
                    }
                }
                ScheduleType.SELECTED_DAYS -> {
                    if ((reminderDaysMask and BuzzNotificationItem.ALL_DAYS_MASK) == 0) {
                        return "Please select at least one day of the week."
                    }
                }
                ScheduleType.DAILY -> Unit
            }
        }
        return null
    }

    fun formatCompactCount(rawCount: Long): String {
        val count = rawCount.coerceAtLeast(0L)
        if (count < 1_000L) return count.toString()
        val units = arrayOf("K", "M", "B", "T")
        var scaled = count.toDouble()
        var unitIdx = -1
        while (scaled >= 1_000.0 && unitIdx < units.lastIndex) {
            scaled /= 1_000.0
            unitIdx++
        }
        if (scaled >= 999.95 && unitIdx < units.lastIndex) {
            scaled /= 1_000.0
            unitIdx++
        }
        val suffix = units[unitIdx]
        return if (scaled >= 10.0) {
            String.format(Locale.US, "%.0f%s", scaled, suffix)
        } else {
            val formatted = String.format(Locale.US, "%.1f", scaled).removeSuffix(".0")
            "$formatted$suffix"
        }
    }

    fun todayUtcMidnightMillis(): Long {
        val local = Calendar.getInstance()
        val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, local.get(Calendar.YEAR))
            set(Calendar.MONTH, local.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, local.get(Calendar.DAY_OF_MONTH))
        }
        return utc.timeInMillis
    }

    fun formatTriggerTime(triggerAtMillis: Long): String {
        if (triggerAtMillis <= 0L) return ""
        val nowCal = Calendar.getInstance()
        val targetCal = Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
        val sameDay = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
            nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
        val pattern = if (sameDay) "hh:mm a" else "dd MMM, hh:mm a"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(triggerAtMillis))
    }

    fun combineDateAndTime(dateMillis: Long, hour: Int, minute: Int): Long {
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = dateMillis
        }
        val localCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return localCal.timeInMillis
    }

    fun formatTime(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
        }
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(cal.time)
    }

    fun formatDate(dateMillis: Long?): String {
        if (dateMillis == null || dateMillis <= 0L) return "Not set"
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return fmt.format(Date(dateMillis))
    }

    fun formatRelativeSync(timestampMillis: Long): String {
        if (timestampMillis <= 0L) return "No alerts sent yet"
        val fmt = SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault())
        return fmt.format(Date(timestampMillis))
    }

    fun formatDaysMask(mask: Int): String {
        val clean = mask and BuzzNotificationItem.ALL_DAYS_MASK
        if (clean == BuzzNotificationItem.ALL_DAYS_MASK) return "Every day"
        if (clean == 0) return "No days"
        if (clean == 0b0111110) return "Weekdays"
        if (clean == 0b1000001) return "Weekends"
        val parts = mutableListOf<String>()
        for (i in 0..6) {
            if ((clean and (1 shl i)) != 0) parts.add(DAY_LABELS[i])
        }
        return parts.joinToString(", ")
    }

    fun formatScheduleSummary(item: BuzzNotificationItem): String {
        if (!item.reminderEnabled) return "Reminder paused"
        val time = formatTime(item.reminderHour, item.reminderMinute)
        return when (item.scheduleType) {
            ScheduleType.DAILY -> "Daily • $time"
            ScheduleType.SELECTED_DAYS -> "${formatDaysMask(item.reminderDaysMask)} • $time"
            ScheduleType.SINGLE_DATE -> "${formatDate(item.reminderDateMillis)} • $time"
        }
    }
}
