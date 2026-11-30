package com.santhoshveer.buzzit.notifications

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.santhoshveer.buzzit.MainActivity
import com.santhoshveer.buzzit.R
import com.santhoshveer.buzzit.model.VibrationIntensity
import com.santhoshveer.buzzit.util.PermissionHelper

object NotificationHelper {
    private const val CHANNEL_SILENT = "buzzit_alerts_silent"
    private const val CHANNEL_MEDIUM = "buzzit_alerts_medium"
    private const val CHANNEL_STRONG = "buzzit_alerts_strong"
    private const val ACCENT_COLOR = 0xFF0B6E75.toInt()

    @Volatile
    private var cachedLargeIcon: Bitmap? = null

    private fun getLargeIcon(context: Context): Bitmap? {
        val existing = cachedLargeIcon
        if (existing != null && !existing.isRecycled) return existing
        return runCatching {
            val decoded = BitmapFactory.decodeResource(context.applicationContext.resources, R.mipmap.ic_launcher)
            if (decoded != null) {
                cachedLargeIcon = decoded
            }
            decoded
        }.getOrNull()
    }

    fun ensureChannels(context: Context) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val silent = NotificationChannel(CHANNEL_SILENT, "Buzz Alerts (Silent)", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Scheduled buzzit reminders without phone vibration"
            enableVibration(false)
        }
        val medium = NotificationChannel(CHANNEL_MEDIUM, "Buzz Alerts (Medium)", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Scheduled buzzit reminders with medium vibration"
            enableVibration(true)
            vibrationPattern = VibrationIntensity.MEDIUM.toChannelTimings()
        }
        val strong = NotificationChannel(CHANNEL_STRONG, "Buzz Alerts (Strong)", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Scheduled buzzit reminders with strong vibration"
            enableVibration(true)
            vibrationPattern = VibrationIntensity.STRONG.toChannelTimings()
        }
        runCatching { mgr.createNotificationChannels(listOf(silent, medium, strong)) }
    }

    @SuppressLint("MissingPermission")
    fun postBuzzNotification(
        context: Context,
        notificationId: Int,
        title: String,
        description: String,
        vibrationEnabled: Boolean,
        intensity: VibrationIntensity,
        triggerHapticsDirectly: Boolean = true
    ): Boolean {
        if (!PermissionHelper.hasNotificationPermission(context)) return false
        ensureChannels(context)

        val channelId = when {
            !vibrationEnabled -> CHANNEL_SILENT
            intensity == VibrationIntensity.STRONG -> CHANNEL_STRONG
            else -> CHANNEL_MEDIUM
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context, notificationId, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val safeTitle = title.ifBlank { "buzzit Reminder" }
        val safeBody = description.ifBlank { "Scheduled watch notification" }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_buzzit)
            .setColor(ACCENT_COLOR)
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        getLargeIcon(context)?.let { builder.setLargeIcon(it) }

        val posted = runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        }.getOrDefault(false)

        if (vibrationEnabled && triggerHapticsDirectly) {
            PhoneHaptics.vibrate(context, intensity)
        }
        return posted
    }

    fun cancelAll(context: Context) {
        runCatching { NotificationManagerCompat.from(context.applicationContext).cancelAll() }
    }
}
