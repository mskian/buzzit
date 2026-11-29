package com.santhoshveer.buzzit.ble

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.santhoshveer.buzzit.model.GadgetbridgeIntentMode
import com.santhoshveer.buzzit.util.InputValidator
import org.json.JSONArray
import org.json.JSONObject

object GadgetbridgeBridge {

    private const val ACTION_BLUETOOTH_CONNECT = "nodomain.freeyourgadget.gadgetbridge.BLUETOOTH_CONNECT"
    private const val ACTION_CUSTOM_NOTIFICATION = "nodomain.freeyourgadget.gadgetbridge.command.DEBUG_SEND_NOTIFICATION"
    private const val ACTION_PEBBLE_SEND_NOTIFICATION = "com.getpebble.action.SEND_NOTIFICATION"

    private val KNOWN_PACKAGES = listOf(
        "nodomain.freeyourgadget.gadgetbridge",
        "nodomain.freeyourgadget.gadgetbridge.nightly",
        "nodomain.freeyourgadget.gadgetbridge.debug",
        "com.espruino.gadgetbridge.banglejs"
    )

    fun isInstalled(context: Context): Boolean = resolveAllTargetPackages(context).isNotEmpty()

    private fun resolveAllTargetPackages(context: Context): List<String> {
        val pm = context.packageManager
        val found = LinkedHashSet<String>()
        for (pkg in KNOWN_PACKAGES) {
            if (isPackageInstalled(pm, pkg)) found.add(pkg)
        }
        val probeActions = listOf(ACTION_CUSTOM_NOTIFICATION, ACTION_BLUETOOTH_CONNECT, ACTION_PEBBLE_SEND_NOTIFICATION)
        for (act in probeActions) {
            val receivers = runCatching {
                val probe = Intent(act)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryBroadcastReceivers(probe, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryBroadcastReceivers(probe, 0)
                }
            }.getOrDefault(emptyList())
            for (info in receivers) {
                val pkg = info.activityInfo?.packageName
                if (!pkg.isNullOrBlank() && pkg != context.packageName) {
                    found.add(pkg)
                }
            }
        }
        return found.toList()
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun openGadgetbridge(context: Context): Result<Unit> {
        val pkgs = resolveAllTargetPackages(context)
        if (pkgs.isEmpty()) {
            return Result.failure(IllegalStateException("Gadgetbridge is not installed on this device."))
        }
        for (pkg in pkgs) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg) ?: continue
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
            if (ok) return Result.success(Unit)
        }
        return Result.failure(IllegalStateException("Unable to open Gadgetbridge right now."))
    }

    fun requestReconnect(context: Context): Result<Unit> {
        val pkgs = resolveAllTargetPackages(context)
        if (pkgs.isEmpty()) {
            return Result.failure(IllegalStateException("Gadgetbridge is not installed on this device."))
        }
        return runCatching {
            for (pkg in pkgs) {
                val intent = Intent(ACTION_BLUETOOTH_CONNECT).apply {
                    setPackage(pkg)
                    addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                }
                context.sendBroadcast(intent)
            }
        }
    }

    fun sendNotification(
        context: Context,
        title: String,
        description: String,
        mode: GadgetbridgeIntentMode
    ): Result<Unit> {
        val pkgs = resolveAllTargetPackages(context)
        if (pkgs.isEmpty()) {
            return Result.failure(IllegalStateException("Gadgetbridge is not installed on this device."))
        }

        val cleanTitle = InputValidator.sanitizeSingleLine(title, InputValidator.MAX_TITLE_LENGTH)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter a valid notification title."))
        }
        val cleanBody = InputValidator.sanitizeMultiLine(description, InputValidator.MAX_DESCRIPTION_LENGTH)
            .ifBlank { cleanTitle }

        return runCatching {
            for (pkg in pkgs) {
                when (mode) {
                    GadgetbridgeIntentMode.CUSTOM_INTENT -> {
                        sendCustomNotificationIntent(context, pkg, cleanTitle, cleanBody)
                    }
                    GadgetbridgeIntentMode.PEBBLEKIT -> {
                        sendPebbleKitIntent(context, pkg, cleanTitle, cleanBody)
                    }
                    GadgetbridgeIntentMode.BOTH -> {
                        sendCustomNotificationIntent(context, pkg, cleanTitle, cleanBody)
                        sendPebbleKitIntent(context, pkg, cleanTitle, cleanBody)
                    }
                }
            }
        }
    }

    private fun sendCustomNotificationIntent(
        context: Context,
        pkg: String,
        title: String,
        body: String
    ) {
        val intent = Intent(ACTION_CUSTOM_NOTIFICATION).apply {
            setPackage(pkg)
            addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            putExtra("type", "GENERIC_SMS")
            putExtra("sender", title)
            putExtra("subject", title)
            putExtra("title", title)
            putExtra("body", body)
        }
        context.sendBroadcast(intent)
    }

    private fun sendPebbleKitIntent(
        context: Context,
        pkg: String,
        title: String,
        body: String
    ) {
        val notificationJson = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("title", title)
                    put("body", body)
                }
            )
        }.toString()

        val intent = Intent(ACTION_PEBBLE_SEND_NOTIFICATION).apply {
            setPackage(pkg)
            addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            putExtra("messageType", "PEBBLE_ALERT")
            putExtra("sender", "buzzit")
            putExtra("notificationData", notificationJson)
        }
        context.sendBroadcast(intent)
    }
}
