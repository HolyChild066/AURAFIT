package com.aurafit.app.data.database.entities

enum class MuscleGroup(val label: String) {
    CHEST("Chest"),
    BACK("Back"),
    SHOULDERS("Shoulders"),
    ARMS("Arms"),
    LEGS("Legs"),
    CORE("Core")
}

enum class EquipmentType(val label: String) {
    BODYWEIGHT("Bodyweight"),
    DUMBBELLS("Dumbbells"),
    BARBELLS("Barbells"),
    BENCH("Bench"),
    MACHINES("Machines"),
    CABLE_MACHINES("Cable Machines"),
    RESISTANCE_BANDS("Resistance Bands"),
    KETTLEBELLS("Kettlebells"),
    OTHER("Other")
}

enum class ExerciseType(val label: String) {
    STRENGTH("Strength"),
    BODYWEIGHT("Bodyweight"),
    WEIGHTED_BODYWEIGHT("Weighted Bodyweight"),
    TIMED("Timed"),
    CARDIO("Cardio"),
    UNILATERAL("Unilateral")
}

enum class SetType(val label: String) {
    WARMUP("Warm-up"),
    WORKING("Working"),
    DROP("Drop"),
    REST_PAUSE("Rest-pause")
}

enum class SplitType(val label: String) {
    PPL("Push / Pull / Legs"),
    UPPER_LOWER("Upper / Lower"),
    FULL_BODY("Full Body"),
    FIVE_BY_FIVE("5×5 Strength"),
    CUSTOM("Custom")
}

enum class SchedulingMode {
    WEEKLY,
    ROTATION
}

enum class SessionStatus {
    IN_PROGRESS,
    COMPLETED,
    DISCARDED
}

enum class WorkoutFeedback(val label: String) {
    TOO_EASY("Too easy"),
    JUST_RIGHT("Just right"),
    TOO_DIFFICULT("Too difficult"),
    TOO_LONG("Too long"),
    UNABLE_TO_COMPLETE("Unable to complete")
}

enum class ProgressionMethod(val label: String) {
    DOUBLE_PROGRESSION("Double Progression"),
    LINEAR("Linear"),
    NONE("None")
}

enum class RecordType(val label: String) {
    MAX_WEIGHT("Max Weight"),
    BEST_REPS_AT_WEIGHT("Best Reps"),
    ESTIMATED_1RM("Est. 1RM"),
    LONGEST_DURATION("Longest Hold")
}

enum class SyncState {
    SYNCED,
    PENDING_UPSERT,
    PENDING_DELETE
}
