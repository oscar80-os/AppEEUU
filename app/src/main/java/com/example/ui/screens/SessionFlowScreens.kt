package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SessionWithParticipants
import com.example.data.local.WorkerEntity
import com.example.data.model.Course
import com.example.data.model.ParticipantStatus
import com.example.ui.ActiveParticipantEntry
import com.example.ui.ActiveSessionDraft
import com.example.ui.components.LegalDisclaimerCard
import com.example.ui.components.LocalizedAlertDialog
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.PrimaryOrangeButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.SignaturePad
import com.example.ui.components.SignatureStroke
import com.example.ui.components.StatusBadge
import com.example.ui.components.renderSignatureBitmap
import com.example.ui.theme.ObraSeguraTokens
import com.example.util.ExportHelper
import com.example.util.LocaleHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionSetupScreen(
    course: Course,
    languageCode: String,
    activeWorkers: List<WorkerEntity>,
    onQuickAddWorker: (fullName: String, trade: String, onAdded: (Long) -> Unit) -> Unit,
    onStartTurns: (jobSite: String, selectedWorkers: List<WorkerEntity>) -> Unit,
    onBack: () -> Unit,
) {
    var jobSite by rememberSaveable { mutableStateOf("") }
    val selectedIds = rememberSaveable(
        saver = listSaver(
            save = { stateList -> stateList.toList() },
            restore = { saved -> saved.toMutableStateList() },
        ),
    ) { mutableStateListOf<Long>() }
    var showAddWorkerDialog by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                title = {
                    Column {
                        Text(stringResource(R.string.session_setup_title), style = MaterialTheme.typography.titleLarge)
                        Text(
                            course.title.get(languageCode),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(56.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = jobSite,
                    onValueChange = { jobSite = it },
                    label = { Text(stringResource(R.string.session_jobsite_label)) },
                    placeholder = { Text(stringResource(R.string.session_jobsite_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("session_jobsite_input"),
                )

                Text(
                    text = stringResource(R.string.session_select_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                SecondaryOutlinedButton(
                    text = stringResource(R.string.attendance_add_worker_quick),
                    icon = Icons.Rounded.PersonAdd,
                    onClick = { showAddWorkerDialog = true },
                    testTag = "session_quick_add_worker_button",
                )

                if (activeWorkers.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ObraSeguraTokens.colors.warningContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.attendance_no_workers),
                            style = MaterialTheme.typography.bodyLarge,
                            color = ObraSeguraTokens.colors.onWarningContainer,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    Text(
                        text = stringResource(
                            R.string.session_selected_of_total,
                            selectedIds.count { id -> activeWorkers.any { it.id == id } },
                            activeWorkers.size,
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("session_selected_counter"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedIds.clear()
                                selectedIds.addAll(activeWorkers.map { it.id })
                                showError = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .testTag("session_select_all_button"),
                        ) {
                            Text(stringResource(R.string.session_select_all))
                        }
                        OutlinedButton(
                            onClick = {
                                selectedIds.clear()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .testTag("session_clear_all_button"),
                        ) {
                            Text(stringResource(R.string.session_clear_all))
                        }
                    }
                    activeWorkers.forEach { worker ->
                        val checked = selectedIds.contains(worker.id)
                        Surface(
                            onClick = {
                                if (checked) selectedIds.remove(worker.id) else selectedIds.add(worker.id)
                                showError = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .testTag("session_worker_${worker.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (checked) 2.dp else 1.dp,
                                color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = checked, onCheckedChange = null)
                                Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                                    Text(worker.fullName, style = MaterialTheme.typography.titleMedium)
                                    Text(worker.trade, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                if (showError) {
                    Text(
                        text = stringResource(R.string.session_error_no_worker),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                PrimaryOrangeButton(
                    text = stringResource(R.string.session_start_individual, selectedIds.size),
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    onClick = {
                        val chosen = activeWorkers.filter { selectedIds.contains(it.id) }
                        if (chosen.isEmpty()) showError = true else onStartTurns(jobSite, chosen)
                    },
                    testTag = "session_start_turns_button",
                )
            }
        }
    }

    if (showAddWorkerDialog) {
        WorkerEditorDialog(
            initialName = "",
            initialTrade = "",
            isEditing = false,
            onDismiss = { showAddWorkerDialog = false },
            onConfirm = { name, trade ->
                onQuickAddWorker(name, trade) { id ->
                    if (!selectedIds.contains(id)) selectedIds.add(id)
                }
                showAddWorkerDialog = false
            },
        )
    }
}

@Composable
fun WorkerHandoffScreen(
    worker: ActiveParticipantEntry,
    turnIndex: Int,
    totalWorkers: Int,
    onStartQuiz: () -> Unit,
    onAttendedOnlySign: () -> Unit,
    onBack: () -> Unit,
    onWorkerLanguageChange: (String) -> Unit = {},
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondary,
                ) {
                    Text(
                        text = stringResource(R.string.handoff_badge, turnIndex + 1, totalWorkers),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(54.dp),
                    )
                }

                Text(
                    text = stringResource(R.string.handoff_title, worker.workerName),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = stringResource(R.string.handoff_subtitle, worker.workerTrade),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.handoff_language_label, worker.workerName),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FilterChip(
                                selected = worker.participantLanguage != "en",
                                onClick = { onWorkerLanguageChange("es") },
                                label = { Text(stringResource(R.string.lang_short_es)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .testTag("handoff_lang_es"),
                            )
                            FilterChip(
                                selected = worker.participantLanguage == "en",
                                onClick = { onWorkerLanguageChange("en") },
                                label = { Text(stringResource(R.string.lang_short_en)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .testTag("handoff_lang_en"),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                PrimaryOrangeButton(
                    text = stringResource(R.string.handoff_start_quiz),
                    icon = Icons.Rounded.Quiz,
                    onClick = onStartQuiz,
                    testTag = "handoff_quiz_button",
                )

                SecondaryOutlinedButton(
                    text = stringResource(R.string.handoff_skip_to_sign),
                    icon = Icons.Rounded.Draw,
                    onClick = onAttendedOnlySign,
                    testTag = "handoff_attended_only_button",
                )

                SecondaryOutlinedButton(
                    text = stringResource(R.string.action_back),
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onClick = onBack,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndividualSignatureScreen(
    worker: ActiveParticipantEntry,
    isLastWorker: Boolean,
    onSaveSignature: (Bitmap, onError: () -> Unit) -> Unit,
    onBack: () -> Unit,
) {
    // Normalized [0..1] strokes persist cleanly across portrait <-> landscape rotation
    val normalizedStrokes = rememberSaveable(
        worker.workerId,
        saver = listSaver(
            save = { stateList ->
                stateList.map { stroke ->
                    FloatArray(stroke.points.size * 2).also { arr ->
                        stroke.points.forEachIndexed { idx, pt ->
                            arr[idx * 2] = pt.x
                            arr[idx * 2 + 1] = pt.y
                        }
                    }
                }
            },
            restore = { saved ->
                saved.map { arr ->
                    val pts = buildList(arr.size / 2) {
                        var i = 0
                        while (i + 1 < arr.size) {
                            add(Offset(arr[i], arr[i + 1]))
                            i += 2
                        }
                    }
                    SignatureStroke(pts)
                }.toMutableStateList()
            },
        ),
    ) { mutableStateListOf<SignatureStroke>() }
    var canvasWidth by rememberSaveable { mutableFloatStateOf(800f) }
    var canvasHeight by rememberSaveable { mutableFloatStateOf(400f) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val displayStrokes = remember(normalizedStrokes.toList(), canvasWidth, canvasHeight) {
        normalizedStrokes.map { stroke ->
            SignatureStroke(
                stroke.points.map { pt ->
                    Offset(pt.x * canvasWidth, pt.y * canvasHeight)
                },
            )
        }
    }

    val noSigError = stringResource(R.string.attendance_error_no_signature)
    val genericError = stringResource(R.string.error_generic)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                title = { Text(stringResource(R.string.sig_title), style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(56.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.sig_worker_header, worker.workerName, worker.workerTrade),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        StatusBadge(status = worker.status)
                        Text(
                            text = if (worker.quizCompleted && worker.totalQuestions > 0) {
                                stringResource(
                                    R.string.sig_score_line,
                                    worker.correctAnswers,
                                    worker.totalQuestions,
                                    worker.scorePercent,
                                )
                            } else {
                                stringResource(R.string.sig_attended_only_line)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                SignaturePad(
                    strokes = displayStrokes,
                    onStrokeStart = { start ->
                        val safeW = if (canvasWidth > 1f) canvasWidth else 800f
                        val safeH = if (canvasHeight > 1f) canvasHeight else 400f
                        val norm = Offset(
                            (start.x / safeW).coerceIn(0f, 1f),
                            (start.y / safeH).coerceIn(0f, 1f),
                        )
                        normalizedStrokes.add(SignatureStroke(listOf(norm)))
                        errorMsg = null
                    },
                    onStrokeMove = { pt ->
                        val lastIdx = normalizedStrokes.lastIndex
                        if (lastIdx >= 0) {
                            val safeW = if (canvasWidth > 1f) canvasWidth else 800f
                            val safeH = if (canvasHeight > 1f) canvasHeight else 400f
                            val norm = Offset(
                                (pt.x / safeW).coerceIn(0f, 1f),
                                (pt.y / safeH).coerceIn(0f, 1f),
                            )
                            val current = normalizedStrokes[lastIdx]
                            normalizedStrokes[lastIdx] = current.copy(points = current.points + norm)
                        }
                    },
                    onSizeChanged = { w, h ->
                        canvasWidth = w
                        canvasHeight = h
                    },
                )

                SecondaryOutlinedButton(
                    text = stringResource(R.string.attendance_signature_clear),
                    icon = Icons.Rounded.Clear,
                    enabled = normalizedStrokes.isNotEmpty(),
                    onClick = { normalizedStrokes.clear() },
                    testTag = "signature_clear_button",
                )

                errorMsg?.let {
                    Text(it, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.error)
                }

                PrimaryOrangeButton(
                    text = stringResource(
                        if (isLastWorker) R.string.sig_confirm_finish else R.string.sig_confirm_next,
                    ),
                    icon = Icons.Rounded.CheckCircle,
                    enabled = !isSaving,
                    onClick = {
                        if (normalizedStrokes.isEmpty()) {
                            errorMsg = noSigError
                        } else {
                            isSaving = true
                            val bmp = renderSignatureBitmap(
                                strokes = displayStrokes,
                                canvasWidth = canvasWidth,
                                canvasHeight = canvasHeight,
                            )
                            onSaveSignature(bmp) {
                                isSaving = false
                                errorMsg = genericError
                            }
                        }
                    },
                    testTag = "signature_confirm_button",
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionSummaryScreen(
    draft: ActiveSessionDraft,
    course: Course,
    savedSession: SessionWithParticipants?,
    languageCode: String,
    onSaveSession: (onError: () -> Unit) -> Unit,
    onDoneHome: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var showPdfLangDialog by remember { mutableStateOf(false) }

    val genericError = stringResource(R.string.error_generic)
    val exportError = stringResource(R.string.records_export_error)
    val shareTitle = stringResource(R.string.records_share_chooser)

    // Back after saving always goes straight to Home (prevents duplicate saves).
    BackHandler(enabled = savedSession != null) {
        onDoneHome()
    }

    val passedCount = draft.participants.count { it.status == ParticipantStatus.PASSED }
    val failedCount = draft.participants.count { it.status == ParticipantStatus.FAILED }
    val attendedCount = draft.participants.count { it.status == ParticipantStatus.ATTENDED_ONLY }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                title = { Text(stringResource(R.string.summary_title), style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    if (savedSession != null) {
                        IconButton(onClick = onDoneHome, modifier = Modifier.size(56.dp)) {
                            Icon(Icons.Rounded.Home, contentDescription = stringResource(R.string.summary_go_home))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (savedSession != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = ObraSeguraTokens.colors.successContainer,
                        border = BorderStroke(2.dp, ObraSeguraTokens.colors.success),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = ObraSeguraTokens.colors.success, modifier = Modifier.size(48.dp))
                            Text(stringResource(R.string.summary_saved_title), style = MaterialTheme.typography.headlineSmall, color = ObraSeguraTokens.colors.onSuccessContainer)
                            Text(stringResource(R.string.summary_saved_body), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                        }
                    }
                }

                Text(course.title.get(languageCode), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(R.string.summary_counts, passedCount, failedCount, attendedCount),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                )

                draft.participants.forEach { p ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.workerName, style = MaterialTheme.typography.titleMedium)
                                    val langLabel = stringResource(
                                        if (p.participantLanguage == "en") R.string.lang_short_en else R.string.lang_short_es,
                                    )
                                    Text(
                                        "${p.workerTrade} • $langLabel",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (p.quizCompleted && p.totalQuestions > 0) {
                                        Text("${p.correctAnswers}/${p.totalQuestions} (${p.scorePercent}%)", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            StatusBadge(status = p.status)
                        }
                    }
                }

                LegalDisclaimerCard()

                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge) }

                if (savedSession == null) {
                    PrimaryOrangeButton(
                        text = stringResource(R.string.summary_save_button),
                        icon = Icons.Rounded.Save,
                        enabled = !isSaving,
                        onClick = {
                            isSaving = true
                            errorMsg = null
                            onSaveSession {
                                isSaving = false
                                errorMsg = genericError
                            }
                        },
                        testTag = "summary_save_session_button",
                    )
                } else {
                    PrimaryOrangeButton(
                        text = stringResource(R.string.summary_share_pdf),
                        icon = Icons.Rounded.PictureAsPdf,
                        onClick = { showPdfLangDialog = true },
                        testTag = "summary_share_pdf_button",
                    )
                    PrimaryNavyButton(
                        text = stringResource(R.string.summary_go_home),
                        icon = Icons.Rounded.Home,
                        onClick = onDoneHome,
                        testTag = "summary_home_button",
                    )
                }
            }
        }
    }

    if (showPdfLangDialog && savedSession != null) {
        PdfLanguageDialog(
            defaultLanguage = languageCode,
            onDismiss = { showPdfLangDialog = false },
            onConfirm = { chosenLang ->
                showPdfLangDialog = false
                scope.launch {
                    val localizedCtx = LocaleHelper.createLocalizedContext(context, chosenLang)
                    ExportHelper.generateSessionPdf(localizedCtx, savedSession, chosenLang)
                        .onSuccess { pdf ->
                            ExportHelper.shareFile(context, pdf, "application/pdf", shareTitle)
                        }
                        .onFailure { errorMsg = exportError }
                }
            },
        )
    }
}

@Composable
fun PdfLanguageDialog(
    defaultLanguage: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var chosenLang by remember(defaultLanguage) {
        mutableStateOf(if (defaultLanguage == "en") "en" else "es")
    }
    LocalizedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pdf_lang_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.pdf_lang_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilterChip(
                        selected = chosenLang == "es",
                        onClick = { chosenLang = "es" },
                        label = { Text(stringResource(R.string.lang_short_es)) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("pdf_lang_es"),
                    )
                    FilterChip(
                        selected = chosenLang == "en",
                        onClick = { chosenLang = "en" },
                        label = { Text(stringResource(R.string.lang_short_en)) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("pdf_lang_en"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(chosenLang) },
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .testTag("pdf_lang_confirm_button"),
            ) {
                Text(stringResource(R.string.action_continue))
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
