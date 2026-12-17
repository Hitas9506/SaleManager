package com.example.salemanager.data.ai

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageScale {
    fun targetSize(width: Int, height: Int, maxEdge: Int = 1024): Pair<Int, Int> {
        val safeW = max(1, width)
        val safeH = max(1, height)
        val longest = max(safeW, safeH)
        if (longest <= maxEdge) return safeW to safeH
        val ratio = maxEdge.toDouble() / longest.toDouble()
        val outW = max(1, (safeW * ratio).roundToInt())
        val outH = max(1, (safeH * ratio).roundToInt())
        return outW to outH
    }
}

object ImageEncoder {
    fun toJpeg(bitmap: Bitmap, maxEdge: Int = 1024, quality: Int = 80): ByteArray {
        val (w, h) = ImageScale.targetSize(bitmap.width, bitmap.height, maxEdge)
        val scaled = if (w == bitmap.width && h == bitmap.height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, w, h, true)
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        if (scaled !== bitmap) scaled.recycle()
        return out.toByteArray()
    }
}
