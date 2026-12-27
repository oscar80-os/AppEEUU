package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeleteWorkerOutcome
import com.example.data.local.SessionWithParticipants
import com.example.data.local.WorkerEntity
import com.example.data.model.Course
import com.example.ui.components.LocalizedAlertDialog
import com.example.ui.components.PrimaryOrangeButton
import com.example.ui.theme.ObraSeguraTokens
import com.example.util.LocaleHelper
import com.example.util.TrainingLogic

@Composable
fun TeamScreen(
    allWorkers: List<WorkerEntity>,
    sessions: List<SessionWithParticipants>,
    courses: List<Course>,
    languageCode: String,
    reminderDays: Int = 0,
    onAddWorker: (fullName: String, trade: String) -> Unit,
    onUpdateWorker: (worker: WorkerEntity, fullName: String, trade: String) -> Unit,
    onSetArchived: (workerId: Long, archived: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isVerifyingPin: Boolean = false,
    pendingWorkerIds: Set<Long> = emptySet(),
    onDeleteArchivedWorkerWithPin: (workerId: Long, currentPin: String, onResult: (DeleteWorkerOutcome) -> Unit) -> Unit = { _, _, cb ->
        cb(DeleteWorkerOutcome.WRONG_PIN_OR_LOCKED)
    },
) {
    val activeWorkers = remember(allWorkers) { allWorkers.filter { !it.isArchived } }
    val archivedWorkers = remember(allWorkers) { allWorkers.filter { it.isArchived } }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var detailWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var deletingWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var deletedNotice by remember { mutableStateOf(false) }
    var blockedPendingNotice by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    val displayed = if (selectedTab == 0) activeWorkers else archivedWorkers

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.team_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.team_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObraSeguraTokens.colors.navySoft,
                    border = BorderStroke(1.dp, ObraSeguraTokens.colors.subtleBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PrivacyTip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.team_privacy_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                PrimaryOrangeButton(
                    text = stringResource(R.string.team_add_button),
                    icon = Icons.Rounded.PersonAdd,
                    onClick = { showAddDialog = true },
                    testTag = "team_add_worker_button",
                )

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)),
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text(
                                text = stringResource(R.string.team_tab_active, activeWorkers.size),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 56.dp)
                            .testTag("team_tab_active"),
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                text = stringResource(R.string.team_tab_archived, archivedWorkers.size),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 56.dp)
                            .testTag("team_tab_archived"),
                    )
                }

                if (deletedNotice) {
                    Text(
                        text = stringResource(R.string.team_delete_done),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = ObraSeguraTokens.colors.success,
                    )
                }
            }
        }

        if (displayed.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = stringResource(
                            if (selectedTab == 0) R.string.team_empty_active
                            else R.string.team_empty_archived,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        } else {
            items(displayed, key = { it.id }) { worker ->
                val summary = remember(worker.id, sessions, courses, reminderDays) {
                    TrainingLogic.workerCourseSummary(
                        workerId = worker.id,
                        sessions = sessions,
                        courses = courses,
                        reminderDays = reminderDays,
                    )
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("worker_card_${worker.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = { detailWorker = worker },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("worker_detail_${worker.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = worker.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = worker.trade,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (courses.isNotEmpty()) {
                                        Text(
                                            text = "${stringResource(R.string.team_detail_approved)}: ${summary.approvedCourses.size}/${courses.size}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (summary.pendingCourses.isEmpty()) {
                                                ObraSeguraTokens.colors.success
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                        )
                                    }
                                    if (reminderDays > 0 && summary.dueForReviewCourses.isNotEmpty()) {
                                        Text(
                                            text = stringResource(
                                                R.string.team_card_due_badge,
                                                summary.dueForReviewCourses.size,
                                            ),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = ObraSeguraTokens.colors.onWarningContainer,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = stringResource(R.string.team_card_tap_hint),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                onClick = { editingWorker = worker },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .testTag("worker_edit_${worker.id}"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.action_edit),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 6.dp),
                                    )
                                }
                            }
                            Surface(
                                onClick = { onSetArchived(worker.id, !worker.isArchived) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .testTag("worker_archive_${worker.id}"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (worker.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(
                                            if (worker.isArchived) R.string.action_restore
                                            else R.string.action_archive,
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 6.dp),
                                    )
                                }
                            }
                        }

                        if (worker.isArchived) {
                            OutlinedButton(
                                onClick = {
                                    deletedNotice = false
                                    if (worker.id in pendingWorkerIds) {
                                        blockedPendingNotice = true
                                    } else {
                                        blockedPendingNotice = false
                                        deletingWorker = worker
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .testTag("worker_delete_permanent_${worker.id}"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteForever,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(R.string.team_delete_permanent),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showAddDialog) {
        WorkerEditorDialog(
            initialName = "",
            initialTrade = "",
            isEditing = false,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, trade ->
                onAddWorker(name, trade)
                showAddDialog = false
            },
        )
    }

    editingWorker?.let { worker ->
        WorkerEditorDialog(
            initialName = worker.fullName,
            initialTrade = worker.trade,
            isEditing = true,
            onDismiss = { editingWorker = null },
            onConfirm = { name, trade ->
                onUpdateWorker(worker, name, trade)
                editingWorker = null
            },
        )
    }

    detailWorker?.let { worker ->
        val summary = remember(worker.id, sessions, courses, reminderDays) {
            TrainingLogic.workerCourseSummary(
                workerId = worker.id,
                sessions = sessions,
                courses = courses,
                reminderDays = reminderDays,
            )
        }
        LocalizedAlertDialog(
            onDismissRequest = { detailWorker = null },
            title = {
                Column {
                    Text(
                        text = worker.fullName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = worker.trade,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val lastDateLabel = if (summary.lastCompletedAtMillis > 0L) {
                        LocaleHelper.formatDateTime(summary.lastCompletedAtMillis, languageCode)
                    } else {
                        stringResource(R.string.team_detail_none)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObraSeguraTokens.colors.navySoft,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.team_detail_last_date, lastDateLabel),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = ObraSeguraTokens.colors.success,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "${stringResource(R.string.team_detail_approved)} (${summary.approvedCourses.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = ObraSeguraTokens.colors.success,
                        )
                    }
                    if (summary.approvedCourses.isEmpty()) {
                        Text(
                            text = stringResource(R.string.team_detail_none),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        summary.approvedCourses.forEach { course ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ObraSeguraTokens.colors.successContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = course.title.get(languageCode),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ObraSeguraTokens.colors.onSuccessContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PendingActions,
                            contentDescription = null,
                            tint = ObraSeguraTokens.colors.onWarningContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "${stringResource(R.string.team_detail_pending)} (${summary.pendingCourses.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (summary.pendingCourses.isEmpty()) {
                        Text(
                            text = stringResource(R.string.team_detail_none),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        summary.pendingCourses.forEach { course ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ObraSeguraTokens.colors.warningContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = course.title.get(languageCode),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ObraSeguraTokens.colors.onWarningContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    if (reminderDays > 0 && summary.dueForReviewCourses.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.team_detail_due_review, reminderDays),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        summary.dueForReviewCourses.forEach { course ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ObraSeguraTokens.colors.navySoft,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = course.title.get(languageCode),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { detailWorker = null },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.action_close), style = MaterialTheme.typography.labelLarge)
                }
            },
        )
    }

    deletingWorker?.let { worker ->
        val pendingTalkErr = stringResource(R.string.team_delete_pending_talk_error)
        DeleteArchivedWorkerPinDialog(
            workerName = worker.fullName,
            isVerifying = isVerifyingPin,
            onDismiss = { if (!isVerifyingPin) deletingWorker = null },
            onConfirmPin = { pin, onError ->
                onDeleteArchivedWorkerWithPin(worker.id, pin) { outcome ->
                    when (outcome) {
                        DeleteWorkerOutcome.DELETED -> {
                            deletingWorker = null
                            blockedPendingNotice = false
                            deletedNotice = true
                        }
                        DeleteWorkerOutcome.BLOCKED_PENDING_TALK -> {
                            deletingWorker = null
                            blockedPendingNotice = true
                            onError(pendingTalkErr)
                        }
                        else -> onError(null)
                    }
                }
            },
        )
    }

    if (blockedPendingNotice) {
        LocalizedAlertDialog(
            onDismissRequest = { blockedPendingNotice = false },
            title = { Text(stringResource(R.string.team_delete_permanent)) },
            text = {
                Text(
                    text = stringResource(R.string.team_delete_pending_talk_error),
                    modifier = Modifier.testTag("team_delete_pending_error"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { blockedPendingNotice = false },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
fun WorkerEditorDialog(
    initialName: String,
    initialTrade: String,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, trade: String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var trade by remember { mutableStateOf(initialTrade) }
    var showNameError by remember { mutableStateOf(false) }
    var showTradeError by remember { mutableStateOf(false) }

    val tradeSuggestions = listOf(
        stringResource(R.string.team_trade_construction),
        stringResource(R.string.team_trade_cleaning),
        stringResource(R.string.team_trade_landscaping),
        stringResource(R.string.team_trade_painting),
        stringResource(R.string.team_trade_electrical),
        stringResource(R.string.team_trade_general),
    )

    LocalizedAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (isEditing) R.string.team_dialog_edit_title
                    else R.string.team_dialog_add_title,
                ),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        showNameError = false
                    },
                    label = { Text(stringResource(R.string.team_field_name)) },
                    placeholder = { Text(stringResource(R.string.team_field_name_hint)) },
                    singleLine = true,
                    isError = showNameError,
                    supportingText = if (showNameError) {
                        { Text(stringResource(R.string.team_error_name)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("worker_name_input"),
                )
                OutlinedTextField(
                    value = trade,
                    onValueChange = {
                        trade = it
                        showTradeError = false
                    },
                    label = { Text(stringResource(R.string.team_field_trade)) },
                    placeholder = { Text(stringResource(R.string.team_field_trade_hint)) },
                    singleLine = true,
                    isError = showTradeError,
                    supportingText = if (showTradeError) {
                        { Text(stringResource(R.string.team_error_trade)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("worker_trade_input"),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tradeSuggestions.forEach { suggestion ->
                        FilterChip(
                            selected = trade.equals(suggestion, ignoreCase = true),
                            onClick = {
                                trade = suggestion
                                showTradeError = false
                            },
                            label = { Text(suggestion) },
                            modifier = Modifier.heightIn(min = 56.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.team_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val nameOk = name.trim().isNotEmpty()
                    val tradeOk = trade.trim().isNotEmpty()
                    showNameError = !nameOk
                    showTradeError = !tradeOk
                    if (nameOk && tradeOk) {
                        onConfirm(name.trim(), trade.trim())
                    }
                },
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .testTag("worker_save_button"),
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun DeleteArchivedWorkerPinDialog(
    workerName: String,
    isVerifying: Boolean,
    onDismiss: () -> Unit,
    onConfirmPin: (String, onError: (customMessage: String?) -> Unit) -> Unit,
) {
    var currentPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val wrongPinErr = stringResource(R.string.settings_pin_wrong_current)

    LocalizedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.team_delete_dialog_title, workerName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.team_delete_dialog_body))
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            currentPin = it
                            errorText = null
                        }
                    },
                    label = { Text(stringResource(R.string.settings_pin_current_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("team_delete_pin_input"),
                )
                errorText?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isVerifying,
                onClick = {
                    if (currentPin.length < 4) {
                        errorText = wrongPinErr
                    } else {
                        onConfirmPin(currentPin) { custom -> errorText = custom ?: wrongPinErr }
                    }
                },
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .testTag("team_delete_confirm_button"),
            ) {
                Text(
                    text = stringResource(
                        if (isVerifying) R.string.pin_gate_verifying
                        else R.string.team_delete_confirm_button,
                    ),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isVerifying,
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
