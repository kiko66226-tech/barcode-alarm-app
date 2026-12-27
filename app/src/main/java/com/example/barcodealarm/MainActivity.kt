package com.example.barcodealarm

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.barcodealarm.alarm.AlarmService
import com.example.barcodealarm.ui.AlarmActivity
import com.example.barcodealarm.ui.SetupScreen
import com.example.barcodealarm.ui.theme.BarcodeAlarmTheme

/**
 * App launcher entry point. Shows the setup screen — or redirects immediately
 * to the ringing alarm screen if an alarm is currently going off.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        redirectIfRinging()

        setContent {
            BarcodeAlarmTheme {
                SetupScreen()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        redirectIfRinging()
    }

    private fun redirectIfRinging() {
        if (AlarmService.isRinging.value) {
            val intent = Intent(this, AlarmActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
        }
    }
}
