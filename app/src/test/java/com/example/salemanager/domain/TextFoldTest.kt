package com.example.salemanager.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TextFoldTest {
    @Test
    fun `removes diacritics, lowercases and collapses spaces`() {
        assertEquals("day dien 2.5", TextFold.fold("  Dây   ĐIỆN 2.5 "))
        assertEquals("do dien", TextFold.fold("Đồ điện"))
    }
}
