package com.example.salemanager.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VietQrTest {

    @Test
    fun `builds valid EMVCo VietQR payload with CRC16`() {
        val payload = VietQr.buildPayload(
            bankBin = "970436",
            accountNumber = "0123456789",
            amount = 150000L,
            note = "Thanh toán hóa đơn 01",
        )
        assertTrue(payload.startsWith("000201010212"))
        assertTrue(payload.contains("A000000727"))
        assertTrue(payload.contains("970436"))
        assertTrue(payload.contains("0123456789"))
        assertTrue(payload.contains("5303704"))
        assertTrue(payload.contains("5406150000"))
        assertTrue(payload.contains("5802VN"))
        assertTrue(payload.contains("6304"))
        // Verify CRC16 matches trailing 4 hex chars
        val body = payload.dropLast(4)
        val expectedCrc = VietQr.crc16CcittFalse(body.toByteArray(Charsets.US_ASCII))
            .toString(16).uppercase().padStart(4, '0')
        assertEquals(expectedCrc, payload.takeLast(4))
    }

    @Test
    fun `qr encoder produces square matrix with intact finder patterns`() {
        val payload = VietQr.buildPayload(
            bankBin = "970422",
            accountNumber = "999988887777",
            amount = 250000L,
        )
        val matrix = QrCodeEncoder.encode(payload)
        assertTrue(matrix.size >= 29)
        assertEquals(matrix.size, matrix[0].size)
        // Top-left 7x7 finder outer ring is dark, center 3x3 is dark
        assertTrue(matrix[0][0])
        assertTrue(matrix[0][6])
        assertTrue(matrix[6][0])
        assertTrue(matrix[3][3])
        // Separator around finder is light
        assertTrue(!matrix[0][7])
        assertTrue(!matrix[7][0])
    }
}
