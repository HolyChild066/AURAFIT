package com.aurafit.app.domain.progression

import com.aurafit.app.data.database.entities.LoggedSetEntity
import com.aurafit.app.data.database.entities.SetType
import com.aurafit.app.domain.unit.WeightFormatter

data class ProgressionConfig(
    val targetSets: Int = 3,
    val minReps: Int = 8,
    val maxReps: Int = 12,
    val incrementWeightKg: Double = 2.5
)

sealed interface ProgressionRecommendation {
    val reason: String

    data class IncreaseWeight(
        val fromKg: Double,
        val toKg: Double,
        val targetMinReps: Int,
        val targetMaxReps: Int,
        override val reason: String
    ) : ProgressionRecommendation

    data class IncreaseReps(
        val currentWeightKg: Double,
        val targetMaxReps: Int,
        override val reason: String
    ) : ProgressionRecommendation

    data class Maintain(
        override val reason: String
    ) : ProgressionRecommendation
}

object DoubleProgression {

    fun evaluate(
        config: ProgressionConfig,
        workingSets: List<LoggedSetEntity>,
        unit: String = "kg"
    ): ProgressionRecommendation {
        val completedWorking = workingSets.filter {
            it.completed && it.setType == SetType.WORKING
        }
        if (completedWorking.size < config.targetSets) {
            return ProgressionRecommendation.Maintain(
                reason = "Completed ${completedWorking.size} of ${config.targetSets} working sets. Finish all target sets before progressing."
            )
        }

        val currentWeight = completedWorking.maxOfOrNull { it.weightKg ?: 0.0 } ?: 0.0
        val allHitUpperTarget = completedWorking.take(config.targetSets).all { it.reps >= config.maxReps }

        return if (allHitUpperTarget && currentWeight > 0.0) {
            val nextWeight = currentWeight + config.incrementWeightKg
            ProgressionRecommendation.IncreaseWeight(
                fromKg = currentWeight,
                toKg = nextWeight,
                targetMinReps = config.minReps,
                targetMaxReps = config.maxReps,
                reason = "You reached ${config.maxReps} reps across all ${config.targetSets} working sets at ${WeightFormatter.format(currentWeight, unit)}. Increase to ${WeightFormatter.format(nextWeight, unit)} next session and work within ${config.minReps}–${config.maxReps} reps."
            )
        } else if (allHitUpperTarget) {
            ProgressionRecommendation.IncreaseReps(
                currentWeightKg = currentWeight,
                targetMaxReps = config.maxReps + 2,
                reason = "You hit ${config.maxReps} reps on all ${config.targetSets} bodyweight sets. Aim for ${config.maxReps + 2} reps or add load next session."
            )
        } else {
            ProgressionRecommendation.IncreaseReps(
                currentWeightKg = currentWeight,
                targetMaxReps = config.maxReps,
                reason = "Keep ${WeightFormatter.format(currentWeight, unit)} and build reps toward ${config.maxReps} across all ${config.targetSets} working sets."
            )
        }
    }
}
