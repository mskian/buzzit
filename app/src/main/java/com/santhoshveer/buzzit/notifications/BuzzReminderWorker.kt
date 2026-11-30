package com.santhoshveer.buzzit.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class BuzzReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val scheduledAt = inputData.getLong(KEY_SCHEDULED_AT, 0L)
        val targetIds = inputData.getLongArray(KEY_TARGET_IDS) ?: LongArray(0)
        return try {
            BuzzReminderReceiver.deliverDueReminders(
                appContext = applicationContext,
                scheduledAt = scheduledAt,
                targetIds = targetIds
            )
            Result.success()
        } catch (_: Throwable) {
            Result.success()
        } finally {
            runCatching { BuzzReminderScheduler.syncNextAlarm(applicationContext) }
        }
    }

    companion object {
        const val KEY_SCHEDULED_AT = "scheduled_at"
        const val KEY_TARGET_IDS = "target_ids"
    }
}

class BuzzWatchdogWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            BuzzReminderReceiver.deliverDueReminders(
                appContext = applicationContext,
                scheduledAt = 0L,
                targetIds = LongArray(0)
            )
            BuzzReminderScheduler.syncNextAlarm(applicationContext)
            Result.success()
        } catch (_: Throwable) {
            Result.success()
        }
    }
}
