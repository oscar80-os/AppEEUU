package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.components.PinGateScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.CoursesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LessonScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.QuizScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TeamScreen
import java.util.Calendar

object ObraRoutes {
    const val HOME = "home"
    const val COURSES = "courses"
    const val TEAM = "team"
    const val RECORDS = "records"
    const val SETTINGS = "settings"
    const val LESSON = "lesson/{courseId}"
    const val QUIZ = "quiz/{courseId}"
    const val ATTENDANCE = "attendance/{courseId}"

    fun lesson(courseId: String) = "lesson/$courseId"
    fun quiz(courseId: String) = "quiz/$courseId"
    fun attendance(courseId: String) = "attendance/$courseId"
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
    val records by viewModel.records.collectAsStateWithLifecycle()
    val activeQuizResult by viewModel.activeQuizResult.collectAsStateWithLifecycle()
    val supervisorUnlocked by viewModel.supervisorUnlocked.collectAsStateWithLifecycle()

    // Re-lock supervisor sections automatically when app leaves the foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.lockSupervisorArea()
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
            onComplete = { company, lang, pin ->
                viewModel.completeOnboarding(company, lang, pin)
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
    val completedCourseIdsCount = records.filter { it.passed }.map { it.courseId }.toSet().size

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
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
                            records = records,
                            completedCourseIdsCount = completedCourseIdsCount,
                            totalCoursesCount = loadedCourses.size.coerceAtLeast(1),
                            onStartDailyTalk = { courseId ->
                                navController.navigate(ObraRoutes.lesson(courseId))
                            },
                            onOpenCourses = { navigateTopLevel(ObraRoutes.COURSES) },
                            onOpenTeam = { navigateTopLevel(ObraRoutes.TEAM) },
                            onOpenRecords = { navigateTopLevel(ObraRoutes.RECORDS) },
                        )
                    }

                    composable(ObraRoutes.COURSES) {
                        CoursesScreen(
                            coursesState = coursesState,
                            records = records,
                            languageCode = settings.languageCode,
                            onOpenCourse = { courseId ->
                                navController.navigate(ObraRoutes.lesson(courseId))
                            },
                            onRetry = { viewModel.loadCourses(forceReload = true) },
                        )
                    }

                    composable(ObraRoutes.TEAM) {
                        if (supervisorUnlocked || settings.supervisorPinHash.isBlank()) {
                            TeamScreen(
                                allWorkers = allWorkers,
                                onAddWorker = { name, trade -> viewModel.addWorker(name, trade) },
                                onUpdateWorker = { worker, name, trade ->
                                    viewModel.updateWorker(worker, name, trade)
                                },
                                onSetArchived = { id, archived ->
                                    viewModel.setWorkerArchived(id, archived)
                                },
                            )
                        } else {
                            PinGateScreen(
                                sectionLabel = stringResource(R.string.nav_team),
                                onVerifyPin = { viewModel.verifyAndUnlockPin(it) },
                            )
                        }
                    }

                    composable(ObraRoutes.RECORDS) {
                        if (supervisorUnlocked || settings.supervisorPinHash.isBlank()) {
                            RecordsScreen(
                                records = records,
                                courses = loadedCourses,
                                workers = allWorkers,
                                languageCode = settings.languageCode,
                            )
                        } else {
                            PinGateScreen(
                                sectionLabel = stringResource(R.string.nav_records),
                                onVerifyPin = { viewModel.verifyAndUnlockPin(it) },
                            )
                        }
                    }

                    composable(ObraRoutes.SETTINGS) {
                        if (supervisorUnlocked || settings.supervisorPinHash.isBlank()) {
                            SettingsScreen(
                                settings = settings,
                                onLanguageChange = { viewModel.setLanguage(it) },
                                onCompanyNameChange = { viewModel.setCompanyName(it) },
                                onFontSizeChange = { viewModel.setFontSize(it) },
                                onPinChange = { viewModel.setSupervisorPin(it) },
                                onEraseAllData = {
                                    viewModel.eraseAllData {}
                                },
                            )
                        } else {
                            PinGateScreen(
                                sectionLabel = stringResource(R.string.nav_settings),
                                onVerifyPin = { viewModel.verifyAndUnlockPin(it) },
                            )
                        }
                    }

                    composable(
                        route = ObraRoutes.LESSON,
                        arguments = listOf(navArgument("courseId") { type = NavType.StringType }),
                    ) { entry ->
                        val courseId = entry.arguments?.getString("courseId") ?: return@composable
                        val course = viewModel.getCourseFromCache(courseId) ?: return@composable
                        LessonScreen(
                            course = course,
                            languageCode = settings.languageCode,
                            onBack = { navController.popBackStack() },
                            onStartQuiz = { id ->
                                navController.navigate(ObraRoutes.quiz(id))
                            },
                        )
                    }

                    composable(
                        route = ObraRoutes.QUIZ,
                        arguments = listOf(navArgument("courseId") { type = NavType.StringType }),
                    ) { entry ->
                        val courseId = entry.arguments?.getString("courseId") ?: return@composable
                        val course = viewModel.getCourseFromCache(courseId) ?: return@composable
                        QuizScreen(
                            course = course,
                            languageCode = settings.languageCode,
                            onBack = { navController.popBackStack() },
                            onReviewLesson = { navController.popBackStack() },
                            onPassedContinue = { correct, total ->
                                viewModel.setQuizResult(course.id, correct, total)
                                navController.navigate(ObraRoutes.attendance(course.id))
                            },
                        )
                    }

                    composable(
                        route = ObraRoutes.ATTENDANCE,
                        arguments = listOf(navArgument("courseId") { type = NavType.StringType }),
                    ) { entry ->
                        val courseId = entry.arguments?.getString("courseId") ?: return@composable
                        val course = viewModel.getCourseFromCache(courseId) ?: return@composable
                        val result = activeQuizResult
                        val correct = if (result?.courseId == courseId) result.correctAnswers else course.questions.size
                        val total = if (result?.courseId == courseId) result.totalQuestions else course.questions.size

                        AttendanceScreen(
                            course = course,
                            correctAnswers = correct,
                            totalQuestions = total,
                            languageCode = settings.languageCode,
                            activeWorkers = activeWorkers,
                            onQuickAddWorker = { name, trade, onAdded ->
                                viewModel.addWorker(name, trade, onAdded)
                            },
                            onSaveRecord = { chosen, bitmap, onSaved, onError ->
                                viewModel.saveRecord(
                                    course = course,
                                    selectedWorkers = chosen,
                                    correctAnswers = correct,
                                    totalQuestions = total,
                                    signatureBitmap = bitmap,
                                    onSaved = onSaved,
                                    onError = onError,
                                )
                            },
                            onBack = { navController.popBackStack() },
                            onDoneHome = {
                                viewModel.clearQuizResult()
                                navController.navigate(ObraRoutes.HOME) {
                                    popUpTo(ObraRoutes.HOME) { inclusive = true }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
