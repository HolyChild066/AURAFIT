package com.aurafit.app.ui.profile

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aurafit.app.AppContainer
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.domain.analytics.StatsCalculator
import com.aurafit.app.ui.components.AuraBrandLogo
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraHeroCard
import com.aurafit.app.ui.components.AuraProfileAvatar
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.components.StatTile
import com.aurafit.app.ui.theme.AuraError
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraTertiary
import com.aurafit.app.ui.theme.AuraWarning
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileHubScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecovery: () -> Unit,
    onRerunOnboarding: () -> Unit,
    onSignedOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
    val sessions by container.sessionRepository.observeCompletedSessions().collectAsState(initial = emptyList())
    val records by container.sessionRepository.observeAllPersonalRecords().collectAsState(initial = emptyList())
    val stats = remember(sessions) { StatsCalculator.compute(sessions) }

    val providerBadge = when (settings.authProvider.lowercase()) {
        "apple" -> " Apple ID"
        "google" -> "G Google Account"
        "guest" -> "Guest Demo"
        else -> "Email Account"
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
            AuraBrandLogo(size = 28.dp)
            Spacer(modifier = Modifier.size(8.dp))
            Text("Athlete Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AuraHeroCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AuraProfileAvatar(displayName = settings.displayName, onClick = {}, size = 64.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(settings.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = settings.loggedInEmail.ifBlank { "Local Profile" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                MuscleBadge(providerBadge)
                                MuscleBadge(settings.fitnessGoal, accent = AuraTertiary)
                                if (settings.isTeenMode) MuscleBadge("Teen Mode", accent = AuraWarning)
                            }
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Workouts", "${stats.totalWorkouts}", modifier = Modifier.weight(1f))
                    StatTile("Streak", "${stats.currentWeekStreak}w", modifier = Modifier.weight(1f), accent = AuraTertiary)
                    StatTile("PRs", "${records.size}", modifier = Modifier.weight(1f), accent = AuraWarning)
                }
            }

            item {
                ProfileMenuCard(
                    icon = Icons.Default.Favorite,
                    title = "Recovery & Soreness Check-in",
                    subtitle = if (settings.lastReadinessScore > 0) "Latest readiness: ${settings.lastReadinessScore}%" else "Log sleep, energy & soreness for today",
                    onClick = onOpenRecovery
                )
            }
            item {
                ProfileMenuCard(
                    icon = Icons.Default.Tune,
                    title = "Training Profile & Equipment",
                    subtitle = "${settings.experienceLevel} · ${settings.trainingLocation} · ${settings.preferredDaysPerWeek}d/wk",
                    onClick = onRerunOnboarding
                )
            }
            item {
                ProfileMenuCard(
                    icon = Icons.Default.Settings,
                    title = "App Settings, Units & Backup",
                    subtitle = "${settings.weightUnit.uppercase()} · Rest ${settings.defaultRestSeconds}s · Offline JSON Backup & Cloud Sync",
                    onClick = onOpenSettings
                )
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        scope.launch {
                            container.authRepository.signOut()
                            onSignedOut()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AuraError.copy(alpha = 0.18f),
                        contentColor = AuraError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Sign Out / Switch Account", fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ProfileMenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    AuraCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = AuraPrimary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
