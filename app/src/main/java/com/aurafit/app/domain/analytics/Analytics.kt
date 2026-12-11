package com.aurafit.app.domain.analytics

import com.aurafit.app.data.database.dao.SessionWithExercises
import com.aurafit.app.data.database.entities.LoggedSetEntity
import com.aurafit.app.data.database.entities.PersonalRecordEntity
import com.aurafit.app.data.database.entities.RecordType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

object OneRepMax {
    /**
     * Epley formula: Estimated 1RM = Weight * (1 + Reps / 30.0).
     * Valid for weighted sets with 1..12 reps. Always treated as an estimate.
     */
    fun estimateEpley(weightKg: Double, reps: Int): Double? {
        if (weightKg <= 0.0 || reps !in 1..12) return null
        if (reps == 1) return weightKg
        return weightKg * (1.0 + reps / 30.0)
    }
}

object VolumeCalculator {
    fun setVolume(set: LoggedSetEntity): Double {
        if (!set.completed) return 0.0
        val w = set.weightKg ?: return 0.0
        if (w <= 0.0 || set.reps <= 0) return 0.0
        return w * set.reps
    }

    fun totalVolume(sets: List<LoggedSetEntity>): Double = sets.sumOf { setVolume(it) }
}

object PrDetector {

    /**
     * Deterministically recomputes all Personal Records chronologically across completed sessions.
     * Ensures PRs stay accurate whenever historical sessions are added or edited.
     */
    fun recalculateAllRecords(completedSessions: List<SessionWithExercises>): List<PersonalRecordEntity> {
        val chronological = completedSessions.sortedBy { it.session.finishedAt ?: it.session.startedAt }
        val bestWeightByExercise = mutableMapOf<String, Double>()
        val best1RmByExercise = mutableMapOf<String, Double>()
        val bestDurationByExercise = mutableMapOf<String, Int>()
        val bestRepsAtWeight = mutableMapOf<Pair<String, Int>, Int>() // (exerciseId, weight*10) -> reps
        val records = mutableListOf<PersonalRecordEntity>()

        chronological.forEach { sw ->
            val achievedAt = sw.session.finishedAt ?: sw.session.startedAt
            sw.exercises.forEach { se ->
                val exId = se.exercise.actualExerciseId
                val exName = se.exercise.exerciseName
                val doneSets = se.sets.filter { it.completed }
                if (doneSets.isEmpty()) return@forEach

                // 1. Highest weight
                val maxWeightSet = doneSets.filter { (it.weightKg ?: 0.0) > 0.0 && it.reps > 0 }
                    .maxByOrNull { it.weightKg ?: 0.0 }
                if (maxWeightSet != null) {
                    val w = maxWeightSet.weightKg!!
                    val prevBest = bestWeightByExercise[exId] ?: 0.0
                    if (w > prevBest) {
                        bestWeightByExercise[exId] = w
                        records += PersonalRecordEntity(
                            exerciseId = exId,
                            exerciseName = exName,
                            sessionId = sw.session.sessionId,
                            recordType = RecordType.MAX_WEIGHT,
                            value = w,
                            secondaryValue = maxWeightSet.reps.toDouble(),
                            achievedAt = achievedAt
                        )
                    }
                }

                // 2. Estimated 1RM (Epley)
                val best1Rm = doneSets.mapNotNull { s ->
                    val w = s.weightKg ?: return@mapNotNull null
                    OneRepMax.estimateEpley(w, s.reps)
                }.maxOrNull()
                if (best1Rm != null) {
                    val prev1Rm = best1RmByExercise[exId] ?: 0.0
                    if (best1Rm > prev1Rm + 0.1) {
                        best1RmByExercise[exId] = best1Rm
                        records += PersonalRecordEntity(
                            exerciseId = exId,
                            exerciseName = exName,
                            sessionId = sw.session.sessionId,
                            recordType = RecordType.ESTIMATED_1RM,
                            value = (best1Rm * 10.0).roundToInt() / 10.0,
                            achievedAt = achievedAt
                        )
                    }
                }

                // 3. Best reps at a specific weight
                doneSets.filter { (it.weightKg ?: 0.0) > 0.0 && it.reps > 0 }.forEach { s ->
                    val key = exId to ((s.weightKg!! * 10).roundToInt())
                    val prevReps = bestRepsAtWeight[key]
                    if (prevReps != null && s.reps > prevReps) {
                        bestRepsAtWeight[key] = s.reps
                        records += PersonalRecordEntity(
                            exerciseId = exId,
                            exerciseName = exName,
                            sessionId = sw.session.sessionId,
                            recordType = RecordType.BEST_REPS_AT_WEIGHT,
                            value = s.reps.toDouble(),
                            secondaryValue = s.weightKg,
                            achievedAt = achievedAt
                        )
                    } else if (prevReps == null) {
                        bestRepsAtWeight[key] = s.reps
                    }
                }

                // 4. Longest duration for timed exercises
                val maxDur = doneSets.mapNotNull { it.durationSeconds }.filter { it > 0 }.maxOrNull()
                if (maxDur != null) {
                    val prevDur = bestDurationByExercise[exId] ?: 0
                    if (maxDur > prevDur) {
                        bestDurationByExercise[exId] = maxDur
                        records += PersonalRecordEntity(
                            exerciseId = exId,
                            exerciseName = exName,
                            sessionId = sw.session.sessionId,
                            recordType = RecordType.LONGEST_DURATION,
                            value = maxDur.toDouble(),
                            achievedAt = achievedAt
                        )
                    }
                }
            }
        }
        return records
    }
}

data class WeeklyBucket(
    val weekLabel: String,
    val workoutCount: Int,
    val totalMinutes: Int,
    val totalVolumeKg: Double
)

data class WorkoutStatsSummary(
    val totalWorkouts: Int,
    val workoutsThisWeek: Int,
    val totalSetsCompleted: Int,
    val totalVolumeKg: Double,
    val averageDurationMinutes: Int,
    val currentWeekStreak: Int,
    val weeklyBuckets: List<WeeklyBucket>,
    val activityByDate: Map<LocalDate, Int>
)

object StatsCalculator {

    fun compute(
        completedSessions: List<SessionWithExercises>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): WorkoutStatsSummary {
        if (completedSessions.isEmpty()) {
            return WorkoutStatsSummary(
                totalWorkouts = 0,
                workoutsThisWeek = 0,
                totalSetsCompleted = 0,
                totalVolumeKg = 0.0,
                averageDurationMinutes = 0,
                currentWeekStreak = 0,
                weeklyBuckets = emptyList(),
                activityByDate = emptyMap()
            )
        }

        val activityMap = mutableMapOf<LocalDate, Int>()
        var totalSets = 0
        var totalVolume = 0.0
        var totalDurationSec = 0L

        completedSessions.forEach { sw ->
            val date = Instant.ofEpochMilli(sw.session.sessionDate).atZone(zoneId).toLocalDate()
            activityMap[date] = (activityMap[date] ?: 0) + 1
            totalDurationSec += sw.session.durationSeconds
            sw.exercises.forEach { se ->
                val done = se.sets.filter { it.completed }
                totalSets += done.size
                totalVolume += VolumeCalculator.totalVolume(done)
            }
        }

        // Current week (Monday..Sunday)
        val weekStart = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val thisWeekCount = completedSessions.count { sw ->
            val d = Instant.ofEpochMilli(sw.session.sessionDate).atZone(zoneId).toLocalDate()
            !d.isBefore(weekStart) && !d.isAfter(weekStart.plusDays(6))
        }

        // Last 6 weekly buckets
        val buckets = (5 downTo 0).map { weeksAgo ->
            val start = weekStart.minusWeeks(weeksAgo.toLong())
            val end = start.plusDays(6)
            val inWeek = completedSessions.filter { sw ->
                val d = Instant.ofEpochMilli(sw.session.sessionDate).atZone(zoneId).toLocalDate()
                !d.isBefore(start) && !d.isAfter(end)
            }
            val vol = inWeek.sumOf { sw ->
                sw.exercises.sumOf { se -> VolumeCalculator.totalVolume(se.sets) }
            }
            val mins = (inWeek.sumOf { it.session.durationSeconds } / 60L).toInt()
            WeeklyBucket(
                weekLabel = if (weeksAgo == 0) "This wk" else "${start.monthValue}/${start.dayOfMonth}",
                workoutCount = inWeek.size,
                totalMinutes = mins,
                totalVolumeKg = vol
            )
        }

        // Consecutive active weeks streak
        var streak = 0
        var cursorStart = weekStart
        while (true) {
            val cursorEnd = cursorStart.plusDays(6)
            val anyInWeek = activityMap.keys.any { !it.isBefore(cursorStart) && !it.isAfter(cursorEnd) }
            if (anyInWeek) {
                streak++
                cursorStart = cursorStart.minusWeeks(1)
            } else {
                break
            }
        }

        val avgMin = ((totalDurationSec / completedSessions.size) / 60L).toInt().coerceAtLeast(1)

        return WorkoutStatsSummary(
            totalWorkouts = completedSessions.size,
            workoutsThisWeek = thisWeekCount,
            totalSetsCompleted = totalSets,
            totalVolumeKg = totalVolume,
            averageDurationMinutes = avgMin,
            currentWeekStreak = streak,
            weeklyBuckets = buckets,
            activityByDate = activityMap
        )
    }
}
