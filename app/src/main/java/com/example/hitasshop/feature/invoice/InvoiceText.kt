package com.example.hitasshop.feature.invoice

import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.model.UnitDef

object InvoiceText {
    const val STORE_NAME = "Cửa hàng phụ kiện Thái Tuấn"

    fun lines(invoice: SaleInvoice, units: Map<String, List<UnitDef>>): List<String> = buildList {
        add(STORE_NAME)
        add("HÓA ĐƠN ${invoice.number}")
        add("Khách: ${invoice.customerName}")
        add("---")
        for (l in invoice.lines) {
            val qtyStr = if (l.factor > 0L && l.qtyBase % l.factor == 0L) {
                "${l.qtyBase / l.factor} ${l.unitName}"
            } else {
                Quantities.format(l.qtyBase, units[l.productId].orEmpty())
            }
            val overrideNote = if (l.unitPrice != l.listPrice) {
                " (giá niêm yết ${VndFormat.format(l.listPrice)}đ)"
            } else {
                ""
            }
            add("${l.productName} — $qtyStr × ${VndFormat.format(l.unitPrice)}đ = ${VndFormat.format(l.lineTotal)}đ$overrideNote")
        }
        add("---")
        add("Tổng: ${VndFormat.format(invoice.total)}đ")
        add("Đã thu: ${VndFormat.format(invoice.paid)}đ")
        add("Còn nợ: ${VndFormat.format(invoice.debt)}đ")
    }
}
