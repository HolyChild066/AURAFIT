package com.aurafit.app.data.database.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "Athlete",
    val fitnessGoal: String = "Muscle Building",
    val experienceLevel: String = "Intermediate",
    val trainingLocation: String = "Gym",
    val availableEquipment: List<EquipmentType> = EquipmentType.entries,
    val preferredDaysPerWeek: Int = 4,
    val preferredDurationMinutes: Int = 45
)

@Entity(
    tableName = "exercises",
    indices = [
        Index(value = ["name"]),
        Index(value = ["muscleGroup"]),
        Index(value = ["equipment"]),
        Index(value = ["exerciseType"])
    ]
)
data class ExerciseEntity(
    @PrimaryKey val exerciseId: String,
    val name: String,
    val description: String,
    val muscleGroup: MuscleGroup,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipment: EquipmentType,
    val equipmentRaw: String,
    val exerciseType: ExerciseType,
    val instructions: List<String>,
    val isCustom: Boolean = false,
    val source: String = "opengym",
    val attribution: String = "openGym (AGPL-3.0 / MIT text metadata, no media)",
    val recommendedSets: Int = 3,
    val recommendedMinReps: Int = 8,
    val recommendedMaxReps: Int = 12,
    val recommendedRestSeconds: Int = 90
)

@Entity(
    tableName = "exercise_media",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["exerciseId"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["exerciseId"])]
)
data class ExerciseMediaEntity(
    @PrimaryKey(autoGenerate = true) val mediaId: Long = 0,
    val exerciseId: String,
    val mediaPath: String? = null,
    val mediaType: String = "placeholder",
    val licenseNote: String = "No external media bundled"
)

@Entity(
    tableName = "favorite_exercises",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["exerciseId"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class FavoriteExerciseEntity(
    @PrimaryKey val exerciseId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "workout_routines")
data class WorkoutRoutineEntity(
    @PrimaryKey(autoGenerate = true) val routineId: Long = 0,
    val accountId: Long = 0L,
    val remoteId: String = "",
    val name: String,
    val description: String = "",
    val goal: String = "Muscle Building",
    val splitType: SplitType = SplitType.CUSTOM,
    val schedulingMode: SchedulingMode = SchedulingMode.WEEKLY,
    val isTemplate: Boolean = false,
    val isAiGenerated: Boolean = false,
    val aiExplanation: String? = null,
    val syncState: SyncState = SyncState.PENDING_UPSERT,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "routine_days",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutRoutineEntity::class,
            parentColumns = ["routineId"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["routineId"]), Index(value = ["weekday"])]
)
data class RoutineDayEntity(
    @PrimaryKey(autoGenerate = true) val routineDayId: Long = 0,
    val routineId: Long,
    val weekday: Int? = null, // 1 = Monday .. 7 = Sunday
    val rotationPosition: Int = 0,
    val dayName: String,
    val isRestDay: Boolean = false
)

@Entity(
    tableName = "routine_exercises",
    foreignKeys = [
        ForeignKey(
            entity = RoutineDayEntity::class,
            parentColumns = ["routineDayId"],
            childColumns = ["routineDayId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["exerciseId"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["routineDayId"]), Index(value = ["exerciseId"])]
)
data class RoutineExerciseEntity(
    @PrimaryKey(autoGenerate = true) val routineExerciseId: Long = 0,
    val routineDayId: Long,
    val exerciseId: String,
    val orderIndex: Int,
    val targetSets: Int = 3,
    val minReps: Int = 8,
    val maxReps: Int = 12,
    val targetWeight: Double? = null,
    val targetDurationSeconds: Int? = null,
    val restSeconds: Int = 90,
    val notes: String = "",
    val progressionMethod: ProgressionMethod = ProgressionMethod.DOUBLE_PROGRESSION,
    val incrementWeightKg: Double = 2.5
)

@Entity(
    tableName = "exercise_set_templates",
    foreignKeys = [
        ForeignKey(
            entity = RoutineExerciseEntity::class,
            parentColumns = ["routineExerciseId"],
            childColumns = ["routineExerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["routineExerciseId"])]
)
data class ExerciseSetTemplateEntity(
    @PrimaryKey(autoGenerate = true) val templateSetId: Long = 0,
    val routineExerciseId: Long,
    val setNumber: Int,
    val setType: SetType = SetType.WORKING,
    val targetWeight: Double? = null,
    val targetReps: Int = 10,
    val targetDurationSeconds: Int? = null,
    val restSeconds: Int = 90
)

@Entity(
    tableName = "workout_sessions",
    indices = [Index(value = ["routineId"]), Index(value = ["sessionDate"]), Index(value = ["status"])]
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val sessionId: Long = 0,
    val accountId: Long = 0L,
    val remoteId: String = "",
    val routineId: Long? = null,
    val routineDayId: Long? = null,
    val title: String,
    val sessionDate: Long, // epoch millis
    val startedAt: Long,
    val finishedAt: Long? = null,
    val durationSeconds: Long = 0L,
    val status: SessionStatus = SessionStatus.IN_PROGRESS,
    val feedback: WorkoutFeedback? = null,
    val notes: String = "",
    val syncState: SyncState = SyncState.PENDING_UPSERT,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "session_exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["sessionId"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"]), Index(value = ["actualExerciseId"])]
)
data class SessionExerciseEntity(
    @PrimaryKey(autoGenerate = true) val sessionExerciseId: Long = 0,
    val sessionId: Long,
    val exerciseId: String,
    val actualExerciseId: String,
    val exerciseName: String,
    val orderIndex: Int,
    val targetSets: Int = 3,
    val minReps: Int = 8,
    val maxReps: Int = 12,
    val restSeconds: Int = 90,
    val incrementWeightKg: Double = 2.5,
    val notes: String = "",
    val completed: Boolean = false
)

@Entity(
    tableName = "logged_sets",
    foreignKeys = [
        ForeignKey(
            entity = SessionExerciseEntity::class,
            parentColumns = ["sessionExerciseId"],
            childColumns = ["sessionExerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionExerciseId"])]
)
data class LoggedSetEntity(
    @PrimaryKey(autoGenerate = true) val loggedSetId: Long = 0,
    val sessionExerciseId: Long,
    val setNumber: Int,
    val setType: SetType = SetType.WORKING,
    val weightKg: Double? = null,
    val reps: Int = 0,
    val durationSeconds: Int? = null,
    val leftReps: Int? = null,
    val rightReps: Int? = null,
    val restSeconds: Int = 90,
    val completed: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "personal_records",
    indices = [Index(value = ["exerciseId"]), Index(value = ["sessionId"])]
)
data class PersonalRecordEntity(
    @PrimaryKey(autoGenerate = true) val recordId: Long = 0,
    val exerciseId: String,
    val exerciseName: String,
    val sessionId: Long,
    val recordType: RecordType,
    val value: Double,
    val secondaryValue: Double? = null,
    val achievedAt: Long
)

@Entity(tableName = "progression_configs")
data class ProgressionConfigEntity(
    @PrimaryKey(autoGenerate = true) val configId: Long = 0,
    val exerciseId: String,
    val routineExerciseId: Long? = null,
    val progressionMethod: ProgressionMethod = ProgressionMethod.DOUBLE_PROGRESSION,
    val minReps: Int = 8,
    val maxReps: Int = 12,
    val targetSets: Int = 3,
    val incrementWeightKg: Double = 2.5
)

@Entity(tableName = "bodyweight_records")
data class BodyWeightRecordEntity(
    @PrimaryKey(autoGenerate = true) val recordId: Long = 0,
    val accountId: Long = 0L,
    val remoteId: String = "",
    val recordedAt: Long,
    val weightKg: Double,
    val note: String = "",
    val syncState: SyncState = SyncState.PENDING_UPSERT
)

@Entity(tableName = "progress_photos")
data class ProgressPhotoEntity(
    @PrimaryKey(autoGenerate = true) val photoId: Long = 0,
    val takenAt: Long,
    val localUri: String,
    val note: String = ""
)
