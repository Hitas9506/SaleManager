package com.example.salemanager.feature.invoice

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.model.UnitDef
import com.example.salemanager.feature.settings.BankAccountInfo
import java.io.OutputStream
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class InvoicePdfWriter {
    fun write(
        invoice: SaleInvoice,
        units: Map<String, List<UnitDef>>,
        out: OutputStream,
        bank: BankAccountInfo? = null,
    ) {
        val doc = PdfDocument()
        try {
            var pageNumber = 1
            var page = startStyledPage(doc, pageNumber)
            var canvas = page.canvas
            var y = CONTENT_TOP

            // Store name
            canvas.drawText(InvoiceText.STORE_NAME, CONTENT_LEFT, y, storePaint)
            y += 26f

            // "HÓA ĐƠN BÁN HÀNG" + status pill badge
            canvas.drawText("HÓA ĐƠN BÁN HÀNG", CONTENT_LEFT, y, titleAccentPaint)
            drawStatusBadge(canvas, isPaidFull = invoice.debt <= 0L, baselineY = y)
            y += 30f

            // Invoice number
            canvas.drawText(invoice.number, CONTENT_LEFT, y, numberPaint)
            y += 27f

            // Customer & Timestamp meta rows
            drawMetaRow(canvas, y, "Khách hàng", invoice.customerName, metaValuePaint)
            y += 24f
            drawMetaRow(canvas, y, "Thời gian", timeFormatter.format(invoice.createdAt), metaValuePaint)
            y += 16f

            // Divider
            canvas.drawLine(CONTENT_LEFT, y, CONTENT_RIGHT, y, dividerPaint)
            y += 25f

            // Section header
            canvas.drawText("Chi tiết mặt hàng (${invoice.lines.size})", CONTENT_LEFT, y, sectionPaint)
            y += 26f

            // Itemized lines
            for ((idx, line) in invoice.lines.withIndex()) {
                val qtyStr = if (line.factor > 0L && line.qtyBase % line.factor == 0L) {
                    "${line.qtyBase / line.factor} ${line.unitName}"
                } else {
                    Quantities.format(line.qtyBase, units[line.productId].orEmpty())
                }
                val totalText = "${VndFormat.format(line.lineTotal)} đ"
                val totalWidth = itemPricePaint.measureText(totalText)
                val maxNameWidth = (CONTENT_RIGHT - CONTENT_LEFT) - totalWidth - 16f
                val nameLines = wrapText(line.productName, itemNamePaint, maxNameWidth)
                val hasOverride = line.unitPrice != line.listPrice
                val itemHeight = (nameLines.size * 18f) + (if (hasOverride) 15f else 0f) + 35f

                if (y + itemHeight > CONTENT_BOTTOM) {
                    doc.finishPage(page)
                    pageNumber++
                    page = startStyledPage(doc, pageNumber)
                    canvas = page.canvas
                    y = CONTENT_TOP
                }

                val itemStartY = y
                // Left-aligned wrapped product name
                for (nameLine in nameLines) {
                    canvas.drawText(nameLine, CONTENT_LEFT, y, itemNamePaint)
                    y += 18f
                }

                // Qty × unitPrice
                var lastLineY = y
                val qtyPriceText = "$qtyStr × ${VndFormat.format(line.unitPrice)} đ"
                canvas.drawText(qtyPriceText, CONTENT_LEFT, lastLineY, mutedSubPaint)

                if (hasOverride) {
                    lastLineY += 15f
                    val listText = "Giá niêm yết ${VndFormat.format(line.listPrice)} đ"
                    canvas.drawText(listText, CONTENT_LEFT, lastLineY, subtlePaint)
                }

                // Right-aligned line total vertically centered against the item block
                val priceCenterY = (itemStartY + lastLineY) / 2f + 2f
                canvas.drawText(totalText, CONTENT_RIGHT - totalWidth, priceCenterY, itemPricePaint)

                if (idx < invoice.lines.lastIndex) {
                    y = lastLineY + 12f
                    canvas.drawLine(CONTENT_LEFT, y, CONTENT_RIGHT, y, thinDividerPaint)
                    y += 23f
                } else {
                    y = lastLineY + 14f
                }
            }

            // Totals block
            val totalsHeight = 104f + if (invoice.debt > 0L) 22f else 0f
            if (y + totalsHeight > CONTENT_BOTTOM) {
                doc.finishPage(page)
                pageNumber++
                page = startStyledPage(doc, pageNumber)
                canvas = page.canvas
                y = CONTENT_TOP
            }

            canvas.drawLine(CONTENT_LEFT, y, CONTENT_RIGHT, y, dividerPaint)
            y += 26f

            // Tổng cộng
            canvas.drawText("Tổng cộng", CONTENT_LEFT, y, totalLabelPaint)
            val grandTotalText = "${VndFormat.format(invoice.total)} đ"
            val grandTotalWidth = totalAmountPaint.measureText(grandTotalText)
            canvas.drawText(grandTotalText, CONTENT_RIGHT - grandTotalWidth, y, totalAmountPaint)
            y += 26f

            // Đã thanh toán
            drawMetaRow(canvas, y, "Đã thanh toán", "${VndFormat.format(invoice.paid)} đ", positiveValuePaint)
            y += 24f

            // Còn lại (chỉ hiện khi > 0)
            if (invoice.debt > 0L) {
                drawMetaRow(canvas, y, "Còn lại", "${VndFormat.format(invoice.debt)} đ", accentValuePaint)
                y += 24f
            }

            // Optional VietQR payment block
            val qrAmount = if (invoice.debt > 0L) invoice.debt else invoice.total
            if (bank != null && bank.isConfigured && qrAmount > 0L) {
                y += 6f
                if (y + PdfPaymentQrBlock.BLOCK_HEIGHT + 34f > CONTENT_BOTTOM) {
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
                    amount = qrAmount,
                    note = "TT ${invoice.number}",
                )
                if (drawn) {
                    y += PdfPaymentQrBlock.BLOCK_HEIGHT + 18f
                }
            } else {
                y += 14f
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

    private fun drawStatusBadge(canvas: Canvas, isPaidFull: Boolean, baselineY: Float) {
        val text = if (isPaidFull) "Đã thanh toán" else "Chờ thanh toán"
        val bgPaint = if (isPaidFull) positiveBadgeBgPaint else pendingBadgeBgPaint
        val dotPaint = if (isPaidFull) positiveDotPaint else pendingDotPaint
        val textPaint = if (isPaidFull) positiveBadgeTextPaint else pendingBadgeTextPaint

        val textWidth = textPaint.measureText(text)
        val pillWidth = 10f + 6f + 6f + textWidth + 12f
        val pillHeight = 22f
        val pillLeft = CONTENT_RIGHT - pillWidth
        val pillTop = baselineY - 15f
        val rect = RectF(pillLeft, pillTop, CONTENT_RIGHT, pillTop + pillHeight)
        canvas.drawRoundRect(rect, pillHeight / 2f, pillHeight / 2f, bgPaint)

        val dotCenterY = pillTop + pillHeight / 2f
        canvas.drawCircle(pillLeft + 11f, dotCenterY, 3f, dotPaint)
        canvas.drawText(text, pillLeft + 19f, baselineY, textPaint)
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

        val timeFormatter: DateTimeFormatter = DateTimeFormatter
            .ofPattern("dd/MM/yyyy · HH:mm")
            .withZone(ZoneId.systemDefault())

        val inkColor = Color.parseColor("#0F172A")
        val inkMutedColor = Color.parseColor("#475569")
        val inkSubtleColor = Color.parseColor("#64748B")
        val sectionColor = Color.parseColor("#334155")
        val accentColor = Color.parseColor("#0B6A80")
        val positiveColor = Color.parseColor("#147A3C")
        val positiveBgColor = Color.parseColor("#CDEBD6")
        val positiveTextColor = Color.parseColor("#0F5B2C")
        val pendingBgColor = Color.parseColor("#D5ECF2")
        val pendingTextColor = Color.parseColor("#0B5568")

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
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val thinDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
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
        val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 22f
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
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sectionColor
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val itemNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val itemPricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMutedColor
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val subtlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkSubtleColor
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val totalLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val totalAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val positiveValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = positiveColor
            textSize = 15.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val accentValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 15.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val positiveBadgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = positiveBgColor
            style = Paint.Style.FILL
        }
        val positiveDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = positiveColor
            style = Paint.Style.FILL
        }
        val positiveBadgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = positiveTextColor
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val pendingBadgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pendingBgColor
            style = Paint.Style.FILL
        }
        val pendingDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        val pendingBadgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pendingTextColor
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
}
