package com.santhoshveer.buzzit.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.santhoshveer.buzzit.MainActivity
import com.santhoshveer.buzzit.data.BuzzDatabase
import com.santhoshveer.buzzit.model.BuzzNotificationItem
import com.santhoshveer.buzzit.model.ScheduleType
import com.santhoshveer.buzzit.util.InputValidator
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class AlarmScheduleResult(
    val nextTriggerAt: Long?,
    val exactAlarmUsed: Boolean
)

object BuzzReminderScheduler {
    const val ACTION_BUZZ_REMINDER = "com.santhoshveer.buzzit.ACTION_BUZZ_REMINDER"
    const val ACTION_REMINDER_DELIVERED = "com.santhoshveer.buzzit.ACTION_REMINDER_DELIVERED"
    const val EXTRA_SCHEDULED_AT = "extra_scheduled_at"
    const val EXTRA_TARGET_IDS = "extra_target_ids"

    private const val SINGLE_ALARM_REQUEST_CODE = 41001
    private const val SHOW_ACTIVITY_REQUEST_CODE = 61001
    private const val UNIQUE_NEXT_REMINDER_WORK = "buzzit_next_reminder_work"
    private const val UNIQUE_WATCHDOG_WORK = "buzzit_alarm_watchdog_work"

    private const val INEXACT_WINDOW_MS = 60_000L
    private const val ALREADY_FIRED_GUARD_MS = 65_000L
    private const val ALARM_EARLY_TOLERANCE_MS = 3_000L
    private const val WORK_BACKUP_OFFSET_EXACT_MS = 3_000L
    private const val EXACT_CATCHUP_MS = 20 * 60_000L
    private const val INEXACT_CATCHUP_MS = 45 * 60_000L

    fun syncNextAlarm(context: Context): AlarmScheduleResult {
        val appContext = context.applicationContext
        val db = BuzzDatabase.getInstance(appContext)
        val now = System.currentTimeMillis()
        val enabled = runCatching { db.getEnabledReminders() }.getOrDefault(emptyList())

        var earliest: Long? = null
        val candidates = ArrayList<Pair<Long, Long>>(enabled.size)

        for (item in enabled) {
            val trigger = nextTriggerMillis(item, now) ?: continue
            candidates.add(item.id to trigger)
            if (earliest == null || trigger < earliest) {
                earliest = trigger
            }
        }

        if (earliest == null) {
            cancelScheduledAlarm(appContext)
            return AlarmScheduleResult(nextTriggerAt = null, exactAlarmUsed = false)
        }

        val targetIds = candidates
            .filter { (_, ts) -> kotlin.math.abs(ts - earliest) <= 30_000L }
            .map { it.first }
            .toLongArray()

        val exactUsed = scheduleSingleAlarm(appContext, earliest, targetIds)
        schedulePersistentBackupWork(appContext, earliest, targetIds, exactUsed)
        return AlarmScheduleResult(nextTriggerAt = earliest, exactAlarmUsed = exactUsed)
    }

    fun cancelScheduledAlarm(context: Context) {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (am != null) {
            val existing = PendingIntent.getBroadcast(
                appContext,
                SINGLE_ALARM_REQUEST_CODE,
                Intent(appContext, BuzzReminderReceiver::class.java).apply {
                    action = ACTION_BUZZ_REMINDER
                },
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (existing != null) {
                runCatching { am.cancel(existing) }
                runCatching { existing.cancel() }
            }
        }
        runCatching {
            val wm = WorkManager.getInstance(appContext)
            wm.cancelUniqueWork(UNIQUE_NEXT_REMINDER_WORK)
            wm.cancelUniqueWork(UNIQUE_WATCHDOG_WORK)
        }
    }

    private fun schedulePersistentBackupWork(
        context: Context,
        triggerAtMillis: Long,
        targetIds: LongArray,
        exactAlarmUsed: Boolean
    ) {
        runCatching {
            val wm = WorkManager.getInstance(context)
            val now = System.currentTimeMillis()
            val backupOffset = if (exactAlarmUsed) WORK_BACKUP_OFFSET_EXACT_MS else 0L
            val delayMs = (triggerAtMillis + backupOffset - now).coerceAtLeast(1_000L)

            val inputData = Data.Builder()
                .putLong(BuzzReminderWorker.KEY_SCHEDULED_AT, triggerAtMillis)
                .putLongArray(BuzzReminderWorker.KEY_TARGET_IDS, targetIds)
                .build()

            val oneTimeWork = OneTimeWorkRequestBuilder<BuzzReminderWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(inputData)
                .build()

            wm.enqueueUniqueWork(
                UNIQUE_NEXT_REMINDER_WORK,
                ExistingWorkPolicy.REPLACE,
                oneTimeWork
            )

            val watchdogWork = PeriodicWorkRequestBuilder<BuzzWatchdogWorker>(
                6L, TimeUnit.HOURS,
                1L, TimeUnit.HOURS
            ).build()

            wm.enqueueUniquePeriodicWork(
                UNIQUE_WATCHDOG_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                watchdogWork
            )
        }
    }

    private fun scheduleSingleAlarm(
        context: Context,
        triggerAtMillis: Long,
        targetIds: LongArray
    ): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val safeTrigger = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 1_000L)
        val pi = buildPendingIntent(context, safeTrigger, targetIds)

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }

        if (canExact) {
            val showPi = PendingIntent.getActivity(
                context,
                SHOW_ACTIVITY_REQUEST_CODE,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val clockScheduled = runCatching {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(safeTrigger, showPi), pi)
                true
            }.getOrDefault(false)
            if (clockScheduled) return true

            val exactScheduled = runCatching {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                true
            }.getOrDefault(false)
            if (exactScheduled) return true
        }

        val idleScheduled = runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
            true
        }.getOrDefault(false)
        if (idleScheduled) return false

        val windowScheduled = runCatching {
            am.setWindow(AlarmManager.RTC_WAKEUP, safeTrigger, INEXACT_WINDOW_MS, pi)
            true
        }.getOrDefault(false)
        if (windowScheduled) return false

        runCatching { am.set(AlarmManager.RTC_WAKEUP, safeTrigger, pi) }
        return false
    }

    private fun buildPendingIntent(
        context: Context,
        triggerAtMillis: Long,
        targetIds: LongArray
    ): PendingIntent {
        val intent = Intent(context, BuzzReminderReceiver::class.java).apply {
            action = ACTION_BUZZ_REMINDER
            addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            putExtra(EXTRA_SCHEDULED_AT, triggerAtMillis)
            putExtra(EXTRA_TARGET_IDS, targetIds)
        }
        return PendingIntent.getBroadcast(
            context,
            SINGLE_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun nextTriggerMillis(item: BuzzNotificationItem, nowMillis: Long): Long? {
        if (!item.reminderEnabled) return null
        val minTriggerMillis = maxOf(
            nowMillis + 1_000L,
            if (item.lastTriggeredAt > 0L) item.lastTriggeredAt + ALREADY_FIRED_GUARD_MS else 0L
        )
        return when (item.scheduleType) {
            ScheduleType.SINGLE_DATE -> {
                val dateMillis = item.reminderDateMillis ?: return null
                val target = InputValidator.combineDateAndTime(dateMillis, item.reminderHour, item.reminderMinute)
                if (target > minTriggerMillis) target else null
            }
            ScheduleType.DAILY -> {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, item.reminderHour.coerceIn(0, 23))
                    set(Calendar.MINUTE, item.reminderMinute.coerceIn(0, 59))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                while (cal.timeInMillis <= minTriggerMillis) {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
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
                for (offset in 0..8) {
                    val candidate = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
                    val dayBit = candidate.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
                    if ((mask and (1 shl dayBit)) != 0 && candidate.timeInMillis > minTriggerMillis) {
                        return candidate.timeInMillis
                    }
                }
                null
            }
        }
    }

    fun isDueForDelivery(
        item: BuzzNotificationItem,
        nowMillis: Long,
        scheduledAtMillis: Long,
        targetIds: LongArray,
        exactAlarmsEnabled: Boolean
    ): Boolean {
        if (!item.reminderEnabled) return false

        val earlyTolerance = if (scheduledAtMillis > 0L) ALARM_EARLY_TOLERANCE_MS else 0L
        val catchUpMs = if (exactAlarmsEnabled) EXACT_CATCHUP_MS else INEXACT_CATCHUP_MS
        val validSinceMillis = maxOf(item.createdAt, item.updatedAt) - 1_000L

        if (targetIds.contains(item.id) &&
            scheduledAtMillis > 0L &&
            scheduledAtMillis >= validSinceMillis &&
            nowMillis >= scheduledAtMillis - earlyTolerance &&
            nowMillis - scheduledAtMillis <= catchUpMs
        ) {
            val alreadyFiredThisSlot = item.lastTriggeredAt > 0L &&
                item.lastTriggeredAt >= scheduledAtMillis - ALREADY_FIRED_GUARD_MS
            if (!alreadyFiredThisSlot) return true
        }

        val recentTarget = mostRecentScheduledOccurrence(item, nowMillis + earlyTolerance)
        if (recentTarget != null && recentTarget >= validSinceMillis) {
            val alreadyFired = item.lastTriggeredAt > 0L &&
                item.lastTriggeredAt >= recentTarget - ALREADY_FIRED_GUARD_MS
            if (alreadyFired) return false

            val delta = nowMillis - recentTarget
            if (delta in -earlyTolerance..catchUpMs) return true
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
                    val dayBit = candidate.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
                    if ((mask and (1 shl dayBit)) != 0 && candidate.timeInMillis <= ceilingMillis) {
                        return candidate.timeInMillis
                    }
                }
                null
            }
        }
    }
}
