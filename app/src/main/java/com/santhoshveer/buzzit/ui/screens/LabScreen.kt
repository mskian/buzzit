package com.santhoshveer.buzzit.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.santhoshveer.buzzit.model.BridgeConnectionState
import com.santhoshveer.buzzit.model.BridgeStatusSnapshot
import com.santhoshveer.buzzit.model.GadgetbridgeIntentMode
import com.santhoshveer.buzzit.model.VibrationIntensity
import com.santhoshveer.buzzit.ui.components.ExpressiveLoadingSpinner
import com.santhoshveer.buzzit.ui.components.ExpressiveWavyLoadingBar
import com.santhoshveer.buzzit.util.InputValidator

@Composable
fun LabScreen(
    bridgeStatus: BridgeStatusSnapshot,
    isBusy: Boolean,
    onRefreshStatus: () -> Unit,
    onLinkBridge: () -> Unit,
    onUnlinkBridge: () -> Unit,
    onOpenGadgetbridge: () -> Unit,
    onIntentModeChange: (GadgetbridgeIntentMode) -> Unit,
    onSaveWatchName: (String, (String?) -> Unit) -> Unit,
    onSaveTestConfig: (String, String, Boolean, VibrationIntensity, (String?) -> Unit) -> Unit,
    onResetTestDefaults: () -> Unit,
    onSendCustomTest: (String, String, Boolean, VibrationIntensity) -> Unit,
    onTestPhoneVibration: (VibrationIntensity) -> Unit
) {
    var watchNameInput by rememberSaveable { mutableStateOf(bridgeStatus.watchName) }
    var watchNameError by rememberSaveable { mutableStateOf<String?>(null) }

    var testTitle by rememberSaveable { mutableStateOf(bridgeStatus.testTitle) }
    var testMessage by rememberSaveable { mutableStateOf(bridgeStatus.testMessage) }
    var testVibrationEnabled by rememberSaveable { mutableStateOf(bridgeStatus.testVibrationEnabled) }
    var testVibrationKey by rememberSaveable { mutableStateOf(bridgeStatus.testVibrationIntensity.key) }
    var testFormError by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(bridgeStatus.watchName) {
        watchNameInput = bridgeStatus.watchName
        watchNameError = null
    }
    LaunchedEffect(
        bridgeStatus.testTitle,
        bridgeStatus.testMessage,
        bridgeStatus.testVibrationEnabled,
        bridgeStatus.testVibrationIntensity
    ) {
        testTitle = bridgeStatus.testTitle
        testMessage = bridgeStatus.testMessage
        testVibrationEnabled = bridgeStatus.testVibrationEnabled
        testVibrationKey = bridgeStatus.testVibrationIntensity.key
        testFormError = null
    }

    val selectedIntensity = VibrationIntensity.fromKey(testVibrationKey)
    val isSending = isBusy || bridgeStatus.state == BridgeConnectionState.SENDING
    val isLinked = bridgeStatus.isLinked && bridgeStatus.state == BridgeConnectionState.LINKED

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Bridge Lab",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Manage your Gadgetbridge link and saved test alerts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hub,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Gadgetbridge Link",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (isSending) {
                            ExpressiveLoadingSpinner(size = 22.dp)
                        } else {
                            IconButton(onClick = onRefreshStatus) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh status")
                            }
                        }
                    }

                    val bannerBg = when {
                        !bridgeStatus.gadgetbridgeInstalled -> MaterialTheme.colorScheme.errorContainer
                        isLinked -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val bannerFg = when {
                        !bridgeStatus.gadgetbridgeInstalled -> MaterialTheme.colorScheme.onErrorContainer
                        isLinked -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = bannerBg
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    !bridgeStatus.gadgetbridgeInstalled -> Icons.Rounded.ErrorOutline
                                    isLinked -> Icons.Rounded.CheckCircle
                                    else -> Icons.Rounded.LinkOff
                                },
                                contentDescription = null,
                                tint = bannerFg
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        !bridgeStatus.gadgetbridgeInstalled -> "Gadgetbridge Not Found"
                                        isLinked -> "Bridge Linked"
                                        else -> "Bridge Unlinked"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = bannerFg
                                )
                                Text(
                                    text = bridgeStatus.statusDetail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bannerFg.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = isSending) {
                        ExpressiveWavyLoadingBar(
                            height = 10.dp,
                            contentDescriptionText = "Gadgetbridge activity"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isLinked) {
                            OutlinedButton(
                                onClick = onUnlinkBridge,
                                enabled = !isSending,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Unlink")
                            }
                        } else {
                            Button(
                                onClick = onLinkBridge,
                                enabled = bridgeStatus.gadgetbridgeInstalled && !isSending,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Link Bridge")
                            }
                        }

                        FilledTonalButton(
                            onClick = onOpenGadgetbridge,
                            enabled = bridgeStatus.gadgetbridgeInstalled,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open App")
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Notification Intent Method",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            GadgetbridgeIntentMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = bridgeStatus.intentMode == mode,
                                    onClick = { onIntentModeChange(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, GadgetbridgeIntentMode.entries.size),
                                    label = {
                                        Text(
                                            text = mode.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                        Text(
                            text = bridgeStatus.intentMode.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Watch, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Watch Label & Quick Test",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = onResetTestDefaults) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset test defaults")
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = watchNameInput,
                                onValueChange = {
                                    watchNameInput = it.take(InputValidator.MAX_WATCH_NAME_LENGTH)
                                    watchNameError = null
                                },
                                leadingIcon = { Icon(Icons.Rounded.Watch, contentDescription = null) },
                                label = { Text("Watch Display Name") },
                                singleLine = true,
                                isError = watchNameError != null,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            FilledTonalIconButton(
                                onClick = {
                                    onSaveWatchName(watchNameInput) { err ->
                                        watchNameError = err
                                    }
                                },
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(54.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = "Save watch name")
                            }
                        }
                        if (watchNameError != null) {
                            Text(
                                text = watchNameError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = testTitle,
                        onValueChange = {
                            testTitle = it.take(InputValidator.MAX_TITLE_LENGTH)
                            testFormError = null
                        },
                        leadingIcon = { Icon(Icons.Rounded.Title, contentDescription = null) },
                        label = { Text("Test Title") },
                        singleLine = true,
                        isError = testFormError != null,
                        supportingText = { Text("${testTitle.length}/${InputValidator.MAX_TITLE_LENGTH}") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )

                    OutlinedTextField(
                        value = testMessage,
                        onValueChange = {
                            testMessage = it.take(InputValidator.MAX_DESCRIPTION_LENGTH)
                            testFormError = null
                        },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Notes, contentDescription = null) },
                        label = { Text("Test Message") },
                        minLines = 2,
                        maxLines = 3,
                        isError = testFormError != null,
                        supportingText = { Text("${testMessage.length}/${InputValidator.MAX_DESCRIPTION_LENGTH}") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Vibration, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text("Phone Vibration", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = if (testVibrationEnabled) "${selectedIntensity.label} vibration on test" else "Silent test alert",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = testVibrationEnabled,
                                    onCheckedChange = { testVibrationEnabled = it }
                                )
                            }

                            AnimatedVisibility(visible = testVibrationEnabled) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                        VibrationIntensity.entries.forEachIndexed { idx, level ->
                                            SegmentedButton(
                                                selected = selectedIntensity == level,
                                                onClick = { testVibrationKey = level.key },
                                                shape = SegmentedButtonDefaults.itemShape(idx, VibrationIntensity.entries.size),
                                                icon = {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Vibration,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                label = { Text(level.label) }
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onTestPhoneVibration(selectedIntensity) },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Rounded.Vibration, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Test ${selectedIntensity.label} Vibration")
                                    }
                                }
                            }
                        }
                    }

                    if (!isLinked) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Link Bridge above to send test notifications and Buzz Now alerts. You can still edit and save your custom test text here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    if (testFormError != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = testFormError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                onSaveTestConfig(
                                    testTitle,
                                    testMessage,
                                    testVibrationEnabled,
                                    selectedIntensity
                                ) { err ->
                                    testFormError = err
                                }
                            },
                            enabled = !isSending,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save")
                        }

                        Button(
                            onClick = {
                                val validationError = InputValidator.validateTestNotification(testTitle, testMessage)
                                if (validationError != null) {
                                    testFormError = validationError
                                } else {
                                    testFormError = null
                                    onSendCustomTest(testTitle, testMessage, testVibrationEnabled, selectedIntensity)
                                }
                            },
                            enabled = !isSending && isLinked,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            if (isSending) {
                                ExpressiveLoadingSpinner(
                                    size = 18.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("Send Test", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Quick Setup & Checklist",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ChecklistRow(
                        icon = Icons.Rounded.Watch,
                        title = "1. Connect your watch in Gadgetbridge",
                        subtitle = "Keep your watch paired in Gadgetbridge and grant Gadgetbridge Android Notification Access."
                    )
                    ChecklistRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "2. Allow buzzit & Screen-On Alerts",
                        subtitle = "In Gadgetbridge Settings → Notification settings, make sure buzzit is allowed (not blacklisted) and turn on 'Send notifications when screen is on' so tests appear while your phone is awake."
                    )
                    ChecklistRow(
                        icon = Icons.Rounded.Settings,
                        title = "3. Enable Gadgetbridge Intent API",
                        subtitle = "In Gadgetbridge Settings, enable 'Bluetooth Intent API' for linking and 'PebbleKit' / 'Debug Commands' for direct watch alerts."
                    )
                    ChecklistRow(
                        icon = Icons.Rounded.Link,
                        title = "4. Tap Link Bridge & Send Test",
                        subtitle = "Notifications and Buzz Now alerts stay locked while unlinked. Tap Link Bridge above, then send a test alert to confirm delivery."
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ChecklistRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(34.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
