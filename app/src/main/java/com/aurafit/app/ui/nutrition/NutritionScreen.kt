package com.aurafit.app.ui.nutrition

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aurafit.app.AppContainer
import com.aurafit.app.data.database.dao.MealPlanWithItems
import com.aurafit.app.data.database.entities.FoodLogEntity
import com.aurafit.app.data.database.entities.MealSlot
import com.aurafit.app.data.database.entities.SavedFoodEntity
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.domain.nutrition.NutritionCalculator
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraFilterChip
import com.aurafit.app.ui.components.AuraHeroCard
import com.aurafit.app.ui.components.AuraProfileAvatar
import com.aurafit.app.ui.components.AuraSegmentedTabs
import com.aurafit.app.ui.components.CircularProgressRing
import com.aurafit.app.ui.components.EmptyStateView
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.components.SectionHeader
import com.aurafit.app.ui.theme.AuraOutlineVariant
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraSurfaceContainerHigh
import com.aurafit.app.ui.theme.AuraSurfaceContainerHighest
import com.aurafit.app.ui.theme.AuraTertiary
import com.aurafit.app.ui.theme.AuraWarning
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun NutritionScreen(
    container: AppContainer,
    onOpenLabelScanner: () -> Unit,
    onOpenAiDietPlanner: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
    val bodyWeights by container.sessionRepository.observeBodyWeightRecords().collectAsState(initial = emptyList())
    val savedFoods by container.nutritionRepository.observeSavedFoods().collectAsState(initial = emptyList())
    val mealPlans by container.nutritionRepository.observeAllMealPlans().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    val today = remember { LocalDate.now() }
    var selectedEpochDay by remember { mutableLongStateOf(today.toEpochDay()) }
    val selectedDate = remember(selectedEpochDay) { LocalDate.ofEpochDay(selectedEpochDay) }
    val dayLogs by remember(selectedEpochDay) {
        container.nutritionRepository.observeFoodLogsForDay(selectedEpochDay)
    }.collectAsState(initial = emptyList())

    var selectedTab by remember { mutableIntStateOf(0) }
    var quickAddSlot by remember { mutableStateOf<MealSlot?>(null) }
    var showTargetCalculator by remember { mutableStateOf(false) }
    var reLogFoodTarget by remember { mutableStateOf<SavedFoodEntity?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val totalKcal = dayLogs.sumOf { it.caloriesKcal }
    val totalProtein = dayLogs.sumOf { it.proteinG }
    val totalCarbs = dayLogs.sumOf { it.carbsG }
    val totalFat = dayLogs.sumOf { it.fatG }
    val remainingKcal = (settings.calorieGoalKcal - totalKcal).coerceAtLeast(0)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Nutrition", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${settings.dietGoalMode} · ${settings.calorieGoalKcal} kcal/day",
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraPrimary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = { showTargetCalculator = true }) {
                        Icon(Icons.Default.Tune, contentDescription = "Calorie & Macro Calculator", tint = AuraPrimary)
                    }
                    AuraProfileAvatar(displayName = settings.displayName, onClick = onOpenProfile, size = 38.dp)
                }
            }
        }

        // Date Switcher
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AuraSurfaceContainerHigh)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedEpochDay -= 1L }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
                }
                Text(
                    text = when (selectedDate) {
                        today -> "Today · ${selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d"))}"
                        today.minusDays(1) -> "Yesterday · ${selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d"))}"
                        else -> selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = { if (selectedEpochDay < today.toEpochDay()) selectedEpochDay += 1L },
                    enabled = selectedEpochDay < today.toEpochDay(),
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
                }
            }
        }

        // Daily Calorie & Macro Hero Card
        item {
            AuraHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressRing(
                        progress = totalKcal.toFloat() / settings.calorieGoalKcal.coerceAtLeast(1).toFloat(),
                        centerTitle = "$totalKcal",
                        centerSubtitle = "/ ${settings.calorieGoalKcal}",
                        size = 98.dp,
                        strokeWidth = 9.dp,
                        accentColor = if (totalKcal > settings.calorieGoalKcal) AuraWarning else AuraPrimary
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (totalKcal <= settings.calorieGoalKcal) "$remainingKcal kcal left" else "${totalKcal - settings.calorieGoalKcal} kcal over",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (totalKcal > settings.calorieGoalKcal) AuraWarning else AuraPrimary
                        )
                        MacroBarRow("Protein", totalProtein, settings.proteinGoalG, AuraPrimary)
                        MacroBarRow("Carbs", totalCarbs, settings.carbsGoalG, AuraTertiary)
                        MacroBarRow("Fat", totalFat, settings.fatGoalG, AuraWarning)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenLabelScanner,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Scan Label", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenAiDietPlanner,
                        modifier = Modifier
                            .weight(1.1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("AI Diet", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { quickAddSlot = MealSlot.LUNCH },
                        modifier = Modifier.height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Quick add", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (statusBanner != null) {
            item {
                Surface(
                    color = AuraPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(statusBanner!!, style = MaterialTheme.typography.labelMedium, color = AuraPrimary, modifier = Modifier.weight(1f))
                        TextButton(onClick = { statusBanner = null }) { Text("OK") }
                    }
                }
            }
        }

        // Segmented Tabs
        item {
            AuraSegmentedTabs(
                tabs = listOf("Today's Log", "Meal Plans", "Saved"),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it }
            )
        }

        // TAB 0: Today's Log by Meal Slot
        if (selectedTab == 0) {
            items(MealSlot.entries, key = { it.name }) { slot ->
                val slotItems = dayLogs.filter { it.mealSlot == slot }
                val slotKcal = slotItems.sumOf { it.caloriesKcal }
                MealSlotCard(
                    slot = slot,
                    slotKcal = slotKcal,
                    items = slotItems,
                    onAddClick = { quickAddSlot = slot },
                    onDeleteItem = { id -> scope.launch { container.nutritionRepository.deleteFoodLog(id) } }
                )
            }
        }

        // TAB 1: Saved AI / Offline Meal Plans
        if (selectedTab == 1) {
            if (mealPlans.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No meal plans yet",
                        subtitle = "Generate a personalized multi-day diet plan tailored to your calories, macros, and dietary preferences.",
                        actionLabel = "Open AI Diet Planner",
                        onAction = onOpenAiDietPlanner
                    )
                }
            } else {
                items(mealPlans, key = { it.plan.planId }) { planWithItems ->
                    SavedMealPlanCard(
                        planWithItems = planWithItems,
                        onLogMeal = { mealItem ->
                            scope.launch {
                                container.nutritionRepository.logPlannedMeal(mealItem, selectedEpochDay)
                                statusBanner = "Logged \"${mealItem.mealName}\" (${mealItem.caloriesKcal} kcal)!"
                            }
                        },
                        onToggleGrocery = { grocery ->
                            scope.launch { container.nutritionRepository.toggleGroceryItem(planWithItems.plan, grocery) }
                        },
                        onDeletePlan = {
                            scope.launch { container.nutritionRepository.deleteMealPlan(planWithItems.plan.planId) }
                        }
                    )
                }
            }
        }

        // TAB 2: Saved / Frequent Foods
        if (selectedTab == 2) {
            if (savedFoods.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No saved foods yet",
                        subtitle = "Foods you scan from Nutrition Facts labels or add manually appear here for 1-tap re-logging.",
                        actionLabel = "Scan a Label",
                        onAction = onOpenLabelScanner
                    )
                }
            } else {
                items(savedFoods, key = { it.savedFoodId }) { food ->
                    AuraCard(onClick = { reLogFoodTarget = food }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(food.foodName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${food.servingDescription} · ${food.caloriesPerServing} kcal · P ${food.proteinPerServing.roundToInt()}g · C ${food.carbsPerServing.roundToInt()}g · F ${food.fatPerServing.roundToInt()}g",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { reLogFoodTarget = food }) { Text("+ Log") }
                                IconButton(onClick = { scope.launch { container.nutritionRepository.deleteSavedFood(food.savedFoodId) } }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    // Quick Manual Food Add Dialog
    quickAddSlot?.let { initialSlot ->
        ManualFoodAddDialog(
            initialSlot = initialSlot,
            onDismiss = { quickAddSlot = null },
            onSave = { slot, name, serving, kcal, p, c, f, saveQuick ->
                scope.launch {
                    container.nutritionRepository.logFood(
                        epochDay = selectedEpochDay,
                        mealSlot = slot,
                        foodName = name,
                        servingDescription = serving,
                        servings = 1.0,
                        caloriesPerServing = kcal,
                        proteinPerServing = p,
                        carbsPerServing = c,
                        fatPerServing = f,
                        source = "MANUAL",
                        saveToQuickFoods = saveQuick
                    )
                    quickAddSlot = null
                }
            }
        )
    }

    // Re-log Saved Food Slot Picker Dialog
    reLogFoodTarget?.let { food ->
        var chosenSlot by remember(food) { mutableStateOf(MealSlot.SNACK) }
        AlertDialog(
            onDismissRequest = { reLogFoodTarget = null },
            title = { Text("Log ${food.foodName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${food.caloriesPerServing} kcal · P ${food.proteinPerServing.roundToInt()}g · C ${food.carbsPerServing.roundToInt()}g · F ${food.fatPerServing.roundToInt()}g",
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraPrimary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MealSlot.entries.forEach { slot ->
                            AuraFilterChip(selected = chosenSlot == slot, onClick = { chosenSlot = slot }, label = slot.label)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        container.nutritionRepository.logSavedFood(food, chosenSlot, selectedEpochDay)
                        statusBanner = "Logged \"${food.foodName}\" to ${chosenSlot.label}."
                        reLogFoodTarget = null
                    }
                }) { Text("Log") }
            },
            dismissButton = { TextButton(onClick = { reLogFoodTarget = null }) { Text("Cancel") } }
        )
    }

    // Smart TDEE & Macro Calculator + Manual Override Dialog
    if (showTargetCalculator) {
        val latestWeightKg = bodyWeights.firstOrNull()?.weightKg ?: settings.weightKgForMacros
        NutritionTargetsDialog(
            settings = settings,
            initialWeightKg = latestWeightKg,
            onDismiss = { showTargetCalculator = false },
            onSave = { kcal, p, c, f, h, w, sex, act, mode ->
                scope.launch {
                    container.settingsRepository.saveNutritionTargets(
                        kcal = kcal,
                        proteinG = p,
                        carbsG = c,
                        fatG = f,
                        heightCm = h,
                        weightKg = w,
                        sex = sex,
                        activityLevel = act,
                        dietGoalMode = mode
                    )
                    showTargetCalculator = false
                }
            }
        )
    }
}

@Composable
private fun MacroBarRow(label: String, current: Double, goal: Int, accent: Color) {
    val ratio = (current.toFloat() / goal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val animatedFill by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "macro_$label"
    )
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${current.roundToInt()} / ${goal}g", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = accent)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(AuraSurfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFill)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(accent)
            )
        }
    }
}

@Composable
private fun MealSlotCard(
    slot: MealSlot,
    slotKcal: Int,
    items: List<FoodLogEntity>,
    onAddClick: () -> Unit,
    onDeleteItem: (Long) -> Unit
) {
    AuraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Restaurant, contentDescription = null, tint = AuraPrimary, modifier = Modifier.size(18.dp))
                Column {
                    Text(slot.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("$slotKcal kcal", style = MaterialTheme.typography.labelSmall, color = AuraPrimary)
                }
            }
            TextButton(onClick = onAddClick) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text("Add")
            }
        }

        if (items.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = AuraOutlineVariant.copy(alpha = 0.25f))
            items.forEach { log ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = log.foodName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${log.caloriesKcal} kcal · P ${log.proteinG.roundToInt()}g · C ${log.carbsG.roundToInt()}g · F ${log.fatG.roundToInt()}g",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteItem(log.logId) }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete log",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedMealPlanCard(
    planWithItems: MealPlanWithItems,
    onLogMeal: (com.aurafit.app.data.database.entities.MealPlanItemEntity) -> Unit,
    onToggleGrocery: (String) -> Unit,
    onDeletePlan: () -> Unit
) {
    val plan = planWithItems.plan
    var selectedDay by remember(plan.planId) { mutableIntStateOf(1) }
    var showGrocery by remember(plan.planId) { mutableStateOf(false) }
    val dayMeals = remember(planWithItems.items, selectedDay) {
        planWithItems.items.filter { it.dayNumber == selectedDay }
    }

    AuraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(plan.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${plan.targetCalories} kcal/day · ${plan.dietStyle} · ${plan.daysCount}d",
                    style = MaterialTheme.typography.labelSmall,
                    color = AuraPrimary
                )
            }
            IconButton(onClick = onDeletePlan) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete plan", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (plan.explanation.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(plan.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (plan.daysCount > 1) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (1..plan.daysCount).forEach { day ->
                    AuraFilterChip(selected = selectedDay == day, onClick = { selectedDay = day }, label = "Day $day")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            dayMeals.forEach { meal ->
                Surface(
                    color = AuraSurfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                MuscleBadge(meal.mealSlot.label, accent = AuraTertiary)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(meal.mealName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = { onLogMeal(meal) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Log", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            "${meal.caloriesKcal} kcal · P ${meal.proteinG.roundToInt()}g · C ${meal.carbsG.roundToInt()}g · F ${meal.fatG.roundToInt()}g",
                            style = MaterialTheme.typography.labelSmall,
                            color = AuraPrimary
                        )
                        if (meal.ingredients.isNotEmpty()) {
                            Text(
                                "Ingredients: ${meal.ingredients.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (meal.prepNotes.isNotBlank()) {
                            Text(meal.prepNotes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (plan.groceryItems.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(onClick = { showGrocery = !showGrocery }) {
                Text(
                    if (showGrocery) "Hide Grocery List (${plan.checkedGroceryItems.size}/${plan.groceryItems.size})"
                    else "Grocery List (${plan.checkedGroceryItems.size}/${plan.groceryItems.size})"
                )
            }
            if (showGrocery) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    plan.groceryItems.forEach { item ->
                        val checked = item in plan.checkedGroceryItems
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onToggleGrocery(item) }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (checked) AuraPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodySmall,
                                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualFoodAddDialog(
    initialSlot: MealSlot,
    onDismiss: () -> Unit,
    onSave: (MealSlot, String, String, Int, Double, Double, Double, Boolean) -> Unit
) {
    var slot by remember { mutableStateOf(initialSlot) }
    var name by remember { mutableStateOf("") }
    var serving by remember { mutableStateOf("1 serving") }
    var kcalStr by remember { mutableStateOf("") }
    var pStr by remember { mutableStateOf("") }
    var cStr by remember { mutableStateOf("") }
    var fStr by remember { mutableStateOf("") }
    var saveQuick by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Add Food", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MealSlot.entries.forEach { s ->
                        AuraFilterChip(selected = slot == s, onClick = { slot = s }, label = s.label)
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Food Name") }, singleLine = true)
                OutlinedTextField(value = serving, onValueChange = { serving = it }, label = { Text("Serving Size") }, singleLine = true)
                OutlinedTextField(
                    value = kcalStr,
                    onValueChange = { kcalStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Calories (kcal)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = pStr,
                        onValueChange = { pStr = it },
                        label = { Text("Protein g") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cStr,
                        onValueChange = { cStr = it },
                        label = { Text("Carbs g") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fStr,
                        onValueChange = { fStr = it },
                        label = { Text("Fat g") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = saveQuick, onCheckedChange = { saveQuick = it })
                    Text("Save to Quick Foods", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && (kcalStr.toIntOrNull() ?: 0) >= 0,
                onClick = {
                    onSave(
                        slot,
                        name,
                        serving,
                        kcalStr.toIntOrNull() ?: 0,
                        pStr.toDoubleOrNull() ?: 0.0,
                        cStr.toDoubleOrNull() ?: 0.0,
                        fStr.toDoubleOrNull() ?: 0.0,
                        saveQuick
                    )
                }
            ) { Text("Log Food") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NutritionTargetsDialog(
    settings: AppSettings,
    initialWeightKg: Double,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Int, Int, Int, Double, String, String, String) -> Unit
) {
    var heightStr by remember { mutableStateOf(settings.heightCm.toString()) }
    var weightStr by remember { mutableStateOf("%.1f".format(initialWeightKg)) }
    var sex by remember { mutableStateOf(settings.biologicalSex) }
    var activity by remember { mutableStateOf(settings.activityLevel) }
    var goalMode by remember { mutableStateOf(settings.dietGoalMode) }

    var kcalStr by remember { mutableStateOf(settings.calorieGoalKcal.toString()) }
    var pStr by remember { mutableStateOf(settings.proteinGoalG.toString()) }
    var cStr by remember { mutableStateOf(settings.carbsGoalG.toString()) }
    var fStr by remember { mutableStateOf(settings.fatGoalG.toString()) }
    var safetyNote by remember { mutableStateOf<String?>(null) }

    fun recalculate() {
        val calc = NutritionCalculator.calculateTargets(
            ageYears = settings.ageYears,
            heightCm = heightStr.toIntOrNull() ?: settings.heightCm,
            weightKg = weightStr.toDoubleOrNull() ?: initialWeightKg,
            sex = sex,
            activityLevel = activity,
            dietGoalMode = goalMode,
            isTeenMode = settings.isTeenMode
        )
        kcalStr = calc.caloriesKcal.toString()
        pStr = calc.proteinG.toString()
        cStr = calc.carbsG.toString()
        fStr = calc.fatG.toString()
        safetyNote = calc.safetyNote
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Calorie & Macro Targets", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = heightStr,
                        onValueChange = { heightStr = it.filter { c -> c.isDigit() } },
                        label = { Text("Height (cm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightStr,
                        onValueChange = { weightStr = it },
                        label = { Text("Weight (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Sex", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NutritionCalculator.sexOptions.forEach { s ->
                        FilterChip(selected = sex == s, onClick = { sex = s; recalculate() }, label = { Text(s) })
                    }
                }
                Text("Activity Level", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NutritionCalculator.activityLevels.forEach { a ->
                        FilterChip(selected = activity == a, onClick = { activity = a; recalculate() }, label = { Text(a) })
                    }
                }
                Text("Diet Goal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NutritionCalculator.goalModes.forEach { g ->
                        FilterChip(selected = goalMode == g, onClick = { goalMode = g; recalculate() }, label = { Text(g) })
                    }
                }
                OutlinedButton(onClick = { recalculate() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Auto-Calculate TDEE Targets")
                }
                safetyNote?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = AuraWarning)
                }
                HorizontalDivider(color = AuraOutlineVariant.copy(alpha = 0.3f))
                Text("Manual Override", style = MaterialTheme.typography.labelSmall, color = AuraPrimary)
                OutlinedTextField(
                    value = kcalStr,
                    onValueChange = { kcalStr = it.filter { c -> c.isDigit() } },
                    label = { Text("Daily Calories (kcal)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = pStr,
                        onValueChange = { pStr = it.filter { c -> c.isDigit() } },
                        label = { Text("P (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cStr,
                        onValueChange = { cStr = it.filter { c -> c.isDigit() } },
                        label = { Text("C (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fStr,
                        onValueChange = { fStr = it.filter { c -> c.isDigit() } },
                        label = { Text("F (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    kcalStr.toIntOrNull() ?: settings.calorieGoalKcal,
                    pStr.toIntOrNull() ?: settings.proteinGoalG,
                    cStr.toIntOrNull() ?: settings.carbsGoalG,
                    fStr.toIntOrNull() ?: settings.fatGoalG,
                    heightStr.toIntOrNull() ?: settings.heightCm,
                    weightStr.toDoubleOrNull() ?: initialWeightKg,
                    sex,
                    activity,
                    goalMode
                )
            }) { Text("Save Targets") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
