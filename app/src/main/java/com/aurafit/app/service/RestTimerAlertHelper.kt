package com.aurafit.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.aurafit.app.MainActivity

object RestTimerAlertHelper {
    const val CHANNEL_TIMER_ONGOING = "aurafit_rest_ongoing"
    const val CHANNEL_TIMER_DONE = "aurafit_rest_done"
    const val NOTIFICATION_ONGOING_ID = 4101
    const val NOTIFICATION_DONE_ID = 4102

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ongoing = NotificationChannel(
            CHANNEL_TIMER_ONGOING,
            "Active Rest Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live countdown while resting between sets"
            setShowBadge(false)
        }
        val done = NotificationChannel(
            CHANNEL_TIMER_DONE,
            "Rest Complete Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alert when your rest timer reaches zero"
            enableVibration(true)
        }
        nm.createNotificationChannel(ongoing)
        nm.createNotificationChannel(done)
    }

    fun vibrateRestComplete(context: Context) {
        runCatching {
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 220, 120, 280), -1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                v.vibrate(effect)
            }
        }
    }

    fun notifyRestFinished(context: Context, exerciseName: String) {
        ensureChannels(context)
        vibrateRestComplete(context)
        runCatching {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_TIMER_DONE)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Rest Complete — Next Set Ready")
                .setContentText("Time to hit your next set of $exerciseName")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_DONE_ID, notification)
        }
    }
}
