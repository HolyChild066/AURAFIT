package com.aurafit.app.domain

import com.aurafit.app.ai.AiSource
import com.aurafit.app.ai.DietPlanRequest
import com.aurafit.app.domain.nutrition.NutritionCalculator
import com.aurafit.app.domain.nutrition.NutritionLabelParser
import com.aurafit.app.domain.nutrition.OfflineMealPlanGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionFeatureTest {

    @Test
    fun nutritionLabelParserHandlesStandardFdaLabel() {
        val sample = """
            Greek Protein Bar
            Nutrition Facts
            Serving size 1 bar (60g)
            Amount per serving
            Calories 230
            Total Fat 8g
            Saturated Fat 3g
            Trans Fat 0g
            Sodium 190mg
            Total Carbohydrate 22g
            Dietary Fiber 4g
            Total Sugars 5g
            Protein 20g
        """.trimIndent()

        val parsed = NutritionLabelParser.parse(sample)
        assertEquals("Greek Protein Bar", parsed.productName)
        assertEquals("1 bar (60g)", parsed.servingSize)
        assertEquals(230, parsed.caloriesKcal)
        assertEquals(8.0, parsed.fatG, 0.01)
        assertEquals(22.0, parsed.carbsG, 0.01)
        assertEquals(20.0, parsed.proteinG, 0.01)
        assertEquals(4.0, parsed.fiberG, 0.01)
        assertEquals(5.0, parsed.sugarG, 0.01)
        assertEquals(190, parsed.sodiumMg)
        assertEquals(4, parsed.fieldsDetected)
    }

    @Test
    fun nutritionLabelParserHandlesMultilineCaloriesAndInternationalKjKcal() {
        val multiLine = """
            Nutrition Facts
            Calories
            180
            Total Fat 5.5g
            Total Carbohydrate 19g
            Protein 11g
        """.trimIndent()
        val parsedMulti = NutritionLabelParser.parse(multiLine)
        assertEquals(180, parsedMulti.caloriesKcal)
        assertEquals(5.5, parsedMulti.fatG, 0.01)

        val intl = """
            Per 100g
            Energy 962 kJ / 230 kcal
            Fat 6g
            Saturated Fat 1.5g
            Carbohydrate 31g
            Protein 9g
        """.trimIndent()
        val parsedIntl = NutritionLabelParser.parse(intl)
        assertEquals(230, parsedIntl.caloriesKcal)
        assertEquals(6.0, parsedIntl.fatG, 0.01)
        assertEquals(31.0, parsedIntl.carbsG, 0.01)
        assertEquals(9.0, parsedIntl.proteinG, 0.01)
    }

    @Test
    fun nutritionCalculatorAppliesTeenSafetyFloor() {
        val adultCut = NutritionCalculator.calculateTargets(
            ageYears = 25,
            heightCm = 175,
            weightKg = 75.0,
            sex = "Male",
            activityLevel = "Moderate",
            dietGoalMode = "Lose Fat",
            isTeenMode = false
        )
        assertTrue(adultCut.caloriesKcal < adultCut.tdee)
        assertTrue(adultCut.proteinG >= 120)

        val teenCut = NutritionCalculator.calculateTargets(
            ageYears = 15,
            heightCm = 160,
            weightKg = 52.0,
            sex = "Female",
            activityLevel = "Light",
            dietGoalMode = "Lose Fat",
            isTeenMode = true
        )
        assertTrue(teenCut.caloriesKcal >= 1800)
        assertNotNull(teenCut.safetyNote)
    }

    @Test
    fun offlineMealPlanGeneratorRespectsDaysMealsAndAllergens() {
        val plan = OfflineMealPlanGenerator.generate(
            DietPlanRequest(
                goalMode = "High Protein",
                dietStyle = "Halal",
                dailyCalories = 2300,
                proteinGoalG = 160,
                carbsGoalG = 240,
                fatGoalG = 70,
                daysCount = 3,
                mealsPerDay = 4,
                allergiesAndDislikes = "peanuts, dairy"
            )
        )
        assertEquals(3, plan.daysCount)
        assertEquals(12, plan.meals.size)
        assertEquals(AiSource.OFFLINE_SMART, plan.source)
        assertTrue(plan.groceryList.isNotEmpty())
        assertTrue(
            plan.meals.none { meal ->
                val text = (meal.mealName + " " + meal.ingredients.joinToString(" ")).lowercase()
                text.contains("peanut") || text.contains("yogurt") || text.contains("whey")
            }
        )
    }
}
