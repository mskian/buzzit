package com.santhoshveer.buzzit

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.santhoshveer.buzzit.data.BackupManager
import com.santhoshveer.buzzit.data.BuzzRepository
import com.santhoshveer.buzzit.model.VibrationIntensity
import com.santhoshveer.buzzit.notifications.NotificationHelper
import com.santhoshveer.buzzit.ui.screens.AboutScreen
import com.santhoshveer.buzzit.ui.screens.BuzzScreen
import com.santhoshveer.buzzit.ui.screens.HomeScreen
import com.santhoshveer.buzzit.ui.screens.LabScreen
import com.santhoshveer.buzzit.ui.theme.BuzzItTheme
import com.santhoshveer.buzzit.util.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

private enum class BuzzTab(val label: String) {
    HOME("Home"),
    BUZZ("Buzz"),
    LAB("Lab"),
    ABOUT("About")
}

class MainActivity : ComponentActivity() {

    private lateinit var repository: BuzzRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        NotificationHelper.ensureChannels(applicationContext)
        repository = BuzzRepository(applicationContext)

        setContent {
            val themeMode by repository.themeMode.collectAsState()
            val dynamicColor by repository.dynamicColor.collectAsState()

            BuzzItTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor
            ) {
                BuzzItApp(repository = repository)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::repository.isInitialized) {
            repository.release()
        }
    }
}

@Composable
private fun BuzzItApp(repository: BuzzRepository) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var permissions by remember { mutableStateOf(PermissionHelper.snapshot(context)) }
    var isBridgeBusy by remember { mutableStateOf(false) }
    var isBackupBusy by remember { mutableStateOf(false) }
    var openNotifSettingsOnDeny by remember { mutableStateOf(false) }

    val bridgeStatus by repository.bridgeStatus.collectAsState()
    val pageItems by repository.pageItems.collectAsState()
    val currentPage by repository.currentPage.collectAsState()
    val totalCount by repository.totalCount.collectAsState()
    val enabledCount by repository.enabledCount.collectAsState()
    val isLoadingList by repository.isLoadingList.collectAsState()
    val themeMode by repository.themeMode.collectAsState()
    val dynamicColor by repository.dynamicColor.collectAsState()

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissions = PermissionHelper.snapshot(context)
                repository.refreshBridgeStatusAsync(resyncAlarms = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissions = PermissionHelper.snapshot(context)
        val shouldFallbackToSettings = openNotifSettingsOnDeny
        openNotifSettingsOnDeny = false
        if (shouldFallbackToSettings && !granted) {
            val opened = PermissionHelper.openNotificationSettings(context)
            if (!opened) showMessage("Open Android Settings → Apps → buzzit → Notifications.")
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBackupBusy = true
            try {
                val jsonRes = repository.exportBackupJson()
                jsonRes.onSuccess { json ->
                    val written = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(json.toByteArray(StandardCharsets.UTF_8))
                                out.flush()
                            } ?: error("Unable to open destination file.")
                        }
                    }
                    written.onSuccess { showMessage("Verified backup saved.") }
                        .onFailure { showMessage(it.message ?: "Backup write failed.") }
                }.onFailure {
                    showMessage(it.message ?: "Could not create backup.")
                }
            } finally {
                isBackupBusy = false
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBackupBusy = true
            try {
                val readResult = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val bytes = input.readBytes()
                            if (bytes.size > BackupManager.MAX_BACKUP_BYTES) {
                                error("Backup file exceeds 2 MB limit.")
                            }
                            String(bytes, StandardCharsets.UTF_8)
                        } ?: error("Unable to read selected file.")
                    }
                }
                readResult.onSuccess { raw ->
                    repository.restoreBackupJson(raw)
                        .onSuccess { msg -> showMessage(msg) }
                        .onFailure { showMessage(it.message ?: "Restore verification failed.") }
                }.onFailure {
                    showMessage(it.message ?: "Failed to open backup file.")
                }
            } finally {
                isBackupBusy = false
            }
        }
    }

    fun triggerTestBuzz(
        title: String,
        desc: String,
        vibEnabled: Boolean,
        vibInt: VibrationIntensity,
        persistTemplate: Boolean = false
    ) {
        if (!bridgeStatus.isReadyToDeliver) {
            showMessage(bridgeStatus.statusDetail)
            return
        }
        if (bridgeStatus.phoneMirrorEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PermissionHelper.hasNotificationPermission(context)
        ) {
            openNotifSettingsOnDeny = true
            PermissionHelper.markNotificationPrompted(context)
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        scope.launch {
            isBridgeBusy = true
            try {
                repository.sendTestBuzz(title, desc, vibEnabled, vibInt, persistAsLabTestTemplate = persistTemplate)
                    .onSuccess { showMessage(it) }
                    .onFailure { showMessage(it.message ?: "Test notification failed.") }
            } finally {
                isBridgeBusy = false
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar {
                BuzzTab.entries.forEachIndexed { idx, tab ->
                    NavigationBarItem(
                        selected = selectedTabIndex == idx,
                        onClick = { selectedTabIndex = idx },
                        icon = {
                            Icon(
                                imageVector = when (tab) {
                                    BuzzTab.HOME -> Icons.Rounded.Home
                                    BuzzTab.BUZZ -> Icons.Rounded.NotificationsActive
                                    BuzzTab.LAB -> Icons.Rounded.Science
                                    BuzzTab.ABOUT -> Icons.Rounded.Info
                                },
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            AnimatedContent(
                targetState = BuzzTab.entries[selectedTabIndex],
                transitionSpec = {
                    fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(140, easing = FastOutSlowInEasing))
                },
                label = "tab_content"
            ) { tab ->
                when (tab) {
                    BuzzTab.HOME -> HomeScreen(
                        bridgeStatus = bridgeStatus,
                        permissions = permissions,
                        totalBuzzCount = totalCount,
                        activeReminderCount = enabledCount,
                        isBusy = isBridgeBusy,
                        onTestNotificationClick = {
                            if (!bridgeStatus.isReadyToDeliver) {
                                showMessage(bridgeStatus.statusDetail)
                            } else {
                                if (bridgeStatus.phoneMirrorEnabled &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !PermissionHelper.hasNotificationPermission(context)
                                ) {
                                    openNotifSettingsOnDeny = true
                                    PermissionHelper.markNotificationPrompted(context)
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    scope.launch {
                                        isBridgeBusy = true
                                        try {
                                            repository.sendSavedHomeTestNotification()
                                                .onSuccess { showMessage(it) }
                                                .onFailure { showMessage(it.message ?: "Test notification failed.") }
                                        } finally {
                                            isBridgeBusy = false
                                        }
                                    }
                                }
                            }
                        },
                        onLinkBridgeClick = {
                            scope.launch {
                                isBridgeBusy = true
                                try {
                                    repository.linkBridge()
                                        .onSuccess { showMessage(it) }
                                        .onFailure { showMessage(it.message ?: "Unable to link bridge.") }
                                } finally {
                                    isBridgeBusy = false
                                }
                            }
                        },
                        onOpenGadgetbridgeClick = {
                            val err = repository.openGadgetbridge()
                            if (err != null) showMessage(err)
                        },
                        onOpenLabClick = { selectedTabIndex = BuzzTab.LAB.ordinal },
                        onOpenBuzzClick = { selectedTabIndex = BuzzTab.BUZZ.ordinal },
                        onOpenAboutClick = { selectedTabIndex = BuzzTab.ABOUT.ordinal }
                    )

                    BuzzTab.BUZZ -> BuzzScreen(
                        items = pageItems,
                        currentPage = currentPage,
                        totalCount = totalCount,
                        isLoadingList = isLoadingList,
                        isTestingBuzz = isBridgeBusy,
                        isBridgeReady = bridgeStatus.isReadyToDeliver,
                        bridgeStatusMessage = bridgeStatus.statusDetail,
                        onSaveBuzz = { id, title, desc, remEnabled, schedType, h, m, dMillis, dMask, vibEnabled, vibInt, onDone ->
                            if (remEnabled && bridgeStatus.phoneMirrorEnabled &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !PermissionHelper.hasNotificationPermission(context)
                            ) {
                                openNotifSettingsOnDeny = false
                                PermissionHelper.markNotificationPrompted(context)
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            scope.launch {
                                val res = repository.saveBuzz(
                                    id, title, desc, remEnabled, schedType,
                                    h, m, dMillis, dMask, vibEnabled, vibInt
                                )
                                res.onSuccess { msg ->
                                    onDone(null)
                                    showMessage(msg)
                                }.onFailure {
                                    onDone(it.message ?: "Could not save notification.")
                                }
                            }
                        },
                        onToggleReminder = { item, enabled ->
                            scope.launch {
                                repository.toggleReminder(item, enabled)
                                    .onSuccess { msg -> showMessage(msg) }
                                    .onFailure { showMessage(it.message ?: "Update failed.") }
                            }
                        },
                        onDeleteBuzz = { id ->
                            scope.launch {
                                repository.deleteBuzz(id)
                                    .onSuccess { showMessage("Buzz deleted.") }
                                    .onFailure { showMessage(it.message ?: "Delete failed.") }
                            }
                        },
                        onTestBuzz = { title, desc, vibEnabled, vibInt ->
                            triggerTestBuzz(title, desc, vibEnabled, vibInt, persistTemplate = false)
                        },
                        onTestVibrationOnly = { intensity ->
                            repository.testPhoneVibration(intensity)
                                .onSuccess { showMessage(it) }
                                .onFailure { showMessage(it.message ?: "Vibrator unavailable on this device.") }
                        },
                        onPageChange = { targetPage ->
                            scope.launch { repository.loadPage(targetPage) }
                        }
                    )

                    BuzzTab.LAB -> LabScreen(
                        bridgeStatus = bridgeStatus,
                        isBusy = isBridgeBusy,
                        onRefreshStatus = {
                            repository.refreshBridgeStatusAsync()
                            showMessage("Bridge status refreshed.")
                        },
                        onLinkBridge = {
                            scope.launch {
                                isBridgeBusy = true
                                try {
                                    repository.linkBridge()
                                        .onSuccess { showMessage(it) }
                                        .onFailure { showMessage(it.message ?: "Unable to link bridge.") }
                                } finally {
                                    isBridgeBusy = false
                                }
                            }
                        },
                        onUnlinkBridge = {
                            scope.launch {
                                isBridgeBusy = true
                                try {
                                    repository.unlinkBridge()
                                        .onSuccess { showMessage(it) }
                                        .onFailure { showMessage(it.message ?: "Unable to unlink bridge.") }
                                } finally {
                                    isBridgeBusy = false
                                }
                            }
                        },
                        onOpenGadgetbridge = {
                            val err = repository.openGadgetbridge()
                            if (err != null) showMessage(err)
                        },
                        onPhoneMirrorToggle = { enabled ->
                            scope.launch {
                                repository.setPhoneMirrorEnabled(enabled)
                                    .onSuccess { showMessage(it) }
                                    .onFailure { showMessage(it.message ?: "Could not update Phone Mirror setting.") }
                            }
                        },
                        onIntentModeChange = { mode ->
                            scope.launch {
                                repository.setIntentMode(mode)
                                    .onSuccess { showMessage("Saved ${mode.label} intent method.") }
                                    .onFailure { showMessage(it.message ?: "Could not save intent method.") }
                            }
                        },
                        onSaveWatchName = { raw, onDone ->
                            scope.launch {
                                repository.saveWatchName(raw)
                                    .onSuccess {
                                        onDone(null)
                                        showMessage("Watch display name saved.")
                                    }
                                    .onFailure { onDone(it.message ?: "Invalid watch name.") }
                            }
                        },
                        onSaveTestConfig = { title, msg, vibEnabled, intensity, onDone ->
                            scope.launch {
                                repository.saveTestNotificationSettings(title, msg, vibEnabled, intensity)
                                    .onSuccess {
                                        onDone(null)
                                        showMessage("Test notification saved.")
                                    }
                                    .onFailure { onDone(it.message ?: "Could not save test text.") }
                            }
                        },
                        onResetTestDefaults = {
                            scope.launch {
                                repository.resetTestNotificationDefaults()
                                    .onSuccess { showMessage("Restored default test notification text.") }
                                    .onFailure { showMessage(it.message ?: "Could not reset defaults.") }
                            }
                        },
                        onSendCustomTest = { title, desc, vibEnabled, vibInt ->
                            triggerTestBuzz(title, desc, vibEnabled, vibInt, persistTemplate = true)
                        },
                        onTestPhoneVibration = { intensity ->
                            repository.testPhoneVibration(intensity)
                                .onSuccess { showMessage(it) }
                                .onFailure { showMessage(it.message ?: "Vibrator unavailable on this device.") }
                        }
                    )

                    BuzzTab.ABOUT -> AboutScreen(
                        themeMode = themeMode,
                        dynamicColor = dynamicColor,
                        permissions = permissions,
                        isBackupBusy = isBackupBusy,
                        onThemeModeChange = { repository.setThemeMode(it) },
                        onDynamicColorChange = { repository.setDynamicColor(it) },
                        onManageNotificationsClick = {
                            if (PermissionHelper.shouldRequestRuntimeNotificationDialog(context)) {
                                PermissionHelper.markNotificationPrompted(context)
                                openNotifSettingsOnDeny = true
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                val opened = PermissionHelper.openNotificationSettings(context)
                                if (!opened) showMessage("Open Android Settings → Apps → buzzit → Notifications.")
                            }
                        },
                        onManageExactAlarmsClick = {
                            val opened = PermissionHelper.openExactAlarmSettings(context)
                            if (!opened) showMessage("Open Android Settings → Apps → buzzit → Alarms & reminders.")
                        },
                        onManageBatteryOptimizationClick = {
                            val opened = PermissionHelper.openBatteryOptimizationSettings(context)
                            if (!opened) showMessage("Open Android Settings → Apps → buzzit → Battery.")
                        },
                        onManageAutostartClick = {
                            val opened = PermissionHelper.openAutostartSettings(context)
                            if (!opened) showMessage("Open Settings → Apps → buzzit → Enable Autostart.")
                        },
                        onExportBackupClick = {
                            exportBackupLauncher.launch("buzzit-backup-v3.json")
                        },
                        onRestoreBackupClick = {
                            restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onClearAllDataConfirm = {
                            scope.launch {
                                isBackupBusy = true
                                try {
                                    repository.clearAllData()
                                        .onSuccess { showMessage("All app data cleared and reset.") }
                                        .onFailure { showMessage(it.message ?: "Failed to clear data.") }
                                } finally {
                                    isBackupBusy = false
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
