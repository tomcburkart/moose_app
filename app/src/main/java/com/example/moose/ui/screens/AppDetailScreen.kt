package com.example.moose.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.moose.data.db.UnlockTask
import com.example.moose.data.db.CriterionMode
import com.example.moose.data.db.CupStateEntity
import com.example.moose.ui.components.DeveloperInfoPanel
import com.example.moose.ui.components.ScheduleBadge
import com.example.moose.ui.components.StateBadge
import com.example.moose.ui.components.UsageStatRow
import com.example.moose.ui.viewmodel.AppDetailViewModel
import com.example.moose.ui.viewmodel.BadgeState
import com.example.moose.ui.viewmodel.BlockingCriterionUi
import com.example.moose.ui.viewmodel.CriterionDebugInfo
import com.example.moose.ui.viewmodel.DevInfoState
import com.example.moose.ui.viewmodel.ScheduleState
import java.text.DateFormat
import java.util.Date

private fun formatTime(hour: Int, minute: Int) = "%02d:%02d".format(hour, minute)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailScreen(
    packageName: String,
    onNavigateUp: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as android.app.Application
    val viewModel: AppDetailViewModel = viewModel(
        key = packageName,
        factory = AppDetailViewModel.factory(app, packageName)
    )

    val isCurrentlyBlocked by viewModel.isCurrentlyBlocked.collectAsState()
    val hasUsagePermission by viewModel.hasUsagePermission.collectAsState()
    val usageStat by viewModel.usageStat.collectAsState()
    val criteriaUi by viewModel.criteriaUi.collectAsState()
    val cupCountdown by viewModel.cupCountdown.collectAsState()
    val rawCupState by viewModel.rawCupState.collectAsState()
    val devInfoEnabled by DevInfoState.enabled.collectAsState()
    var showAddCriterionDialog by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshUsageStats()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    TitleWithStatus(
                        title = viewModel.appLabel,
                        isCurrentlyBlocked = isCurrentlyBlocked
                    )
                },
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddCriterionDialog = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Add criterion")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            SectionHeader(title = "Usage statistics")
            if (!hasUsagePermission) {
                Text(
                    text = "Grant usage-access permission to view this app's usage metrics.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                TextButton(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                ) { Text("Grant Usage-Access Permission") }
            } else if (usageStat != null) {
                Text(
                    text = "Last opened: ${formatLastOpened(usageStat!!.lastOpenedMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                UsageStatRow(
                    stat = usageStat!!,
                    maxUsageMs = usageStat!!.todayMs.coerceAtLeast(1L),
                    modifier = Modifier.padding(bottom = 8.dp),
                    showAppLabel = false
                )
            } else {
                EmptyHint("No usage data available for this app yet.")
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader(title = "Blocking criteria")
            Text(
                text = "Blocked by default. Each block below is active only during its time window. " +
                    "Add exceptions (limits / tasks) to allow access when conditions are met.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            val sharedGroups by viewModel.allSharedLimitGroups.collectAsState()

            if (criteriaUi.isEmpty()) {
                EmptyHint("Always blocked (no criteria). Tap + to restrict when blocking applies.")
            } else {
                criteriaUi.forEachIndexed { index, item ->
                    CriterionCard(
                        title = "Criterion ${index + 1}",
                        item = item,
                        onDelete = { viewModel.deleteCriterion(item.criterion.id) },
                        onEnableUsageCondition = { viewModel.enableUsageCondition(item.criterion.id) },
                        onEnableAlwaysBlockCondition = { viewModel.enableAlwaysBlockCondition(item.criterion.id) },
                        onEnableTasksException = { viewModel.enableTasksException(item.criterion.id) },
                        onDisableUsageCondition = { viewModel.disableUsageCondition(item.criterion.id) },
                        onDisableAlwaysBlockCondition = { viewModel.disableAlwaysBlockCondition(item.criterion.id) },
                        onDisableTasksException = { viewModel.disableTasksException(item.criterion.id) },
                        onToggleMetricMode = { viewModel.setUseTodayMetrics(item.criterion.id, it) },
                        onUpdateScreenLimit = { viewModel.setScreenTimeLimitMinutes(item.criterion.id, it) },
                        onUpdateOpenLimit = { viewModel.setOpenCountLimit(item.criterion.id, it) },
                        onAddWindow = { sh, sm, eh, em ->
                            viewModel.addWindow(item.criterion.id, sh, sm, eh, em)
                        },
                        onDeleteWindow = { viewModel.deleteWindow(it) },
                        onAssignTask = { viewModel.assignTask(item.criterion.id, it) },
                        onRemoveTask = { viewModel.removeTask(item.criterion.id, it) },
                        unassignedTasks = viewModel.unassignedTasksFlow(item.criterion.id).collectAsState(initial = emptyList()).value,
                        onEnableCup = { viewModel.enableCompulsiveUsePrevention(item.criterion.id) },
                        onDisableCup = { viewModel.disableCompulsiveUsePrevention(item.criterion.id) },
                        onSetCupGrace = { viewModel.setCupGracePeriodMinutes(item.criterion.id, it) },
                        onSetCupLock = { viewModel.setCupLockDurationMinutes(item.criterion.id, it) },
                        cupGraceRemainingMs = cupCountdown.first,
                        cupLockRemainingMs = cupCountdown.second,
                        rawCupState = rawCupState,
                        devInfoEnabled = devInfoEnabled,
                        lastOpenedMs = usageStat?.lastOpenedMs,
                        onToggleDay = { dayBit ->
                            val newMask = item.criterion.activeDaysOfWeek xor (1 shl dayBit)
                            viewModel.setActiveDaysOfWeek(item.criterion.id, newMask)
                        },
                        sharedGroups = sharedGroups,
                        onSetSharedGroup = { viewModel.setSharedLimitGroup(item.criterion.id, it) },
                        onCreateSharedGroup = { name, limit ->
                            viewModel.createSharedLimitGroup(name, limit) { newId ->
                                viewModel.setSharedLimitGroup(item.criterion.id, newId)
                                viewModel.addAppToSharedGroup(newId, packageName)
                            }
                        },
                        groupMembers = viewModel.membersForGroup(item.criterion.sharedLimitGroupId ?: 0)
                            .collectAsState(initial = emptyList()).value,
                        onAddMember = { groupId, pkg -> viewModel.addAppToSharedGroup(groupId, pkg) },
                        onRemoveMember = { groupId, pkg -> viewModel.removeAppFromSharedGroup(groupId, pkg) },
                        thisPackageName = packageName
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            Spacer(modifier = Modifier.height(64.dp))
        }
    }

    if (showAddCriterionDialog) {
        AddCriterionModeDialog(
            onDismiss = { showAddCriterionDialog = false },
            onChooseConditions = {
                viewModel.addCriterion(CriterionMode.CONDITIONS)
                showAddCriterionDialog = false
            },
            onChooseExceptions = {
                viewModel.addCriterion(CriterionMode.EXCEPTIONS)
                showAddCriterionDialog = false
            }
        )
    }
}

@Composable
private fun AddCriterionModeDialog(
    onDismiss: () -> Unit,
    onChooseConditions: () -> Unit,
    onChooseExceptions: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Blocking Block") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onChooseConditions, modifier = Modifier.fillMaxWidth()) {
                    Text("Block with conditions", modifier = Modifier.fillMaxWidth())
                }
                TextButton(onClick = onChooseExceptions, modifier = Modifier.fillMaxWidth()) {
                    Text("Block with exceptions", modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun CriterionCard(
    title: String,
    item: BlockingCriterionUi,
    unassignedTasks: List<UnlockTask>,
    onDelete: () -> Unit,
    onEnableUsageCondition: () -> Unit,
    onEnableAlwaysBlockCondition: () -> Unit,
    onEnableTasksException: () -> Unit,
    onDisableUsageCondition: () -> Unit,
    onDisableAlwaysBlockCondition: () -> Unit,
    onDisableTasksException: () -> Unit,
    onToggleMetricMode: (Boolean) -> Unit,
    onUpdateScreenLimit: (Int?) -> Unit,
    onUpdateOpenLimit: (Int?) -> Unit,
    onAddWindow: (Int, Int, Int, Int) -> Unit,
    onDeleteWindow: (Int) -> Unit,
    onAssignTask: (Int) -> Unit,
    onRemoveTask: (Int) -> Unit,
    onEnableCup: () -> Unit,
    onDisableCup: () -> Unit,
    onSetCupGrace: (Int) -> Unit,
    onSetCupLock: (Int) -> Unit,
    cupGraceRemainingMs: Long,
    cupLockRemainingMs: Long,
    rawCupState: CupStateEntity?,
    devInfoEnabled: Boolean,
    lastOpenedMs: Long?,
    onToggleDay: (Int) -> Unit,
    sharedGroups: List<com.example.moose.data.db.SharedLimitGroupEntity>,
    onSetSharedGroup: (Int?) -> Unit,
    onCreateSharedGroup: (String, Int) -> Unit,
    groupMembers: List<com.example.moose.data.db.SharedLimitMemberEntity>,
    onAddMember: (Int, String) -> Unit,
    onRemoveMember: (Int, String) -> Unit,
    thisPackageName: String
) {
    var expanded by remember(item.criterion.id) { mutableStateOf(false) }
    var showAddMenuDialog by remember { mutableStateOf(false) }

    val isConditionsMode = item.criterion.mode == CriterionMode.CONDITIONS
    val isExceptionsMode = item.criterion.mode == CriterionMode.EXCEPTIONS

    var showTaskPicker by remember { mutableStateOf(false) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var pickedStartHour by remember { mutableIntStateOf(22) }
    var pickedStartMinute by remember { mutableIntStateOf(0) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (item.evaluation.time == ScheduleState.INACTIVE) {
                    ScheduleBadge(active = false)
                } else {
                    StateBadge(state = item.evaluation.criterion)
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            if (expanded) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // ── Time window + Day selector ──────────────────────────────
                SectionGroupBox(
                    title = "Time window",
                    state = null,
                    actions = {
                        IconButton(onClick = { showStartPicker = true }) {
                            Icon(Icons.Filled.Add, contentDescription = "Add time window")
                        }
                        ScheduleBadge(active = item.evaluation.time == ScheduleState.ACTIVE)
                    }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DaySelectorRow(
                            activeDays = item.criterion.activeDaysOfWeek,
                            onToggleDay = onToggleDay
                        )
                        if (item.windows.isEmpty()) {
                            Text("Any time", style = MaterialTheme.typography.bodySmall)
                        } else {
                            item.windows.forEach { window ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${formatTime(window.startHour, window.startMinute)} – ${formatTime(window.endHour, window.endMinute)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onDeleteWindow(window.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete time window")
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Condition: Usage threshold (conditions mode) ─────────────
                if (isConditionsMode && item.criterion.limitsExceptionEnabled) {
                    SectionGroupBox(
                        title = "Usage condition",
                        state = item.evaluation.limits ?: BadgeState.NOT_BLOCKED,
                        actions = {
                            IconButton(onClick = onDisableUsageCondition) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove usage condition")
                            }
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Screen time + open count side by side
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LimitField(
                                    value = item.criterion.screenTimeLimitMinutes,
                                    label = "Screen time (min)",
                                    placeholder = "∞",
                                    onChange = onUpdateScreenLimit,
                                    modifier = Modifier.weight(1f)
                                )
                                LimitField(
                                    value = item.criterion.openCountLimit,
                                    label = "Open count",
                                    placeholder = "∞",
                                    onChange = onUpdateOpenLimit,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            MetricModeSelector(
                                useTodayMetrics = item.criterion.useTodayMetrics,
                                onToggleMetricMode = onToggleMetricMode
                            )
                            HorizontalDivider()
                            // Shared limit – attached to this section
                            SharedLimitInline(
                                currentGroupId = item.criterion.sharedLimitGroupId,
                                sharedGroups = sharedGroups,
                                groupMembers = groupMembers,
                                onSetGroup = onSetSharedGroup,
                                onCreateGroup = onCreateSharedGroup,
                                onAddMember = onAddMember,
                                onRemoveMember = onRemoveMember,
                                thisPackageName = thisPackageName
                            )
                        }
                    }
                }

                if (isConditionsMode && item.criterion.alwaysBlockConditionEnabled) {
                    SectionGroupBox(
                        title = "Always block condition",
                        state = if (item.evaluation.time == ScheduleState.ACTIVE) BadgeState.BLOCKED else BadgeState.NOT_BLOCKED,
                        actions = {
                            IconButton(onClick = onDisableAlwaysBlockCondition) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove always-block condition")
                            }
                        }
                    ) {
                        Text(
                            text = "Condition: Always true while schedule is active.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // ── Exception: tasks (exceptions mode) ───────────────────────
                if (isExceptionsMode && item.criterion.tasksExceptionEnabled) {
                    SectionGroupBox(
                        title = "Task exception",
                        state = item.evaluation.tasks ?: BadgeState.NOT_BLOCKED,
                        actions = {
                            if (unassignedTasks.isNotEmpty()) {
                                IconButton(onClick = { showTaskPicker = true }) {
                                    Icon(Icons.Filled.Add, contentDescription = "Add task")
                                }
                            }
                            IconButton(onClick = onDisableTasksException) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove tasks exception")
                            }
                        }
                    ) {
                        if (item.tasks.isEmpty()) {
                            Text("None", style = MaterialTheme.typography.bodySmall)
                        } else {
                            item.tasks.forEach { task ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(task.description, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                    IconButton(onClick = { onRemoveTask(task.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove task")
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Condition: Compulsive use prevention (conditions mode) ───
                if (isConditionsMode && item.criterion.compulsiveUsePreventionEnabled) {
                    SectionGroupBox(
                        title = "Compulsive Use Prevention condition",
                        actions = {
                            IconButton(onClick = onDisableCup) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove CUP condition")
                            }
                        }
                    ) {
                        CompulsiveUsePreventionContent(
                            enabled = item.criterion.compulsiveUsePreventionEnabled,
                            graceMinutes = item.criterion.cupGracePeriodMinutes,
                            lockMinutes = item.criterion.cupLockDurationMinutes,
                            graceRemainingMs = cupGraceRemainingMs,
                            lockRemainingMs = cupLockRemainingMs,
                            rawCupState = rawCupState,
                            devInfoEnabled = devInfoEnabled,
                            lastOpenedMs = lastOpenedMs,
                            onEnable = onEnableCup,
                            onDisable = onDisableCup,
                            onSetGrace = onSetCupGrace,
                            onSetLock = onSetCupLock
                        )
                    }
                }
                } // end Column(spacedBy(8.dp))

                // ── Per-criterion debug panel ──────────────────────────────
                if (devInfoEnabled) {
                    CriterionDebugPanel(
                        info = item.debugInfo,
                        mode = item.criterion.mode
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val hasMoreToAdd = if (isConditionsMode) {
                        !item.criterion.limitsExceptionEnabled ||
                            !item.criterion.alwaysBlockConditionEnabled ||
                            !item.criterion.compulsiveUsePreventionEnabled
                    } else {
                        !item.criterion.tasksExceptionEnabled
                    }
                    if (hasMoreToAdd) {
                        TextButton(onClick = { showAddMenuDialog = true }) {
                            Text(if (isConditionsMode) "Add condition" else "Add exception")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("Delete criterion")
                    }
                }
            }
        }
    }

    if (showAddMenuDialog) {
        if (isConditionsMode) {
            ConditionPickerDialog(
                showUsageOption = !item.criterion.limitsExceptionEnabled,
                showAlwaysBlockOption = !item.criterion.alwaysBlockConditionEnabled,
                showCupOption = !item.criterion.compulsiveUsePreventionEnabled,
                onDismiss = { showAddMenuDialog = false },
                onAddUsageCondition = {
                    onEnableUsageCondition()
                    showAddMenuDialog = false
                },
                onAddAlwaysBlockCondition = {
                    onEnableAlwaysBlockCondition()
                    showAddMenuDialog = false
                },
                onAddCupCondition = {
                    onEnableCup()
                    showAddMenuDialog = false
                }
            )
        } else {
            ExceptionPickerDialog(
                showTasksOption = !item.criterion.tasksExceptionEnabled,
                onDismiss = { showAddMenuDialog = false },
                onAddTasks = {
                    onEnableTasksException()
                    showAddMenuDialog = false
                }
            )
        }
    }

    if (showStartPicker) {
        val state = rememberTimePickerState(initialHour = 22, initialMinute = 0, is24Hour = true)
        TimePickerDialog(
            title = "Start time",
            onDismiss = { showStartPicker = false },
            onConfirm = {
                pickedStartHour = state.hour
                pickedStartMinute = state.minute
                showStartPicker = false
                showEndPicker = true
            }
        ) { TimePicker(state = state) }
    }

    if (showEndPicker) {
        val state = rememberTimePickerState(initialHour = 7, initialMinute = 0, is24Hour = true)
        TimePickerDialog(
            title = "End time",
            onDismiss = { showEndPicker = false },
            onConfirm = {
                onAddWindow(pickedStartHour, pickedStartMinute, state.hour, state.minute)
                showEndPicker = false
            }
        ) { TimePicker(state = state) }
    }

    if (showTaskPicker) {
        TaskPickerDialog(
            tasks = unassignedTasks,
            onDismiss = { showTaskPicker = false },
            onAssign = {
                onAssignTask(it)
                showTaskPicker = false
            }
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun LimitField(
    value: Int?,
    label: String,
    placeholder: String,
    onChange: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember(value) { mutableStateOf(value?.toString().orEmpty()) }
    LaunchedEffect(value) {
        text = value?.toString().orEmpty()
    }

    OutlinedTextField(
        value = text,
        onValueChange = {
            val filtered = it.filter { ch -> ch.isDigit() }
            text = filtered
            onChange(filtered.toIntOrNull())
        },
        singleLine = true,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun MetricModeSelector(
    useTodayMetrics: Boolean,
    onToggleMetricMode: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MetricModeButton(
            text = "Today",
            selected = useTodayMetrics,
            modifier = Modifier.weight(1f),
            onClick = { onToggleMetricMode(true) }
        )
        MetricModeButton(
            text = "Last 24h",
            selected = !useTodayMetrics,
            modifier = Modifier.weight(1f),
            onClick = { onToggleMetricMode(false) }
        )
    }
}

@Composable
private fun MetricModeButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(text)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) {
            Text(text)
        }
    }
}

@Composable
private fun SubcriterionRow(
    title: String,
    state: BadgeState,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    // Kept for backwards compat; new code uses SectionGroupBox directly.
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            trailing?.invoke()
            StateBadge(state = state)
        }
        content()
    }
}

// ── SectionGroupBox – outlined card: header row → divider → content ──────────
//
// The previous Box-overlay approach placed the title Row (with 48dp IconButtons)
// at the same vertical position as the bordered content, causing overlap.
// This version uses a normal Column inside a bordered Surface so header and
// content are always stacked vertically with no overlap.

@Composable
private fun SectionGroupBox(
    title: String,
    state: BadgeState? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column {
            // ── Header ────────────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
                if (state != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    StateBadge(state = state)
                    Spacer(modifier = Modifier.width(8.dp))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            // ── Content ───────────────────────────────────────────────────────
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                content()
            }
        }
    }
}

// ── Day selector ─────────────────────────────────────────────────────────────
// Bitmask: bit 0 = Monday, bit 1 = Tuesday, …, bit 6 = Sunday

@Composable
private fun DaySelectorRow(
    activeDays: Int,
    onToggleDay: (Int) -> Unit
) {
    val labels = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val selected = (activeDays shr index) and 1 == 1
            if (selected) {
                Button(
                    onClick = { onToggleDay(index) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(0.dp)
                ) { Text(label, style = MaterialTheme.typography.labelSmall) }
            } else {
                OutlinedButton(
                    onClick = { onToggleDay(index) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(0.dp)
                ) { Text(label, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

@Composable
private fun TitleWithStatus(
    title: String,
    isCurrentlyBlocked: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f)
        )
        StateBadge(state = if (isCurrentlyBlocked) BadgeState.BLOCKED else BadgeState.NOT_BLOCKED)
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

private fun formatLastOpened(lastOpenedMs: Long?): String {
    if (lastOpenedMs == null) return "No recent usage data"
    val formatter = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    return formatter.format(Date(lastOpenedMs))
}

@Composable
private fun ConditionPickerDialog(
    showUsageOption: Boolean,
    showAlwaysBlockOption: Boolean,
    showCupOption: Boolean,
    onDismiss: () -> Unit,
    onAddUsageCondition: () -> Unit,
    onAddAlwaysBlockCondition: () -> Unit,
    onAddCupCondition: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add condition") },
        text = {
            Column {
                if (showUsageOption) {
                    TextButton(onClick = onAddUsageCondition, modifier = Modifier.fillMaxWidth()) {
                        Text("Usage threshold", modifier = Modifier.fillMaxWidth())
                    }
                }
                if (showAlwaysBlockOption) {
                    TextButton(onClick = onAddAlwaysBlockCondition, modifier = Modifier.fillMaxWidth()) {
                        Text("Always block", modifier = Modifier.fillMaxWidth())
                    }
                }
                if (showCupOption) {
                    TextButton(onClick = onAddCupCondition, modifier = Modifier.fillMaxWidth()) {
                        Text("Compulsive use prevention", modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ExceptionPickerDialog(
    showTasksOption: Boolean,
    onDismiss: () -> Unit,
    onAddTasks: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add exception") },
        text = {
            Column {
                if (showTasksOption) {
                    TextButton(onClick = onAddTasks, modifier = Modifier.fillMaxWidth()) {
                        Text("Tasks", modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TaskPickerDialog(
    tasks: List<UnlockTask>,
    onDismiss: () -> Unit,
    onAssign: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a task") },
        text = {
            Column {
                tasks.forEach { task ->
                    TextButton(onClick = { onAssign(task.id) }, modifier = Modifier.fillMaxWidth()) {
                        Text(task.description, modifier = Modifier.fillMaxWidth())
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TimePickerDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { content() },
        confirmButton = { TextButton(onClick = onConfirm) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CompulsiveUsePreventionContent(
    enabled: Boolean,
    graceMinutes: Int,
    lockMinutes: Int,
    graceRemainingMs: Long,
    lockRemainingMs: Long,
    rawCupState: CupStateEntity?,
    devInfoEnabled: Boolean,
    lastOpenedMs: Long?,
    onEnable: () -> Unit,
    onDisable: () -> Unit,
    onSetGrace: (Int) -> Unit,
    onSetLock: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Locks app if re-opened after grace period.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = enabled,
                onCheckedChange = { if (it) onEnable() else onDisable() }
            )
        }
        if (enabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallIntField(
                    value = graceMinutes,
                    label = "Grace (min)",
                    modifier = Modifier.weight(1f),
                    onChange = { onSetGrace(it) }
                )
                SmallIntField(
                    value = lockMinutes,
                    label = "Lock (min)",
                    modifier = Modifier.weight(1f),
                    onChange = { onSetLock(it) }
                )
            }
            // Live CUP countdown
            when {
                lockRemainingMs > 0L -> {
                    Text(
                        text = "🔒 Locked for ${formatCupCountdown(lockRemainingMs)} more",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                graceRemainingMs > 0L -> {
                    Text(
                        text = "⏳ Grace expires in ${formatCupCountdown(graceRemainingMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                else -> {
                    Text(
                        text = "Idle — no grace or lock active",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (devInfoEnabled) {
                val now = System.currentTimeMillis()
                val fmt = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                val lines = buildList {
                    add("now              = ${fmt.format(java.util.Date(now))}")
                    add("lastOpened       = ${lastOpenedMs?.let { fmt.format(java.util.Date(it)) } ?: "null"}")
                    add("graceExpiryMs    = ${rawCupState?.graceExpiryMs ?: 0L} (${rawCupState?.graceExpiryMs?.let { if (it > 0L) fmt.format(java.util.Date(it)) else "—" } ?: "—"})")
                    add("lockedUntilMs    = ${rawCupState?.lockedUntilMs ?: 0L} (${rawCupState?.lockedUntilMs?.let { if (it > 0L) fmt.format(java.util.Date(it)) else "—" } ?: "—"})")
                    add("graceRemainingMs = $graceRemainingMs")
                    add("lockRemainingMs  = $lockRemainingMs")
                    add("cupGracePeriod   = ${graceMinutes}m")
                    add("cupLockDuration  = ${lockMinutes}m")
                    add("state            = ${when { lockRemainingMs > 0L -> "LOCKED"; graceRemainingMs > 0L -> "GRACE"; else -> "IDLE" }}")
                }
                DeveloperInfoPanel(lines = lines, label = "CUP raw state")
            }
        }
    }
}

private fun formatCupCountdown(ms: Long): String {
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%dh %02dm %02ds".format(h, m, s)
    else if (m > 0) "%dm %02ds".format(m, s)
    else "${s}s"
}

// ── Shared time limit inline (used inside the limits SectionGroupBox) ─────────

@Composable
private fun SharedLimitInline(
    currentGroupId: Int?,
    sharedGroups: List<com.example.moose.data.db.SharedLimitGroupEntity>,
    groupMembers: List<com.example.moose.data.db.SharedLimitMemberEntity>,
    onSetGroup: (Int?) -> Unit,
    onCreateGroup: (String, Int) -> Unit,
    onAddMember: (Int, String) -> Unit,
    onRemoveMember: (Int, String) -> Unit,
    thisPackageName: String
) {
    var showGroupPicker by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }
    var newGroupLimit by remember { mutableStateOf("") }
    var newMemberPkg by remember { mutableStateOf("") }

    val currentGroup = sharedGroups.firstOrNull { it.id == currentGroupId }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Shared limit group:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (currentGroupId != null) {
                IconButton(onClick = { onSetGroup(null) }) {
                    Icon(Icons.Filled.Cancel, contentDescription = "Unlink shared group")
                }
            }
            TextButton(onClick = { showGroupPicker = true }) {
                Text(if (currentGroupId == null) "Link group" else "Change")
            }
        }

        if (currentGroup != null) {
            Text(
                text = "${currentGroup.name} — limit ${currentGroup.limitMinutes} min",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            groupMembers.forEach { m ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(m.packageName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    if (m.packageName != thisPackageName) {
                        IconButton(onClick = { onRemoveMember(currentGroup.id, m.packageName) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove member")
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedTextField(
                    value = newMemberPkg,
                    onValueChange = { newMemberPkg = it },
                    label = { Text("Add package") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    if (newMemberPkg.isNotBlank()) {
                        onAddMember(currentGroup.id, newMemberPkg.trim())
                        newMemberPkg = ""
                    }
                }) { Text("Add") }
            }
        }
    }

    if (showGroupPicker) {
        AlertDialog(
            onDismissRequest = { showGroupPicker = false },
            title = { Text("Select shared limit group") },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            showGroupPicker = false
                            showCreateDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("Create new group", modifier = Modifier.fillMaxWidth())
                    }
                    HorizontalDivider()
                    if (sharedGroups.isEmpty()) {
                        Text(
                            "No groups yet.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    } else {
                        sharedGroups.forEach { group ->
                            TextButton(
                                onClick = {
                                    onSetGroup(group.id)
                                    onAddMember(group.id, thisPackageName)
                                    showGroupPicker = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${group.name} (${group.limitMinutes} min)", modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showGroupPicker = false }) { Text("Cancel") } }
        )
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create shared limit group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newGroupName,
                        onValueChange = { newGroupName = it },
                        label = { Text("Group name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newGroupLimit,
                        onValueChange = { newGroupLimit = it.filter { c -> c.isDigit() } },
                        label = { Text("Limit (minutes)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val limit = newGroupLimit.toIntOrNull()
                    if (newGroupName.isNotBlank() && limit != null && limit > 0) {
                        onCreateGroup(newGroupName.trim(), limit)
                        newGroupName = ""
                        newGroupLimit = ""
                        showCreateDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateDialog = false
                    newGroupName = ""
                    newGroupLimit = ""
                }) { Text("Cancel") }
            }
        )
    }
}

// ── Per-criterion debug panel ─────────────────────────────────────────────────

@Composable
private fun CriterionDebugPanel(
    info: CriterionDebugInfo,
    mode: com.example.moose.data.db.CriterionMode
) {
    val lines = buildList {
        add("── mode: $mode ──────────────────────────────────")
        add("")
        add("SCHEDULE")
        add("  dayBit       = ${info.dayBit} (0=Mon … 6=Sun)")
        add("  dayActive    = ${info.dayActive}")
        add("  windows      = ${info.windowCount} (active=${info.windowsActive})")
        add("  timeActive   = ${info.timeActive}  ← schedule gate")
        add("")
        if (mode == com.example.moose.data.db.CriterionMode.CONDITIONS) {
            add("USAGE CONDITION")
            add("  metric       = ${if (info.useTodayMetrics) "today" else "last24h"}")
            add("  usageMinutes = ${info.usageMinutes}  limit=${info.screenLimitMinutes ?: "∞"}")
            add("  launches     = ${info.launches}  limit=${info.openLimitCount ?: "∞"}")
            add("  enabled      = ${info.usageConditionEnabled}")
            add("  condition    = usageMinutes > limit OR launches > limit")
            add("  result       = ${info.usageConditionMet}  ← usageConditionMet")
            add("")
            add("ALWAYS-BLOCK CONDITION")
            add("  enabled      = ${info.alwaysBlockEnabled}")
            add("  condition    = alwaysBlockEnabled")
            add("  result       = ${info.alwaysBlockMet}  ← alwaysBlockMet")
            add("")
            add("CUP CONDITION")
            add("  cupEnabled   = ${info.cupEnabled}")
            add("  cupLockActive= ${info.cupLockActive}")
            add("  condition    = cupEnabled AND cupLockActive")
            add("  result       = ${info.cupConditionMet}  ← cupConditionMet")
            add("")
            add("DECISION  (CONDITIONS mode)")
            add("  gate         = timeActive=${info.timeActive}")
            add("  trigger      = usageConditionMet OR alwaysBlockMet OR cupConditionMet")
            add("                 = ${info.usageConditionMet} OR ${info.alwaysBlockMet} OR ${info.cupConditionMet}")
        } else {
            add("TASK EXCEPTION")
            add("  tasksEnabled = ${info.tasksEnabled}")
            add("  taskCount    = ${info.taskCount}")
            add("  condition    = tasksEnabled AND taskCount > 0")
            add("  result       = ${info.taskExceptionMet}  ← taskExceptionMet")
            add("")
            add("DECISION  (EXCEPTIONS mode)")
            add("  gate         = timeActive=${info.timeActive}")
            add("  trigger      = NOT taskExceptionMet = NOT ${info.taskExceptionMet}")
        }
        add("")
        add("  blocksNow    = ${info.blocksNow}  ◄◄◄ final verdict")
    }
    DeveloperInfoPanel(lines = lines, label = "criterion debug")
}

@Composable
private fun SmallIntField(
    value: Int,
    label: String,
    modifier: Modifier = Modifier,
    onChange: (Int) -> Unit
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    LaunchedEffect(value) { text = value.toString() }
    OutlinedTextField(
        value = text,
        onValueChange = {
            val filtered = it.filter { ch -> ch.isDigit() }
            text = filtered
            filtered.toIntOrNull()?.let { v -> onChange(v) }
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number
        ),
        modifier = modifier
    )
}
