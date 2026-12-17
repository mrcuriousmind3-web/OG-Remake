package com.ogremake.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ogremake.app.model.AppThemeConfig
import com.ogremake.app.model.HeartRateSnapshot
import com.ogremake.app.model.OgWatchDefaults
import com.ogremake.app.model.ScannedWatch
import com.ogremake.app.model.SleepSummary
import com.ogremake.app.model.StepStats
import com.ogremake.app.model.VitalsSnapshot
import com.ogremake.app.model.WatchConnectionState
import com.ogremake.app.ui.theme.LocalOgThemeExtras
import com.ogremake.app.ui.theme.OgGlassCard
import com.ogremake.app.ui.theme.OgGlassPill
import com.ogremake.app.ui.theme.OgThemePresets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TodayScreen(
    connectionState: WatchConnectionState,
    isDemoMode: Boolean,
    watchName: String,
    watchMac: String,
    firmware: String,
    protocolTag: String,
    batteryLevel: Int,
    statusMessage: String,
    scannedWatches: List<ScannedWatch>,
    stepStats: StepStats,
    heartRate: HeartRateSnapshot,
    sleepSummary: SleepSummary,
    vitals: VitalsSnapshot,
    themeConfig: AppThemeConfig,
    onRequestPermissionsAndScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectMac: (String, String?) -> Unit,
    onDisconnect: () -> Unit,
    onToggleDemo: (Boolean) -> Unit,
    onSyncAll: () -> Unit,
    onFindWatch: () -> Unit,
    onUpdateGoalSteps: (Int) -> Unit,
    onSelectThemePreset: (String) -> Unit,
    onMeasureHeartRate: () -> Unit,
    onMeasureSpo2: () -> Unit,
    onMeasureBp: () -> Unit,
    onOpenVitalsTab: (Int) -> Unit,
    onOpenFacesTab: () -> Unit
) {
    val extras = LocalOgThemeExtras.current
    var macInput by remember(watchMac) { mutableStateOf(watchMac) }
    var showGoalDialog by remember { mutableStateOf(false) }
    val todayLabel = remember {
        SimpleDateFormat("EEEE, MMMM dd", Locale.getDefault()).format(Date())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (extras.compactMode) 10.dp else 14.dp)
    ) {
        // Original OG Space Top Today Header + Connection Pill
        item {
            OgGlassCard(accentTint = MaterialTheme.colorScheme.primary) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = todayLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (connectionState == WatchConnectionState.CONNECTED) {
                                    watchName
                                } else {
                                    "Today • $watchName"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${connectionState.label} • $firmware ($protocolTag)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (batteryLevel > 0) {
                                OgGlassPill(tint = MaterialTheme.colorScheme.primary) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.BatteryChargingFull,
                                            null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            "$batteryLevel%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            if (connectionState == WatchConnectionState.CONNECTED) {
                                IconButton(onClick = onSyncAll) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Sync", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = onFindWatch) {
                                    Icon(Icons.Rounded.Vibration, contentDescription = "Find Watch", tint = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (connectionState == WatchConnectionState.CONNECTED && !isDemoMode) {
                            TextButton(onClick = onDisconnect, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text("Disconnect")
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Bolt, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Demo", style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.width(6.dp))
                                Switch(checked = isDemoMode, onCheckedChange = onToggleDemo)
                            }
                        }
                    }
                }
            }
        }

        // Pair / Add Device Card when not connected
        if (connectionState != WatchConnectionState.CONNECTED) {
            item {
                ConnectWatchCard(
                    connectionState = connectionState,
                    macInput = macInput,
                    onMacChange = { macInput = it },
                    scannedWatches = scannedWatches,
                    onScanClick = {
                        if (connectionState == WatchConnectionState.SCANNING) onStopScan()
                        else onRequestPermissionsAndScan()
                    },
                    onConnectMac = onConnectMac
                )
            }
        }

        // 1. OG Space Today Steps Card (Mint-Teal #66D6D2)
        item {
            OgStepsCard(
                stepStats = stepStats,
                onEditGoal = { showGoalDialog = true }
            )
        }

        // 2. OG Space Today Sleep Card (Sleep Violet #8161DA / #BA97F5 / #E2CDFF)
        item {
            OgSleepCard(
                sleep = sleepSummary,
                onClick = { onOpenVitalsTab(1) }
            )
        }

        // 3. OG Space 24-Hour Heart Rate Card (Coral Rose #F26D7A)
        item {
            OgHeartRateCard(
                heartRate = heartRate,
                onMeasureNow = onMeasureHeartRate,
                onOpenDetail = { onOpenVitalsTab(0) }
            )
        }

        // 4. OG Space Blood Oxygen (SpO2) & Blood Pressure Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OgGlassCard(
                    modifier = Modifier.weight(1f),
                    accentTint = extras.spo2Color,
                    onClick = { onOpenVitalsTab(2) }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Blood Oxygen", style = MaterialTheme.typography.labelLarge, color = extras.spo2Color, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.Rounded.Bloodtype, null, tint = extras.spo2Color, modifier = Modifier.size(18.dp))
                        }
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = if (vitals.spo2Percent > 0) "${vitals.spo2Percent}" else "--",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("%", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 4.dp))
                        }
                        Text(
                            text = if (vitals.isMeasuringSpo2) "Measuring..." else "Normal: 95–100%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = onMeasureSpo2,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            Text(if (vitals.isMeasuringSpo2) "Stop" else "Measure")
                        }
                    }
                }

                OgGlassCard(
                    modifier = Modifier.weight(1f),
                    accentTint = extras.bpColor,
                    onClick = { onOpenVitalsTab(2) }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Blood Pressure", style = MaterialTheme.typography.labelLarge, color = extras.bpColor, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.Rounded.MonitorHeart, null, tint = extras.bpColor, modifier = Modifier.size(18.dp))
                        }
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = if (vitals.systolic > 0) "${vitals.systolic}/${vitals.diastolic}" else "--/--",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (vitals.isMeasuringBp) "Measuring..." else "mmHg (SBP/DBP)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = onMeasureBp,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            Text(if (vitals.isMeasuringBp) "Stop" else "Measure")
                        }
                    }
                }
            }
        }

        // 5. Watch Face & Glass Theme Quick Strip
        item {
            OgGlassCard(accentTint = MaterialTheme.colorScheme.tertiary) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Glass Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = onOpenFacesTab) {
                            Text("Face Gallery")
                            Icon(Icons.Rounded.ChevronRight, null, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(OgThemePresets.all) { preset ->
                            val selected = themeConfig.presetId == preset.id && themeConfig.customAccentArgb == null
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (selected) preset.primary.copy(alpha = 0.24f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) preset.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(50)
                                    )
                                    .clickable { onSelectThemePreset(preset.id) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(preset.primary)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(preset.name, style = MaterialTheme.typography.labelLarge)
                                if (selected) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Rounded.Check, null, modifier = Modifier.size(15.dp), tint = preset.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGoalDialog) {
        var goalText by remember { mutableStateOf(stepStats.goalSteps.toString()) }
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text("Daily Step Goal") },
            text = {
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Target steps") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = goalText.toIntOrNull()?.coerceIn(1000, 50000) ?: 8000
                    onUpdateGoalSteps(parsed)
                    showGoalDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ConnectWatchCard(
    connectionState: WatchConnectionState,
    macInput: String,
    onMacChange: (String) -> Unit,
    scannedWatches: List<ScannedWatch>,
    onScanClick: () -> Unit,
    onConnectMac: (String, String?) -> Unit
) {
    OgGlassCard(accentTint = MaterialTheme.colorScheme.secondary) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Watch, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Add Device • OG Gravity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            OutlinedTextField(
                value = macInput,
                onValueChange = { onMacChange(it.uppercase(Locale.US)) },
                label = { Text("Watch BLE MAC Address") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { onMacChange(OgWatchDefaults.DEFAULT_WATCH_MAC) },
                    label = { Text("Photo MAC: 48:DD") }
                )
                AssistChip(
                    onClick = { onMacChange("E4:39:96:52:58:DD") },
                    label = { Text("Alt MAC: 58:DD") }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onConnectMac(macInput, OgWatchDefaults.DEFAULT_WATCH_NAME) },
                    modifier = Modifier.weight(1f),
                    enabled = connectionState != WatchConnectionState.CONNECTING
                ) {
                    Icon(Icons.Rounded.Bluetooth, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Direct Connect")
                }
                FilledTonalButton(
                    onClick = onScanClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.BluetoothSearching, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (connectionState == WatchConnectionState.SCANNING) "Stop Scan" else "Scan BLE")
                }
            }

            if (scannedWatches.isNotEmpty()) {
                Text(
                    "Nearby BLE Devices",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                scannedWatches.take(6).forEach { dev ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onConnectMac(dev.address, dev.name) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (dev.isOgMatch) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (dev.isOgMatch) "${dev.name} ★" else dev.name,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = dev.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${dev.rssi} dBm",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OgStepsCard(
    stepStats: StepStats,
    onEditGoal: () -> Unit
) {
    val extras = LocalOgThemeExtras.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    val accent = extras.stepsColor

    OgGlassCard(accentTint = accent) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(106.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 11.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * stepStats.progress,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.DirectionsWalk, null, tint = accent, modifier = Modifier.size(20.dp))
                    Text(
                        text = "${stepStats.steps}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${(stepStats.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Steps", style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
                    OgGlassPill(tint = accent, onClick = onEditGoal) {
                        Text(
                            "Goal ${stepStats.goalSteps}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                val km = String.format(Locale.US, "%.2f km", stepStats.distanceMeters / 1000f)
                Text("Distance: $km", style = MaterialTheme.typography.bodyMedium)
                Text("Calories: ${stepStats.caloriesKcal} kcal", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Active Time: ${stepStats.activeMinutes} min",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OgSleepCard(
    sleep: SleepSummary,
    onClick: () -> Unit
) {
    val extras = LocalOgThemeExtras.current
    OgGlassCard(accentTint = extras.deepSleepColor, onClick = onClick) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bedtime, null, tint = extras.deepSleepColor)
                    Spacer(Modifier.width(8.dp))
                    Text("Sleep & Ratio", style = MaterialTheme.typography.titleMedium, color = extras.deepSleepColor, fontWeight = FontWeight.Bold)
                }
                val hrs = sleep.totalSleepMin / 60
                val mins = sleep.totalSleepMin % 60
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (sleep.totalSleepMin > 0) "${hrs}h ${mins}m" else "No data",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (sleep.totalSleepMin > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(50))
                ) {
                    if (sleep.deepRatio > 0f) Box(Modifier.weight(sleep.deepRatio).fillMaxSize().background(extras.deepSleepColor))
                    if (sleep.lightRatio > 0f) Box(Modifier.weight(sleep.lightRatio).fillMaxSize().background(extras.lightSleepColor))
                    if (sleep.remRatio > 0f) Box(Modifier.weight(sleep.remRatio).fillMaxSize().background(extras.remSleepColor))
                    if (sleep.awakeRatio > 0f) Box(Modifier.weight(sleep.awakeRatio).fillMaxSize().background(extras.awakeSleepColor))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Deep ${(sleep.deepRatio * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = extras.deepSleepColor)
                    Text("Light ${(sleep.lightRatio * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = extras.lightSleepColor)
                    Text("REM ${(sleep.remRatio * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = extras.remSleepColor)
                    Text("Score ${sleep.qualityScore}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Text(
                    "Connect OG Gravity or enable Demo to view Deep / Light / REM / Awake sleep ratio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OgHeartRateCard(
    heartRate: HeartRateSnapshot,
    onMeasureNow: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val extras = LocalOgThemeExtras.current
    val accent = extras.heartColor
    OgGlassCard(accentTint = accent, onClick = onOpenDetail) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Favorite, null, tint = accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Heart Rate (24h)", style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (heartRate.liveBpm > 0) "${heartRate.liveBpm} BPM" else "-- BPM",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            val pts = heartRate.hourlyCurve
            val valid = pts.filter { it > 0 }
            if (valid.isNotEmpty()) {
                val minV = (valid.min() - 10).coerceAtLeast(35).toFloat()
                val maxV = (valid.max() + 10).coerceAtMost(210).toFloat()
                val span = (maxV - minV).coerceAtLeast(20f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                ) {
                    val line = Path()
                    val fill = Path()
                    var started = false
                    var lastX = 0f
                    val cnt = pts.size.coerceAtLeast(2)
                    pts.forEachIndexed { idx, bpm ->
                        if (bpm > 0) {
                            val x = (idx.toFloat() / (cnt - 1).coerceAtLeast(1)) * size.width
                            val y = size.height - ((bpm - minV) / span).coerceIn(0f, 1f) * size.height
                            if (!started) {
                                line.moveTo(x, y)
                                fill.moveTo(x, size.height)
                                fill.lineTo(x, y)
                                started = true
                            } else {
                                line.lineTo(x, y)
                                fill.lineTo(x, y)
                            }
                            lastX = x
                        }
                    }
                    if (started) {
                        fill.lineTo(lastX, size.height)
                        fill.close()
                        drawPath(fill, Brush.verticalGradient(listOf(accent.copy(alpha = 0.34f), Color.Transparent)))
                        drawPath(line, accent, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Min ${heartRate.minBpm} • Avg ${heartRate.avgBpm} • Max ${heartRate.maxBpm}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onMeasureNow,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text(if (heartRate.isMeasuring) "Stop" else "Measure")
                }
            }
        }
    }
}
