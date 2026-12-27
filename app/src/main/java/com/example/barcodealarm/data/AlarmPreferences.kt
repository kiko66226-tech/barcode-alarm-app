package com.example.barcodealarm.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Simple snapshot of everything saved for the user's barcode alarm.
 */
data class AlarmConfig(
    val hour: Int = 7,
    val minute: Int = 0,
    val isEnabled: Boolean = false,
    val triggerAtMillis: Long = 0L,
    val barcodeValue: String? = null,
    val barcodeFormat: String? = null
) {
    val hasBarcode: Boolean
        get() = !barcodeValue.isNullOrBlank()
}

/**
 * Stores alarm settings in SharedPreferences so they survive app restarts and device reboots.
 *
 * We use SharedPreferences here instead of Room/DataStore to keep the code beginner-friendly
 * and easy to follow in a single file.
 */
class AlarmPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AlarmConfig = AlarmConfig(
        hour = prefs.getInt(KEY_HOUR, 7),
        minute = prefs.getInt(KEY_MINUTE, 0),
        isEnabled = prefs.getBoolean(KEY_ENABLED, false),
        triggerAtMillis = prefs.getLong(KEY_TRIGGER_AT, 0L),
        barcodeValue = prefs.getString(KEY_BARCODE_VALUE, null),
        barcodeFormat = prefs.getString(KEY_BARCODE_FORMAT, null)
    )

    fun saveTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_HOUR, hour)
            .putInt(KEY_MINUTE, minute)
            .apply()
    }

    fun saveBarcode(value: String, format: String) {
        prefs.edit()
            .putString(KEY_BARCODE_VALUE, value.trim())
            .putString(KEY_BARCODE_FORMAT, format)
            .apply()
    }

    fun setEnabled(enabled: Boolean, triggerAtMillis: Long = 0L) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putLong(KEY_TRIGGER_AT, if (enabled) triggerAtMillis else 0L)
            .apply()
    }

    fun saveOriginalAlarmVolume(volume: Int) {
        if (!prefs.contains(KEY_ORIGINAL_VOLUME)) {
            prefs.edit().putInt(KEY_ORIGINAL_VOLUME, volume).apply()
        }
    }

    fun consumeOriginalAlarmVolume(): Int? {
        if (!prefs.contains(KEY_ORIGINAL_VOLUME)) return null
        val saved = prefs.getInt(KEY_ORIGINAL_VOLUME, -1)
        prefs.edit().remove(KEY_ORIGINAL_VOLUME).apply()
        return saved.takeIf { it >= 0 }
    }

    companion object {
        private const val PREFS_NAME = "barcode_alarm_prefs"
        private const val KEY_HOUR = "alarm_hour"
        private const val KEY_MINUTE = "alarm_minute"
        private const val KEY_ENABLED = "alarm_enabled"
        private const val KEY_TRIGGER_AT = "alarm_trigger_at"
        private const val KEY_BARCODE_VALUE = "barcode_value"
        private const val KEY_BARCODE_FORMAT = "barcode_format"
        private const val KEY_ORIGINAL_VOLUME = "original_alarm_volume"
    }
}
