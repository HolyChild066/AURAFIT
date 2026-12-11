package com.aurafit.app.ui.exercise

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.database.entities.ExerciseEntity
import com.aurafit.app.data.database.entities.ExerciseType
import com.aurafit.app.data.database.entities.MuscleGroup
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.domain.analytics.OneRepMax
import com.aurafit.app.domain.unit.WeightFormatter
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraFilterChip
import com.aurafit.app.ui.components.AuraLineChart
import com.aurafit.app.ui.components.AuraSegmentedTabs
import com.aurafit.app.ui.components.EmptyStateView
import com.aurafit.app.ui.components.ExerciseLoopingClipPlayer
import com.aurafit.app.ui.components.ExerciseStillThumbnail
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.components.SectionHeader
import com.aurafit.app.ui.components.StatTile
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraTertiary
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ExerciseLibraryScreen(
    container: AppContainer,
    pickerMode: Boolean = false,
    embedded: Boolean = false,
    onBack: () -> Unit,
    onSelectExercise: (ExerciseEntity) -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf<MuscleGroup?>(null) }
    var selectedEquipment by remember { mutableStateOf<EquipmentType?>(null) }
    var selectedType by remember { mutableStateOf<ExerciseType?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var totalCount by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        totalCount = container.exerciseRepository.totalCount()
    }

    val exercises by remember(query, selectedMuscle, selectedEquipment, selectedType, favoritesOnly) {
        container.exerciseRepository.searchExercises(
            query = query,
            muscleGroup = selectedMuscle,
            equipment = selectedEquipment,
            exerciseType = selectedType,
            favoritesOnly = favoritesOnly
        )
    }.collectAsState(initial = emptyList())

    val favoriteIds by container.exerciseRepository.observeFavoriteIds().collectAsState(initial = emptyList())
    val favSet = remember(favoriteIds) { favoriteIds.toSet() }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!embedded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = if (pickerMode) "Select Exercise" else "Exercise Library",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (totalCount > 0) "$totalCount exercises · Catalogue library" else "Loading catalogue…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!pickerMode) {
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Custom Exercise", tint = AuraPrimary)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (totalCount > 0) "$totalCount Catalogue Exercises" else "Loading catalogue…",
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraPrimary
                )
                TextButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Custom")
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search exercises or target muscles...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Muscle Group Filters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AuraFilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = "Favorites")
            AuraFilterChip(selected = selectedMuscle == null, onClick = { selectedMuscle = null }, label = "All Muscles")
            MuscleGroup.entries.forEach { mg ->
                AuraFilterChip(
                    selected = selectedMuscle == mg,
                    onClick = { selectedMuscle = if (selectedMuscle == mg) null else mg },
                    label = mg.label
                )
            }
        }

        // Equipment Filters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AuraFilterChip(selected = selectedEquipment == null, onClick = { selectedEquipment = null }, label = "All Equipment")
            EquipmentType.entries.forEach { eq ->
                AuraFilterChip(
                    selected = selectedEquipment == eq,
                    onClick = { selectedEquipment = if (selectedEquipment == eq) null else eq },
                    label = eq.label
                )
            }
        }

        // Exercise Type Filters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AuraFilterChip(selected = selectedType == null, onClick = { selectedType = null }, label = "All Types")
            ExerciseType.entries.forEach { t ->
                AuraFilterChip(
                    selected = selectedType == t,
                    onClick = { selectedType = if (selectedType == t) null else t },
                    label = t.label
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (exercises.isEmpty()) {
            EmptyStateView(
                title = "No matching exercises",
                subtitle = "Try clearing a filter or searching by muscle group."
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(exercises, key = { it.exerciseId }) { ex ->
                    val isFav = favSet.contains(ex.exerciseId)
                    AuraCard(onClick = { onSelectExercise(ex) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExerciseStillThumbnail(exerciseId = ex.exerciseId, size = 56.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ex.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MuscleBadge(ex.muscleGroup.label)
                                    MuscleBadge(ex.equipment.label, accent = AuraTertiary)
                                }
                            }
                            if (!pickerMode) {
                                IconButton(onClick = { scope.launch { container.exerciseRepository.toggleFavorite(ex.exerciseId) } }) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        tint = if (isFav) AuraPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var muscle by remember { mutableStateOf(MuscleGroup.CHEST) }
        var equip by remember { mutableStateOf(EquipmentType.DUMBBELLS) }
        var steps by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Custom Exercise") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Exercise Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Short Description") })
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MuscleGroup.entries.forEach { mg ->
                            AuraFilterChip(selected = muscle == mg, onClick = { muscle = mg }, label = mg.label)
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EquipmentType.entries.take(6).forEach { eq ->
                            AuraFilterChip(selected = equip == eq, onClick = { equip = eq }, label = eq.label)
                        }
                    }
                    OutlinedTextField(
                        value = steps,
                        onValueChange = { steps = it },
                        label = { Text("Instructions (one per line)") },
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        scope.launch {
                            container.exerciseRepository.createCustomExercise(
                                name = name,
                                description = desc,
                                muscleGroup = muscle,
                                equipment = equip,
                                exerciseType = ExerciseType.STRENGTH,
                                instructions = steps.lines()
                            )
                            totalCount = container.exerciseRepository.totalCount()
                            showCreateDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }
}

/**
 * Exercise Detail & Performance Deep-Dive screen (matches Stitch Movement Deep-Dive).
 */
@Composable
fun ExerciseDetailScreen(
    container: AppContainer,
    exerciseId: String,
    onBack: () -> Unit,
    onOpenAlternative: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
    val exercise by container.exerciseRepository.observeExercise(exerciseId).collectAsState(initial = null)
    val isFav by container.exerciseRepository.isFavorite(exerciseId).collectAsState(initial = false)
    val history by container.sessionRepository.observeExerciseHistory(exerciseId).collectAsState(initial = emptyList())
    var alternatives by remember { mutableStateOf<List<ExerciseEntity>>(emptyList()) }
    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(exercise) {
        exercise?.let { alternatives = container.exerciseRepository.findAlternatives(it) }
    }

    val ex = exercise
    if (ex == null) {
        EmptyStateView(title = "Exercise not found", subtitle = "This exercise could not be loaded.")
        return
    }

    val unit = settings.weightUnit
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            IconButton(onClick = { scope.launch { container.exerciseRepository.toggleFavorite(ex.exerciseId) } }) {
                Icon(
                    imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFav) AuraPrimary else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(ex.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MuscleBadge(ex.muscleGroup.label)
                MuscleBadge(ex.equipment.label, accent = AuraTertiary)
                MuscleBadge(ex.exerciseType.label, accent = MaterialTheme.colorScheme.secondary)
            }
            Spacer(modifier = Modifier.height(10.dp))
            AuraSegmentedTabs(
                tabs = listOf("Overview", "My Performance (${history.size})"),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    ExerciseLoopingClipPlayer(exerciseId = ex.exerciseId, height = 220.dp)
                }

                item {
                    AuraCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = AuraPrimary, modifier = Modifier.size(28.dp))
                            Column {
                                Text("Overview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(ex.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Primary: ${ex.primaryMuscles.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = AuraPrimary)
                        if (ex.secondaryMuscles.isNotEmpty()) {
                            Text("Secondary: ${ex.secondaryMuscles.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Recommended: ${ex.recommendedSets} sets × ${ex.recommendedMinReps}–${ex.recommendedMaxReps} reps · ${ex.recommendedRestSeconds}s rest",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                if (ex.instructions.isNotEmpty()) {
                    item {
                        AuraCard {
                            Text("Step-by-Step Instructions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(8.dp))
                            ex.instructions.forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. $step",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                if (alternatives.isNotEmpty()) {
                    item {
                        Text("Alternative Exercises", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    items(alternatives, key = { it.exerciseId }) { alt ->
                        AuraCard(onClick = { onOpenAlternative(alt.exerciseId) }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ExerciseStillThumbnail(exerciseId = alt.exerciseId, size = 44.dp, cornerRadius = 10.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(alt.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${alt.muscleGroup.label} · ${alt.equipment.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Source: ${ex.attribution}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        } else {
            // Exercise Performance Deep-Dive Tab
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (history.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = "No logged sessions yet",
                            subtitle = "Complete a workout with ${ex.name} to unlock personal records, estimated 1RM, and progression trends."
                        )
                    }
                } else {
                    val maxWeightKg = history.maxOf { it.maxWeightKg }
                    val best1Rm = history.mapNotNull { OneRepMax.estimateEpley(it.maxWeightKg, it.maxReps) }.maxOrNull()
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StatTile("Best Load", WeightFormatter.format(maxWeightKg, unit), modifier = Modifier.weight(1f))
                            StatTile("Est. 1RM", best1Rm?.let { WeightFormatter.format(it, unit) } ?: "—", modifier = Modifier.weight(1f), accent = AuraTertiary)
                            StatTile("Sessions", "${history.size}", modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        AuraCard {
                            SectionHeader("Load Progression ($unit)")
                            Spacer(modifier = Modifier.height(10.dp))
                            val pts = history.map { pt ->
                                val lbl = Instant.ofEpochMilli(pt.sessionDate).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)
                                lbl to WeightFormatter.toDisplay(pt.maxWeightKg, unit).toFloat()
                            }
                            AuraLineChart(points = pts)
                        }
                    }
                    item {
                        Text("Recent Sessions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    items(history.reversed()) { pt ->
                        val lbl = Instant.ofEpochMilli(pt.sessionDate).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)
                        AuraCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(lbl, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = AuraPrimary)
                                Text(
                                    "Top ${WeightFormatter.format(pt.maxWeightKg, unit)} × ${pt.maxReps} · Vol ${WeightFormatter.formatVolume(pt.totalVolume, unit)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}
