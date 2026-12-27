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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Replay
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Course
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.PrimaryOrangeButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.theme.ObraSeguraTokens
import com.example.util.TrainingLogic
import com.example.util.TtsController
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    course: Course,
    workerName: String,
    languageCode: String,
    onBack: () -> Unit,
    onProceedToSignature: (correctAnswers: Int, totalQuestions: Int) -> Unit,
    autoReadEnabled: Boolean = false,
    onAutoReadChange: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val ttsController = remember(context) { TtsController(context) }
    val isSpeaking by ttsController.isSpeaking.collectAsStateWithLifecycle()
    val ttsAvailable by ttsController.isAvailable.collectAsStateWithLifecycle()
    val ttsReady by ttsController.readyState.collectAsStateWithLifecycle()
    var showTtsError by remember { mutableStateOf(false) }

    val questions = course.questions
    var attemptSeed by rememberSaveable { mutableIntStateOf(Random.nextInt()) }
    var questionIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedOption by rememberSaveable { mutableIntStateOf(-1) }
    var correctCount by rememberSaveable { mutableIntStateOf(0) }
    var showSummary by rememberSaveable { mutableStateOf(false) }

    // Deterministic shuffle per attempt & question so rotating keeps the exact same option order
    val shuffledList = remember(course.id, attemptSeed) {
        questions.mapIndexed { index, q ->
            TrainingLogic.shuffleOptions(
                esOptions = q.options.es,
                enOptions = q.options.en,
                originalCorrectIndex = q.correctIndex,
                random = Random(attemptSeed + index * 31),
            )
        }
    }

    DisposableEffect(ttsController) {
        onDispose { ttsController.shutdown() }
    }

    LaunchedEffect(questionIndex, showSummary, languageCode, autoReadEnabled, ttsReady) {
        ttsController.stop()
        showTtsError = false
        if (autoReadEnabled && ttsReady && !showSummary && selectedOption < 0 && questions.isNotEmpty()) {
            val question = questions[questionIndex]
            val shuffled = shuffledList[questionIndex]
            val options = if (languageCode == "en") shuffled.displayOptionsEn else shuffled.displayOptionsEs
            val readText = buildString {
                append(question.prompt.get(languageCode))
                append(". ")
                options.forEachIndexed { idx, opt ->
                    append("${'A' + idx}: $opt. ")
                }
            }
            val ok = ttsController.speak(readText, languageCode)
            showTtsError = !ok
        }
    }

    fun resetQuiz() {
        attemptSeed = Random.nextInt()
        questionIndex = 0
        selectedOption = -1
        correctCount = 0
        showSummary = false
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
                            text = if (workerName.isNotBlank()) workerName else stringResource(R.string.quiz_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = course.title.get(languageCode),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(56.dp).testTag("quiz_back_button")) {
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
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Always-visible Listen bar pinned above scrolling question & options (compact row on short/landscape screens)
                if (!showSummary && questions.isNotEmpty()) {
                    val activeQuestion = questions[questionIndex]
                    val activeShuffled = shuffledList[questionIndex]
                    val activeOptions = if (languageCode == "en") activeShuffled.displayOptionsEn else activeShuffled.displayOptionsEs
                    val speakAction = {
                        if (isSpeaking) {
                            ttsController.stop()
                        } else {
                            val readText = buildString {
                                append(activeQuestion.prompt.get(languageCode))
                                append(". ")
                                activeOptions.forEachIndexed { idx, opt ->
                                    append("${'A' + idx}: $opt. ")
                                }
                            }
                            val ok = ttsController.speak(readText, languageCode)
                            showTtsError = !ok
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = if (isCompactHeight) 680.dp else 600.dp)
                            .padding(horizontal = 16.dp, vertical = if (isCompactHeight) 6.dp else 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (isCompactHeight) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PrimaryNavyButton(
                                    text = stringResource(
                                        if (isSpeaking) R.string.lesson_stop else R.string.quiz_listen_question,
                                    ),
                                    icon = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                    onClick = speakAction,
                                    modifier = Modifier.weight(1f),
                                    testTag = "quiz_tts_question_button",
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
                                            .testTag("quiz_auto_read_switch"),
                                    )
                                }
                            }
                        } else {
                            PrimaryNavyButton(
                                text = stringResource(
                                    if (isSpeaking) R.string.lesson_stop else R.string.quiz_listen_question,
                                ),
                                icon = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                onClick = speakAction,
                                testTag = "quiz_tts_question_button",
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
                                        modifier = Modifier.testTag("quiz_auto_read_switch"),
                                    )
                                }
                            }
                        }
                        if (showTtsError || !ttsAvailable) {
                            Text(
                                text = stringResource(R.string.lesson_tts_unavailable),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                if (!showSummary && questions.isNotEmpty()) {
                    val question = questions[questionIndex]
                    val shuffled = shuffledList[questionIndex]
                    val options = if (languageCode == "en") shuffled.displayOptionsEn else shuffled.displayOptionsEs
                    val answered = selectedOption >= 0
                    val isCorrect = answered && selectedOption == shuffled.mappedCorrectIndex

                    Text(
                        text = stringResource(R.string.quiz_question_progress, questionIndex + 1, questions.size),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    LinearProgressIndicator(
                        progress = { (questionIndex + 1).toFloat() / questions.size },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )

                    Text(
                        text = stringResource(R.string.quiz_pass_rule),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = question.prompt.get(languageCode),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(18.dp),
                        )
                    }

                    options.forEachIndexed { idx, optionText ->
                        val isSelected = selectedOption == idx
                        val isRightOption = idx == shuffled.mappedCorrectIndex
                        val bgColor = when {
                            !answered -> MaterialTheme.colorScheme.surface
                            isRightOption -> ObraSeguraTokens.colors.successContainer
                            isSelected -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surface
                        }
                        val borderColor = when {
                            !answered -> MaterialTheme.colorScheme.outlineVariant
                            isRightOption -> ObraSeguraTokens.colors.success
                            isSelected -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }

                        Surface(
                            onClick = {
                                if (!answered) {
                                    selectedOption = idx
                                    if (idx == shuffled.mappedCorrectIndex) {
                                        correctCount += 1
                                    }
                                }
                            },
                            enabled = !answered || isSelected || isRightOption,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quiz_option_$idx"),
                            shape = RoundedCornerShape(16.dp),
                            color = bgColor,
                            border = BorderStroke(
                                width = if (answered && (isRightOption || isSelected)) 2.5.dp else 1.2.dp,
                                color = borderColor,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                answered && isRightOption -> ObraSeguraTokens.colors.success
                                                answered && isSelected -> MaterialTheme.colorScheme.error
                                                else -> MaterialTheme.colorScheme.primaryContainer
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = ('A' + idx).toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (answered && (isRightOption || isSelected)) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                    )
                                }
                                Text(
                                    text = optionText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                if (answered && isRightOption) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = ObraSeguraTokens.colors.success)
                                } else if (answered && isSelected) {
                                    Icon(Icons.Rounded.Cancel, null, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    if (answered) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isCorrect) ObraSeguraTokens.colors.successContainer else ObraSeguraTokens.colors.warningContainer,
                            border = BorderStroke(
                                1.5.dp,
                                if (isCorrect) ObraSeguraTokens.colors.success else ObraSeguraTokens.colors.warning,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (isCorrect) R.string.quiz_correct_badge else R.string.quiz_wrong_badge,
                                    ),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isCorrect) ObraSeguraTokens.colors.onSuccessContainer else ObraSeguraTokens.colors.onWarningContainer,
                                )
                                Text(
                                    text = question.explanation.get(languageCode),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                SecondaryOutlinedButton(
                                    text = stringResource(R.string.quiz_listen_explanation),
                                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                    onClick = {
                                        val ok = ttsController.speak(question.explanation.get(languageCode), languageCode)
                                        showTtsError = !ok
                                    },
                                    testTag = "quiz_tts_explanation_button",
                                )
                            }
                        }

                        val isLast = questionIndex == questions.lastIndex
                        PrimaryOrangeButton(
                            text = stringResource(
                                if (isLast) R.string.quiz_see_results else R.string.quiz_next_question,
                            ),
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            onClick = {
                                if (isLast) showSummary = true
                                else {
                                    questionIndex += 1
                                    selectedOption = -1
                                }
                            },
                            testTag = "quiz_next_button",
                        )
                    }
                } else {
                    val total = questions.size
                    val percent = if (total > 0) ((correctCount * 100f) / total).toInt() else 0
                    val passed = percent >= 80

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(2.dp, if (passed) ObraSeguraTokens.colors.success else MaterialTheme.colorScheme.error),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = if (passed) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                                contentDescription = null,
                                tint = if (passed) ObraSeguraTokens.colors.success else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(64.dp),
                            )
                            Text(
                                text = stringResource(
                                    if (passed) R.string.quiz_result_title_pass else R.string.quiz_result_title_fail,
                                ),
                                style = MaterialTheme.typography.displaySmall,
                                color = if (passed) ObraSeguraTokens.colors.onSuccessContainer else MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (passed) ObraSeguraTokens.colors.successContainer else MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.quiz_result_score, correctCount, total, percent),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (passed) ObraSeguraTokens.colors.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                                )
                            }
                            Text(
                                text = stringResource(
                                    if (passed) R.string.quiz_result_pass_msg else R.string.quiz_result_fail_msg,
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    PrimaryOrangeButton(
                        text = stringResource(R.string.quiz_continue_signature),
                        icon = Icons.Rounded.Draw,
                        onClick = { onProceedToSignature(correctCount, total) },
                        testTag = "quiz_continue_signature_button",
                    )
                    PrimaryNavyButton(
                        text = stringResource(R.string.quiz_retake),
                        icon = Icons.Rounded.Replay,
                        onClick = { resetQuiz() },
                        testTag = "quiz_retake_button",
                    )
                }
                }
            }
        }
        }
    }
}
