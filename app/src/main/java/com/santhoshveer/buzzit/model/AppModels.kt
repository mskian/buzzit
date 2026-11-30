package com.santhoshveer.buzzit.model

import androidx.compose.runtime.Immutable

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    AMOLED("amoled", "AMOLED");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class GadgetbridgeIntentMode(val key: String, val label: String, val subtitle: String) {
    CUSTOM_INTENT(
        "custom",
        "Custom",
        "Uses Gadgetbridge Debug Intent API (no phone notification needed)"
    ),
    PEBBLEKIT(
        "pebblekit",
        "PebbleKit",
        "Uses Gadgetbridge PebbleKit alert receiver"
    ),
    BOTH(
        "both",
        "Both",
        "Sends both Custom Debug & PebbleKit intents"
    );

    companion object {
        fun fromKey(key: String?): GadgetbridgeIntentMode =
            entries.firstOrNull { it.key == key } ?: CUSTOM_INTENT
    }
}

enum class ScheduleType(val key: String, val label: String) {
    DAILY("daily", "Every Day"),
    SELECTED_DAYS("days", "Selected Days"),
    SINGLE_DATE("date", "Single Date");

    companion object {
        fun fromKey(key: String?): ScheduleType =
            entries.firstOrNull { it.key == key } ?: DAILY
    }
}

enum class VibrationIntensity(
    val key: String,
    val label: String,
    val amplitude: Int,
    val pulses: Int,
    val pulseMs: Long,
    val gapMs: Long
) {
    MEDIUM("medium", "Medium", 185, 2, 200L, 140L),
    STRONG("strong", "Strong", 255, 3, 280L, 140L);

    fun toChannelTimings(): LongArray {
        val timings = LongArray(pulses * 2)
        for (i in 0 until pulses) {
            timings[i * 2] = if (i == 0) 0L else gapMs
            timings[i * 2 + 1] = pulseMs
        }
        return timings
    }

    companion object {
        fun fromKey(key: String?): VibrationIntensity =
            entries.firstOrNull { it.key == key } ?: MEDIUM
    }
}

enum class BridgeConnectionState(val label: String) {
    NOT_INSTALLED("Not Installed"),
    UNLINKED("Unlinked"),
    DISCONNECTED("Disconnected"),
    LINKED("Linked"),
    SENDING("Sending")
}

@Immutable
data class DeliveryStats(
    val totalSent: Long = 0L,
    val watchSent: Long = 0L,
    val phoneSent: Long = 0L,
    val lastSentAt: Long = 0L
)

@Immutable
data class LabAppSettings(
    val watchName: String = DEFAULT_WATCH_NAME,
    val bridgeLinked: Boolean = false,
    val watchConnected: Boolean = true,
    val phoneMirrorEnabled: Boolean = false,
    val intentMode: GadgetbridgeIntentMode = GadgetbridgeIntentMode.CUSTOM_INTENT,
    val testTitle: String = DEFAULT_TEST_TITLE,
    val testMessage: String = DEFAULT_TEST_MESSAGE,
    val testVibrationEnabled: Boolean = true,
    val testVibrationIntensity: VibrationIntensity = VibrationIntensity.MEDIUM,
    val updatedAt: Long = 0L
) {
    companion object {
        const val DEFAULT_WATCH_NAME = "Redmi Watch 5 Lite"
        const val DEFAULT_TEST_TITLE = "buzzit Watch Test"
        const val DEFAULT_TEST_MESSAGE = "Gadgetbridge custom notification is working."
    }
}

@Immutable
data class BuzzNotificationItem(
    val id: Long = 0L,
    val title: String,
    val description: String,
    val reminderEnabled: Boolean = true,
    val scheduleType: ScheduleType = ScheduleType.DAILY,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val reminderDateMillis: Long? = null,
    val reminderDaysMask: Int = ALL_DAYS_MASK,
    val vibrationEnabled: Boolean = false,
    val vibrationIntensity: VibrationIntensity = VibrationIntensity.MEDIUM,
    val createdAt: Long,
    val updatedAt: Long,
    val lastTriggeredAt: Long = 0L
) {
    companion object {
        const val ALL_DAYS_MASK = 0b1111111
    }
}

@Immutable
data class BridgeStatusSnapshot(
    val state: BridgeConnectionState = BridgeConnectionState.NOT_INSTALLED,
    val watchName: String = LabAppSettings.DEFAULT_WATCH_NAME,
    val gadgetbridgeInstalled: Boolean = false,
    val gadgetbridgeRunning: Boolean = false,
    val bluetoothEnabled: Boolean = true,
    val isLinked: Boolean = false,
    val isReadyToDeliver: Boolean = false,
    val phoneMirrorEnabled: Boolean = false,
    val intentMode: GadgetbridgeIntentMode = GadgetbridgeIntentMode.CUSTOM_INTENT,
    val testTitle: String = LabAppSettings.DEFAULT_TEST_TITLE,
    val testMessage: String = LabAppSettings.DEFAULT_TEST_MESSAGE,
    val testVibrationEnabled: Boolean = true,
    val testVibrationIntensity: VibrationIntensity = VibrationIntensity.MEDIUM,
    val sentCount: Long = 0L,
    val watchSentCount: Long = 0L,
    val phoneSentCount: Long = 0L,
    val lastSentAt: Long = 0L,
    val statusDetail: String = "Checking Gadgetbridge availability…"
)

@Immutable
data class PermissionSnapshot(
    val notificationsGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val batteryOptimizationIgnored: Boolean
) {
    val enabledCount: Int
        get() = listOf(notificationsGranted, exactAlarmGranted, batteryOptimizationIgnored).count { it }

    val progressFraction: Float
        get() = enabledCount / 3f
}
