package com.ogremake.app.ble

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import com.ogremake.app.model.WatchCompression
import com.ogremake.app.model.WatchFaceLayout
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

data class EncodedWallpaper(
    val bytes: ByteArray,
    val md5Hex32: String,
    val crc16: Int,
    val isRle: Boolean
)

object WallpaperEncoder {

    fun cropAndScale(source: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val w = targetWidth.coerceAtLeast(64)
        val h = targetHeight.coerceAtLeast(64)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val srcRatio = source.width.toFloat() / source.height.toFloat()
        val dstRatio = w.toFloat() / h.toFloat()
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (source.height * dstRatio).toInt().coerceAtLeast(1)
            val left = ((source.width - cropW) / 2).coerceAtLeast(0)
            Rect(left, 0, left + cropW, source.height)
        } else {
            val cropH = (source.width / dstRatio).toInt().coerceAtLeast(1)
            val top = ((source.height - cropH) / 2).coerceAtLeast(0)
            Rect(0, top, source.width, top + cropH)
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, srcRect, Rect(0, 0, w, h), paint)
        return out
    }

    fun encodeForWatch(source: Bitmap, layout: WatchFaceLayout): EncodedWallpaper {
        val mainBmp = cropAndScale(source, layout.width, layout.height)
        val thumbBmp = if (layout.thumbWidth > 0 && layout.thumbHeight > 0) {
            cropAndScale(source, layout.thumbWidth, layout.thumbHeight)
        } else {
            null
        }

        val mainEncoded = encodeBitmapRgb565OrRle(mainBmp, allowRle = true)
        val combined = if (thumbBmp != null) {
            val thumbEncoded = encodeBitmapRgb565OrRle(thumbBmp, allowRle = true)
            mainEncoded.first + thumbEncoded.first
        } else {
            mainEncoded.first
        }

        val md5 = md5Hex(combined)
        val crc = crc16Ccitt(combined)

        if (mainBmp !== source) mainBmp.recycle()
        if (thumbBmp != null && thumbBmp !== source) thumbBmp.recycle()

        return EncodedWallpaper(
            bytes = combined,
            md5Hex32 = md5,
            crc16 = crc,
            isRle = mainEncoded.second
        )
    }

    private fun encodeBitmapRgb565OrRle(bitmap: Bitmap, allowRle: Boolean): Pair<ByteArray, Boolean> {
        val w = bitmap.width
        val h = bitmap.height
        val raw = ByteArray(w * h * 2)
        val rleStream = ByteArrayOutputStream()
        rleStream.write(0x08)
        rleStream.write(0x21)

        var rawIdx = 0
        var lastColor = -1
        var runCount = 0

        for (y in 0 until h) {
            for (x in 0 until w) {
                val rgb565 = CrrepaProtocol.argbToRgb565Safe(bitmap.getPixel(x, y))
                raw[rawIdx++] = ((rgb565 ushr 8) and 0xFF).toByte()
                raw[rawIdx++] = (rgb565 and 0xFF).toByte()

                if (allowRle) {
                    if (rgb565 == lastColor && runCount < 255) {
                        runCount++
                    } else {
                        if (runCount > 0) {
                            rleStream.write((lastColor ushr 8) and 0xFF)
                            rleStream.write(lastColor and 0xFF)
                            rleStream.write(runCount)
                        }
                        lastColor = rgb565
                        runCount = 1
                    }
                }
            }
        }

        if (allowRle && runCount > 0) {
            rleStream.write((lastColor ushr 8) and 0xFF)
            rleStream.write(lastColor and 0xFF)
            rleStream.write(runCount)
        }

        val rleBytes = rleStream.toByteArray()
        return if (allowRle && rleBytes.size < raw.size) {
            rleBytes to true
        } else {
            raw to false
        }
    }

    /**
     * Exact CRC-16-CCITT nibble-swap algorithm reverse-engineered from com.crrepa.a0.b.a.
     */
    fun crc16Ccitt(data: ByteArray, initialSeed: Int = 0xFFFF): Int {
        if (data.isEmpty()) return 0xFEEA
        var crc = initialSeed and 0xFFFF
        for (byte in data) {
            val hi = (crc and 0xFF00) ushr 8
            val lo = (crc and 0xFF) shl 8
            crc = (lo or hi) xor (byte.toInt() and 0xFF)
            crc = crc xor ((crc and 0xFF) ushr 4)
            crc = crc xor (((crc and 0xFF) shl 8) shl 4)
            crc = crc xor (((crc and 0xFF) shl 4) shl 1)
            crc = crc and 0xFFFF
        }
        return crc
    }

    fun buildStartCommand(totalSize: Int, compression: WatchCompression, mtu: Int): ByteArray =
        when (compression) {
            WatchCompression.SIFLI -> {
                val p = ByteArray(6)
                p[0] = 0x00
                p[1] = 0x01
                System.arraycopy(CrrepaProtocol.le32(totalSize.toLong()), 0, p, 2, 4)
                CrrepaProtocol.buildPacket(0xB7, p, mtu)
            }
            else -> {
                // Standard Crrepa 0x6E start command (com.crrepa.a0.a.E)
                CrrepaProtocol.buildPacket(0x6E, CrrepaProtocol.be32(totalSize.toLong()), mtu)
            }
        }

    fun buildCrcResultCommand(ok: Boolean, compression: WatchCompression, mtu: Int): ByteArray =
        when (compression) {
            WatchCompression.SIFLI -> {
                CrrepaProtocol.buildPacket(0xB7, byteArrayOf(if (ok) 0x03 else 0x04), mtu)
            }
            else -> {
                val fill: Byte = if (ok) 0x00 else 0xFF.toByte()
                CrrepaProtocol.buildPacket(0x6E, byteArrayOf(fill, fill, fill, fill), mtu)
            }
        }

    fun md5Hex(data: ByteArray): String {
        val digest = MessageDigest.getInstance("MD5").digest(data)
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}
