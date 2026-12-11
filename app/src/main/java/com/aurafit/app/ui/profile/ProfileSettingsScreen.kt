package com.aurafit.app.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aurafit.app.AppContainer
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.data.sync.SyncOutcome
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraFilterChip
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.theme.AuraError
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraTertiary
import com.aurafit.app.ui.theme.AuraWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * End-user Settings screen.
 * Security contract: AI API keys, model identifiers, and backend credentials are managed
 * strictly via build/server configuration and are NEVER visible or editable by end users.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSettingsScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
    val isOnline by container.connectivityObserver.isOnline.collectAsState()

    var name by remember(settings.displayName) { mutableStateOf(settings.displayName) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = container.backupManager.exportToJson()
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                    }.isSuccess
                }
                statusMessage = if (ok) "Offline JSON backup exported successfully." else "Failed to export backup."
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (raw == null) {
                    statusMessage = "Unable to read backup file."
                } else {
                    val res = container.backupManager.importFromJson(raw)
                    statusMessage = res.getOrElse { "Invalid backup file: ${it.message}" }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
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
            Text("App Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            statusMessage?.let { msg ->
                item {
                    AuraCard(containerColor = AuraPrimary.copy(alpha = 0.14f), borderColor = AuraPrimary.copy(alpha = 0.5f)) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = AuraPrimary)
                    }
                }
            }

            item {
                AuraCard {
                    Text("Display & Units", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Weight Unit", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("kg", "lb").forEach { unit ->
                            AuraFilterChip(
                                label = unit.uppercase(),
                                selected = settings.weightUnit == unit,
                                onClick = { scope.launch { container.settingsRepository.updateSettings { it.copy(weightUnit = unit) } } }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                container.settingsRepository.updateSettings {
                                    it.copy(displayName = name.ifBlank { "Athlete" })
                                }
                                statusMessage = "Display name updated."
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Profile Name")
                    }
                }
            }

            item {
                AuraCard {
                    Text("Training & Rest Timer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rest Timer Enabled")
                        Switch(
                            checked = settings.restTimerEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch { container.settingsRepository.updateSettings { it.copy(restTimerEnabled = enabled) } }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-Start Rest on Set Complete")
                        Switch(
                            checked = settings.autoStartRestTimer,
                            onCheckedChange = { auto ->
                                scope.launch { container.settingsRepository.updateSettings { it.copy(autoStartRestTimer = auto) } }
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Default Rest Duration", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(60, 90, 120, 180).forEach { sec ->
                            AuraFilterChip(
                                label = "${sec}s",
                                selected = settings.defaultRestSeconds == sec,
                                onClick = { scope.launch { container.settingsRepository.updateSettings { it.copy(defaultRestSeconds = sec) } } }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Double Progression Increment", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(1.25, 2.5, 5.0).forEach { inc ->
                            AuraFilterChip(
                                label = "+$inc kg",
                                selected = settings.defaultIncrementKg == inc,
                                onClick = { scope.launch { container.settingsRepository.updateSettings { it.copy(defaultIncrementKg = inc) } } }
                            )
                        }
                    }
                }
            }

            // Read-only AI & Cloud Sync Status Card (zero editable credentials)
            item {
                val lastSyncText = if (settings.lastSyncedAt > 0L) {
                    Instant.ofEpochMilli(settings.lastSyncedAt)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("MMM d, HH:mm"))
                } else {
                    "Local-first (never synced)"
                }

                AuraCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = AuraPrimary)
                            Text("AuraFit AI & Cloud Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        MuscleBadge(
                            text = if (isOnline) "ONLINE" else "OFFLINE",
                            accent = if (isOnline) AuraPrimary else AuraWarning
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        MuscleBadge(
                            text = if (isOnline) settings.activeAiProviderLabel else "Offline Smart Engine Active",
                            accent = AuraTertiary
                        )
                        MuscleBadge(
                            text = "API Keys Managed Securely",
                            accent = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Last Cloud Sync: $lastSyncText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val outcome = container.syncRepository.syncNow()
                                statusMessage = when (outcome) {
                                    is SyncOutcome.Synced -> "Synced ${outcome.routinesPushed} routines, ${outcome.sessionsPushed} sessions, ${outcome.weightsPushed} weights, ${outcome.foodLogsPushed} food logs, ${outcome.mealPlansPushed} meal plans."
                                    is SyncOutcome.Skipped -> "Data is safely stored on this device. Cloud sync activates automatically when connected to an AuraFit cloud account."
                                    is SyncOutcome.Failed -> outcome.error
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null)
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text("Sync Now")
                    }
                }
            }

            item {
                AuraCard {
                    Text("Offline Backup & Restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Export or restore all routines, workout logs, and bodyweight history as a portable JSON file — works 100% offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { exportLauncher.launch("aurafit-backup.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null)
                            Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                            Text("Restore")
                        }
                    }
                }
            }

            item {
                AuraCard {
                    Text("Demo & Data Management", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Load 3 weeks of sample workouts, PRs, and bodyweight logs for demos, or clear all user data cleanly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    statusMessage = container.demoDataSeeder.loadSampleTrainingHistory()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Science, contentDescription = null)
                            Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                            Text("Load Demo")
                        }
                        OutlinedButton(
                            onClick = { showResetConfirm = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = AuraError)
                            Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                            Text("Reset Data", color = AuraError)
                        }
                    }
                }
            }

            item {
                AuraCard {
                    Text("Dataset Attribution & Privacy", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = AuraPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Exercise catalogue (6,554 exercises with stills & animations) is sourced from the bundled catalogue folder. All workout logs remain private on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset all user data?") },
            text = { Text("This deletes your custom routines, workout history, PRs, and bodyweight logs. The 6,554-exercise Catalogue library and starter templates remain untouched.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AuraError),
                    onClick = {
                        scope.launch {
                            statusMessage = container.demoDataSeeder.resetAllUserData()
                            showResetConfirm = false
                        }
                    }
                ) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } }
        )
    }
}
