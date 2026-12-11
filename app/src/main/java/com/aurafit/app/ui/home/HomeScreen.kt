package com.aurafit.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aurafit.app.AppContainer
import com.aurafit.app.ai.CoachQaAnswer
import com.aurafit.app.ai.DailyCoachBrief
import com.aurafit.app.data.database.dao.RoutineDayWithExercises
import com.aurafit.app.data.database.dao.SessionWithExercises
import com.aurafit.app.data.database.entities.MuscleGroup
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.domain.analytics.StatsCalculator
import com.aurafit.app.domain.analytics.VolumeCalculator
import com.aurafit.app.domain.unit.WeightFormatter
import com.aurafit.app.ui.components.AuraBarChart
import com.aurafit.app.ui.components.AuraBrandLogo
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraHeroCard
import com.aurafit.app.ui.components.AuraProfileAvatar
import com.aurafit.app.ui.components.CircularProgressRing
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.components.SectionHeader
import com.aurafit.app.ui.components.formatDuration
import com.aurafit.app.ui.components.weekdayShortName
import com.aurafit.app.ui.theme.AuraBackground
import com.aurafit.app.ui.theme.AuraOutlineVariant
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraSuccess
import com.aurafit.app.ui.theme.AuraSurfaceContainer
import com.aurafit.app.ui.theme.AuraSurfaceContainerHigh
import com.aurafit.app.ui.theme.AuraSurfaceContainerHighest
import com.aurafit.app.ui.theme.AuraTertiary
import com.aurafit.app.ui.theme.AuraWarning
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val HydrationAccent = Color(0xFF4FC3F7)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    onStartRoutineDay: (Long) -> Unit,
    onStartFreestyleWorkout: () -> Unit,
    onOpenWorkoutDetail: (Long) -> Unit,
    onOpenSessionSummary: (Long) -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenNutrition: () -> Unit,
    onOpenLabelScanner: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenAiGenerator: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenRecovery: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
    val isOnline by container.connectivityObserver.isOnline.collectAsState()
    val scheduledDays by container.routineRepository.observeScheduledWeekDays().collectAsState(initial = emptyList())
    val completedSessions by container.sessionRepository.observeCompletedSessions().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    val today = remember { LocalDate.now() }
    val todayEpochDay = remember(today) { today.toEpochDay() }
    val todayFoodLogs by remember(todayEpochDay) {
        container.nutritionRepository.observeFoodLogsForDay(todayEpochDay)
    }.collectAsState(initial = emptyList())
    val todayCaloriesEaten = todayFoodLogs.sumOf { it.caloriesKcal }
    val todayProteinG = todayFoodLogs.sumOf { it.proteinG }
    val todayCarbsG = todayFoodLogs.sumOf { it.carbsG }
    val todayFatG = todayFoodLogs.sumOf { it.fatG }
    val todayWeekday = today.dayOfWeek.value
    val greeting = remember {
        when (LocalTime.now().hour) {
            in 0..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val todaysWorkout = scheduledDays.firstOrNull { it.day.weekday == todayWeekday && !it.day.isRestDay }
    val nextWorkout = scheduledDays.firstOrNull { (it.day.weekday ?: 0) > todayWeekday && !it.day.isRestDay }
        ?: scheduledDays.firstOrNull { !it.day.isRestDay }

    val zoneId = remember { ZoneId.systemDefault() }
    val todaysCompletedSession = remember(completedSessions, today) {
        completedSessions.firstOrNull { sw ->
            Instant.ofEpochMilli(sw.session.sessionDate).atZone(zoneId).toLocalDate() == today
        }
    }

    val stats = remember(completedSessions) { StatsCalculator.compute(completedSessions) }
    val checkedInToday = settings.lastReadinessEpochDay == todayEpochDay && settings.lastReadinessScore > 0
    val readyScore = if (checkedInToday) settings.lastReadinessScore else 0
    val soreMuscles = remember(settings.lastReadinessEpochDay, settings.lastSoreMusclesCsv, todayEpochDay) {
        if (settings.lastReadinessEpochDay == todayEpochDay) {
            settings.lastSoreMusclesCsv.split(",")
                .mapNotNull { runCatching { MuscleGroup.valueOf(it) }.getOrNull() }
        } else emptyList()
    }
    val weeklyGoalTarget = settings.preferredDaysPerWeek.coerceAtLeast(1)
    val todayWaterMl = settings.effectiveTodayWaterMl(todayEpochDay)
    val waterGoalMl = settings.dailyWaterGoalMl.coerceIn(1000, 6000)

    val todaysMuscles = remember(todaysWorkout) {
        todaysWorkout?.exercises?.mapNotNull { it.exercise?.muscleGroup }?.distinct() ?: emptyList()
    }

    // Instant offline Daily Coach Brief + optional AI-enhanced refresh
    val offlineBrief = remember(
        todaysWorkout?.day?.dayName,
        todaysMuscles,
        todaysCompletedSession?.session?.sessionId,
        stats.workoutsThisWeek,
        weeklyGoalTarget,
        readyScore,
        soreMuscles,
        todayWaterMl,
        waterGoalMl,
        settings.fitnessGoal
    ) {
        container.aiRepository.buildOfflineDailyBrief(
            todaysWorkoutName = todaysWorkout?.day?.dayName,
            todaysMuscles = todaysMuscles,
            completedToday = todaysCompletedSession != null,
            workoutsThisWeek = stats.workoutsThisWeek,
            weeklyGoal = weeklyGoalTarget,
            readinessScore = readyScore,
            soreMuscles = soreMuscles,
            todayWaterMl = todayWaterMl,
            waterGoalMl = waterGoalMl,
            fitnessGoal = settings.fitnessGoal
        )
    }
    var aiBriefOverride by remember { mutableStateOf<DailyCoachBrief?>(null) }
    var isRefreshingBrief by remember { mutableStateOf(false) }
    val activeBrief = aiBriefOverride ?: offlineBrief

    // Interactive states
    var selectedDayOffset by remember { mutableIntStateOf(todayWeekday - 1) }
    var showWaterGoalDialog by remember { mutableStateOf(false) }
    var showAskCoachSheet by remember { mutableStateOf(false) }
    var coachQuestionInput by remember { mutableStateOf("") }
    var coachQaAnswer by remember { mutableStateOf<CoachQaAnswer?>(null) }
    var isAskingCoach by remember { mutableStateOf(false) }

    fun submitCoachQuestion(promptText: String) {
        val clean = promptText.trim()
        if (clean.isEmpty() || isAskingCoach) return
        coachQuestionInput = clean
        isAskingCoach = true
        scope.launch {
            coachQaAnswer = container.aiRepository.askCoachQuestion(
                question = clean,
                todaysWorkoutName = todaysWorkout?.day?.dayName,
                todaysMuscles = todaysMuscles,
                workoutsThisWeek = stats.workoutsThisWeek,
                weeklyGoal = weeklyGoalTarget
            )
            isAskingCoach = false
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Dynamic Header: Time-of-day greeting + Streak pill + Profile Avatar
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    AuraBrandLogo(size = 38.dp)
                    Column {
                        Text(
                            text = "$greeting, ${settings.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = today.format(DateTimeFormatter.ofPattern("EEEE, MMM d")),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StreakPill(streakWeeks = stats.currentWeekStreak)
                        }
                        if (!isOnline) {
                            Spacer(modifier = Modifier.height(4.dp))
                            MuscleBadge("OFFLINE MODE · FULL LOCAL ACCESS", accent = AuraTertiary)
                        }
                    }
                }
                AuraProfileAvatar(displayName = settings.displayName, onClick = onOpenProfile, size = 42.dp)
            }
        }

        // 2. Context-Aware Hero Card (Completed Today / Scheduled Today / Rest Day)
        item {
            ContextAwareHeroCard(
                todaysCompletedSession = todaysCompletedSession,
                todaysWorkout = todaysWorkout,
                nextWorkout = nextWorkout,
                hasAnyScheduledDays = scheduledDays.any { !it.day.isRestDay },
                checkedInToday = checkedInToday,
                readyScore = readyScore,
                preferredDurationMinutes = settings.preferredDurationMinutes,
                weightUnit = settings.weightUnit,
                onStartRoutineDay = onStartRoutineDay,
                onStartFreestyleWorkout = onStartFreestyleWorkout,
                onOpenWorkoutDetail = onOpenWorkoutDetail,
                onOpenSessionSummary = onOpenSessionSummary,
                onOpenAiGenerator = onOpenAiGenerator,
                onOpenPlanner = onOpenPlanner
            )
        }

        // 3. Quick KPIs (Weekly Goal + Readiness Rings)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AuraCard(onClick = onOpenPlanner, modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressRing(
                            progress = stats.workoutsThisWeek.toFloat() / weeklyGoalTarget.toFloat(),
                            centerTitle = "${stats.workoutsThisWeek}/$weeklyGoalTarget",
                            centerSubtitle = "This Wk",
                            size = 82.dp,
                            strokeWidth = 8.dp,
                            accentColor = AuraPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Weekly Goal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (stats.workoutsThisWeek >= weeklyGoalTarget) "Target reached!" else "${stats.currentWeekStreak}w streak",
                            style = MaterialTheme.typography.labelSmall,
                            color = AuraPrimary
                        )
                    }
                }

                val readyColor = when {
                    !checkedInToday -> AuraWarning
                    readyScore >= 80 -> AuraPrimary
                    readyScore >= 55 -> AuraTertiary
                    else -> AuraWarning
                }
                AuraCard(onClick = onOpenRecovery, modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressRing(
                            progress = if (checkedInToday) readyScore / 100f else 0.15f,
                            centerTitle = if (checkedInToday) "$readyScore%" else "Check",
                            centerSubtitle = if (checkedInToday) "Ready" else "In",
                            size = 82.dp,
                            strokeWidth = 8.dp,
                            accentColor = readyColor
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Readiness", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (checkedInToday) "Tap to update" else "Log recovery",
                            style = MaterialTheme.typography.labelSmall,
                            color = readyColor
                        )
                    }
                }
            }
        }

        // 4. Interactive Daily Hydration Tracker Card
        item {
            HydrationTrackerCard(
                currentMl = todayWaterMl,
                goalMl = waterGoalMl,
                onAddWater = { delta ->
                    scope.launch { container.settingsRepository.addWaterMl(delta, todayEpochDay) }
                },
                onEditGoal = { showWaterGoalDialog = true }
            )
        }

        // 4b. Compact Daily Calories & Macros Summary Card
        item {
            val kcalRatio = (todayCaloriesEaten.toFloat() / settings.calorieGoalKcal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            val animatedKcalFill by animateFloatAsState(
                targetValue = kcalRatio,
                animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                label = "home_kcal_fill"
            )
            AuraCard(onClick = onOpenNutrition) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AuraPrimary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Restaurant, contentDescription = null, tint = AuraPrimary, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text("Calories & Macros", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "$todayCaloriesEaten / ${settings.calorieGoalKcal} kcal",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (todayCaloriesEaten > settings.calorieGoalKcal) AuraWarning else AuraPrimary
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenLabelScanner,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Scan", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(AuraSurfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedKcalFill)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(if (todayCaloriesEaten > settings.calorieGoalKcal) AuraWarning else AuraPrimary)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "P ${todayProteinG.roundToInt()}/${settings.proteinGoalG}g · C ${todayCarbsG.roundToInt()}/${settings.carbsGoalG}g · F ${todayFatG.roundToInt()}/${settings.fatGoalG}g",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 5. Smart AI Daily Coach Card (Daily Brief + Refresh + Ask Coach)
        item {
            AiDailyCoachCard(
                brief = activeBrief,
                isRefreshing = isRefreshingBrief,
                onRefresh = {
                    if (!isRefreshingBrief) {
                        isRefreshingBrief = true
                        scope.launch {
                            aiBriefOverride = container.aiRepository.generateDailyCoachBrief(
                                todaysWorkoutName = todaysWorkout?.day?.dayName,
                                todaysMuscles = todaysMuscles,
                                completedToday = todaysCompletedSession != null,
                                workoutsThisWeek = stats.workoutsThisWeek,
                                weeklyGoal = weeklyGoalTarget,
                                todayWaterMl = todayWaterMl,
                                waterGoalMl = waterGoalMl,
                                preferOffline = false
                            )
                            isRefreshingBrief = false
                        }
                    }
                },
                onAskCoach = { showAskCoachSheet = true }
            )
        }

        // 6. Interactive 7-Day Schedule Strip with inline day preview
        item {
            SectionHeader("This Week", actionLabel = "Schedule", onAction = onOpenPlanner)
            Spacer(modifier = Modifier.height(6.dp))
            InteractiveWeekScheduleCard(
                today = today,
                todayWeekday = todayWeekday,
                selectedDayOffset = selectedDayOffset,
                onSelectDay = { selectedDayOffset = it },
                scheduledDays = scheduledDays,
                completedSessions = completedSessions,
                activityByDate = stats.activityByDate,
                weightUnit = settings.weightUnit,
                onStartRoutineDay = onStartRoutineDay,
                onOpenWorkoutDetail = onOpenWorkoutDetail,
                onOpenSessionSummary = onOpenSessionSummary,
                onStartFreestyleWorkout = onStartFreestyleWorkout,
                onOpenPlanner = onOpenPlanner
            )
        }

        // 7. 6-Week Training Volume Mini-Chart
        item {
            SectionHeader("Training Volume", actionLabel = "Progress", onAction = onOpenProgress)
            Spacer(modifier = Modifier.height(6.dp))
            WeeklyVolumeMiniChartCard(
                weeklyBuckets = stats.weeklyBuckets,
                weightUnit = settings.weightUnit,
                onOpenProgress = onOpenProgress
            )
        }

        // 8. Quick Actions Strip (Freestyle / AI Plan / Exercises)
        item {
            SectionHeader("Quick Actions")
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AuraCard(onClick = onStartFreestyleWorkout, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Bolt, contentDescription = null, tint = AuraPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Freestyle", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text("Quick start", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                AuraCard(onClick = onOpenAiGenerator, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AuraTertiary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("AI Plan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text("Online/Offline", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                AuraCard(onClick = onOpenLibrary, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = AuraWarning)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Exercises", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text("6,554 lifts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }

        // 9. Recent Workouts (up to 2 sessions, or starter card)
        item {
            SectionHeader("Recent Workouts", actionLabel = "All", onAction = onOpenProgress)
            Spacer(modifier = Modifier.height(6.dp))
            val recentList = completedSessions.take(2)
            if (recentList.isEmpty()) {
                AuraCard(onClick = onStartFreestyleWorkout) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("No completed workouts yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                "Start today's routine or tap here to launch a quick Freestyle session.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AuraPrimary)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    recentList.forEach { sessionWithEx ->
                        val dateLabel = Instant.ofEpochMilli(sessionWithEx.session.sessionDate)
                            .atZone(zoneId)
                            .toLocalDate()
                            .format(DateTimeFormatter.ofPattern("MMM d"))
                        val totalSets = sessionWithEx.exercises.sumOf { ex -> ex.sets.count { it.completed } }
                        val totalVolKg = sessionWithEx.exercises.sumOf { ex -> VolumeCalculator.totalVolume(ex.sets) }
                        AuraCard(onClick = { onOpenSessionSummary(sessionWithEx.session.sessionId) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(AuraPrimary.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = AuraPrimary, modifier = Modifier.size(20.dp))
                                    }
                                    Column {
                                        Text(
                                            text = sessionWithEx.session.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$dateLabel · ${formatDuration(sessionWithEx.session.durationSeconds)} · $totalSets sets · ${WeightFormatter.formatVolume(totalVolKg, settings.weightUnit)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    // Hydration Goal Picker Dialog
    if (showWaterGoalDialog) {
        val presets = listOf(2000, 2500, 3000, 3500, 4000)
        AlertDialog(
            onDismissRequest = { showWaterGoalDialog = false },
            title = { Text("Daily Hydration Goal", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Choose your daily water target:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = waterGoalMl == preset,
                                onClick = {
                                    scope.launch { container.settingsRepository.setWaterGoalMl(preset) }
                                    showWaterGoalDialog = false
                                },
                                label = { Text("$preset ml") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWaterGoalDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // Quick "Ask Coach" Bottom Sheet
    if (showAskCoachSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAskCoachSheet = false },
            sheetState = sheetState,
            containerColor = AuraSurfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AuraPrimary)
                    Text("Ask AuraFit Coach", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Get quick guidance tailored to your readiness, today's workout, and weekly goal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val quickPrompts = listOf(
                    "Adjust today for my readiness",
                    "5-min warmup for today",
                    "How to hit my weekly goal"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickPrompts.forEach { prompt ->
                        AssistChip(
                            onClick = { submitCoachQuestion(prompt) },
                            label = { Text(prompt, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = coachQuestionInput,
                        onValueChange = { coachQuestionInput = it },
                        placeholder = { Text("Ask about warmup, weights, rest...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = { submitCoachQuestion(coachQuestionInput) },
                        enabled = coachQuestionInput.isNotBlank() && !isAskingCoach,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        if (isAskingCoach) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = AuraBackground
                            )
                        } else {
                            Icon(Icons.Default.Send, contentDescription = "Send", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (coachQaAnswer != null) {
                    val ans = coachQaAnswer!!
                    Surface(
                        color = AuraSurfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, AuraPrimary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MuscleBadge(ans.source.badgeLabel, accent = AuraTertiary)
                            Text(
                                text = ans.answer,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakPill(streakWeeks: Int) {
    val active = streakWeeks > 0
    val accent = if (active) AuraPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) AuraPrimary.copy(alpha = 0.16f) else AuraSurfaceContainerHigh)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = Icons.Default.LocalFireDepartment,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = if (active) "${streakWeeks}w streak" else "Start streak",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContextAwareHeroCard(
    todaysCompletedSession: SessionWithExercises?,
    todaysWorkout: RoutineDayWithExercises?,
    nextWorkout: RoutineDayWithExercises?,
    hasAnyScheduledDays: Boolean,
    checkedInToday: Boolean,
    readyScore: Int,
    preferredDurationMinutes: Int,
    weightUnit: String,
    onStartRoutineDay: (Long) -> Unit,
    onStartFreestyleWorkout: () -> Unit,
    onOpenWorkoutDetail: (Long) -> Unit,
    onOpenSessionSummary: (Long) -> Unit,
    onOpenAiGenerator: () -> Unit,
    onOpenPlanner: () -> Unit
) {
    AuraHeroCard {
        when {
            // State A: Completed Today celebration card
            todaysCompletedSession != null -> {
                val totalSets = todaysCompletedSession.exercises.sumOf { ex -> ex.sets.count { it.completed } }
                val totalVolKg = todaysCompletedSession.exercises.sumOf { ex -> VolumeCalculator.totalVolume(ex.sets) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AuraSuccess, modifier = Modifier.size(16.dp))
                    MuscleBadge("WORKOUT COMPLETE", accent = AuraSuccess)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = todaysCompletedSession.session.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AuraSurfaceContainerHigh.copy(alpha = 0.75f))
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    HeroMiniStat("Sets", "$totalSets")
                    HeroMiniStat("Volume", WeightFormatter.formatVolume(totalVolKg, weightUnit))
                    HeroMiniStat("Time", formatDuration(todaysCompletedSession.session.durationSeconds))
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onOpenSessionSummary(todaysCompletedSession.session.sessionId) },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("View Summary", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onStartFreestyleWorkout,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Freestyle")
                    }
                }
            }

            // State B: Scheduled Today
            todaysWorkout != null -> {
                val (intensityLabel, intensityAccent) = when {
                    !checkedInToday -> "Log Readiness" to AuraWarning
                    readyScore >= 80 -> "Peak Push" to AuraPrimary
                    readyScore >= 55 -> "Steady Pace" to AuraTertiary
                    else -> "Light / Deload" to AuraWarning
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MuscleBadge("TODAY'S WORKOUT")
                    MuscleBadge(intensityLabel, accent = intensityAccent)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = todaysWorkout.day.dayName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "~$preferredDurationMinutes min · ${todaysWorkout.exercises.size} exercises",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val muscleLabels = todaysWorkout.exercises
                    .mapNotNull { it.exercise?.muscleGroup?.label }
                    .distinct()
                    .take(3)
                if (muscleLabels.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        muscleLabels.forEach { label ->
                            MuscleBadge(label, accent = AuraTertiary)
                        }
                    }
                }

                val previewExercises = todaysWorkout.exercises
                    .sortedBy { it.routineExercise.orderIndex }
                    .take(3)
                if (previewExercises.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AuraSurfaceContainerHigh.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        previewExercises.forEach { item ->
                            val re = item.routineExercise
                            val name = item.exercise?.name ?: re.exerciseId
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${re.targetSets}×${re.minReps}–${re.maxReps}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AuraPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onStartRoutineDay(todaysWorkout.day.routineDayId) },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Start Now", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onOpenWorkoutDetail(todaysWorkout.day.routineDayId) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Preview")
                    }
                }
            }

            // State C: Rest Day or No Schedule Yet
            else -> {
                MuscleBadge(
                    text = if (hasAnyScheduledDays) "ACTIVE RECOVERY" else "READY TO TRAIN",
                    accent = AuraTertiary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (nextWorkout != null) {
                        "Next: ${nextWorkout.day.dayName} (${weekdayShortName(nextWorkout.day.weekday)})"
                    } else {
                        "Build Your First Plan"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (nextWorkout != null) {
                        "${nextWorkout.exercises.size} exercises queued. Recover today, or jump into a Freestyle session anytime."
                    } else {
                        "Generate an AI/Offline routine tailored to your equipment or start a Freestyle workout right now."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onOpenAiGenerator,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("AI Plan", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            if (nextWorkout != null) onStartRoutineDay(nextWorkout.day.routineDayId)
                            else onOpenPlanner()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (nextWorkout != null) "Start Next" else "Planner")
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AuraPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HydrationTrackerCard(
    currentMl: Int,
    goalMl: Int,
    onAddWater: (Int) -> Unit,
    onEditGoal: () -> Unit
) {
    val rawRatio = (currentMl.toFloat() / goalMl.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val animatedFill by animateFloatAsState(
        targetValue = rawRatio,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "water_progress"
    )
    val pct = (rawRatio * 100f).roundToInt()

    AuraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(HydrationAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.WaterDrop, contentDescription = null, tint = HydrationAccent, modifier = Modifier.size(19.dp))
                }
                Column {
                    Text("Daily Hydration", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "$currentMl / $goalMl ml · $pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pct >= 100) AuraSuccess else HydrationAccent
                    )
                }
            }
            IconButton(onClick = onEditGoal, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "Edit hydration goal",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(AuraSurfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFill)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(HydrationAccent, AuraTertiary)
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onAddWater(250) },
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = HydrationAccent.copy(alpha = 0.18f),
                    contentColor = HydrationAccent
                )
            ) {
                Text("+250 ml", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { onAddWater(500) },
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = HydrationAccent.copy(alpha = 0.28f),
                    contentColor = HydrationAccent
                )
            ) {
                Text("+500 ml", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { onAddWater(-250) },
                enabled = currentMl > 0,
                modifier = Modifier.height(38.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
            ) {
                Text("-250", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun AiDailyCoachCard(
    brief: DailyCoachBrief,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onAskCoach: () -> Unit
) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFF1A261E),
            AuraSurfaceContainer
        )
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(gradient)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AuraTertiary.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.15f),
                        radius = size.maxDimension * 0.55f
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.92f, size.height * 0.15f)
                )
            }
            .border(1.dp, AuraTertiary.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AuraTertiary, modifier = Modifier.size(18.dp))
                    Text("AI Daily Coach", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = AuraTertiary)
                    MuscleBadge(brief.intensityTag, accent = AuraPrimary)
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    modifier = Modifier.size(30.dp)
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AuraTertiary)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh AI brief", tint = AuraTertiary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Text(
                text = brief.headline,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = brief.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Tip: ${brief.actionTip}",
                style = MaterialTheme.typography.labelSmall,
                color = AuraPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = brief.source.badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onAskCoach,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("Ask Coach", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun InteractiveWeekScheduleCard(
    today: LocalDate,
    todayWeekday: Int,
    selectedDayOffset: Int,
    onSelectDay: (Int) -> Unit,
    scheduledDays: List<RoutineDayWithExercises>,
    completedSessions: List<SessionWithExercises>,
    activityByDate: Map<LocalDate, Int>,
    weightUnit: String,
    onStartRoutineDay: (Long) -> Unit,
    onOpenWorkoutDetail: (Long) -> Unit,
    onOpenSessionSummary: (Long) -> Unit,
    onStartFreestyleWorkout: () -> Unit,
    onOpenPlanner: () -> Unit
) {
    val weekStart = remember(today, todayWeekday) { today.minusDays((todayWeekday - 1).toLong()) }
    val zoneId = remember { ZoneId.systemDefault() }

    AuraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            (0..6).forEach { offset ->
                val date = weekStart.plusDays(offset.toLong())
                val wd = offset + 1
                val done = (activityByDate[date] ?: 0) > 0
                val scheduled = scheduledDays.any { it.day.weekday == wd && !it.day.isRestDay }
                val isToday = date == today
                val isSelected = offset == selectedDayOffset

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectDay(offset) }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = weekdayShortName(wd),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected || isToday) AuraPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    done -> AuraPrimary
                                    scheduled -> AuraPrimary.copy(alpha = 0.22f)
                                    else -> AuraSurfaceContainerHighest
                                }
                            )
                            .then(
                                if (isSelected) Modifier.border(2.dp, AuraPrimary, CircleShape)
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${date.dayOfMonth}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected || isToday || done) FontWeight.Bold else FontWeight.Normal,
                            color = if (done) AuraBackground else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (isToday) AuraPrimary else Color.Transparent)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = AuraOutlineVariant.copy(alpha = 0.3f))
        Spacer(modifier = Modifier.height(10.dp))

        AnimatedContent(targetState = selectedDayOffset, label = "selected_day_preview") { offset ->
            val selectedDate = weekStart.plusDays(offset.toLong())
            val selectedWd = offset + 1
            val completedOnDay = completedSessions.firstOrNull { sw ->
                Instant.ofEpochMilli(sw.session.sessionDate).atZone(zoneId).toLocalDate() == selectedDate
            }
            val scheduledOnDay = scheduledDays.firstOrNull { it.day.weekday == selectedWd && !it.day.isRestDay }

            when {
                completedOnDay != null -> {
                    val sets = completedOnDay.exercises.sumOf { ex -> ex.sets.count { it.completed } }
                    val volKg = completedOnDay.exercises.sumOf { ex -> VolumeCalculator.totalVolume(ex.sets) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d"))} · Completed",
                                style = MaterialTheme.typography.labelSmall,
                                color = AuraSuccess
                            )
                            Text(
                                text = completedOnDay.session.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$sets sets · ${WeightFormatter.formatVolume(volKg, weightUnit)} · ${formatDuration(completedOnDay.session.durationSeconds)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onOpenSessionSummary(completedOnDay.session.sessionId) }) {
                            Text("Summary")
                        }
                    }
                }

                scheduledOnDay != null -> {
                    val muscles = scheduledOnDay.exercises.mapNotNull { it.exercise?.muscleGroup?.label }.distinct().take(3).joinToString(" · ")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d"))} · Scheduled",
                                style = MaterialTheme.typography.labelSmall,
                                color = AuraPrimary
                            )
                            Text(
                                text = scheduledOnDay.day.dayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${scheduledOnDay.exercises.size} exercises" + if (muscles.isNotBlank()) " · $muscles" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { onOpenWorkoutDetail(scheduledOnDay.day.routineDayId) }) {
                                Text("View")
                            }
                            Button(
                                onClick = { onStartRoutineDay(scheduledOnDay.day.routineDayId) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("Start", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d")),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("Rest & Recovery Day", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "No routine scheduled — recover or start a Freestyle lift.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = if (selectedDate == today) onStartFreestyleWorkout else onOpenPlanner) {
                            Text(if (selectedDate == today) "Freestyle" else "Plan")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyVolumeMiniChartCard(
    weeklyBuckets: List<com.aurafit.app.domain.analytics.WeeklyBucket>,
    weightUnit: String,
    onOpenProgress: () -> Unit
) {
    val thisWeekVol = weeklyBuckets.lastOrNull()?.totalVolumeKg ?: 0.0
    val prevWeekVol = weeklyBuckets.getOrNull(weeklyBuckets.lastIndex - 1)?.totalVolumeKg ?: 0.0
    val hasAnyVolume = weeklyBuckets.any { it.totalVolumeKg > 0.0 }

    val deltaText = when {
        !hasAnyVolume -> "Start lifting to build trend"
        prevWeekVol > 0.0 -> {
            val pct = (((thisWeekVol - prevWeekVol) / prevWeekVol) * 100.0).roundToInt()
            if (pct >= 0) "+$pct% vs last wk" else "$pct% vs last wk"
        }
        thisWeekVol > 0.0 -> "First active week!"
        else -> "0 volume this week"
    }
    val deltaColor = when {
        !hasAnyVolume -> MaterialTheme.colorScheme.onSurfaceVariant
        prevWeekVol > 0.0 && thisWeekVol < prevWeekVol -> AuraWarning
        else -> AuraPrimary
    }

    AuraCard(onClick = onOpenProgress) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("This Week's Volume", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = WeightFormatter.formatVolume(thisWeekVol, weightUnit),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            MuscleBadge(deltaText, accent = deltaColor)
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (hasAnyVolume) {
            AuraBarChart(
                bars = weeklyBuckets.map { it.weekLabel to it.totalVolumeKg.toFloat() },
                barColor = AuraTertiary,
                highlightLastBar = true
            )
        } else {
            Text(
                text = "Complete your first workout to unlock your 6-week volume trend chart.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
