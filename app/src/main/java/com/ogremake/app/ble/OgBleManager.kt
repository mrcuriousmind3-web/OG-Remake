package com.ogremake.app.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.ogremake.app.model.BleLogEntry
import com.ogremake.app.model.HeartRateSnapshot
import com.ogremake.app.model.OgWatchDefaults
import com.ogremake.app.model.ProtocolVersion
import com.ogremake.app.model.ScannedWatch
import com.ogremake.app.model.SleepSegment
import com.ogremake.app.model.SleepStageType
import com.ogremake.app.model.SleepSummary
import com.ogremake.app.model.StepStats
import com.ogremake.app.model.VitalsSnapshot
import com.ogremake.app.model.WatchAlarm
import com.ogremake.app.model.WatchConnectionState
import com.ogremake.app.model.WatchFaceLayout
import com.ogremake.app.model.WatchSettingsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OgBleManager(private val context: Context) {

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val mainHandler = Handler(Looper.getMainLooper())
    private val assembler = CrrepaPacketAssembler()

    private var gatt: BluetoothGatt? = null
    private var charFee1: BluetoothGattCharacteristic? = null
    private var charFee2: BluetoothGattCharacteristic? = null
    private var charFee3: BluetoothGattCharacteristic? = null
    private var charFee5: BluetoothGattCharacteristic? = null
    private var charFee6: BluetoothGattCharacteristic? = null
    private var charFee7: BluetoothGattCharacteristic? = null
    private var charFee8: BluetoothGattCharacteristic? = null
    private var charBattery: BluetoothGattCharacteristic? = null
    private var charHeartRate: BluetoothGattCharacteristic? = null
    private var charSwRevision: BluetoothGattCharacteristic? = null

    private val notifyQueue = ArrayDeque<BluetoothGattCharacteristic>()
    private val writeQueue = ArrayDeque<PendingWrite>()
    private var activeWrite: PendingWrite? = null
    private var activeWriteOffset = 0

    private var pendingWallpaper: EncodedWallpaper? = null
    private var pendingWallpaperLayout: WatchFaceLayout? = null
    private var handshakeTimeoutRunnable: Runnable? = null
    private var scanStopRunnable: Runnable? = null

    private var mtuPayloadLimit: Int = 20
    private var protocolVersion: ProtocolVersion = ProtocolVersion.V2

    private val _connectionState = MutableStateFlow(WatchConnectionState.DISCONNECTED)
    val connectionState: StateFlow<WatchConnectionState> = _connectionState.asStateFlow()

    private val _isDemoMode = MutableStateFlow(false)
    val isDemoMode: StateFlow<Boolean> = _isDemoMode.asStateFlow()

    private val _connectedName = MutableStateFlow(OgWatchDefaults.DEFAULT_WATCH_NAME)
    val connectedName: StateFlow<String> = _connectedName.asStateFlow()

    private val _connectedMac = MutableStateFlow(OgWatchDefaults.DEFAULT_WATCH_MAC)
    val connectedMac: StateFlow<String> = _connectedMac.asStateFlow()

    private val _firmwareVersion = MutableStateFlow(OgWatchDefaults.DEFAULT_FIRMWARE)
    val firmwareVersion: StateFlow<String> = _firmwareVersion.asStateFlow()

    private val _batteryLevel = MutableStateFlow(0)
    val batteryLevel: StateFlow<Int> = _batteryLevel.asStateFlow()

    private val _protocolText = MutableStateFlow("MOYOUNG-V2")
    val protocolText: StateFlow<String> = _protocolText.asStateFlow()

    private val _scannedWatches = MutableStateFlow<List<ScannedWatch>>(emptyList())
    val scannedWatches: StateFlow<List<ScannedWatch>> = _scannedWatches.asStateFlow()

    private val _stepStats = MutableStateFlow(StepStats())
    val stepStats: StateFlow<StepStats> = _stepStats.asStateFlow()

    private val _heartRate = MutableStateFlow(HeartRateSnapshot())
    val heartRate: StateFlow<HeartRateSnapshot> = _heartRate.asStateFlow()

    private val _sleepSummary = MutableStateFlow(SleepSummary())
    val sleepSummary: StateFlow<SleepSummary> = _sleepSummary.asStateFlow()

    private val _vitals = MutableStateFlow(VitalsSnapshot())
    val vitals: StateFlow<VitalsSnapshot> = _vitals.asStateFlow()

    private val _alarms = MutableStateFlow<List<WatchAlarm>>(emptyList())
    val alarms: StateFlow<List<WatchAlarm>> = _alarms.asStateFlow()

    private val _watchFaceLayout = MutableStateFlow(WatchFaceLayout())
    val watchFaceLayout: StateFlow<WatchFaceLayout> = _watchFaceLayout.asStateFlow()

    private val _settings = MutableStateFlow(WatchSettingsState())
    val settings: StateFlow<WatchSettingsState> = _settings.asStateFlow()

    private val _wallpaperProgress = MutableStateFlow<Float?>(null)
    val wallpaperProgress: StateFlow<Float?> = _wallpaperProgress.asStateFlow()

    private val _wallpaperStatus = MutableStateFlow("")
    val wallpaperStatus: StateFlow<String> = _wallpaperStatus.asStateFlow()

    private val _logs = MutableStateFlow<List<BleLogEntry>>(emptyList())
    val logs: StateFlow<List<BleLogEntry>> = _logs.asStateFlow()

    private val _statusMessage = MutableStateFlow("Ready to connect to OG Gravity")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private data class PendingWrite(
        val characteristic: BluetoothGattCharacteristic,
        val payload: ByteArray,
        val summary: String
    )

    fun hasScanPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun hasConnectPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun toggleDemoMode(enabled: Boolean) {
        _isDemoMode.value = enabled
        if (enabled) {
            disconnect(silent = true)
            _connectionState.value = WatchConnectionState.CONNECTED
            _connectedName.value = "${OgWatchDefaults.DEFAULT_WATCH_NAME} (Demo)"
            _connectedMac.value = OgWatchDefaults.DEFAULT_WATCH_MAC
            _firmwareVersion.value = OgWatchDefaults.DEFAULT_FIRMWARE
            _batteryLevel.value = 86
            _stepStats.value = StepStats(
                steps = 6420,
                distanceMeters = 4780,
                caloriesKcal = 285,
                activeMinutes = 52,
                goalSteps = 8000
            )
            _heartRate.value = HeartRateSnapshot(
                liveBpm = 74,
                minBpm = 56,
                maxBpm = 132,
                avgBpm = 76,
                hourlyCurve = listOf(
                    60, 58, 56, 57, 62, 68, 75, 82, 78, 74, 72, 88,
                    118, 132, 95, 80, 76, 74, 79, 85, 73, 69, 65, 62
                ),
                continuousIntervalMin = 30
            )
            _sleepSummary.value = SleepSummary(
                totalSleepMin = 444,
                deepMin = 108,
                lightMin = 252,
                remMin = 84,
                awakeMin = 24,
                segments = listOf(
                    SleepSegment(SleepStageType.LIGHT, 23 * 60 + 15, 24 * 60, 45),
                    SleepSegment(SleepStageType.DEEP, 0, 55, 55),
                    SleepSegment(SleepStageType.LIGHT, 55, 135, 80),
                    SleepSegment(SleepStageType.REM, 135, 175, 40),
                    SleepSegment(SleepStageType.AWAKE, 175, 187, 12),
                    SleepSegment(SleepStageType.DEEP, 187, 240, 53),
                    SleepSegment(SleepStageType.LIGHT, 240, 320, 80),
                    SleepSegment(SleepStageType.REM, 320, 364, 44),
                    SleepSegment(SleepStageType.AWAKE, 364, 376, 12),
                    SleepSegment(SleepStageType.LIGHT, 376, 423, 47)
                )
            )
            _vitals.value = VitalsSnapshot(spo2Percent = 98, systolic = 118, diastolic = 76)
            _alarms.value = listOf(
                WatchAlarm(0, true, 7, 0, 0x3E, "Wake Up"),
                WatchAlarm(1, false, 22, 30, 0x7F, "Wind Down")
            )
            _watchFaceLayout.update { it.copy(supportTpls = listOf(1, 2, 3, 4, 5, 48, 49, 50)) }
            _statusMessage.value = "Previewing with simulated OG Gravity telemetry"
            log("SYS", byteArrayOf(), "Demo mode enabled")
        } else {
            _connectionState.value = WatchConnectionState.DISCONNECTED
            _connectedName.value = OgWatchDefaults.DEFAULT_WATCH_NAME
            _statusMessage.value = "Demo mode disabled — ready for live watch"
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _statusMessage.value = "Turn on Bluetooth to scan for OG Gravity"
            return
        }
        if (!hasScanPermission() || !hasConnectPermission()) {
            _statusMessage.value = "Bluetooth / Location permission required"
            return
        }
        val scanner = adapter.bluetoothLeScanner ?: run {
            _statusMessage.value = "BLE Scanner unavailable on this device"
            return
        }

        _isDemoMode.value = false
        _scannedWatches.value = emptyList()
        _connectionState.value = WatchConnectionState.SCANNING
        _statusMessage.value = "Scanning for OG Gravity & Crrepa watches..."

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(null, settings, leScanCallback)
        }.onFailure { err ->
            _connectionState.value = WatchConnectionState.DISCONNECTED
            _statusMessage.value = "Scan failed: ${err.message}"
            return
        }

        scanStopRunnable?.let { mainHandler.removeCallbacks(it) }
        val stopTask = Runnable { stopScan() }
        scanStopRunnable = stopTask
        mainHandler.postDelayed(stopTask, 12_000L)
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanStopRunnable?.let { mainHandler.removeCallbacks(it) }
        scanStopRunnable = null
        if (hasScanPermission()) {
            runCatching { bluetoothAdapter?.bluetoothLeScanner?.stopScan(leScanCallback) }
        }
        if (_connectionState.value == WatchConnectionState.SCANNING) {
            _connectionState.value = WatchConnectionState.DISCONNECTED
            _statusMessage.value = if (_scannedWatches.value.isEmpty()) {
                "No BLE devices found nearby — ensure watch isn't paired to another app"
            } else {
                "Found ${_scannedWatches.value.size} device(s)"
            }
        }
    }

    private val leScanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val addr = device.address ?: return
            val name = (result.scanRecord?.deviceName ?: device.name).orEmpty().ifBlank { "Unknown BLE" }
            val hasFeea = result.scanRecord?.serviceUuids?.any {
                it.uuid.toString().contains(CrrepaUuids.SERVICE_CRREPA_SHORT, ignoreCase = true)
            } == true
            val isMatch = name.contains("OG", ignoreCase = true) ||
                name.contains("Gravity", ignoreCase = true) ||
                name.contains("QEQ", ignoreCase = true) ||
                addr.equals(OgWatchDefaults.DEFAULT_WATCH_MAC, ignoreCase = true) ||
                addr.equals("E4:39:96:52:58:DD", ignoreCase = true) ||
                hasFeea

            val entry = ScannedWatch(
                name = name,
                address = addr,
                rssi = result.rssi,
                isOgMatch = isMatch
            )

            _scannedWatches.update { list ->
                val filtered = list.filterNot { it.address == addr }
                (filtered + entry).sortedWith(
                    compareByDescending<ScannedWatch> { it.isOgMatch }.thenByDescending { it.rssi }
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToMac(macAddress: String, displayName: String? = null) {
        val normalized = macAddress.trim().uppercase(Locale.US)
        if (!BluetoothAdapter.checkBluetoothAddress(normalized)) {
            _statusMessage.value = "Invalid MAC address: $macAddress"
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _statusMessage.value = "Please turn on Bluetooth first"
            return
        }
        if (!hasConnectPermission()) {
            _statusMessage.value = "Bluetooth Connect permission required"
            return
        }

        stopScan()
        disconnect(silent = true)
        _isDemoMode.value = false

        _connectedMac.value = normalized
        if (!displayName.isNullOrBlank()) {
            _connectedName.value = displayName
        }
        _connectionState.value = WatchConnectionState.CONNECTING
        _statusMessage.value = "Connecting to $normalized..."
        log("SYS", byteArrayOf(), "Connecting GATT -> $normalized")

        val device = adapter.getRemoteDevice(normalized)
        gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    fun disconnect(silent: Boolean = false) {
        handshakeTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        handshakeTimeoutRunnable = null
        writeQueue.clear()
        notifyQueue.clear()
        activeWrite = null
        activeWriteOffset = 0
        assembler.reset()
        clearCharacteristics()

        if (hasConnectPermission()) {
            runCatching {
                gatt?.disconnect()
                gatt?.close()
            }
        }
        gatt = null
        if (!silent) {
            _connectionState.value = WatchConnectionState.DISCONNECTED
            _statusMessage.value = "Disconnected"
            log("SYS", byteArrayOf(), "Disconnected")
        }
    }

    private fun clearCharacteristics() {
        charFee1 = null
        charFee2 = null
        charFee3 = null
        charFee5 = null
        charFee6 = null
        charFee7 = null
        charFee8 = null
        charBattery = null
        charHeartRate = null
        charSwRevision = null
        mtuPayloadLimit = 20
        protocolVersion = ProtocolVersion.V2
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                mainHandler.post {
                    _connectionState.value = WatchConnectionState.HANDSHAKING
                    _statusMessage.value = "Discovering watch GATT services..."
                    val devName = runCatching { g.device.name }.getOrNull()
                    if (!devName.isNullOrBlank()) _connectedName.value = devName
                }
                g.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                mainHandler.post {
                    _connectionState.value = WatchConnectionState.DISCONNECTED
                    _statusMessage.value = "Watch disconnected (status=$status)"
                    log("SYS", byteArrayOf(), "GATT disconnected status=$status")
                }
                runCatching { g.close() }
                if (gatt === g) gatt = null
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                mainHandler.post { _statusMessage.value = "Service discovery failed ($status)" }
                return
            }

            notifyQueue.clear()
            for (service in g.services) {
                val sUuid = service.uuid.toString().lowercase(Locale.US)
                for (ch in service.characteristics) {
                    val cUuid = ch.uuid.toString().lowercase(Locale.US)
                    when {
                        sUuid.contains(CrrepaUuids.SERVICE_CRREPA_SHORT) -> when {
                            cUuid.contains(CrrepaUuids.CHAR_FEE1_SHORT) -> charFee1 = ch
                            cUuid.contains(CrrepaUuids.CHAR_FEE2_SHORT) -> charFee2 = ch
                            cUuid.contains(CrrepaUuids.CHAR_FEE3_SHORT) -> charFee3 = ch
                            cUuid.contains(CrrepaUuids.CHAR_FEE5_SHORT) -> charFee5 = ch
                            cUuid.contains(CrrepaUuids.CHAR_FEE6_SHORT) -> charFee6 = ch
                            cUuid.contains(CrrepaUuids.CHAR_FEE7_SHORT) -> charFee7 = ch
                            cUuid.contains(CrrepaUuids.CHAR_FEE8_SHORT) -> charFee8 = ch
                        }
                        sUuid.contains(CrrepaUuids.SERVICE_DEVICE_INFO_SHORT) -> when {
                            cUuid.contains(CrrepaUuids.CHAR_SOFTWARE_REVISION_SHORT) -> charSwRevision = ch
                        }
                        sUuid.contains(CrrepaUuids.SERVICE_BATTERY_SHORT) -> when {
                            cUuid.contains(CrrepaUuids.CHAR_BATTERY_LEVEL_SHORT) -> charBattery = ch
                        }
                        sUuid.contains(CrrepaUuids.SERVICE_HEART_RATE_SHORT) -> when {
                            cUuid.contains(CrrepaUuids.CHAR_HEART_RATE_MEASUREMENT_SHORT) -> charHeartRate = ch
                        }
                    }
                }
            }

            listOfNotNull(charFee3, charHeartRate, charFee7, charFee8, charFee1).forEach {
                if ((it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                    notifyQueue.addLast(it)
                }
            }

            if (charFee2 == null || charFee3 == null) {
                mainHandler.post {
                    _statusMessage.value = "Warning: Crrepa FEEA service not found on device"
                    log("ERR", byteArrayOf(), "Missing FEE2/FEE3 on ${g.device.address}")
                }
            }

            enableNextNotification(g)
        }

        @SuppressLint("MissingPermission")
        override fun onDescriptorWrite(
            g: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (notifyQueue.isNotEmpty()) {
                enableNextNotification(g)
            } else {
                startProtocolHandshake(g)
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
            val usable = (minOf(mtu, 255) - 3).coerceAtLeast(20)
            mtuPayloadLimit = if (usable > 20) (usable and 3.inv()).coerceAtLeast(20) else 20
            mainHandler.post {
                log("SYS", byteArrayOf(), "MTU=$mtu -> chunk=$mtuPayloadLimit")
                finishHandshakeAndInitialSync()
            }
        }

        @Deprecated("Required for API < 33")
        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            handleCharacteristicRead(g, characteristic, characteristic.value ?: ByteArray(0))
        }

        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            handleCharacteristicRead(g, characteristic, value)
        }

        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            advanceWrite(g)
        }

        @Deprecated("Required for API < 33")
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            handleNotification(characteristic, characteristic.value ?: ByteArray(0))
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleNotification(characteristic, value)
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableNextNotification(g: BluetoothGatt) {
        val ch = notifyQueue.removeFirstOrNull()
        if (ch == null) {
            startProtocolHandshake(g)
            return
        }
        g.setCharacteristicNotification(ch, true)
        val cccd = ch.getDescriptor(CrrepaUuids.CCCD)
        if (cccd != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                g.writeDescriptor(cccd)
            }
        } else {
            enableNextNotification(g)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startProtocolHandshake(g: BluetoothGatt) {
        val revChar = charSwRevision
        if (revChar != null) {
            g.readCharacteristic(revChar)
            val fallback = Runnable {
                if (_connectionState.value == WatchConnectionState.HANDSHAKING) {
                    applyProtocolAndRequestMtu(g, "MOYOUNG-V2")
                }
            }
            handshakeTimeoutRunnable = fallback
            mainHandler.postDelayed(fallback, 2500L)
        } else {
            enqueueWrite(charFee2, CrrepaProtocol.queryProtocolVersion(20), "Query protocol version")
            val fallback = Runnable {
                if (_connectionState.value == WatchConnectionState.HANDSHAKING) {
                    applyProtocolAndRequestMtu(g, "MOYOUNG-V2")
                }
            }
            handshakeTimeoutRunnable = fallback
            mainHandler.postDelayed(fallback, 2500L)
        }
    }

    @SuppressLint("MissingPermission")
    private fun applyProtocolAndRequestMtu(g: BluetoothGatt, rawVersion: String) {
        handshakeTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        handshakeTimeoutRunnable = null
        protocolVersion = CrrepaParsers.parseProtocolVersion(rawVersion)
        mainHandler.post { _protocolText.value = protocolVersion.tag }
        if (protocolVersion != ProtocolVersion.V1) {
            val requested = runCatching { g.requestMtu(512) }.getOrDefault(false)
            if (!requested) {
                mainHandler.post { finishHandshakeAndInitialSync() }
            }
        } else {
            mtuPayloadLimit = 20
            mainHandler.post { finishHandshakeAndInitialSync() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun finishHandshakeAndInitialSync() {
        if (_connectionState.value == WatchConnectionState.CONNECTED) return
        _connectionState.value = WatchConnectionState.CONNECTED
        _statusMessage.value = "Connected to ${_connectedName.value} (${protocolVersion.tag})"
        log("SYS", byteArrayOf(), "Handshake complete (${protocolVersion.tag}, mtu=$mtuPayloadLimit)")

        charBattery?.let { runCatching { gatt?.readCharacteristic(it) } }
        syncAllWatchData()
    }

    private fun handleCharacteristicRead(
        g: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray
    ) {
        val uuid = characteristic.uuid.toString().lowercase(Locale.US)
        when {
            uuid.contains(CrrepaUuids.CHAR_BATTERY_LEVEL_SHORT) && value.isNotEmpty() -> {
                val pct = CrrepaParsers.u8(value[0]).coerceIn(0, 100)
                mainHandler.post { _batteryLevel.value = pct }
                log("RX", value, "Battery = $pct%")
            }
            uuid.contains(CrrepaUuids.CHAR_SOFTWARE_REVISION_SHORT) -> {
                val text = String(value, StandardCharsets.UTF_8).trim()
                log("RX", value, "SW Revision = $text")
                applyProtocolAndRequestMtu(g, text)
            }
        }
    }

    private fun handleNotification(characteristic: BluetoothGattCharacteristic, value: ByteArray) {
        val uuid = characteristic.uuid.toString().lowercase(Locale.US)
        when {
            uuid.contains(CrrepaUuids.CHAR_BATTERY_LEVEL_SHORT) && value.isNotEmpty() -> {
                val pct = CrrepaParsers.u8(value[0]).coerceIn(0, 100)
                mainHandler.post { _batteryLevel.value = pct }
                log("RX", value, "Battery notify = $pct%")
            }
            uuid.contains(CrrepaUuids.CHAR_FEE1_SHORT) -> {
                val steps = CrrepaParsers.parseStepBytes3(value, _stepStats.value.goalSteps)
                if (steps != null) {
                    mainHandler.post { _stepStats.value = steps }
                    log("RX", value, "Live steps = ${steps.steps}")
                }
            }
            uuid.contains(CrrepaUuids.CHAR_HEART_RATE_MEASUREMENT_SHORT) -> {
                if (value.size >= 2) {
                    val bpm = CrrepaParsers.u8(value[1])
                    if (bpm in 30..220) {
                        mainHandler.post {
                            _heartRate.update { it.copy(liveBpm = bpm) }
                        }
                    }
                }
            }
            uuid.contains(CrrepaUuids.CHAR_FEE3_SHORT) -> {
                val packet = assembler.feed(value) ?: return
                handleCrrepaPacket(packet)
            }
        }
    }

    private fun handleCrrepaPacket(packet: ParsedBlePacket) {
        val cmd = packet.cmd
        val data = packet.payload
        log("RX", data, "CMD 0x%02X (%d bytes)".format(cmd, data.size))

        mainHandler.post {
            when (cmd) {
                0x2E -> {
                    val fw = String(data, StandardCharsets.UTF_8).trim()
                    if (fw.isNotEmpty()) _firmwareVersion.value = fw
                }
                0x5A -> {
                    if (data.isNotEmpty() && CrrepaParsers.u8(data[0]) == 0) {
                        val ver = String(data, 1, data.size - 1, StandardCharsets.UTF_8).trim()
                        gatt?.let { applyProtocolAndRequestMtu(it, ver) }
                    }
                }
                0x32 -> {
                    val summary = CrrepaParsers.parseSleep3Byte(data)
                    if (summary.totalSleepMin > 0 || summary.segments.isNotEmpty()) {
                        _sleepSummary.value = summary
                    }
                }
                0x33 -> {
                    if (data.size >= 9) {
                        CrrepaParsers.parseStepBytes3(data, _stepStats.value.goalSteps)?.let {
                            _stepStats.value = it
                        }
                    } else if (data.size >= 3) {
                        val summary = CrrepaParsers.parseSleep3Byte(data)
                        if (summary.totalSleepMin > 0) _sleepSummary.value = summary
                    }
                }
                0xB6 -> {
                    if (data.size >= 2) {
                        val sub = CrrepaParsers.u8(data[0])
                        val body = data.copyOfRange(2, data.size)
                        if (sub == 0) {
                            CrrepaParsers.parseStepBytes3(body, _stepStats.value.goalSteps)?.let {
                                _stepStats.value = it
                            }
                        } else if (sub == 1) {
                            val summary = CrrepaParsers.parseSleep3Byte(body)
                            if (summary.totalSleepMin > 0 || summary.segments.isNotEmpty()) {
                                _sleepSummary.value = summary
                            }
                        }
                    }
                }
                0x35, 0x36 -> {
                    val curve = CrrepaParsers.parseHeartRateCurve(data, skipFirstByte = true)
                    val nonZero = curve.filter { it > 0 }
                    if (nonZero.isNotEmpty()) {
                        _heartRate.update {
                            it.copy(
                                hourlyCurve = curve,
                                minBpm = nonZero.min(),
                                maxBpm = nonZero.max(),
                                avgBpm = nonZero.average().toInt()
                            )
                        }
                    }
                }
                0x68 -> {
                    if (data.isNotEmpty()) {
                        val bpm = CrrepaParsers.u8(data[0])
                        if (bpm in 30..220) {
                            _heartRate.update { it.copy(liveBpm = bpm, isMeasuring = false) }
                        }
                    }
                }
                0x6B -> {
                    if (data.isNotEmpty()) {
                        val spo2 = CrrepaParsers.u8(data[0])
                        if (spo2 in 70..100) {
                            _vitals.update { it.copy(spo2Percent = spo2, isMeasuringSpo2 = false) }
                        }
                    }
                }
                0x69 -> {
                    if (data.size >= 3) {
                        val sys = CrrepaParsers.u8(data[1])
                        val dia = CrrepaParsers.u8(data[2])
                        if (sys > 0 && dia > 0) {
                            _vitals.update { it.copy(systolic = sys, diastolic = dia, isMeasuringBp = false) }
                        }
                    }
                }
                0x21 -> {
                    _alarms.value = CrrepaParsers.parseAlarms(data, offset = 0)
                }
                0xB9 -> {
                    if (data.size >= 3 && CrrepaParsers.u8(data[0]) == 0x05) {
                        val sub = CrrepaParsers.u8(data[1])
                        if (sub == 0x04) {
                            _alarms.value = CrrepaParsers.parseAlarms(data, offset = 3)
                        }
                    }
                }
                0x39 -> {
                    _watchFaceLayout.value = CrrepaParsers.parseWatchFaceLayout(data, _watchFaceLayout.value)
                }
                0x29 -> {
                    CrrepaParsers.parseSupportWatchFaces(data)?.let { (displayIdx, tpls) ->
                        _watchFaceLayout.update {
                            it.copy(
                                activeFaceIndex = displayIdx,
                                supportTpls = if (tpls.isNotEmpty()) tpls else it.supportTpls
                            )
                        }
                    }
                }
                0x7F -> {
                    if (data.isNotEmpty()) {
                        _settings.update { it.copy(brightness = CrrepaParsers.u8(data[0]).coerceIn(0, 5)) }
                    }
                }
                0x6E, 0xB7 -> handleWallpaperAck(cmd, data)
            }
        }
    }

    private fun handleWallpaperAck(cmd: Int, data: ByteArray) {
        val wp = pendingWallpaper ?: return
        val layout = pendingWallpaperLayout ?: _watchFaceLayout.value

        val ackBytes = if (cmd == 0xB7 && data.size >= 3 && CrrepaParsers.u8(data[0]) == 0x01) {
            data.copyOfRange(1, data.size)
        } else {
            data
        }
        if (ackBytes.size < 2) return

        val isCrcStep = if (ackBytes.size == 2) {
            CrrepaParsers.u16be(ackBytes[0], ackBytes[1]) == 0xFFFF
        } else {
            false
        }

        if (isCrcStep) {
            _wallpaperProgress.value = 1f
            _wallpaperStatus.value = "Verifying CRC & applying watch face layout..."
            enqueueWrite(
                charFee2,
                WallpaperEncoder.buildCrcResultCommand(true, layout.compression, mtuPayloadLimit),
                "Wallpaper CRC OK"
            )
            enqueueWrite(
                charFee2,
                CrrepaProtocol.sendWatchFaceLayout(layout, wp.md5Hex32, mtuPayloadLimit),
                "Apply watch face layout"
            )
            pendingWallpaper = null
            pendingWallpaperLayout = null
            _wallpaperProgress.value = null
            _wallpaperStatus.value = "Wallpaper uploaded to watch!"
            return
        }

        val offset = if (ackBytes.size >= 4) {
            CrrepaParsers.u32le(ackBytes, 0).toInt()
        } else {
            CrrepaParsers.u16be(ackBytes[0], ackBytes[1])
        }

        if (offset < 0 || offset >= wp.bytes.size) {
            return
        }

        val chunkLimit = if (protocolVersion == ProtocolVersion.V2) mtuPayloadLimit else 256
        val end = minOf(offset + chunkLimit, wp.bytes.size)
        val chunk = wp.bytes.copyOfRange(offset, end)
        val targetChar = charFee6 ?: charFee2
        _wallpaperProgress.value = (end.toFloat() / wp.bytes.size.toFloat()).coerceIn(0f, 0.99f)
        _wallpaperStatus.value = "Uploading ${(end * 100) / wp.bytes.size}% ($end / ${wp.bytes.size} B)"
        enqueueWrite(targetChar, chunk, "Wallpaper chunk @$offset (${chunk.size}B)")
    }

    // --- Public Commands ---

    fun syncAllWatchData() {
        if (_isDemoMode.value) {
            _statusMessage.value = "Demo telemetry refreshed"
            return
        }
        sendCommand(CrrepaProtocol.syncTime(mtuPayloadLimit), "Sync time")
        sendCommand(CrrepaProtocol.queryFirmwareVersion(mtuPayloadLimit), "Query firmware")
        sendCommand(CrrepaProtocol.queryWatchFaceLayout(mtuPayloadLimit), "Query watchface layout")
        sendCommand(CrrepaProtocol.queryDisplayWatchFace(mtuPayloadLimit), "Query active face & TPLs")
        sendCommand(CrrepaProtocol.queryTodaySteps(mtuPayloadLimit), "Query steps")
        sendCommand(CrrepaProtocol.queryTodaySleep(mtuPayloadLimit), "Query sleep")
        sendCommand(CrrepaProtocol.queryHistorySleep(0, true, mtuPayloadLimit), "Query REM sleep")
        sendCommand(CrrepaProtocol.queryToday24hHeartRate(mtuPayloadLimit), "Query 24h HR")
        sendCommand(CrrepaProtocol.queryNewAlarms(mtuPayloadLimit), "Query new alarms")
        sendCommand(CrrepaProtocol.queryLegacyAlarms(mtuPayloadLimit), "Query legacy alarms")
        sendCommand(CrrepaProtocol.queryBrightness(mtuPayloadLimit), "Query brightness")
    }

    fun startOrStopHeartRate(start: Boolean) {
        _heartRate.update { it.copy(isMeasuring = start) }
        if (_isDemoMode.value) {
            if (start) {
                mainHandler.postDelayed({
                    _heartRate.update { it.copy(liveBpm = (68..84).random(), isMeasuring = false) }
                }, 1400L)
            }
            return
        }
        sendCommand(CrrepaProtocol.setDynamicHeartRate(start, mtuPayloadLimit), if (start) "Start HR" else "Stop HR")
    }

    fun setContinuousHeartRateInterval(minutes: Int) {
        _heartRate.update { it.copy(continuousIntervalMin = minutes) }
        if (!_isDemoMode.value) {
            sendCommand(CrrepaProtocol.setTimingHeartRateInterval(minutes, mtuPayloadLimit), "Timed HR=$minutes min")
        }
    }

    fun startOrStopSpO2(start: Boolean) {
        _vitals.update { it.copy(isMeasuringSpo2 = start) }
        if (_isDemoMode.value) {
            if (start) {
                mainHandler.postDelayed({
                    _vitals.update { it.copy(spo2Percent = (97..99).random(), isMeasuringSpo2 = false) }
                }, 1500L)
            }
            return
        }
        sendCommand(CrrepaProtocol.setMeasureBloodOxygen(start, mtuPayloadLimit), "SpO2 start=$start")
    }

    fun startOrStopBloodPressure(start: Boolean) {
        _vitals.update { it.copy(isMeasuringBp = start) }
        if (_isDemoMode.value) {
            if (start) {
                mainHandler.postDelayed({
                    _vitals.update {
                        it.copy(systolic = (114..124).random(), diastolic = (72..80).random(), isMeasuringBp = false)
                    }
                }, 1600L)
            }
            return
        }
        sendCommand(CrrepaProtocol.setMeasureBloodPressure(start, mtuPayloadLimit), "BP start=$start")
    }

    fun saveAlarm(alarm: WatchAlarm) {
        _alarms.update { list ->
            val rest = list.filterNot { it.id == alarm.id }
            (rest + alarm).sortedBy { it.hour * 60 + it.minute }
        }
        if (!_isDemoMode.value) {
            sendCommand(CrrepaProtocol.sendNewAlarm(alarm, mtuPayloadLimit), "Send new alarm ${alarm.id}")
            sendCommand(CrrepaProtocol.sendLegacyAlarm(alarm, mtuPayloadLimit), "Send legacy alarm ${alarm.id}")
        }
    }

    fun deleteAlarm(alarmId: Int) {
        _alarms.update { list -> list.filterNot { it.id == alarmId } }
        if (!_isDemoMode.value) {
            sendCommand(CrrepaProtocol.deleteNewAlarm(alarmId, mtuPayloadLimit), "Delete alarm $alarmId")
        }
    }

    fun selectBuiltInWatchFace(index: Int) {
        _watchFaceLayout.update { it.copy(activeFaceIndex = index) }
        if (!_isDemoMode.value) {
            sendCommand(CrrepaProtocol.setDisplayWatchFace(index, mtuPayloadLimit), "Select watch face $index")
        }
    }

    fun uploadCustomWallpaper(bitmap: Bitmap, layout: WatchFaceLayout) {
        _watchFaceLayout.value = layout
        val encoded = WallpaperEncoder.encodeForWatch(bitmap, layout)
        if (_isDemoMode.value) {
            _wallpaperStatus.value = "Demo encoded ${encoded.bytes.size}B (RLE=${encoded.isRle}, MD5=${encoded.md5Hex32.take(8)}...)"
            return
        }
        pendingWallpaper = encoded
        pendingWallpaperLayout = layout
        _wallpaperProgress.value = 0.01f
        _wallpaperStatus.value = "Starting wallpaper transfer (${encoded.bytes.size} bytes)..."
        sendCommand(
            WallpaperEncoder.buildStartCommand(encoded.bytes.size, layout.compression, mtuPayloadLimit),
            "Start wallpaper upload (${encoded.bytes.size}B)"
        )
    }

    fun applyWatchFaceLayoutOnly(layout: WatchFaceLayout, md5Hex32: String = "0".repeat(32)) {
        _watchFaceLayout.value = layout
        if (!_isDemoMode.value) {
            sendCommand(
                CrrepaProtocol.sendWatchFaceLayout(layout, md5Hex32, mtuPayloadLimit),
                "Update watch face layout"
            )
        }
    }

    fun findWatch() {
        if (!_isDemoMode.value) sendCommand(CrrepaProtocol.findWatch(mtuPayloadLimit), "Find watch")
    }

    fun toggleCameraRemote(active: Boolean) {
        _settings.update { it.copy(cameraRemoteActive = active) }
        if (!_isDemoMode.value) {
            val pkt = if (active) CrrepaProtocol.enterCameraView(mtuPayloadLimit) else CrrepaProtocol.exitCameraView(mtuPayloadLimit)
            sendCommand(pkt, if (active) "Enter Camera Remote" else "Exit Camera Remote")
        }
    }

    fun sendWatchAlert(message: String) {
        val text = message.trim().ifEmpty { "OG Remake: Hello from OG Space!" }
        sendCommand(CrrepaProtocol.sendNotificationMessage(15, text, mtuPayloadLimit), "Send watch alert")
    }

    fun updateGoalSteps(goal: Int) {
        _stepStats.update { it.copy(goalSteps = goal) }
        if (!_isDemoMode.value) {
            sendCommand(CrrepaProtocol.setGoalSteps(goal, mtuPayloadLimit), "Set goal steps=$goal")
        }
    }

    fun updateBrightness(level: Int) {
        _settings.update { it.copy(brightness = level) }
        if (!_isDemoMode.value) {
            sendCommand(CrrepaProtocol.setBrightness(level, mtuPayloadLimit), "Brightness=$level")
        }
    }

    fun updateRaiseToWake(enabled: Boolean) {
        _settings.update { it.copy(raiseToWake = enabled) }
        if (!_isDemoMode.value) {
            sendCommand(CrrepaProtocol.setQuickView(enabled, mtuPayloadLimit), "QuickView=$enabled")
        }
    }

    fun updateTimeFormat(is24h: Boolean) {
        _settings.update { it.copy(is24Hour = is24h) }
        if (!_isDemoMode.value) {
            sendCommand(CrrepaProtocol.setTimeSystem(is24h, mtuPayloadLimit), "24h=$is24h")
        }
    }

    fun updateUnitSystem(isMetric: Boolean) {
        _settings.update { it.copy(isMetric = isMetric) }
        if (!_isDemoMode.value) {
            sendCommand(CrrepaProtocol.setMetricSystem(isMetric, mtuPayloadLimit), "Metric=$isMetric")
        }
    }

    fun updateSedentaryReminder(enabled: Boolean, startH: Int = 9, endH: Int = 21, periodMin: Int = 60) {
        _settings.update {
            it.copy(
                sedentaryEnabled = enabled,
                sedentaryStartH = startH,
                sedentaryEndH = endH,
                sedentaryPeriodMin = periodMin
            )
        }
        if (!_isDemoMode.value) {
            sendCommand(CrrepaProtocol.setSedentaryReminder(enabled, mtuPayloadLimit), "Sedentary=$enabled")
            if (enabled) {
                sendCommand(
                    CrrepaProtocol.setSedentaryPeriod(periodMin, 50, startH, endH, mtuPayloadLimit),
                    "Sedentary period"
                )
            }
        }
    }

    fun updateDrinkWaterReminder(enabled: Boolean, startH: Int = 9, count: Int = 8, periodMin: Int = 90) {
        _settings.update {
            it.copy(
                drinkWaterEnabled = enabled,
                drinkWaterStartH = startH,
                drinkWaterCount = count,
                drinkWaterPeriodMin = periodMin
            )
        }
        if (!_isDemoMode.value) {
            sendCommand(
                CrrepaProtocol.setDrinkWaterReminder(enabled, startH, 0, count, periodMin, 0, mtuPayloadLimit),
                "DrinkWater=$enabled"
            )
        }
    }

    fun updateDoNotDisturb(enabled: Boolean, startH: Int, startM: Int, endH: Int, endM: Int) {
        _settings.update {
            it.copy(
                dndEnabled = enabled,
                dndStartH = startH,
                dndStartM = startM,
                dndEndH = endH,
                dndEndM = endM
            )
        }
        if (!_isDemoMode.value) {
            val pkt = if (enabled) {
                CrrepaProtocol.setDoNotDisturb(startH, startM, endH, endM, mtuPayloadLimit)
            } else {
                CrrepaProtocol.setDoNotDisturb(0, 0, 0, 0, mtuPayloadLimit)
            }
            sendCommand(pkt, "DND=$enabled")
        }
    }

    fun pushWeather(city: String, tempC: Int, weatherId: Int) {
        _settings.update { it.copy(weatherCity = city, temperatureC = tempC, weatherCode = weatherId) }
        if (!_isDemoMode.value && _connectionState.value == WatchConnectionState.CONNECTED) {
            sendCommand(
                CrrepaProtocol.sendWeatherV2(city, weatherId, tempC, mtu = mtuPayloadLimit),
                "Weather $city ${tempC}C"
            )
        }
    }

    fun sendRawCommand(cmdByte: Int, payload: ByteArray) {
        val packet = CrrepaProtocol.buildPacket(cmdByte, payload, mtuPayloadLimit)
        sendCommand(packet, "Raw CMD 0x%02X".format(cmdByte and 0xFF))
    }

    fun sendCommand(bytes: ByteArray, summary: String) {
        if (_isDemoMode.value) {
            log("TX", bytes, "$summary (demo)")
            return
        }
        enqueueWrite(charFee2, bytes, summary)
    }

    private fun enqueueWrite(ch: BluetoothGattCharacteristic?, bytes: ByteArray, summary: String) {
        if (ch == null || gatt == null) {
            log("ERR", bytes, "Cannot send ($summary): not connected")
            return
        }
        synchronized(writeQueue) {
            writeQueue.addLast(PendingWrite(ch, bytes, summary))
            if (activeWrite == null) {
                startNextWriteLocked()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startNextWriteLocked() {
        val next = writeQueue.removeFirstOrNull() ?: return
        activeWrite = next
        activeWriteOffset = 0
        log("TX", next.payload, next.summary)
        writeCurrentChunkLocked()
    }

    @SuppressLint("MissingPermission")
    private fun writeCurrentChunkLocked() {
        val g = gatt ?: run {
            activeWrite = null
            return
        }
        val current = activeWrite ?: return
        val remaining = current.payload.size - activeWriteOffset
        if (remaining <= 0) {
            activeWrite = null
            startNextWriteLocked()
            return
        }
        val chunkLen = minOf(remaining, mtuPayloadLimit)
        val chunk = current.payload.copyOfRange(activeWriteOffset, activeWriteOffset + chunkLen)
        activeWriteOffset += chunkLen

        val writeType = if (protocolVersion != ProtocolVersion.V1 &&
            (current.characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
        ) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }

        val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeCharacteristic(current.characteristic, chunk, writeType) ==
                android.bluetooth.BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            current.characteristic.writeType = writeType
            @Suppress("DEPRECATION")
            current.characteristic.value = chunk
            @Suppress("DEPRECATION")
            g.writeCharacteristic(current.characteristic)
        }

        if (!ok) {
            log("ERR", chunk, "writeCharacteristic failed for ${current.summary}")
            activeWrite = null
            startNextWriteLocked()
        }
    }

    private fun advanceWrite(g: BluetoothGatt) {
        synchronized(writeQueue) {
            if (gatt !== g) return
            val current = activeWrite
            if (current != null && activeWriteOffset < current.payload.size) {
                writeCurrentChunkLocked()
            } else {
                activeWrite = null
                startNextWriteLocked()
            }
        }
    }

    private fun log(direction: String, bytes: ByteArray, summary: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = BleLogEntry(
            timestamp = ts,
            direction = direction,
            hex = if (bytes.isEmpty()) "" else CrrepaProtocol.toHexString(bytes),
            summary = summary
        )
        _logs.update { (listOf(entry) + it).take(120) }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }
}
