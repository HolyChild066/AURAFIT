package com.aurafit.app.ui.workout

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.aurafit.app.data.database.entities.SplitType
import com.aurafit.app.data.repository.RoutineDayDraft
import com.aurafit.app.data.repository.RoutineExerciseDraft
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.weekdayShortName
import com.aurafit.app.ui.exercise.ExerciseLibraryScreen
import com.aurafit.app.ui.theme.AuraError
import com.aurafit.app.ui.theme.AuraPrimary
import kotlinx.coroutines.launch

@Composable
fun RoutineBuilderScreen(
    container: AppContainer,
    routineId: Long?,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("Muscle Building") }
    var splitType by remember { mutableStateOf(SplitType.CUSTOM) }
    var days by remember {
        mutableStateOf(
            listOf(RoutineDayDraft(dayName = "Day 1", weekday = 1, exercises = emptyList()))
        )
    }
    var selectedDayIndex by remember { mutableIntStateOf(0) }
    var pickingForReplaceIndex by remember { mutableStateOf<Int?>(null) }
    var showExercisePicker by remember { mutableStateOf(false) }

    LaunchedEffect(routineId) {
        if (routineId != null && routineId > 0L) {
            container.routineRepository.getRoutine(routineId)?.let { loaded ->
                name = loaded.routine.name
                description = loaded.routine.description
                goal = loaded.routine.goal
                splitType = loaded.routine.splitType
                val loadedDays = loaded.days.sortedBy { it.day.rotationPosition }.map { d ->
                    RoutineDayDraft(
                        dayName = d.day.dayName,
                        weekday = d.day.weekday,
                        isRestDay = d.day.isRestDay,
                        exercises = d.exercises.sortedBy { it.routineExercise.orderIndex }.map { re ->
                            RoutineExerciseDraft(
                                exerciseId = re.routineExercise.exerciseId,
                                exerciseName = re.exercise?.name ?: re.routineExercise.exerciseId,
                                targetSets = re.routineExercise.targetSets,
                                minReps = re.routineExercise.minReps,
                                maxReps = re.routineExercise.maxReps,
                                targetWeight = re.routineExercise.targetWeight,
                                restSeconds = re.routineExercise.restSeconds,
                                notes = re.routineExercise.notes,
                                incrementWeightKg = re.routineExercise.incrementWeightKg
                            )
                        }
                    )
                }
                if (loadedDays.isNotEmpty()) days = loadedDays
            }
        }
    }

    if (showExercisePicker) {
        ExerciseLibraryScreen(
            container = container,
            pickerMode = true,
            onBack = {
                showExercisePicker = false
                pickingForReplaceIndex = null
            },
            onSelectExercise = { ex ->
                val day = days[selectedDayIndex]
                val draft = RoutineExerciseDraft(
                    exerciseId = ex.exerciseId,
                    exerciseName = ex.name,
                    targetSets = ex.recommendedSets,
                    minReps = ex.recommendedMinReps,
                    maxReps = ex.recommendedMaxReps,
                    restSeconds = ex.recommendedRestSeconds
                )
                val updatedExercises = day.exercises.toMutableList()
                val replaceIdx = pickingForReplaceIndex
                if (replaceIdx != null && replaceIdx in updatedExercises.indices) {
                    updatedExercises[replaceIdx] = draft
                } else {
                    updatedExercises.add(draft)
                }
                days = days.toMutableList().also { it[selectedDayIndex] = day.copy(exercises = updatedExercises) }
                showExercisePicker = false
                pickingForReplaceIndex = null
            }
        )
        return
    }

    val currentDay = days.getOrElse(selectedDayIndex) { days.first() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = if (routineId != null && routineId > 0L) "Edit Routine" else "New Routine",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Button(
                enabled = name.isNotBlank() && days.any { it.exercises.isNotEmpty() },
                onClick = {
                    scope.launch {
                        container.routineRepository.saveRoutine(
                            existingRoutineId = routineId,
                            name = name,
                            description = description,
                            goal = goal,
                            splitType = splitType,
                            days = days
                        )
                        onSaved()
                    }
                }
            ) {
                Text("Save")
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Muscle Building", "Strength", "Endurance", "General Fitness").forEach { g ->
                        FilterChip(selected = goal == g, onClick = { goal = g }, label = { Text(g) })
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SplitType.entries.forEach { st ->
                        FilterChip(selected = splitType == st, onClick = { splitType = st }, label = { Text(st.label) })
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    days.forEachIndexed { idx, d ->
                        FilterChip(
                            selected = idx == selectedDayIndex,
                            onClick = { selectedDayIndex = idx },
                            label = { Text("${d.dayName} (${weekdayShortName(d.weekday)})") }
                        )
                    }
                    TextButton(onClick = {
                        val nextIdx = days.size + 1
                        days = days + RoutineDayDraft(dayName = "Day $nextIdx", weekday = ((nextIdx - 1) % 7) + 1)
                        selectedDayIndex = days.lastIndex
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Add Day")
                    }
                }
            }

            item {
                AuraCard {
                    OutlinedTextField(
                        value = currentDay.dayName,
                        onValueChange = { newTitle ->
                            days = days.toMutableList().also { it[selectedDayIndex] = currentDay.copy(dayName = newTitle) }
                        },
                        label = { Text("Workout Day Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Assigned Weekday:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..7).forEach { wd ->
                            FilterChip(
                                selected = currentDay.weekday == wd,
                                onClick = {
                                    days = days.toMutableList().also { it[selectedDayIndex] = currentDay.copy(weekday = wd) }
                                },
                                label = { Text(weekdayShortName(wd)) }
                            )
                        }
                    }
                }
            }

            itemsIndexed(currentDay.exercises) { idx, ex ->
                AuraCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}. ${ex.exerciseName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Row {
                            IconButton(enabled = idx > 0, onClick = {
                                val list = currentDay.exercises.toMutableList()
                                val item = list.removeAt(idx)
                                list.add(idx - 1, item)
                                days = days.toMutableList().also { it[selectedDayIndex] = currentDay.copy(exercises = list) }
                            }) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(18.dp)) }
                            IconButton(enabled = idx < currentDay.exercises.lastIndex, onClick = {
                                val list = currentDay.exercises.toMutableList()
                                val item = list.removeAt(idx)
                                list.add(idx + 1, item)
                                days = days.toMutableList().also { it[selectedDayIndex] = currentDay.copy(exercises = list) }
                            }) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(18.dp)) }
                            IconButton(onClick = {
                                pickingForReplaceIndex = idx
                                showExercisePicker = true
                            }) { Icon(Icons.Default.SwapHoriz, contentDescription = "Replace", modifier = Modifier.size(18.dp), tint = AuraPrimary) }
                            IconButton(onClick = {
                                val list = currentDay.exercises.toMutableList().apply { removeAt(idx) }
                                days = days.toMutableList().also { it[selectedDayIndex] = currentDay.copy(exercises = list) }
                            }) { Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(18.dp), tint = AuraError) }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = ex.targetSets.toString(),
                            onValueChange = { v ->
                                val n = v.toIntOrNull() ?: return@OutlinedTextField
                                val list = currentDay.exercises.toMutableList().also { it[idx] = ex.copy(targetSets = n.coerceIn(1, 10)) }
                                days = days.toMutableList().also { it[selectedDayIndex] = currentDay.copy(exercises = list) }
                            },
                            label = { Text("Sets") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ex.minReps.toString(),
                            onValueChange = { v ->
                                val n = v.toIntOrNull() ?: return@OutlinedTextField
                                val list = currentDay.exercises.toMutableList().also { it[idx] = ex.copy(minReps = n.coerceIn(1, 50)) }
                                days = days.toMutableList().also { it[selectedDayIndex] = currentDay.copy(exercises = list) }
                            },
                            label = { Text("Min") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ex.maxReps.toString(),
                            onValueChange = { v ->
                                val n = v.toIntOrNull() ?: return@OutlinedTextField
                                val list = currentDay.exercises.toMutableList().also { it[idx] = ex.copy(maxReps = n.coerceIn(1, 50)) }
                                days = days.toMutableList().also { it[selectedDayIndex] = currentDay.copy(exercises = list) }
                            },
                            label = { Text("Max") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ex.restSeconds.toString(),
                            onValueChange = { v ->
                                val n = v.toIntOrNull() ?: return@OutlinedTextField
                                val list = currentDay.exercises.toMutableList().also { it[idx] = ex.copy(restSeconds = n.coerceIn(15, 600)) }
                                days = days.toMutableList().also { it[selectedDayIndex] = currentDay.copy(exercises = list) }
                            },
                            label = { Text("Rest(s)") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        pickingForReplaceIndex = null
                        showExercisePicker = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Add Exercise from Library")
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
