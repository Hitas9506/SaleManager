package com.example.salemanager.feature.parties

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.model.SaleLine
import com.example.salemanager.feature.invoice.InvoiceText
import com.example.salemanager.feature.invoice.PdfPaymentQrBlock
import com.example.salemanager.feature.settings.BankAccountInfo
import java.io.OutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class DebtStatementPdfWriter {
    fun write(
        customerName: String,
        items: List<DebtInvoiceUi>,
        out: OutputStream,
        generatedAt: Instant = Instant.now(),
        bank: BankAccountInfo? = null,
    ) {
        val doc = PdfDocument()
        try {
            val sorted = items.sortedBy { it.invoice.createdAt }
            var pageNumber = 1
            var page = startStyledPage(doc, pageNumber)
            var canvas = page.canvas
            var y = CONTENT_TOP

            // Store name
            canvas.drawText(InvoiceText.STORE_NAME, CONTENT_LEFT, y, storePaint)
            y += 26f

            // Title + invoice count pill badge
            canvas.drawText("BẢNG KÊ THANH TOÁN", CONTENT_LEFT, y, titleAccentPaint)
            drawCountBadge(canvas, count = sorted.size, baselineY = y)
            y += 28f

            // Customer & Generated time meta rows
            drawMetaRow(canvas, y, "Khách hàng", customerName, metaValuePaint)
            y += 24f
            drawMetaRow(canvas, y, "Ngày lập", dateTimeFmt.format(generatedAt), metaValuePaint)
            y += 14f

            // Divider
            canvas.drawLine(CONTENT_LEFT, y, CONTENT_RIGHT, y, dividerPaint)
            y += 26f

            for ((idx, item) in sorted.withIndex()) {
                val inv = item.invoice
                if (idx > 0) {
                    doc.finishPage(page)
                    pageNumber++
                    page = startStyledPage(doc, pageNumber)
                    canvas = page.canvas
                    y = CONTENT_TOP
                }

                // Rounded header strip for each invoice (each invoice starts on its own page)
                val invoiceLabel = "${idx + 1}. ${inv.number}"
                val timeText = dateTimeFmt.format(inv.createdAt)
                val numWidth = invoiceNumberPaint.measureText(invoiceLabel)
                val timeWidth = subtlePaint.measureText(timeText)
                val availableStripWidth = (CONTENT_RIGHT - CONTENT_LEFT) - 20f
                val twoLineStrip = numWidth + timeWidth + 14f > availableStripWidth
                val stripTop = y - 19f
                val stripHeight = if (twoLineStrip) 48f else 34f
                val stripRect = RectF(CONTENT_LEFT, stripTop, CONTENT_RIGHT, stripTop + stripHeight)
                canvas.drawRoundRect(stripRect, 8f, 8f, invoiceHeaderBgPaint)
                canvas.drawText(invoiceLabel, CONTENT_LEFT + 10f, y + 2f, invoiceNumberPaint)
                if (twoLineStrip) {
                    canvas.drawText(timeText, CONTENT_LEFT + 10f, y + 20f, subtlePaint)
                    y += 52f
                } else {
                    canvas.drawText(timeText, CONTENT_RIGHT - 10f - timeWidth, y + 2f, subtlePaint)
                    y += 38f
                }

                // Itemized lines
                for ((lineIdx, l) in inv.lines.withIndex()) {
                    val qtyStr = formatQty(l)
                    val totalText = "${VndFormat.format(l.lineTotal)} đ"
                    val totalWidth = itemPricePaint.measureText(totalText)
                    val maxNameWidth = (CONTENT_RIGHT - CONTENT_LEFT) - totalWidth - 16f
                    val nameLines = wrapText(l.productName, itemNamePaint, maxNameWidth)
                    val itemHeight = (nameLines.size * 17f) + 34f

                    if (y + itemHeight > CONTENT_BOTTOM) {
                        doc.finishPage(page)
                        pageNumber++
                        page = startStyledPage(doc, pageNumber)
                        canvas = page.canvas
                        y = CONTENT_TOP
                    }

                    val itemStartY = y
                    for (nameLine in nameLines) {
                        canvas.drawText(nameLine, CONTENT_LEFT, y, itemNamePaint)
                        y += 17f
                    }
                    val lastLineY = y
                    val qtyPriceText = "$qtyStr × ${VndFormat.format(l.unitPrice)} đ"
                    canvas.drawText(qtyPriceText, CONTENT_LEFT, lastLineY, mutedSubPaint)

                    val priceCenterY = (itemStartY + lastLineY) / 2f + 2f
                    canvas.drawText(totalText, CONTENT_RIGHT - totalWidth, priceCenterY, itemPricePaint)

                    if (lineIdx < inv.lines.lastIndex) {
                        y = lastLineY + 12f
                        canvas.drawLine(CONTENT_LEFT, y, CONTENT_RIGHT, y, thinDividerPaint)
                        y += 22f
                    } else {
                        y = lastLineY + 12f
                    }
                }

                // Per-invoice summary block
                val alreadyPaid = (inv.total - item.remainingDebt).coerceAtLeast(0L)
                val summaryHeight = if (alreadyPaid > 0L) 74f else 32f
                if (y + summaryHeight > CONTENT_BOTTOM) {
                    doc.finishPage(page)
                    pageNumber++
                    page = startStyledPage(doc, pageNumber)
                    canvas = page.canvas
                    y = CONTENT_TOP
                }

                canvas.drawLine(CONTENT_LEFT, y, CONTENT_RIGHT, y, thinDividerPaint)
                y += 22f
                drawMetaRow(canvas, y, "Tổng đơn", "${VndFormat.format(inv.total)} đ", summaryValuePaint)
                if (alreadyPaid > 0L) {
                    y += 21f
                    drawMetaRow(canvas, y, "Đã thanh toán", "${VndFormat.format(alreadyPaid)} đ", positiveValuePaint)
                    y += 21f
                    drawMetaRow(canvas, y, "Còn lại", "${VndFormat.format(item.remainingDebt)} đ", accentValuePaint)
                }
                y += 14f
            }

            // Grand Total Footer
            val totalBilled = sorted.sumOf { it.invoice.total }
            val totalAmount = sorted.sumOf { it.remainingDebt }
            val totalPaid = (totalBilled - totalAmount).coerceAtLeast(0L)
            val footerHeight = 100f + if (totalPaid > 0L) 44f else 0f
            if (y + footerHeight > CONTENT_BOTTOM) {
                doc.finishPage(page)
                pageNumber++
                page = startStyledPage(doc, pageNumber)
                canvas = page.canvas
                y = CONTENT_TOP
            }

            canvas.drawLine(CONTENT_LEFT, y, CONTENT_RIGHT, y, dividerPaint)
            y += 24f

            if (totalPaid > 0L) {
                drawMetaRow(canvas, y, "Tổng tiền hàng", "${VndFormat.format(totalBilled)} đ", summaryValuePaint)
                y += 21f
                drawMetaRow(canvas, y, "Tổng đã thanh toán", "${VndFormat.format(totalPaid)} đ", positiveValuePaint)
                y += 23f
            }

            // Highlighted grand total box (neutral teal, no red)
            val boxTop = y - 8f
            val boxHeight = 68f
            val boxRect = RectF(CONTENT_LEFT, boxTop, CONTENT_RIGHT, boxTop + boxHeight)
            canvas.drawRoundRect(boxRect, 10f, 10f, totalBoxFillPaint)
            canvas.drawRoundRect(boxRect, 10f, 10f, totalBoxBorderPaint)

            val boxLabel = "TỔNG TIỀN THANH TOÁN (${sorted.size} hóa đơn)"
            canvas.drawText(boxLabel, CONTENT_LEFT + 14f, boxTop + 23f, totalBoxLabelPaint)

            val grandTotalText = "${VndFormat.format(totalAmount)} đ"
            canvas.drawText(grandTotalText, CONTENT_LEFT + 14f, boxTop + 53f, totalBoxAmountPaint)
            y = boxTop + boxHeight + 16f

            // Optional VietQR payment block
            if (bank != null && bank.isConfigured && totalAmount > 0L) {
                if (y + PdfPaymentQrBlock.BLOCK_HEIGHT + 36f > CONTENT_BOTTOM) {
                    doc.finishPage(page)
                    pageNumber++
                    page = startStyledPage(doc, pageNumber)
                    canvas = page.canvas
                    y = CONTENT_TOP
                }
                val drawn = PdfPaymentQrBlock.draw(
                    canvas = canvas,
                    left = CONTENT_LEFT,
                    right = CONTENT_RIGHT,
                    top = y,
                    bank = bank,
                    amount = totalAmount,
                    note = "TT ${customerName.trim()} ${sorted.size} don",
                )
                if (drawn) {
                    y += PdfPaymentQrBlock.BLOCK_HEIGHT + 20f
                }
            } else {
                y += 8f
            }

            if (y + 16f > CONTENT_BOTTOM) {
                doc.finishPage(page)
                pageNumber++
                page = startStyledPage(doc, pageNumber)
                canvas = page.canvas
                y = CONTENT_TOP
            }

            val thanks = "Cảm ơn quý khách đã ủng hộ ${InvoiceText.STORE_NAME}!"
            val thanksWidth = subtlePaint.measureText(thanks)
            val centerX = (CONTENT_LEFT + CONTENT_RIGHT - thanksWidth) / 2f
            canvas.drawText(thanks, centerX, y, subtlePaint)

            doc.finishPage(page)
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private fun formatQty(line: SaleLine): String {
        return if (line.factor > 0L && line.qtyBase % line.factor == 0L) {
            "${line.qtyBase / line.factor} ${line.unitName}"
        } else {
            BigDecimal.valueOf(line.qtyBase)
                .divide(BigDecimal.valueOf(line.factor.coerceAtLeast(1L)), 2, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
                .replace('.', ',') + " ${line.unitName}"
        }
    }

    private fun startStyledPage(doc: PdfDocument, pageNumber: Int): PdfDocument.Page {
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas
        c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), backdropPaint)
        val cardRect = RectF(CARD_LEFT, CARD_TOP, CARD_RIGHT, CARD_BOTTOM)
        c.drawRoundRect(cardRect, CARD_RADIUS, CARD_RADIUS, cardFillPaint)
        c.drawRoundRect(cardRect, CARD_RADIUS, CARD_RADIUS, cardBorderPaint)
        return page
    }

    private fun drawCountBadge(canvas: Canvas, count: Int, baselineY: Float) {
        val text = "$count hóa đơn"
        val textWidth = countBadgeTextPaint.measureText(text)
        val pillWidth = 10f + 6f + 6f + textWidth + 12f
        val pillHeight = 22f
        val pillLeft = CONTENT_RIGHT - pillWidth
        val pillTop = baselineY - 15f
        val rect = RectF(pillLeft, pillTop, CONTENT_RIGHT, pillTop + pillHeight)
        canvas.drawRoundRect(rect, pillHeight / 2f, pillHeight / 2f, countBadgeBgPaint)

        val dotCenterY = pillTop + pillHeight / 2f
        canvas.drawCircle(pillLeft + 11f, dotCenterY, 3f, countDotPaint)
        canvas.drawText(text, pillLeft + 19f, baselineY, countBadgeTextPaint)
    }

    private fun drawMetaRow(
        canvas: Canvas,
        y: Float,
        label: String,
        value: String,
        valuePaint: Paint,
    ) {
        canvas.drawText(label, CONTENT_LEFT, y, metaLabelPaint)
        val valueWidth = valuePaint.measureText(value)
        canvas.drawText(value, CONTENT_RIGHT - valueWidth, y, valuePaint)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return listOf("")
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
        if (current.isNotEmpty()) {
            lines += current.toString()
        }
        return lines.ifEmpty { listOf(text) }
    }

    private companion object {
        const val PAGE_WIDTH = 420
        const val PAGE_HEIGHT = 842
        const val CARD_LEFT = 16f
        const val CARD_TOP = 16f
        const val CARD_RIGHT = 404f
        const val CARD_BOTTOM = 826f
        const val CARD_RADIUS = 16f
        const val CONTENT_LEFT = 36f
        const val CONTENT_RIGHT = 384f
        const val CONTENT_TOP = 50f
        const val CONTENT_BOTTOM = 796f

        val dateTimeFmt: DateTimeFormatter = DateTimeFormatter
            .ofPattern("dd/MM/yyyy · HH:mm")
            .withZone(ZoneId.of("Asia/Ho_Chi_Minh"))

        val inkColor = Color.parseColor("#0F172A")
        val inkMutedColor = Color.parseColor("#475569")
        val inkSubtleColor = Color.parseColor("#64748B")
        val accentColor = Color.parseColor("#0B6A80")
        val accentDarkColor = Color.parseColor("#0B5568")
        val accentBgColor = Color.parseColor("#D5ECF2")
        val positiveColor = Color.parseColor("#147A3C")

        val backdropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F4F6F9")
            style = Paint.Style.FILL
        }
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D0D9E4")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val invoiceHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }
        val totalBoxFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EBF6F9")
            style = Paint.Style.FILL
        }
        val totalBoxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B8DCE6")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val thinDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 0.8f
        }

        val storePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 19f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titleAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 15.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val invoiceNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMutedColor
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val metaValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val itemNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val itemPricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMutedColor
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val subtlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkSubtleColor
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val summaryValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val positiveValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = positiveColor
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val accentValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val totalBoxLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentDarkColor
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val totalBoxAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 22.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val countBadgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentBgColor
            style = Paint.Style.FILL
        }
        val countDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        val countBadgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentDarkColor
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
}
