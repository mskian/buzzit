package com.santhoshveer.buzzit.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.santhoshveer.buzzit.ble.GadgetbridgeBridge
import com.santhoshveer.buzzit.data.BuzzDatabase
import com.santhoshveer.buzzit.model.ScheduleType
import com.santhoshveer.buzzit.util.PermissionHelper

class BuzzReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        runCatching {
            when (action) {
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" -> {
                    BuzzReminderScheduler.syncNextAlarm(appContext)
                }
                BuzzReminderScheduler.ACTION_BUZZ_REMINDER -> {
                    val scheduledAt = intent.getLongExtra(BuzzReminderScheduler.EXTRA_SCHEDULED_AT, System.currentTimeMillis())
                    val now = System.currentTimeMillis()
                    val exactEnabled = PermissionHelper.canScheduleExactAlarms(appContext)
                    val health = GadgetbridgeBridge.inspectHealth(appContext)

                    val db = BuzzDatabase(appContext)
                    try {
                        val settings = db.getAppSettings()
                        val gbReady = health.installed && health.running && health.bluetoothEnabled &&
                            settings.bridgeLinked && settings.watchConnected

                        for (item in db.getEnabledReminders()) {
                            if (BuzzReminderScheduler.isDueForDelivery(item, now, scheduledAt, exactEnabled)) {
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
                                            triggerHapticsDirectly = true
                                        )
                                        if (posted) phoneSent = 1
                                    } else if (gbReady) {
                                        val sent = GadgetbridgeBridge.sendNotification(
                                            context = appContext,
                                            title = item.title,
                                            description = item.description,
                                            mode = settings.intentMode
                                        )
                                        if (sent.isSuccess) {
                                            watchSent = 1
                                            if (item.vibrationEnabled) {
                                                PhoneHaptics.vibrate(appContext, item.vibrationIntensity)
                                            }
                                        }
                                    }
                                }

                                db.markTriggered(item.id, now)
                                if (watchSent > 0 || phoneSent > 0) {
                                    db.recordDelivery(
                                        totalDelta = 1,
                                        watchDelta = watchSent,
                                        phoneDelta = phoneSent,
                                        timestampMillis = now
                                    )
                                }
                                if (item.scheduleType == ScheduleType.SINGLE_DATE) {
                                    db.setReminderEnabled(item.id, false, now)
                                }
                            }
                        }
                    } finally {
                        runCatching { db.close() }
                    }
                    BuzzReminderScheduler.syncNextAlarm(appContext)
                }
            }
        }
    }
}
