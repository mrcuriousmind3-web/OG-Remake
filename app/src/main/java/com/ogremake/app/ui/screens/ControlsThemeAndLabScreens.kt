package com.ogremake.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ogremake.app.ble.CrrepaProtocol
import com.ogremake.app.model.AppThemeConfig
import com.ogremake.app.model.BleLogEntry
import com.ogremake.app.model.ThemeSurfaceMode
import com.ogremake.app.model.WatchSettingsState
import com.ogremake.app.service.WatchNotificationListener
import com.ogremake.app.service.WeatherFetcher
import com.ogremake.app.ui.theme.OgThemePresets
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun StudioScreen(
    themeConfig: AppThemeConfig,
    settings: WatchSettingsState,
    logs: List<BleLogEntry>,
    onUpdateTheme: (AppThemeConfig) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onRaiseToWakeChange: (Boolean) -> Unit,
    onTimeFormatChange: (Boolean) -> Unit,
    onUnitChange: (Boolean) -> Unit,
    onSedentaryChange: (Boolean) -> Unit,
    onDrinkWaterChange: (Boolean) -> Unit,
    onDndChange: (Boolean) -> Unit,
    onNotificationForwardChange: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onPushWeather: (String, Int, Int) -> Unit,
    onFindWatch: () -> Unit,
    onSendRawCommand: (Int, ByteArray) -> Unit,
    onClearLogs: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Theme", "Controls", "BLE Lab")

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, maxLines = 1) }
                )
            }
        }

        when (selectedTab) {
            0 -> ThemeCustomizerTab(themeConfig = themeConfig, onUpdateTheme = onUpdateTheme)
            1 -> WatchControlsTab(
                settings = settings,
                onBrightnessChange = onBrightnessChange,
                onRaiseToWakeChange = onRaiseToWakeChange,
                onTimeFormatChange = onTimeFormatChange,
                onUnitChange = onUnitChange,
                onSedentaryChange = onSedentaryChange,
                onDrinkWaterChange = onDrinkWaterChange,
                onDndChange = onDndChange,
                onNotificationForwardChange = onNotificationForwardChange,
                onSendTestNotification = onSendTestNotification,
                onPushWeather = onPushWeather,
                onFindWatch = onFindWatch
            )
            else -> BleLabTab(
                logs = logs,
                onSendRawCommand = onSendRawCommand,
                onClearLogs = onClearLogs
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeCustomizerTab(
    themeConfig: AppThemeConfig,
    onUpdateTheme: (AppThemeConfig) -> Unit
) {
    val customSwatches = listOf(
        0xFF00E5C3L,
        0xFF38BDF8L,
        0xFFFF476FL,
        0xFFFFB703L,
        0xFFA855F7L,
        0xFF22C55EL,
        0xFFFB7185L,
        0xFFF97316L
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Theme Presets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OgThemePresets.all.forEach { preset ->
                            val selected = themeConfig.presetId == preset.id && themeConfig.customAccentArgb == null
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onUpdateTheme(themeConfig.copy(presetId = preset.id, customAccentArgb = null))
                                },
                                label = { Text(preset.name) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(preset.primary)
                                    )
                                }
                            )
                        }
                    }

                    Text("Surface Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeSurfaceMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeConfig.surfaceMode == mode,
                                onClick = { onUpdateTheme(themeConfig.copy(surfaceMode = mode)) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Text("Custom Accent Override", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        customSwatches.forEach { argb ->
                            val selected = themeConfig.customAccentArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb.toInt()))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateTheme(themeConfig.copy(customAccentArgb = argb))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Layout & Shape", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text("Card Corner Radius: ${themeConfig.cardCornerDp} dp", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = themeConfig.cardCornerDp.toFloat(),
                        onValueChange = {
                            onUpdateTheme(themeConfig.copy(cardCornerDp = it.roundToInt().coerceIn(8, 28)))
                        },
                        valueRange = 8f..28f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Compact Card Spacing")
                        Switch(
                            checked = themeConfig.compactMode,
                            onCheckedChange = { onUpdateTheme(themeConfig.copy(compactMode = it)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchControlsTab(
    settings: WatchSettingsState,
    onBrightnessChange: (Int) -> Unit,
    onRaiseToWakeChange: (Boolean) -> Unit,
    onTimeFormatChange: (Boolean) -> Unit,
    onUnitChange: (Boolean) -> Unit,
    onSedentaryChange: (Boolean) -> Unit,
    onDrinkWaterChange: (Boolean) -> Unit,
    onDndChange: (Boolean) -> Unit,
    onNotificationForwardChange: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onPushWeather: (String, Int, Int) -> Unit,
    onFindWatch: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cityInput by remember(settings.weatherCity) { mutableStateOf(settings.weatherCity) }
    var weatherStatus by remember { mutableStateOf("") }
    val listenerGranted = WatchNotificationListener.isEnabled(context)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Brightness6, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Display & System", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text("Watch Brightness: Level ${settings.brightness}/5", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = settings.brightness.toFloat(),
                        onValueChange = { onBrightnessChange(it.roundToInt().coerceIn(0, 5)) },
                        valueRange = 0f..5f,
                        steps = 4
                    )
                    ControlSwitchRow("Raise to Wake (Quick View)", settings.raiseToWake, onRaiseToWakeChange)
                    ControlSwitchRow("24-Hour Time Format", settings.is24Hour, onTimeFormatChange)
                    ControlSwitchRow("Metric Units (km / °C)", settings.isMetric, onUnitChange)
                    FilledTonalButton(onClick = onFindWatch, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Vibration, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Vibrate / Find Watch")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WbSunny, null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("Live Weather Sync (Open-Meteo)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = cityInput,
                        onValueChange = { cityInput = it },
                        label = { Text("City Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            weatherStatus = "Fetching weather..."
                            scope.launch {
                                val res = WeatherFetcher.fetchByCity(cityInput)
                                res.onSuccess { w ->
                                    onPushWeather(w.city, w.temperatureC, w.crrepaWeatherCode)
                                    weatherStatus = "Synced ${w.city}: ${w.temperatureC}°C (${w.label})"
                                }.onFailure { err ->
                                    weatherStatus = "Weather error: ${err.message}"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Fetch & Push Weather")
                    }
                    if (weatherStatus.isNotEmpty()) {
                        Text(weatherStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Notifications, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Phone Notification Mirroring", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = if (listenerGranted) "Notification Access: Granted" else "Notification Access: Disabled in Android Settings",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ControlSwitchRow("Forward Notifications to Watch", settings.notificationsEnabled, onNotificationForwardChange)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { WatchNotificationListener.openSettings(context) },
                            modifier = Modifier.weight(1f)
                        ) { Text("System Access") }
                        FilledTonalButton(
                            onClick = onSendTestNotification,
                            modifier = Modifier.weight(1f)
                        ) { Text("Test Alert") }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WaterDrop, null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("Health & Quiet Reminders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    ControlSwitchRow("Sedentary Reminder (09:00–21:00)", settings.sedentaryEnabled, onSedentaryChange)
                    ControlSwitchRow("Drink Water Reminder (Every 90m)", settings.drinkWaterEnabled, onDrinkWaterChange)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.DoNotDisturbOn, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Do Not Disturb (22:00–07:00)")
                        }
                        Switch(checked = settings.dndEnabled, onCheckedChange = onDndChange)
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BleLabTab(
    logs: List<BleLogEntry>,
    onSendRawCommand: (Int, ByteArray) -> Unit,
    onClearLogs: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var cmdHex by remember { mutableStateOf("39") }
    var payloadHex by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Terminal, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("BLE Command Lab (FE EA Protocol)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cmdHex,
                            onValueChange = { cmdHex = it.take(4) },
                            label = { Text("CMD (Hex)") },
                            singleLine = true,
                            modifier = Modifier.weight(0.35f)
                        )
                        OutlinedTextField(
                            value = payloadHex,
                            onValueChange = { payloadHex = it },
                            label = { Text("Payload Bytes (Hex)") },
                            singleLine = true,
                            modifier = Modifier.weight(0.65f)
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            Triple("FW 0x2E", "2E", ""),
                            Triple("Layout 0x39", "39", ""),
                            Triple("Sleep 0x32", "32", ""),
                            Triple("Steps 0x33", "33", "00"),
                            Triple("Find 0x61", "61", ""),
                            Triple("Alarms 0x21", "21", "")
                        ).forEach { (label, c, p) ->
                            AssistChip(
                                onClick = {
                                    cmdHex = c
                                    payloadHex = p
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val cmd = cmdHex.trim().toIntOrNull(16) ?: 0x39
                            val payload = CrrepaProtocol.parseHexString(payloadHex)
                            onSendRawCommand(cmd, payload)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Send, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Send Raw FE EA Packet")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Live Packet Trace (${logs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row {
                    IconButton(onClick = {
                        val dump = logs.joinToString("\n") { "[${it.timestamp}] ${it.direction}: ${it.summary} | ${it.hex}" }
                        clipboard.setText(AnnotatedString(dump))
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Logs")
                    }
                    IconButton(onClick = onClearLogs) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Clear Logs")
                    }
                }
            }
        }

        items(logs) { entry ->
            val badgeColor = when (entry.direction) {
                "TX" -> MaterialTheme.colorScheme.primary
                "RX" -> MaterialTheme.colorScheme.secondary
                "ERR" -> Color(0xFFFF5A76)
                else -> MaterialTheme.colorScheme.tertiary
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${entry.direction} • ${entry.summary}",
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            entry.timestamp,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (entry.hex.isNotEmpty()) {
                        Text(
                            entry.hex,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
