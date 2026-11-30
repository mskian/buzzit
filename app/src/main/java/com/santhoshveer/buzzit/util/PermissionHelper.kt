package com.santhoshveer.buzzit.util

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.santhoshveer.buzzit.model.PermissionSnapshot

object PermissionHelper {

    private const val PERM_PREFS = "buzzit_perm_state"
    private const val KEY_NOTIF_PROMPTED = "notif_prompted_once"

    fun isXiaomiHyperOsDevice(): Boolean {
        val brand = (Build.BRAND ?: "").lowercase()
        val manufacturer = (Build.MANUFACTURER ?: "").lowercase()
        return brand in setOf("xiaomi", "redmi", "poco") ||
            manufacturer in setOf("xiaomi", "redmi", "poco")
    }

    fun hasRuntimeNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return hasRuntimeNotificationPermission(context) &&
            runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(true)
    }

    fun markNotificationPrompted(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PERM_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_NOTIF_PROMPTED, true)
                .apply()
        }
    }

    fun shouldRequestRuntimeNotificationDialog(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (hasRuntimeNotificationPermission(context)) return false
        val alreadyPrompted = runCatching {
            context.applicationContext
                .getSharedPreferences(PERM_PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_NOTIF_PROMPTED, false)
        }.getOrDefault(false)
        if (!alreadyPrompted) return true
        val activity = context as? Activity ?: return false
        return ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.POST_NOTIFICATIONS
        )
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            runCatching { am?.canScheduleExactAlarms() == true }.getOrDefault(false)
        } else {
            true
        }
    }

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(true)
    }

    fun snapshot(context: Context): PermissionSnapshot {
        return PermissionSnapshot(
            notificationsGranted = hasNotificationPermission(context),
            exactAlarmGranted = canScheduleExactAlarms(context),
            batteryOptimizationIgnored = isBatteryOptimizationIgnored(context)
        )
    }

    private fun launchIntentSafely(context: Context, intent: Intent): Boolean {
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun openAppSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        return launchIntentSafely(context, intent)
    }

    fun openNotificationSettings(context: Context): Boolean {
        val primary = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            putExtra("app_package", context.packageName)
            putExtra("app_uid", context.applicationInfo.uid)
        }
        if (launchIntentSafely(context, primary)) return true

        val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        if (launchIntentSafely(context, fallback)) return true

        return openAppSettings(context)
    }

    fun openExactAlarmSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val direct = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            if (launchIntentSafely(context, direct)) return true

            val general = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            if (launchIntentSafely(context, general)) return true
        }
        return openAppSettings(context)
    }

    fun openBatteryOptimizationSettings(context: Context): Boolean {
        if (isXiaomiHyperOsDevice()) {
            val miuiBattery = Intent().apply {
                setClassName(
                    "com.miui.powerkeeper",
                    "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
                )
                putExtra("package_name", context.packageName)
                putExtra("package_label", "buzzit")
            }
            if (launchIntentSafely(context, miuiBattery)) return true
        }

        val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        if (launchIntentSafely(context, listIntent)) return true

        return openAppSettings(context)
    }

    fun openAutostartSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"
                )
            ),
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                setClassName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.PermissionsEditorActivity"
                )
                putExtra("extra_pkgname", context.packageName)
            },
            Intent().setComponent(
                ComponentName(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.oplus.battery",
                    "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.iqoo.secure",
                    "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"
                )
            )
        )
        for (intent in candidates) {
            if (launchIntentSafely(context, intent)) return true
        }
        return openAppSettings(context)
    }
}
