package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SessionWithParticipants
import com.example.data.local.WorkerEntity
import com.example.data.model.Course
import com.example.data.model.ParticipantStatus
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.ObraSeguraTokens
import com.example.util.ExportHelper
import com.example.util.LocaleHelper
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class DateRangeFilter { ALL, TODAY, DAYS_7, DAYS_30 }

@Composable
fun RecordsScreen(
    sessions: List<SessionWithParticipants>,
    courses: List<Course>,
    workers: List<WorkerEntity>,
    languageCode: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shareTitle = stringResource(R.string.records_share_chooser)
    val exportError = stringResource(R.string.records_export_error)

    var dateFilter by remember { mutableStateOf(DateRangeFilter.ALL) }
    var courseFilterId by remember { mutableStateOf<String?>(null) }
    var workerFilterId by remember { mutableStateOf<Long?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pendingPdfSession by remember { mutableStateOf<SessionWithParticipants?>(null) }

    val filteredSessions = remember(sessions, dateFilter, courseFilterId, workerFilterId) {
        val now = System.currentTimeMillis()
        val startOfToday = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        sessions.filter { swp ->
            val s = swp.session
            val dateOk = when (dateFilter) {
                DateRangeFilter.ALL -> true
                DateRangeFilter.TODAY -> s.createdAtMillis >= startOfToday
                DateRangeFilter.DAYS_7 -> s.createdAtMillis >= now - 7L * 24 * 60 * 60 * 1000
                DateRangeFilter.DAYS_30 -> s.createdAtMillis >= now - 30L * 24 * 60 * 60 * 1000
            }
            val courseOk = courseFilterId == null || s.courseId == courseFilterId
            val workerOk = workerFilterId == null || swp.participants.any { it.workerId == workerFilterId }
            dateOk && courseOk && workerOk
        }
    }

    val hasFilters = dateFilter != DateRangeFilter.ALL || courseFilterId != null || workerFilterId != null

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.records_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.records_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.records_count_label, filteredSessions.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                // Filter: Date
                Text(
                    text = stringResource(R.string.records_filter_date),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = dateFilter == DateRangeFilter.ALL,
                        onClick = { dateFilter = DateRangeFilter.ALL },
                        label = { Text(stringResource(R.string.records_filter_all)) },
                        modifier = Modifier.heightIn(min = 56.dp),
                    )
                    FilterChip(
                        selected = dateFilter == DateRangeFilter.TODAY,
                        onClick = { dateFilter = DateRangeFilter.TODAY },
                        label = { Text(stringResource(R.string.records_filter_date_today)) },
                        modifier = Modifier.heightIn(min = 56.dp),
                    )
                    FilterChip(
                        selected = dateFilter == DateRangeFilter.DAYS_7,
                        onClick = { dateFilter = DateRangeFilter.DAYS_7 },
                        label = { Text(stringResource(R.string.records_filter_date_7days)) },
                        modifier = Modifier.heightIn(min = 56.dp),
                    )
                    FilterChip(
                        selected = dateFilter == DateRangeFilter.DAYS_30,
                        onClick = { dateFilter = DateRangeFilter.DAYS_30 },
                        label = { Text(stringResource(R.string.records_filter_date_30days)) },
                        modifier = Modifier.heightIn(min = 56.dp),
                    )
                }

                // Filter: Course
                if (courses.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.records_filter_course),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = courseFilterId == null,
                            onClick = { courseFilterId = null },
                            label = { Text(stringResource(R.string.records_filter_all)) },
                            modifier = Modifier.heightIn(min = 56.dp),
                        )
                        courses.forEach { course ->
                            FilterChip(
                                selected = courseFilterId == course.id,
                                onClick = { courseFilterId = course.id },
                                label = { Text(course.title.get(languageCode)) },
                                modifier = Modifier.heightIn(min = 56.dp),
                            )
                        }
                    }
                }

                // Filter: Worker
                if (workers.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.records_filter_worker),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = workerFilterId == null,
                            onClick = { workerFilterId = null },
                            label = { Text(stringResource(R.string.records_filter_all)) },
                            modifier = Modifier.heightIn(min = 56.dp),
                        )
                        workers.forEach { worker ->
                            FilterChip(
                                selected = workerFilterId == worker.id,
                                onClick = { workerFilterId = worker.id },
                                label = { Text(worker.fullName) },
                                modifier = Modifier.heightIn(min = 56.dp),
                            )
                        }
                    }
                }

                if (hasFilters) {
                    TextButton(
                        onClick = {
                            dateFilter = DateRangeFilter.ALL
                            courseFilterId = null
                            workerFilterId = null
                        },
                        modifier = Modifier
                            .heightIn(min = 56.dp)
                            .testTag("records_clear_filters_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterAltOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.records_clear_filters),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }

                SecondaryOutlinedButton(
                    text = stringResource(R.string.records_export_csv),
                    icon = Icons.Rounded.TableChart,
                    enabled = filteredSessions.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            errorMsg = null
                            val localizedCtx = LocaleHelper.createLocalizedContext(context, languageCode)
                            ExportHelper.generateCsv(localizedCtx, filteredSessions, languageCode)
                                .onSuccess { csv ->
                                    ExportHelper.shareFile(
                                        context = context,
                                        file = csv,
                                        mimeType = "text/csv",
                                        chooserTitle = shareTitle,
                                    )
                                }
                                .onFailure { errorMsg = exportError }
                        }
                    },
                    testTag = "records_export_csv_button",
                )

                errorMsg?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        if (filteredSessions.isEmpty()) {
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
                        text = stringResource(R.string.records_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        } else {
            items(filteredSessions, key = { it.session.id }) { swp ->
                val session = swp.session
                val passedCount = swp.participants.count { it.participantStatus == ParticipantStatus.PASSED }
                val failedCount = swp.participants.count { it.participantStatus == ParticipantStatus.FAILED }
                val attendedCount = swp.participants.count { it.participantStatus == ParticipantStatus.ATTENDED_ONLY }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("record_card_${session.id}"),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = session.localizedCourseTitle(languageCode),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = LocaleHelper.formatDateTime(session.createdAtMillis, languageCode),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (session.supervisorName.isNotBlank()) {
                            Text(
                                text = "${stringResource(R.string.pdf_supervisor_label)} ${session.supervisorName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (session.jobSite.isNotBlank()) {
                            Text(
                                text = "${stringResource(R.string.pdf_jobsite_label)} ${session.jobSite}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        val talkLang = if (session.talkLanguage == "en") {
                            stringResource(R.string.onboarding_lang_en)
                        } else {
                            stringResource(R.string.onboarding_lang_es)
                        }
                        Text(
                            text = "${stringResource(R.string.pdf_talk_language_label)} $talkLang",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (session.isLegacyGroup) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ObraSeguraTokens.colors.warningContainer,
                                border = BorderStroke(1.dp, ObraSeguraTokens.colors.warning),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = ObraSeguraTokens.colors.onWarningContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.legacy_group_label),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = ObraSeguraTokens.colors.onWarningContainer,
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(
                                    R.string.summary_counts,
                                    passedCount,
                                    failedCount,
                                    attendedCount,
                                ),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.records_attendees_label, swp.participants.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            swp.participants.forEach { p ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        val pLang = p.participantLanguage.ifBlank { session.talkLanguage }
                                        val pLangLabel = stringResource(
                                            if (pLang == "en") R.string.lang_short_en else R.string.lang_short_es,
                                        )
                                        Text(
                                            text = if (p.workerTrade.isNotBlank()) "${p.workerName} (${p.workerTrade})" else p.workerName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        val scorePart = if (p.participantStatus != ParticipantStatus.ATTENDED_ONLY && p.totalQuestions > 0) {
                                            "${p.correctAnswers}/${p.totalQuestions} (${p.scorePercent}%) • $pLangLabel"
                                        } else {
                                            pLangLabel
                                        }
                                        Text(
                                            text = scorePart,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    StatusBadge(status = p.participantStatus)
                                }
                            }
                        }

                        PrimaryNavyButton(
                            text = "${stringResource(R.string.legal_doc_title)} (${stringResource(R.string.records_export_pdf_item)})",
                            icon = Icons.Rounded.PictureAsPdf,
                            onClick = { pendingPdfSession = swp },
                            testTag = "record_pdf_${session.id}",
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    pendingPdfSession?.let { targetSession ->
        PdfLanguageDialog(
            defaultLanguage = languageCode,
            onDismiss = { pendingPdfSession = null },
            onConfirm = { chosenLang ->
                pendingPdfSession = null
                scope.launch {
                    errorMsg = null
                    val localizedCtx = LocaleHelper.createLocalizedContext(context, chosenLang)
                    ExportHelper.generateSessionPdf(localizedCtx, targetSession, chosenLang)
                        .onSuccess { pdf ->
                            ExportHelper.shareFile(
                                context = context,
                                file = pdf,
                                mimeType = "application/pdf",
                                chooserTitle = shareTitle,
                            )
                        }
                        .onFailure { errorMsg = exportError }
                }
            },
        )
    }
}
