package com.example.salemanager.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val downloadUrl: String,
    val changelog: String = "",
    val mandatory: Boolean = false,
) {
    fun isNewerThan(currentVersionCode: Int): Boolean =
        versionCode > currentVersionCode && downloadUrl.isNotBlank()

    fun toMap(): Map<String, Any> = mapOf(
        "versionCode" to versionCode,
        "versionName" to versionName.trim(),
        "downloadUrl" to downloadUrl.trim(),
        "changelog" to changelog.trim(),
        "mandatory" to mandatory,
        "updatedAt" to System.currentTimeMillis(),
    )

    companion object {
        fun fromMap(data: Map<String, Any?>?): AppUpdateInfo? {
            if (data == null) return null
            val code = (data["versionCode"] as? Number)?.toInt() ?: return null
            val url = (data["downloadUrl"] as? String)?.trim().orEmpty()
            if (code <= 0 || url.isEmpty()) return null
            val name = (data["versionName"] as? String)?.trim().orEmpty().ifEmpty { "v$code" }
            val notes = (data["changelog"] as? String)?.trim().orEmpty()
            val force = (data["mandatory"] as? Boolean) ?: false
            return AppUpdateInfo(
                versionCode = code,
                versionName = name,
                downloadUrl = url,
                changelog = notes,
                mandatory = force,
            )
        }
    }
}

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data object NeedsUnknownSourcesPermission : InstallLaunchResult
    data class Failed(val message: String) : InstallLaunchResult
}

object AppUpdateManager {
    private const val COLLECTION_CONFIG = "config"
    private const val DOC_APP_UPDATE = "app_update"
    private const val MAX_REDIRECTS = 6
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    suspend fun fetchLatest(
        firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    ): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val docRef = firestore.collection(COLLECTION_CONFIG).document(DOC_APP_UPDATE)
            val snap = try {
                docRef.get(Source.SERVER).await()
            } catch (_: Exception) {
                docRef.get().await()
            }
            if (!snap.exists()) null else AppUpdateInfo.fromMap(snap.data)
        }
    }

    suspend fun publishUpdate(
        info: AppUpdateInfo,
        firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(info.versionCode > 0) { "Mã phiên bản phải lớn hơn 0" }
            require(
                info.downloadUrl.startsWith("https://", ignoreCase = true) ||
                    info.downloadUrl.startsWith("http://", ignoreCase = true),
            ) { "Link tải APK phải bắt đầu bằng https://" }
            firestore.collection(COLLECTION_CONFIG)
                .document(DOC_APP_UPDATE)
                .set(info.toMap())
                .await()
            Unit
        }
    }

    /**
     * Downloads the APK to app cache with redirect support (GitHub Releases, Drive, CDN).
     * Reports progress as a fraction in 0f..1f (or null if total length is unknown).
     */
    suspend fun downloadApk(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Clean older cached APKs to avoid wasting storage
            updatesDir.listFiles()?.forEach { old ->
                if (old.name != "sale-manager-v${info.versionCode}.apk") {
                    old.delete()
                }
            }
            val targetFile = File(updatesDir, "sale-manager-v${info.versionCode}.apk")
            val tempFile = File(updatesDir, "sale-manager-v${info.versionCode}.apk.tmp")
            if (tempFile.exists()) tempFile.delete()

            val conn = openFollowingRedirects(info.downloadUrl)
            try {
                val status = conn.responseCode
                if (status !in 200..299) {
                    throw IllegalStateException("Máy chủ trả về mã lỗi $status khi tải bản cập nhật.")
                }
                val total = conn.contentLengthLong
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                conn.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                        output.flush()
                    }
                }
            } finally {
                conn.disconnect()
            }

            if (!isValidApkFile(tempFile)) {
                tempFile.delete()
                throw IllegalStateException(
                    "File tải về không phải APK hợp lệ. Hãy kiểm tra lại link tải trực tiếp (.apk).",
                )
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            targetFile
        }
    }

    fun launchInstall(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return InstallLaunchResult.Failed("Không tìm thấy file cài đặt vừa tải.")
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            return InstallLaunchResult.NeedsUnknownSourcesPermission
        }
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallLaunchResult.Launched
        } catch (_: Exception) {
            InstallLaunchResult.Failed("Không thể mở trình cài đặt Android trên thiết bị này.")
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    internal fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        val header = ByteArray(4)
        file.inputStream().use { input ->
            if (input.read(header) != 4) return false
        }
        // APK is a ZIP archive starting with 'P', 'K', 0x03, 0x04
        return header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
    }

    private fun openFollowingRedirects(rawUrl: String): HttpURLConnection {
        var currentUrl = rawUrl.trim()
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "SaleManager-Android-Updater")
                setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Link tải chuyển hướng không hợp lệ.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Link tải chuyển hướng quá nhiều lần.")
    }
}
