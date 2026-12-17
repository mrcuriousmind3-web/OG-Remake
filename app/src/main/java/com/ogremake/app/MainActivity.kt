package com.ogremake.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import com.ogremake.app.ble.CrrepaProtocol
import com.ogremake.app.model.WatchConnectionState
import com.ogremake.app.service.WatchForegroundService
import com.ogremake.app.ui.screens.AlarmsScreen
import com.ogremake.app.ui.screens.DashboardScreen
import com.ogremake.app.ui.screens.StudioScreen
import com.ogremake.app.ui.screens.VitalsScreen
import com.ogremake.app.ui.screens.WallpaperStudioScreen
import com.ogremake.app.ui.theme.OgRemakeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OgRemakeRoot()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OgRemakeRoot() {
    val context = LocalContext.current
    val ble = OgRemakeApp.bleManager
    val prefs = OgRemakeApp.prefsStore

    var themeConfig by remember { mutableStateOf(prefs.getThemeConfig()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val connectionState by ble.connectionState.collectAsState()
    val isDemoMode by ble.isDemoMode.collectAsState()
    val watchName by ble.connectedName.collectAsState()
    val watchMac by ble.connectedMac.collectAsState()
    val firmware by ble.firmwareVersion.collectAsState()
    val protocolTag by ble.protocolText.collectAsState()
    val batteryLevel by ble.batteryLevel.collectAsState()
    val statusMessage by ble.statusMessage.collectAsState()
    val scannedWatches by ble.scannedWatches.collectAsState()
    val stepStats by ble.stepStats.collectAsState()
    val heartRate by ble.heartRate.collectAsState()
    val sleepSummary by ble.sleepSummary.collectAsState()
    val vitals by ble.vitals.collectAsState()
    val alarms by ble.alarms.collectAsState()
    val watchFaceLayout by ble.watchFaceLayout.collectAsState()
    val settings by ble.settings.collectAsState()
    val wallpaperProgress by ble.wallpaperProgress.collectAsState()
    val wallpaperStatus by ble.wallpaperStatus.collectAsState()
    val logs by ble.logs.collectAsState()

    val savedMac = remember { prefs.getSavedMac() }

    LaunchedEffect(connectionState, isDemoMode) {
        if (connectionState == WatchConnectionState.CONNECTED && !isDemoMode) {
            runCatching { WatchForegroundService.start(context) }
        }
    }

    val requiredPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val bleReady = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            results[Manifest.permission.BLUETOOTH_SCAN] == true &&
                results[Manifest.permission.BLUETOOTH_CONNECT] == true
        } else {
            results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        }
        if (bleReady) {
            pendingAction?.invoke()
        }
        pendingAction = null
    }

    fun runWithBlePermissions(action: () -> Unit) {
        val allBleGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
        if (allBleGranted) {
            action()
        } else {
            pendingAction = action
            permissionLauncher.launch(requiredPermissions)
        }
    }

    val navItems = listOf(
        "Home" to Icons.Rounded.Watch,
        "Vitals" to Icons.Rounded.Favorite,
        "Faces" to Icons.Rounded.Wallpaper,
        "Alarms" to Icons.Rounded.Alarm,
        "Studio" to Icons.Rounded.Tune
    )

    OgRemakeTheme(config = themeConfig) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "OG Remake",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    navItems.forEachIndexed { idx, (label, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, maxLines = 1) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    0 -> DashboardScreen(
                        connectionState = connectionState,
                        isDemoMode = isDemoMode,
                        watchName = watchName,
                        watchMac = if (connectionState == WatchConnectionState.DISCONNECTED) savedMac else watchMac,
                        firmware = firmware,
                        protocolTag = protocolTag,
                        batteryLevel = batteryLevel,
                        statusMessage = statusMessage,
                        scannedWatches = scannedWatches,
                        stepStats = stepStats,
                        heartRate = heartRate,
                        sleepSummary = sleepSummary,
                        vitals = vitals,
                        themeConfig = themeConfig,
                        onRequestPermissionsAndScan = { runWithBlePermissions { ble.startScan() } },
                        onStopScan = { ble.stopScan() },
                        onConnectMac = { mac, name ->
                            runWithBlePermissions {
                                prefs.saveWatch(mac, name ?: watchName)
                                ble.connectToMac(mac, name)
                            }
                        },
                        onDisconnect = { ble.disconnect() },
                        onToggleDemo = { ble.toggleDemoMode(it) },
                        onSyncAll = { ble.syncAllWatchData() },
                        onFindWatch = { ble.findWatch() },
                        onUpdateGoalSteps = { goal ->
                            prefs.saveGoalSteps(goal)
                            ble.updateGoalSteps(goal)
                        },
                        onSelectThemePreset = { presetId ->
                            val updated = themeConfig.copy(presetId = presetId, customAccentArgb = null)
                            themeConfig = updated
                            prefs.saveThemeConfig(updated)
                        },
                        onOpenVitalsTab = { selectedTab = 1 },
                        onOpenFacesTab = { selectedTab = 2 }
                    )

                    1 -> VitalsScreen(
                        heartRate = heartRate,
                        sleepSummary = sleepSummary,
                        vitals = vitals,
                        onToggleHeartRate = { ble.startOrStopHeartRate(it) },
                        onSetHrInterval = { ble.setContinuousHeartRateInterval(it) },
                        onRefreshHr = {
                            ble.sendCommand(CrrepaProtocol.queryToday24hHeartRate(), "Refresh 24h HR")
                        },
                        onRefreshSleep = { day ->
                            ble.sendCommand(
                                if (day == 0) CrrepaProtocol.queryTodaySleep() else CrrepaProtocol.queryHistorySleep(day, true),
                                "Refresh sleep day=$day"
                            )
                        },
                        onToggleSpO2 = { ble.startOrStopSpO2(it) },
                        onToggleBp = { ble.startOrStopBloodPressure(it) }
                    )

                    2 -> WallpaperStudioScreen(
                        layout = watchFaceLayout,
                        uploadProgress = wallpaperProgress,
                        uploadStatus = wallpaperStatus,
                        onSelectBuiltInFace = { ble.selectBuiltInWatchFace(it) },
                        onUploadWallpaper = { bmp, layout -> ble.uploadCustomWallpaper(bmp, layout) },
                        onApplyLayoutOnly = { layout -> ble.applyWatchFaceLayoutOnly(layout) }
                    )

                    3 -> AlarmsScreen(
                        alarms = alarms,
                        onSaveAlarm = { ble.saveAlarm(it) },
                        onDeleteAlarm = { ble.deleteAlarm(it) }
                    )

                    else -> StudioScreen(
                        themeConfig = themeConfig,
                        settings = settings,
                        logs = logs,
                        onUpdateTheme = { updated ->
                            themeConfig = updated
                            prefs.saveThemeConfig(updated)
                        },
                        onBrightnessChange = { ble.updateBrightness(it) },
                        onRaiseToWakeChange = { ble.updateRaiseToWake(it) },
                        onTimeFormatChange = { ble.updateTimeFormat(it) },
                        onUnitChange = { ble.updateUnitSystem(it) },
                        onSedentaryChange = { ble.updateSedentaryReminder(it) },
                        onDrinkWaterChange = { ble.updateDrinkWaterReminder(it) },
                        onDndChange = { on -> ble.updateDoNotDisturb(on, 22, 0, 7, 0) },
                        onNotificationForwardChange = { ble.updateNotificationForwarding(it) },
                        onSendTestNotification = {
                            ble.sendCommand(
                                CrrepaProtocol.sendNotificationMessage(15, "OG Remake: Watch connected!"),
                                "Test notification"
                            )
                        },
                        onPushWeather = { city, tempC, code ->
                            prefs.saveWeatherCity(city)
                            ble.pushWeather(city, tempC, code)
                        },
                        onFindWatch = { ble.findWatch() },
                        onSendRawCommand = { cmd, payload -> ble.sendRawCommand(cmd, payload) },
                        onClearLogs = { ble.clearLogs() }
                    )
                }
            }
        }
    }
}
