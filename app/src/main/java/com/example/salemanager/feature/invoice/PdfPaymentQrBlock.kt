package com.example.salemanager.feature.invoice

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.salemanager.domain.QrCodeEncoder
import com.example.salemanager.domain.VietQr
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.feature.settings.BankAccountInfo

internal object PdfPaymentQrBlock {
    const val BLOCK_HEIGHT = 120f

    fun draw(
        canvas: Canvas,
        left: Float,
        right: Float,
        top: Float,
        bank: BankAccountInfo,
        amount: Long,
        note: String,
    ): Boolean {
        if (!bank.isConfigured || amount <= 0L) return false
        val matrix = runCatching {
            val payload = VietQr.buildPayload(
                bankBin = bank.bankBin,
                accountNumber = bank.accountNumber,
                amount = amount,
                note = note,
            )
            QrCodeEncoder.encode(payload)
        }.getOrNull() ?: return false

        val containerRect = RectF(left, top, right, top + BLOCK_HEIGHT)
        canvas.drawRoundRect(containerRect, 10f, 10f, containerFillPaint)
        canvas.drawRoundRect(containerRect, 10f, 10f, containerBorderPaint)

        // Left: 100x100 white rounded box with 6f quiet zone
        val qrBoxLeft = left + 10f
        val qrBoxTop = top + 10f
        val qrBoxSize = 100f
        val qrBoxRect = RectF(qrBoxLeft, qrBoxTop, qrBoxLeft + qrBoxSize, qrBoxTop + qrBoxSize)
        canvas.drawRoundRect(qrBoxRect, 8f, 8f, qrBgPaint)
        canvas.drawRoundRect(qrBoxRect, 8f, 8f, qrBorderPaint)

        val quietZone = 6f
        val qrInnerSize = qrBoxSize - quietZone * 2f
        val modules = matrix.size
        val cell = qrInnerSize / modules.toFloat()
        val startX = qrBoxLeft + quietZone
        val startY = qrBoxTop + quietZone
        for (r in 0 until modules) {
            val row = matrix[r]
            for (c in 0 until modules) {
                if (row[c]) {
                    val rx = startX + c * cell
                    val ry = startY + r * cell
                    canvas.drawRect(rx, ry, rx + cell + 0.15f, ry + cell + 0.15f, qrModulePaint)
                }
            }
        }

        // Right: Bank & payment details
        val textLeft = qrBoxLeft + qrBoxSize + 12f
        val maxTextWidth = (right - 12f) - textLeft
        var textY = top + 24f

        canvas.drawText("Quét mã QR thanh toán", textLeft, textY, headerPaint)
        textY += 18f

        if (bank.bankShortName.isNotBlank()) {
            canvas.drawText(bank.bankShortName, textLeft, textY, bankPaint)
            textY += 16f
        }

        canvas.drawText("STK: ${bank.accountNumber}", textLeft, textY, acctPaint)
        textY += 15f

        if (bank.accountName.isNotBlank()) {
            val nameLines = wrapText(bank.accountName, namePaint, maxTextWidth).take(2)
            for (line in nameLines) {
                canvas.drawText(line, textLeft, textY, namePaint)
                textY += 14f
            }
        }

        canvas.drawText("Số tiền: ${VndFormat.format(amount)} đ", textLeft, top + BLOCK_HEIGHT - 14f, amountPaint)
        return true
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return emptyList()
        val words = text.trim().split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current.clear()
                current.append(candidate)
            } else {
                if (current.isNotEmpty()) {
                    lines += current.toString()
                    current = StringBuilder(word)
                } else {
                    lines += word
                }
            }
        }
        if (current.isNotEmpty()) lines += current.toString()
        return lines
    }

    private val containerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F8FAFC")
        style = Paint.Style.FILL
    }
    private val containerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D0D9E4")
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    private val qrBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val qrBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    private val qrModulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }
    private val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B6A80")
        textSize = 11.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val bankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 12.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val acctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 12f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        textSize = 11f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    private val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B6A80")
        textSize = 12f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
}
