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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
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
import com.example.data.local.TrainingRecordEntity
import com.example.data.local.WorkerEntity
import com.example.data.model.Course
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.theme.ObraSeguraTokens
import com.example.util.ExportHelper
import com.example.util.LocaleHelper
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class DateRangeFilter { ALL, TODAY, DAYS_7, DAYS_30 }

@Composable
fun RecordsScreen(
    records: List<TrainingRecordEntity>,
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

    val filteredRecords = remember(records, dateFilter, courseFilterId, workerFilterId) {
        val now = System.currentTimeMillis()
        val startOfToday = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        records.filter { rec ->
            val dateOk = when (dateFilter) {
                DateRangeFilter.ALL -> true
                DateRangeFilter.TODAY -> rec.completedAtMillis >= startOfToday
                DateRangeFilter.DAYS_7 -> rec.completedAtMillis >= now - 7L * 24 * 60 * 60 * 1000
                DateRangeFilter.DAYS_30 -> rec.completedAtMillis >= now - 30L * 24 * 60 * 60 * 1000
            }
            val courseOk = courseFilterId == null || rec.courseId == courseFilterId
            val workerOk = workerFilterId == null || rec.workerIds().contains(workerFilterId)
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
                    Column {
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
                            text = stringResource(R.string.records_count_label, filteredRecords.size),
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
                    )
                    FilterChip(
                        selected = dateFilter == DateRangeFilter.TODAY,
                        onClick = { dateFilter = DateRangeFilter.TODAY },
                        label = { Text(stringResource(R.string.records_filter_date_today)) },
                    )
                    FilterChip(
                        selected = dateFilter == DateRangeFilter.DAYS_7,
                        onClick = { dateFilter = DateRangeFilter.DAYS_7 },
                        label = { Text(stringResource(R.string.records_filter_date_7days)) },
                    )
                    FilterChip(
                        selected = dateFilter == DateRangeFilter.DAYS_30,
                        onClick = { dateFilter = DateRangeFilter.DAYS_30 },
                        label = { Text(stringResource(R.string.records_filter_date_30days)) },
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
                        )
                        courses.forEach { course ->
                            FilterChip(
                                selected = courseFilterId == course.id,
                                onClick = { courseFilterId = course.id },
                                label = { Text(course.title.get(languageCode)) },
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
                        )
                        workers.forEach { worker ->
                            FilterChip(
                                selected = workerFilterId == worker.id,
                                onClick = { workerFilterId = worker.id },
                                label = { Text(worker.fullName) },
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
                        modifier = Modifier.testTag("records_clear_filters_button"),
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
                    enabled = filteredRecords.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            errorMsg = null
                            val localizedCtx = LocaleHelper.createLocalizedContext(context, languageCode)
                            ExportHelper.generateCsv(localizedCtx, filteredRecords, languageCode)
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

        if (filteredRecords.isEmpty()) {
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
            items(filteredRecords, key = { it.id }) { record ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("record_card_${record.id}"),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = record.localizedCourseTitle(languageCode),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ObraSeguraTokens.colors.successContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = ObraSeguraTokens.colors.success,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "${record.scorePercent}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ObraSeguraTokens.colors.onSuccessContainer,
                                    )
                                }
                            }
                        }

                        Text(
                            text = LocaleHelper.formatDateTime(record.completedAtMillis, languageCode),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Text(
                            text = "${stringResource(R.string.records_attendees_label)} ${
                                record.workerNames().joinToString(", ")
                            }",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Draw,
                                contentDescription = null,
                                tint = ObraSeguraTokens.colors.success,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.records_signature_saved),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = ObraSeguraTokens.colors.success,
                            )
                        }

                        PrimaryNavyButton(
                            text = "${stringResource(R.string.legal_doc_title)} (${stringResource(R.string.records_export_pdf_item)})",
                            icon = Icons.Rounded.PictureAsPdf,
                            onClick = {
                                scope.launch {
                                    errorMsg = null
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
                                        .onFailure { errorMsg = exportError }
                                }
                            },
                            testTag = "record_pdf_${record.id}",
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
