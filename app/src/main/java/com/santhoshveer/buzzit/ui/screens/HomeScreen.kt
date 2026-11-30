package com.santhoshveer.buzzit.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.santhoshveer.buzzit.model.BridgeConnectionState
import com.santhoshveer.buzzit.model.BridgeStatusSnapshot
import com.santhoshveer.buzzit.model.PermissionSnapshot
import com.santhoshveer.buzzit.ui.components.ExpressiveLoadingSpinner
import com.santhoshveer.buzzit.ui.components.ExpressiveStatusProgressBar
import com.santhoshveer.buzzit.ui.components.ExpressiveWavyLoadingBar
import com.santhoshveer.buzzit.util.InputValidator

@Composable
fun HomeScreen(
    bridgeStatus: BridgeStatusSnapshot,
    permissions: PermissionSnapshot,
    totalBuzzCount: Int,
    activeReminderCount: Int,
    isBusy: Boolean,
    onTestNotificationClick: () -> Unit,
    onLinkBridgeClick: () -> Unit,
    onOpenGadgetbridgeClick: () -> Unit,
    onOpenLabClick: () -> Unit,
    onOpenBuzzClick: () -> Unit,
    onOpenAboutClick: () -> Unit
) {
    val isSending = isBusy || bridgeStatus.state == BridgeConnectionState.SENDING
    val isReady = bridgeStatus.isReadyToDeliver
    val isDisconnected = bridgeStatus.state == BridgeConnectionState.DISCONNECTED
    val isInstalled = bridgeStatus.gadgetbridgeInstalled

    val statusContainerColor = when (bridgeStatus.state) {
        BridgeConnectionState.LINKED -> MaterialTheme.colorScheme.primaryContainer
        BridgeConnectionState.UNLINKED -> MaterialTheme.colorScheme.surfaceContainerHigh
        BridgeConnectionState.SENDING -> MaterialTheme.colorScheme.tertiaryContainer
        BridgeConnectionState.DISCONNECTED,
        BridgeConnectionState.NOT_INSTALLED -> MaterialTheme.colorScheme.errorContainer
    }
    val statusContentColor = when (bridgeStatus.state) {
        BridgeConnectionState.LINKED -> MaterialTheme.colorScheme.onPrimaryContainer
        BridgeConnectionState.UNLINKED -> MaterialTheme.colorScheme.onSurfaceVariant
        BridgeConnectionState.SENDING -> MaterialTheme.colorScheme.onTertiaryContainer
        BridgeConnectionState.DISCONNECTED,
        BridgeConnectionState.NOT_INSTALLED -> MaterialTheme.colorScheme.onErrorContainer
    }

    val activeCompact = InputValidator.formatCompactCount(activeReminderCount.toLong())
    val totalCompact = InputValidator.formatCompactCount(totalBuzzCount.toLong())
    val sentCompact = InputValidator.formatCompactCount(bridgeStatus.sentCount)

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(top = 18.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(46.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "buzzit",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Watch alerts powered by Gadgetbridge",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val viewportHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .heightIn(min = viewportHeight)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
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
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = statusContainerColor,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        if (isSending) {
                                            ExpressiveLoadingSpinner(
                                                size = 24.dp,
                                                color = statusContentColor,
                                                trackColor = statusContentColor.copy(alpha = 0.22f),
                                                contentDescriptionText = "Sending"
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Watch,
                                                contentDescription = "Watch",
                                                tint = statusContentColor,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isInstalled) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ) {
                                            Text(
                                                text = if (bridgeStatus.phoneMirrorEnabled) "Phone Mirror" else bridgeStatus.intentMode.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = statusContainerColor
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = when (bridgeStatus.state) {
                                                    BridgeConnectionState.LINKED -> Icons.Rounded.CheckCircle
                                                    BridgeConnectionState.DISCONNECTED,
                                                    BridgeConnectionState.NOT_INSTALLED -> Icons.Rounded.ErrorOutline
                                                    else -> Icons.Rounded.LinkOff
                                                },
                                                contentDescription = null,
                                                tint = statusContentColor,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = bridgeStatus.state.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = statusContentColor
                                            )
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = bridgeStatus.watchName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = bridgeStatus.statusDetail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            AnimatedVisibility(visible = isSending) {
                                ExpressiveWavyLoadingBar(
                                    height = 10.dp,
                                    contentDescriptionText = "Dispatching notification"
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (isReady) {
                                    Button(
                                        onClick = onTestNotificationClick,
                                        enabled = !isSending,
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
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text("Test Notification", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    FilledTonalButton(
                                        onClick = onOpenGadgetbridgeClick,
                                        enabled = !isSending,
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open")
                                    }
                                } else {
                                    Button(
                                        onClick = when {
                                            !isInstalled -> onOpenLabClick
                                            isDisconnected && !bridgeStatus.gadgetbridgeRunning -> onOpenGadgetbridgeClick
                                            else -> onLinkBridgeClick
                                        },
                                        enabled = !isSending,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                !isInstalled -> Icons.Rounded.Science
                                                isDisconnected && !bridgeStatus.gadgetbridgeRunning -> Icons.AutoMirrored.Rounded.OpenInNew
                                                else -> Icons.Rounded.Link
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = when {
                                                !isInstalled -> "Open Lab"
                                                isDisconnected && !bridgeStatus.gadgetbridgeRunning -> "Open Gadgetbridge"
                                                isDisconnected -> "Reconnect"
                                                else -> "Link Bridge"
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = onTestNotificationClick,
                                        enabled = !isSending,
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Test")
                                    }
                                }
                            }
                        }
                    }

                    Card(
                        onClick = onOpenAboutClick,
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
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Reminder Readiness",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "${permissions.enabledCount}/3 Ready",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (permissions.enabledCount == 3) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.error
                                )
                            }

                            ExpressiveStatusProgressBar(
                                progress = permissions.progressFraction,
                                height = 8.dp,
                                contentDescriptionText = "Permission readiness"
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReadinessChip(
                                    icon = Icons.Rounded.Notifications,
                                    label = "Alerts",
                                    enabled = permissions.notificationsGranted,
                                    modifier = Modifier.weight(1f)
                                )
                                ReadinessChip(
                                    icon = Icons.Rounded.Alarm,
                                    label = "Alarms",
                                    enabled = permissions.exactAlarmGranted,
                                    modifier = Modifier.weight(1f)
                                )
                                ReadinessChip(
                                    icon = Icons.Rounded.BatterySaver,
                                    label = "Battery",
                                    enabled = permissions.batteryOptimizationIgnored,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Card(
                            onClick = onOpenBuzzClick,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AlarmOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "$activeCompact / $totalCompact",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Active Buzzes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Card(
                            onClick = onOpenLabClick,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MarkChatRead,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "$sentCompact Sent",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = InputValidator.formatRelativeSync(bridgeStatus.lastSentAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadinessChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = if (enabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = if (enabled) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                contentDescription = if (enabled) "Enabled" else "Not enabled",
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
