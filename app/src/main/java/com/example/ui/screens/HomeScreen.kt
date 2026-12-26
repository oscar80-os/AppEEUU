package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SessionWithParticipants
import com.example.data.model.Course
import com.example.data.model.ParticipantStatus
import com.example.ui.ActiveSessionDraft
import com.example.ui.components.CourseIconBadge
import com.example.ui.components.DraftNoticeBanner
import com.example.ui.components.LocalRasterImage
import com.example.ui.components.OfflineBadge
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.PrimaryOrangeButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.ObraSeguraTokens
import com.example.util.LocaleHelper

@Composable
fun HomeScreen(
    companyName: String,
    languageCode: String,
    dailyCourse: Course?,
    activeWorkersCount: Int,
    workersWithPendingCount: Int,
    showBackupReminder: Boolean,
    sessions: List<SessionWithParticipants>,
    completedCourseIdsCount: Int,
    totalCoursesCount: Int,
    reminderDays: Int = 0,
    dueForReviewWorkersCount: Int = 0,
    activeDraft: ActiveSessionDraft? = null,
    onResumeDraft: () -> Unit = {},
    onDiscardDraft: () -> Unit = {},
    onStartDailyTalk: (String) -> Unit,
    onOpenCourses: () -> Unit,
    onOpenTeam: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(
                            R.string.home_greeting,
                            companyName.ifBlank { stringResource(R.string.app_name) },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OfflineBadge()
            }
        }

        // Active mid-session draft recovery banner
        if (activeDraft != null) {
            item {
                val doneCount = activeDraft.participants.count { it.finished }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_resume_draft_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(
                                R.string.home_resume_draft_body,
                                doneCount,
                                activeDraft.participants.size,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PrimaryOrangeButton(
                                text = stringResource(R.string.home_resume_draft_action),
                                onClick = onResumeDraft,
                                modifier = Modifier.weight(1.4f),
                                testTag = "home_resume_draft_button",
                            )
                            SecondaryOutlinedButton(
                                text = stringResource(R.string.home_resume_draft_discard),
                                onClick = onDiscardDraft,
                                modifier = Modifier.weight(1f),
                                testTag = "home_discard_draft_button",
                            )
                        }
                    }
                }
            }
        }

        // 30-day backup reminder banner
        if (showBackupReminder) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = ObraSeguraTokens.colors.warningContainer,
                    border = BorderStroke(1.5.dp, ObraSeguraTokens.colors.warning),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Backup,
                                contentDescription = null,
                                tint = ObraSeguraTokens.colors.onWarningContainer,
                            )
                            Text(
                                text = stringResource(R.string.home_backup_reminder_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ObraSeguraTokens.colors.onWarningContainer,
                            )
                        }
                        Text(
                            text = stringResource(R.string.home_backup_reminder_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ObraSeguraTokens.colors.onWarningContainer,
                        )
                        PrimaryNavyButton(
                            text = stringResource(R.string.home_backup_reminder_action),
                            onClick = onOpenSettings,
                        )
                    }
                }
            }
        }

        // Optional course review reminder (explicitly not a legal requirement)
        if (reminderDays > 0 && dueForReviewWorkersCount > 0) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("home_review_reminder_card"),
                    shape = RoundedCornerShape(18.dp),
                    color = ObraSeguraTokens.colors.navySoft,
                    border = BorderStroke(1.2.dp, ObraSeguraTokens.colors.subtleBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.home_reminder_due_title, reminderDays),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = stringResource(R.string.home_reminder_due_body, dueForReviewWorkersCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        SecondaryOutlinedButton(
                            text = stringResource(R.string.home_manage_team),
                            icon = Icons.Rounded.Groups,
                            onClick = onOpenTeam,
                        )
                    }
                }
            }
        }

        // Hero Banner + Talk of the day
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp,
            ) {
                Column {
                    Box {
                        LocalRasterImage(
                            resId = R.drawable.img_hero_obra,
                            contentDescription = stringResource(R.string.home_hero_badge),
                            aspectRatio = 16f / 9f,
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, NavyDark.copy(alpha = 0.65f)),
                                    ),
                                ),
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp),
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondary,
                        ) {
                            Text(
                                text = stringResource(R.string.home_hero_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    if (dailyCourse != null) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CourseIconBadge(iconKey = dailyCourse.icon)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dailyCourse.title.get(languageCode),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "${stringResource(R.string.label_minutes, dailyCourse.durationMinutes)} • ${stringResource(R.string.label_cards_count, dailyCourse.cards.size)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            Text(
                                text = dailyCourse.summary.get(languageCode),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            if (dailyCourse.isDraft) {
                                DraftNoticeBanner(text = dailyCourse.draftNotice.get(languageCode))
                            }

                            PrimaryOrangeButton(
                                text = stringResource(R.string.home_start_talk),
                                icon = Icons.Rounded.PlayArrow,
                                onClick = { onStartDailyTalk(dailyCourse.id) },
                                modifier = Modifier.height(60.dp),
                                testTag = "home_start_talk_button",
                            )
                        }
                    }
                }
            }
        }

        // Team progress KPI grid (includes workers with pending courses!)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_progress_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProgressStatCard(
                        value = activeWorkersCount.toString(),
                        label = stringResource(R.string.home_progress_workers),
                        icon = Icons.Rounded.Groups,
                        modifier = Modifier.weight(1f),
                    )
                    ProgressStatCard(
                        value = workersWithPendingCount.toString(),
                        label = stringResource(R.string.home_progress_pending),
                        icon = Icons.Rounded.PendingActions,
                        highlightWarning = workersWithPendingCount > 0,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProgressStatCard(
                        value = sessions.size.toString(),
                        label = stringResource(R.string.home_progress_records),
                        icon = Icons.Rounded.AssignmentTurnedIn,
                        modifier = Modifier.weight(1f),
                    )
                    ProgressStatCard(
                        value = "$completedCourseIdsCount/$totalCoursesCount",
                        label = stringResource(R.string.home_progress_courses),
                        icon = Icons.Rounded.Verified,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Quick actions
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_quick_actions),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                SecondaryOutlinedButton(
                    text = stringResource(R.string.home_view_courses),
                    icon = Icons.Rounded.MenuBook,
                    onClick = onOpenCourses,
                    testTag = "home_courses_button",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile(
                        text = stringResource(R.string.home_manage_team),
                        icon = Icons.Rounded.Groups,
                        onClick = onOpenTeam,
                        modifier = Modifier.weight(1f),
                        testTag = "home_team_button",
                    )
                    QuickActionTile(
                        text = stringResource(R.string.home_view_records),
                        icon = Icons.Rounded.AssignmentTurnedIn,
                        onClick = onOpenRecords,
                        modifier = Modifier.weight(1f),
                        testTag = "home_records_button",
                    )
                }
            }
        }

        // Recent sessions header
        item {
            Text(
                text = stringResource(R.string.home_recent_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
            )
        }

        if (sessions.isEmpty()) {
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
                        text = stringResource(R.string.home_recent_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(sessions.take(3), key = { it.session.id }) { swp ->
                val passedCount = swp.participants.count { it.participantStatus == ParticipantStatus.PASSED }
                val failedCount = swp.participants.count { it.participantStatus == ParticipantStatus.FAILED }
                val attendedCount = swp.participants.count { it.participantStatus == ParticipantStatus.ATTENDED_ONLY }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObraSeguraTokens.colors.navySoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = swp.session.localizedCourseTitle(languageCode),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = LocaleHelper.formatDateTime(swp.session.createdAtMillis, languageCode),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(
                                    R.string.summary_counts,
                                    passedCount,
                                    failedCount,
                                    attendedCount,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun ProgressStatCard(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    highlightWarning: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (highlightWarning) ObraSeguraTokens.colors.warningContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (highlightWarning) ObraSeguraTokens.colors.warning else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlightWarning) ObraSeguraTokens.colors.onWarningContainer else NavyPrimary,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = if (highlightWarning) ObraSeguraTokens.colors.onWarningContainer else MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (highlightWarning) ObraSeguraTokens.colors.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(74.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primary,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 2,
            )
        }
    }
}
