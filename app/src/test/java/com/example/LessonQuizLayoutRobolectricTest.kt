package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CourseRepository
import com.example.data.model.Course
import com.example.data.model.FontSizeOption
import com.example.ui.screens.LessonScreen
import com.example.ui.screens.QuizScreen
import com.example.ui.theme.ObraSeguraTheme
import com.example.util.LocaleHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h640dp")
class LessonQuizLayoutRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun loadFirstCourse(context: Context): Course = runBlocking {
        CourseRepository(context).loadCourses(forceReload = true).getOrThrow().first()
    }

    private fun runLessonTraversal(
        width: Dp,
        height: Dp,
        languageCode: String,
        fontSize: FontSizeOption,
    ) {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val localizedContext = LocaleHelper.createLocalizedContext(baseContext, languageCode)
        val config = Configuration(localizedContext.resources.configuration).apply {
            fontScale = fontSize.multiplier
        }
        val course = loadFirstCourse(baseContext)
        var reachedSelectWorkers = false

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides config,
            ) {
                ObraSeguraTheme(fontScaleMultiplier = fontSize.multiplier) {
                    Box(modifier = Modifier.requiredSize(width, height)) {
                        LessonScreen(
                            course = course,
                            languageCode = languageCode,
                            onBack = {},
                            onSelectWorkers = { reachedSelectWorkers = true },
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        val isCompact = height < 520.dp
        fun ensureVisible(tag: String) {
            val node = composeTestRule.onNodeWithTag(tag)
            if (isCompact) node.performScrollTo()
            node.assertIsDisplayed()
        }
        fun clickControl(tag: String) {
            val node = composeTestRule.onNodeWithTag(tag)
            if (isCompact) node.performScrollTo()
            node.performClick()
        }

        // Ensure Listen button is reachable on card 1
        ensureVisible("lesson_tts_button")

        // Walk forward through all cards
        for (i in 0 until course.cards.lastIndex) {
            clickControl("lesson_next_button")
            composeTestRule.waitForIdle()
            ensureVisible("lesson_tts_button")
            ensureVisible("lesson_prev_button")
        }

        // Go back one card and forward again to verify Previous button works
        clickControl("lesson_prev_button")
        composeTestRule.waitForIdle()
        clickControl("lesson_next_button")
        composeTestRule.waitForIdle()

        // Final card CTA
        clickControl("lesson_select_workers_button")
        composeTestRule.waitForIdle()
        assertTrue(
            "Lesson did not reach select workers in ${width}x$height $languageCode $fontSize",
            reachedSelectWorkers,
        )
    }

    private fun runQuizTraversal(
        width: Dp,
        height: Dp,
        languageCode: String,
        fontSize: FontSizeOption,
    ) {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val localizedContext = LocaleHelper.createLocalizedContext(baseContext, languageCode)
        val config = Configuration(localizedContext.resources.configuration).apply {
            fontScale = fontSize.multiplier
        }
        val course = loadFirstCourse(baseContext)
        var proceededTotal = 0

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides config,
            ) {
                ObraSeguraTheme(fontScaleMultiplier = fontSize.multiplier) {
                    Box(modifier = Modifier.requiredSize(width, height)) {
                        QuizScreen(
                            course = course,
                            workerName = "Carlos Morales",
                            languageCode = languageCode,
                            onBack = {},
                            onProceedToSignature = { _, total -> proceededTotal = total },
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        for (i in 0 until course.questions.size) {
            composeTestRule.onNodeWithTag("quiz_tts_question_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("quiz_option_0").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("quiz_next_button").performScrollTo().performClick()
            composeTestRule.waitForIdle()
        }

        composeTestRule.onNodeWithTag("quiz_continue_signature_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(course.questions.size, proceededTotal)
    }

    @Test
    fun lesson_portrait360x640_normalAndXLarge_esAndEn() {
        runLessonTraversal(360.dp, 640.dp, "es", FontSizeOption.NORMAL)
    }

    @Test
    fun lesson_portrait360x640_xlarge_es() {
        runLessonTraversal(360.dp, 640.dp, "es", FontSizeOption.XLARGE)
    }

    @Test
    fun lesson_portrait360x640_normal_en() {
        runLessonTraversal(360.dp, 640.dp, "en", FontSizeOption.NORMAL)
    }

    @Test
    fun lesson_portrait360x640_xlarge_en() {
        runLessonTraversal(360.dp, 640.dp, "en", FontSizeOption.XLARGE)
    }

    @Test
    fun lesson_landscape640x360_normal_es() {
        runLessonTraversal(640.dp, 360.dp, "es", FontSizeOption.NORMAL)
    }

    @Test
    fun lesson_landscape640x360_xlarge_es() {
        runLessonTraversal(640.dp, 360.dp, "es", FontSizeOption.XLARGE)
    }

    @Test
    fun lesson_landscape640x360_normal_en() {
        runLessonTraversal(640.dp, 360.dp, "en", FontSizeOption.NORMAL)
    }

    @Test
    fun lesson_landscape640x360_xlarge_en() {
        runLessonTraversal(640.dp, 360.dp, "en", FontSizeOption.XLARGE)
    }

    @Test
    fun lesson_landscape800x360_normal_es() {
        runLessonTraversal(800.dp, 360.dp, "es", FontSizeOption.NORMAL)
    }

    @Test
    fun lesson_landscape800x360_xlarge_es() {
        runLessonTraversal(800.dp, 360.dp, "es", FontSizeOption.XLARGE)
    }

    @Test
    fun lesson_landscape800x360_normal_en() {
        runLessonTraversal(800.dp, 360.dp, "en", FontSizeOption.NORMAL)
    }

    @Test
    fun lesson_landscape800x360_xlarge_en() {
        runLessonTraversal(800.dp, 360.dp, "en", FontSizeOption.XLARGE)
    }

    @Test
    fun quiz_portrait360x640_normal_es() {
        runQuizTraversal(360.dp, 640.dp, "es", FontSizeOption.NORMAL)
    }

    @Test
    fun quiz_portrait360x640_xlarge_es() {
        runQuizTraversal(360.dp, 640.dp, "es", FontSizeOption.XLARGE)
    }

    @Test
    fun quiz_portrait360x640_normal_en() {
        runQuizTraversal(360.dp, 640.dp, "en", FontSizeOption.NORMAL)
    }

    @Test
    fun quiz_portrait360x640_xlarge_en() {
        runQuizTraversal(360.dp, 640.dp, "en", FontSizeOption.XLARGE)
    }

    @Test
    fun quiz_landscape640x360_normal_es() {
        runQuizTraversal(640.dp, 360.dp, "es", FontSizeOption.NORMAL)
    }

    @Test
    fun quiz_landscape640x360_xlarge_es() {
        runQuizTraversal(640.dp, 360.dp, "es", FontSizeOption.XLARGE)
    }

    @Test
    fun quiz_landscape640x360_normal_en() {
        runQuizTraversal(640.dp, 360.dp, "en", FontSizeOption.NORMAL)
    }

    @Test
    fun quiz_landscape640x360_xlarge_en() {
        runQuizTraversal(640.dp, 360.dp, "en", FontSizeOption.XLARGE)
    }

    @Test
    fun quiz_landscape800x360_normal_es() {
        runQuizTraversal(800.dp, 360.dp, "es", FontSizeOption.NORMAL)
    }

    @Test
    fun quiz_landscape800x360_xlarge_es() {
        runQuizTraversal(800.dp, 360.dp, "es", FontSizeOption.XLARGE)
    }

    @Test
    fun quiz_landscape800x360_normal_en() {
        runQuizTraversal(800.dp, 360.dp, "en", FontSizeOption.NORMAL)
    }

    @Test
    fun quiz_landscape800x360_xlarge_en() {
        runQuizTraversal(800.dp, 360.dp, "en", FontSizeOption.XLARGE)
    }

    @Test
    fun lesson_rotatePortraitToLandscapeMidLesson_keepsButtonsAccessible() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val localizedContext = LocaleHelper.createLocalizedContext(baseContext, "es")
        val config = Configuration(localizedContext.resources.configuration)
        val course = loadFirstCourse(baseContext)
        var isLandscape by mutableStateOf(false)
        var reachedSelectWorkers = false

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides config,
            ) {
                ObraSeguraTheme {
                    val w = if (isLandscape) 640.dp else 360.dp
                    val h = if (isLandscape) 360.dp else 640.dp
                    Box(modifier = Modifier.requiredSize(w, h)) {
                        LessonScreen(
                            course = course,
                            languageCode = "es",
                            onBack = {},
                            onSelectWorkers = { reachedSelectWorkers = true },
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Advance to card 3 (index 2) in portrait (controls pinned outside scroll)
        composeTestRule.onNodeWithTag("lesson_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lesson_next_button").performClick()
        composeTestRule.waitForIdle()

        // Rotate to landscape 640x360 mid-lesson (single outer scroll)
        composeTestRule.runOnIdle { isLandscape = true }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("lesson_tts_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("lesson_prev_button").performScrollTo().assertIsDisplayed()

        // Finish walking through the remaining cards in landscape
        while (composeTestRule.onAllNodesWithTag("lesson_next_button").fetchSemanticsNodes().isNotEmpty()) {
            composeTestRule.onNodeWithTag("lesson_next_button").performScrollTo().performClick()
            composeTestRule.waitForIdle()
        }
        composeTestRule.onNodeWithTag("lesson_select_workers_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue("Must finish lesson after rotating to landscape", reachedSelectWorkers)
    }
}
