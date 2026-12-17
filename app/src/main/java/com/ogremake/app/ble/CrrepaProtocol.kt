package com.ogremake.app.ble

import com.ogremake.app.model.WatchAlarm
import com.ogremake.app.model.WatchFaceLayout
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ParsedBlePacket(
    val cmd: Int,
    val payload: ByteArray
)

class CrrepaPacketAssembler {
    private val buffer = ByteArrayOutputStream()
    private var expectedLength = 0
    private var packetEnded = true

    fun reset() {
        buffer.reset()
        expectedLength = 0
        packetEnded = true
    }

    fun feed(chunk: ByteArray): ParsedBlePacket? {
        if (chunk.isEmpty()) return null

        if (packetEnded &&
            chunk.size >= 5 &&
            chunk[0] == 0xFE.toByte() &&
            chunk[1] == 0xEA.toByte()
        ) {
            expectedLength = decodeLength(chunk[2], chunk[3])
            buffer.reset()
            packetEnded = false
        }

        if (expectedLength <= 0) {
            return null
        }

        val remaining = expectedLength - buffer.size()
        if (remaining > 0) {
            val toCopy = minOf(chunk.size, remaining)
            buffer.write(chunk, 0, toCopy)
        }

        if (buffer.size() >= expectedLength) {
            val full = buffer.toByteArray()
            packetEnded = true
            expectedLength = 0
            buffer.reset()
            if (full.size >= 5) {
                return ParsedBlePacket(
                    cmd = full[4].toInt() and 0xFF,
                    payload = full.copyOfRange(5, full.size)
                )
            }
        }
        return null
    }

    private fun decodeLength(b2: Byte, b3: Byte): Int {
        val low = b3.toInt() and 0xFF
        return if (b2 == 0x10.toByte()) {
            low
        } else {
            ((b2.toInt() and 0x0F) shl 8) or low
        }
    }
}

object CrrepaProtocol {

    fun buildPacket(cmd: Int, payload: ByteArray? = null, mtuPayloadLimit: Int = 20): ByteArray {
        val bodyLen = payload?.size ?: 0
        val totalLen = 5 + bodyLen
        val out = ByteArray(totalLen)
        out[0] = 0xFE.toByte()
        out[1] = 0xEA.toByte()
        out[2] = if (mtuPayloadLimit == 20) {
            0x10.toByte()
        } else {
            (0x20 or ((totalLen shr 8) and 0x0F)).toByte()
        }
        out[3] = (totalLen and 0xFF).toByte()
        out[4] = (cmd and 0xFF).toByte()
        if (payload != null && bodyLen > 0) {
            System.arraycopy(payload, 0, out, 5, bodyLen)
        }
        return out
    }

    // --- Handshake & Device Info ---

    fun queryProtocolVersion(mtu: Int = 20): ByteArray =
        buildPacket(0x5A, byteArrayOf(0x00), mtu)

    fun queryFirmwareVersion(mtu: Int = 20): ByteArray =
        buildPacket(0x2E, null, mtu)

    fun querySupportedFunctions(mtu: Int = 20): ByteArray =
        buildPacket(0x25, byteArrayOf(0xFF.toByte()), mtu)

    fun queryAvailableStorage(mtu: Int = 20): ByteArray =
        buildPacket(0x5A, byteArrayOf(0x08), mtu)

    fun syncTime(mtu: Int = 20): ByteArray {
        val localFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val gmt8Fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("GMT+8")
        }
        val nowStr = localFmt.format(Date())
        val adjustedSec = (gmt8Fmt.parse(nowStr)?.time ?: System.currentTimeMillis()) / 1000L
        val payload = ByteArray(5)
        val secBytes = be32(adjustedSec)
        System.arraycopy(secBytes, 0, payload, 0, 4)
        payload[4] = 0x08
        return buildPacket(0x31, payload, mtu)
    }

    fun sendUserInfo(heightCm: Int, weightKg: Int, age: Int, gender: Int, mtu: Int = 20): ByteArray =
        buildPacket(
            0x12,
            byteArrayOf(
                heightCm.toByte(),
                weightKg.toByte(),
                age.toByte(),
                gender.toByte()
            ),
            mtu
        )

    // --- Steps & Goals ---

    fun queryTodaySteps(mtu: Int = 20): ByteArray =
        buildPacket(0x33, byteArrayOf(0x00), mtu)

    fun queryHistorySteps(day: Int, mtu: Int = 20): ByteArray =
        buildPacket(0xB6, byteArrayOf(0x00, day.toByte()), mtu)

    fun setGoalSteps(steps: Int, mtu: Int = 20): ByteArray =
        buildPacket(0x16, be32(steps.toLong()), mtu)

    fun setDailyGoals(steps: Int, calories: Int, trainingMin: Int, mtu: Int = 20): ByteArray {
        val p = ByteArray(22)
        p[0] = 0x10
        p[1] = 0x00
        p[2] = 0x04
        System.arraycopy(le32(steps.toLong()), 0, p, 3, 4)
        p[7] = 0x04
        System.arraycopy(le32(calories.toLong()), 0, p, 8, 4)
        p[12] = 0x04
        System.arraycopy(le32(trainingMin.toLong()), 0, p, 13, 4)
        return buildPacket(0xB9, p, mtu)
    }

    // --- Sleep & Sleep Ratio ---

    fun queryTodaySleep(mtu: Int = 20): ByteArray =
        buildPacket(0x32, null, mtu)

    fun queryHistorySleep(day: Int, includeRem: Boolean = true, mtu: Int = 20): ByteArray =
        if (includeRem) {
            buildPacket(0xB6, byteArrayOf(0x01, day.toByte()), mtu)
        } else {
            val sleepDay = if (day == 1) 3 else 4
            buildPacket(0x33, byteArrayOf(sleepDay.toByte()), mtu)
        }

    // --- Heart Rate ---

    fun setDynamicHeartRate(start: Boolean, mtu: Int = 20): ByteArray =
        buildPacket(0x68, byteArrayOf(if (start) 0x00 else 0xFF.toByte()), mtu)

    fun queryToday24hHeartRate(mtu: Int = 20): ByteArray =
        buildPacket(0x36, byteArrayOf(0x00), mtu)

    fun queryHistoryHeartRate(mtu: Int = 20): ByteArray =
        buildPacket(0xAB, byteArrayOf(0x00), mtu)

    fun setTimingHeartRateInterval(intervalMinutes: Int, mtu: Int = 20): ByteArray =
        buildPacket(0x1F, byteArrayOf(if (intervalMinutes <= 0) 0xFF.toByte() else intervalMinutes.toByte()), mtu)

    fun queryTimingHeartRateInterval(mtu: Int = 20): ByteArray =
        buildPacket(0x2F, null, mtu)

    // --- SpO2 & Blood Pressure ---

    fun setMeasureBloodOxygen(start: Boolean, mtu: Int = 20): ByteArray =
        buildPacket(0x6B, byteArrayOf(if (start) 0x00 else 0xFF.toByte()), mtu)

    fun setMeasureBloodPressure(start: Boolean, mtu: Int = 20): ByteArray =
        buildPacket(
            0x69,
            if (start) byteArrayOf(0x00, 0x00, 0x00) else byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()),
            mtu
        )

    // --- Alarms (Legacy 0x11 / 0x21 + New 0xB9 sub-cmd 0x05 / 0x04) ---

    fun queryLegacyAlarms(mtu: Int = 20): ByteArray =
        buildPacket(0x21, null, mtu)

    fun queryNewAlarms(mtu: Int = 20): ByteArray =
        buildPacket(0xB9, byteArrayOf(0x05, 0x04), mtu)

    fun sendNewAlarm(alarm: WatchAlarm, mtu: Int = 20): ByteArray {
        val body = encodeAlarmBody(alarm)
        val payload = ByteArray(10)
        payload[0] = 0x05
        payload[1] = 0x00
        System.arraycopy(body, 0, payload, 2, 8)
        return buildPacket(0xB9, payload, mtu)
    }

    fun sendLegacyAlarm(alarm: WatchAlarm, mtu: Int = 20): ByteArray =
        buildPacket(0x11, encodeAlarmBody(alarm), mtu)

    fun deleteNewAlarm(alarmId: Int, mtu: Int = 20): ByteArray =
        buildPacket(0xB9, byteArrayOf(0x05, 0x02, alarmId.toByte()), mtu)

    fun deleteAllAlarms(mtu: Int = 20): ByteArray =
        buildPacket(0xB9, byteArrayOf(0x05, 0x03), mtu)

    private fun encodeAlarmBody(alarm: WatchAlarm): ByteArray {
        val out = ByteArray(8)
        out[0] = alarm.id.toByte()
        out[1] = if (alarm.enabled) 0x01 else 0x00
        var repeatType = 0
        var dateCode = 0
        if (alarm.repeatMask == 0) {
            val cal = Calendar.getInstance()
            val y = (cal.get(Calendar.YEAR) - 2015).coerceAtLeast(0)
            val m = cal.get(Calendar.MONTH) + 1
            val d = cal.get(Calendar.DAY_OF_MONTH)
            dateCode = (y shl 12) or (m shl 8) or d
            repeatType = 0
        } else if ((alarm.repeatMask and 0x7F) == 0x7F) {
            repeatType = 2
        } else {
            repeatType = 1
        }
        out[2] = repeatType.toByte()
        out[3] = alarm.hour.toByte()
        out[4] = alarm.minute.toByte()
        val dateBytes = be16(dateCode)
        out[5] = dateBytes[0]
        out[6] = dateBytes[1]
        out[7] = (alarm.repeatMask and 0x7F).toByte()
        return out
    }

    // --- Watch Faces & Custom Wallpaper ---

    fun queryWatchFaceLayout(mtu: Int = 20): ByteArray =
        buildPacket(0x39, null, mtu)

    fun sendWatchFaceLayout(layout: WatchFaceLayout, md5Hex32: String, mtu: Int = 20): ByteArray {
        val payload = ByteArray(37)
        payload[0] = layout.timePosition.toByte()
        payload[1] = layout.topContent.toByte()
        payload[2] = layout.bottomContent.toByte()
        val rgb565 = argbToRgb565Safe(layout.textColorArgb)
        val colorBytes = be16(rgb565)
        payload[3] = colorBytes[0]
        payload[4] = colorBytes[1]

        val cleanMd5 = md5Hex32.lowercase(Locale.US).padEnd(32, '0').take(32)
        for (i in 0 until 32) {
            val nib = Character.digit(cleanMd5[i], 16)
            payload[5 + i] = (if (nib >= 0) nib else 0).toByte()
        }
        return buildPacket(0x38, payload, mtu)
    }

    fun queryDisplayWatchFace(mtu: Int = 20): ByteArray =
        buildPacket(0x29, null, mtu)

    fun setDisplayWatchFace(index: Int, mtu: Int = 20): ByteArray =
        buildPacket(0x19, byteArrayOf(index.toByte()), mtu)

    // --- Weather, Notifications, Controls & Settings ---

    fun sendWeatherV2(
        city: String,
        weatherId: Int,
        tempC: Int,
        pm25: Int = 35,
        sunriseHour: Int = 6,
        sunriseMinute: Int = 15,
        sunsetHour: Int = 18,
        sunsetMinute: Int = 30,
        mtu: Int = 20
    ): ByteArray {
        val cityBytes = city.take(24).toByteArray(StandardCharsets.UTF_8)
        val payload = ByteArray(9 + cityBytes.size)
        payload[0] = 0x00
        payload[1] = weatherId.toByte()
        payload[2] = tempC.toByte()
        val pmBytes = be16(pm25)
        payload[3] = pmBytes[1]
        payload[4] = pmBytes[0]
        payload[5] = sunriseHour.toByte()
        payload[6] = sunriseMinute.toByte()
        payload[7] = sunsetHour.toByte()
        payload[8] = sunsetMinute.toByte()
        System.arraycopy(cityBytes, 0, payload, 9, cityBytes.size)
        return buildPacket(0xB5, payload, mtu)
    }

    fun sendNotificationMessage(appType: Int, message: String, mtu: Int = 20): ByteArray {
        val clipped = message.take(120)
        val textBytes = clipped.toByteArray(StandardCharsets.UTF_8)
        val payload = ByteArray(1 + textBytes.size)
        payload[0] = (appType and 0xFF).toByte()
        System.arraycopy(textBytes, 0, payload, 1, textBytes.size)
        return buildPacket(0x41, payload, mtu)
    }

    fun findWatch(mtu: Int = 20): ByteArray =
        buildPacket(0x61, null, mtu)

    fun setBrightness(level: Int, mtu: Int = 20): ByteArray =
        buildPacket(0x7F, byteArrayOf(level.coerceIn(0, 5).toByte()), mtu)

    fun queryBrightness(mtu: Int = 20): ByteArray =
        buildPacket(0x7F, null, mtu)

    fun setQuickView(enabled: Boolean, mtu: Int = 20): ByteArray =
        buildPacket(0x18, byteArrayOf(if (enabled) 0x01 else 0x00), mtu)

    fun setTimeSystem(is24Hour: Boolean, mtu: Int = 20): ByteArray =
        buildPacket(0x17, byteArrayOf(if (is24Hour) 0x01 else 0x00), mtu)

    fun setMetricSystem(isMetric: Boolean, mtu: Int = 20): ByteArray =
        buildPacket(0x1A, byteArrayOf(if (isMetric) 0x00 else 0x01), mtu)

    fun setDoNotDisturb(startH: Int, startM: Int, endH: Int, endM: Int, mtu: Int = 20): ByteArray =
        buildPacket(0x71, byteArrayOf(startH.toByte(), startM.toByte(), endH.toByte(), endM.toByte()), mtu)

    fun setSedentaryReminder(enabled: Boolean, mtu: Int = 20): ByteArray =
        buildPacket(0x1D, byteArrayOf(if (enabled) 0x01 else 0x00), mtu)

    fun setSedentaryPeriod(periodMin: Int, stepsThreshold: Int, startH: Int, endH: Int, mtu: Int = 20): ByteArray =
        buildPacket(0x73, byteArrayOf(periodMin.toByte(), stepsThreshold.toByte(), startH.toByte(), endH.toByte()), mtu)

    fun setDrinkWaterReminder(
        enabled: Boolean,
        startH: Int,
        startM: Int,
        count: Int,
        periodMin: Int,
        currentCups: Int = 0,
        mtu: Int = 20
    ): ByteArray = buildPacket(
        0x77,
        byteArrayOf(
            0x01,
            if (enabled) 0x01 else 0x00,
            startH.toByte(),
            startM.toByte(),
            count.toByte(),
            periodMin.toByte(),
            currentCups.toByte()
        ),
        mtu
    )

    fun enterCameraView(mtu: Int = 20): ByteArray =
        buildPacket(0x66, null, mtu)

    fun exitCameraView(mtu: Int = 20): ByteArray =
        buildPacket(0x53, byteArrayOf(0x0E), mtu)

    fun sendMusicSongTitle(title: String, mtu: Int = 20): ByteArray {
        val text = title.take(40).toByteArray(StandardCharsets.UTF_8)
        val payload = ByteArray(1 + text.size)
        payload[0] = 0x00
        System.arraycopy(text, 0, payload, 1, text.size)
        return buildPacket(0x44, payload, mtu)
    }

    fun closeMusicControl(mtu: Int = 20): ByteArray =
        buildPacket(0x44, byteArrayOf(0xFF.toByte()), mtu)

    fun argbToRgb565Safe(argb: Int): Int {
        val r = ((argb ushr 16) and 0xFF) ushr 3
        val g = ((argb ushr 8) and 0xFF) ushr 2
        val b = (argb and 0xFF) ushr 3
        var rgb565 = (r shl 11) or (g shl 5) or b
        // 0x0821 is reserved as transparent key color by Crrepa firmware
        if (rgb565 == 0x0821) {
            rgb565 += 1
        }
        return rgb565 and 0xFFFF
    }

    fun be16(value: Int): ByteArray =
        byteArrayOf(((value ushr 8) and 0xFF).toByte(), (value and 0xFF).toByte())

    fun be32(value: Long): ByteArray = byteArrayOf(
        ((value ushr 24) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte()
    )

    fun le32(value: Long): ByteArray = byteArrayOf(
        (value and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 24) and 0xFF).toByte()
    )

    fun parseHexString(hex: String): ByteArray {
        val cleaned = hex.replace(Regex("[^0-9A-Fa-f]"), "")
        if (cleaned.isEmpty()) return ByteArray(0)
        val even = if (cleaned.length % 2 == 1) "0$cleaned" else cleaned
        return ByteArray(even.length / 2) { i ->
            even.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    fun toHexString(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
}
