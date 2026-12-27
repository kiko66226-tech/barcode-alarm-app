package com.example.barcodealarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.barcodealarm.data.AlarmPreferences

/**
 * Receives exact alarm triggers from AlarmManager as well as system events
 * (device reboot, time change, timezone change) to reschedule an active alarm.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TRIGGER_ALARM -> {
                val isTestAlarm = intent.getBooleanExtra(EXTRA_IS_TEST_ALARM, false)
                val serviceIntent = Intent(context, AlarmService::class.java).apply {
                    action = AlarmService.ACTION_START_ALARM
                    putExtra(AlarmService.EXTRA_IS_TEST_ALARM, isTestAlarm)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            }

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val prefs = AlarmPreferences(context)
                val config = prefs.load()
                if (config.isEnabled && config.hasBarcode) {
                    val triggerAt = AlarmScheduler.scheduleDailyAlarm(context, config.hour, config.minute)
                    if (triggerAt != null) {
                        prefs.setEnabled(true, triggerAt)
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.example.barcodealarm.ACTION_TRIGGER_ALARM"
        const val EXTRA_IS_TEST_ALARM = "extra_is_test_alarm"
    }
}
