package com.santhoshveer.buzzit.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.santhoshveer.buzzit.data.BuzzRepository
import com.santhoshveer.buzzit.model.BuzzNotificationItem
import com.santhoshveer.buzzit.model.ScheduleType
import com.santhoshveer.buzzit.model.VibrationIntensity
import com.santhoshveer.buzzit.ui.components.ExpressiveLoadingSpinner
import com.santhoshveer.buzzit.ui.components.ExpressiveWavyLoadingBar
import com.santhoshveer.buzzit.util.InputValidator

private val DAY_CHIPS = listOf(
    0 to "Sun",
    1 to "Mon",
    2 to "Tue",
    3 to "Wed",
    4 to "Thu",
    5 to "Fri",
    6 to "Sat"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuzzScreen(
    items: List<BuzzNotificationItem>,
    currentPage: Int,
    totalCount: Int,
    isLoadingList: Boolean,
    isTestingBuzz: Boolean,
    isBridgeLinked: Boolean,
    onSaveBuzz: (
        id: Long,
        title: String,
        description: String,
        reminderEnabled: Boolean,
        scheduleType: ScheduleType,
        hour: Int,
        minute: Int,
        dateMillis: Long?,
        daysMask: Int,
        vibrationEnabled: Boolean,
        vibrationIntensity: VibrationIntensity,
        onDone: (String?) -> Unit
    ) -> Unit,
    onToggleReminder: (BuzzNotificationItem, Boolean) -> Unit,
    onDeleteBuzz: (Long) -> Unit,
    onTestBuzz: (String, String, Boolean, VibrationIntensity) -> Unit,
    onTestVibrationOnly: (VibrationIntensity) -> Unit,
    onPageChange: (Int) -> Unit
) {
    var showFormDialog by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf(0L) }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var reminderEnabled by rememberSaveable { mutableStateOf(true) }
    var scheduleTypeKey by rememberSaveable { mutableStateOf(ScheduleType.DAILY.key) }
    var hour by rememberSaveable { mutableIntStateOf(9) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    var dateMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var daysMask by rememberSaveable { mutableIntStateOf(BuzzNotificationItem.ALL_DAYS_MASK) }
    var vibrationEnabled by rememberSaveable { mutableStateOf(false) }
    var vibrationIntensityKey by rememberSaveable { mutableStateOf(VibrationIntensity.MEDIUM.key) }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    var showTimeDialog by remember { mutableStateOf(false) }
    var showDateDialog by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<BuzzNotificationItem?>(null) }

    val scheduleType = ScheduleType.fromKey(scheduleTypeKey)
    val vibrationIntensity = VibrationIntensity.fromKey(vibrationIntensityKey)
    val totalPages = ((totalCount + BuzzRepository.PAGE_SIZE - 1) / BuzzRepository.PAGE_SIZE).coerceAtLeast(1)

    val savedCompact = InputValidator.formatCompactCount(totalCount.toLong())
    val currentPageCompact = InputValidator.formatCompactCount((currentPage + 1).toLong())
    val totalPagesCompact = InputValidator.formatCompactCount(totalPages.toLong())

    fun resetForm() {
        editingId = 0L
        title = ""
        description = ""
        reminderEnabled = true
        scheduleTypeKey = ScheduleType.DAILY.key
        hour = 9
        minute = 0
        dateMillis = null
        daysMask = BuzzNotificationItem.ALL_DAYS_MASK
        vibrationEnabled = false
        vibrationIntensityKey = VibrationIntensity.MEDIUM.key
        formError = null
    }

    fun startAdd() {
        resetForm()
        showFormDialog = true
    }

    fun startEdit(item: BuzzNotificationItem) {
        editingId = item.id
        title = item.title
        description = item.description
        reminderEnabled = item.reminderEnabled
        scheduleTypeKey = item.scheduleType.key
        hour = item.reminderHour
        minute = item.reminderMinute
        dateMillis = item.reminderDateMillis
        daysMask = item.reminderDaysMask
        vibrationEnabled = item.vibrationEnabled
        vibrationIntensityKey = item.vibrationIntensity.key
        formError = null
        showFormDialog = true
    }

    val listScrollState = rememberScrollState()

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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Buzz Alerts",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "$savedCompact saved • Page $currentPageCompact / $totalPagesCompact",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = { startAdd() },
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Add")
            }
        }

        AnimatedVisibility(visible = isLoadingList) {
            ExpressiveWavyLoadingBar(
                height = 8.dp,
                contentDescriptionText = "Loading notification list",
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(bottom = 8.dp)
            )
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
                    .verticalScroll(listScrollState)
                    .heightIn(min = viewportHeight)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedContent(
                    targetState = Triple(currentPage, items, isLoadingList),
                    transitionSpec = {
                        fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween(140, easing = FastOutSlowInEasing))
                    },
                    label = "buzz_page_content",
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                ) { (_, pageList, loading) ->
                    if (pageList.isEmpty() && !loading) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(26.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(56.dp)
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
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "No buzz alerts yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Tap Add above to create your first scheduled watch alert.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            pageList.forEach { item ->
                                BuzzItemCard(
                                    item = item,
                                    isTestingBuzz = isTestingBuzz,
                                    onToggleReminder = { enabled -> onToggleReminder(item, enabled) },
                                    onBuzzNow = {
                                        onTestBuzz(item.title, item.description, item.vibrationEnabled, item.vibrationIntensity)
                                    },
                                    onEdit = { startEdit(item) },
                                    onDelete = { pendingDeleteItem = item }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (totalPages > 1) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(top = 8.dp, bottom = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onPageChange(currentPage - 1) },
                        enabled = currentPage > 0 && !isLoadingList,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Prev")
                    }

                    Text(
                        text = "$currentPageCompact / $totalPagesCompact",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    OutlinedButton(
                        onClick = { onPageChange(currentPage + 1) },
                        enabled = currentPage + 1 < totalPages && !isLoadingList,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Next")
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        } else {
            Spacer(Modifier.size(12.dp))
        }
    }

    if (showFormDialog) {
        val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
        val dialogScroll = rememberScrollState()

        Dialog(
            onDismissRequest = {
                if (!isSaving) {
                    showFormDialog = false
                    resetForm()
                }
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 520.dp)
                    .heightIn(max = (screenHeightDp * 0.88f).coerceAtLeast(360.dp)),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 6.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (editingId == 0L) Icons.Rounded.NotificationsActive else Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (editingId == 0L) "Add Buzz Alert" else "Edit Buzz Alert",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                if (!isSaving) {
                                    showFormDialog = false
                                    resetForm()
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(dialogScroll)
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = {
                                title = it.take(InputValidator.MAX_TITLE_LENGTH)
                                formError = null
                            },
                            leadingIcon = { Icon(Icons.Rounded.Title, contentDescription = null) },
                            label = { Text("Notification Title") },
                            placeholder = { Text("e.g. Hydration Break") },
                            singleLine = true,
                            supportingText = { Text("${title.length}/${InputValidator.MAX_TITLE_LENGTH}") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        )

                        OutlinedTextField(
                            value = description,
                            onValueChange = {
                                description = it.take(InputValidator.MAX_DESCRIPTION_LENGTH)
                                formError = null
                            },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Notes, contentDescription = null) },
                            label = { Text("Description (Optional)") },
                            placeholder = { Text("Message delivered to your watch") },
                            minLines = 2,
                            maxLines = 4,
                            supportingText = { Text("${description.length}/${InputValidator.MAX_DESCRIPTION_LENGTH}") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        )

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                        Icon(Icons.Rounded.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text("Schedule Reminder", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                                }

                                AnimatedVisibility(visible = reminderEnabled) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                            ScheduleType.entries.forEachIndexed { idx, type ->
                                                SegmentedButton(
                                                    selected = scheduleType == type,
                                                    onClick = { scheduleTypeKey = type.key },
                                                    shape = SegmentedButtonDefaults.itemShape(idx, ScheduleType.entries.size),
                                                    icon = {
                                                        Icon(
                                                            imageVector = when (type) {
                                                                ScheduleType.DAILY -> Icons.Rounded.Repeat
                                                                ScheduleType.SELECTED_DAYS -> Icons.Rounded.DateRange
                                                                ScheduleType.SINGLE_DATE -> Icons.Rounded.Event
                                                            },
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            text = when (type) {
                                                                ScheduleType.DAILY -> "Daily"
                                                                ScheduleType.SELECTED_DAYS -> "Days"
                                                                ScheduleType.SINGLE_DATE -> "Date"
                                                            },
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                )
                                            }
                                        }

                                        if (scheduleType == ScheduleType.SELECTED_DAYS) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                DAY_CHIPS.forEach { (bit, label) ->
                                                    val selected = (daysMask and (1 shl bit)) != 0
                                                    FilterChip(
                                                        selected = selected,
                                                        onClick = { daysMask = daysMask xor (1 shl bit) },
                                                        label = { Text(label) }
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { showTimeDialog = true },
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(14.dp)
                                            ) {
                                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(InputValidator.formatTime(hour, minute), maxLines = 1)
                                            }

                                            if (scheduleType == ScheduleType.SINGLE_DATE) {
                                                OutlinedButton(
                                                    onClick = { showDateDialog = true },
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(14.dp)
                                                ) {
                                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(InputValidator.formatDate(dateMillis), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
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
                                            Text("Vibration (Optional)", style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = if (vibrationEnabled) "${vibrationIntensity.label} buzz pattern" else "Silent delivery",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Switch(checked = vibrationEnabled, onCheckedChange = { vibrationEnabled = it })
                                }

                                AnimatedVisibility(visible = vibrationEnabled) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                            VibrationIntensity.entries.forEachIndexed { idx, level ->
                                                SegmentedButton(
                                                    selected = vibrationIntensity == level,
                                                    onClick = { vibrationIntensityKey = level.key },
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
                                            onClick = { onTestVibrationOnly(vibrationIntensity) },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Icon(Icons.Rounded.Vibration, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Test ${vibrationIntensity.label} Vibration")
                                        }
                                    }
                                }
                            }
                        }

                        if (formError != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = formError!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        softWrap = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = isSaving || isTestingBuzz) {
                            ExpressiveWavyLoadingBar(height = 8.dp)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val err = when {
                                    !isBridgeLinked ->
                                        "Gadgetbridge is unlinked. Link Bridge in Lab before testing notifications."
                                    InputValidator.containsUnsafeMarkup(title) ||
                                        InputValidator.containsUnsafeMarkup(description) ->
                                        "HTML tags, scripts, or unsafe links are not allowed. Please enter plain text."
                                    InputValidator.sanitizeSingleLine(title, InputValidator.MAX_TITLE_LENGTH).isEmpty() ->
                                        "Please enter a valid title before testing."
                                    else -> null
                                }
                                if (err != null) {
                                    formError = err
                                } else {
                                    formError = null
                                    onTestBuzz(title, description, vibrationEnabled, vibrationIntensity)
                                }
                            },
                            enabled = !isTestingBuzz && !isSaving,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            if (isTestingBuzz) {
                                ExpressiveLoadingSpinner(size = 18.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Test Buzz", maxLines = 1)
                        }

                        Button(
                            onClick = {
                                isSaving = true
                                onSaveBuzz(
                                    editingId, title, description, reminderEnabled,
                                    scheduleType, hour, minute, dateMillis, daysMask,
                                    vibrationEnabled, vibrationIntensity
                                ) { err ->
                                    isSaving = false
                                    if (err == null) {
                                        showFormDialog = false
                                        resetForm()
                                    } else {
                                        formError = err
                                    }
                                }
                            },
                            enabled = !isSaving,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (editingId == 0L) "Save" else "Update", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showTimeDialog) {
        val timeState = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTimeDialog = false },
            title = { Text("Select Reminder Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                Button(onClick = {
                    hour = timeState.hour
                    minute = timeState.minute
                    showTimeDialog = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimeDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDateDialog) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = dateMillis ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDateDialog = false },
            confirmButton = {
                Button(onClick = {
                    dateMillis = dateState.selectedDateMillis
                    showDateDialog = false
                }) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDateDialog = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    pendingDeleteItem?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Notification?") },
            text = { Text("Remove \"${target.title}\" and cancel its scheduled reminder?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteBuzz(target.id)
                    pendingDeleteItem = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuzzItemCard(
    item: BuzzNotificationItem,
    isTestingBuzz: Boolean,
    onToggleReminder: (Boolean) -> Unit,
    onBuzzNow: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = item.reminderEnabled
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (active) MaterialTheme.colorScheme.surfaceContainerLow
            else MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (active) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (active) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsPaused,
                                contentDescription = null,
                                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = active,
                    onCheckedChange = onToggleReminder
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = if (active) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = InputValidator.formatScheduleSummary(item),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (item.vibrationEnabled) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (item.vibrationEnabled) Icons.Rounded.Vibration else Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = if (item.vibrationEnabled) MaterialTheme.colorScheme.onTertiaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (item.vibrationEnabled) "${item.vibrationIntensity.label} Buzz" else "Silent",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.vibrationEnabled) MaterialTheme.colorScheme.onTertiaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onBuzzNow,
                    enabled = !isTestingBuzz,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Buzz Now", style = MaterialTheme.typography.labelLarge)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalIconButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(12.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                    }
                    FilledTonalIconButton(
                        onClick = onDelete,
                        shape = RoundedCornerShape(12.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
