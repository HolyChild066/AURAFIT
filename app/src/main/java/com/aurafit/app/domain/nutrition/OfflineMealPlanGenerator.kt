package com.aurafit.app.domain.nutrition

import com.aurafit.app.ai.AiSource
import com.aurafit.app.ai.DietPlanRequest
import com.aurafit.app.ai.GeneratedMealDraft
import com.aurafit.app.ai.GeneratedMealPlanResult
import com.aurafit.app.data.database.entities.MealSlot
import kotlin.math.roundToInt

/**
 * Deterministic 100% offline smart meal planner.
 * Supports Balanced, High-Protein, Low-Carb, Vegetarian, Halal, and Budget / Local styles,
 * scales portions to target daily calories, filters allergies/dislikes, and builds a grocery list.
 */
object OfflineMealPlanGenerator {

    val dietStyles = listOf("Balanced", "High-Protein", "Low-Carb", "Vegetarian", "Halal", "Budget / Local")

    private data class MealTemplate(
        val slot: MealSlot,
        val name: String,
        val ingredients: List<String>,
        val prepNotes: String,
        val baseKcal: Int,
        val baseP: Double,
        val baseC: Double,
        val baseF: Double,
        val tags: Set<String>, // "vegetarian", "halal", "low_carb", "high_protein", "budget", "balanced"
        val allergenTokens: Set<String> = emptySet()
    )

    private val catalog = listOf(
        // BREAKFAST
        MealTemplate(
            slot = MealSlot.BREAKFAST,
            name = "Greek Yogurt Berry & Oat Bowl",
            ingredients = listOf("Greek yogurt", "Rolled oats", "Mixed berries", "Chia seeds", "Honey"),
            prepNotes = "Layer oats and yogurt, top with berries, chia, and a light drizzle of honey.",
            baseKcal = 460, baseP = 32.0, baseC = 58.0, baseF = 11.0,
            tags = setOf("balanced", "high_protein", "vegetarian", "halal"),
            allergenTokens = setOf("dairy", "milk", "yogurt", "oats", "gluten")
        ),
        MealTemplate(
            slot = MealSlot.BREAKFAST,
            name = "Garlic Egg Fried Rice & Tomatoes",
            ingredients = listOf("Eggs (3 pcs)", "Cooked white rice", "Garlic", "Tomatoes", "Spring onions"),
            prepNotes = "Saute garlic, scramble 3 eggs with day-old rice, and serve with sliced tomatoes.",
            baseKcal = 520, baseP = 26.0, baseC = 64.0, baseF = 17.0,
            tags = setOf("balanced", "vegetarian", "halal", "budget"),
            allergenTokens = setOf("egg", "eggs")
        ),
        MealTemplate(
            slot = MealSlot.BREAKFAST,
            name = "Spinach & Mushroom Egg-White Omelette",
            ingredients = listOf("Whole eggs (2 pcs)", "Egg whites", "Spinach", "Mushrooms", "Olive oil"),
            prepNotes = "Saute spinach and mushrooms in olive oil, fold into fluffy eggs and egg whites.",
            baseKcal = 390, baseP = 36.0, baseC = 10.0, baseF = 22.0,
            tags = setOf("high_protein", "low_carb", "vegetarian", "halal"),
            allergenTokens = setOf("egg", "eggs")
        ),
        MealTemplate(
            slot = MealSlot.BREAKFAST,
            name = "Peanut Butter Banana Oatmeal",
            ingredients = listOf("Rolled oats", "Banana", "Peanut butter", "Soy milk", "Cinnamon"),
            prepNotes = "Simmer oats in soy milk, top with sliced banana and 1 tbsp peanut butter.",
            baseKcal = 490, baseP = 20.0, baseC = 68.0, baseF = 16.0,
            tags = setOf("balanced", "vegetarian", "halal", "budget"),
            allergenTokens = setOf("peanut", "peanuts", "nuts", "soy", "oats", "gluten")
        ),
        MealTemplate(
            slot = MealSlot.BREAKFAST,
            name = "Tuna & Boiled Egg Pandesal",
            ingredients = listOf("Canned tuna in water", "Boiled eggs (2 pcs)", "Whole-wheat pandesal", "Calamansi"),
            prepNotes = "Season drained tuna with calamansi and pepper, pair with boiled eggs and warm bread.",
            baseKcal = 480, baseP = 40.0, baseC = 46.0, baseF = 14.0,
            tags = setOf("high_protein", "halal", "budget", "balanced"),
            allergenTokens = setOf("fish", "tuna", "egg", "eggs", "gluten", "wheat")
        ),
        MealTemplate(
            slot = MealSlot.BREAKFAST,
            name = "Tofu Scramble with Avocado",
            ingredients = listOf("Firm tofu", "Avocado", "Bell peppers", "Turmeric", "Olive oil"),
            prepNotes = "Crumble tofu into a hot pan with turmeric and bell peppers; serve with sliced avocado.",
            baseKcal = 420, baseP = 26.0, baseC = 16.0, baseF = 28.0,
            tags = setOf("vegetarian", "halal", "low_carb", "budget"),
            allergenTokens = setOf("soy", "tofu")
        ),

        // LUNCH
        MealTemplate(
            slot = MealSlot.LUNCH,
            name = "Grilled Chicken Breast Rice Bowl",
            ingredients = listOf("Chicken breast", "Steamed jasmine rice", "Broccoli", "Olive oil", "Garlic"),
            prepNotes = "Grill seasoned chicken breast 5 min/side, slice over steamed rice and garlic broccoli.",
            baseKcal = 620, baseP = 52.0, baseC = 66.0, baseF = 15.0,
            tags = setOf("balanced", "high_protein", "halal", "budget"),
            allergenTokens = setOf("chicken", "poultry")
        ),
        MealTemplate(
            slot = MealSlot.LUNCH,
            name = "Chicken Adobo Lean Bowl & Kang Kong",
            ingredients = listOf("Skinless chicken thigh", "Soy sauce", "Vinegar", "Steamed rice", "Water spinach"),
            prepNotes = "Braise lean chicken in soy sauce, vinegar, and garlic; serve with rice and steamed greens.",
            baseKcal = 610, baseP = 46.0, baseC = 62.0, baseF = 18.0,
            tags = setOf("balanced", "high_protein", "halal", "budget"),
            allergenTokens = setOf("soy", "chicken", "poultry")
        ),
        MealTemplate(
            slot = MealSlot.LUNCH,
            name = "Lemon Herb Salmon & Roasted Zucchini",
            ingredients = listOf("Salmon fillet", "Zucchini", "Asparagus", "Olive oil", "Lemon"),
            prepNotes = "Pan-sear salmon skin-side down 4 min, roast zucchini and asparagus with lemon juice.",
            baseKcal = 560, baseP = 44.0, baseC = 14.0, baseF = 36.0,
            tags = setOf("high_protein", "low_carb", "halal", "balanced"),
            allergenTokens = setOf("fish", "salmon")
        ),
        MealTemplate(
            slot = MealSlot.LUNCH,
            name = "Crispy Tofu & Lentil Power Bowl",
            ingredients = listOf("Firm tofu", "Cooked lentils", "Quinoa", "Cucumber", "Sesame dressing"),
            prepNotes = "Air-fry or pan-crisp tofu cubes, toss over warm quinoa, lentils, and crunchy cucumber.",
            baseKcal = 580, baseP = 34.0, baseC = 68.0, baseF = 18.0,
            tags = setOf("balanced", "vegetarian", "halal", "high_protein"),
            allergenTokens = setOf("soy", "tofu", "sesame")
        ),
        MealTemplate(
            slot = MealSlot.LUNCH,
            name = "Lean Beef & Broccoli Stir-Fry",
            ingredients = listOf("Lean beef strips", "Broccoli", "Carrots", "Ginger", "Cauliflower rice"),
            prepNotes = "Sear beef quickly on high heat with ginger and broccoli; serve over cauliflower rice.",
            baseKcal = 520, baseP = 46.0, baseC = 20.0, baseF = 28.0,
            tags = setOf("high_protein", "low_carb", "halal"),
            allergenTokens = setOf("beef")
        ),

        // DINNER
        MealTemplate(
            slot = MealSlot.DINNER,
            name = "Pan-Seared Bangus (Milkfish) & Ensalada",
            ingredients = listOf("Bangus belly fillet", "Tomatoes", "Red onion", "Brown rice", "Calamansi"),
            prepNotes = "Pan-sear bangus until golden, serve with fresh tomato-onion ensalada and brown rice.",
            baseKcal = 600, baseP = 42.0, baseC = 58.0, baseF = 21.0,
            tags = setOf("balanced", "halal", "budget", "high_protein"),
            allergenTokens = setOf("fish")
        ),
        MealTemplate(
            slot = MealSlot.DINNER,
            name = "Turkey & Sweet Potato Skillet",
            ingredients = listOf("Lean ground turkey", "Sweet potato", "Green beans", "Paprika", "Olive oil"),
            prepNotes = "Brown ground turkey with paprika, toss with diced roasted sweet potato and green beans.",
            baseKcal = 590, baseP = 48.0, baseC = 56.0, baseF = 18.0,
            tags = setOf("balanced", "high_protein", "halal"),
            allergenTokens = setOf("poultry", "turkey")
        ),
        MealTemplate(
            slot = MealSlot.DINNER,
            name = "Garlic Butter Chicken & Cauliflower Mash",
            ingredients = listOf("Chicken breast", "Cauliflower", "Garlic", "Green beans", "Olive oil"),
            prepNotes = "Bake seasoned chicken breast and pair with creamy garlic cauliflower mash.",
            baseKcal = 510, baseP = 50.0, baseC = 16.0, baseF = 26.0,
            tags = setOf("high_protein", "low_carb", "halal", "budget"),
            allergenTokens = setOf("chicken", "poultry")
        ),
        MealTemplate(
            slot = MealSlot.DINNER,
            name = "Chickpea & Spinach Curry with Rice",
            ingredients = listOf("Chickpeas", "Spinach", "Tomato sauce", "Coconut milk", "Steamed rice"),
            prepNotes = "Simmer chickpeas and spinach in light coconut tomato curry; serve with steamed rice.",
            baseKcal = 590, baseP = 24.0, baseC = 78.0, baseF = 20.0,
            tags = setOf("balanced", "vegetarian", "halal", "budget"),
            allergenTokens = setOf("coconut")
        ),
        MealTemplate(
            slot = MealSlot.DINNER,
            name = "Paneer / Halloumi & Roasted Veggie Plate",
            ingredients = listOf("Paneer cheese", "Zucchini", "Bell peppers", "Olive oil", "Mixed greens"),
            prepNotes = "Grill paneer cubes with bell peppers and zucchini over a crisp green salad.",
            baseKcal = 530, baseP = 32.0, baseC = 18.0, baseF = 36.0,
            tags = setOf("vegetarian", "low_carb", "halal"),
            allergenTokens = setOf("dairy", "milk", "cheese")
        ),

        // SNACKS
        MealTemplate(
            slot = MealSlot.SNACK,
            name = "Whey Protein Shake & Banana",
            ingredients = listOf("Whey protein powder", "Banana", "Cold water"),
            prepNotes = "Shake 1 scoop protein with cold water and pair with a medium banana.",
            baseKcal = 250, baseP = 27.0, baseC = 30.0, baseF = 3.0,
            tags = setOf("balanced", "high_protein", "vegetarian", "halal", "budget"),
            allergenTokens = setOf("dairy", "milk", "whey")
        ),
        MealTemplate(
            slot = MealSlot.SNACK,
            name = "Boiled Eggs & Cucumber Slices",
            ingredients = listOf("Boiled eggs (2 pcs)", "Cucumber", "Sea salt"),
            prepNotes = "Quick high-protein, zero-fuss snack between meals.",
            baseKcal = 180, baseP = 14.0, baseC = 4.0, baseF = 12.0,
            tags = setOf("high_protein", "low_carb", "vegetarian", "halal", "budget"),
            allergenTokens = setOf("egg", "eggs")
        ),
        MealTemplate(
            slot = MealSlot.SNACK,
            name = "Roasted Almonds & Apple",
            ingredients = listOf("Roasted almonds", "Apple"),
            prepNotes = "Pair a handful of almonds with crisp apple slices.",
            baseKcal = 260, baseP = 7.0, baseC = 28.0, baseF = 15.0,
            tags = setOf("balanced", "vegetarian", "halal"),
            allergenTokens = setOf("nuts", "almonds")
        ),
        MealTemplate(
            slot = MealSlot.SNACK,
            name = "Edamame & Sea Salt Bowl",
            ingredients = listOf("Steamed edamame", "Sea salt"),
            prepNotes = "Steam edamame pods for 4 minutes and season lightly with sea salt.",
            baseKcal = 220, baseP = 18.0, baseC = 16.0, baseF = 9.0,
            tags = setOf("balanced", "high_protein", "low_carb", "vegetarian", "halal", "budget"),
            allergenTokens = setOf("soy")
        ),
        MealTemplate(
            slot = MealSlot.SNACK,
            name = "Tuna Rice Crackers",
            ingredients = listOf("Canned tuna", "Plain rice crackers", "Black pepper"),
            prepNotes = "Top crisp rice crackers with seasoned tuna for a lean afternoon boost.",
            baseKcal = 240, baseP = 24.0, baseC = 24.0, baseF = 5.0,
            tags = setOf("high_protein", "halal", "budget", "balanced"),
            allergenTokens = setOf("fish", "tuna")
        )
    )

    fun generate(request: DietPlanRequest): GeneratedMealPlanResult {
        val styleTag = when (request.dietStyle.lowercase()) {
            "high-protein" -> "high_protein"
            "low-carb" -> "low_carb"
            "vegetarian" -> "vegetarian"
            "halal" -> "halal"
            "budget / local" -> "budget"
            else -> "balanced"
        }

        val excludedTokens = request.allergiesAndDislikes
            .split(",", ";", "\n")
            .map { it.trim().lowercase() }
            .filter { it.length >= 2 }

        fun isSafe(t: MealTemplate): Boolean {
            if (excludedTokens.isEmpty()) return true
            val hay = (t.name + " " + t.ingredients.joinToString(" ") + " " + t.allergenTokens.joinToString(" ")).lowercase()
            return excludedTokens.none { token -> hay.contains(token) }
        }

        val slotsPerDay = when (request.mealsPerDay.coerceIn(3, 5)) {
            3 -> listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.DINNER)
            5 -> listOf(MealSlot.BREAKFAST, MealSlot.SNACK, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER)
            else -> listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.DINNER, MealSlot.SNACK)
        }

        val days = request.daysCount.coerceIn(1, 7)
        val generatedMeals = mutableListOf<GeneratedMealDraft>()
        val allIngredients = linkedSetOf<String>()

        for (day in 1..days) {
            val rawDayPicks = slotsPerDay.mapIndexed { slotIdx, slot ->
                val pool = catalog.filter { it.slot == slot && isSafe(it) && styleTag in it.tags }
                    .ifEmpty { catalog.filter { it.slot == slot && isSafe(it) } }
                    .ifEmpty { catalog.filter { it.slot == slot } }
                pool[(day - 1 + slotIdx) % pool.size]
            }

            val rawKcalSum = rawDayPicks.sumOf { it.baseKcal }.coerceAtLeast(1)
            val scale = (request.dailyCalories.toDouble() / rawKcalSum.toDouble()).coerceIn(0.65, 1.65)

            rawDayPicks.forEach { tpl ->
                val kcal = (tpl.baseKcal * scale).roundToInt()
                val p = ((tpl.baseP * scale) * 10.0).roundToInt() / 10.0
                val c = ((tpl.baseC * scale) * 10.0).roundToInt() / 10.0
                val f = ((tpl.baseF * scale) * 10.0).roundToInt() / 10.0
                tpl.ingredients.forEach { ing -> allIngredients += ing }
                generatedMeals += GeneratedMealDraft(
                    dayNumber = day,
                    mealSlot = tpl.slot,
                    mealName = tpl.name,
                    ingredients = tpl.ingredients,
                    prepNotes = tpl.prepNotes,
                    caloriesKcal = kcal,
                    proteinG = p,
                    carbsG = c,
                    fatG = f
                )
            }
        }

        return GeneratedMealPlanResult(
            title = "${request.dietStyle} ${request.goalMode} (${days}d)",
            dietStyle = request.dietStyle,
            goalMode = request.goalMode,
            targetCalories = request.dailyCalories,
            targetProteinG = request.proteinGoalG,
            targetCarbsG = request.carbsGoalG,
            targetFatG = request.fatGoalG,
            daysCount = days,
            explanation = "Macro-scaled ${days}-day ${request.dietStyle} meal plan targeting ~${request.dailyCalories} kcal/day (${request.proteinGoalG}g P · ${request.carbsGoalG}g C · ${request.fatGoalG}g F).",
            meals = generatedMeals,
            groceryList = allIngredients.toList(),
            source = AiSource.OFFLINE_SMART
        )
    }
}
