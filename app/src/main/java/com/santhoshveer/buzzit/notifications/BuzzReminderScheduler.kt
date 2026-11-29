package com.santhoshveer.buzzit.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.santhoshveer.buzzit.MainActivity
import com.santhoshveer.buzzit.data.BuzzDatabase
import com.santhoshveer.buzzit.model.BuzzNotificationItem
import com.santhoshveer.buzzit.model.ScheduleType
import com.santhoshveer.buzzit.util.InputValidator
import java.util.Calendar

object BuzzReminderScheduler {
    const val ACTION_BUZZ_REMINDER = "com.santhoshveer.buzzit.ACTION_BUZZ_REMINDER"
    const val EXTRA_SCHEDULED_AT = "extra_scheduled_at"

    private const val SINGLE_ALARM_REQUEST_CODE = 41001
    private const val SHOW_ACTIVITY_REQUEST_CODE = 61001
    private const val INEXACT_WINDOW_MS = 60_000L
    private const val DEDUP_GUARD_MS = 20 * 60_000L
    private const val EXACT_CATCHUP_MS = 15 * 60_000L
    private const val INEXACT_CATCHUP_MS = 25 * 60_000L
    private const val EARLY_TOLERANCE_MS = 2 * 60_000L

    fun syncNextAlarm(context: Context) {
        val appContext = context.applicationContext
        val nextTriggerAt: Long? = runCatching {
            val db = BuzzDatabase(appContext)
            try {
                val now = System.currentTimeMillis()
                val enabled = db.getEnabledReminders()
                var earliest: Long? = null
                for (item in enabled) {
                    val candidate = nextTriggerMillis(item, now)
                    if (candidate != null && (earliest == null || candidate < earliest)) earliest = candidate
                }
                earliest
            } finally {
                runCatching { db.close() }
            }
        }.getOrNull()

        if (nextTriggerAt == null) {
            cancelScheduledAlarm(appContext)
            return
        }
        scheduleSingleAlarm(appContext, nextTriggerAt)
    }

    fun cancelScheduledAlarm(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, 0L)
        runCatching { am.cancel(pi) }
        runCatching { pi.cancel() }
    }

    private fun scheduleSingleAlarm(context: Context, triggerAtMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val safeTrigger = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 1_000L)
        val pi = buildPendingIntent(context, safeTrigger)
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }

        if (canExact) {
            val showPi = PendingIntent.getActivity(
                context, SHOW_ACTIVITY_REQUEST_CODE,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (runCatching { am.setAlarmClock(AlarmManager.AlarmClockInfo(safeTrigger, showPi), pi); true }.getOrDefault(false)) return
            if (runCatching { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi); true }.getOrDefault(false)) return
        }

        if (runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi); true }.getOrDefault(false)) return
        if (runCatching { am.setWindow(AlarmManager.RTC_WAKEUP, safeTrigger, INEXACT_WINDOW_MS, pi); true }.getOrDefault(false)) return
        runCatching { am.set(AlarmManager.RTC_WAKEUP, safeTrigger, pi) }
    }

    private fun buildPendingIntent(context: Context, triggerAtMillis: Long): PendingIntent {
        val intent = Intent(context, BuzzReminderReceiver::class.java).apply {
            action = ACTION_BUZZ_REMINDER
            putExtra(EXTRA_SCHEDULED_AT, triggerAtMillis)
        }
        return PendingIntent.getBroadcast(
            context, SINGLE_ALARM_REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun nextTriggerMillis(item: BuzzNotificationItem, nowMillis: Long): Long? {
        if (!item.reminderEnabled) return null
        return when (item.scheduleType) {
            ScheduleType.SINGLE_DATE -> {
                val dateMillis = item.reminderDateMillis ?: return null
                val target = InputValidator.combineDateAndTime(dateMillis, item.reminderHour, item.reminderMinute)
                if (target > nowMillis) target else null
            }
            ScheduleType.DAILY -> {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, item.reminderHour.coerceIn(0, 23))
                    set(Calendar.MINUTE, item.reminderMinute.coerceIn(0, 59))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (cal.timeInMillis <= nowMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
                cal.timeInMillis
            }
            ScheduleType.SELECTED_DAYS -> {
                val mask = item.reminderDaysMask and BuzzNotificationItem.ALL_DAYS_MASK
                if (mask == 0) return null
                val cal = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, item.reminderHour.coerceIn(0, 23))
                    set(Calendar.MINUTE, item.reminderMinute.coerceIn(0, 59))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                for (offset in 0..7) {
                    val candidate = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
                    val dayBit = candidate.get(Calendar.DAY_OF_WEEK) - 1
                    if ((mask and (1 shl dayBit)) != 0 && candidate.timeInMillis > nowMillis) return candidate.timeInMillis
                }
                null
            }
        }
    }

    fun isDueForDelivery(
        item: BuzzNotificationItem,
        nowMillis: Long,
        scheduledAtMillis: Long,
        exactAlarmsEnabled: Boolean
    ): Boolean {
        if (!item.reminderEnabled) return false
        if (item.lastTriggeredAt > 0L && (nowMillis - item.lastTriggeredAt) in 0L..DEDUP_GUARD_MS) {
            return false
        }
        val catchUpMs = if (exactAlarmsEnabled) EXACT_CATCHUP_MS else INEXACT_CATCHUP_MS

        val recentTarget = mostRecentScheduledOccurrence(item, nowMillis + EARLY_TOLERANCE_MS)
        if (recentTarget != null) {
            val delta = nowMillis - recentTarget
            if (delta in -EARLY_TOLERANCE_MS..catchUpMs) return true
        }

        if (scheduledAtMillis > 0L && kotlin.math.abs(nowMillis - scheduledAtMillis) <= catchUpMs) {
            val schedTarget = mostRecentScheduledOccurrence(item, scheduledAtMillis + EARLY_TOLERANCE_MS)
            if (schedTarget != null && kotlin.math.abs(scheduledAtMillis - schedTarget) <= EARLY_TOLERANCE_MS) {
                return true
            }
        }
        return false
    }

    private fun mostRecentScheduledOccurrence(item: BuzzNotificationItem, ceilingMillis: Long): Long? {
        return when (item.scheduleType) {
            ScheduleType.SINGLE_DATE -> {
                val dateMillis = item.reminderDateMillis ?: return null
                val target = InputValidator.combineDateAndTime(dateMillis, item.reminderHour, item.reminderMinute)
                if (target <= ceilingMillis) target else null
            }
            ScheduleType.DAILY -> {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = ceilingMillis
                    set(Calendar.HOUR_OF_DAY, item.reminderHour.coerceIn(0, 23))
                    set(Calendar.MINUTE, item.reminderMinute.coerceIn(0, 59))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (cal.timeInMillis > ceilingMillis) cal.add(Calendar.DAY_OF_YEAR, -1)
                cal.timeInMillis
            }
            ScheduleType.SELECTED_DAYS -> {
                val mask = item.reminderDaysMask and BuzzNotificationItem.ALL_DAYS_MASK
                if (mask == 0) return null
                val cal = Calendar.getInstance().apply {
                    timeInMillis = ceilingMillis
                    set(Calendar.HOUR_OF_DAY, item.reminderHour.coerceIn(0, 23))
                    set(Calendar.MINUTE, item.reminderMinute.coerceIn(0, 59))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                for (offset in 0..7) {
                    val candidate = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
                    val dayBit = candidate.get(Calendar.DAY_OF_WEEK) - 1
                    if ((mask and (1 shl dayBit)) != 0 && candidate.timeInMillis <= ceilingMillis) {
                        return candidate.timeInMillis
                    }
                }
                null
            }
        }
    }
}
