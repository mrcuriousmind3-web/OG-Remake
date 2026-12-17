package com.ogremake.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ogremake.app.ble.CrrepaProtocol
import com.ogremake.app.model.WatchConnectionState
import com.ogremake.app.service.WatchForegroundService
import com.ogremake.app.ui.screens.AlarmsScreen
import com.ogremake.app.ui.screens.DeviceScreen
import com.ogremake.app.ui.screens.MeAndStudioScreen
import com.ogremake.app.ui.screens.TodayScreen
import com.ogremake.app.ui.screens.VitalsScreen
import com.ogremake.app.ui.screens.WallpaperStudioScreen
import com.ogremake.app.ui.theme.LocalOgThemeExtras
import com.ogremake.app.ui.theme.OgAmbientBackground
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
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Today, 1 = Device, 2 = Me
    var subPage by remember { mutableIntStateOf(0) } // 0 = None, 1 = Vitals, 2 = FaceGallery, 3 = Alarms
    var vitalsInitialTab by remember { mutableIntStateOf(0) }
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

    BackHandler(enabled = subPage != 0) {
        subPage = 0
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
        "Today" to Icons.Rounded.Today,
        "Device" to Icons.Rounded.Watch,
        "Me" to Icons.Rounded.Person
    )

    OgRemakeTheme(config = themeConfig) {
        val extras = LocalOgThemeExtras.current
        OgAmbientBackground {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    if (subPage == 0) {
                        val headerTitle = when (selectedTab) {
                            0 -> "OG Space"
                            1 -> "Device"
                            else -> "Me & Studio"
                        }
                        TopAppBar(
                            title = {
                                Text(
                                    text = headerTitle,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            actions = {
                                IconButton(
                                    onClick = {
                                        selectedTab = 1
                                        subPage = 2
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = "Face Gallery",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                titleContentColor = MaterialTheme.colorScheme.onBackground
                            )
                        )
                    }
                },
                bottomBar = {
                    val navShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(navShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(extras.glassSurfaceTop, extras.glassSurfaceBottom)
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = extras.glassBorderStart.copy(alpha = 0.25f),
                                shape = navShape
                            )
                    ) {
                        NavigationBar(
                            containerColor = Color.Transparent
                        ) {
                            navItems.forEachIndexed { idx, (label, icon) ->
                                NavigationBarItem(
                                    selected = selectedTab == idx && subPage == 0,
                                    onClick = {
                                        selectedTab = idx
                                        subPage = 0
                                    },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (subPage) {
                        1 -> VitalsScreen(
                            initialSubTab = vitalsInitialTab,
                            onBack = { subPage = 0 },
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
                            onBack = { subPage = 0 },
                            onSelectBuiltInFace = { ble.selectBuiltInWatchFace(it) },
                            onUploadWallpaper = { bmp, layout -> ble.uploadCustomWallpaper(bmp, layout) },
                            onApplyLayoutOnly = { layout, md5 -> ble.applyWatchFaceLayoutOnly(layout, md5) }
                        )

                        3 -> AlarmsScreen(
                            alarms = alarms,
                            onBack = { subPage = 0 },
                            onSaveAlarm = { ble.saveAlarm(it) },
                            onDeleteAlarm = { ble.deleteAlarm(it) }
                        )

                        else -> when (selectedTab) {
                            0 -> TodayScreen(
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
                                onMeasureHeartRate = { ble.startOrStopHeartRate(!heartRate.isMeasuring) },
                                onMeasureSpo2 = { ble.startOrStopSpO2(!vitals.isMeasuringSpo2) },
                                onMeasureBp = { ble.startOrStopBloodPressure(!vitals.isMeasuringBp) },
                                onOpenVitalsTab = { tab ->
                                    vitalsInitialTab = tab
                                    subPage = 1
                                },
                                onOpenFacesTab = {
                                    selectedTab = 1
                                    subPage = 2
                                }
                            )

                            1 -> DeviceScreen(
                                connectionState = connectionState,
                                watchName = watchName,
                                watchMac = if (connectionState == WatchConnectionState.DISCONNECTED) savedMac else watchMac,
                                firmware = firmware,
                                batteryLevel = batteryLevel,
                                alarmCount = alarms.size,
                                settings = settings,
                                onSyncAll = { ble.syncAllWatchData() },
                                onFindWatch = { ble.findWatch() },
                                onOpenFaceGallery = { subPage = 2 },
                                onOpenAlarms = { subPage = 3 },
                                onToggleCameraRemote = { ble.toggleCameraRemote(it) },
                                onBrightnessChange = { ble.updateBrightness(it) },
                                onRaiseToWakeChange = { ble.updateRaiseToWake(it) },
                                onTimeFormatChange = { ble.updateTimeFormat(it) },
                                onUnitChange = { ble.updateUnitSystem(it) },
                                onSedentaryChange = { ble.updateSedentaryReminder(it) },
                                onDrinkWaterChange = { ble.updateDrinkWaterReminder(it) },
                                onDndChange = { on -> ble.updateDoNotDisturb(on, 22, 0, 7, 0) },
                                onSendWatchAlert = { msg -> ble.sendWatchAlert(msg) },
                                onPushWeather = { city, tempC, code ->
                                    prefs.saveWeatherCity(city)
                                    ble.pushWeather(city, tempC, code)
                                }
                            )

                            else -> MeAndStudioScreen(
                                watchName = watchName,
                                watchMac = if (connectionState == WatchConnectionState.DISCONNECTED) savedMac else watchMac,
                                firmware = firmware,
                                goalSteps = stepStats.goalSteps,
                                themeConfig = themeConfig,
                                logs = logs,
                                onUpdateGoalSteps = { goal ->
                                    prefs.saveGoalSteps(goal)
                                    ble.updateGoalSteps(goal)
                                },
                                onUpdateTheme = { updated ->
                                    themeConfig = updated
                                    prefs.saveThemeConfig(updated)
                                },
                                onSendRawCommand = { cmd, payload -> ble.sendRawCommand(cmd, payload) },
                                onClearLogs = { ble.clearLogs() }
                            )
                        }
                    }
                }
            }
        }
    }
}
