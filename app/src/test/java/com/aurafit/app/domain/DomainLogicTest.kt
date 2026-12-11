package com.aurafit.app.domain

import com.aurafit.app.data.database.dao.SessionExerciseWithSets
import com.aurafit.app.data.database.dao.SessionWithExercises
import com.aurafit.app.data.database.entities.LoggedSetEntity
import com.aurafit.app.data.database.entities.RecordType
import com.aurafit.app.data.database.entities.SessionExerciseEntity
import com.aurafit.app.data.database.entities.SessionStatus
import com.aurafit.app.data.database.entities.SetType
import com.aurafit.app.data.database.entities.WorkoutSessionEntity
import com.aurafit.app.data.repository.AuthRepository
import com.aurafit.app.domain.analytics.OneRepMax
import com.aurafit.app.domain.analytics.PrDetector
import com.aurafit.app.domain.analytics.StatsCalculator
import com.aurafit.app.domain.analytics.VolumeCalculator
import com.aurafit.app.domain.progression.DoubleProgression
import com.aurafit.app.domain.progression.ProgressionConfig
import com.aurafit.app.domain.progression.ProgressionRecommendation
import com.aurafit.app.domain.workout.RestTimerController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DomainLogicTest {

    @Test
    fun doubleProgression_allSetsHitUpperRepTarget_recommendsWeightIncrease() {
        val cfg = ProgressionConfig(targetSets = 3, minReps = 8, maxReps = 12, incrementWeightKg = 2.5)
        val sets = (1..3).map { n ->
            LoggedSetEntity(sessionExerciseId = 1, setNumber = n, setType = SetType.WORKING, weightKg = 30.0, reps = 12, completed = true)
        }
        val rec = DoubleProgression.evaluate(cfg, sets)
        assertTrue(rec is ProgressionRecommendation.IncreaseWeight)
        val inc = rec as ProgressionRecommendation.IncreaseWeight
        assertEquals(30.0, inc.fromKg, 0.001)
        assertEquals(32.5, inc.toKg, 0.001)
    }

    @Test
    fun doubleProgression_partialReps_recommendsIncreaseReps() {
        val cfg = ProgressionConfig(targetSets = 3, minReps = 8, maxReps = 12, incrementWeightKg = 2.5)
        val sets = listOf(
            LoggedSetEntity(sessionExerciseId = 1, setNumber = 1, weightKg = 30.0, reps = 12, completed = true),
            LoggedSetEntity(sessionExerciseId = 1, setNumber = 2, weightKg = 30.0, reps = 11, completed = true),
            LoggedSetEntity(sessionExerciseId = 1, setNumber = 3, weightKg = 30.0, reps = 10, completed = true)
        )
        val rec = DoubleProgression.evaluate(cfg, sets)
        assertTrue(rec is ProgressionRecommendation.IncreaseReps)
    }

    @Test
    fun doubleProgression_fewerThanTargetSetsCompleted_maintains() {
        val cfg = ProgressionConfig(targetSets = 3, minReps = 8, maxReps = 12)
        val sets = listOf(
            LoggedSetEntity(sessionExerciseId = 1, setNumber = 1, weightKg = 30.0, reps = 12, completed = true),
            LoggedSetEntity(sessionExerciseId = 1, setNumber = 2, weightKg = 30.0, reps = 12, completed = false)
        )
        val rec = DoubleProgression.evaluate(cfg, sets)
        assertTrue(rec is ProgressionRecommendation.Maintain)
    }

    @Test
    fun epleyOneRepMax_calculatesExpectedEstimateAndBounds() {
        val est = OneRepMax.estimateEpley(100.0, 10)!!
        assertEquals(133.333, est, 0.01)
        assertEquals(100.0, OneRepMax.estimateEpley(100.0, 1)!!, 0.001)
        assertNull(OneRepMax.estimateEpley(100.0, 15))
        assertNull(OneRepMax.estimateEpley(0.0, 8))
    }

    @Test
    fun volumeCalculator_sumsOnlyCompletedWeightedSets() {
        val sets = listOf(
            LoggedSetEntity(sessionExerciseId = 1, setNumber = 1, weightKg = 40.0, reps = 10, completed = true),
            LoggedSetEntity(sessionExerciseId = 1, setNumber = 2, weightKg = 40.0, reps = 10, completed = true),
            LoggedSetEntity(sessionExerciseId = 1, setNumber = 3, weightKg = 40.0, reps = 10, completed = false)
        )
        assertEquals(800.0, VolumeCalculator.totalVolume(sets), 0.001)
    }

    @Test
    fun prDetector_detectsMaxWeightAnd1RmAcrossSessions() {
        val now = System.currentTimeMillis()
        val s1 = SessionWithExercises(
            session = WorkoutSessionEntity(sessionId = 1, title = "Push", sessionDate = now - 86_400_000, startedAt = now - 86_400_000, finishedAt = now - 86_000_000, status = SessionStatus.COMPLETED),
            exercises = listOf(
                SessionExerciseWithSets(
                    exercise = SessionExerciseEntity(sessionExerciseId = 1, sessionId = 1, exerciseId = "0025", actualExerciseId = "0025", exerciseName = "Barbell Bench Press", orderIndex = 0),
                    sets = listOf(LoggedSetEntity(sessionExerciseId = 1, setNumber = 1, weightKg = 60.0, reps = 8, completed = true))
                )
            )
        )
        val s2 = SessionWithExercises(
            session = WorkoutSessionEntity(sessionId = 2, title = "Push", sessionDate = now, startedAt = now, finishedAt = now + 1000, status = SessionStatus.COMPLETED),
            exercises = listOf(
                SessionExerciseWithSets(
                    exercise = SessionExerciseEntity(sessionExerciseId = 2, sessionId = 2, exerciseId = "0025", actualExerciseId = "0025", exerciseName = "Barbell Bench Press", orderIndex = 0),
                    sets = listOf(LoggedSetEntity(sessionExerciseId = 2, setNumber = 1, weightKg = 65.0, reps = 8, completed = true))
                )
            )
        )
        val records = PrDetector.recalculateAllRecords(listOf(s2, s1))
        val session2Records = records.filter { it.sessionId == 2L }
        assertTrue(session2Records.any { it.recordType == RecordType.MAX_WEIGHT && it.value == 65.0 })
        assertTrue(session2Records.any { it.recordType == RecordType.ESTIMATED_1RM })
    }

    @Test
    fun statsCalculator_computesWeeklyStreakAndVolume() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 1)
        val millis = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val s = SessionWithExercises(
            session = WorkoutSessionEntity(sessionId = 1, title = "Full Body", sessionDate = millis, startedAt = millis, finishedAt = millis + 2400_000, durationSeconds = 2400, status = SessionStatus.COMPLETED),
            exercises = listOf(
                SessionExerciseWithSets(
                    exercise = SessionExerciseEntity(sessionExerciseId = 1, sessionId = 1, exerciseId = "0025", actualExerciseId = "0025", exerciseName = "Barbell Bench Press", orderIndex = 0),
                    sets = listOf(LoggedSetEntity(sessionExerciseId = 1, setNumber = 1, weightKg = 50.0, reps = 10, completed = true))
                )
            )
        )
        val stats = StatsCalculator.compute(listOf(s), today = today, zoneId = zone)
        assertEquals(1, stats.totalWorkouts)
        assertEquals(1, stats.workoutsThisWeek)
        assertEquals(1, stats.currentWeekStreak)
        assertEquals(500.0, stats.totalVolumeKg, 0.001)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun restTimer_countsDownPausesResumesAndFinishes() = runTest {
        var finished = false
        val timer = RestTimerController(this) { finished = true }
        timer.start(3)
        assertTrue(timer.state.value.isActive)
        advanceTimeBy(1000)
        runCurrent()
        assertEquals(2, timer.state.value.remainingSeconds)
        timer.pause()
        advanceTimeBy(2000)
        runCurrent()
        assertEquals(2, timer.state.value.remainingSeconds)
        timer.resume()
        advanceTimeBy(2500)
        runCurrent()
        assertFalse(timer.state.value.isActive)
        assertTrue(finished)
    }

    @Test
    fun authPasswordHashing_isDeterministicWithSameSaltAndDiffersAcrossSalts() {
        val salt1 = AuthRepository.generateSalt()
        val salt2 = AuthRepository.generateSalt()
        val h1a = AuthRepository.hashPassword("AuraFit123!", salt1)
        val h1b = AuthRepository.hashPassword("AuraFit123!", salt1)
        val h2 = AuthRepository.hashPassword("AuraFit123!", salt2)
        assertEquals(h1a, h1b)
        assertFalse(h1a == h2)
    }
}
