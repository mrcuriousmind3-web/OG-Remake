package com.ogremake.app.model

import androidx.compose.runtime.Immutable

object OgWatchDefaults {
    const val DEFAULT_WATCH_NAME = "OG Gravity"
    const val DEFAULT_FIRMWARE = "OG-QEQ3-2.0.8"
    // Observed directly on the user's OG Gravity watch screen
    const val DEFAULT_WATCH_MAC = "E4:39:96:52:48:DD"
    const val DEFAULT_WIDTH = 240
    const val DEFAULT_HEIGHT = 280
}

enum class WatchConnectionState(val label: String) {
    DISCONNECTED("Disconnected"),
    SCANNING("Scanning BLE"),
    CONNECTING("Connecting"),
    HANDSHAKING("Handshaking"),
    CONNECTED("Connected")
}

enum class ProtocolVersion(val tag: String) {
    V1("MOYOUNG-V1"),
    V2("MOYOUNG-V2"),
    V3("MOYOUNG-V3")
}

@Immutable
data class ScannedWatch(
    val name: String,
    val address: String,
    val rssi: Int,
    val isOgMatch: Boolean = false
)

@Immutable
data class StepStats(
    val steps: Int = 0,
    val distanceMeters: Int = 0,
    val caloriesKcal: Int = 0,
    val activeMinutes: Int = 0,
    val goalSteps: Int = 8000
) {
    val progress: Float
        get() = if (goalSteps <= 0) 0f else (steps.toFloat() / goalSteps).coerceIn(0f, 1f)
}

@Immutable
data class HeartRateSnapshot(
    val liveBpm: Int = 0,
    val minBpm: Int = 0,
    val maxBpm: Int = 0,
    val avgBpm: Int = 0,
    val hourlyCurve: List<Int> = emptyList(),
    val isMeasuring: Boolean = false,
    val continuousIntervalMin: Int = 30
)

enum class SleepStageType(val code: Int, val label: String) {
    AWAKE(0, "Awake"),
    LIGHT(1, "Light"),
    DEEP(2, "Deep"),
    REM(3, "REM");

    companion object {
        fun fromCode(code: Int): SleepStageType =
            entries.firstOrNull { it.code == code } ?: LIGHT
    }
}

@Immutable
data class SleepSegment(
    val stage: SleepStageType,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val durationMin: Int
)

@Immutable
data class SleepSummary(
    val totalSleepMin: Int = 0,
    val deepMin: Int = 0,
    val lightMin: Int = 0,
    val remMin: Int = 0,
    val awakeMin: Int = 0,
    val segments: List<SleepSegment> = emptyList()
) {
    val totalTrackedMin: Int
        get() = (deepMin + lightMin + remMin + awakeMin).coerceAtLeast(1)

    val deepRatio: Float get() = deepMin.toFloat() / totalTrackedMin
    val lightRatio: Float get() = lightMin.toFloat() / totalTrackedMin
    val remRatio: Float get() = remMin.toFloat() / totalTrackedMin
    val awakeRatio: Float get() = awakeMin.toFloat() / totalTrackedMin

    val qualityScore: Int
        get() {
            if (totalSleepMin <= 0) return 0
            val durationScore = ((totalSleepMin / 480f) * 60f).coerceIn(0f, 60f)
            val deepScore = ((deepRatio / 0.25f) * 25f).coerceIn(0f, 25f)
            val remScore = ((remRatio / 0.20f) * 15f).coerceIn(0f, 15f)
            return (durationScore + deepScore + remScore).toInt().coerceIn(0, 100)
        }
}

@Immutable
data class VitalsSnapshot(
    val spo2Percent: Int = 0,
    val isMeasuringSpo2: Boolean = false,
    val systolic: Int = 0,
    val diastolic: Int = 0,
    val isMeasuringBp: Boolean = false
)

@Immutable
data class WatchAlarm(
    val id: Int,
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val repeatMask: Int = 0x7F,
    val label: String = "Alarm"
) {
    fun repeatLabel(): String {
        if (repeatMask == 0) return "Once"
        if (repeatMask and 0x7F == 0x7F) return "Every day"
        val names = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val selected = names.filterIndexed { idx, _ -> (repeatMask and (1 shl idx)) != 0 }
        return if (selected.isEmpty()) "Once" else selected.joinToString(", ")
    }
}

enum class WatchCompression(val code: Int, val label: String) {
    ORIGINAL(0, "Original RGB565 / RLE"),
    LZO(1, "MiniLZO"),
    SIFLI(2, "Sifli Ezip");

    companion object {
        fun fromCode(code: Int): WatchCompression =
            entries.firstOrNull { it.code == code } ?: ORIGINAL
    }
}

@Immutable
data class WatchFaceLayout(
    val timePosition: Int = 0, // 0 = Above / Top, 1 = Below / Bottom
    val topContent: Int = 1,   // 0 = Off, 1 = Date, 2 = Sleep, 3 = HR, 4 = Steps
    val bottomContent: Int = 4,
    val textColorArgb: Int = 0xFFFFFFFF.toInt(),
    val width: Int = OgWatchDefaults.DEFAULT_WIDTH,
    val height: Int = OgWatchDefaults.DEFAULT_HEIGHT,
    val thumbWidth: Int = 120,
    val thumbHeight: Int = 140,
    val compression: WatchCompression = WatchCompression.ORIGINAL,
    val activeFaceIndex: Int = 1,
    val supportTpls: List<Int> = emptyList()
)

@Immutable
data class WatchSettingsState(
    val brightness: Int = 3,
    val raiseToWake: Boolean = true,
    val is24Hour: Boolean = true,
    val isMetric: Boolean = true,
    val sedentaryEnabled: Boolean = false,
    val sedentaryStartH: Int = 9,
    val sedentaryEndH: Int = 21,
    val sedentaryPeriodMin: Int = 60,
    val drinkWaterEnabled: Boolean = false,
    val drinkWaterStartH: Int = 9,
    val drinkWaterCount: Int = 8,
    val drinkWaterPeriodMin: Int = 90,
    val dndEnabled: Boolean = false,
    val dndStartH: Int = 22,
    val dndStartM: Int = 0,
    val dndEndH: Int = 7,
    val dndEndM: Int = 0,
    val cameraRemoteActive: Boolean = false,
    val weatherCity: String = "Local",
    val temperatureC: Int = 24,
    val weatherCode: Int = 0
)

@Immutable
data class CloudWatchFaceItem(
    val id: Int,
    val previewUrl: String,
    val fileUrl: String,
    val tplId: Int = 0
)

@Immutable
data class BleLogEntry(
    val timestamp: String,
    val direction: String,
    val hex: String,
    val summary: String
)

enum class ThemeSurfaceMode(val label: String) {
    DARK("OG Glass Dark"),
    AMOLED("Pure AMOLED"),
    LIGHT("OG Frosted Light")
}

@Immutable
data class AppThemeConfig(
    val presetId: String = "og_space",
    val surfaceMode: ThemeSurfaceMode = ThemeSurfaceMode.DARK,
    val customAccentArgb: Long? = null,
    val cardCornerDp: Int = 22,
    val glassOpacity: Float = 0.72f,
    val glowIntensity: Float = 0.75f,
    val compactMode: Boolean = false
)
