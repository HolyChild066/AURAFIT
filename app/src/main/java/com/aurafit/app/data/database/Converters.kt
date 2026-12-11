package com.aurafit.app.data.database

import androidx.room.TypeConverter
import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.database.entities.ExerciseType
import com.aurafit.app.data.database.entities.MealSlot
import com.aurafit.app.data.database.entities.MuscleGroup
import com.aurafit.app.data.database.entities.ProgressionMethod
import com.aurafit.app.data.database.entities.RecordType
import com.aurafit.app.data.database.entities.SchedulingMode
import com.aurafit.app.data.database.entities.SessionStatus
import com.aurafit.app.data.database.entities.SetType
import com.aurafit.app.data.database.entities.SplitType
import com.aurafit.app.data.database.entities.SyncState
import com.aurafit.app.data.database.entities.WorkoutFeedback
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AuraConverters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromStringList(list: List<String>): String = json.encodeToString(list)

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isBlank()) emptyList() else runCatching { json.decodeFromString<List<String>>(value) }.getOrDefault(emptyList())

    @TypeConverter
    fun fromEquipmentList(list: List<EquipmentType>): String = list.joinToString(",") { it.name }

    @TypeConverter
    fun toEquipmentList(value: String): List<EquipmentType> =
        if (value.isBlank()) emptyList() else value.split(",").mapNotNull { runCatching { EquipmentType.valueOf(it) }.getOrNull() }

    @TypeConverter fun fromMuscleGroup(v: MuscleGroup): String = v.name
    @TypeConverter fun toMuscleGroup(v: String): MuscleGroup = MuscleGroup.valueOf(v)

    @TypeConverter fun fromEquipmentType(v: EquipmentType): String = v.name
    @TypeConverter fun toEquipmentType(v: String): EquipmentType = EquipmentType.valueOf(v)

    @TypeConverter fun fromExerciseType(v: ExerciseType): String = v.name
    @TypeConverter fun toExerciseType(v: String): ExerciseType = ExerciseType.valueOf(v)

    @TypeConverter fun fromSetType(v: SetType): String = v.name
    @TypeConverter fun toSetType(v: String): SetType = SetType.valueOf(v)

    @TypeConverter fun fromSplitType(v: SplitType): String = v.name
    @TypeConverter fun toSplitType(v: String): SplitType = SplitType.valueOf(v)

    @TypeConverter fun fromSchedulingMode(v: SchedulingMode): String = v.name
    @TypeConverter fun toSchedulingMode(v: String): SchedulingMode = SchedulingMode.valueOf(v)

    @TypeConverter fun fromSessionStatus(v: SessionStatus): String = v.name
    @TypeConverter fun toSessionStatus(v: String): SessionStatus = SessionStatus.valueOf(v)

    @TypeConverter fun fromWorkoutFeedback(v: WorkoutFeedback?): String? = v?.name
    @TypeConverter fun toWorkoutFeedback(v: String?): WorkoutFeedback? = v?.let { WorkoutFeedback.valueOf(it) }

    @TypeConverter fun fromProgressionMethod(v: ProgressionMethod): String = v.name
    @TypeConverter fun toProgressionMethod(v: String): ProgressionMethod = ProgressionMethod.valueOf(v)

    @TypeConverter fun fromRecordType(v: RecordType): String = v.name
    @TypeConverter fun toRecordType(v: String): RecordType = RecordType.valueOf(v)

    @TypeConverter fun fromSyncState(v: SyncState): String = v.name
    @TypeConverter fun toSyncState(v: String): SyncState = runCatching { SyncState.valueOf(v) }.getOrDefault(SyncState.PENDING_UPSERT)

    @TypeConverter fun fromMealSlot(v: MealSlot): String = v.name
    @TypeConverter fun toMealSlot(v: String): MealSlot = runCatching { MealSlot.valueOf(v) }.getOrDefault(MealSlot.SNACK)
}
