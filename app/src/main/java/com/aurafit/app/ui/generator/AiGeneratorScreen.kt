package com.aurafit.app.ui.generator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aurafit.app.AppContainer
import com.aurafit.app.ai.AiGenerateResult
import com.aurafit.app.ai.AiGenerationError
import com.aurafit.app.ai.AiGeneratorInput
import com.aurafit.app.ai.AiSource
import com.aurafit.app.ai.SmartSwapSuggestion
import com.aurafit.app.ai.UserTrainingContext
import com.aurafit.app.ai.ValidatedAiPlan
import com.aurafit.app.ai.WorkoutResponseParser
import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.database.entities.MuscleGroup
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraFilterChip
import com.aurafit.app.ui.components.AuraHeroCard
import com.aurafit.app.ui.components.ErrorStateCard
import com.aurafit.app.ui.components.LoadingStateView
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.components.weekdayShortName
import com.aurafit.app.ui.theme.AuraError
import com.aurafit.app.ui.theme.AuraOutlineVariant
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraSurfaceContainer
import com.aurafit.app.ui.theme.AuraTertiary
import com.aurafit.app.ui.theme.AuraWarning
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AiGeneratorScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onSavedToPlanner: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
    val isOnline by container.connectivityObserver.isOnline.collectAsState()

    var initializedFromProfile by remember { mutableStateOf(false) }
    var goal by remember { mutableStateOf("Muscle Building") }
    var experience by remember { mutableStateOf("Intermediate") }
    var location by remember { mutableStateOf("Gym") }
    var selectedEquipment by remember {
        mutableStateOf(
            setOf(
                EquipmentType.BARBELLS,
                EquipmentType.DUMBBELLS,
                EquipmentType.BODYWEIGHT,
                EquipmentType.CABLE_MACHINES,
                EquipmentType.MACHINES
            )
        )
    }
    var daysPerWeek by remember { mutableIntStateOf(3) }
    var durationMinutes by remember { mutableIntStateOf(45) }
    var focusMuscles by remember { mutableStateOf(setOf<MuscleGroup>()) }
    var preferences by remember { mutableStateOf("") }
    var restrictions by remember { mutableStateOf("") }
    var usePersonalHistory by remember { mutableStateOf(true) }
    var contextPreview by remember { mutableStateOf(UserTrainingContext()) }

    LaunchedEffect(settings) {
        if (!initializedFromProfile) {
            goal = settings.fitnessGoal
            experience = settings.experienceLevel
            location = settings.trainingLocation
            daysPerWeek = settings.preferredDaysPerWeek
            durationMinutes = settings.preferredDurationMinutes
            selectedEquipment = settings.availableEquipmentSet
            initializedFromProfile = true
        }
        contextPreview = container.aiRepository.buildUserTrainingContext()
    }

    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<AiGenerationError?>(null) }
    var reviewPlan by remember { mutableStateOf<ValidatedAiPlan?>(null) }

    // Smart Swap Sheet state inside Review
    var swapTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) } // (dayIdx, exIdx)
    var swapSuggestions by remember { mutableStateOf<List<SmartSwapSuggestion>>(emptyList()) }
    var loadingSwaps by remember { mutableStateOf(false) }

    fun buildInput() = AiGeneratorInput(
        fitnessGoal = goal,
        experienceLevel = experience,
        trainingLocation = location,
        equipment = selectedEquipment.toList().ifEmpty { listOf(EquipmentType.BODYWEIGHT) },
        daysPerWeek = daysPerWeek,
        sessionDurationMinutes = durationMinutes,
        targetMuscles = focusMuscles.toList(),
        preferences = preferences,
        restrictions = restrictions.trim(),
        usePersonalHistory = usePersonalHistory,
        context = contextPreview
    )

    fun triggerGenerate(preferOffline: Boolean = false) {
        isLoading = true
        error = null
        scope.launch {
            when (val res = container.aiRepository.generatePlanSmart(buildInput(), preferOffline = preferOffline)) {
                is AiGenerateResult.Success -> reviewPlan = res.plan
                is AiGenerateResult.Failure -> error = res.error
            }
            isLoading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text("AI Workout Generator", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    if (isOnline) "Online · Stratified Cloud AI + Seamless Offline Engine"
                    else "Offline · Local Smart Generator active (6,554 exercises)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOnline) MaterialTheme.colorScheme.onSurfaceVariant else AuraPrimary
                )
            }
        }

        if (isLoading) {
            LoadingStateView("Crafting your personalized plan across all muscle groups...")
            return
        }

        reviewPlan?.let { plan ->
            GeneratedPlanReview(
                plan = plan,
                isOnline = isOnline,
                onPlanChanged = { reviewPlan = it },
                onRetryCloud = { triggerGenerate(preferOffline = false) },
                onRegenerateDay = { dayIdx ->
                    scope.launch {
                        reviewPlan = container.aiRepository.regenerateSingleDay(buildInput(), dayIdx, plan)
                    }
                },
                onRequestSmartSwap = { dayIdx, exIdx ->
                    val ex = plan.days[dayIdx].exercises[exIdx]
                    swapTarget = dayIdx to exIdx
                    loadingSwaps = true
                    swapSuggestions = emptyList()
                    scope.launch {
                        swapSuggestions = container.aiRepository.suggestSmartSwaps(
                            currentExerciseId = ex.exerciseId,
                            availableEquipment = selectedEquipment.toList().ifEmpty { listOf(EquipmentType.BODYWEIGHT) },
                            reason = "Alternative exercise for ${plan.days[dayIdx].dayName}",
                            jointFriendly = false
                        )
                        loadingSwaps = false
                    }
                },
                onDiscard = { reviewPlan = null },
                onSave = {
                    scope.launch {
                        container.routineRepository.saveRoutine(
                            name = plan.routineName,
                            description = plan.explanation,
                            goal = goal,
                            splitType = plan.splitType,
                            isAiGenerated = true,
                            aiExplanation = plan.explanation,
                            days = plan.days
                        )
                        container.syncRepository.enqueueImmediateSync()
                        onSavedToPlanner()
                    }
                }
            )

            // AI Smart Swap ModalBottomSheet inside Review
            swapTarget?.let { (dIdx, eIdx) ->
                val currentEx = plan.days.getOrNull(dIdx)?.exercises?.getOrNull(eIdx)
                ModalBottomSheet(
                    onDismissRequest = { swapTarget = null },
                    containerColor = AuraSurfaceContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("AI Smart Swap", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (currentEx != null) {
                            Text(
                                "Replacing: ${currentEx.exerciseName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AuraPrimary
                            )
                        }
                        if (loadingSwaps) {
                            LoadingStateView("Finding equipment-matched alternatives...")
                        } else if (swapSuggestions.isEmpty()) {
                            Text("No close alternatives found for your current equipment.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            swapSuggestions.forEach { suggestion ->
                                AuraCard(onClick = {
                                    val day = plan.days[dIdx]
                                    val updatedExList = day.exercises.toMutableList().also { list ->
                                        list[eIdx] = list[eIdx].copy(
                                            exerciseId = suggestion.exercise.exerciseId,
                                            exerciseName = suggestion.exercise.name
                                        )
                                    }
                                    val updatedDays = plan.days.toMutableList().also { it[dIdx] = day.copy(exercises = updatedExList) }
                                    reviewPlan = plan.copy(
                                        days = updatedDays,
                                        estimatedMinutesPerDay = updatedDays.map { WorkoutResponseParser.estimateDayMinutes(it.exercises) }
                                    )
                                    swapTarget = null
                                }) {
                                    Text(suggestion.exercise.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MuscleBadge(suggestion.exercise.equipment.label, accent = AuraTertiary)
                                        MuscleBadge(suggestion.source.badgeLabel)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(suggestion.rationale, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
            return
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            error?.let { err ->
                item {
                    ErrorStateCard(
                        title = "Generator Notice",
                        message = err.message,
                        onRetry = { triggerGenerate(preferOffline = false) },
                        fallbackLabel = "Generate Offline Plan",
                        onFallback = { triggerGenerate(preferOffline = true) }
                    )
                }
            }

            // Personal Context & Readiness Toggle Card
            item {
                AuraCard(containerColor = AuraPrimary.copy(alpha = 0.08f), borderColor = AuraPrimary.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Personalize with My History & Readiness", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val summaryParts = buildList {
                                if (contextPreview.recentSessionCount > 0) add("${contextPreview.recentSessionCount} recent sessions")
                                if (contextPreview.readinessScore > 0) add("Readiness ${contextPreview.readinessScore}%")
                                if (contextPreview.soreMuscles.isNotEmpty()) add("Sore: ${contextPreview.soreMuscles.joinToString { it.label }}")
                                if (contextPreview.favoriteExerciseNames.isNotEmpty()) add("${contextPreview.favoriteExerciseNames.size} favorites")
                                if (contextPreview.isTeenMode) add("Teen Safety Mode")
                            }
                            Text(
                                text = if (summaryParts.isEmpty()) "Uses your safety profile, favorites, and future training logs automatically."
                                else "Active: ${summaryParts.joinToString(" · ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = usePersonalHistory, onCheckedChange = { usePersonalHistory = it })
                    }
                }
            }

            item {
                AuraCard {
                    Text("Fitness Goal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Muscle Building", "Strength", "Endurance", "General Fitness").forEach { g ->
                            AuraFilterChip(label = g, selected = goal == g, onClick = { goal = g })
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Experience Level", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Beginner", "Intermediate", "Advanced").forEach { lvl ->
                            AuraFilterChip(label = lvl, selected = experience == lvl, onClick = { experience = lvl })
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Training Location", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Gym", "Home").forEach { loc ->
                            AuraFilterChip(label = loc, selected = location == loc, onClick = { location = loc })
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Training Days per Week", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(2, 3, 4, 5, 6).forEach { d ->
                            AuraFilterChip(label = "${d}d/wk", selected = daysPerWeek == d, onClick = { daysPerWeek = d })
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Session Duration", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(30, 45, 60, 75).forEach { m ->
                            AuraFilterChip(label = "$m min", selected = durationMinutes == m, onClick = { durationMinutes = m })
                        }
                    }
                }
            }

            item {
                AuraCard {
                    Text("Available Equipment", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        EquipmentType.entries.forEach { eq ->
                            val on = selectedEquipment.contains(eq)
                            AuraFilterChip(
                                label = eq.label,
                                selected = on,
                                onClick = { selectedEquipment = if (on) selectedEquipment - eq else selectedEquipment + eq }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Optional Muscle Focus", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        MuscleGroup.entries.forEach { mg ->
                            val on = focusMuscles.contains(mg)
                            AuraFilterChip(
                                label = mg.label,
                                selected = on,
                                onClick = { focusMuscles = if (on) focusMuscles - mg else focusMuscles + mg }
                            )
                        }
                    }
                }
            }

            item {
                AuraCard {
                    Text("Custom Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = preferences,
                        onValueChange = { preferences = it },
                        label = { Text("Preferences (optional)") },
                        placeholder = { Text("e.g. Prefer dumbbell movements, compound focus") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = restrictions,
                        onValueChange = { restrictions = it },
                        label = { Text("Limitations / Exercises to Avoid (optional)") },
                        placeholder = { Text("e.g. Avoid heavy overhead pressing, barbell squat") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        Surface(color = AuraSurfaceContainer) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = AuraOutlineVariant.copy(alpha = 0.4f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isOnline) {
                        OutlinedButton(
                            onClick = { triggerGenerate(preferOffline = true) },
                            modifier = Modifier.height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Offline", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Button(
                        onClick = { triggerGenerate(preferOffline = false) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (isOnline) "Generate Personalized Plan" else "Generate Offline Smart Plan",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeneratedPlanReview(
    plan: ValidatedAiPlan,
    isOnline: Boolean,
    onPlanChanged: (ValidatedAiPlan) -> Unit,
    onRetryCloud: () -> Unit,
    onRegenerateDay: (Int) -> Unit,
    onRequestSmartSwap: (dayIdx: Int, exIdx: Int) -> Unit,
    onDiscard: () -> Unit,
    onSave: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AuraHeroCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MuscleBadge(
                            text = plan.source.badgeLabel,
                            accent = if (plan.source == AiSource.GEMINI_CLOUD) AuraPrimary else AuraTertiary
                        )
                        if (plan.source == AiSource.OFFLINE_SMART && isOnline) {
                            TextButton(onClick = onRetryCloud) {
                                Text("Retry Cloud AI", color = AuraPrimary)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = plan.routineName,
                        onValueChange = { onPlanChanged(plan.copy(routineName = it)) },
                        label = { Text("Routine Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(plan.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    if (plan.weeklyMuscleSets.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Weekly Muscle Volume", style = MaterialTheme.typography.labelMedium, color = AuraPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            plan.weeklyMuscleSets.entries.sortedByDescending { it.value }.forEach { (mg, sets) ->
                                MuscleBadge("${mg.label}: $sets sets", accent = AuraTertiary)
                            }
                        }
                    }
                }
            }

            if (plan.warnings.isNotEmpty()) {
                item {
                    AuraCard(containerColor = AuraWarning.copy(alpha = 0.12f), borderColor = AuraWarning.copy(alpha = 0.45f)) {
                        Text("AI Guardrails & Notes", style = MaterialTheme.typography.titleSmall, color = AuraWarning)
                        plan.warnings.forEach { w -> Text("• $w", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }

            itemsIndexed(plan.days) { dayIdx, day ->
                val estMins = plan.estimatedMinutesPerDay.getOrNull(dayIdx) ?: WorkoutResponseParser.estimateDayMinutes(day.exercises)
                AuraCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${weekdayShortName(day.weekday)} · ${day.dayName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = AuraPrimary
                            )
                            Text(
                                "${day.exercises.size} exercises · ~$estMins min",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onRegenerateDay(dayIdx) }) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Regenerate")
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    day.exercises.forEachIndexed { exIdx, ex ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ex.exerciseName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    "${ex.targetSets} sets × ${ex.minReps}–${ex.maxReps} reps · ${ex.restSeconds}s rest",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    modifier = Modifier.size(32.dp),
                                    onClick = {
                                        val nextSets = (ex.targetSets - 1).coerceAtLeast(1)
                                        val updatedEx = day.exercises.toMutableList().also { it[exIdx] = ex.copy(targetSets = nextSets) }
                                        val updatedDays = plan.days.toMutableList().also { it[dayIdx] = day.copy(exercises = updatedEx) }
                                        onPlanChanged(plan.copy(days = updatedDays, estimatedMinutesPerDay = updatedDays.map { WorkoutResponseParser.estimateDayMinutes(it.exercises) }))
                                    }
                                ) { Icon(Icons.Default.Remove, contentDescription = "Fewer Sets", modifier = Modifier.size(16.dp)) }

                                IconButton(
                                    modifier = Modifier.size(32.dp),
                                    onClick = {
                                        val nextSets = (ex.targetSets + 1).coerceAtMost(8)
                                        val updatedEx = day.exercises.toMutableList().also { it[exIdx] = ex.copy(targetSets = nextSets) }
                                        val updatedDays = plan.days.toMutableList().also { it[dayIdx] = day.copy(exercises = updatedEx) }
                                        onPlanChanged(plan.copy(days = updatedDays, estimatedMinutesPerDay = updatedDays.map { WorkoutResponseParser.estimateDayMinutes(it.exercises) }))
                                    }
                                ) { Icon(Icons.Default.Add, contentDescription = "More Sets", modifier = Modifier.size(16.dp)) }

                                IconButton(
                                    modifier = Modifier.size(34.dp),
                                    onClick = { onRequestSmartSwap(dayIdx, exIdx) }
                                ) { Icon(Icons.Default.SwapHoriz, contentDescription = "AI Smart Swap", tint = AuraPrimary, modifier = Modifier.size(18.dp)) }

                                IconButton(
                                    modifier = Modifier.size(34.dp),
                                    onClick = {
                                        val updatedExercises = day.exercises.toMutableList().apply { removeAt(exIdx) }
                                        val updatedDays = plan.days.toMutableList().also { it[dayIdx] = day.copy(exercises = updatedExercises) }
                                        onPlanChanged(plan.copy(days = updatedDays, estimatedMinutesPerDay = updatedDays.map { WorkoutResponseParser.estimateDayMinutes(it.exercises) }))
                                    }
                                ) { Icon(Icons.Default.Delete, contentDescription = "Remove", tint = AuraError, modifier = Modifier.size(18.dp)) }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(8.dp)) }
        }

        Surface(color = AuraSurfaceContainer) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                OutlinedButton(
                    onClick = onDiscard,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Discard") }
                Button(
                    enabled = plan.routineName.isNotBlank() && plan.days.any { it.exercises.isNotEmpty() },
                    onClick = onSave,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Save Routine", fontWeight = FontWeight.Bold) }
            }
        }
    }
}
