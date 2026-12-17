package com.example.salemanager.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassDecisionTest {
    @Test
    fun api26And30UseSolidFallback() {
        assertFalse(shouldUseGlassBlur(sdkInt = 26, isPowerSaveMode = false, reduceTransparency = false))
        assertFalse(shouldUseGlassBlur(sdkInt = 30, isPowerSaveMode = false, reduceTransparency = false))
    }

    @Test
    fun api31And33UseBlurWhenNoRestrictions() {
        assertTrue(shouldUseGlassBlur(sdkInt = 31, isPowerSaveMode = false, reduceTransparency = false))
        assertTrue(shouldUseGlassBlur(sdkInt = 33, isPowerSaveMode = false, reduceTransparency = false))
    }

    @Test
    fun powerSaveOrReduceTransparencyForcesSolid() {
        assertFalse(shouldUseGlassBlur(sdkInt = 33, isPowerSaveMode = true, reduceTransparency = false))
        assertFalse(shouldUseGlassBlur(sdkInt = 33, isPowerSaveMode = false, reduceTransparency = true))
    }
}
