package com.example.salemanager.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppUpdateInfoTest {
    @Test
    fun `parses valid Firestore map and compares versionCode`() {
        val info = AppUpdateInfo.fromMap(
            mapOf(
                "versionCode" to 2L,
                "versionName" to "1.1",
                "downloadUrl" to "https://github.com/example/releases/download/v1.1/app-release.apk",
                "changelog" to "Cập nhật tính năng mới",
                "mandatory" to true,
            ),
        )
        assertNotNull(info)
        assertEquals(2, info!!.versionCode)
        assertEquals("1.1", info.versionName)
        assertTrue(info.mandatory)
        assertTrue(info.isNewerThan(1))
        assertFalse(info.isNewerThan(2))
        assertFalse(info.isNewerThan(3))
    }

    @Test
    fun `ignores invalid or incomplete metadata`() {
        assertNull(AppUpdateInfo.fromMap(null))
        assertNull(AppUpdateInfo.fromMap(mapOf("versionCode" to 0, "downloadUrl" to "https://a.com/x.apk")))
        assertNull(AppUpdateInfo.fromMap(mapOf("versionCode" to 2, "downloadUrl" to "   ")))
    }

    @Test
    fun `isValidApkFile validates ZIP magic bytes`() {
        val valid = File.createTempFile("valid_apk_", ".apk")
        val invalid = File.createTempFile("html_err_", ".apk")
        try {
            valid.writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00))
            invalid.writeText("<html>404 Not Found</html>")
            assertTrue(AppUpdateManager.isValidApkFile(valid))
            assertFalse(AppUpdateManager.isValidApkFile(invalid))
        } finally {
            valid.delete()
            invalid.delete()
        }
    }
}
