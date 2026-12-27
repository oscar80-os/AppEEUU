package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Course
import com.example.ui.components.DraftNoticeBanner
import com.example.ui.components.Emergency911Banner
import com.example.ui.components.LessonVisualHeader
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.PrimaryOrangeButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.util.TtsController
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonScreen(
    course: Course,
    languageCode: String,
    onBack: () -> Unit,
    onSelectWorkers: (String) -> Unit,
    autoReadEnabled: Boolean = false,
    onAutoReadChange: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val ttsController = remember(context) { TtsController(context) }
    val isSpeaking by ttsController.isSpeaking.collectAsStateWithLifecycle()
    val ttsAvailable by ttsController.isAvailable.collectAsStateWithLifecycle()
    val ttsReady by ttsController.readyState.collectAsStateWithLifecycle()
    var showTtsError by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(pageCount = { course.cards.size })
    val scope = rememberCoroutineScope()

    DisposableEffect(ttsController) {
        onDispose { ttsController.shutdown() }
    }

    LaunchedEffect(pagerState.currentPage, languageCode, autoReadEnabled, ttsReady) {
        ttsController.stop()
        showTtsError = false
        if (autoReadEnabled && ttsReady && course.cards.isNotEmpty()) {
            val card = course.cards[pagerState.currentPage]
            val extra = card.emergencyNote?.let { ". ${it.get(languageCode)}" } ?: ""
            val spoken = "${card.title.get(languageCode)}. ${card.body.get(languageCode)}$extra"
            val ok = ttsController.speak(spoken, languageCode)
            showTtsError = !ok
        }
    }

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
                        Text(
                            text = course.title.get(languageCode),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                        )
                        Text(
                            text = stringResource(
                                R.string.lesson_card_progress,
                                pagerState.currentPage + 1,
                                course.cards.size,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            ttsController.stop()
                            onBack()
                        },
                        modifier = Modifier.size(56.dp).testTag("lesson_back_button"),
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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val isCompactHeight = maxHeight < 520.dp
            val outerModifier = if (isCompactHeight) {
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            } else {
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            }
            Column(
                modifier = outerModifier,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = if (isCompactHeight) {
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    } else {
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                    },
                ) {
                    LinearProgressIndicator(
                        progress = {
                            if (course.cards.isEmpty()) 0f
                            else (pagerState.currentPage + 1).toFloat() / course.cards.size
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )

                    if (course.isDraft) {
                        Spacer(modifier = Modifier.height(8.dp))
                        DraftNoticeBanner(text = course.draftNotice.get(languageCode))
                    }

                    // Always-visible audio controls (compact single row on short/landscape viewports)
                    if (course.cards.isNotEmpty()) {
                        val activeCard = course.cards[pagerState.currentPage]
                        val speakAction = {
                            if (isSpeaking) {
                                ttsController.stop()
                            } else {
                                val extra = activeCard.emergencyNote?.let { ". ${it.get(languageCode)}" } ?: ""
                                val spoken = "${activeCard.title.get(languageCode)}. ${activeCard.body.get(languageCode)}$extra"
                                val ok = ttsController.speak(spoken, languageCode)
                                showTtsError = !ok
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (isCompactHeight) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PrimaryNavyButton(
                                    text = stringResource(
                                        if (isSpeaking) R.string.lesson_stop else R.string.lesson_listen,
                                    ),
                                    icon = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                    onClick = speakAction,
                                    modifier = Modifier.weight(1f),
                                    testTag = "lesson_tts_button",
                                )
                                val autoReadLabel = stringResource(R.string.lesson_auto_read)
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 56.dp)
                                        .widthIn(min = 56.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Switch(
                                        checked = autoReadEnabled,
                                        onCheckedChange = onAutoReadChange,
                                        modifier = Modifier
                                            .semantics { contentDescription = autoReadLabel }
                                            .testTag("lesson_auto_read_switch"),
                                    )
                                }
                            }
                        } else {
                            PrimaryNavyButton(
                                text = stringResource(
                                    if (isSpeaking) R.string.lesson_stop else R.string.lesson_listen,
                                ),
                                icon = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                onClick = speakAction,
                                testTag = "lesson_tts_button",
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.lesson_auto_read),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                                )
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 56.dp)
                                        .widthIn(min = 56.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Switch(
                                        checked = autoReadEnabled,
                                        onCheckedChange = onAutoReadChange,
                                        modifier = Modifier.testTag("lesson_auto_read_switch"),
                                    )
                                }
                            }
                        }
                        if (showTtsError || !ttsAvailable) {
                            Text(
                                text = stringResource(R.string.lesson_tts_unavailable),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    HorizontalPager(
                        state = pagerState,
                        verticalAlignment = Alignment.Top,
                        modifier = if (isCompactHeight) {
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 220.dp)
                        } else {
                            Modifier
                                .weight(1f)
                                .heightIn(min = 220.dp)
                        },
                        pageSpacing = 12.dp,
                    ) { pageIndex ->
                    val card = course.cards[pageIndex]
                    Surface(
                        modifier = if (isCompactHeight) {
                            Modifier.fillMaxWidth()
                        } else {
                            Modifier.fillMaxSize()
                        },
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = if (isCompactHeight) {
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            } else {
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(18.dp)
                            },
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            LessonVisualHeader(
                                imageKey = card.imageKey,
                                contentDescription = stringResource(
                                    R.string.lesson_image_cd,
                                    card.title.get(languageCode),
                                ),
                            )

                            Text(
                                text = card.title.get(languageCode),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )

                            Text(
                                text = card.body.get(languageCode),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            card.emergencyNote?.let { note ->
                                Emergency911Banner(note = note.get(languageCode))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(course.cards.size) { index ->
                        val active = index == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(if (active) 12.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                val isFirst = pagerState.currentPage == 0
                val isLast = pagerState.currentPage == course.cards.lastIndex

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!isFirst) {
                        SecondaryOutlinedButton(
                            text = stringResource(R.string.lesson_prev_card),
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "lesson_prev_button",
                        )
                    }

                    if (!isLast) {
                        PrimaryNavyButton(
                            text = stringResource(R.string.lesson_next_card),
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            },
                            modifier = Modifier.weight(1.2f),
                            testTag = "lesson_next_button",
                        )
                    } else {
                        PrimaryOrangeButton(
                            text = stringResource(R.string.lesson_go_select_workers),
                            icon = Icons.Rounded.Groups,
                            onClick = {
                                ttsController.stop()
                                onSelectWorkers(course.id)
                            },
                            modifier = Modifier.weight(1.4f),
                            testTag = "lesson_select_workers_button",
                        )
                    }
                }
            }
        }
        }
    }
}
