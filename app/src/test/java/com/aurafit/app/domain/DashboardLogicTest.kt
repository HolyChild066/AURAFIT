package com.aurafit.app.domain

import com.aurafit.app.ai.AiSource
import com.aurafit.app.ai.DailyCoachEngine
import com.aurafit.app.data.database.entities.MuscleGroup
import com.aurafit.app.data.preferences.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardLogicTest {

    @Test
    fun hydrationAutoResetsOnNewDay() {
        val day1 = 20000L
        val day2 = 20001L
        val settings = AppSettings(
            dailyWaterMl = 1750,
            dailyWaterGoalMl = 2500,
            dailyWaterEpochDay = day1
        )
        assertEquals(1750, settings.effectiveTodayWaterMl(day1))
        assertEquals(0, settings.effectiveTodayWaterMl(day2))
    }

    @Test
    fun dailyCoachBriefHandlesCompletedToday() {
        val brief = DailyCoachEngine.buildOfflineBrief(
            todaysWorkoutName = "Push Day",
            todaysMuscles = listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS),
            completedToday = true,
            workoutsThisWeek = 3,
            weeklyGoal = 4,
            readinessScore = 85,
            soreMuscles = emptyList(),
            todayWaterMl = 1500,
            waterGoalMl = 2500,
            fitnessGoal = "Muscle Building"
        )
        assertEquals("Recovery Mode", brief.intensityTag)
        assertEquals(AiSource.OFFLINE_SMART, brief.source)
        assertTrue(brief.actionTip.contains("1000 ml"))
    }

    @Test
    fun dailyCoachBriefAdaptsToLowReadinessAndSoreMuscles() {
        val soreBrief = DailyCoachEngine.buildOfflineBrief(
            todaysWorkoutName = "Upper Push",
            todaysMuscles = listOf(MuscleGroup.CHEST, MuscleGroup.ARMS),
            completedToday = false,
            workoutsThisWeek = 1,
            weeklyGoal = 3,
            readinessScore = 70,
            soreMuscles = listOf(MuscleGroup.CHEST),
            todayWaterMl = 500,
            waterGoalMl = 2500,
            fitnessGoal = "Strength"
        )
        assertEquals("Moderate · Soreness", soreBrief.intensityTag)
        assertTrue(soreBrief.message.contains("Chest"))

        val deloadBrief = DailyCoachEngine.buildOfflineBrief(
            todaysWorkoutName = "Leg Day",
            todaysMuscles = listOf(MuscleGroup.LEGS),
            completedToday = false,
            workoutsThisWeek = 1,
            weeklyGoal = 3,
            readinessScore = 40,
            soreMuscles = emptyList(),
            todayWaterMl = 2500,
            waterGoalMl = 2500,
            fitnessGoal = "Muscle Building"
        )
        assertEquals("Light / Deload", deloadBrief.intensityTag)
    }

    @Test
    fun dailyCoachBriefHandlesRestDayAndOfflineQa() {
        val restBrief = DailyCoachEngine.buildOfflineBrief(
            todaysWorkoutName = null,
            todaysMuscles = emptyList(),
            completedToday = false,
            workoutsThisWeek = 2,
            weeklyGoal = 3,
            readinessScore = 0,
            soreMuscles = emptyList(),
            todayWaterMl = 1000,
            waterGoalMl = 2500,
            fitnessGoal = "Muscle Building"
        )
        assertEquals("Rest & Rebuild", restBrief.intensityTag)

        val warmupAns = DailyCoachEngine.buildOfflineAnswer(
            question = "5-min warmup for today",
            todaysWorkoutName = "Push Day",
            todaysMuscles = listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS),
            workoutsThisWeek = 2,
            weeklyGoal = 3,
            readinessScore = 82,
            soreMuscles = emptyList(),
            fitnessGoal = "Muscle Building"
        )
        assertTrue(warmupAns.answer.contains("Chest"))
        assertEquals(AiSource.OFFLINE_SMART, warmupAns.source)

        val hydrationAns = DailyCoachEngine.buildOfflineAnswer(
            question = "How much water should I drink?",
            todaysWorkoutName = null,
            todaysMuscles = emptyList(),
            workoutsThisWeek = 2,
            weeklyGoal = 3,
            readinessScore = 75,
            soreMuscles = emptyList(),
            fitnessGoal = "Muscle Building"
        )
        assertTrue(hydrationAns.answer.contains("300–500 ml"))
    }
}
