package com.example.salemanager.domain.slip

enum class QualityIssue { TOO_SMALL, TOO_DARK, TOO_BLURRY }

data class QualityReport(
    val ok: Boolean,
    val issue: QualityIssue? = null,
)

object ImageQuality {
    const val MIN_LONG_EDGE = 300
    const val MIN_MEAN = 60.0
    const val MIN_LAPLACIAN_VARIANCE = 60.0

    fun assess(gray: IntArray, width: Int, height: Int): QualityReport {
        if (width < 3 || height < 3 || maxOf(width, height) < MIN_LONG_EDGE || gray.size < width * height) {
            return QualityReport(ok = false, issue = QualityIssue.TOO_SMALL)
        }
        val total = width * height
        var lumSum = 0L
        for (i in 0 until total) {
            lumSum += gray[i]
        }
        val mean = lumSum.toDouble() / total.toDouble()
        if (mean < MIN_MEAN) {
            return QualityReport(ok = false, issue = QualityIssue.TOO_DARK)
        }

        val interiorCount = (width - 2) * (height - 2)
        var lapSum = 0.0
        var lapSqSum = 0.0
        for (y in 1 until height - 1) {
            val rowOffset = y * width
            for (x in 1 until width - 1) {
                val i = rowOffset + x
                val lap = (gray[i - 1] + gray[i + 1] + gray[i - width] + gray[i + width] - 4 * gray[i]).toDouble()
                lapSum += lap
                lapSqSum += lap * lap
            }
        }
        val lapMean = lapSum / interiorCount.toDouble()
        val variance = (lapSqSum / interiorCount.toDouble()) - (lapMean * lapMean)
        if (variance < MIN_LAPLACIAN_VARIANCE) {
            return QualityReport(ok = false, issue = QualityIssue.TOO_BLURRY)
        }

        return QualityReport(ok = true)
    }
}
