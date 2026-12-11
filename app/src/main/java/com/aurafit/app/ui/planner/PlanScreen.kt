package com.aurafit.app.ui.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.aurafit.app.AppContainer
import com.aurafit.app.data.database.dao.RoutineDayWithExercises
import com.aurafit.app.data.database.dao.RoutineWithDays
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraFilterChip
import com.aurafit.app.ui.components.AuraProfileAvatar
import com.aurafit.app.ui.components.AuraSegmentedTabs
import com.aurafit.app.ui.components.EmptyStateView
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.components.SectionHeader
import com.aurafit.app.ui.components.weekdayShortName
import com.aurafit.app.ui.exercise.ExerciseLibraryScreen
import com.aurafit.app.ui.theme.AuraError
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraTertiary
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanScreen(
    container: AppContainer,
    onCreateRoutine: () -> Unit,
    onEditRoutine: (Long) -> Unit,
    onOpenWorkoutDetail: (Long) -> Unit,
    onStartRoutineDay: (Long) -> Unit,
    onOpenAiGenerator: () -> Unit,
    onOpenExerciseDetail: (String) -> Unit,
    onOpenProfile: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
    val routines by container.routineRepository.observeUserRoutines().collectAsState(initial = emptyList())
    val templates by container.routineRepository.observeTemplates().collectAsState(initial = emptyList())
    val scheduledDays by container.routineRepository.observeScheduledWeekDays().collectAsState(initial = emptyList())

    var selectedTab by remember { mutableIntStateOf(0) }
    var movingDay by remember { mutableStateOf<RoutineDayWithExercises?>(null) }
    var assignWeekdayTarget by remember { mutableStateOf<Int?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Plan", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onOpenAiGenerator) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "AI Generator", tint = AuraPrimary)
                }
                IconButton(onClick = onCreateRoutine) {
                    Icon(Icons.Default.Add, contentDescription = "New Routine", tint = AuraPrimary)
                }
                AuraProfileAvatar(displayName = settings.displayName, onClick = onOpenProfile, size = 36.dp)
            }
        }

        statusBanner?.let { msg ->
            AuraCard(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                containerColor = AuraPrimary.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = AuraPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = { statusBanner = null }) { Text("Dismiss") }
                }
            }
        }

        AuraSegmentedTabs(
            tabs = listOf("Weekly", "Routines", "Library", "Templates"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        when (selectedTab) {
            0 -> WeeklyPlannerTab(
                scheduledDays = scheduledDays,
                onOpenDetail = onOpenWorkoutDetail,
                onStartDay = onStartRoutineDay,
                onMoveDay = { movingDay = it },
                onUnassignDay = { day ->
                    scope.launch {
                        container.routineRepository.assignDayToWeekday(day.day.routineDayId, null, false)
                        statusBanner = "Removed ${day.day.dayName} from weekly schedule."
                    }
                },
                onAssignDayToWeekday = { wd -> assignWeekdayTarget = wd }
            )

            1 -> RoutinesListTab(
                routines = routines,
                onCreateRoutine = onCreateRoutine,
                onOpenAi = onOpenAiGenerator,
                onEdit = onEditRoutine,
                onDuplicate = { id ->
                    scope.launch {
                        container.routineRepository.duplicateRoutine(id)
                        statusBanner = "Routine duplicated."
                    }
                },
                onDelete = { id ->
                    scope.launch {
                        container.routineRepository.deleteRoutine(id)
                        statusBanner = "Routine deleted."
                    }
                },
                onOpenDetail = onOpenWorkoutDetail,
                onStartDay = onStartRoutineDay
            )

            2 -> ExerciseLibraryScreen(
                container = container,
                pickerMode = false,
                embedded = true,
                onBack = {},
                onSelectExercise = { ex -> onOpenExerciseDetail(ex.exerciseId) }
            )

            3 -> TemplatesListTab(
                templates = templates,
                onUseTemplate = { template ->
                    scope.launch {
                        val copyId = container.routineRepository.duplicateRoutine(template.routine.routineId, "")
                        statusBanner = "Added '${template.routine.name}' to My Routines & Weekly Planner."
                        if (copyId != null) selectedTab = 1
                    }
                }
            )
        }
    }

    movingDay?.let { targetDay ->
        AlertDialog(
            onDismissRequest = { movingDay = null },
            title = { Text("Move '${targetDay.day.dayName}'") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pick a new weekday:", style = MaterialTheme.typography.bodyMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        (1..7).forEach { wd ->
                            AuraFilterChip(
                                label = weekdayShortName(wd),
                                selected = targetDay.day.weekday == wd,
                                onClick = {
                                    scope.launch {
                                        container.routineRepository.assignDayToWeekday(targetDay.day.routineDayId, wd, false)
                                        statusBanner = "Moved ${targetDay.day.dayName} to ${weekdayShortName(wd)}."
                                        movingDay = null
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { movingDay = null }) { Text("Close") } }
        )
    }

    assignWeekdayTarget?.let { wd ->
        val allDays = routines.flatMap { r -> r.days.map { r.routine.name to it } }
        AlertDialog(
            onDismissRequest = { assignWeekdayTarget = null },
            title = { Text("Schedule for ${weekdayShortName(wd)}") },
            text = {
                if (allDays.isEmpty()) {
                    Text("Create a routine or copy a starter template first.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allDays) { (routineName, day) ->
                            AuraCard(onClick = {
                                scope.launch {
                                    container.routineRepository.assignDayToWeekday(day.day.routineDayId, wd, false)
                                    statusBanner = "Assigned '${day.day.dayName}' to ${weekdayShortName(wd)}."
                                    assignWeekdayTarget = null
                                }
                            }) {
                                Text(day.day.dayName, style = MaterialTheme.typography.titleSmall)
                                Text("$routineName · ${day.exercises.size} exercises", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { assignWeekdayTarget = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun WeeklyPlannerTab(
    scheduledDays: List<RoutineDayWithExercises>,
    onOpenDetail: (Long) -> Unit,
    onStartDay: (Long) -> Unit,
    onMoveDay: (RoutineDayWithExercises) -> Unit,
    onUnassignDay: (RoutineDayWithExercises) -> Unit,
    onAssignDayToWeekday: (Int) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items((1..7).toList()) { weekday ->
            val daysForWeekday = scheduledDays.filter { it.day.weekday == weekday && !it.day.isRestDay }
            AuraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = weekdayShortName(weekday),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (daysForWeekday.isNotEmpty()) AuraPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { onAssignDayToWeekday(weekday) }) {
                        Text(if (daysForWeekday.isEmpty()) "Assign" else "Add")
                    }
                }
                if (daysForWeekday.isEmpty()) {
                    Text("Rest Day", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    daysForWeekday.forEach { d ->
                        Spacer(modifier = Modifier.height(6.dp))
                        val muscles = d.exercises.mapNotNull { it.exercise?.muscleGroup?.label }.distinct().joinToString(" · ")
                        Text(d.day.dayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${d.exercises.size} exercises" + if (muscles.isNotBlank()) " · $muscles" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onStartDay(d.day.routineDayId) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Start")
                            }
                            OutlinedButton(onClick = { onOpenDetail(d.day.routineDayId) }) { Text("Details") }
                            TextButton(onClick = { onMoveDay(d) }) { Text("Move") }
                            TextButton(onClick = { onUnassignDay(d) }) { Text("Remove", color = AuraError) }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun RoutinesListTab(
    routines: List<RoutineWithDays>,
    onCreateRoutine: () -> Unit,
    onOpenAi: () -> Unit,
    onEdit: (Long) -> Unit,
    onDuplicate: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onOpenDetail: (Long) -> Unit,
    onStartDay: (Long) -> Unit
) {
    if (routines.isEmpty()) {
        EmptyStateView(
            title = "No custom routines yet",
            subtitle = "Build your own routine, generate one with AI / Offline Smart Engine, or copy a starter template.",
            actionLabel = "Generate Plan",
            onAction = onOpenAi
        )
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(routines, key = { it.routine.routineId }) { item ->
            AuraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MuscleBadge(item.routine.splitType.label)
                            if (item.routine.isAiGenerated) MuscleBadge("AI PLAN", accent = AuraTertiary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(item.routine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${item.days.size} training day(s) · ${item.routine.goal}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row {
                        IconButton(onClick = { onEdit(item.routine.routineId) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit")
                        }
                        IconButton(onClick = { onDuplicate(item.routine.routineId) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate")
                        }
                        IconButton(onClick = { onDelete(item.routine.routineId) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = AuraError)
                        }
                    }
                }
                if (item.days.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    item.days.sortedBy { it.day.rotationPosition }.forEach { day ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${weekdayShortName(day.day.weekday)} · ${day.day.dayName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "${day.exercises.size} exercises",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                TextButton(onClick = { onOpenDetail(day.day.routineDayId) }) { Text("View") }
                                TextButton(onClick = { onStartDay(day.day.routineDayId) }) { Text("Start", color = AuraPrimary) }
                            }
                        }
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = onCreateRoutine, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.size(6.dp))
                Text("Create New Routine")
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun TemplatesListTab(
    templates: List<RoutineWithDays>,
    onUseTemplate: (RoutineWithDays) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("Editable Starter Templates")
            Text(
                "Using a template copies it into My Routines so you can customize exercises, sets, reps, and schedule.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(templates, key = { it.routine.routineId }) { template ->
            AuraCard {
                MuscleBadge(template.routine.splitType.label, accent = AuraTertiary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(template.routine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(template.routine.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    template.days.sortedBy { it.day.rotationPosition }.joinToString(" · ") { "${it.day.dayName} (${it.exercises.size})" },
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(onClick = { onUseTemplate(template) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Use Editable Template")
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
