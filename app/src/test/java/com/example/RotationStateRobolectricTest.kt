package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.example.data.local.WorkerEntity
import com.example.data.model.Course
import com.example.data.model.LocalizedList
import com.example.data.model.LocalizedText
import com.example.data.model.QuizQuestion
import com.example.ui.ActiveParticipantEntry
import com.example.ui.screens.IndividualSignatureScreen
import com.example.ui.screens.QuizScreen
import com.example.ui.screens.SessionSetupScreen
import com.example.ui.theme.ObraSeguraTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RotationStateRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleCourse(): Course = Course(
        id = "test_course",
        icon = "shield",
        durationMinutes = 5,
        isDraft = true,
        draftNotice = LocalizedText("Borrador", "Draft"),
        title = LocalizedText("Curso Prueba", "Test Course"),
        summary = LocalizedText("Resumen", "Summary"),
        cards = emptyList(),
        questions = listOf(
            QuizQuestion(
                prompt = LocalizedText("¿Qué debe hacer primero?", "What should you do first?"),
                options = LocalizedList(
                    es = listOf("Opción Uno", "Opción Dos", "Opción Tres", "Opción Cuatro"),
                    en = listOf("Option One", "Option Two", "Option Three", "Option Four"),
                ),
                correctIndex = 1,
                explanation = LocalizedText("Explicación", "Explanation"),
            ),
        ),
    )

    @Test
    fun quizScreen_preservesShuffledOptionOrderAcrossStateRestore() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            ObraSeguraTheme {
                QuizScreen(
                    course = sampleCourse(),
                    workerName = "Carlos",
                    languageCode = "es",
                    onBack = {},
                    onProceedToSignature = { _, _ -> },
                )
            }
        }

        val beforeTexts = (0..3).map { idx ->
            composeTestRule.onNodeWithTag("quiz_option_$idx")
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .joinToString("|") { it.text }
        }

        restorationTester.emulateSavedInstanceStateRestore()

        val afterTexts = (0..3).map { idx ->
            composeTestRule.onNodeWithTag("quiz_option_$idx")
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .joinToString("|") { it.text }
        }

        assertEquals("Quiz option order must stay identical across rotation", beforeTexts, afterTexts)
    }

    @Test
    fun sessionSetupScreen_preservesSelectedWorkersAcrossStateRestore() {
        val workers = listOf(
            WorkerEntity(id = 1L, fullName = "Carlos", trade = "Construcción"),
            WorkerEntity(id = 2L, fullName = "Rosa", trade = "Limpieza"),
            WorkerEntity(id = 3L, fullName = "Luis", trade = "Jardinería"),
        )
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            ObraSeguraTheme {
                SessionSetupScreen(
                    course = sampleCourse(),
                    languageCode = "es",
                    activeWorkers = workers,
                    onQuickAddWorker = { _, _, _ -> },
                    onStartTurns = { _, _ -> },
                    onBack = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("session_worker_1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("session_worker_3").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("session_start_turns_button")
            .performScrollTo()
            .assertTextContains("(2)", substring = true)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag("session_start_turns_button")
            .performScrollTo()
            .assertTextContains("(2)", substring = true)
    }

    @Test
    fun individualSignatureScreen_preservesStrokesAcrossStateRestore() {
        val restorationTester = StateRestorationTester(composeTestRule)
        val worker = ActiveParticipantEntry(
            workerId = 10L,
            workerName = "Rosa Jiménez",
            workerTrade = "Limpieza",
        )
        restorationTester.setContent {
            ObraSeguraTheme {
                IndividualSignatureScreen(
                    worker = worker,
                    isLastWorker = true,
                    onSaveSignature = { _, _ -> },
                    onBack = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("signature_clear_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("signature_canvas").performTouchInput {
            swipe(
                start = Offset(width * 0.2f, height * 0.5f),
                end = Offset(width * 0.8f, height * 0.5f),
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("signature_clear_button").assertIsEnabled()

        restorationTester.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("signature_clear_button").assertIsEnabled()
    }
}
