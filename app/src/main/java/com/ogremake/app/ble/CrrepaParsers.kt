package com.ogremake.app.ble

import com.ogremake.app.model.OgWatchDefaults
import com.ogremake.app.model.ProtocolVersion
import com.ogremake.app.model.SleepSegment
import com.ogremake.app.model.SleepStageType
import com.ogremake.app.model.SleepSummary
import com.ogremake.app.model.StepStats
import com.ogremake.app.model.WatchAlarm
import com.ogremake.app.model.WatchCompression
import com.ogremake.app.model.WatchFaceLayout

object CrrepaParsers {

    fun u8(b: Byte): Int = b.toInt() and 0xFF

    fun u16be(b0: Byte, b1: Byte): Int = (u8(b0) shl 8) or u8(b1)

    fun u16le(b0: Byte, b1: Byte): Int = u8(b0) or (u8(b1) shl 8)

    fun u24le(bytes: ByteArray, offset: Int): Int {
        if (offset + 3 > bytes.size) return 0
        return u8(bytes[offset]) or (u8(bytes[offset + 1]) shl 8) or (u8(bytes[offset + 2]) shl 16)
    }

    fun u32le(bytes: ByteArray, offset: Int): Long {
        if (offset + 4 > bytes.size) return 0L
        return (u8(bytes[offset]).toLong()) or
            (u8(bytes[offset + 1]).toLong() shl 8) or
            (u8(bytes[offset + 2]).toLong() shl 16) or
            (u8(bytes[offset + 3]).toLong() shl 24)
    }

    fun parseProtocolVersion(raw: String): ProtocolVersion = when {
        raw.contains("MOYOUNG-V3", ignoreCase = true) -> ProtocolVersion.V3
        raw.contains("MOYOUNG-V2", ignoreCase = true) -> ProtocolVersion.V2
        else -> ProtocolVersion.V1
    }

    fun parseStepBytes3(data: ByteArray, goalSteps: Int = 8000): StepStats? {
        if (data.size < 9) return null
        val steps = u24le(data, 0)
        val dist = u24le(data, 3)
        val cal = u24le(data, 6)
        val time = if (data.size >= 12) u24le(data, 9) else 0
        return StepStats(
            steps = steps,
            distanceMeters = dist,
            caloriesKcal = cal,
            activeMinutes = time,
            goalSteps = goalSteps
        )
    }

    fun parseStepBytes4(data: ByteArray, goalSteps: Int = 8000): StepStats? {
        if (data.size < 12) return null
        val steps = u24le(data, 0)
        val dist = u24le(data, 4)
        val cal = u24le(data, 8)
        val time = if (data.size >= 15) u24le(data, 12) else 0
        return StepStats(
            steps = steps,
            distanceMeters = dist,
            caloriesKcal = cal,
            activeMinutes = time,
            goalSteps = goalSteps
        )
    }

    fun parseSleep3Byte(data: ByteArray): SleepSummary {
        if (data.size < 3 || data.size % 3 != 0) return SleepSummary()
        return parseSleepEntries(data.size / 3) { idx ->
            val off = idx * 3
            val state = u8(data[off]) and 0x0F
            val hour = u8(data[off + 1]) % 24
            val minute = u8(data[off + 2]) % 60
            Triple(state, hour, minute)
        }
    }

    fun parseSleep2Byte(data: ByteArray): SleepSummary {
        if (data.size < 2 || data.size % 2 != 0) return SleepSummary()
        return parseSleepEntries(data.size / 2) { idx ->
            val off = idx * 2
            val packed = u16be(data[off], data[off + 1])
            val state = packed and 0x0F
            val hour = ((packed and 0x03F0) ushr 4) % 24
            val minute = ((packed and 0xFC00) ushr 10) % 60
            Triple(state, hour, minute)
        }
    }

    private fun parseSleepEntries(
        count: Int,
        reader: (Int) -> Triple<Int, Int, Int>
    ): SleepSummary {
        var prevState = -1
        var prevH = 0
        var prevM = 0
        var deep = 0
        var light = 0
        var rem = 0
        var awake = 0
        val segments = mutableListOf<SleepSegment>()

        for (i in 0 until count) {
            val (state, h, m) = reader(i)
            if (prevState >= 0) {
                val dur = diffMinutes(prevH, prevM, h, m)
                if (dur > 0) {
                    val stage = SleepStageType.fromCode(prevState)
                    when (stage) {
                        SleepStageType.AWAKE -> awake += dur
                        SleepStageType.LIGHT -> light += dur
                        SleepStageType.DEEP -> deep += dur
                        SleepStageType.REM -> rem += dur
                    }
                    segments.add(
                        SleepSegment(
                            stage = stage,
                            startMinuteOfDay = prevH * 60 + prevM,
                            endMinuteOfDay = h * 60 + m,
                            durationMin = dur
                        )
                    )
                }
            }
            prevState = state
            prevH = h
            prevM = m
        }

        val totalSleep = deep + light + rem
        return SleepSummary(
            totalSleepMin = totalSleep,
            deepMin = deep,
            lightMin = light,
            remMin = rem,
            awakeMin = awake,
            segments = segments
        )
    }

    private fun diffMinutes(startH: Int, startM: Int, endH: Int, endM: Int): Int {
        var h = endH
        if (h < startH) h += 24
        return (h - startH) * 60 + endM - startM
    }

    fun parseHeartRateCurve(data: ByteArray, skipFirstByte: Boolean = false): List<Int> {
        val start = if (skipFirstByte && data.isNotEmpty()) 1 else 0
        val list = ArrayList<Int>((data.size - start).coerceAtLeast(0))
        for (i in start until data.size) {
            val v = u8(data[i])
            list.add(if (v in 40..200) v else 0)
        }
        return list
    }

    fun parseAlarms(data: ByteArray, offset: Int): List<WatchAlarm> {
        val alarms = mutableListOf<WatchAlarm>()
        var idx = offset
        while (idx + 8 <= data.size) {
            val rawId = u8(data[idx])
            val enabled = u8(data[idx + 1]) == 1
            val repeatType = u8(data[idx + 2])
            val hour = u8(data[idx + 3]).coerceIn(0, 23)
            val minute = u8(data[idx + 4]).coerceIn(0, 59)
            val mask = when (repeatType) {
                2 -> 0x7F
                0 -> 0
                else -> u8(data[idx + 7]) and 0x7F
            }
            val id = if (rawId == 0 && idx > offset) idx / 8 else rawId
            alarms.add(
                WatchAlarm(
                    id = id,
                    enabled = enabled,
                    hour = hour,
                    minute = minute,
                    repeatMask = mask,
                    label = "Alarm ${id + 1}"
                )
            )
            idx += 8
        }
        return alarms
    }

    fun parseSupportWatchFaces(data: ByteArray): Pair<Int, List<Int>>? {
        if (data.isEmpty()) return null
        if (data.size == 1) return u8(data[0]) to emptyList()
        val display = u16le(data[0], data[1]).let { raw ->
            if (raw > 100 && u8(data[0]) in 1..20) u8(data[0]) else raw
        }
        val tpls = if (data.size > 2) {
            (2 until data.size).map { u8(data[it]) }.filter { it > 0 }.distinct()
        } else {
            emptyList()
        }
        return display to tpls
    }

    fun parseWatchFaceLayout(data: ByteArray, current: WatchFaceLayout): WatchFaceLayout {
        if (data.size < 5) return current
        val timePos = u8(data[0])
        val top = u8(data[1])
        val bottom = u8(data[2])
        val rgb565 = u16be(data[3], data[4])
        val argb = rgb565ToArgb(rgb565)
        return if (data.size >= 46) {
            val w = u16be(data[37], data[38]).takeIf { it > 0 } ?: OgWatchDefaults.DEFAULT_WIDTH
            val tw = u16be(data[39], data[40]).takeIf { it > 0 } ?: 120
            val h = u16be(data[41], data[42]).takeIf { it > 0 } ?: OgWatchDefaults.DEFAULT_HEIGHT
            val th = u16be(data[43], data[44]).takeIf { it > 0 } ?: 140
            val comp = WatchCompression.fromCode(u8(data[45]))
            current.copy(
                timePosition = timePos,
                topContent = top,
                bottomContent = bottom,
                textColorArgb = argb,
                width = w,
                height = h,
                thumbWidth = tw,
                thumbHeight = th,
                compression = comp
            )
        } else {
            current.copy(
                timePosition = timePos,
                topContent = top,
                bottomContent = bottom,
                textColorArgb = argb
            )
        }
    }

    fun rgb565ToArgb(rgb565: Int): Int {
        val r = ((rgb565 ushr 11) and 0x1F) * 255 / 31
        val g = ((rgb565 ushr 5) and 0x3F) * 255 / 63
        val b = (rgb565 and 0x1F) * 255 / 31
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
