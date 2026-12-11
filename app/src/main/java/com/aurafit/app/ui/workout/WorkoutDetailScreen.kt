package com.aurafit.app.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aurafit.app.AppContainer
import com.aurafit.app.data.database.dao.RoutineDayWithExercises
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.EmptyStateView
import com.aurafit.app.ui.components.ExerciseStillThumbnail
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.components.weekdayShortName
import com.aurafit.app.ui.theme.AuraOutlineVariant
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraSurfaceContainer
import com.aurafit.app.ui.theme.AuraTertiary

@Composable
fun WorkoutDetailScreen(
    container: AppContainer,
    routineDayId: Long,
    onBack: () -> Unit,
    onEditRoutine: (Long) -> Unit,
    onOpenExerciseDetail: (String) -> Unit,
    onStartWorkout: (Long) -> Unit
) {
    var dayData by remember { mutableStateOf<RoutineDayWithExercises?>(null) }
    var routineName by remember { mutableStateOf("") }

    LaunchedEffect(routineDayId) {
        val loaded = container.routineRepository.getRoutineDay(routineDayId)
        dayData = loaded
        if (loaded != null) {
            routineName = container.routineRepository.getRoutine(loaded.day.routineId)?.routine?.name.orEmpty()
        }
    }

    val d = dayData
    if (d == null) {
        EmptyStateView(title = "Workout not found", subtitle = "This workout day may have been removed.")
        return
    }

    val ordered = remember(d) { d.exercises.sortedBy { it.routineExercise.orderIndex } }
    val totalSets = ordered.sumOf { it.routineExercise.targetSets }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(d.day.dayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "$routineName · ${weekdayShortName(d.day.weekday)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = { onEditRoutine(d.day.routineId) }) {
                Icon(Icons.Default.Edit, contentDescription = "Edit Routine", tint = AuraPrimary)
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                AuraCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MuscleBadge("${ordered.size} Exercises")
                        MuscleBadge("$totalSets Total Sets", accent = AuraTertiary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Tap any exercise to view step-by-step instructions and alternatives.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            itemsIndexed(ordered, key = { _, it -> it.routineExercise.routineExerciseId }) { idx, item ->
                val re = item.routineExercise
                val ex = item.exercise
                AuraCard(onClick = { onOpenExerciseDetail(re.exerciseId) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExerciseStillThumbnail(exerciseId = re.exerciseId, size = 48.dp, cornerRadius = 10.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. ${ex?.name ?: re.exerciseId}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ex?.let {
                                    MuscleBadge(it.muscleGroup.label)
                                    MuscleBadge(it.equipment.label, accent = AuraTertiary)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${re.targetSets} sets × ${re.minReps}–${re.maxReps} reps · ${re.restSeconds}s rest" +
                                    (re.targetWeight?.let { " · Target $it kg" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (re.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(re.notes, style = MaterialTheme.typography.bodySmall, color = AuraPrimary)
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }

        Surface(color = AuraSurfaceContainer) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = AuraOutlineVariant.copy(alpha = 0.4f))
                Button(
                    onClick = { onStartWorkout(routineDayId) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Start Guided Workout", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
