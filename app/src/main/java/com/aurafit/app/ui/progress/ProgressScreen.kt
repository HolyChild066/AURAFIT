package com.aurafit.app.ui.progress

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aurafit.app.AppContainer
import com.aurafit.app.ai.WeeklyCoachingInsights
import com.aurafit.app.data.database.dao.SessionWithExercises
import com.aurafit.app.data.database.entities.BodyWeightRecordEntity
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.domain.analytics.OneRepMax
import com.aurafit.app.domain.analytics.StatsCalculator
import com.aurafit.app.domain.unit.WeightFormatter
import com.aurafit.app.ui.components.AuraBarChart
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraFilterChip
import com.aurafit.app.ui.components.AuraLineChart
import com.aurafit.app.ui.components.AuraProfileAvatar
import com.aurafit.app.ui.components.AuraSegmentedTabs
import com.aurafit.app.ui.components.ConsistencyHeatmap
import com.aurafit.app.ui.components.EmptyStateView
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.components.SectionHeader
import com.aurafit.app.ui.components.StatTile
import com.aurafit.app.ui.components.formatDuration
import com.aurafit.app.ui.theme.AuraError
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraTertiary
import com.aurafit.app.ui.theme.AuraWarning
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ProgressScreen(
    container: AppContainer,
    onOpenProfile: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
    val completedSessions by container.sessionRepository.observeCompletedSessions().collectAsState(initial = emptyList())
    val records by container.sessionRepository.observeAllPersonalRecords().collectAsState(initial = emptyList())
    val loggedExercises by container.sessionRepository.observeLoggedExerciseNames().collectAsState(initial = emptyList())
    val bodyWeights by container.sessionRepository.observeBodyWeightRecords().collectAsState(initial = emptyList())

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedExerciseId by remember { mutableStateOf<String?>(null) }
    var editingSession by remember { mutableStateOf<SessionWithExercises?>(null) }
    var showLogBodyWeight by remember { mutableStateOf(false) }
    var showManualLogDialog by remember { mutableStateOf(false) }
    var weeklyInsights by remember { mutableStateOf<WeeklyCoachingInsights?>(null) }

    androidx.compose.runtime.LaunchedEffect(completedSessions.size, settings.weightUnit) {
        weeklyInsights = container.aiRepository.generateWeeklyCoachingInsights(settings.weightUnit)
    }

    val activeExerciseId = selectedExerciseId ?: loggedExercises.firstOrNull()?.exerciseId
    val exerciseHistory by remember(activeExerciseId) {
        if (activeExerciseId != null) container.sessionRepository.observeExerciseHistory(activeExerciseId)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    val stats = remember(completedSessions) { StatsCalculator.compute(completedSessions) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d") }
    val unit = settings.weightUnit

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Progress",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            AuraProfileAvatar(displayName = settings.displayName, onClick = onOpenProfile, size = 36.dp)
        }

        AuraSegmentedTabs(
            tabs = listOf("Stats", "History", "PRs", "Body"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        StatTile("Workouts", "${stats.totalWorkouts}", modifier = Modifier.weight(1f))
                        StatTile("Sets", "${stats.totalSetsCompleted}", modifier = Modifier.weight(1f), accent = AuraTertiary)
                        StatTile("Avg Min", "${stats.averageDurationMinutes}m", modifier = Modifier.weight(1f))
                    }
                }

                weeklyInsights?.let { insights ->
                    item {
                        AuraCard(containerColor = AuraPrimary.copy(alpha = 0.09f), borderColor = AuraPrimary.copy(alpha = 0.4f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("AI Weekly Coach", style = MaterialTheme.typography.labelLarge, color = AuraPrimary, fontWeight = FontWeight.Bold)
                                MuscleBadge(insights.source.badgeLabel, accent = AuraTertiary)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(insights.headline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(insights.consistencySummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (insights.undertrainedMuscles.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                MuscleBadge(
                                    "Needs volume: ${insights.undertrainedMuscles.take(3).joinToString { it.label }}",
                                    accent = AuraWarning
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            insights.tips.forEach { tip ->
                                Text("• $tip", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }
                }

                item {
                    AuraCard {
                        SectionHeader("Consistency Heatmap")
                        Spacer(modifier = Modifier.height(10.dp))
                        ConsistencyHeatmap(activityByDate = stats.activityByDate)
                    }
                }

                item {
                    AuraCard {
                        SectionHeader("Weekly Workout Frequency")
                        Spacer(modifier = Modifier.height(10.dp))
                        AuraBarChart(bars = stats.weeklyBuckets.map { it.weekLabel to it.workoutCount.toFloat() })
                    }
                }

                item {
                    AuraCard {
                        SectionHeader("Exercise Weight Progression ($unit)")
                        if (loggedExercises.isEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Complete a workout to track per-exercise progression and estimated 1RM.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                loggedExercises.forEach { ex ->
                                    AuraFilterChip(
                                        selected = activeExerciseId == ex.exerciseId,
                                        onClick = { selectedExerciseId = ex.exerciseId },
                                        label = ex.exerciseName.take(22)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val points = exerciseHistory.map { pt ->
                                val label = Instant.ofEpochMilli(pt.sessionDate).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)
                                label to WeightFormatter.toDisplay(pt.maxWeightKg, unit).toFloat()
                            }
                            AuraLineChart(points = points)

                            exerciseHistory.lastOrNull()?.let { latest ->
                                val est1Rm = OneRepMax.estimateEpley(latest.maxWeightKg, latest.maxReps)
                                if (est1Rm != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    MuscleBadge("Est. 1RM (Epley): ${WeightFormatter.format(est1Rm, unit)} (estimate)", accent = AuraTertiary)
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }

            1 -> HistoryTab(
                sessions = completedSessions,
                unit = unit,
                onLogManualWorkout = { showManualLogDialog = true },
                onEditSession = { editingSession = it },
                onDeleteSession = { id ->
                    scope.launch { container.sessionRepository.deleteCompletedSessionAndRecalculate(id) }
                }
            )

            2 -> {
                if (records.isEmpty()) {
                    EmptyStateView(
                        title = "No personal records yet",
                        subtitle = "Log completed workouts to automatically detect weight, rep, and estimated 1RM records."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(records, key = { it.recordId }) { pr ->
                            val dt = Instant.ofEpochMilli(pr.achievedAt).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)
                            val valLabel = if (pr.recordType.name.contains("WEIGHT") || pr.recordType.name.contains("1RM")) {
                                WeightFormatter.format(pr.value, unit)
                            } else {
                                pr.value.toString()
                            }
                            AuraCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pr.exerciseName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${pr.recordType.label} · $dt", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    MuscleBadge(valLabel, accent = AuraWarning)
                                }
                            }
                        }
                    }
                }
            }

            3 -> BodyWeightTab(
                records = bodyWeights,
                unit = unit,
                onAdd = { showLogBodyWeight = true },
                onDelete = { id -> scope.launch { container.sessionRepository.deleteBodyWeight(id) } }
            )
        }
    }

    // Historical Session Edit Dialog (automatically recalculates PRs/charts on save)
    editingSession?.let { sw ->
        var title by remember(sw.session.sessionId) { mutableStateOf(sw.session.title) }
        var notes by remember(sw.session.sessionId) { mutableStateOf(sw.session.notes) }
        val firstExercise = sw.exercises.firstOrNull()
        val topSet = firstExercise?.sets?.firstOrNull()
        var topWeightText by remember(sw.session.sessionId) {
            mutableStateOf(topSet?.weightKg?.let { WeightFormatter.formatValue(it, unit) } ?: "")
        }
        var topRepsText by remember(sw.session.sessionId) { mutableStateOf(topSet?.reps?.toString() ?: "") }

        AlertDialog(
            onDismissRequest = { editingSession = null },
            title = { Text("Edit Past Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Workout Title") }, singleLine = true)
                    if (firstExercise != null && topSet != null) {
                        Text("Top Set (${firstExercise.exercise.exerciseName}):", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = topWeightText,
                                onValueChange = { topWeightText = it },
                                label = { Text(unit) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = topRepsText,
                                onValueChange = { topRepsText = it.filter(Char::isDigit) },
                                label = { Text("Reps") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, minLines = 2)
                    Text(
                        "Saving recalculates all Personal Records, charts, and heatmap stats automatically.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        container.sessionRepository.updateHistoricalSessionTitleAndNotes(sw.session.sessionId, title, notes)
                        if (topSet != null) {
                            val newKg = topWeightText.toDoubleOrNull()?.let { WeightFormatter.toCanonicalKg(it, unit) } ?: topSet.weightKg
                            val newReps = topRepsText.toIntOrNull() ?: topSet.reps
                            container.sessionRepository.updateHistoricalSetAndRecalculate(
                                topSet.copy(weightKg = newKg, reps = newReps)
                            )
                        }
                        editingSession = null
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingSession = null }) { Text("Cancel") } }
        )
    }

    if (showManualLogDialog) {
        val quickLifts = listOf(
            "0025" to "Barbell Bench Press",
            "0043" to "Barbell Full Squat",
            "0032" to "Barbell Deadlift",
            "0027" to "Barbell Bent Over Row",
            "1162" to "Barbell Standing Military Press",
            "0652" to "Pull-up"
        )
        var title by remember { mutableStateOf("Manual Strength Session") }
        var daysAgo by remember { mutableIntStateOf(1) }
        var durationMinText by remember { mutableStateOf("45") }
        var selectedLift by remember { mutableStateOf(quickLifts.first()) }
        var setsText by remember { mutableStateOf("3") }
        var weightText by remember { mutableStateOf(WeightFormatter.formatValue(60.0, unit)) }
        var repsText by remember { mutableStateOf("10") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showManualLogDialog = false },
            title = { Text("Log Past Workout Manually") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Workout Title") }, singleLine = true)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0 to "Today", 1 to "Yesterday", 2 to "2d ago", 3 to "3d ago", 7 to "1w ago").forEach { (d, lbl) ->
                            AuraFilterChip(label = lbl, selected = daysAgo == d, onClick = { daysAgo = d })
                        }
                    }
                    Text("Primary Exercise:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickLifts.forEach { lift ->
                            AuraFilterChip(
                                label = lift.second.take(20),
                                selected = selectedLift.first == lift.first,
                                onClick = { selectedLift = lift }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = setsText,
                            onValueChange = { setsText = it.filter(Char::isDigit) },
                            label = { Text("Sets") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = { Text(unit) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = repsText,
                            onValueChange = { repsText = it.filter(Char::isDigit) },
                            label = { Text("Reps") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = durationMinText,
                        onValueChange = { durationMinText = it.filter(Char::isDigit) },
                        label = { Text("Duration (minutes)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        val kg = weightText.toDoubleOrNull()?.let { WeightFormatter.toCanonicalKg(it, unit) }
                        container.sessionRepository.logManualCompletedSession(
                            title = title,
                            daysAgo = daysAgo,
                            durationMinutes = durationMinText.toIntOrNull() ?: 45,
                            exerciseId = selectedLift.first,
                            exerciseName = selectedLift.second,
                            setsCount = setsText.toIntOrNull() ?: 3,
                            weightKg = kg,
                            reps = repsText.toIntOrNull() ?: 10,
                            notes = notes
                        )
                        showManualLogDialog = false
                    }
                }) { Text("Save Session") }
            },
            dismissButton = { TextButton(onClick = { showManualLogDialog = false }) { Text("Cancel") } }
        )
    }

    if (showLogBodyWeight) {
        var weightText by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLogBodyWeight = false },
            title = { Text("Log Bodyweight ($unit)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("Weight ($unit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = weightText.toDoubleOrNull() != null,
                    onClick = {
                        val disp = weightText.toDoubleOrNull() ?: return@Button
                        val kg = WeightFormatter.toCanonicalKg(disp, unit)
                        scope.launch {
                            container.sessionRepository.addBodyWeight(kg, note)
                            showLogBodyWeight = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showLogBodyWeight = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun HistoryTab(
    sessions: List<SessionWithExercises>,
    unit: String,
    onLogManualWorkout: () -> Unit,
    onEditSession: (SessionWithExercises) -> Unit,
    onDeleteSession: (Long) -> Unit
) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d") }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(onClick = onLogManualWorkout, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text("Log Past Workout Manually")
            }
        }
        if (sessions.isEmpty()) {
            item {
                EmptyStateView(
                    title = "No workout history yet",
                    subtitle = "Completed workouts are saved locally and appear here. You can also log a past workout manually above."
                )
            }
        }
        items(sessions, key = { it.session.sessionId }) { sw ->
            val dt = Instant.ofEpochMilli(sw.session.sessionDate).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)
            val totalSets = sw.exercises.sumOf { ex -> ex.sets.count { it.completed } }
            val volumeKg = sw.exercises.sumOf { ex -> ex.sets.filter { it.completed }.sumOf { (it.weightKg ?: 0.0) * it.reps } }
            AuraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sw.session.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(dt, style = MaterialTheme.typography.labelSmall, color = AuraPrimary)
                    }
                    Row {
                        IconButton(onClick = { onEditSession(sw) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Session")
                        }
                        IconButton(onClick = { onDeleteSession(sw.session.sessionId) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Session", tint = AuraError)
                        }
                    }
                }
                Text(
                    "${formatDuration(sw.session.durationSeconds)} · ${sw.exercises.size} exercises · $totalSets sets · ${WeightFormatter.formatVolume(volumeKg, unit)} vol",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                sw.exercises.sortedBy { it.exercise.orderIndex }.forEach { ex ->
                    val best = ex.sets.filter { it.completed }.maxByOrNull { it.weightKg ?: 0.0 }
                    if (best != null) {
                        Text(
                            "• ${ex.exercise.exerciseName}: ${ex.sets.count { it.completed }} sets (top ${WeightFormatter.format(best.weightKg ?: 0.0, unit)} × ${best.reps})",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BodyWeightTab(
    records: List<BodyWeightRecordEntity>,
    unit: String,
    onAdd: () -> Unit,
    onDelete: (Long) -> Unit
) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d") }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text("Log Bodyweight ($unit)")
            }
        }
        if (records.isEmpty()) {
            item {
                EmptyStateView(
                    title = "No bodyweight entries yet",
                    subtitle = "Log your bodyweight periodically to track long-term trends offline."
                )
            }
        } else {
            item {
                AuraCard {
                    SectionHeader("Bodyweight Trend ($unit)")
                    Spacer(modifier = Modifier.height(8.dp))
                    val pts = records.reversed().map { r ->
                        val dt = Instant.ofEpochMilli(r.recordedAt).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)
                        dt to WeightFormatter.toDisplay(r.weightKg, unit).toFloat()
                    }
                    AuraLineChart(points = pts, lineColor = AuraTertiary)
                }
            }
            items(records, key = { it.recordId }) { r ->
                val dt = Instant.ofEpochMilli(r.recordedAt).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)
                AuraCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(WeightFormatter.format(r.weightKg, unit), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AuraPrimary)
                            Text(dt + if (r.note.isNotBlank()) " · ${r.note}" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDelete(r.recordId) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = AuraError)
                        }
                    }
                }
            }
        }
    }
}
