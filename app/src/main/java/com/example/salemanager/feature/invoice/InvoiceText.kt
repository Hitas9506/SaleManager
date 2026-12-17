package com.example.salemanager.feature.invoice

import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.model.UnitDef

object InvoiceText {
    const val DEFAULT_STORE_NAME = "Sale Manager"

    @Volatile
    var STORE_NAME: String = DEFAULT_STORE_NAME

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
        if (invoice.debt > 0L) {
            add("Còn nợ: ${VndFormat.format(invoice.debt)}đ")
        }
    }
}
