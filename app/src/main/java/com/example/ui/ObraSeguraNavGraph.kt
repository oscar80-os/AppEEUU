package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.model.ParticipantStatus
import com.example.ui.components.LocalizedAlertDialog
import com.example.ui.components.PinGateScreen
import com.example.ui.components.RecoveryCodeOnceDialog
import com.example.ui.screens.CoursesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IndividualSignatureScreen
import com.example.ui.screens.LessonScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.QuizScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.screens.SessionSetupScreen
import com.example.ui.screens.SessionSummaryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TeamScreen
import com.example.ui.screens.WorkerHandoffScreen
import com.example.util.LocaleHelper
import com.example.util.TrainingLogic
import java.util.Calendar

object ObraRoutes {
    const val HOME = "home"
    const val COURSES = "courses"
    const val TEAM = "team"
    const val RECORDS = "records"
    const val SETTINGS = "settings"
    const val LESSON = "lesson/{courseId}"
    const val SESSION_SETUP = "session_setup/{courseId}"
    const val HANDOFF = "handoff"
    const val QUIZ = "quiz"
    const val INDIVIDUAL_SIGNATURE = "individual_signature"
    const val SESSION_SUMMARY = "session_summary"

    fun lesson(courseId: String) = "lesson/$courseId"
    fun sessionSetup(courseId: String) = "session_setup/$courseId"
}

private data class TopNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val topNavItems = listOf(
    TopNavItem(
        route = ObraRoutes.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home",
    ),
    TopNavItem(
        route = ObraRoutes.COURSES,
        labelRes = R.string.nav_courses,
        selectedIcon = Icons.Rounded.MenuBook,
        unselectedIcon = Icons.Outlined.MenuBook,
        testTag = "nav_courses",
    ),
    TopNavItem(
        route = ObraRoutes.TEAM,
        labelRes = R.string.nav_team,
        selectedIcon = Icons.Rounded.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_team",
    ),
    TopNavItem(
        route = ObraRoutes.RECORDS,
        labelRes = R.string.nav_records,
        selectedIcon = Icons.Rounded.AssignmentTurnedIn,
        unselectedIcon = Icons.Outlined.AssignmentTurnedIn,
        testTag = "nav_records",
    ),
    TopNavItem(
        route = ObraRoutes.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings",
    ),
)

@Composable
fun ObraSeguraRoot(
    viewModel: ObraSeguraViewModel,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val coursesState by viewModel.coursesState.collectAsStateWithLifecycle()
    val allWorkers by viewModel.allWorkers.collectAsStateWithLifecycle()
    val activeWorkers by viewModel.activeWorkers.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val sessionDraft by viewModel.sessionDraft.collectAsStateWithLifecycle()
    val lastSavedSession by viewModel.lastSavedSession.collectAsStateWithLifecycle()
    val supervisorUnlocked by viewModel.supervisorUnlocked.collectAsStateWithLifecycle()
    val pendingRecoveryCode by viewModel.pendingOneTimeRecoveryCode.collectAsStateWithLifecycle()
    val pendingRestoreNotice by viewModel.pendingRestoreNotice.collectAsStateWithLifecycle()
    val isVerifyingPin by viewModel.isVerifyingPin.collectAsStateWithLifecycle()
    val backupUiState by viewModel.backupUiState.collectAsStateWithLifecycle()

    val activeTalkLanguage by viewModel.activeTalkLanguage.collectAsStateWithLifecycle()
    val hostContext = LocalContext.current

    // Re-lock supervisor sections automatically when app genuinely leaves foreground
    // (skip configuration changes like screen rotation, and honor active SAF picker grace window <= 2 min)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, hostContext) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    val activity = LocaleHelper.findActivity(hostContext)
                    if (activity?.isChangingConfigurations != true) {
                        viewModel.onAppStopped()
                    }
                }
                Lifecycle.Event.ON_START -> viewModel.onAppStarted()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!settings.isLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (!settings.onboardingCompleted) {
        OnboardingScreen(
            selectedLanguage = settings.languageCode,
            onLanguageSelected = { viewModel.setLanguage(it) },
            onComplete = { company, supervisor, lang, pin ->
                viewModel.completeOnboarding(company, supervisor, lang, pin)
            },
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentRoute = currentDestination?.route
    val showTopLevelNav = currentRoute in topNavItems.map { it.route }

    val loadedCourses = (coursesState as? CoursesUiState.Success)?.courses.orEmpty()
    val dailyCourse = if (loadedCourses.isNotEmpty()) {
        val dayIndex = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % loadedCourses.size
        loadedCourses[dayIndex]
    } else {
        null
    }

    val completedCourseIdsCount = remember(sessions) {
        sessions.filter { swp ->
            swp.participants.any { it.participantStatus == ParticipantStatus.PASSED }
        }.map { it.session.courseId }.toSet().size
    }

    val workersWithPendingCount = remember(activeWorkers, sessions, loadedCourses) {
        TrainingLogic.countWorkersWithPendingCourses(activeWorkers, sessions, loadedCourses)
    }

    val dueForReviewWorkersCount = remember(activeWorkers, sessions, loadedCourses, settings.reminderDays) {
        TrainingLogic.countWorkersDueForReview(
            activeWorkers = activeWorkers,
            sessions = sessions,
            courses = loadedCourses,
            reminderDays = settings.reminderDays,
        )
    }

    val unfinishedDraft = sessionDraft?.takeIf { it.savedSessionId == null && it.participants.isNotEmpty() }
    var pendingNewCourseId by remember { mutableStateOf<String?>(null) }
    var pendingTalkLangCourseId by remember { mutableStateOf<String?>(null) }
    val effectiveTalkLanguage = activeTalkLanguage ?: settings.languageCode

    fun requestStartCourse(courseId: String) {
        if (unfinishedDraft != null) {
            pendingNewCourseId = courseId
        } else {
            pendingTalkLangCourseId = courseId
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun returnHomeClearingStack() {
        viewModel.clearSessionDraft()
        navController.navigate(ObraRoutes.HOME) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showTopLevelNav && !useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                    ) {
                        topNavItems.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showTopLevelNav && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        topNavItems.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = null,
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ObraRoutes.HOME,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(ObraRoutes.HOME) {
                        HomeScreen(
                            companyName = settings.companyName,
                            languageCode = settings.languageCode,
                            dailyCourse = dailyCourse,
                            activeWorkersCount = activeWorkers.size,
                            workersWithPendingCount = workersWithPendingCount,
                            showBackupReminder = settings.needsBackupReminder,
                            sessions = sessions,
                            completedCourseIdsCount = completedCourseIdsCount,
                            totalCoursesCount = loadedCourses.size.coerceAtLeast(1),
                            reminderDays = settings.reminderDays,
                            dueForReviewWorkersCount = dueForReviewWorkersCount,
                            activeDraft = unfinishedDraft,
                            onResumeDraft = {
                                val draft = unfinishedDraft
                                if (draft != null) {
                                    val dest = if (draft.allFinished) ObraRoutes.SESSION_SUMMARY else ObraRoutes.HANDOFF
                                    navController.navigate(dest)
                                }
                            },
                            onDiscardDraft = { viewModel.clearSessionDraft() },
                            onStartDailyTalk = { courseId -> requestStartCourse(courseId) },
                            onOpenCourses = { navigateTopLevel(ObraRoutes.COURSES) },
                            onOpenTeam = { navigateTopLevel(ObraRoutes.TEAM) },
                            onOpenRecords = { navigateTopLevel(ObraRoutes.RECORDS) },
                            onOpenSettings = { navigateTopLevel(ObraRoutes.SETTINGS) },
                        )
                    }

                    composable(ObraRoutes.COURSES) {
                        CoursesScreen(
                            coursesState = coursesState,
                            sessions = sessions,
                            languageCode = settings.languageCode,
                            onOpenCourse = { courseId -> requestStartCourse(courseId) },
                            onRetry = { viewModel.loadCourses(forceReload = true) },
                        )
                    }

                    composable(ObraRoutes.TEAM) {
                        if (supervisorUnlocked || settings.supervisorPinHash.isBlank()) {
                            TeamScreen(
                                allWorkers = allWorkers,
                                sessions = sessions,
                                courses = loadedCourses,
                                languageCode = settings.languageCode,
                                reminderDays = settings.reminderDays,
                                onAddWorker = { name, trade -> viewModel.addWorker(name, trade) },
                                onUpdateWorker = { worker, name, trade ->
                                    viewModel.updateWorker(worker, name, trade)
                                },
                                onSetArchived = { id, archived ->
                                    viewModel.setWorkerArchived(id, archived)
                                },
                                isVerifyingPin = isVerifyingPin,
                                pendingWorkerIds = unfinishedDraft?.participants?.map { it.workerId }?.toSet().orEmpty(),
                                onDeleteArchivedWorkerWithPin = { workerId, pin, cb ->
                                    viewModel.deleteArchivedWorkerWithPin(workerId, pin, cb)
                                },
                            )
                        } else {
                            PinGateScreen(
                                sectionLabel = stringResource(R.string.nav_team),
                                expectedLength = if (settings.hasLegacyPin) 4 else 6,
                                isLegacyPin = settings.hasLegacyPin,
                                lockoutUntilMillis = settings.pinLockoutUntilMillis,
                                isVerifying = isVerifyingPin,
                                onVerifyPin = { pin, cb -> viewModel.verifyAndUnlockPin(pin, cb) },
                                onUpgradeLegacyPin = { newPin, cb -> viewModel.upgradeLegacyPin(newPin, cb) },
                                onRecoverWithCode = { code, newPin, cb -> viewModel.recoverAccessWithCode(code, newPin, cb) },
                            )
                        }
                    }

                    composable(ObraRoutes.RECORDS) {
                        if (supervisorUnlocked || settings.supervisorPinHash.isBlank()) {
                            RecordsScreen(
                                sessions = sessions,
                                courses = loadedCourses,
                                workers = allWorkers,
                                languageCode = settings.languageCode,
                            )
                        } else {
                            PinGateScreen(
                                sectionLabel = stringResource(R.string.nav_records),
                                expectedLength = if (settings.hasLegacyPin) 4 else 6,
                                isLegacyPin = settings.hasLegacyPin,
                                lockoutUntilMillis = settings.pinLockoutUntilMillis,
                                isVerifying = isVerifyingPin,
                                onVerifyPin = { pin, cb -> viewModel.verifyAndUnlockPin(pin, cb) },
                                onUpgradeLegacyPin = { newPin, cb -> viewModel.upgradeLegacyPin(newPin, cb) },
                                onRecoverWithCode = { code, newPin, cb -> viewModel.recoverAccessWithCode(code, newPin, cb) },
                            )
                        }
                    }

                    composable(ObraRoutes.SETTINGS) {
                        if (supervisorUnlocked || settings.supervisorPinHash.isBlank()) {
                            SettingsScreen(
                                settings = settings,
                                backupUiState = backupUiState,
                                isVerifyingPin = isVerifyingPin,
                                hasUnfinishedDraft = unfinishedDraft != null,
                                onLanguageChange = { viewModel.setLanguage(it) },
                                onCompanyDetailsChange = { company, supervisor ->
                                    viewModel.setCompanyDetails(company, supervisor)
                                },
                                onFontSizeChange = { viewModel.setFontSize(it) },
                                onReminderDaysChange = { viewModel.setReminderDays(it) },
                                onChangePinWithVerification = { current, newPin, cb ->
                                    viewModel.changePinWithVerification(current, newPin, cb)
                                },
                                onBeforeLaunchFilePicker = { viewModel.beginExternalFilePicker() },
                                onCreateBackupFileSelected = { viewModel.onCreateBackupFileSelected(it) },
                                onRestoreBackupFileSelected = { viewModel.onRestoreBackupFileSelected(it) },
                                onCancelPendingBackupDialog = { viewModel.cancelPendingBackupDialog() },
                                onCancelPendingRestoreConfirm = { viewModel.cancelPendingRestoreConfirm() },
                                onExecuteCreateBackup = { viewModel.executeCreateBackup(it) },
                                onInspectSelectedBackup = { viewModel.inspectSelectedBackup(it) },
                                onConfirmStagedRestore = { onRestart -> viewModel.confirmStagedRestore(onRestart) },
                                onEraseAllDataWithPin = { currentPin, cb ->
                                    viewModel.eraseAllDataWithPin(currentPin, cb)
                                },
                            )
                        } else {
                            PinGateScreen(
                                sectionLabel = stringResource(R.string.nav_settings),
                                expectedLength = if (settings.hasLegacyPin) 4 else 6,
                                isLegacyPin = settings.hasLegacyPin,
                                lockoutUntilMillis = settings.pinLockoutUntilMillis,
                                isVerifying = isVerifyingPin,
                                onVerifyPin = { pin, cb -> viewModel.verifyAndUnlockPin(pin, cb) },
                                onUpgradeLegacyPin = { newPin, cb -> viewModel.upgradeLegacyPin(newPin, cb) },
                                onRecoverWithCode = { code, newPin, cb -> viewModel.recoverAccessWithCode(code, newPin, cb) },
                            )
                        }
                    }

                    composable(
                        route = ObraRoutes.LESSON,
                        arguments = listOf(navArgument("courseId") { type = NavType.StringType }),
                    ) { entry ->
                        val courseId = entry.arguments?.getString("courseId") ?: return@composable
                        val course = viewModel.getCourseFromCache(courseId) ?: return@composable
                        LocalizedTalkScope(languageCode = effectiveTalkLanguage) {
                            LessonScreen(
                                course = course,
                                languageCode = effectiveTalkLanguage,
                                autoReadEnabled = settings.autoReadEnabled,
                                onAutoReadChange = { viewModel.setAutoReadEnabled(it) },
                                onBack = { navController.popBackStack() },
                                onSelectWorkers = { id ->
                                    navController.navigate(ObraRoutes.sessionSetup(id))
                                },
                            )
                        }
                    }

                    composable(
                        route = ObraRoutes.SESSION_SETUP,
                        arguments = listOf(navArgument("courseId") { type = NavType.StringType }),
                    ) { entry ->
                        val courseId = entry.arguments?.getString("courseId") ?: return@composable
                        val course = viewModel.getCourseFromCache(courseId) ?: return@composable
                        // Attendees screen belongs to the supervisor, so keep supervisor's app language.
                        SessionSetupScreen(
                            course = course,
                            languageCode = settings.languageCode,
                            activeWorkers = activeWorkers,
                            onQuickAddWorker = { name, trade, onAdded ->
                                viewModel.addWorker(name, trade, onAdded)
                            },
                            onStartTurns = { jobSite, selectedWorkers ->
                                viewModel.beginSessionDraft(
                                    courseId = course.id,
                                    jobSite = jobSite,
                                    selectedWorkers = selectedWorkers,
                                    talkLanguage = effectiveTalkLanguage,
                                )
                                navController.navigate(ObraRoutes.HANDOFF)
                            },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(ObraRoutes.HANDOFF) {
                        val draft = sessionDraft
                        val worker = draft?.currentWorker
                        if (draft == null || worker == null) {
                            LaunchedEffect(Unit) { navController.popBackStack(ObraRoutes.HOME, false) }
                            return@composable
                        }
                        if (draft.allFinished) {
                            LaunchedEffect(Unit) {
                                navController.navigate(ObraRoutes.SESSION_SUMMARY) {
                                    popUpTo(ObraRoutes.HANDOFF) { inclusive = true }
                                }
                            }
                            return@composable
                        }
                        val workerLang = worker.participantLanguage.ifBlank { draft.talkLanguage }
                        LocalizedTalkScope(languageCode = workerLang) {
                            WorkerHandoffScreen(
                                worker = worker,
                                turnIndex = draft.currentWorkerIndex,
                                totalWorkers = draft.participants.size,
                                onWorkerLanguageChange = { viewModel.setCurrentWorkerLanguage(it) },
                                onStartQuiz = { navController.navigate(ObraRoutes.QUIZ) },
                                onAttendedOnlySign = {
                                    viewModel.markCurrentWorkerAttendedOnly()
                                    navController.navigate(ObraRoutes.INDIVIDUAL_SIGNATURE)
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }

                    composable(ObraRoutes.QUIZ) {
                        val draft = sessionDraft
                        val worker = draft?.currentWorker
                        val course = draft?.let { viewModel.getCourseFromCache(it.courseId) }
                        if (draft == null || worker == null || course == null) {
                            LaunchedEffect(Unit) { navController.popBackStack(ObraRoutes.HOME, false) }
                            return@composable
                        }
                        val workerLang = worker.participantLanguage.ifBlank { draft.talkLanguage }
                        LocalizedTalkScope(languageCode = workerLang) {
                            QuizScreen(
                                course = course,
                                workerName = worker.workerName,
                                languageCode = workerLang,
                                autoReadEnabled = settings.autoReadEnabled,
                                onAutoReadChange = { viewModel.setAutoReadEnabled(it) },
                                onBack = { navController.popBackStack() },
                                onProceedToSignature = { correct, total ->
                                    // Strict result recording — never falls back to course.questions.size
                                    viewModel.recordCurrentWorkerQuiz(correct, total)
                                    navController.navigate(ObraRoutes.INDIVIDUAL_SIGNATURE)
                                },
                            )
                        }
                    }

                    composable(ObraRoutes.INDIVIDUAL_SIGNATURE) {
                        val draft = sessionDraft
                        val worker = draft?.currentWorker
                        if (draft == null || worker == null) {
                            LaunchedEffect(Unit) { navController.popBackStack(ObraRoutes.HOME, false) }
                            return@composable
                        }
                        val isLast = draft.currentWorkerIndex >= draft.participants.lastIndex
                        val workerLang = worker.participantLanguage.ifBlank { draft.talkLanguage }
                        LocalizedTalkScope(languageCode = workerLang) {
                            IndividualSignatureScreen(
                                worker = worker,
                                isLastWorker = isLast,
                                onSaveSignature = { bitmap, onError ->
                                    viewModel.saveCurrentWorkerSignatureAndAdvance(
                                        bitmap = bitmap,
                                        onComplete = { allDone ->
                                            if (allDone) {
                                                navController.navigate(ObraRoutes.SESSION_SUMMARY) {
                                                    popUpTo(ObraRoutes.HANDOFF) { inclusive = true }
                                                }
                                            } else {
                                                navController.navigate(ObraRoutes.HANDOFF) {
                                                    popUpTo(ObraRoutes.HANDOFF) { inclusive = true }
                                                }
                                            }
                                        },
                                        onError = onError,
                                    )
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }

                    composable(ObraRoutes.SESSION_SUMMARY) {
                        val draft = sessionDraft
                        val course = draft?.let { viewModel.getCourseFromCache(it.courseId) }
                        if (draft == null || course == null) {
                            LaunchedEffect(Unit) { navController.popBackStack(ObraRoutes.HOME, false) }
                            return@composable
                        }
                        // Ensure no participant bypasses quiz into PASSED: already enforced in VM & TrainingLogic
                        val matchingSaved = lastSavedSession?.takeIf {
                            it.session.sessionUuid == draft.sessionUuid
                        }
                        SessionSummaryScreen(
                            draft = draft,
                            course = course,
                            savedSession = matchingSaved,
                            languageCode = settings.languageCode,
                            onSaveSession = { onError ->
                                viewModel.saveCompletedSession(
                                    onSaved = { /* state updates savedSession */ },
                                    onError = onError,
                                )
                            },
                            onDoneHome = { returnHomeClearingStack() },
                        )
                    }
                }
            }
        }
    }

    pendingNewCourseId?.let { newCourseId ->
        val draft = unfinishedDraft
        if (draft != null) {
            val doneCount = draft.participants.count { it.finished }
            LocalizedAlertDialog(
                onDismissRequest = { pendingNewCourseId = null },
                title = { Text(stringResource(R.string.draft_replace_title)) },
                text = {
                    Text(
                        stringResource(
                            R.string.draft_replace_body,
                            doneCount,
                            draft.participants.size,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingNewCourseId = null
                            val dest = if (draft.allFinished) ObraRoutes.SESSION_SUMMARY else ObraRoutes.HANDOFF
                            navController.navigate(dest)
                        },
                        modifier = Modifier
                            .heightIn(min = 56.dp)
                            .testTag("draft_replace_continue_button"),
                    ) {
                        Text(stringResource(R.string.draft_replace_continue))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            pendingNewCourseId = null
                            viewModel.clearSessionDraft()
                            pendingTalkLangCourseId = newCourseId
                        },
                        modifier = Modifier
                            .heightIn(min = 56.dp)
                            .testTag("draft_replace_discard_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.draft_replace_discard_start),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                },
            )
        } else {
            pendingNewCourseId = null
        }
    }

    pendingTalkLangCourseId?.let { courseId ->
        var chosenLang by remember(courseId) { mutableStateOf(settings.languageCode) }
        LocalizedAlertDialog(
            onDismissRequest = { pendingTalkLangCourseId = null },
            title = { Text(stringResource(R.string.talk_lang_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.talk_lang_dialog_body),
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
                                .testTag("talk_lang_es"),
                        )
                        FilterChip(
                            selected = chosenLang == "en",
                            onClick = { chosenLang = "en" },
                            label = { Text(stringResource(R.string.lang_short_en)) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .testTag("talk_lang_en"),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingTalkLangCourseId = null
                        viewModel.setActiveTalkLanguage(chosenLang)
                        navController.navigate(ObraRoutes.lesson(courseId))
                    },
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .testTag("talk_lang_confirm_button"),
                ) {
                    Text(stringResource(R.string.action_start))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingTalkLangCourseId = null },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    pendingRecoveryCode?.let { code ->
        RecoveryCodeOnceDialog(
            code = code,
            onDismiss = { viewModel.dismissOneTimeRecoveryCode() },
        )
    }

    pendingRestoreNotice?.let { notice ->
        val messageRes = when (notice) {
            BackupStatus.RestoreAbortedNoChanges -> R.string.settings_backup_restore_no_changes
            BackupStatus.RestoreRecovered -> R.string.settings_backup_restore_recovered
            else -> R.string.settings_backup_restore_no_changes
        }
        LocalizedAlertDialog(
            onDismissRequest = { viewModel.dismissPendingRestoreNotice() },
            title = { Text(stringResource(R.string.settings_backup_section)) },
            text = { Text(stringResource(messageRes)) },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.dismissPendingRestoreNotice() },
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .testTag("restore_notice_ok_button"),
                ) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun LocalizedTalkScope(
    languageCode: String,
    content: @Composable () -> Unit,
) {
    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, languageCode) {
        LocaleHelper.createLocalizedContext(baseContext, languageCode)
    }
    val localizedConfig = remember(localizedContext) { localizedContext.resources.configuration }
    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
    ) {
        content()
    }
}
