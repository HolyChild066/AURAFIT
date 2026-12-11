package com.aurafit.app.data.repository

import com.aurafit.app.data.database.dao.ExerciseDao
import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.database.entities.ExerciseEntity
import com.aurafit.app.data.database.entities.ExerciseType
import com.aurafit.app.data.database.entities.FavoriteExerciseEntity
import com.aurafit.app.data.database.entities.MuscleGroup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

class ExerciseRepository(private val dao: ExerciseDao) {

    fun searchExercises(
        query: String,
        muscleGroup: MuscleGroup?,
        equipment: EquipmentType?,
        exerciseType: ExerciseType?,
        favoritesOnly: Boolean
    ): Flow<List<ExerciseEntity>> = dao.searchExercises(
        query = query.trim(),
        muscleGroup = muscleGroup,
        equipment = equipment,
        exerciseType = exerciseType,
        favoritesOnly = favoritesOnly
    )

    fun observeExercise(exerciseId: String): Flow<ExerciseEntity?> = dao.observeById(exerciseId)

    suspend fun getExercise(exerciseId: String): ExerciseEntity? = dao.getById(exerciseId)

    suspend fun getExercisesByIds(ids: List<String>): Map<String, ExerciseEntity> =
        if (ids.isEmpty()) emptyMap() else dao.getByIds(ids).associateBy { it.exerciseId }

    suspend fun findAlternatives(exercise: ExerciseEntity): List<ExerciseEntity> =
        dao.findAlternatives(exercise.muscleGroup, exercise.equipment, exercise.exerciseId)

    /**
     * Stratified retrieval across all 6 muscle groups + user favorites so neither Gemini AI
     * nor the Offline Smart Engine suffers from alphabetical A-B starvation.
     */
    suspend fun getCandidatesForAi(equipment: List<EquipmentType>): List<ExerciseEntity> {
        val list = equipment.ifEmpty { EquipmentType.entries }
        val pool = LinkedHashMap<String, ExerciseEntity>()
        // Always include matching favorites first
        dao.getFavoriteExercises()
            .filter { it.equipment in list }
            .forEach { pool[it.exerciseId] = it }
        // Pull ~28 balanced exercises per muscle group (168+ total across all 6 groups)
        MuscleGroup.entries.forEach { mg ->
            dao.getStratifiedCandidatesByMuscle(mg, list, limit = 28)
                .forEach { pool.putIfAbsent(it.exerciseId, it) }
        }
        if (pool.size < 30) {
            dao.getCandidateExercisesForAi(list, limit = 160)
                .forEach { pool.putIfAbsent(it.exerciseId, it) }
        }
        return pool.values.toList()
    }

    suspend fun getFavoriteExercises(): List<ExerciseEntity> = dao.getFavoriteExercises()

    fun observeFavoriteIds(): Flow<List<String>> = dao.observeFavoriteIds()

    fun isFavorite(exerciseId: String): Flow<Boolean> = dao.isFavorite(exerciseId)

    suspend fun toggleFavorite(exerciseId: String) {
        if (dao.isFavorite(exerciseId).first()) {
            dao.removeFavorite(exerciseId)
        } else {
            dao.addFavorite(FavoriteExerciseEntity(exerciseId))
        }
    }

    suspend fun createCustomExercise(
        name: String,
        description: String,
        muscleGroup: MuscleGroup,
        equipment: EquipmentType,
        exerciseType: ExerciseType,
        instructions: List<String>
    ): ExerciseEntity {
        val entity = ExerciseEntity(
            exerciseId = "custom_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            description = description.trim(),
            muscleGroup = muscleGroup,
            primaryMuscles = listOf(muscleGroup.label),
            secondaryMuscles = emptyList(),
            equipment = equipment,
            equipmentRaw = equipment.label,
            exerciseType = exerciseType,
            instructions = instructions.filter { it.isNotBlank() },
            isCustom = true,
            source = "custom",
            attribution = "User-created exercise"
        )
        dao.insert(entity)
        return entity
    }

    suspend fun totalCount(): Int = dao.count()
}
