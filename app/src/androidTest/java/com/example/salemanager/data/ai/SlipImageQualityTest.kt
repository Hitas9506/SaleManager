package com.example.salemanager.data.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.salemanager.domain.slip.QualityIssue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SlipImageQualityTest {
    @Test
    fun darkBitmapFailsWithTooDark() {
        val dark = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
        dark.eraseColor(Color.BLACK)
        val jpeg = ImageEncoder.toJpeg(dark, maxEdge = 1200, quality = 85)
        dark.recycle()
        val report = SlipImageQuality.check(jpeg)
        assertEquals(QualityIssue.TOO_DARK, report.issue)
    }

    @Test
    fun sharpCheckerboardBitmapPasses() {
        val bmp = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply { color = Color.BLACK }
        val step = 12
        for (y in 0 until 900 step step) {
            for (x in 0 until 1200 step step) {
                if (((x / step) + (y / step)) % 2 == 0) {
                    canvas.drawRect(x.toFloat(), y.toFloat(), (x + step).toFloat(), (y + step).toFloat(), paint)
                }
            }
        }
        val jpeg = ImageEncoder.toJpeg(bmp, maxEdge = 1200, quality = 90)
        bmp.recycle()
        val report = SlipImageQuality.check(jpeg)
        assertTrue("Expected ok but got $report", report.ok)
    }
}
