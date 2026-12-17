package com.example.salemanager.feature.sale

import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.SaleError
import org.junit.Assert.assertEquals
import org.junit.Test

class SaleErrorTextTest {
    private val p = mapOf("p1" to Fixtures.wire())

    @Test
    fun `messages say what to do`() {
        assertEquals("Chỉ còn 2 cuộn 5 m. Giảm số lượng.", SaleErrorText.of(SaleError.InsufficientStock("p1", 2500, 2600), p))
        assertEquals("Dây điện 2.5 chưa có giá cho mức này. Sửa giá hoặc đổi mức giá.", SaleErrorText.of(SaleError.NoPrice("p1", "roll"), p))
        assertEquals("Chọn khách để ghi nợ.", SaleErrorText.of(SaleError.DebtWithoutCustomer, p))
        assertEquals("Tiền thu vượt tổng. Nhập lại số tiền.", SaleErrorText.of(SaleError.PaidExceedsTotal, p))
    }
}
