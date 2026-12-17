package com.example.salemanager.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.example.salemanager.domain.slip.ImageQuality
import com.example.salemanager.domain.slip.QualityIssue
import com.example.salemanager.domain.slip.QualityReport
import kotlin.math.max

object SlipImageQuality {
    private const val ANALYSIS_MAX_EDGE = 512

    fun check(jpeg: ByteArray): QualityReport {
        if (jpeg.isEmpty()) return QualityReport(ok = false, issue = QualityIssue.TOO_SMALL)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0 || max(rawW, rawH) < ImageQuality.MIN_LONG_EDGE) {
            return QualityReport(ok = false, issue = QualityIssue.TOO_SMALL)
        }

        val longestRaw = max(rawW, rawH)
        var sample = 1
        while (longestRaw / (sample * 2) >= ANALYSIS_MAX_EDGE) {
            sample *= 2
        }

        val decoded = BitmapFactory.decodeByteArray(
            jpeg,
            0,
            jpeg.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return QualityReport(ok = false, issue = QualityIssue.TOO_SMALL)

        val (targetW, targetH) = ImageScale.targetSize(decoded.width, decoded.height, ANALYSIS_MAX_EDGE)
        val resized = if (targetW == decoded.width && targetH == decoded.height) {
            decoded
        } else {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                decoded.recycle()
            }
        }

        return try {
            val w = resized.width
            val h = resized.height
            val pixels = IntArray(w * h)
            resized.getPixels(pixels, 0, w, 0, 0, w, h)
            val gray = IntArray(w * h)
            for (i in pixels.indices) {
                val c = pixels[i]
                gray[i] = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)).toInt()
            }
            ImageQuality.assess(gray, w, h)
        } finally {
            resized.recycle()
        }
    }
}
