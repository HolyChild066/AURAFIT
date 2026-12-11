package com.aurafit.app.ui.nutrition

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aurafit.app.AppContainer
import com.aurafit.app.ai.DietPlanRequest
import com.aurafit.app.ai.GeneratedMealPlanResult
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.domain.nutrition.NutritionCalculator
import com.aurafit.app.domain.nutrition.OfflineMealPlanGenerator
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraFilterChip
import com.aurafit.app.ui.components.AuraHeroCard
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraSurfaceContainerHigh
import com.aurafit.app.ui.theme.AuraTertiary
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiDietPlannerScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
    val isOnline by container.connectivityObserver.isOnline.collectAsState()
    val scope = rememberCoroutineScope()

    var goalMode by remember(settings.dietGoalMode) { mutableStateOf(settings.dietGoalMode) }
    var dietStyle by remember { mutableStateOf("Balanced") }
    var dailyKcalStr by remember(settings.calorieGoalKcal) { mutableStateOf(settings.calorieGoalKcal.toString()) }
    var daysCount by remember { mutableIntStateOf(3) }
    var mealsPerDay by remember { mutableIntStateOf(4) }
    var allergies by remember { mutableStateOf("") }
    var preferences by remember { mutableStateOf("") }

    var isGenerating by remember { mutableStateOf(false) }
    var previewPlan by remember { mutableStateOf<GeneratedMealPlanResult?>(null) }
    var previewDay by remember { mutableIntStateOf(1) }

    fun runGenerate(preferOffline: Boolean) {
        if (isGenerating) return
        isGenerating = true
        val kcal = (dailyKcalStr.toIntOrNull() ?: settings.calorieGoalKcal).coerceIn(1200, 5500)
        val request = DietPlanRequest(
            goalMode = goalMode,
            dietStyle = dietStyle,
            dailyCalories = kcal,
            proteinGoalG = settings.proteinGoalG,
            carbsGoalG = settings.carbsGoalG,
            fatGoalG = settings.fatGoalG,
            daysCount = daysCount,
            mealsPerDay = mealsPerDay,
            allergiesAndDislikes = allergies,
            preferences = preferences
        )
        scope.launch {
            previewPlan = container.aiRepository.generateMealPlanSmart(request, preferOffline = preferOffline)
            previewDay = 1
            isGenerating = false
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
            Column {
                Text("AI Diet Planner", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = if (isOnline && settings.isCloudAiConfigured) settings.activeAiProviderLabel
                    else "Offline · Local Smart Meal Planner active",
                    style = MaterialTheme.typography.labelSmall,
                    color = AuraPrimary
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AuraCard {
                    Text("Goal", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        NutritionCalculator.goalModes.forEach { mode ->
                            AuraFilterChip(selected = goalMode == mode, onClick = { goalMode = mode }, label = mode)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Diet Style", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OfflineMealPlanGenerator.dietStyles.forEach { style ->
                            AuraFilterChip(selected = dietStyle == style, onClick = { dietStyle = style }, label = style)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = dailyKcalStr,
                        onValueChange = { dailyKcalStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Daily Calorie Target (kcal)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Plan Length", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1, 3, 7).forEach { d ->
                                    AuraFilterChip(selected = daysCount == d, onClick = { daysCount = d }, label = "${d}d")
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Meals / Day", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(3, 4, 5).forEach { m ->
                                    AuraFilterChip(selected = mealsPerDay == m, onClick = { mealsPerDay = m }, label = "$m")
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = allergies,
                        onValueChange = { allergies = it },
                        label = { Text("Allergies / Foods to Avoid (optional)") },
                        placeholder = { Text("e.g. peanuts, dairy, shellfish") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = preferences,
                        onValueChange = { preferences = it },
                        label = { Text("Preferences / Ingredients on hand (optional)") },
                        placeholder = { Text("e.g. quick 15-min meals, chicken, rice") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { runGenerate(preferOffline = false) },
                        enabled = !isGenerating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Building Meal Plan…")
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Generate Meal Plan", fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { runGenerate(preferOffline = true) },
                        enabled = !isGenerating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Generate Offline Instantly")
                    }
                }
            }

            // Generated Plan Preview
            previewPlan?.let { plan ->
                item {
                    AuraHeroCard {
                        MuscleBadge(plan.source.badgeLabel, accent = AuraTertiary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(plan.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(plan.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        if (plan.daysCount > 1) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (1..plan.daysCount).forEach { day ->
                                    AuraFilterChip(selected = previewDay == day, onClick = { previewDay = day }, label = "Day $day")
                                }
                            }
                        }

                        val dayMeals = plan.meals.filter { it.dayNumber == previewDay }
                        val dayKcal = dayMeals.sumOf { it.caloriesKcal }
                        val dayP = dayMeals.sumOf { it.proteinG }.roundToInt()
                        val dayC = dayMeals.sumOf { it.carbsG }.roundToInt()
                        val dayF = dayMeals.sumOf { it.fatG }.roundToInt()

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            "Day $previewDay Total: $dayKcal kcal · P ${dayP}g · C ${dayC}g · F ${dayF}g",
                            style = MaterialTheme.typography.labelMedium,
                            color = AuraPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            dayMeals.forEach { meal ->
                                Surface(
                                    color = AuraSurfaceContainerHigh,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            MuscleBadge(meal.mealSlot.label, accent = AuraTertiary)
                                            Text("${meal.caloriesKcal} kcal", style = MaterialTheme.typography.labelMedium, color = AuraPrimary, fontWeight = FontWeight.Bold)
                                        }
                                        Text(meal.mealName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "P ${meal.proteinG.roundToInt()}g · C ${meal.carbsG.roundToInt()}g · F ${meal.fatG.roundToInt()}g",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (meal.ingredients.isNotEmpty()) {
                                            Text(
                                                meal.ingredients.joinToString(", "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (plan.groceryList.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "Grocery List (${plan.groceryList.size} items): ${plan.groceryList.take(10).joinToString(", ")}" +
                                    if (plan.groceryList.size > 10) "…" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    container.nutritionRepository.saveGeneratedMealPlan(plan)
                                    onSaved()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Plan to Nutrition", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}
