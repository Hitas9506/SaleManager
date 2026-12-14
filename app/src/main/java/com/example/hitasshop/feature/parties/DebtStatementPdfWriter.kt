package com.example.hitasshop.feature.parties

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.feature.invoice.InvoiceText
import java.io.OutputStream
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class DebtStatementPdfWriter {
    private val dateTimeFmt = DateTimeFormatter
        .ofPattern("dd/MM/yyyy · HH:mm")
        .withZone(ZoneId.of("Asia/Ho_Chi_Minh"))

    fun write(
        customerName: String,
        items: List<DebtInvoiceUi>,
        out: OutputStream,
        generatedAt: Instant = Instant.now(),
    ) {
        val doc = PdfDocument()
        val sorted = items.sortedBy { it.invoice.createdAt }
        val lines = buildList {
            add(InvoiceText.STORE_NAME)
            add("BẢNG KÊ CÔNG NỢ KHÁCH HÀNG")
            add("Khách hàng: $customerName")
            add("Ngày lập: ${dateTimeFmt.format(generatedAt)}")
            add("----------------------------------------")
            sorted.forEachIndexed { idx, item ->
                val inv = item.invoice
                add("${idx + 1}. Hóa đơn ${inv.number} (${dateTimeFmt.format(inv.createdAt)})")
                inv.lines.forEach { l ->
                    val qtyStr = if (l.factor > 0L && l.qtyBase % l.factor == 0L) {
                        "${l.qtyBase / l.factor} ${l.unitName}"
                    } else {
                        BigDecimal.valueOf(l.qtyBase)
                            .divide(BigDecimal.valueOf(l.factor.coerceAtLeast(1L)), 2, java.math.RoundingMode.HALF_UP)
                            .stripTrailingZeros()
                            .toPlainString()
                            .replace('.', ',') + " ${l.unitName}"
                    }
                    add("   • ${l.productName}: $qtyStr × ${VndFormat.format(l.unitPrice)}đ = ${VndFormat.format(l.lineTotal)}đ")
                }
                val alreadyPaid = (inv.total - item.remainingDebt).coerceAtLeast(0L)
                add("   Tổng đơn: ${VndFormat.format(inv.total)}đ | Đã trả: ${VndFormat.format(alreadyPaid)}đ | Còn nợ: ${VndFormat.format(item.remainingDebt)}đ")
                add("")
            }
            add("----------------------------------------")
            val totalDebt = sorted.sumOf { it.remainingDebt }
            add("TỔNG NỢ CẦN THANH TOÁN (${sorted.size} hóa đơn): ${VndFormat.format(totalDebt)} đ")
        }

        val titlePaint = Paint().apply {
            textSize = 15f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply { textSize = 12.5f }
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var y = 48f
        lines.forEachIndexed { idx, line ->
            if (y > 790f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                y = 48f
            }
            val paint = if (idx <= 1 || idx == lines.lastIndex) titlePaint else bodyPaint
            page.canvas.drawText(line, 34f, y, paint)
            y += 20f
        }
        doc.finishPage(page)
        doc.writeTo(out)
        doc.close()
    }
}
