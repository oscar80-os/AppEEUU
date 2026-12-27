package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.WorkerEntity
import com.example.data.model.Course
import com.example.data.model.LocalizedText
import com.example.ui.components.RecoveryCodeOnceDialog
import com.example.ui.screens.DeleteArchivedWorkerPinDialog
import com.example.ui.screens.PdfLanguageDialog
import com.example.ui.screens.SessionSetupScreen
import com.example.ui.screens.TeamScreen
import com.example.ui.screens.WorkerEditorDialog
import com.example.ui.theme.ObraSeguraTheme
import com.example.util.LocaleHelper
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class DialogLocalePhoneEnAppEsRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun phoneEn_appEs_dialogsRenderSpanishStrings() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val esContext = LocaleHelper.createLocalizedContext(baseContext, "es")
        val esConfig = Configuration(esContext.resources.configuration)

        val expectedAddTitle = esContext.getString(R.string.team_dialog_add_title)
        val expectedDeleteBody = esContext.getString(R.string.team_delete_dialog_body)
        val expectedPdfTitle = esContext.getString(R.string.pdf_lang_dialog_title)
        val expectedRecoveryTitle = esContext.getString(R.string.recovery_title)

        composeTestRule.setContent {
            ObraSeguraTheme {
                CompositionLocalProvider(
                    LocalContext provides esContext,
                    LocalConfiguration provides esConfig,
                ) {
                    WorkerEditorDialog(
                        initialName = "",
                        initialTrade = "",
                        isEditing = false,
                        onDismiss = {},
                        onConfirm = { _, _ -> },
                    )
                    DeleteArchivedWorkerPinDialog(
                        workerName = "Elena",
                        isVerifying = false,
                        onDismiss = {},
                        onConfirmPin = { _, _ -> },
                    )
                    PdfLanguageDialog(
                        defaultLanguage = "es",
                        onDismiss = {},
                        onConfirm = {},
                    )
                    RecoveryCodeOnceDialog(
                        code = "ABCD-1234",
                        onDismiss = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(expectedAddTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(expectedDeleteBody).assertIsDisplayed()
        composeTestRule.onNodeWithText(expectedPdfTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(expectedRecoveryTitle).assertIsDisplayed()
    }

    @Test
    fun phoneEn_sessionSetupScreenUsesSupervisorSpanishLanguage() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val esContext = LocaleHelper.createLocalizedContext(baseContext, "es")
        val esConfig = Configuration(esContext.resources.configuration)
        val expectedTitle = esContext.getString(R.string.session_setup_title)
        val sampleCourse = Course(
            id = "falls",
            icon = "shield",
            durationMinutes = 5,
            isDraft = true,
            draftNotice = LocalizedText("Borrador", "Draft"),
            title = LocalizedText("Prevención de caídas", "Fall Prevention"),
            summary = LocalizedText("Resumen", "Summary"),
            cards = emptyList(),
            questions = emptyList(),
        )

        composeTestRule.setContent {
            ObraSeguraTheme {
                CompositionLocalProvider(
                    LocalContext provides esContext,
                    LocalConfiguration provides esConfig,
                ) {
                    SessionSetupScreen(
                        course = sampleCourse,
                        languageCode = "es",
                        activeWorkers = listOf(WorkerEntity(id = 1, fullName = "Juan", trade = "Albañil")),
                        onQuickAddWorker = { _, _, _ -> },
                        onStartTurns = { _, _ -> },
                        onBack = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(expectedTitle).assertIsDisplayed()
    }

    @Test
    fun teamScreen_deleteArchivedWorkerInPendingTalk_showsExactSpanishMessage() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val esContext = LocaleHelper.createLocalizedContext(baseContext, "es")
        val esConfig = Configuration(esContext.resources.configuration)
        val archivedWorker = WorkerEntity(id = 42L, fullName = "Rosa Pendiente", trade = "Limpieza", isArchived = true)
        var deleteCalled = false

        composeTestRule.setContent {
            ObraSeguraTheme {
                CompositionLocalProvider(
                    LocalContext provides esContext,
                    LocalConfiguration provides esConfig,
                ) {
                    TeamScreen(
                        allWorkers = listOf(archivedWorker),
                        sessions = emptyList(),
                        courses = emptyList(),
                        languageCode = "es",
                        onAddWorker = { _, _ -> },
                        onUpdateWorker = { _, _, _ -> },
                        onSetArchived = { _, _ -> },
                        pendingWorkerIds = setOf(42L),
                        onDeleteArchivedWorkerWithPin = { _, _, _ -> deleteCalled = true },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("team_tab_archived"))
        composeTestRule.onNodeWithTag("team_tab_archived").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("worker_delete_permanent_42"))
        composeTestRule.onNodeWithTag("worker_delete_permanent_42").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(
            "Termine o descarte la charla pendiente antes de borrar a esta persona",
        ).assertIsDisplayed()
        org.junit.Assert.assertFalse("Deletion callback must NOT be invoked when blocked by pending talk", deleteCalled)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "es")
class DialogLocalePhoneEsAppEnRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun phoneEs_appEn_dialogsRenderEnglishStrings() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val prevLocale = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("es"))
        try {
            val enContext = LocaleHelper.createLocalizedContext(baseContext, "en")
            val enConfig = Configuration(enContext.resources.configuration)

            val expectedAddTitle = enContext.getString(R.string.team_dialog_add_title)
            val expectedDeleteBody = enContext.getString(R.string.team_delete_dialog_body)
            val expectedPdfTitle = enContext.getString(R.string.pdf_lang_dialog_title)
            val expectedRecoveryTitle = enContext.getString(R.string.recovery_title)

            composeTestRule.setContent {
                ObraSeguraTheme {
                    CompositionLocalProvider(
                        LocalContext provides enContext,
                        LocalConfiguration provides enConfig,
                    ) {
                        WorkerEditorDialog(
                            initialName = "",
                            initialTrade = "",
                            isEditing = false,
                            onDismiss = {},
                            onConfirm = { _, _ -> },
                        )
                        DeleteArchivedWorkerPinDialog(
                            workerName = "John",
                            isVerifying = false,
                            onDismiss = {},
                            onConfirmPin = { _, _ -> },
                        )
                        PdfLanguageDialog(
                            defaultLanguage = "en",
                            onDismiss = {},
                            onConfirm = {},
                        )
                        RecoveryCodeOnceDialog(
                            code = "WXYZ-9876",
                            onDismiss = {},
                        )
                    }
                }
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(expectedAddTitle).assertIsDisplayed()
            composeTestRule.onNodeWithText(expectedDeleteBody).assertIsDisplayed()
            composeTestRule.onNodeWithText(expectedPdfTitle).assertIsDisplayed()
            composeTestRule.onNodeWithText(expectedRecoveryTitle).assertIsDisplayed()
        } finally {
            Locale.setDefault(prevLocale)
        }
    }

    @Test
    fun phoneEs_sessionSetupScreenUsesSupervisorEnglishLanguage() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enContext = LocaleHelper.createLocalizedContext(baseContext, "en")
        val enConfig = Configuration(enContext.resources.configuration)
        val expectedTitle = enContext.getString(R.string.session_setup_title)
        val sampleCourse = Course(
            id = "falls",
            icon = "shield",
            durationMinutes = 5,
            isDraft = true,
            draftNotice = LocalizedText("Borrador", "Draft"),
            title = LocalizedText("Prevención de caídas", "Fall Prevention"),
            summary = LocalizedText("Resumen", "Summary"),
            cards = emptyList(),
            questions = emptyList(),
        )

        composeTestRule.setContent {
            ObraSeguraTheme {
                CompositionLocalProvider(
                    LocalContext provides enContext,
                    LocalConfiguration provides enConfig,
                ) {
                    SessionSetupScreen(
                        course = sampleCourse,
                        languageCode = "en",
                        activeWorkers = listOf(WorkerEntity(id = 1, fullName = "John", trade = "Carpentry")),
                        onQuickAddWorker = { _, _, _ -> },
                        onStartTurns = { _, _ -> },
                        onBack = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(expectedTitle).assertIsDisplayed()
    }
}
