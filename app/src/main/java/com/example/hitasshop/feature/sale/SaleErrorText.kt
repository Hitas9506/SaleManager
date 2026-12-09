package com.example.hitasshop.feature.sale

import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.SaleError
import com.example.hitasshop.domain.model.Product

object SaleErrorText {
    fun of(e: SaleError, products: Map<String, Product>): String = when (e) {
        is SaleError.InsufficientStock -> {
            val product = products[e.productId]
            val available = product?.let { Quantities.format(e.available, it.units) } ?: e.available.toString()
            "Chỉ còn $available. Giảm số lượng."
        }
        is SaleError.NoPrice -> {
            val name = products[e.productId]?.name ?: "Hàng"
            "$name chưa có giá cho mức này. Sửa giá hoặc đổi mức giá."
        }
        SaleError.DebtWithoutCustomer -> "Chọn khách để ghi nợ."
        SaleError.PaidExceedsTotal -> "Tiền thu vượt tổng. Nhập lại số tiền."
        is SaleError.InvalidPrice -> "Giá không hợp lệ. Nhập số từ 0 trở lên."
        SaleError.EmptyCart -> "Giỏ hàng đang trống."
        is SaleError.UnknownProduct -> "Không tìm thấy hàng."
        is SaleError.UnknownUnit -> "Không tìm thấy đơn vị."
    }
}
