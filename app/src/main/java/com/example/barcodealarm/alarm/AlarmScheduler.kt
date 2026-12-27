package com.example.barcodealarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.barcodealarm.MainActivity

/**
 * Schedules and cancels exact wake-up alarms using Android's AlarmManager.
 *
 * We use setAlarmClock() because it is the highest-priority alarm API on Android:
 * - Bypasses Doze mode and idle restrictions
 * - Wakes the device reliably at the exact second
 * - Displays the system alarm icon in the status bar
 */
object AlarmScheduler {

    private const val REQUEST_CODE_ALARM = 1001
    private const val REQUEST_CODE_TEST = 1002
    private const val REQUEST_CODE_SHOW_APP = 1003

    /**
     * Schedules the user's real alarm for the next occurrence of [hour]:[minute].
     * Returns the trigger timestamp in milliseconds, or null if exact alarm permission is denied.
     */
    fun scheduleDailyAlarm(context: Context, hour: Int, minute: Int): Long? {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        if (!canScheduleExactAlarms(alarmManager)) return null

        val triggerAtMillis = AlarmMath.computeNextTriggerMillis(hour, minute)
        val alarmIntent = createReceiverPendingIntent(
            context = context,
            requestCode = REQUEST_CODE_ALARM,
            isTestAlarm = false
        )
        val showIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_SHOW_APP,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val clockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
        alarmManager.setAlarmClock(clockInfo, alarmIntent)
        return triggerAtMillis
    }

    /**
     * Schedules a quick test alarm [delaySeconds] from now so the user can test the
     * full lock-screen + loud sound + barcode unlock experience right away.
     */
    fun scheduleTestAlarm(context: Context, delaySeconds: Int = 5): Long? {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        if (!canScheduleExactAlarms(alarmManager)) return null

        val triggerAtMillis = System.currentTimeMillis() + (delaySeconds * 1000L)
        val alarmIntent = createReceiverPendingIntent(
            context = context,
            requestCode = REQUEST_CODE_TEST,
            isTestAlarm = true
        )
        val showIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_SHOW_APP,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val clockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
        alarmManager.setAlarmClock(clockInfo, alarmIntent)
        return triggerAtMillis
    }

    /**
     * Cancels any scheduled alarm.
     */
    fun cancelAlarm(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val alarmIntent = createReceiverPendingIntent(
            context = context,
            requestCode = REQUEST_CODE_ALARM,
            isTestAlarm = false
        )
        alarmManager.cancel(alarmIntent)
        alarmIntent.cancel()
    }

    private fun canScheduleExactAlarms(alarmManager: AlarmManager): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    private fun createReceiverPendingIntent(
        context: Context,
        requestCode: Int,
        isTestAlarm: Boolean
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER_ALARM
            putExtra(AlarmReceiver.EXTRA_IS_TEST_ALARM, isTestAlarm)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
