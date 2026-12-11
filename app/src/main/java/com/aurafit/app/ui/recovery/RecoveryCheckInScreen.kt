package com.aurafit.app.ui.recovery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.aurafit.app.data.database.entities.MuscleGroup
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraFilterChip
import com.aurafit.app.ui.components.AuraHeroCard
import com.aurafit.app.ui.components.CircularProgressRing
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.theme.AuraError
import com.aurafit.app.ui.theme.AuraOutlineVariant
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraSurfaceContainer
import com.aurafit.app.ui.theme.AuraTertiary
import com.aurafit.app.ui.theme.AuraWarning
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecoveryCheckInScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())

    var sleepScore by remember(settings.lastSleepScore) { mutableIntStateOf(settings.lastSleepScore.coerceIn(1, 5)) }
    var energyScore by remember(settings.lastEnergyScore) { mutableIntStateOf(settings.lastEnergyScore.coerceIn(1, 5)) }
    var stressScore by remember { mutableIntStateOf(2) } // 1 = Calm .. 5 = Very Stressed
    var soreMuscles by remember(settings.lastSoreMusclesCsv) {
        mutableStateOf(
            settings.lastSoreMusclesCsv
                .split(",")
                .mapNotNull { runCatching { MuscleGroup.valueOf(it) }.getOrNull() }
                .toSet()
        )
    }

    val readinessScore = remember(sleepScore, energyScore, stressScore, soreMuscles) {
        val base = (sleepScore * 10) + (energyScore * 10) + ((6 - stressScore) * 4) // max 120 -> scale
        val sorenessPenalty = soreMuscles.size * 5
        (((base - sorenessPenalty) * 100) / 120).coerceIn(20, 100)
    }

    val (readinessLabel, readinessAdvice, readinessColor) = when {
        readinessScore >= 80 -> Triple(
            "PEAK READINESS",
            "Great recovery today — ideal for hitting progressive overload targets and working sets.",
            AuraPrimary
        )
        readinessScore >= 55 -> Triple(
            "MODERATE READINESS",
            "Solid baseline — follow your scheduled routine and focus on clean rep control.",
            AuraTertiary
        )
        else -> Triple(
            "RECOVERY FOCUS",
            "High fatigue or soreness detected — consider trimming 1 working set, prioritizing warm-ups, or taking an active recovery day.",
            AuraWarning
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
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
                Text("Recovery & Soreness", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Daily Readiness Check-in", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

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
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressRing(
                            progress = readinessScore / 100f,
                            centerTitle = "$readinessScore%",
                            centerSubtitle = "Ready",
                            size = 92.dp,
                            accentColor = readinessColor
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            MuscleBadge(readinessLabel, accent = readinessColor)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = readinessAdvice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            item {
                AuraCard {
                    Text("Sleep Quality", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(1 to "Poor", 2 to "Fair", 3 to "Okay", 4 to "Good", 5 to "Great").forEach { (v, lbl) ->
                            AuraFilterChip(label = "$v · $lbl", selected = sleepScore == v, onClick = { sleepScore = v })
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Energy Level", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(1 to "Drained", 2 to "Low", 3 to "Steady", 4 to "High", 5 to "Charged").forEach { (v, lbl) ->
                            AuraFilterChip(label = "$v · $lbl", selected = energyScore == v, onClick = { energyScore = v })
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Mental & Physical Fatigue", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(1 to "Fresh", 2 to "Light", 3 to "Moderate", 4 to "Tired", 5 to "Exhausted").forEach { (v, lbl) ->
                            AuraFilterChip(label = lbl, selected = stressScore == v, onClick = { stressScore = v })
                        }
                    }
                }
            }

            item {
                AuraCard {
                    Text("Sore Muscle Groups (Optional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Tap any muscle group that still feels sore from previous training.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        MuscleGroup.entries.forEach { mg ->
                            val selected = soreMuscles.contains(mg)
                            AuraFilterChip(
                                label = mg.label,
                                selected = selected,
                                onClick = { soreMuscles = if (selected) soreMuscles - mg else soreMuscles + mg }
                            )
                        }
                    }
                    if (soreMuscles.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Sore areas noted: ${soreMuscles.joinToString { it.label }} — consider extra warm-up sets.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AuraError.copy(alpha = 0.9f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        Surface(color = AuraSurfaceContainer) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = AuraOutlineVariant.copy(alpha = 0.4f))
                Button(
                    onClick = {
                        scope.launch {
                            container.settingsRepository.updateSettings {
                                it.copy(
                                    lastReadinessScore = readinessScore,
                                    lastReadinessEpochDay = LocalDate.now().toEpochDay(),
                                    lastSleepScore = sleepScore,
                                    lastEnergyScore = energyScore,
                                    lastSoreMusclesCsv = soreMuscles.joinToString(",") { m -> m.name }
                                )
                            }
                            onSaved()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Save Daily Check-in ($readinessScore%)", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
