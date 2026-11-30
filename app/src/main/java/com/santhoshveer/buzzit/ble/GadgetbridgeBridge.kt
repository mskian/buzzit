package com.santhoshveer.buzzit.ble

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.santhoshveer.buzzit.model.GadgetbridgeIntentMode
import com.santhoshveer.buzzit.util.InputValidator
import org.json.JSONArray
import org.json.JSONObject

data class GadgetbridgeHealth(
    val installed: Boolean,
    val running: Boolean,
    val bluetoothEnabled: Boolean,
    val hasActiveReceivers: Boolean
)

object GadgetbridgeBridge {

    const val ACTION_BLUETOOTH_CONNECT = "nodomain.freeyourgadget.gadgetbridge.BLUETOOTH_CONNECT"
    const val ACTION_BLUETOOTH_CONNECTED = "nodomain.freeyourgadget.gadgetbridge.BLUETOOTH_CONNECTED"
    const val ACTION_BLUETOOTH_DISCONNECTED = "nodomain.freeyourgadget.gadgetbridge.BLUETOOTH_DISCONNECTED"
    const val ACTION_BLUETOOTH_DISCONNECT = "nodomain.freeyourgadget.gadgetbridge.BLUETOOTH_DISCONNECT"

    private const val ACTION_CUSTOM_NOTIFICATION = "nodomain.freeyourgadget.gadgetbridge.command.DEBUG_SEND_NOTIFICATION"
    private const val ACTION_PEBBLE_SEND_NOTIFICATION = "com.getpebble.action.SEND_NOTIFICATION"

    private val KNOWN_PACKAGES = listOf(
        "nodomain.freeyourgadget.gadgetbridge",
        "nodomain.freeyourgadget.gadgetbridge.nightly",
        "nodomain.freeyourgadget.gadgetbridge.debug",
        "com.espruino.gadgetbridge.banglejs"
    )

    fun isBluetoothEnabled(context: Context): Boolean {
        return runCatching {
            val mgr = context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = mgr?.adapter
            adapter == null || adapter.isEnabled
        }.getOrDefault(true)
    }

    fun inspectHealth(context: Context): GadgetbridgeHealth {
        val pkgs = resolveAllTargetPackages(context)
        val btOn = isBluetoothEnabled(context)
        if (pkgs.isEmpty()) {
            return GadgetbridgeHealth(
                installed = false,
                running = false,
                bluetoothEnabled = btOn,
                hasActiveReceivers = false
            )
        }
        val pm = context.packageManager
        var anyNotStopped = false
        for (pkg in pkgs) {
            val appInfo = getApplicationInfo(pm, pkg)
            if (appInfo != null && appInfo.enabled) {
                val stopped = (appInfo.flags and ApplicationInfo.FLAG_STOPPED) != 0
                if (!stopped) {
                    anyNotStopped = true
                    break
                }
            }
        }
        val hasReceivers = queryPackageReceiversCount(pm, pkgs) > 0
        return GadgetbridgeHealth(
            installed = true,
            running = anyNotStopped,
            bluetoothEnabled = btOn,
            hasActiveReceivers = hasReceivers
        )
    }

    fun isInstalled(context: Context): Boolean = resolveAllTargetPackages(context).isNotEmpty()

    private fun resolveAllTargetPackages(context: Context): List<String> {
        val pm = context.packageManager
        val found = LinkedHashSet<String>()
        for (pkg in KNOWN_PACKAGES) {
            val info = getApplicationInfo(pm, pkg)
            if (info != null && info.enabled) found.add(pkg)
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
                    val appInfo = getApplicationInfo(pm, pkg)
                    if (appInfo != null && appInfo.enabled) {
                        found.add(pkg)
                    }
                }
            }
        }
        return found.toList()
    }

    private fun getApplicationInfo(pm: PackageManager, pkg: String): ApplicationInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
            }
        }.getOrNull()
    }

    private fun queryPackageReceiversCount(pm: PackageManager, pkgs: List<String>): Int {
        var count = 0
        for (pkg in pkgs) {
            for (act in listOf(ACTION_CUSTOM_NOTIFICATION, ACTION_PEBBLE_SEND_NOTIFICATION, ACTION_BLUETOOTH_CONNECT)) {
                val list = runCatching {
                    val probe = Intent(act).setPackage(pkg)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.queryBroadcastReceivers(probe, PackageManager.ResolveInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.queryBroadcastReceivers(probe, 0)
                    }
                }.getOrDefault(emptyList())
                count += list.size
            }
        }
        return count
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
        val health = inspectHealth(context)
        if (!health.installed) {
            return Result.failure(IllegalStateException("Gadgetbridge is not installed on this device."))
        }
        if (!health.bluetoothEnabled) {
            return Result.failure(IllegalStateException("Bluetooth is turned off. Turn on Bluetooth first."))
        }
        if (!health.running) {
            return Result.failure(IllegalStateException("Gadgetbridge is closed. Open Gadgetbridge first, then tap Link Bridge."))
        }
        val pkgs = resolveAllTargetPackages(context)
        return runCatching {
            for (pkg in pkgs) {
                val intent = Intent(ACTION_BLUETOOTH_CONNECT).apply {
                    setPackage(pkg)
                    addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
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
        val health = inspectHealth(context)
        if (!health.installed) {
            return Result.failure(IllegalStateException("Gadgetbridge is not installed on this device."))
        }
        if (!health.bluetoothEnabled) {
            return Result.failure(IllegalStateException("Bluetooth is off. Turn on Bluetooth and reconnect in Gadgetbridge."))
        }
        if (!health.running) {
            return Result.failure(IllegalStateException("Gadgetbridge is closed. Open Gadgetbridge and reconnect your watch."))
        }

        val cleanTitle = InputValidator.sanitizeSingleLine(title, InputValidator.MAX_TITLE_LENGTH)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter a valid notification title."))
        }
        val cleanBody = InputValidator.sanitizeMultiLine(description, InputValidator.MAX_DESCRIPTION_LENGTH)
            .ifBlank { cleanTitle }

        val pkgs = resolveAllTargetPackages(context)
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
            addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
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
            addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            putExtra("messageType", "PEBBLE_ALERT")
            putExtra("sender", "buzzit")
            putExtra("notificationData", notificationJson)
        }
        context.sendBroadcast(intent)
    }
}
