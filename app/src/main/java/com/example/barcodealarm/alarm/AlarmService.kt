package com.example.barcodealarm.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.barcodealarm.R
import com.example.barcodealarm.data.AlarmPreferences
import com.example.barcodealarm.ui.AlarmActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground Service that keeps the alarm ringing loudly and continuously until
 * the user scans the exact saved barcode.
 *
 * Key behaviors:
 * 1. Acquires a WakeLock so the CPU stays awake.
 * 2. Posts an urgent full-screen intent notification that wakes the locked screen.
 * 3. Forces STREAM_ALARM to maximum volume and uses USAGE_ALARM to bypass silent mode.
 * 4. Loops a loud alarm sound and strong vibration pattern.
 */
class AlarmService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    // Stored as Any? so Android 7.1.1 (API 25) never eagerly resolves API 26 AudioFocusRequest.
    private var audioFocusRequest: Any? = null
    private val legacyAudioFocusListener =
        AudioManager.OnAudioFocusChangeListener { /* Keep ringing regardless of focus changes */ }
    private var isTestAlarm: Boolean = false

    private lateinit var audioManager: AudioManager
    private lateinit var prefs: AlarmPreferences

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AudioManager::class.java)
        prefs = AlarmPreferences(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALARM -> {
                stopAlarmAndShutdown()
                return START_NOT_STICKY
            }

            ACTION_START_ALARM, null -> {
                isTestAlarm = intent?.getBooleanExtra(EXTRA_IS_TEST_ALARM, false) ?: false
                startForegroundWithAlarmNotification()
                if (!_isRinging.value) {
                    startRinging()
                }
                launchAlarmScreen()
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        releaseAlarmResources()
        super.onDestroy()
    }

    private fun startForegroundWithAlarmNotification() {
        val fullScreenIntent = Intent(this, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_IS_TEST_ALARM, isTestAlarm)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            REQUEST_CODE_FULL_SCREEN,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alarm_launcher)
            .setContentTitle(if (isTestAlarm) "Test Alarm Ringing" else "Wake Up!")
            .setContentText("Scan your saved barcode to stop the alarm.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            // On Android 7.x there are no NotificationChannels, so silence the notification itself
            // because MediaPlayer and Vibrator drive the looping alarm directly.
            notificationBuilder.setSound(null).setVibrate(null)
        }

        val notification: Notification = notificationBuilder.build()

        val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }

        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, foregroundServiceType)
    }

    private fun startRinging() {
        _isRinging.value = true
        acquireWakeLock()
        boostAlarmVolume()
        requestAlarmAudioFocus()
        startLoopingAlarmSound()
        startVibration()
    }

    private fun acquireWakeLock() {
        val powerManager = getSystemService(PowerManager::class.java)
        if (wakeLock?.isHeld == true) return
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "BarcodeAlarm::AlarmWakeLock"
        ).apply {
            setReferenceCounted(false)
            // Safety timeout (30 minutes) so we never leak a wakelock forever.
            acquire(30 * 60 * 1000L)
        }
    }

    private fun boostAlarmVolume() {
        try {
            val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            prefs.saveOriginalAlarmVolume(currentVolume)
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxVolume, 0)
        } catch (_: SecurityException) {
            // Some OEM Do Not Disturb policies may reject volume changes,
            // but USAGE_ALARM playback still runs at the allowed alarm stream level.
        }
    }

    private fun restoreAlarmVolume() {
        val original = prefs.consumeOriginalAlarmVolume() ?: return
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, original, 0)
        } catch (_: SecurityException) {
            // Ignore if DND policy prevents restoring volume.
        }
    }

    private fun requestAlarmAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(alarmAudioAttributes())
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener(legacyAudioFocusListener)
                .build()
            audioFocusRequest = request
            audioManager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                legacyAudioFocusListener,
                AudioManager.STREAM_ALARM,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE
            )
        }
    }

    private fun startLoopingAlarmSound() {
        val alarmUri = resolveAlarmUri() ?: return
        try {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(alarmAudioAttributes())
                setDataSource(applicationContext, alarmUri)
                isLooping = true
                setVolume(1.0f, 1.0f)
                prepare()
                start()
            }
        } catch (_: Exception) {
            // Fallback to default notification tone if the selected URI fails to open.
            val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            if (fallbackUri != null && fallbackUri != alarmUri) {
                try {
                    mediaPlayer?.release()
                    mediaPlayer = MediaPlayer().apply {
                        setAudioAttributes(alarmAudioAttributes())
                        setDataSource(applicationContext, fallbackUri)
                        isLooping = true
                        setVolume(1.0f, 1.0f)
                        prepare()
                        start()
                    }
                } catch (_: Exception) {
                    // Vibration and full-screen UI still run even if audio hardware is unavailable.
                }
            }
        }
    }

    private fun resolveAlarmUri(): Uri? {
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }

    private fun alarmAudioAttributes(): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    private fun startVibration() {
        val deviceVibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator = deviceVibrator

        if (!deviceVibrator.hasVibrator()) return

        // Strong repeating pattern: wait 0ms, buzz 800ms, pause 350ms, buzz 800ms, pause 500ms
        val pattern = longArrayOf(0L, 800L, 350L, 800L, 500L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val effect = VibrationEffect.createWaveform(pattern, 0)
            val vibrationAttributes = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM)
            deviceVibrator.vibrate(effect, vibrationAttributes)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = VibrationEffect.createWaveform(pattern, 0)
            @Suppress("DEPRECATION")
            deviceVibrator.vibrate(effect, alarmAudioAttributes())
        } else {
            @Suppress("DEPRECATION")
            deviceVibrator.vibrate(pattern, 0, alarmAudioAttributes())
        }
    }

    private fun launchAlarmScreen() {
        val screenIntent = Intent(this, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_IS_TEST_ALARM, isTestAlarm)
        }
        try {
            startActivity(screenIntent)
        } catch (_: Exception) {
            // If Android blocks direct launch from background, the full-screen intent notification handles it.
        }
    }

    private fun stopAlarmAndShutdown() {
        // Turn off the scheduled alarm only if this wasn't a quick 5-second test alarm.
        if (!isTestAlarm) {
            prefs.setEnabled(false, 0L)
        }
        releaseAlarmResources()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releaseAlarmResources() {
        _isRinging.value = false

        try {
            mediaPlayer?.stop()
        } catch (_: IllegalStateException) {
            // Already stopped
        }
        mediaPlayer?.release()
        mediaPlayer = null

        vibrator?.cancel()
        vibrator = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            (audioFocusRequest as? AudioFocusRequest)?.let {
                audioManager.abandonAudioFocusRequest(it)
            }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(legacyAudioFocusListener)
        }
        audioFocusRequest = null

        restoreAlarmVolume()

        wakeLock?.let {
            if (it.isHeld) it.release()
        }
        wakeLock = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.alarm_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.alarm_channel_description)
                // Disable notification sound because MediaPlayer plays the looping full-volume alarm.
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val ACTION_START_ALARM = "com.example.barcodealarm.ACTION_START_ALARM"
        const val ACTION_STOP_ALARM = "com.example.barcodealarm.ACTION_STOP_ALARM"
        const val EXTRA_IS_TEST_ALARM = "extra_is_test_alarm"

        private const val CHANNEL_ID = "barcode_alarm_ringing_channel"
        private const val NOTIFICATION_ID = 4201
        private const val REQUEST_CODE_FULL_SCREEN = 4202

        private val _isRinging = MutableStateFlow(false)
        val isRinging: StateFlow<Boolean> = _isRinging.asStateFlow()

        fun stopAlarm(context: Context) {
            val intent = Intent(context, AlarmService::class.java).apply {
                action = ACTION_STOP_ALARM
            }
            context.startService(intent)
        }
    }
}
