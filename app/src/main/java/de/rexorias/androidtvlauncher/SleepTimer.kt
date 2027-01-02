package de.rexorias.androidtvlauncher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class SleepTimer(private val context: Context) {
    private val prefs = context.getSharedPreferences("launcher_sleep_timer", Context.MODE_PRIVATE)

    fun start(minutes: Int): Boolean {
        if (minutes !in 1..220) return false
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        val deadline = System.currentTimeMillis() + minutes * 60_000L
        val pendingIntent = pendingIntent()
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, deadline, pendingIntent)
            }
            prefs.edit().putLong(KEY_DEADLINE, deadline).putBoolean(KEY_EXPIRED, false).apply()
            true
        } catch (_: SecurityException) {
            alarmManager.cancel(pendingIntent)
            false
        }
    }

    fun cancel() {
        context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent())
        prefs.edit().remove(KEY_DEADLINE).putBoolean(KEY_EXPIRED, false).apply()
    }

    fun remainingMillis(): Long {
        val deadline = prefs.getLong(KEY_DEADLINE, 0L)
        return (deadline - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    fun isRunning(): Boolean = remainingMillis() > 0L
    fun hasExpired(): Boolean = prefs.getBoolean(KEY_EXPIRED, false)

    private fun pendingIntent(): PendingIntent {
        val intent = Intent(context, SleepTimerReceiver::class.java)
        return PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val KEY_DEADLINE = "deadline"
        private const val KEY_EXPIRED = "expired"
        private const val REQUEST_CODE = 7812
    }
}

class SleepTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        context.getSharedPreferences("launcher_sleep_timer", Context.MODE_PRIVATE)
            .edit().remove("deadline").putBoolean("expired", true).apply()
        // Power-off is intentionally not attempted here. A tested device capability
        // must be connected before expiry can request TV standby.
    }
}
