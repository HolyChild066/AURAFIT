package com.aurafit.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.aurafit.app.AppContainer
import com.aurafit.app.service.WorkoutForegroundService
import com.aurafit.app.ui.components.formatDuration
import com.aurafit.app.ui.exercise.ExerciseDetailScreen
import com.aurafit.app.ui.exercise.ExerciseLibraryScreen
import com.aurafit.app.ui.generator.AiGeneratorScreen
import com.aurafit.app.ui.home.HomeScreen
import com.aurafit.app.ui.nutrition.AiDietPlannerScreen
import com.aurafit.app.ui.nutrition.NutritionLabelScannerScreen
import com.aurafit.app.ui.nutrition.NutritionScreen
import com.aurafit.app.ui.onboarding.ForgotPasswordScreen
import com.aurafit.app.ui.onboarding.LoginScreen
import com.aurafit.app.ui.onboarding.OnboardingFlowScreen
import com.aurafit.app.ui.onboarding.RegisterScreen
import com.aurafit.app.ui.onboarding.WelcomeScreen
import com.aurafit.app.ui.planner.PlanScreen
import com.aurafit.app.ui.profile.ProfileHubScreen
import com.aurafit.app.ui.profile.ProfileSettingsScreen
import com.aurafit.app.ui.progress.ProgressScreen
import com.aurafit.app.ui.recovery.RecoveryCheckInScreen
import com.aurafit.app.ui.session.TrainTabScreen
import com.aurafit.app.ui.session.WorkoutSummaryScreen
import com.aurafit.app.ui.theme.AuraBackground
import com.aurafit.app.ui.theme.AuraOutlineVariant
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraSurfaceContainer
import com.aurafit.app.ui.workout.RoutineBuilderScreen
import com.aurafit.app.ui.workout.WorkoutDetailScreen
import kotlinx.coroutines.launch

object Routes {
    const val WELCOME = "welcome"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT_PASSWORD = "forgot_password"
    const val ONBOARDING = "onboarding"

    const val HOME = "home"
    const val PLAN = "plan"
    const val TRAIN = "train"
    const val NUTRITION = "nutrition"
    const val PROGRESS = "progress"
    const val LABEL_SCANNER = "label_scanner"
    const val AI_DIET_PLANNER = "ai_diet_planner"
    const val LIBRARY = "library"
    const val EXERCISE_DETAIL = "exercise/{exerciseId}"
    const val WORKOUT_DETAIL = "workout_detail/{routineDayId}"
    const val ROUTINE_BUILDER = "routine_builder?routineId={routineId}"
    const val AI_GENERATOR = "ai_generator"
    const val SUMMARY = "summary/{sessionId}"
    const val RECOVERY = "recovery"
    const val PROFILE_HUB = "profile_hub"
    const val SETTINGS = "settings"

    fun exerciseDetail(id: String) = "exercise/$id"
    fun workoutDetail(dayId: Long) = "workout_detail/$dayId"
    fun routineBuilder(id: Long? = null) = if (id != null) "routine_builder?routineId=$id" else "routine_builder?routineId=-1"
    fun summary(sessionId: Long) = "summary/$sessionId"
}

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

private val bottomTabs = listOf(
    BottomTab(Routes.HOME, "Home", Icons.Default.Home),
    BottomTab(Routes.PLAN, "Plan", Icons.Default.CalendarMonth),
    BottomTab(Routes.TRAIN, "Train", Icons.Default.FitnessCenter),
    BottomTab(Routes.NUTRITION, "Nutrition", Icons.Default.Restaurant),
    BottomTab(Routes.PROGRESS, "Progress", Icons.Default.BarChart)
)

@Composable
fun AuraNavHost(container: AppContainer) {
    val initialSettings by container.settingsRepository.settingsFlow.collectAsState(initial = null)
    val settings = initialSettings
    if (settings == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = AuraPrimary)
        }
        return
    }

    val startDestination = remember {
        when {
            !settings.isSignedIn -> Routes.WELCOME
            !settings.onboardingCompleted -> Routes.ONBOARDING
            else -> Routes.HOME
        }
    }

    val activeSession by container.sessionRepository.observeActiveSession().collectAsState(initial = null)
    val restState by WorkoutForegroundService.restState.collectAsState()

    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = bottomTabs.any { it.route == currentRoute }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateRoot(route: String) {
        navController.navigate(route) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    LaunchedEffect(settings.isSignedIn, settings.onboardingCompleted) {
        val onAuthRoute = currentRoute in setOf(
            Routes.WELCOME,
            Routes.LOGIN,
            Routes.REGISTER,
            Routes.FORGOT_PASSWORD
        )
        if (settings.isSignedIn && onAuthRoute) {
            navigateRoot(if (settings.onboardingCompleted) Routes.HOME else Routes.ONBOARDING)
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Persistent sticky Active Workout & Rest Timer mini-bar across tabs
                    if (activeSession != null && currentRoute != Routes.TRAIN) {
                        Surface(
                            color = AuraPrimary.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { navigateTab(Routes.TRAIN) }
                        ) {
                            Column {
                                HorizontalDivider(color = AuraPrimary.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = AuraPrimary, modifier = Modifier.size(18.dp))
                                        Column {
                                            Text(
                                                text = activeSession!!.session.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (restState.isActive) "Rest: ${formatDuration(restState.remainingSeconds.toLong())}" else "Workout in progress · Tap to resume",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AuraPrimary
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(AuraPrimary)
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = AuraBackground, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.size(2.dp))
                                            Text("Resume", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AuraBackground)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = AuraOutlineVariant.copy(alpha = 0.3f))
                    NavigationBar(containerColor = AuraSurfaceContainer) {
                        bottomTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.WELCOME) {
                WelcomeScreen(
                    container = container,
                    onCreateAccount = { navController.navigate(Routes.REGISTER) },
                    onSignIn = { navController.navigate(Routes.LOGIN) },
                    onSocialAuthSuccess = { needsOnboarding ->
                        navigateRoot(if (needsOnboarding) Routes.ONBOARDING else Routes.HOME)
                    },
                    onContinueGuest = { navigateRoot(Routes.ONBOARDING) }
                )
            }

            composable(Routes.LOGIN) {
                LoginScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onGoToRegister = {
                        navController.popBackStack()
                        navController.navigate(Routes.REGISTER)
                    },
                    onForgotPassword = { navController.navigate(Routes.FORGOT_PASSWORD) },
                    onLoginSuccess = { needsOnboarding ->
                        navigateRoot(if (needsOnboarding) Routes.ONBOARDING else Routes.HOME)
                    }
                )
            }

            composable(Routes.REGISTER) {
                RegisterScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onGoToLogin = {
                        navController.popBackStack()
                        navController.navigate(Routes.LOGIN)
                    },
                    onRegisterSuccess = { needsOnboarding ->
                        navigateRoot(if (needsOnboarding) Routes.ONBOARDING else Routes.HOME)
                    }
                )
            }

            composable(Routes.FORGOT_PASSWORD) {
                ForgotPasswordScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onResetComplete = { navController.popBackStack() }
                )
            }

            composable(Routes.ONBOARDING) {
                OnboardingFlowScreen(
                    container = container,
                    onComplete = { navigateRoot(Routes.HOME) }
                )
            }

            composable(Routes.HOME) {
                HomeScreen(
                    container = container,
                    onStartRoutineDay = { dayId ->
                        scope.launch {
                            container.sessionRepository.startSessionFromRoutineDay(dayId)
                            navigateTab(Routes.TRAIN)
                        }
                    },
                    onStartFreestyleWorkout = {
                        scope.launch {
                            container.sessionRepository.startQuickSession("Freestyle Workout")
                            navigateTab(Routes.TRAIN)
                        }
                    },
                    onOpenWorkoutDetail = { dayId -> navController.navigate(Routes.workoutDetail(dayId)) },
                    onOpenSessionSummary = { sessionId -> navController.navigate(Routes.summary(sessionId)) },
                    onOpenPlanner = { navigateTab(Routes.PLAN) },
                    onOpenNutrition = { navigateTab(Routes.NUTRITION) },
                    onOpenLabelScanner = { navController.navigate(Routes.LABEL_SCANNER) },
                    onOpenProgress = { navigateTab(Routes.PROGRESS) },
                    onOpenAiGenerator = { navController.navigate(Routes.AI_GENERATOR) },
                    onOpenLibrary = { navController.navigate(Routes.LIBRARY) },
                    onOpenRecovery = { navController.navigate(Routes.RECOVERY) },
                    onOpenProfile = { navController.navigate(Routes.PROFILE_HUB) }
                )
            }

            composable(Routes.PLAN) {
                PlanScreen(
                    container = container,
                    onCreateRoutine = { navController.navigate(Routes.routineBuilder(null)) },
                    onEditRoutine = { id -> navController.navigate(Routes.routineBuilder(id)) },
                    onOpenWorkoutDetail = { dayId -> navController.navigate(Routes.workoutDetail(dayId)) },
                    onStartRoutineDay = { dayId ->
                        scope.launch {
                            container.sessionRepository.startSessionFromRoutineDay(dayId)
                            navigateTab(Routes.TRAIN)
                        }
                    },
                    onOpenAiGenerator = { navController.navigate(Routes.AI_GENERATOR) },
                    onOpenExerciseDetail = { exId -> navController.navigate(Routes.exerciseDetail(exId)) },
                    onOpenProfile = { navController.navigate(Routes.PROFILE_HUB) }
                )
            }

            composable(Routes.TRAIN) {
                TrainTabScreen(
                    container = container,
                    onWorkoutCompleted = { sessionId -> navController.navigate(Routes.summary(sessionId)) },
                    onOpenPlanner = { navigateTab(Routes.PLAN) },
                    onOpenProfile = { navController.navigate(Routes.PROFILE_HUB) }
                )
            }

            composable(Routes.NUTRITION) {
                NutritionScreen(
                    container = container,
                    onOpenLabelScanner = { navController.navigate(Routes.LABEL_SCANNER) },
                    onOpenAiDietPlanner = { navController.navigate(Routes.AI_DIET_PLANNER) },
                    onOpenProfile = { navController.navigate(Routes.PROFILE_HUB) }
                )
            }

            composable(Routes.LABEL_SCANNER) {
                NutritionLabelScannerScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onLogged = { navController.popBackStack() }
                )
            }

            composable(Routes.AI_DIET_PLANNER) {
                AiDietPlannerScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }

            composable(Routes.PROGRESS) {
                ProgressScreen(
                    container = container,
                    onOpenProfile = { navController.navigate(Routes.PROFILE_HUB) }
                )
            }

            composable(Routes.LIBRARY) {
                ExerciseLibraryScreen(
                    container = container,
                    pickerMode = false,
                    embedded = false,
                    onBack = { navController.popBackStack() },
                    onSelectExercise = { ex -> navController.navigate(Routes.exerciseDetail(ex.exerciseId)) }
                )
            }

            composable(
                route = Routes.EXERCISE_DETAIL,
                arguments = listOf(navArgument("exerciseId") { type = NavType.StringType })
            ) { entry ->
                val exId = entry.arguments?.getString("exerciseId").orEmpty()
                ExerciseDetailScreen(
                    container = container,
                    exerciseId = exId,
                    onBack = { navController.popBackStack() },
                    onOpenAlternative = { altId -> navController.navigate(Routes.exerciseDetail(altId)) }
                )
            }

            composable(
                route = Routes.WORKOUT_DETAIL,
                arguments = listOf(navArgument("routineDayId") { type = NavType.LongType })
            ) { entry ->
                val dayId = entry.arguments?.getLong("routineDayId") ?: return@composable
                WorkoutDetailScreen(
                    container = container,
                    routineDayId = dayId,
                    onBack = { navController.popBackStack() },
                    onEditRoutine = { rid -> navController.navigate(Routes.routineBuilder(rid)) },
                    onOpenExerciseDetail = { exId -> navController.navigate(Routes.exerciseDetail(exId)) },
                    onStartWorkout = { id ->
                        scope.launch {
                            container.sessionRepository.startSessionFromRoutineDay(id)
                            navController.popBackStack()
                            navigateTab(Routes.TRAIN)
                        }
                    }
                )
            }

            composable(
                route = Routes.ROUTINE_BUILDER,
                arguments = listOf(navArgument("routineId") { type = NavType.LongType; defaultValue = -1L })
            ) { entry ->
                val rid = entry.arguments?.getLong("routineId")?.takeIf { it > 0L }
                RoutineBuilderScreen(
                    container = container,
                    routineId = rid,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }

            composable(Routes.AI_GENERATOR) {
                AiGeneratorScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onSavedToPlanner = {
                        navController.popBackStack()
                        navigateTab(Routes.PLAN)
                    }
                )
            }

            composable(
                route = Routes.SUMMARY,
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
            ) { entry ->
                val sid = entry.arguments?.getLong("sessionId") ?: return@composable
                WorkoutSummaryScreen(
                    container = container,
                    sessionId = sid,
                    onDone = {
                        navController.popBackStack()
                        navigateTab(Routes.HOME)
                    }
                )
            }

            composable(Routes.RECOVERY) {
                RecoveryCheckInScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }

            composable(Routes.PROFILE_HUB) {
                ProfileHubScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenRecovery = { navController.navigate(Routes.RECOVERY) },
                    onRerunOnboarding = { navController.navigate(Routes.ONBOARDING) },
                    onSignedOut = { navigateRoot(Routes.WELCOME) }
                )
            }

            composable(Routes.SETTINGS) {
                ProfileSettingsScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
