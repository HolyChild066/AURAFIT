package com.aurafit.app.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aurafit.app.AppContainer
import com.aurafit.app.ai.PostWorkoutAdaptation
import com.aurafit.app.ai.SmartSwapSuggestion
import com.aurafit.app.data.database.dao.SessionExerciseWithSets
import com.aurafit.app.data.database.entities.ExerciseEntity
import com.aurafit.app.data.database.entities.ExerciseType
import com.aurafit.app.data.database.entities.LoggedSetEntity
import com.aurafit.app.data.database.entities.SetType
import com.aurafit.app.data.database.entities.WorkoutFeedback
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.data.repository.CompletedWorkoutSummary
import com.aurafit.app.data.repository.PreviousPerformanceInfo
import com.aurafit.app.domain.progression.ProgressionRecommendation
import com.aurafit.app.domain.unit.WeightFormatter
import com.aurafit.app.service.WorkoutForegroundService
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraFilterChip
import com.aurafit.app.ui.components.AuraProfileAvatar
import com.aurafit.app.ui.components.CircularProgressRing
import com.aurafit.app.ui.components.EmptyStateView
import com.aurafit.app.ui.components.ExerciseLoopingClipPlayer
import com.aurafit.app.ui.components.ExerciseStillThumbnail
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.components.StatTile
import com.aurafit.app.ui.components.formatDuration
import com.aurafit.app.ui.exercise.ExerciseLibraryScreen
import com.aurafit.app.ui.theme.AuraError
import com.aurafit.app.ui.theme.AuraOutlineVariant
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraSurfaceContainer
import com.aurafit.app.ui.theme.AuraSurfaceContainerHigh
import com.aurafit.app.ui.theme.AuraSurfaceContainerHighest
import com.aurafit.app.ui.theme.AuraTertiary
import com.aurafit.app.ui.theme.AuraWarning
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

@Composable
fun TrainTabScreen(
    container: AppContainer,
    onWorkoutCompleted: (Long) -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val activeSession by container.sessionRepository.observeActiveSession().collectAsState(initial = null)
    val routines by container.routineRepository.observeUserRoutines().collectAsState(initial = emptyList())
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())

    if (activeSession != null) {
        ActiveWorkoutScreen(
            container = container,
            settings = settings,
            onWorkoutCompleted = onWorkoutCompleted
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Train", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                AuraProfileAvatar(displayName = settings.displayName, onClick = onOpenProfile, size = 36.dp)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Start a guided workout from one of your routines or launch an open quick session.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            AuraCard(containerColor = AuraSurfaceContainerHigh) {
                Text("Quick Workout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Start an empty session and add exercises from the 6,554-exercise Catalogue library as you go.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { scope.launch { container.sessionRepository.startQuickSession() } },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Start Quick Session")
                }
            }
        }
        if (routines.isEmpty()) {
            item {
                EmptyStateView(
                    title = "No saved routines yet",
                    subtitle = "Head to Plan to copy a template or generate an AI/Offline workout.",
                    actionLabel = "Go to Plan",
                    onAction = onOpenPlanner
                )
            }
        } else {
            items(routines, key = { it.routine.routineId }) { routine ->
                AuraCard {
                    Text(routine.routine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    routine.days.sortedBy { it.day.rotationPosition }.forEach { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(d.day.dayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("${d.exercises.size} exercises", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(onClick = {
                                scope.launch {
                                    container.sessionRepository.startSessionFromRoutineDay(d.day.routineDayId, settings.defaultRestSeconds)
                                }
                            }) {
                                Text("Start")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ActiveWorkoutScreen(
    container: AppContainer,
    settings: AppSettings,
    onWorkoutCompleted: (Long) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val activeSession by container.sessionRepository.observeActiveSession().collectAsState(initial = null)
    val restState by WorkoutForegroundService.restState.collectAsState()

    var selectedExerciseIndex by remember { mutableIntStateOf(0) }
    var isPaused by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var showInstructions by remember { mutableStateOf(false) }
    var showAddExercisePicker by remember { mutableStateOf(false) }
    var swappingExercise by remember { mutableStateOf<SessionExerciseWithSets?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var showRestAndLoadSheet by remember { mutableStateOf(false) }
    var showJointFriendlySwapSheet by remember { mutableStateOf(false) }
    var jointFriendlySwaps by remember { mutableStateOf<List<SmartSwapSuggestion>>(emptyList()) }
    var loadingJointSwaps by remember { mutableStateOf(false) }
    var plateCalcWeightDisplay by remember { mutableStateOf<Double?>(null) }
    var prevPerf by remember { mutableStateOf<PreviousPerformanceInfo?>(null) }
    var exerciseDetail by remember { mutableStateOf<ExerciseEntity?>(null) }

    val session = activeSession ?: return
    val orderedExercises = remember(session) { session.exercises.sortedBy { it.exercise.orderIndex } }
    if (selectedExerciseIndex >= orderedExercises.size && orderedExercises.isNotEmpty()) {
        selectedExerciseIndex = orderedExercises.lastIndex
    }
    val currentExercise = orderedExercises.getOrNull(selectedExerciseIndex)

    LaunchedEffect(session.session.sessionId, isPaused) {
        while (!isPaused) {
            elapsedSeconds = ((System.currentTimeMillis() - session.session.startedAt) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    LaunchedEffect(currentExercise?.exercise?.actualExerciseId) {
        val exId = currentExercise?.exercise?.actualExerciseId ?: return@LaunchedEffect
        prevPerf = container.sessionRepository.getPreviousPerformance(exId)
        exerciseDetail = container.exerciseRepository.getExercise(exId)
    }

    if (showAddExercisePicker || swappingExercise != null) {
        ExerciseLibraryScreen(
            container = container,
            pickerMode = true,
            onBack = {
                showAddExercisePicker = false
                swappingExercise = null
            },
            onSelectExercise = { chosen ->
                scope.launch {
                    val swapTarget = swappingExercise
                    if (swapTarget != null) {
                        container.sessionRepository.swapSessionExercise(swapTarget.exercise, chosen.exerciseId, chosen.name)
                    } else {
                        container.sessionRepository.addExerciseToSession(
                            sessionId = session.session.sessionId,
                            exerciseId = chosen.exerciseId,
                            exerciseName = chosen.name,
                            orderIndex = orderedExercises.size
                        )
                        selectedExerciseIndex = orderedExercises.size
                    }
                    showAddExercisePicker = false
                    swappingExercise = null
                }
            }
        )
        return
    }

    val totalSets = orderedExercises.sumOf { it.sets.size }.coerceAtLeast(1)
    val completedSets = orderedExercises.sumOf { ex -> ex.sets.count { it.completed } }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(session.session.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${formatDuration(elapsedSeconds)} · $completedSets/$totalSets sets",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuraPrimary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { isPaused = !isPaused }) {
                    Icon(if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, contentDescription = "Pause")
                }
                Button(onClick = {
                    scope.launch {
                        WorkoutForegroundService.sendAction(context, WorkoutForegroundService.ACTION_SKIP)
                        container.sessionRepository.completeSession(session.session.sessionId)
                        container.syncRepository.enqueueImmediateSync()
                        onWorkoutCompleted(session.session.sessionId)
                    }
                }) {
                    Text("Finish")
                }
            }
        }

        LinearProgressIndicator(
            progress = { completedSets.toFloat() / totalSets.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            color = AuraPrimary
        )

        // Foreground-backed Rest Timer card (tap to open Circular Rest Timer & Load Sheet)
        if (restState.isActive) {
            Spacer(modifier = Modifier.height(8.dp))
            AuraCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                containerColor = AuraPrimary.copy(alpha = 0.14f),
                borderColor = AuraPrimary.copy(alpha = 0.55f),
                onClick = { showRestAndLoadSheet = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Timer, contentDescription = null, tint = AuraPrimary)
                        Column {
                            Text("Rest Timer (Lock-Screen Active)", style = MaterialTheme.typography.labelSmall, color = AuraPrimary)
                            Text(
                                formatDuration(restState.remainingSeconds.toLong()),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = {
                            WorkoutForegroundService.sendAction(context, WorkoutForegroundService.ACTION_ADJUST, -15)
                        }) { Text("-15s") }
                        TextButton(onClick = {
                            WorkoutForegroundService.sendAction(context, WorkoutForegroundService.ACTION_ADJUST, 15)
                        }) { Text("+15s") }
                        IconButton(onClick = {
                            val act = if (restState.isPaused) WorkoutForegroundService.ACTION_RESUME else WorkoutForegroundService.ACTION_PAUSE
                            WorkoutForegroundService.sendAction(context, act)
                        }) {
                            Icon(if (restState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, contentDescription = "Pause Timer")
                        }
                        IconButton(onClick = {
                            WorkoutForegroundService.sendAction(context, WorkoutForegroundService.ACTION_SKIP)
                        }) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Skip Rest")
                        }
                    }
                }
            }
        }

        // Exercise selector strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            orderedExercises.forEachIndexed { idx, ex ->
                val allDone = ex.sets.isNotEmpty() && ex.sets.all { it.completed }
                AuraFilterChip(
                    selected = idx == selectedExerciseIndex,
                    onClick = { selectedExerciseIndex = idx },
                    label = "${idx + 1}. ${ex.exercise.exerciseName.take(18)}" + if (allDone) " ✓" else ""
                )
            }
            TextButton(onClick = { showAddExercisePicker = true }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Add")
            }
        }

        if (currentExercise == null) {
            EmptyStateView(
                title = "No exercises in this session",
                subtitle = "Add your first exercise from the Catalogue library.",
                actionLabel = "Add Exercise",
                onAction = { showAddExercisePicker = true }
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    AuraCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExerciseStillThumbnail(
                                    exerciseId = currentExercise.exercise.actualExerciseId,
                                    size = 52.dp,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.clickable { showInstructions = !showInstructions }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        currentExercise.exercise.exerciseName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Target: ${currentExercise.exercise.targetSets} × ${currentExercise.exercise.minReps}–${currentExercise.exercise.maxReps} reps · ${currentExercise.exercise.restSeconds}s rest",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = {
                                    val topKg = currentExercise.sets.firstOrNull()?.weightKg ?: 60.0
                                    plateCalcWeightDisplay = WeightFormatter.toDisplay(topKg, settings.weightUnit)
                                }) {
                                    Icon(Icons.Default.Calculate, contentDescription = "Plate Calculator", tint = AuraTertiary)
                                }
                                IconButton(onClick = { swappingExercise = currentExercise }) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = "Swap Exercise", tint = AuraPrimary)
                                }
                            }
                        }

                        // Previous performance badge (unit-aware)
                        prevPerf?.takeIf { it.sets.isNotEmpty() }?.let { prev ->
                            Spacer(modifier = Modifier.height(8.dp))
                            val best = prev.sets.first()
                            val daysAgo = prev.performedAtMillis?.let {
                                TimeUnit.MILLISECONDS.toDays((System.currentTimeMillis() - it).coerceAtLeast(0L))
                            }
                            val agoText = when (daysAgo) {
                                null -> ""
                                0L -> " · Today"
                                1L -> " · 1d ago"
                                else -> " · ${daysAgo}d ago"
                            }
                            val formattedWeight = WeightFormatter.format(best.weightKg ?: 0.0, settings.weightUnit)
                            MuscleBadge(
                                text = "Previous: $formattedWeight × ${best.reps}$agoText",
                                accent = AuraTertiary
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(onClick = { showInstructions = !showInstructions }) {
                            Text(if (showInstructions) "Hide Form & Instructions" else "Show Form & Instructions")
                        }
                        if (showInstructions) {
                            ExerciseLoopingClipPlayer(
                                exerciseId = currentExercise.exercise.actualExerciseId,
                                height = 190.dp
                            )
                            if (exerciseDetail?.instructions?.isNotEmpty() == true) {
                                Spacer(modifier = Modifier.height(8.dp))
                                exerciseDetail!!.instructions.forEachIndexed { idx, step ->
                                    Text("${idx + 1}. $step", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                                }
                            }
                        }
                    }
                }

                items(currentExercise.sets.sortedBy { it.setNumber }, key = { it.loggedSetId }) { set ->
                    SetLoggingRow(
                        set = set,
                        unit = settings.weightUnit,
                        exerciseType = exerciseDetail?.exerciseType ?: ExerciseType.STRENGTH,
                        onUpdate = { updated ->
                            scope.launch {
                                container.sessionRepository.updateLoggedSet(updated)
                                if (updated.completed && !set.completed) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (settings.restTimerEnabled && settings.autoStartRestTimer) {
                                        WorkoutForegroundService.startRest(
                                            context = context,
                                            seconds = currentExercise.exercise.restSeconds,
                                            exerciseName = currentExercise.exercise.exerciseName
                                        )
                                    }
                                }
                            }
                        }
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val last = currentExercise.sets.maxByOrNull { it.setNumber }
                                    container.sessionRepository.addSetToExercise(
                                        sessionExerciseId = currentExercise.exercise.sessionExerciseId,
                                        nextSetNumber = (last?.setNumber ?: 0) + 1,
                                        templateWeight = last?.weightKg ?: 20.0,
                                        templateReps = last?.reps ?: currentExercise.exercise.minReps,
                                        restSeconds = currentExercise.exercise.restSeconds
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Add Set")
                        }
                        OutlinedButton(
                            onClick = { showRestAndLoadSheet = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Timer & Load")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { showSafetyDialog = true }) {
                            Icon(Icons.Default.HealthAndSafety, contentDescription = null, tint = AuraWarning, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Something Hurts", color = AuraWarning)
                        }
                        TextButton(onClick = { showDiscardConfirm = true }) {
                            Text("Discard Session", color = AuraError)
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    // Stitch Adjust Load & Circular Rest Timer ModalBottomSheet
    if (showRestAndLoadSheet && currentExercise != null) {
        val nextSet = currentExercise.sets.sortedBy { it.setNumber }.firstOrNull { !it.completed }
            ?: currentExercise.sets.lastOrNull()
        val stepDisplay = WeightFormatter.defaultStepDisplay(settings.weightUnit)
        val currentDispWeight = nextSet?.weightKg?.let { WeightFormatter.toDisplay(it, settings.weightUnit) } ?: 20.0
        val plates = WeightFormatter.calculatePlatesPerSide(currentDispWeight, settings.weightUnit)

        ModalBottomSheet(
            onDismissRequest = { showRestAndLoadSheet = false },
            containerColor = AuraSurfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Rest Timer & Quick Load", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

                val progress = if (restState.isActive && restState.totalSeconds > 0) {
                    restState.remainingSeconds.toFloat() / restState.totalSeconds.toFloat()
                } else 1f
                CircularProgressRing(
                    progress = progress,
                    centerTitle = if (restState.isActive) formatDuration(restState.remainingSeconds.toLong()) else formatDuration(currentExercise.exercise.restSeconds.toLong()),
                    centerSubtitle = if (restState.isActive) (if (restState.isPaused) "Paused" else "Resting") else "Ready",
                    size = 132.dp,
                    strokeWidth = 10.dp,
                    accentColor = AuraPrimary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        if (restState.isActive) WorkoutForegroundService.sendAction(context, WorkoutForegroundService.ACTION_ADJUST, -15)
                    }, enabled = restState.isActive) { Text("-15s") }

                    Button(onClick = {
                        if (!restState.isActive) {
                            WorkoutForegroundService.startRest(context, currentExercise.exercise.restSeconds, currentExercise.exercise.exerciseName)
                        } else if (restState.isPaused) {
                            WorkoutForegroundService.sendAction(context, WorkoutForegroundService.ACTION_RESUME)
                        } else {
                            WorkoutForegroundService.sendAction(context, WorkoutForegroundService.ACTION_PAUSE)
                        }
                    }) {
                        Text(
                            when {
                                !restState.isActive -> "Start Rest"
                                restState.isPaused -> "Resume"
                                else -> "Pause"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(onClick = {
                        if (restState.isActive) WorkoutForegroundService.sendAction(context, WorkoutForegroundService.ACTION_ADJUST, 15)
                    }, enabled = restState.isActive) { Text("+15s") }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60, 90, 120, 180).forEach { preset ->
                        AuraFilterChip(
                            label = "${preset}s",
                            selected = restState.totalSeconds == preset && restState.isActive,
                            onClick = {
                                WorkoutForegroundService.startRest(context, preset, currentExercise.exercise.exerciseName)
                            }
                        )
                    }
                    if (restState.isActive) {
                        AuraFilterChip(
                            label = "Skip",
                            selected = false,
                            onClick = { WorkoutForegroundService.sendAction(context, WorkoutForegroundService.ACTION_SKIP) }
                        )
                    }
                }

                HorizontalDivider(color = AuraOutlineVariant.copy(alpha = 0.4f))

                if (nextSet != null) {
                    Text("Adjust Load — Set #${nextSet.setNumber}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = {
                            val updatedDisp = (currentDispWeight - stepDisplay).coerceAtLeast(0.0)
                            val newKg = WeightFormatter.toCanonicalKg(updatedDisp, settings.weightUnit)
                            scope.launch { container.sessionRepository.updateLoggedSet(nextSet.copy(weightKg = newKg)) }
                        }) { Text("-${stepDisplay} ${settings.weightUnit}") }

                        Text(
                            text = WeightFormatter.format(nextSet.weightKg ?: 0.0, settings.weightUnit),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = AuraPrimary
                        )

                        Button(onClick = {
                            val updatedDisp = currentDispWeight + stepDisplay
                            val newKg = WeightFormatter.toCanonicalKg(updatedDisp, settings.weightUnit)
                            scope.launch { container.sessionRepository.updateLoggedSet(nextSet.copy(weightKg = newKg)) }
                        }) { Text("+${stepDisplay} ${settings.weightUnit}") }
                    }
                    if (plates.isNotEmpty()) {
                        Text(
                            text = "Plates/side: ${plates.joinToString(" + ") { p -> if (p % 1.0 == 0.0) "${p.toInt()}" else "$p" }} ${settings.weightUnit}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AuraTertiary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Plate Calculator Dialog
    plateCalcWeightDisplay?.let { displayWeight ->
        val plates = WeightFormatter.calculatePlatesPerSide(displayWeight, settings.weightUnit)
        val barWeight = if (settings.weightUnit == "lb") "45 lb" else "20 kg"
        AlertDialog(
            onDismissRequest = { plateCalcWeightDisplay = null },
            title = { Text("Barbell Plate Calculator") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Target: ${"%.1f".format(displayWeight)} ${settings.weightUnit} (Standard $barWeight bar)",
                        style = MaterialTheme.typography.titleSmall,
                        color = AuraPrimary
                    )
                    if (plates.isEmpty()) {
                        Text("Empty bar or lighter than standard barbell.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Load per side:", style = MaterialTheme.typography.labelMedium)
                        Text(
                            plates.joinToString(" + ") { p ->
                                if (p % 1.0 == 0.0) "${p.toInt()} ${settings.weightUnit}" else "$p ${settings.weightUnit}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { plateCalcWeightDisplay = null }) { Text("Close") } }
        )
    }

    if (showSafetyDialog) {
        AlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            title = { Text("Safety Intervention", color = AuraWarning) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Stop the movement immediately if you feel sharp, pinching, or joint pain. AuraFit cannot diagnose injuries — consult a healthcare professional if pain persists.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text("Choose how to proceed safely:", style = MaterialTheme.typography.labelMedium)
                }
            },
            confirmButton = {
                Button(onClick = {
                    showSafetyDialog = false
                    isPaused = true
                    val target = currentExercise
                    if (target != null) {
                        showJointFriendlySwapSheet = true
                        loadingJointSwaps = true
                        jointFriendlySwaps = emptyList()
                        scope.launch {
                            jointFriendlySwaps = container.aiRepository.suggestSmartSwaps(
                                currentExerciseId = target.exercise.actualExerciseId,
                                availableEquipment = settings.availableEquipmentSet.toList(),
                                reason = "User reported discomfort during ${target.exercise.exerciseName}",
                                jointFriendly = true
                            )
                            loadingJointSwaps = false
                        }
                    }
                }) { Text("AI Joint-Friendly Swap") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        showSafetyDialog = false
                        isPaused = true
                    }) { Text("Pause") }
                    TextButton(onClick = {
                        showSafetyDialog = false
                        scope.launch {
                            WorkoutForegroundService.sendAction(context, WorkoutForegroundService.ACTION_SKIP)
                            container.sessionRepository.completeSession(session.session.sessionId, notes = "Ended early due to discomfort")
                            onWorkoutCompleted(session.session.sessionId)
                        }
                    }) { Text("End Workout", color = AuraError) }
                }
            }
        )
    }

    if (showJointFriendlySwapSheet && currentExercise != null) {
        ModalBottomSheet(
            onDismissRequest = { showJointFriendlySwapSheet = false },
            containerColor = AuraSurfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("AI Joint-Friendly Swaps", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Lower-stress alternatives for ${currentExercise.exercise.exerciseName}. Stop immediately if discomfort persists.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (loadingJointSwaps) {
                    com.aurafit.app.ui.components.LoadingStateView("Finding joint-friendly alternatives...")
                } else {
                    jointFriendlySwaps.forEach { s ->
                        AuraCard(onClick = {
                            scope.launch {
                                container.sessionRepository.swapSessionExercise(
                                    currentExercise.exercise,
                                    s.exercise.exerciseId,
                                    s.exercise.name
                                )
                                showJointFriendlySwapSheet = false
                            }
                        }) {
                            Text(s.exercise.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MuscleBadge(s.exercise.equipment.label, accent = AuraTertiary)
                                MuscleBadge(s.source.badgeLabel)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(s.rationale, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            showJointFriendlySwapSheet = false
                            swappingExercise = currentExercise
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Browse All 6,554 Exercises Instead") }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("Discard workout?") },
            text = { Text("Logged sets in this session will be deleted.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AuraError),
                    onClick = {
                        scope.launch {
                            WorkoutForegroundService.sendAction(context, WorkoutForegroundService.ACTION_SKIP)
                            container.sessionRepository.discardActiveSession(session.session.sessionId)
                            showDiscardConfirm = false
                        }
                    }
                ) { Text("Discard") }
            },
            dismissButton = { TextButton(onClick = { showDiscardConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SetLoggingRow(
    set: LoggedSetEntity,
    unit: String,
    exerciseType: ExerciseType = ExerciseType.STRENGTH,
    onUpdate: (LoggedSetEntity) -> Unit
) {
    val displayWeight = set.weightKg?.let { WeightFormatter.formatValue(it, unit) } ?: ""
    var weightText by remember(set.loggedSetId, unit) { mutableStateOf(displayWeight) }
    var repsText by remember(set.loggedSetId, set.reps) { mutableStateOf(set.reps.toString()) }
    var leftRepsText by remember(set.loggedSetId, set.leftReps) { mutableStateOf((set.leftReps ?: set.reps).toString()) }
    var rightRepsText by remember(set.loggedSetId, set.rightReps) { mutableStateOf((set.rightReps ?: set.reps).toString()) }
    var durationText by remember(set.loggedSetId, set.durationSeconds) { mutableStateOf((set.durationSeconds ?: 45).toString()) }
    var isHoldingTimer by remember(set.loggedSetId) { mutableStateOf(false) }
    var elapsedHoldSec by remember(set.loggedSetId) { mutableIntStateOf(set.durationSeconds ?: 0) }
    var showAddedBodyweightLoad by remember(set.loggedSetId) { mutableStateOf((set.weightKg ?: 0.0) > 0.0) }

    LaunchedEffect(isHoldingTimer) {
        if (isHoldingTimer) {
            while (isHoldingTimer) {
                delay(1000L)
                elapsedHoldSec += 1
                durationText = elapsedHoldSec.toString()
            }
        }
    }

    val badgeLabel = when (set.setType) {
        SetType.WARMUP -> "W"
        SetType.DROP -> "D"
        SetType.REST_PAUSE -> "RP"
        SetType.WORKING -> "#${set.setNumber}"
    }
    val badgeColor = when (set.setType) {
        SetType.WARMUP -> AuraWarning
        SetType.DROP -> AuraTertiary
        else -> if (set.completed) AuraPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (set.completed) AuraPrimary.copy(alpha = 0.14f) else AuraSurfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Tap set badge to cycle Working -> Warm-up -> Drop
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(AuraSurfaceContainerHighest)
                .clickable {
                    val nextType = when (set.setType) {
                        SetType.WORKING -> SetType.WARMUP
                        SetType.WARMUP -> SetType.DROP
                        else -> SetType.WORKING
                    }
                    onUpdate(set.copy(setType = nextType))
                }
                .padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = badgeLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = badgeColor
            )
        }

        when (exerciseType) {
            ExerciseType.TIMED, ExerciseType.CARDIO -> {
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { txt ->
                        val clean = txt.filter(Char::isDigit)
                        durationText = clean
                        clean.toIntOrNull()?.let { sec ->
                            elapsedHoldSec = sec
                            onUpdate(set.copy(durationSeconds = sec.coerceIn(0, 7200)))
                        }
                    },
                    label = { Text("Sec") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        if (isHoldingTimer) {
                            isHoldingTimer = false
                            onUpdate(set.copy(durationSeconds = elapsedHoldSec))
                        } else {
                            if (elapsedHoldSec >= (durationText.toIntOrNull() ?: 45)) elapsedHoldSec = 0
                            isHoldingTimer = true
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        if (isHoldingTimer) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Hold Timer",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(formatDuration(elapsedHoldSec.toLong()))
                }
            }

            ExerciseType.UNILATERAL -> {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { txt ->
                        weightText = txt
                        txt.toDoubleOrNull()?.let { disp ->
                            onUpdate(set.copy(weightKg = WeightFormatter.toCanonicalKg(disp, unit)))
                        }
                    },
                    label = { Text(unit) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = leftRepsText,
                    onValueChange = { txt ->
                        val clean = txt.filter(Char::isDigit)
                        leftRepsText = clean
                        val l = clean.toIntOrNull() ?: 0
                        val r = rightRepsText.toIntOrNull() ?: l
                        onUpdate(set.copy(leftReps = l, rightReps = r, reps = ((l + r) / 2).coerceAtLeast(1)))
                    },
                    label = { Text("L") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.75f)
                )
                OutlinedTextField(
                    value = rightRepsText,
                    onValueChange = { txt ->
                        val clean = txt.filter(Char::isDigit)
                        rightRepsText = clean
                        val r = clean.toIntOrNull() ?: 0
                        val l = leftRepsText.toIntOrNull() ?: r
                        onUpdate(set.copy(leftReps = l, rightReps = r, reps = ((l + r) / 2).coerceAtLeast(1)))
                    },
                    label = { Text("R") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.75f)
                )
            }

            ExerciseType.BODYWEIGHT -> {
                if (showAddedBodyweightLoad) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { txt ->
                            weightText = txt
                            txt.toDoubleOrNull()?.let { disp ->
                                onUpdate(set.copy(weightKg = WeightFormatter.toCanonicalKg(disp, unit)))
                            }
                        },
                        label = { Text("+$unit") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.9f)
                    )
                } else {
                    TextButton(
                        onClick = { showAddedBodyweightLoad = true },
                        modifier = Modifier.weight(0.9f)
                    ) {
                        Text("BW (+$unit)", style = MaterialTheme.typography.labelSmall, color = AuraTertiary)
                    }
                }
                OutlinedTextField(
                    value = repsText,
                    onValueChange = { txt ->
                        repsText = txt.filter(Char::isDigit)
                        repsText.toIntOrNull()?.let { r -> onUpdate(set.copy(reps = r.coerceIn(0, 200))) }
                    },
                    label = { Text("Reps") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1.1f)
                )
            }

            else -> {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { txt ->
                        weightText = txt
                        txt.toDoubleOrNull()?.let { disp ->
                            val canonicalKg = WeightFormatter.toCanonicalKg(disp, unit)
                            onUpdate(set.copy(weightKg = canonicalKg))
                        }
                    },
                    label = { Text(unit) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = repsText,
                    onValueChange = { txt ->
                        repsText = txt.filter(Char::isDigit)
                        repsText.toIntOrNull()?.let { r -> onUpdate(set.copy(reps = r.coerceIn(0, 200))) }
                    },
                    label = { Text("Reps") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Button(
            onClick = {
                isHoldingTimer = false
                val finalSet = if (exerciseType == ExerciseType.TIMED || exerciseType == ExerciseType.CARDIO) {
                    set.copy(durationSeconds = durationText.toIntOrNull() ?: elapsedHoldSec, completed = !set.completed)
                } else {
                    set.copy(completed = !set.completed)
                }
                onUpdate(finalSet)
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (set.completed) AuraPrimary else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (set.completed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
            ),
            modifier = Modifier.size(48.dp),
            contentPadding = PaddingValues(0.dp)
        ) {
            Icon(Icons.Default.Check, contentDescription = "Complete Set")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutSummaryScreen(
    container: AppContainer,
    sessionId: Long,
    onDone: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
    var summary by remember { mutableStateOf<CompletedWorkoutSummary?>(null) }
    var feedback by remember { mutableStateOf<WorkoutFeedback?>(null) }
    var notes by remember { mutableStateOf("") }
    var appliedIds by remember { mutableStateOf(setOf<String>()) }
    var aiAdaptation by remember { mutableStateOf<PostWorkoutAdaptation?>(null) }

    LaunchedEffect(sessionId, settings.weightUnit) {
        val loaded = container.sessionRepository.getSummary(sessionId, settings.weightUnit)
        summary = loaded
        feedback = loaded?.session?.session?.feedback
        notes = loaded?.session?.session?.notes.orEmpty()
        if (loaded != null) {
            aiAdaptation = container.aiRepository.adaptPostWorkout(loaded, feedback, settings.weightUnit)
        }
    }

    LaunchedEffect(feedback, summary) {
        val loaded = summary ?: return@LaunchedEffect
        aiAdaptation = container.aiRepository.adaptPostWorkout(loaded, feedback, settings.weightUnit)
    }

    val s = summary ?: return

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AuraPrimary, modifier = Modifier.size(32.dp))
                Column {
                    Text("Workout Complete!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(s.session.session.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatTile("Duration", formatDuration(s.session.session.durationSeconds), modifier = Modifier.weight(1f))
                StatTile("Sets", "${s.completedSets}", modifier = Modifier.weight(1f), accent = AuraTertiary)
                StatTile("Volume", WeightFormatter.formatVolume(s.totalVolumeKg, settings.weightUnit), modifier = Modifier.weight(1f))
            }
        }

        if (s.newRecords.isNotEmpty()) {
            item {
                AuraCard(containerColor = AuraWarning.copy(alpha = 0.14f), borderColor = AuraWarning.copy(alpha = 0.5f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = AuraWarning)
                        Text("New Personal Records (${s.newRecords.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AuraWarning)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    s.newRecords.forEach { pr ->
                        val valLabel = if (pr.recordType.name.contains("WEIGHT") || pr.recordType.name.contains("1RM")) {
                            WeightFormatter.format(pr.value, settings.weightUnit)
                        } else {
                            pr.value.toString()
                        }
                        Text("• ${pr.exerciseName}: ${pr.recordType.label} — $valLabel", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (s.recommendations.isNotEmpty()) {
            item {
                Text("Double Progression Recommendations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(s.recommendations) { item ->
                val rec = item.recommendation
                val isApplied = appliedIds.contains(item.exerciseId)
                AuraCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = AuraPrimary)
                        Text(item.exerciseName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(rec.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (rec is ProgressionRecommendation.IncreaseWeight && s.session.session.routineId != null) {
                        val nextLabel = WeightFormatter.format(rec.toKg, settings.weightUnit)
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            enabled = !isApplied,
                            onClick = {
                                scope.launch {
                                    container.routineRepository.applyProgressionWeight(
                                        routineId = s.session.session.routineId,
                                        exerciseId = item.exerciseId,
                                        newWeightKg = rec.toKg
                                    )
                                    appliedIds = appliedIds + item.exerciseId
                                }
                            }
                        ) {
                            Text(if (isApplied) "Applied ($nextLabel)" else "Apply $nextLabel to Routine")
                        }
                    }
                }
            }
        }

        aiAdaptation?.let { adapt ->
            item {
                AuraCard(containerColor = AuraPrimary.copy(alpha = 0.1f), borderColor = AuraPrimary.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("AI Post-Workout Adaptation", style = MaterialTheme.typography.labelLarge, color = AuraPrimary, fontWeight = FontWeight.Bold)
                        MuscleBadge(adapt.source.badgeLabel, accent = AuraTertiary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(adapt.headline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(adapt.rationale, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    adapt.actions.forEach { act ->
                        Text("• ${act.title}: ${act.detail}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }
        }

        item {
            AuraCard {
                Text("How did this session feel?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WorkoutFeedback.entries.forEach { fb ->
                        AuraFilterChip(
                            selected = feedback == fb,
                            onClick = { feedback = fb },
                            label = fb.label
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Session Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }
        }

        item {
            Button(
                onClick = {
                    scope.launch {
                        container.sessionRepository.updateSessionFeedbackAndNotes(sessionId, feedback, notes)
                        container.syncRepository.enqueueImmediateSync()
                        onDone()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save & Return Home", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
