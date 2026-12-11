package com.aurafit.app

import android.app.Application
import android.content.Context
import com.aurafit.app.ai.AIRepository
import com.aurafit.app.ai.GeminiService
import com.aurafit.app.core.ConnectivityObserver
import com.aurafit.app.data.backup.BackupManager
import com.aurafit.app.data.database.AuraFitDatabase
import com.aurafit.app.data.importdata.DemoDataSeeder
import com.aurafit.app.data.importdata.ExerciseSeeder
import com.aurafit.app.data.preferences.SettingsRepository
import com.aurafit.app.data.repository.AuthRepository
import com.aurafit.app.data.repository.ExerciseRepository
import com.aurafit.app.data.repository.NutritionRepository
import com.aurafit.app.data.repository.RoutineRepository
import com.aurafit.app.data.repository.SessionRepository
import com.aurafit.app.data.sync.SyncRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    val database: AuraFitDatabase = AuraFitDatabase.build(context)
    val connectivityObserver: ConnectivityObserver = ConnectivityObserver(context)
    val settingsRepository: SettingsRepository = SettingsRepository(context)
    val authRepository: AuthRepository = AuthRepository(database.accountDao(), settingsRepository)
    val exerciseRepository: ExerciseRepository = ExerciseRepository(database.exerciseDao())
    val routineRepository: RoutineRepository = RoutineRepository(database.routineDao())
    val sessionRepository: SessionRepository = SessionRepository(
        sessionDao = database.sessionDao(),
        routineDao = database.routineDao(),
        progressDao = database.progressDao()
    )
    val nutritionRepository: NutritionRepository = NutritionRepository(database.nutritionDao())
    val aiRepository: AIRepository = AIRepository(
        geminiService = GeminiService(),
        exerciseRepository = exerciseRepository,
        sessionDao = database.sessionDao(),
        settingsRepository = settingsRepository,
        connectivityObserver = connectivityObserver
    )
    val backupManager: BackupManager = BackupManager(database)
    val demoDataSeeder: DemoDataSeeder = DemoDataSeeder(database, routineRepository)
    val syncRepository: SyncRepository = SyncRepository(context, database, settingsRepository)
    val seeder: ExerciseSeeder = ExerciseSeeder(context, database)
}

class AuraFitApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isSeeded = MutableStateFlow(false)
    val isSeeded: StateFlow<Boolean> = _isSeeded.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.syncRepository.schedulePeriodicSync()
        appScope.launch {
            runCatching { container.seeder.seedIfNeeded() }
            _isSeeded.value = true
        }
    }
}
