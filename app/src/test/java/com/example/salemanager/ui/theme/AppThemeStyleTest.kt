package com.example.salemanager.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class AppThemeStyleTest {
    @Test
    fun `fromKey resolves known styles and defaults to flat`() {
        assertEquals(AppThemeStyle.LIQUID_GLASS, AppThemeStyle.fromKey("liquid_glass"))
        assertEquals(AppThemeStyle.FLAT, AppThemeStyle.fromKey("flat"))
        assertEquals(AppThemeStyle.FLAT, AppThemeStyle.fromKey(null))
        assertEquals(AppThemeStyle.FLAT, AppThemeStyle.fromKey("unknown"))
    }
}
