package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TrainingRecordEntity
import com.example.data.local.WorkerEntity
import com.example.data.model.Course
import com.example.ui.components.LegalDisclaimerCard
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.PrimaryOrangeButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.SignaturePad
import com.example.ui.components.SignatureStroke
import com.example.ui.components.renderSignatureBitmap
import com.example.ui.theme.ObraSeguraTokens
import com.example.util.ExportHelper
import com.example.util.LocaleHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    course: Course,
    correctAnswers: Int,
    totalQuestions: Int,
    languageCode: String,
    activeWorkers: List<WorkerEntity>,
    onQuickAddWorker: (fullName: String, trade: String, onAdded: (Long) -> Unit) -> Unit,
    onSaveRecord: (
        selectedWorkers: List<WorkerEntity>,
        signatureBitmap: android.graphics.Bitmap,
        onSaved: (TrainingRecordEntity) -> Unit,
        onError: () -> Unit,
    ) -> Unit,
    onBack: () -> Unit,
    onDoneHome: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nowMillis = remember { System.currentTimeMillis() }
    val scorePercent = if (totalQuestions > 0) ((correctAnswers * 100f) / totalQuestions).toInt() else 100

    val selectedWorkerIds = remember { mutableStateListOf<Long>() }
    val strokes = remember { mutableStateListOf<SignatureStroke>() }
    var canvasWidth by remember { mutableFloatStateOf(800f) }
    var canvasHeight by remember { mutableFloatStateOf(300f) }

    var showAddWorkerDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var savedRecord by remember { mutableStateOf<TrainingRecordEntity?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val noWorkerError = stringResource(R.string.attendance_error_no_worker)
    val noSignatureError = stringResource(R.string.attendance_error_no_signature)
    val genericError = stringResource(R.string.error_generic)
    val exportError = stringResource(R.string.records_export_error)
    val shareTitle = stringResource(R.string.records_share_chooser)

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
                    Text(
                        text = stringResource(R.string.attendance_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = if (savedRecord != null) onDoneHome else onBack,
                        modifier = Modifier.testTag("attendance_back_button"),
                    ) {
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
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val record = savedRecord
                if (record != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = ObraSeguraTokens.colors.successContainer,
                        border = BorderStroke(2.dp, ObraSeguraTokens.colors.success),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ObraSeguraTokens.colors.success,
                                modifier = Modifier.size(60.dp),
                            )
                            Text(
                                text = stringResource(R.string.attendance_saved_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = ObraSeguraTokens.colors.onSuccessContainer,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.attendance_saved_body),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = LocaleHelper.formatDateTime(record.completedAtMillis, languageCode),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    LegalDisclaimerCard()

                    PrimaryOrangeButton(
                        text = stringResource(R.string.attendance_export_pdf),
                        icon = Icons.Rounded.PictureAsPdf,
                        onClick = {
                            scope.launch {
                                val localizedCtx = LocaleHelper.createLocalizedContext(context, languageCode)
                                ExportHelper.generateRecordPdf(localizedCtx, record, languageCode)
                                    .onSuccess { pdf ->
                                        ExportHelper.shareFile(
                                            context = context,
                                            file = pdf,
                                            mimeType = "application/pdf",
                                            chooserTitle = shareTitle,
                                        )
                                    }
                                    .onFailure {
                                        errorMessage = exportError
                                    }
                            }
                        },
                        testTag = "attendance_share_pdf_button",
                    )

                    PrimaryNavyButton(
                        text = stringResource(R.string.attendance_go_home),
                        icon = Icons.Rounded.Home,
                        onClick = onDoneHome,
                        testTag = "attendance_home_button",
                    )

                    errorMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    // Summary card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.attendance_course_label,
                                    course.title.get(languageCode),
                                ),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.attendance_score_label, scorePercent),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = ObraSeguraTokens.colors.success,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "${stringResource(R.string.attendance_datetime_label)}: ${
                                        LocaleHelper.formatDateTime(nowMillis, languageCode)
                                    }",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // Worker selection
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.attendance_select_worker_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        if (selectedWorkerIds.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.attendance_selected_count,
                                        selectedWorkerIds.size,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    SecondaryOutlinedButton(
                        text = stringResource(R.string.attendance_add_worker_quick),
                        icon = Icons.Rounded.PersonAdd,
                        onClick = { showAddWorkerDialog = true },
                        testTag = "attendance_quick_add_worker_button",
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
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            activeWorkers.forEach { worker ->
                                val isChecked = selectedWorkerIds.contains(worker.id)
                                Surface(
                                    onClick = {
                                        if (isChecked) selectedWorkerIds.remove(worker.id)
                                        else selectedWorkerIds.add(worker.id)
                                        errorMessage = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("attendance_worker_${worker.id}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isChecked) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = if (isChecked) 2.dp else 1.dp,
                                        color = if (isChecked) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = null,
                                        )
                                        Column(
                                            modifier = Modifier
                                                .padding(start = 10.dp)
                                                .weight(1f),
                                        ) {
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
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Signature
                    Text(
                        text = stringResource(R.string.attendance_signature_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    SignaturePad(
                        strokes = strokes,
                        onStrokeStart = { start ->
                            strokes.add(SignatureStroke(listOf(start)))
                            errorMessage = null
                        },
                        onStrokeMove = { point ->
                            val lastIdx = strokes.lastIndex
                            if (lastIdx >= 0) {
                                val current = strokes[lastIdx]
                                strokes[lastIdx] = current.copy(points = current.points + point)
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
                        enabled = strokes.isNotEmpty(),
                        onClick = { strokes.clear() },
                        testTag = "attendance_clear_signature_button",
                    )

                    errorMessage?.let { msg ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }

                    PrimaryOrangeButton(
                        text = stringResource(R.string.attendance_save_button),
                        icon = Icons.Rounded.Save,
                        enabled = !isSaving,
                        onClick = {
                            val chosen = activeWorkers.filter { selectedWorkerIds.contains(it.id) }
                            when {
                                chosen.isEmpty() -> errorMessage = noWorkerError
                                strokes.isEmpty() -> errorMessage = noSignatureError
                                else -> {
                                    isSaving = true
                                    errorMessage = null
                                    val bitmap = renderSignatureBitmap(
                                        strokes = strokes.toList(),
                                        canvasWidth = canvasWidth,
                                        canvasHeight = canvasHeight,
                                    )
                                    onSaveRecord(
                                        chosen,
                                        bitmap,
                                        { saved ->
                                            isSaving = false
                                            savedRecord = saved
                                        },
                                        {
                                            isSaving = false
                                            errorMessage = genericError
                                        },
                                    )
                                }
                            }
                        },
                        testTag = "attendance_save_button",
                    )
                }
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
                onQuickAddWorker(name, trade) { newId ->
                    if (!selectedWorkerIds.contains(newId)) {
                        selectedWorkerIds.add(newId)
                    }
                }
                showAddWorkerDialog = false
            },
        )
    }
}
