package com.santhoshveer.buzzit.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.santhoshveer.buzzit.ble.GadgetbridgeBridge
import com.santhoshveer.buzzit.data.BuzzDatabase
import com.santhoshveer.buzzit.model.ScheduleType
import com.santhoshveer.buzzit.model.VibrationIntensity
import com.santhoshveer.buzzit.util.PermissionHelper

class BuzzReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext

        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            ACTION_QUICKBOOT_POWERON,
            ACTION_HTC_QUICKBOOT,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            ACTION_EXACT_ALARM_CHANGED -> {
                val wakeLock = acquireShortWakeLock(appContext)
                val pending = goAsync()
                Thread({
                    try {
                        BuzzReminderScheduler.syncNextAlarm(appContext)
                    } catch (_: Throwable) {
                    } finally {
                        runCatching { pending.finish() }
                        releaseWakeLock(wakeLock)
                    }
                }, "buzzit-boot-sync").start()
            }

            BuzzReminderScheduler.ACTION_BUZZ_REMINDER -> {
                val scheduledAt = intent.getLongExtra(BuzzReminderScheduler.EXTRA_SCHEDULED_AT, 0L)
                val targetIds = intent.getLongArrayExtra(BuzzReminderScheduler.EXTRA_TARGET_IDS) ?: LongArray(0)
                val wakeLock = acquireShortWakeLock(appContext)
                val pending = goAsync()

                Thread({
                    try {
                        deliverDueReminders(appContext, scheduledAt, targetIds)
                        BuzzReminderScheduler.syncNextAlarm(appContext)
                    } catch (_: Throwable) {
                        runCatching { BuzzReminderScheduler.syncNextAlarm(appContext) }
                    } finally {
                        runCatching { pending.finish() }
                        releaseWakeLock(wakeLock)
                    }
                }, "buzzit-alarm-worker").start()
            }
        }
    }

    companion object {
        private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
        private const val ACTION_HTC_QUICKBOOT = "com.htc.intent.action.QUICKBOOT_POWERON"
        private const val ACTION_EXACT_ALARM_CHANGED = "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        private const val WAKE_LOCK_TAG = "buzzit:reminder_wake"
        private const val WAKE_LOCK_TIMEOUT_MS = 15_000L
        private val DELIVERY_LOCK = Any()

        private fun acquireShortWakeLock(context: Context): PowerManager.WakeLock? {
            return runCatching {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
                pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
                    setReferenceCounted(false)
                    acquire(WAKE_LOCK_TIMEOUT_MS)
                }
            }.getOrNull()
        }

        private fun releaseWakeLock(wakeLock: PowerManager.WakeLock?) {
            if (wakeLock == null) return
            runCatching {
                if (wakeLock.isHeld) {
                    wakeLock.release()
                }
            }
        }

        fun deliverDueReminders(
            appContext: Context,
            scheduledAt: Long,
            targetIds: LongArray
        ): Int = synchronized(DELIVERY_LOCK) {
            val now = System.currentTimeMillis()
            val exactEnabled = PermissionHelper.canScheduleExactAlarms(appContext)
            val health = GadgetbridgeBridge.inspectHealth(appContext)
            val db = BuzzDatabase.getInstance(appContext)
            val settings = db.getAppSettings()

            val gbIntentReady = health.installed &&
                health.running &&
                health.bluetoothEnabled &&
                settings.bridgeLinked

            val enabledItems = db.getEnabledReminders()
            var deliveredCount = 0
            var pendingVibration: VibrationIntensity? = null

            for (item in enabledItems) {
                if (!BuzzReminderScheduler.isDueForDelivery(item, now, scheduledAt, targetIds, exactEnabled)) {
                    continue
                }

                var watchSent = 0
                var phoneSent = 0

                if (settings.bridgeLinked) {
                    if (settings.phoneMirrorEnabled) {
                        val posted = NotificationHelper.postBuzzNotification(
                            context = appContext,
                            notificationId = (20000 + (item.id % 10000L)).toInt(),
                            title = item.title,
                            description = item.description,
                            vibrationEnabled = item.vibrationEnabled,
                            intensity = item.vibrationIntensity,
                            triggerHapticsDirectly = false
                        )
                        if (posted) {
                            phoneSent = 1
                            if (item.vibrationEnabled) {
                                pendingVibration = item.vibrationIntensity
                            }
                        }
                    } else if (gbIntentReady) {
                        val sent = GadgetbridgeBridge.sendNotification(
                            context = appContext,
                            title = item.title,
                            description = item.description,
                            mode = settings.intentMode
                        )
                        if (sent.isSuccess) {
                            watchSent = 1
                            if (item.vibrationEnabled) {
                                pendingVibration = item.vibrationIntensity
                            }
                        }
                    }
                }

                if (watchSent > 0 || phoneSent > 0) {
                    db.markTriggered(item.id, now)
                    deliveredCount++
                    db.recordDelivery(
                        totalDelta = 1,
                        watchDelta = watchSent,
                        phoneDelta = phoneSent,
                        timestampMillis = now
                    )
                    if (item.scheduleType == ScheduleType.SINGLE_DATE) {
                        db.setReminderEnabled(item.id, false, now)
                    }
                } else if (!settings.bridgeLinked) {
                    db.markTriggered(item.id, now)
                    if (item.scheduleType == ScheduleType.SINGLE_DATE) {
                        db.setReminderEnabled(item.id, false, now)
                    }
                }
            }

            if (pendingVibration != null) {
                runCatching { Thread.sleep(60L) }
                PhoneHaptics.vibrate(appContext, pendingVibration)
            }

            if (deliveredCount > 0) {
                runCatching {
                    val notifyUi = Intent(BuzzReminderScheduler.ACTION_REMINDER_DELIVERED).apply {
                        setPackage(appContext.packageName)
                    }
                    appContext.sendBroadcast(notifyUi)
                }
            }
            return deliveredCount
        }
    }
}
