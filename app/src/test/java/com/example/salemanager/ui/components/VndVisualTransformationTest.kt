package com.example.salemanager.ui.components

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class VndVisualTransformationTest {
    @Test
    fun `formats thousands with dots and preserves cursor mapping`() {
        val res = VndVisualTransformation.filter(AnnotatedString("1250000"))
        assertEquals("1.250.000", res.text.text)
        assertEquals(0, res.offsetMapping.originalToTransformed(0))
        assertEquals(1, res.offsetMapping.originalToTransformed(1))
        assertEquals(5, res.offsetMapping.originalToTransformed(4))
        assertEquals(9, res.offsetMapping.originalToTransformed(7))
        assertEquals(4, res.offsetMapping.transformedToOriginal(5))
        assertEquals(7, res.offsetMapping.transformedToOriginal(9))
    }

    @Test
    fun `handles short and empty inputs cleanly`() {
        assertEquals("500", VndVisualTransformation.filter(AnnotatedString("500")).text.text)
        assertEquals("", VndVisualTransformation.filter(AnnotatedString("")).text.text)
    }
}
