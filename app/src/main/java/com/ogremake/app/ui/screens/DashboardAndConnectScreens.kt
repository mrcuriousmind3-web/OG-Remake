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
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import com.ogremake.app.ui.theme.OgThemePresets
import java.util.Locale

@Composable
fun DashboardScreen(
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
    onOpenVitalsTab: () -> Unit,
    onOpenFacesTab: () -> Unit
) {
    val extras = LocalOgThemeExtras.current
    var macInput by remember(watchMac) { mutableStateOf(watchMac) }
    var showGoalDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(if (extras.compactMode) 10.dp else 14.dp)
    ) {
        item {
            WatchHeroCard(
                connectionState = connectionState,
                isDemoMode = isDemoMode,
                watchName = watchName,
                watchMac = watchMac,
                firmware = firmware,
                protocolTag = protocolTag,
                batteryLevel = batteryLevel,
                statusMessage = statusMessage,
                onDisconnect = onDisconnect,
                onSyncAll = onSyncAll,
                onFindWatch = onFindWatch,
                onToggleDemo = onToggleDemo
            )
        }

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

        item {
            ActivitySummaryCard(
                stepStats = stepStats,
                onEditGoal = { showGoalDialog = true }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MiniVitalCard(
                    modifier = Modifier.weight(1f),
                    title = "Heart Rate",
                    value = if (heartRate.liveBpm > 0) "${heartRate.liveBpm}" else if (heartRate.avgBpm > 0) "${heartRate.avgBpm}" else "--",
                    unit = "BPM",
                    accent = extras.heartColor,
                    icon = { Icon(Icons.Rounded.Favorite, null, tint = extras.heartColor) },
                    onClick = onOpenVitalsTab
                )
                MiniVitalCard(
                    modifier = Modifier.weight(1f),
                    title = "SpO2",
                    value = if (vitals.spo2Percent > 0) "${vitals.spo2Percent}" else "--",
                    unit = "%",
                    accent = extras.spo2Color,
                    icon = { Icon(Icons.Rounded.Bloodtype, null, tint = extras.spo2Color) },
                    onClick = onOpenVitalsTab
                )
            }
        }

        item {
            SleepRatioPreviewCard(
                sleep = sleepSummary,
                onClick = onOpenVitalsTab
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Quick Theme Switcher",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(onClick = onOpenFacesTab) {
                            Text("Wallpaper")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(OgThemePresets.all) { preset ->
                            val selected = themeConfig.presetId == preset.id && themeConfig.customAccentArgb == null
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (selected) preset.primary.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) preset.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(50)
                                    )
                                    .clickable { onSelectThemePreset(preset.id) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(preset.primary)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(preset.name, style = MaterialTheme.typography.labelLarge)
                                if (selected) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp), tint = preset.primary)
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
private fun WatchHeroCard(
    connectionState: WatchConnectionState,
    isDemoMode: Boolean,
    watchName: String,
    watchMac: String,
    firmware: String,
    protocolTag: String,
    batteryLevel: Int,
    statusMessage: String,
    onDisconnect: () -> Unit,
    onSyncAll: () -> Unit,
    onFindWatch: () -> Unit,
    onToggleDemo: (Boolean) -> Unit
) {
    val isConnected = connectionState == WatchConnectionState.CONNECTED
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isConnected) Icons.Rounded.BluetoothConnected else Icons.Rounded.Watch,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = watchName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$firmware • $watchMac",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (batteryLevel > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.BatteryChargingFull,
                                null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "$batteryLevel%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "${connectionState.label} • $protocolTag — $statusMessage",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isConnected) {
                    FilledTonalButton(
                        onClick = onSyncAll,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sync")
                    }
                    FilledTonalButton(
                        onClick = onFindWatch,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Vibration, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Find Watch")
                    }
                    OutlinedButton(onClick = onDisconnect) {
                        Text("Drop")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bolt, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Demo Preview Mode", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(checked = isDemoMode, onCheckedChange = onToggleDemo)
                    }
                }
            }
        }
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Connect OG Gravity",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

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
                        shape = RoundedCornerShape(12.dp),
                        color = if (dev.isOgMatch) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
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
private fun ActivitySummaryCard(
    stepStats: StepStats,
    onEditGoal: () -> Unit
) {
    val extras = LocalOgThemeExtras.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val primary = extras.stepsColor

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(104.dp),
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
                        color = primary,
                        startAngle = -90f,
                        sweepAngle = 360f * stepStats.progress,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.DirectionsWalk, null, tint = primary, modifier = Modifier.size(20.dp))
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
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Daily Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onEditGoal, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Goal ${stepStats.goalSteps}")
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
private fun MiniVitalCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    unit: String,
    accent: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                icon()
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(bottom = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SleepRatioPreviewCard(
    sleep: SleepSummary,
    onClick: () -> Unit
) {
    val extras = LocalOgThemeExtras.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bedtime, null, tint = extras.deepSleepColor)
                    Spacer(Modifier.width(8.dp))
                    Text("Sleep & Sleep Ratio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                val hrs = sleep.totalSleepMin / 60
                val mins = sleep.totalSleepMin % 60
                Text(
                    text = if (sleep.totalSleepMin > 0) "${hrs}h ${mins}m" else "No data",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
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
                    Text("Awake ${(sleep.awakeRatio * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = extras.awakeSleepColor)
                }
            } else {
                Text(
                    "Connect OG Gravity or enable Demo Preview to view Deep / Light / REM / Awake sleep ratio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
