package com.example.barcodealarm.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.barcodealarm.alarm.AlarmMath
import com.example.barcodealarm.alarm.AlarmScheduler
import com.example.barcodealarm.alarm.PermissionHelper
import com.example.barcodealarm.data.AlarmPreferences
import com.example.barcodealarm.ui.components.BarcodeScannerView
import com.example.barcodealarm.ui.theme.AlarmAmber
import com.example.barcodealarm.ui.theme.AlarmBackground
import com.example.barcodealarm.ui.theme.AlarmGreen
import com.example.barcodealarm.ui.theme.AlarmRed
import com.example.barcodealarm.ui.theme.AlarmSurface
import com.example.barcodealarm.ui.theme.AlarmSurfaceVariant
import com.example.barcodealarm.ui.theme.AlarmTextSecondary
import kotlinx.coroutines.launch

/**
 * Main setup screen where the user:
 * 1. Picks an alarm time.
 * 2. Scans any product barcode or QR code as their "wake-up key".
 * 3. Grants required Android alarm/battery/camera permissions with one tap each.
 * 4. Turns the unstoppable alarm on (or runs a 5-second test alarm).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen() {
    val context = LocalContext.current
    val prefs = remember { AlarmPreferences(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(prefs.load()) }
    var permissions by remember { mutableStateOf(PermissionHelper.checkAll(context)) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showScannerDialog by remember { mutableStateOf(false) }
    var openScannerAfterCameraPermission by remember { mutableStateOf(false) }

    // Refresh permission badges every time the user returns from Android Settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissions = PermissionHelper.checkAll(context)
        config = prefs.load()
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissions = PermissionHelper.checkAll(context)
        if (granted && openScannerAfterCameraPermission) {
            showScannerDialog = true
        } else if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar("Camera permission is required to scan barcodes.")
            }
        }
        openScannerAfterCameraPermission = false
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissions = PermissionHelper.checkAll(context)
    }

    fun requestCameraAndScan() {
        if (permissions.cameraGranted) {
            showScannerDialog = true
        } else {
            openScannerAfterCameraPermission = true
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        containerColor = AlarmBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = null,
                    tint = AlarmRed,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Barcode Alarm",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "No snooze. Scan your wake-up key to stop.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AlarmTextSecondary
                    )
                }
            }

            // 1. Alarm Time Card
            Card(
                colors = CardDefaults.cardColors(containerColor = AlarmSurface),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showTimePicker = true }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StatusPill(
                        text = if (config.isEnabled && config.triggerAtMillis > 0L) {
                            "Armed • ${AlarmMath.formatCountdown(config.triggerAtMillis)}"
                        } else {
                            "Alarm Off • Tap time to change"
                        },
                        isActive = config.isEnabled
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = AlarmMath.formatTime12Hour(config.hour, config.minute),
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (config.isEnabled) Color.White else AlarmTextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = { showTimePicker = true }) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pick Alarm Time")
                    }
                }
            }

            // 2. Wake-Up Key (Barcode / QR) Card
            Card(
                colors = CardDefaults.cardColors(containerColor = AlarmSurface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = null,
                            tint = if (config.hasBarcode) AlarmGreen else AlarmAmber
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Wake-Up Key",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (config.hasBarcode) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AlarmSurfaceVariant)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "Saved ${config.barcodeFormat ?: "Barcode"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlarmGreen
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = config.barcodeValue.orEmpty(),
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Text(
                            text = "Scan any product barcode (toothpaste, coffee jar, book) or QR code that you want to use to turn off the alarm.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AlarmTextSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { requestCameraAndScan() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (config.hasBarcode) AlarmSurfaceVariant else AlarmRed,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (config.hasBarcode) "Rescan Wake-Up Barcode" else "Scan Barcode / QR Code")
                    }
                }
            }

            // 3. Arm / Disarm Alarm Buttons
            Button(
                onClick = {
                    if (config.isEnabled) {
                        AlarmScheduler.cancelAlarm(context)
                        prefs.setEnabled(false, 0L)
                        config = prefs.load()
                        scope.launch { snackbarHostState.showSnackbar("Alarm turned off.") }
                    } else {
                        when {
                            !config.hasBarcode -> {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Scan a barcode wake-up key first.")
                                }
                            }
                            !permissions.cameraGranted -> {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Grant Camera permission first so you can unlock the alarm.")
                                }
                            }
                            !permissions.exactAlarmGranted -> {
                                PermissionHelper.openExactAlarmSettings(context)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Please allow Exact Alarms and tap Turn On again.")
                                }
                            }
                            else -> {
                                val triggerAt = AlarmScheduler.scheduleDailyAlarm(
                                    context,
                                    config.hour,
                                    config.minute
                                )
                                if (triggerAt != null) {
                                    prefs.setEnabled(true, triggerAt)
                                    config = prefs.load()
                                    val timeLabel = AlarmMath.formatTime12Hour(config.hour, config.minute)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            "Alarm set for $timeLabel (${AlarmMath.formatCountdown(triggerAt)})."
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (config.isEnabled) AlarmSurfaceVariant else AlarmRed,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(
                    imageVector = if (config.isEnabled) Icons.Default.AlarmOff else Icons.Default.Alarm,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (config.isEnabled) "Turn Off Alarm" else "Save & Arm Alarm",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Quick 5-second test button so beginners can verify the full alarm flow right away
            OutlinedButton(
                onClick = {
                    when {
                        !config.hasBarcode -> {
                            scope.launch {
                                snackbarHostState.showSnackbar("Scan a wake-up barcode before testing!")
                            }
                        }
                        !permissions.cameraGranted -> {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                        !permissions.exactAlarmGranted -> {
                            PermissionHelper.openExactAlarmSettings(context)
                        }
                        else -> {
                            val trigger = AlarmScheduler.scheduleTestAlarm(context, delaySeconds = 5)
                            if (trigger != null) {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        "Test alarm fires in 5s! Have your saved barcode ready to stop it."
                                    )
                                }
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test Alarm in 5 Seconds")
            }

            // 4. Permissions & Battery Saver Reliability Card
            Card(
                colors = CardDefaults.cardColors(containerColor = AlarmSurface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = if (permissions.allGranted) {
                            "All Alarm Permissions Ready"
                        } else {
                            "Permissions & Battery Reliability"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (permissions.allGranted) AlarmGreen else Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Grant these so Android never blocks your camera, sound, or lock-screen alarm.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AlarmTextSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    PermissionRow(
                        icon = Icons.Default.CameraAlt,
                        title = "Camera",
                        description = "Required to scan your barcode",
                        granted = permissions.cameraGranted,
                        buttonLabel = "Allow",
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                    )

                    HorizontalDivider(color = AlarmSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))

                    PermissionRow(
                        icon = Icons.Default.NotificationsActive,
                        title = "Notifications",
                        description = "Shows the urgent ringing alarm",
                        granted = permissions.notificationsGranted,
                        buttonLabel = "Allow",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )

                    HorizontalDivider(color = AlarmSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))

                    PermissionRow(
                        icon = Icons.Default.Schedule,
                        title = "Exact Alarms",
                        description = "SCHEDULE_EXACT_ALARM for on-time wake-up",
                        granted = permissions.exactAlarmGranted,
                        buttonLabel = "Grant",
                        onClick = { PermissionHelper.openExactAlarmSettings(context) }
                    )

                    HorizontalDivider(color = AlarmSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))

                    PermissionRow(
                        icon = Icons.Default.Fullscreen,
                        title = "Full-Screen Alarm",
                        description = "USE_FULL_SCREEN_INTENT wakes locked screen",
                        granted = permissions.fullScreenIntentGranted,
                        buttonLabel = "Enable",
                        onClick = { PermissionHelper.openFullScreenIntentSettings(context) }
                    )

                    HorizontalDivider(color = AlarmSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))

                    PermissionRow(
                        icon = Icons.Default.BatteryChargingFull,
                        title = "Ignore Battery Saver",
                        description = "Prevents Android from killing the alarm",
                        granted = permissions.batteryOptimizationIgnored,
                        buttonLabel = "Disable",
                        onClick = { PermissionHelper.requestIgnoreBatteryOptimizations(context) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    // Material 3 Time Picker Dialog
    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = config.hour,
            initialMinute = config.minute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = AlarmSurface,
            title = { Text("Pick Alarm Time") },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        prefs.saveTime(timePickerState.hour, timePickerState.minute)
                        // If the alarm is already armed, reschedule it immediately for the new time.
                        if (config.isEnabled && config.hasBarcode) {
                            val newTrigger = AlarmScheduler.scheduleDailyAlarm(
                                context,
                                timePickerState.hour,
                                timePickerState.minute
                            )
                            if (newTrigger != null) {
                                prefs.setEnabled(true, newTrigger)
                            }
                        }
                        config = prefs.load()
                        showTimePicker = false
                    }
                ) {
                    Text("Save", color = AlarmRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel", color = AlarmTextSecondary)
                }
            }
        )
    }

    // Full-Screen Barcode Registration Scanner Dialog
    if (showScannerDialog) {
        Dialog(
            onDismissRequest = { showScannerDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            var alreadyCaptured by remember { mutableStateOf(false) }

            Surface(
                color = Color.Black,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    BarcodeScannerView(
                        modifier = Modifier.fillMaxSize(),
                        frameColor = AlarmGreen,
                        onBarcodeScanned = { value, format ->
                            if (!alreadyCaptured) {
                                alreadyCaptured = true
                                prefs.saveBarcode(value, format)
                                config = prefs.load()
                                showScannerDialog = false
                                scope.launch {
                                    snackbarHostState.showSnackbar("Saved $format key: $value")
                                }
                            }
                        }
                    )

                    // Top bar with close button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xAA000000))
                            .padding(horizontal = 12.dp, vertical = 16.dp)
                            .align(Alignment.TopCenter),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showScannerDialog = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Scan Your Wake-Up Key",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Bottom instruction card
                    Text(
                        text = "Point the camera at any product barcode or QR code. It will save automatically.",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(24.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xCC161B26))
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, isActive: Boolean) {
    val bgColor = if (isActive) AlarmGreen.copy(alpha = 0.16f) else AlarmSurfaceVariant
    val contentColor = if (isActive) AlarmGreen else AlarmTextSecondary
    Text(
        text = text,
        color = contentColor,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    )
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) AlarmGreen else AlarmAmber,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = AlarmTextSecondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Granted",
                tint = AlarmGreen,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AlarmAmber.copy(alpha = 0.2f),
                    contentColor = AlarmAmber
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(buttonLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}
