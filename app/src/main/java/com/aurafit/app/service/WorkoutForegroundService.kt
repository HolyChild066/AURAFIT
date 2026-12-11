package com.aurafit.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.aurafit.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GlobalRestState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val remainingSeconds: Int = 0,
    val totalSeconds: Int = 90,
    val exerciseName: String = ""
)

/**
 * Foreground service so the gym rest timer continues counting reliably even when
 * the phone screen is locked or the user switches apps, with notification controls.
 */
class WorkoutForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        RestTimerAlertHelper.ensureChannels(this)
        when (intent?.action) {
            ACTION_START -> {
                val seconds = intent.getIntExtra(EXTRA_SECONDS, 90).coerceIn(1, 600)
                val name = intent.getStringExtra(EXTRA_EXERCISE).orEmpty().ifBlank { "Workout" }
                _restState.value = GlobalRestState(
                    isActive = true,
                    isPaused = false,
                    remainingSeconds = seconds,
                    totalSeconds = seconds,
                    exerciseName = name
                )
                startForeground(RestTimerAlertHelper.NOTIFICATION_ONGOING_ID, buildOngoingNotification(_restState.value))
                startTicker()
            }

            ACTION_PAUSE -> {
                tickJob?.cancel()
                val cur = _restState.value
                if (cur.isActive) {
                    _restState.value = cur.copy(isPaused = true)
                    updateOngoingNotification(_restState.value)
                }
            }

            ACTION_RESUME -> {
                val cur = _restState.value
                if (cur.isActive && cur.isPaused) {
                    _restState.value = cur.copy(isPaused = false)
                    updateOngoingNotification(_restState.value)
                    startTicker()
                }
            }

            ACTION_ADJUST -> {
                val delta = intent.getIntExtra(EXTRA_DELTA, 15)
                val cur = _restState.value
                if (cur.isActive) {
                    val next = (cur.remainingSeconds + delta).coerceIn(0, 600)
                    if (next == 0) {
                        finishRest()
                    } else {
                        _restState.value = cur.copy(
                            remainingSeconds = next,
                            totalSeconds = maxOf(cur.totalSeconds, next)
                        )
                        updateOngoingNotification(_restState.value)
                    }
                }
            }

            ACTION_SKIP -> {
                tickJob?.cancel()
                _restState.value = GlobalRestState()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (_restState.value.isActive && !_restState.value.isPaused && _restState.value.remainingSeconds > 0) {
                delay(1000L)
                val cur = _restState.value
                val next = cur.remainingSeconds - 1
                if (next <= 0) {
                    finishRest()
                } else {
                    _restState.value = cur.copy(remainingSeconds = next)
                    updateOngoingNotification(_restState.value)
                }
            }
        }
    }

    private fun finishRest() {
        tickJob?.cancel()
        val exName = _restState.value.exerciseName
        _restState.value = GlobalRestState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        RestTimerAlertHelper.notifyRestFinished(this, exName)
        stopSelf()
    }

    private fun updateOngoingNotification(state: GlobalRestState) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(RestTimerAlertHelper.NOTIFICATION_ONGOING_ID, buildOngoingNotification(state))
    }

    private fun buildOngoingNotification(state: GlobalRestState): Notification {
        val mins = state.remainingSeconds / 60
        val secs = state.remainingSeconds % 60
        val timeText = "%02d:%02d".format(mins, secs)

        val openPi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val add15Pi = PendingIntent.getService(
            this,
            1,
            Intent(this, WorkoutForegroundService::class.java).apply {
                action = ACTION_ADJUST
                putExtra(EXTRA_DELTA, 15)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val skipPi = PendingIntent.getService(
            this,
            2,
            Intent(this, WorkoutForegroundService::class.java).apply { action = ACTION_SKIP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, RestTimerAlertHelper.CHANNEL_TIMER_ONGOING)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (state.isPaused) "Rest Paused · $timeText" else "Resting · $timeText")
            .setContentText(state.exerciseName)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPi)
            .addAction(0, "+15s", add15Pi)
            .addAction(0, "Skip", skipPi)
            .build()
    }

    override fun onDestroy() {
        tickJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.aurafit.app.REST_START"
        const val ACTION_PAUSE = "com.aurafit.app.REST_PAUSE"
        const val ACTION_RESUME = "com.aurafit.app.REST_RESUME"
        const val ACTION_ADJUST = "com.aurafit.app.REST_ADJUST"
        const val ACTION_SKIP = "com.aurafit.app.REST_SKIP"
        const val EXTRA_SECONDS = "seconds"
        const val EXTRA_DELTA = "delta"
        const val EXTRA_EXERCISE = "exercise"

        private val _restState = MutableStateFlow(GlobalRestState())
        val restState: StateFlow<GlobalRestState> = _restState.asStateFlow()

        fun startRest(context: Context, seconds: Int, exerciseName: String) {
            val intent = Intent(context, WorkoutForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SECONDS, seconds)
                putExtra(EXTRA_EXERCISE, exerciseName)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun sendAction(context: Context, action: String, delta: Int = 0) {
            val intent = Intent(context, WorkoutForegroundService::class.java).apply {
                this.action = action
                if (delta != 0) putExtra(EXTRA_DELTA, delta)
            }
            runCatching { context.startService(intent) }
        }
    }
}
