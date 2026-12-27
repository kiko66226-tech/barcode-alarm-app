package com.example.barcodealarm.ui

import android.Manifest
import android.app.KeyguardManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.barcodealarm.alarm.AlarmMath
import com.example.barcodealarm.alarm.AlarmService
import com.example.barcodealarm.data.AlarmPreferences
import com.example.barcodealarm.ui.components.BarcodeScannerView
import com.example.barcodealarm.ui.theme.AlarmBackground
import com.example.barcodealarm.ui.theme.AlarmGreen
import com.example.barcodealarm.ui.theme.AlarmRed
import com.example.barcodealarm.ui.theme.AlarmRedDark
import com.example.barcodealarm.ui.theme.AlarmSurface
import com.example.barcodealarm.ui.theme.BarcodeAlarmTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Unstoppable full-screen alarm activity that wakes the locked screen and shows
 * a live barcode scanner immediately.
 *
 * There are intentionally NO dismiss or snooze buttons and the Back button is blocked.
 * The alarm only stops when the camera scans the exact barcode saved during setup.
 */
class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()
        hideSystemBars()

        val prefs = AlarmPreferences(this)
        val config = prefs.load()
        val isTestAlarm = intent.getBooleanExtra(AlarmService.EXTRA_IS_TEST_ALARM, false)

        setContent {
            BarcodeAlarmTheme {
                RingingAlarmScreen(
                    savedBarcode = config.barcodeValue.orEmpty(),
                    savedFormat = config.barcodeFormat ?: "Barcode",
                    isTestAlarm = isTestAlarm,
                    onUnlocked = {
                        AlarmService.stopAlarm(this)
                        finish()
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
    }

    private fun configureLockScreenBehavior() {
        // Apply window flags on all versions — critical for Android 7.1.1 (e.g. OPPO A71 / ColorOS 3.2)
        // and helpful alongside the Android 8.1+ APIs on some OEM ROMs.
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(KeyguardManager::class.java)
            keyguardManager.requestDismissKeyguard(this, null)
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

private enum class ScanFeedback {
    WAITING,
    WRONG_BARCODE,
    UNLOCKED
}

@Composable
private fun RingingAlarmScreen(
    savedBarcode: String,
    savedFormat: String,
    isTestAlarm: Boolean,
    onUnlocked: () -> Unit
) {
    // Block the hardware/gesture Back button so the alarm cannot be dismissed without scanning.
    BackHandler(enabled = true) { /* Intentionally blocked */ }

    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var scanFeedback by remember { mutableStateOf(ScanFeedback.WAITING) }
    var lastWrongValue by remember { mutableStateOf<String?>(null) }
    var currentTime by remember { mutableStateOf(formatNow()) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    // Keep the displayed clock updated every second.
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = formatNow()
            delay(1000L)
        }
    }

    // Reset "wrong barcode" banner after 2.5 seconds so the user sees fresh feedback on retry.
    LaunchedEffect(scanFeedback, lastWrongValue) {
        if (scanFeedback == ScanFeedback.WRONG_BARCODE) {
            delay(2500L)
            scanFeedback = ScanFeedback.WAITING
        } else if (scanFeedback == ScanFeedback.UNLOCKED) {
            delay(650L)
            onUnlocked()
        }
    }

    // Pulsing red alert header background.
    val pulse = rememberInfiniteTransition(label = "alarm_pulse")
    val headerColor by pulse.animateColor(
        initialValue = AlarmRedDark,
        targetValue = AlarmRed,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "header_color"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AlarmBackground)
    ) {
        // Urgent pulsing top banner — NO dismiss or snooze button anywhere.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (scanFeedback == ScanFeedback.UNLOCKED) AlarmGreen else headerColor)
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        scanFeedback == ScanFeedback.UNLOCKED -> "ALARM UNLOCKED!"
                        isTestAlarm -> "TEST ALARM RINGING"
                        else -> "WAKE UP!"
                    },
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = currentTime,
                color = Color.White,
                fontSize = 42.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Live Camera Barcode Unlock Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (hasCameraPermission) {
                val frameColor = when (scanFeedback) {
                    ScanFeedback.WAITING -> Color.White
                    ScanFeedback.WRONG_BARCODE -> AlarmRed
                    ScanFeedback.UNLOCKED -> AlarmGreen
                }

                BarcodeScannerView(
                    modifier = Modifier.fillMaxSize(),
                    frameColor = frameColor,
                    onBarcodeScanned = { scannedValue, _ ->
                        if (scanFeedback == ScanFeedback.UNLOCKED) return@BarcodeScannerView

                        if (AlarmMath.isExactBarcodeMatch(savedBarcode, scannedValue)) {
                            scanFeedback = ScanFeedback.UNLOCKED
                        } else {
                            lastWrongValue = scannedValue
                            scanFeedback = ScanFeedback.WRONG_BARCODE
                        }
                    }
                )
            } else {
                // Safety fallback if the user revoked Camera permission after setting the alarm.
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = AlarmRed,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Camera permission is needed to scan your barcode and stop the alarm.",
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = AlarmRed)
                    ) {
                        Text("Allow Camera to Scan")
                    }
                }
            }
        }

        // Bottom status card showing exact barcode key & live scan feedback.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AlarmSurface)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val (bannerIcon, bannerColor, bannerText) = when (scanFeedback) {
                ScanFeedback.WAITING -> Triple(
                    Icons.Default.QrCodeScanner,
                    Color.White,
                    "Scan your saved $savedFormat to stop the alarm"
                )
                ScanFeedback.WRONG_BARCODE -> Triple(
                    Icons.Default.ErrorOutline,
                    AlarmRed,
                    "Wrong barcode (${lastWrongValue.orEmpty()})! Keep scanning."
                )
                ScanFeedback.UNLOCKED -> Triple(
                    Icons.Default.CheckCircle,
                    AlarmGreen,
                    "Exact match! Stopping alarm..."
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = bannerIcon,
                    contentDescription = null,
                    tint = bannerColor,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = bannerText,
                    color = bannerColor,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Key: $savedBarcode",
                fontFamily = FontFamily.Monospace,
                color = Color(0xFF94A3B8),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private fun formatNow(): String {
    return SimpleDateFormat("h:mm:ss a", Locale.US).format(Date())
}
