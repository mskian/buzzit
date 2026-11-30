package com.santhoshveer.buzzit.data

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.santhoshveer.buzzit.ble.GadgetbridgeBridge
import com.santhoshveer.buzzit.model.BridgeConnectionState
import com.santhoshveer.buzzit.model.BridgeStatusSnapshot
import com.santhoshveer.buzzit.model.BuzzNotificationItem
import com.santhoshveer.buzzit.model.GadgetbridgeIntentMode
import com.santhoshveer.buzzit.model.LabAppSettings
import com.santhoshveer.buzzit.model.ScheduleType
import com.santhoshveer.buzzit.model.ThemeMode
import com.santhoshveer.buzzit.model.VibrationIntensity
import com.santhoshveer.buzzit.notifications.BuzzReminderScheduler
import com.santhoshveer.buzzit.notifications.NotificationHelper
import com.santhoshveer.buzzit.notifications.PhoneHaptics
import com.santhoshveer.buzzit.util.InputValidator
import com.santhoshveer.buzzit.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class BuzzRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val db = BuzzDatabase.getInstance(appContext)
    @Volatile
    private var liveWatchConnected: Boolean = true
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val actionMutex = Mutex()
    private var receiverRegistered = false
    private var internalReceiverRegistered = false

    private val _themeMode = MutableStateFlow(ThemeMode.fromKey(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.key)))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(prefs.getBoolean(KEY_DYNAMIC_COLOR, true))
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _bridgeStatus = MutableStateFlow(BridgeStatusSnapshot())
    val bridgeStatus: StateFlow<BridgeStatusSnapshot> = _bridgeStatus.asStateFlow()

    private val _pageItems = MutableStateFlow<List<BuzzNotificationItem>>(emptyList())
    val pageItems: StateFlow<List<BuzzNotificationItem>> = _pageItems.asStateFlow()

    private val _currentPage = MutableStateFlow(0)
    val currentPage: StateFlow<Int> = _currentPage.asStateFlow()

    private val _totalCount = MutableStateFlow(0)
    val totalCount: StateFlow<Int> = _totalCount.asStateFlow()

    private val _enabledCount = MutableStateFlow(0)
    val enabledCount: StateFlow<Int> = _enabledCount.asStateFlow()

    private val _isLoadingList = MutableStateFlow(false)
    val isLoadingList: StateFlow<Boolean> = _isLoadingList.asStateFlow()

    private val connectionEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            repoScope.launch {
                actionMutex.withLock {
                    when (action) {
                        GadgetbridgeBridge.ACTION_BLUETOOTH_CONNECTED -> {
                            liveWatchConnected = true
                        }
                        GadgetbridgeBridge.ACTION_BLUETOOTH_DISCONNECTED,
                        GadgetbridgeBridge.ACTION_BLUETOOTH_DISCONNECT -> {
                            liveWatchConnected = false
                        }
                        BluetoothAdapter.ACTION_STATE_CHANGED -> {
                            val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                            when (btState) {
                                BluetoothAdapter.STATE_OFF,
                                BluetoothAdapter.STATE_TURNING_OFF -> liveWatchConnected = false
                                BluetoothAdapter.STATE_ON -> liveWatchConnected = true
                            }
                        }
                    }
                    syncBridgeStatusInternal()
                }
            }
        }
    }

    private val internalDeliveryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != BuzzReminderScheduler.ACTION_REMINDER_DELIVERED) return
            repoScope.launch {
                actionMutex.withLock {
                    syncBridgeStatusInternal()
                }
                loadPage(_currentPage.value)
            }
        }
    }

    init {
        registerConnectionMonitor()
        repoScope.launch {
            runCatching { migrateLegacyStorageToDatabase() }
            runCatching { syncBridgeStatusInternal() }
            runCatching { loadPage(0) }
            runCatching { BuzzReminderScheduler.syncNextAlarm(appContext) }
        }
    }

    private fun registerConnectionMonitor() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(GadgetbridgeBridge.ACTION_BLUETOOTH_CONNECTED)
            addAction(GadgetbridgeBridge.ACTION_BLUETOOTH_DISCONNECTED)
            addAction(GadgetbridgeBridge.ACTION_BLUETOOTH_DISCONNECT)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                connectionEventReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            receiverRegistered = true
        }
        if (!internalReceiverRegistered) {
            runCatching {
                ContextCompat.registerReceiver(
                    appContext,
                    internalDeliveryReceiver,
                    IntentFilter(BuzzReminderScheduler.ACTION_REMINDER_DELIVERED),
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                internalReceiverRegistered = true
            }
        }
    }

    private fun migrateLegacyStorageToDatabase() {
        runCatching {
            val legacySent = prefs.getInt(LEGACY_KEY_SENT_COUNT, 0).toLong()
            val legacyLast = prefs.getLong(LEGACY_KEY_LAST_SENT_AT, 0L)
            if (legacySent > 0L || legacyLast > 0L) {
                db.seedDeliveryStatsIfEmpty(legacySent, legacyLast)
            }

            val hasLegacySettings = prefs.contains(LEGACY_KEY_WATCH_NAME) ||
                prefs.contains(LEGACY_KEY_BRIDGE_LINKED) ||
                prefs.contains(LEGACY_KEY_INTENT_MODE)
            if (hasLegacySettings) {
                db.seedSettingsIfDefault(
                    legacyWatchName = prefs.getString(LEGACY_KEY_WATCH_NAME, null),
                    legacyLinked = prefs.getBoolean(LEGACY_KEY_BRIDGE_LINKED, false),
                    legacyIntentKey = prefs.getString(LEGACY_KEY_INTENT_MODE, null)
                )
            }

            if (hasLegacySettings ||
                prefs.contains(LEGACY_KEY_SENT_COUNT) ||
                prefs.contains(LEGACY_KEY_LAST_SENT_AT) ||
                prefs.contains(LEGACY_KEY_PHONE_MIRROR)
            ) {
                prefs.edit()
                    .remove(LEGACY_KEY_WATCH_NAME)
                    .remove(LEGACY_KEY_BRIDGE_LINKED)
                    .remove(LEGACY_KEY_INTENT_MODE)
                    .remove(LEGACY_KEY_PHONE_MIRROR)
                    .remove(LEGACY_KEY_SENT_COUNT)
                    .remove(LEGACY_KEY_LAST_SENT_AT)
                    .apply()
            }
        }
    }

    fun refreshBridgeStatusAsync(resyncAlarms: Boolean = false) {
        repoScope.launch {
            if (resyncAlarms) {
                runCatching { BuzzReminderScheduler.syncNextAlarm(appContext) }
            }
            actionMutex.withLock {
                syncBridgeStatusInternal()
            }
        }
    }

    private fun syncBridgeStatusInternal() {
        val health = GadgetbridgeBridge.inspectHealth(appContext)
        var settings = db.getAppSettings()

        if (!health.installed && settings.bridgeLinked) {
            settings = db.saveAppSettings(settings.copy(bridgeLinked = false, watchConnected = false))
        }

        val stats = db.getDeliveryStats()

        val state: BridgeConnectionState
        val detail: String
        val readyToDeliver: Boolean

        when {
            !health.installed -> {
                state = BridgeConnectionState.NOT_INSTALLED
                detail = "Install Gadgetbridge to link and send custom watch alerts."
                readyToDeliver = false
            }
            !settings.bridgeLinked -> {
                state = BridgeConnectionState.UNLINKED
                detail = "Unlinked. Tap Link Bridge in Lab before sending notifications."
                readyToDeliver = false
            }
            !health.bluetoothEnabled -> {
                state = BridgeConnectionState.DISCONNECTED
                detail = "Bluetooth is turned off. Turn on Bluetooth and reconnect in Gadgetbridge."
                readyToDeliver = settings.phoneMirrorEnabled
            }
            !health.running -> {
                state = BridgeConnectionState.DISCONNECTED
                detail = "Gadgetbridge is closed. Open Gadgetbridge and reconnect your watch."
                readyToDeliver = settings.phoneMirrorEnabled
            }
            !liveWatchConnected -> {
                state = BridgeConnectionState.DISCONNECTED
                detail = "Watch disconnected in Gadgetbridge. Reconnect your watch and tap Link Bridge."
                readyToDeliver = settings.phoneMirrorEnabled
            }
            else -> {
                state = BridgeConnectionState.LINKED
                detail = if (settings.phoneMirrorEnabled) {
                    "Linked • Sending phone notifications via buzzit."
                } else {
                    "Linked • Sending directly via Gadgetbridge (${settings.intentMode.label} intent)."
                }
                readyToDeliver = true
            }
        }

        _bridgeStatus.value = BridgeStatusSnapshot(
            state = state,
            watchName = settings.watchName,
            gadgetbridgeInstalled = health.installed,
            gadgetbridgeRunning = health.running,
            bluetoothEnabled = health.bluetoothEnabled,
            isLinked = health.installed && settings.bridgeLinked,
            isReadyToDeliver = readyToDeliver,
            phoneMirrorEnabled = settings.phoneMirrorEnabled,
            intentMode = settings.intentMode,
            testTitle = settings.testTitle,
            testMessage = settings.testMessage,
            testVibrationEnabled = settings.testVibrationEnabled,
            testVibrationIntensity = settings.testVibrationIntensity,
            sentCount = stats.totalSent,
            watchSentCount = stats.watchSent,
            phoneSentCount = stats.phoneSent,
            lastSentAt = stats.lastSentAt,
            statusDetail = detail
        )
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME, mode.key).apply()
    }

    fun setDynamicColor(enabled: Boolean) {
        _dynamicColor.value = enabled
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
    }

    suspend fun setPhoneMirrorEnabled(enabled: Boolean): Result<String> = withContext(Dispatchers.IO) {
        actionMutex.withLock {
            runCatching {
                val current = db.getAppSettings()
                db.saveAppSettings(current.copy(phoneMirrorEnabled = enabled))
                syncBridgeStatusInternal()
                if (enabled) {
                    "Phone Mirror enabled — alerts will send as phone notifications via buzzit."
                } else {
                    "Phone Mirror disabled — alerts will send directly via Gadgetbridge Intent API."
                }
            }
        }
    }

    suspend fun setIntentMode(mode: GadgetbridgeIntentMode): Result<Unit> = withContext(Dispatchers.IO) {
        actionMutex.withLock {
            runCatching {
                val current = db.getAppSettings()
                db.saveAppSettings(current.copy(intentMode = mode))
                syncBridgeStatusInternal()
            }
        }
    }

    suspend fun saveWatchName(rawName: String): Result<Unit> = withContext(Dispatchers.IO) {
        val err = InputValidator.validateWatchName(rawName)
        if (err != null) return@withContext Result.failure(IllegalArgumentException(err))
        val clean = InputValidator.sanitizeSingleLine(rawName, InputValidator.MAX_WATCH_NAME_LENGTH)
            .ifEmpty { LabAppSettings.DEFAULT_WATCH_NAME }
        actionMutex.withLock {
            runCatching {
                val current = db.getAppSettings()
                db.saveAppSettings(current.copy(watchName = clean))
                syncBridgeStatusInternal()
            }
        }
    }

    suspend fun saveTestNotificationSettings(
        rawTitle: String,
        rawMessage: String,
        vibrationEnabled: Boolean,
        intensity: VibrationIntensity
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val err = InputValidator.validateTestNotification(rawTitle, rawMessage)
        if (err != null) return@withContext Result.failure(IllegalArgumentException(err))
        val cleanTitle = InputValidator.sanitizeSingleLine(rawTitle, InputValidator.MAX_TITLE_LENGTH)
            .ifEmpty { LabAppSettings.DEFAULT_TEST_TITLE }
        val cleanMsg = InputValidator.sanitizeMultiLine(rawMessage, InputValidator.MAX_DESCRIPTION_LENGTH)
            .ifEmpty { LabAppSettings.DEFAULT_TEST_MESSAGE }

        actionMutex.withLock {
            runCatching {
                val current = db.getAppSettings()
                db.saveAppSettings(
                    current.copy(
                        testTitle = cleanTitle,
                        testMessage = cleanMsg,
                        testVibrationEnabled = vibrationEnabled,
                        testVibrationIntensity = intensity
                    )
                )
                syncBridgeStatusInternal()
            }
        }
    }

    suspend fun resetTestNotificationDefaults(): Result<Unit> = withContext(Dispatchers.IO) {
        actionMutex.withLock {
            runCatching {
                val current = db.getAppSettings()
                db.saveAppSettings(
                    current.copy(
                        testTitle = LabAppSettings.DEFAULT_TEST_TITLE,
                        testMessage = LabAppSettings.DEFAULT_TEST_MESSAGE,
                        testVibrationEnabled = true,
                        testVibrationIntensity = VibrationIntensity.MEDIUM
                    )
                )
                syncBridgeStatusInternal()
            }
        }
    }

    fun openGadgetbridge(): String? {
        return GadgetbridgeBridge.openGadgetbridge(appContext).fold(
            onSuccess = { null },
            onFailure = { it.message ?: "Unable to open Gadgetbridge." }
        )
    }

    fun testPhoneVibration(intensity: VibrationIntensity): Result<String> {
        val ok = PhoneHaptics.vibrate(appContext, intensity)
        return if (ok) {
            Result.success("Testing ${intensity.label} phone vibration.")
        } else {
            Result.failure(IllegalStateException("Phone vibration motor is unavailable or disabled."))
        }
    }

    suspend fun linkBridge(): Result<String> = withContext(Dispatchers.IO) {
        actionMutex.withLock {
            val health = GadgetbridgeBridge.inspectHealth(appContext)
            if (!health.installed) {
                syncBridgeStatusInternal()
                return@withLock Result.failure(
                    IllegalStateException("Gadgetbridge is not installed on this device.")
                )
            }
            if (!health.bluetoothEnabled) {
                syncBridgeStatusInternal()
                return@withLock Result.failure(
                    IllegalStateException("Bluetooth is turned off. Turn on Bluetooth first.")
                )
            }
            if (!health.running) {
                syncBridgeStatusInternal()
                return@withLock Result.failure(
                    IllegalStateException("Gadgetbridge is closed. Open Gadgetbridge first, then tap Link Bridge.")
                )
            }

            _bridgeStatus.update {
                it.copy(
                    state = BridgeConnectionState.SENDING,
                    statusDetail = "Linking with Gadgetbridge…"
                )
            }
            val res = GadgetbridgeBridge.requestReconnect(appContext)
            delay(200L)
            if (res.isSuccess) {
                val current = db.getAppSettings()
                liveWatchConnected = true
                db.saveAppSettings(current.copy(bridgeLinked = true, watchConnected = true))
                BuzzReminderScheduler.syncNextAlarm(appContext)
                syncBridgeStatusInternal()
                Result.success("Gadgetbridge bridge linked.")
            } else {
                syncBridgeStatusInternal()
                Result.failure(res.exceptionOrNull() ?: IllegalStateException("Could not link Gadgetbridge."))
            }
        }
    }

    suspend fun unlinkBridge(): Result<String> = withContext(Dispatchers.IO) {
        actionMutex.withLock {
            runCatching {
                val current = db.getAppSettings()
                db.saveAppSettings(current.copy(bridgeLinked = false))
                syncBridgeStatusInternal()
                "Bridge unlinked. Notifications are paused until you link again."
            }
        }
    }

    suspend fun sendSavedHomeTestNotification(): Result<String> = withContext(Dispatchers.IO) {
        val settings = db.getAppSettings()
        val safeTitle = settings.testTitle.ifBlank { LabAppSettings.DEFAULT_TEST_TITLE }
        val safeMsg = settings.testMessage.ifBlank { LabAppSettings.DEFAULT_TEST_MESSAGE }
        sendTestBuzz(
            title = safeTitle,
            description = safeMsg,
            vibrationEnabled = settings.testVibrationEnabled,
            intensity = settings.testVibrationIntensity,
            persistAsLabTestTemplate = false
        )
    }

    suspend fun sendTestBuzz(
        title: String,
        description: String,
        vibrationEnabled: Boolean,
        intensity: VibrationIntensity,
        persistAsLabTestTemplate: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        if (InputValidator.containsUnsafeMarkup(title) || InputValidator.containsUnsafeMarkup(description)) {
            return@withContext Result.failure(
                IllegalArgumentException("HTML tags, scripts, or unsafe links are not allowed.")
            )
        }
        val cleanTitle = InputValidator.sanitizeSingleLine(title, InputValidator.MAX_TITLE_LENGTH)
        if (cleanTitle.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a valid notification title first."))
        }
        val cleanDesc = InputValidator.sanitizeMultiLine(description, InputValidator.MAX_DESCRIPTION_LENGTH)
            .ifEmpty { if (persistAsLabTestTemplate) LabAppSettings.DEFAULT_TEST_MESSAGE else cleanTitle }

        actionMutex.withLock {
            val health = GadgetbridgeBridge.inspectHealth(appContext)
            var settings = db.getAppSettings()

            if (persistAsLabTestTemplate) {
                settings = db.saveAppSettings(
                    settings.copy(
                        testTitle = cleanTitle,
                        testMessage = cleanDesc,
                        testVibrationEnabled = vibrationEnabled,
                        testVibrationIntensity = intensity
                    )
                )
            }

            if (!health.installed) {
                if (settings.bridgeLinked) {
                    db.saveAppSettings(settings.copy(bridgeLinked = false, watchConnected = false))
                }
                syncBridgeStatusInternal()
                return@withLock Result.failure(
                    IllegalStateException("Gadgetbridge is not installed. Install and link it in Lab first.")
                )
            }

            if (!settings.bridgeLinked) {
                syncBridgeStatusInternal()
                return@withLock Result.failure(
                    IllegalStateException("Gadgetbridge is unlinked. Tap Link Bridge in Lab before sending notifications.")
                )
            }

            if (settings.phoneMirrorEnabled) {
                if (!PermissionHelper.hasNotificationPermission(appContext)) {
                    syncBridgeStatusInternal()
                    return@withLock Result.failure(
                        IllegalStateException("Notifications are disabled. Allow Notifications in About to use Phone Mirror.")
                    )
                }

                _bridgeStatus.update {
                    it.copy(
                        state = BridgeConnectionState.SENDING,
                        statusDetail = "Sending phone notification via buzzit…"
                    )
                }

                val postedPhone = NotificationHelper.postBuzzNotification(
                    context = appContext,
                    notificationId = (29000 + (System.currentTimeMillis() % 900L)).toInt(),
                    title = cleanTitle,
                    description = cleanDesc,
                    vibrationEnabled = vibrationEnabled,
                    intensity = intensity,
                    triggerHapticsDirectly = false
                )

                if (vibrationEnabled) {
                    delay(80L)
                    PhoneHaptics.vibrate(appContext, intensity)
                } else {
                    delay(140L)
                }

                if (postedPhone) {
                    db.recordDelivery(
                        totalDelta = 1,
                        watchDelta = 0,
                        phoneDelta = 1,
                        timestampMillis = System.currentTimeMillis()
                    )
                    syncBridgeStatusInternal()
                    val vibNote = if (vibrationEnabled) " • ${intensity.label} buzz" else ""
                    return@withLock Result.success("Phone notification sent via buzzit$vibNote")
                } else {
                    syncBridgeStatusInternal()
                    return@withLock Result.failure(
                        IllegalStateException("Could not post phone notification. Check notification permission in About.")
                    )
                }
            } else {
                if (!health.bluetoothEnabled) {
                    syncBridgeStatusInternal()
                    return@withLock Result.failure(
                        IllegalStateException("Bluetooth is turned off. Turn on Bluetooth and reconnect in Gadgetbridge.")
                    )
                }
                if (!health.running) {
                    syncBridgeStatusInternal()
                    return@withLock Result.failure(
                        IllegalStateException("Gadgetbridge is closed. Open Gadgetbridge and reconnect your watch.")
                    )
                }
                if (!liveWatchConnected) {
                    syncBridgeStatusInternal()
                    return@withLock Result.failure(
                        IllegalStateException("Watch disconnected in Gadgetbridge. Reconnect your watch and tap Link Bridge.")
                    )
                }

                _bridgeStatus.update {
                    it.copy(
                        state = BridgeConnectionState.SENDING,
                        statusDetail = "Sending via Gadgetbridge Intent API…"
                    )
                }

                val gbResult = GadgetbridgeBridge.sendNotification(
                    context = appContext,
                    title = cleanTitle,
                    description = cleanDesc,
                    mode = settings.intentMode
                )

                if (vibrationEnabled && gbResult.isSuccess) {
                    delay(60L)
                    PhoneHaptics.vibrate(appContext, intensity)
                } else {
                    delay(140L)
                }

                if (gbResult.isSuccess) {
                    db.recordDelivery(
                        totalDelta = 1,
                        watchDelta = 1,
                        phoneDelta = 0,
                        timestampMillis = System.currentTimeMillis()
                    )
                    syncBridgeStatusInternal()
                    val vibNote = if (vibrationEnabled) " • ${intensity.label} buzz" else ""
                    return@withLock Result.success("Sent to ${settings.watchName} via Gadgetbridge Intent$vibNote")
                } else {
                    syncBridgeStatusInternal()
                    return@withLock Result.failure(
                        gbResult.exceptionOrNull()
                            ?: IllegalStateException("Failed to send Gadgetbridge intent.")
                    )
                }
            }
        }
    }

    suspend fun loadPage(requestedPage: Int) = withContext(Dispatchers.IO) {
        _isLoadingList.value = true
        try {
            val total = db.countAll()
            val enabled = db.countEnabled()
            val totalPages = ((total + PAGE_SIZE - 1) / PAGE_SIZE).coerceAtLeast(1)
            val safePage = requestedPage.coerceIn(0, totalPages - 1)
            val items = db.getPage(PAGE_SIZE, safePage * PAGE_SIZE)
            _totalCount.value = total
            _enabledCount.value = enabled
            _currentPage.value = safePage
            _pageItems.value = items
        } finally {
            _isLoadingList.value = false
        }
    }

    suspend fun saveBuzz(
        id: Long,
        title: String,
        description: String,
        reminderEnabled: Boolean,
        scheduleType: ScheduleType,
        hour: Int,
        minute: Int,
        reminderDateMillis: Long?,
        reminderDaysMask: Int,
        vibrationEnabled: Boolean,
        vibrationIntensity: VibrationIntensity
    ): Result<String> = withContext(Dispatchers.IO) {
        val error = InputValidator.validateBuzzInput(
            title, description, reminderEnabled, scheduleType, hour, minute,
            reminderDateMillis, reminderDaysMask,
            requireFutureDate = reminderEnabled && scheduleType == ScheduleType.SINGLE_DATE
        )
        if (error != null) return@withContext Result.failure(IllegalArgumentException(error))

        val now = System.currentTimeMillis()
        val item = BuzzNotificationItem(
            id = id,
            title = InputValidator.sanitizeSingleLine(title, InputValidator.MAX_TITLE_LENGTH),
            description = InputValidator.sanitizeMultiLine(description, InputValidator.MAX_DESCRIPTION_LENGTH),
            reminderEnabled = reminderEnabled,
            scheduleType = scheduleType,
            reminderHour = hour.coerceIn(0, 23),
            reminderMinute = minute.coerceIn(0, 59),
            reminderDateMillis = if (scheduleType == ScheduleType.SINGLE_DATE) reminderDateMillis else null,
            reminderDaysMask = reminderDaysMask and BuzzNotificationItem.ALL_DAYS_MASK,
            vibrationEnabled = vibrationEnabled,
            vibrationIntensity = vibrationIntensity,
            createdAt = now,
            updatedAt = now,
            lastTriggeredAt = 0L
        )

        actionMutex.withLock {
            runCatching {
                if (id == 0L) db.insert(item) else db.update(item)
                val scheduleRes = BuzzReminderScheduler.syncNextAlarm(appContext)
                loadPage(if (id == 0L) 0 else _currentPage.value)
                val verb = if (id == 0L) "Buzz saved" else "Buzz updated"
                val itemNext = BuzzReminderScheduler.nextTriggerMillis(item, now)
                if (reminderEnabled && itemNext != null) {
                    val timeLabel = InputValidator.formatTriggerTime(itemNext)
                    if (scheduleRes.exactAlarmUsed) {
                        "$verb • Scheduled for $timeLabel"
                    } else {
                        "$verb • Scheduled ~$timeLabel (allow Alarms in About for exact timing)"
                    }
                } else {
                    "$verb."
                }
            }
        }
    }

    suspend fun toggleReminder(item: BuzzNotificationItem, enabled: Boolean): Result<String> =
        withContext(Dispatchers.IO) {
            if (enabled && item.scheduleType == ScheduleType.SINGLE_DATE) {
                val dateMs = item.reminderDateMillis
                if (dateMs == null || InputValidator.combineDateAndTime(dateMs, item.reminderHour, item.reminderMinute) <= System.currentTimeMillis() + 5_000L) {
                    return@withContext Result.failure(
                        IllegalArgumentException("This single-date reminder is in the past. Tap Edit to pick a future date/time.")
                    )
                }
            }
            actionMutex.withLock {
                runCatching {
                    val now = System.currentTimeMillis()
                    db.setReminderEnabled(item.id, enabled, now)
                    BuzzReminderScheduler.syncNextAlarm(appContext)
                    loadPage(_currentPage.value)
                    if (enabled) {
                        val nextMs = BuzzReminderScheduler.nextTriggerMillis(
                            item.copy(reminderEnabled = true, lastTriggeredAt = 0L),
                            now
                        )
                        if (nextMs != null) "Reminder enabled • Next at ${InputValidator.formatTriggerTime(nextMs)}"
                        else "Reminder enabled."
                    } else {
                        "Reminder paused."
                    }
                }
            }
        }

    suspend fun deleteBuzz(id: Long): Result<Unit> = withContext(Dispatchers.IO) {
        actionMutex.withLock {
            runCatching {
                db.deleteById(id)
                BuzzReminderScheduler.syncNextAlarm(appContext)
                loadPage(_currentPage.value)
            }
        }
    }

    suspend fun exportBackupJson(): Result<String> = withContext(Dispatchers.IO) {
        actionMutex.withLock {
            runCatching {
                BackupManager.createBackupJson(
                    items = db.getAll(),
                    settings = db.getAppSettings()
                )
            }
        }
    }

    suspend fun restoreBackupJson(rawJson: String): Result<String> = withContext(Dispatchers.IO) {
        val parsed = BackupManager.parseAndVerifyBackup(rawJson)
        parsed.fold(
            onSuccess = { backup ->
                actionMutex.withLock {
                    runCatching {
                        val gbInstalled = GadgetbridgeBridge.isInstalled(appContext)
                        db.restoreAtomically(
                            items = backup.items,
                            restoredSettings = backup.settings,
                            keepCurrentLinkState = gbInstalled
                        )
                        BuzzReminderScheduler.syncNextAlarm(appContext)
                        syncBridgeStatusInternal()
                        loadPage(0)
                        if (backup.settings != null) {
                            "Restored ${backup.items.size} alerts and watch settings."
                        } else {
                            "Restored ${backup.items.size} buzz alerts."
                        }
                    }
                }
            },
            onFailure = { Result.failure(it) }
        )
    }

    suspend fun clearAllData(): Result<Unit> = withContext(Dispatchers.IO) {
        actionMutex.withLock {
            runCatching {
                BuzzReminderScheduler.cancelScheduledAlarm(appContext)
                NotificationHelper.cancelAll(appContext)
                db.clearAll()
                prefs.edit()
                    .remove(LEGACY_KEY_WATCH_NAME)
                    .remove(LEGACY_KEY_BRIDGE_LINKED)
                    .remove(LEGACY_KEY_INTENT_MODE)
                    .remove(LEGACY_KEY_PHONE_MIRROR)
                    .remove(LEGACY_KEY_SENT_COUNT)
                    .remove(LEGACY_KEY_LAST_SENT_AT)
                    .apply()
                syncBridgeStatusInternal()
                loadPage(0)
            }
        }
    }

    fun release() {
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(connectionEventReceiver) }
            receiverRegistered = false
        }
        if (internalReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(internalDeliveryReceiver) }
            internalReceiverRegistered = false
        }
        repoScope.cancel()
    }

    companion object {
        const val PAGE_SIZE = 2
        const val PREFS_NAME = "buzzit_prefs"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val LEGACY_KEY_WATCH_NAME = "watch_name"
        private const val LEGACY_KEY_BRIDGE_LINKED = "bridge_linked"
        private const val LEGACY_KEY_INTENT_MODE = "intent_mode"
        private const val LEGACY_KEY_PHONE_MIRROR = "phone_mirror"
        private const val LEGACY_KEY_SENT_COUNT = "sent_count"
        private const val LEGACY_KEY_LAST_SENT_AT = "last_sent_at"
    }
}
