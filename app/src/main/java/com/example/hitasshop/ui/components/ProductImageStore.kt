package com.example.hitasshop.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.hitasshop.domain.TextFold
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object ProductImageMatcher {
    private val imageExtensions = setOf("webp", "jpg", "jpeg", "jfif", "png")

    fun normalizeKey(raw: String): String =
        TextFold.fold(raw.replace('_', ' ').replace('-', ' '))

    fun buildAssetIndex(filenames: Iterable<String>): Map<String, String> = buildMap {
        for (name in filenames) {
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext !in imageExtensions) continue
            val stem = name.substringBeforeLast('.')
            val key = normalizeKey(stem)
            if (key.isNotEmpty() && key !in this) {
                put(key, name)
            }
        }
    }

    fun matchAsset(
        productId: String,
        name: String,
        aliases: List<String>,
        assetKeys: Map<String, String>,
    ): String? {
        if (assetKeys.isEmpty()) return null

        if (productId.isNotBlank()) {
            assetKeys[normalizeKey(productId)]?.let { return it }
        }
        val nameKey = normalizeKey(name)
        if (nameKey.isNotEmpty()) {
            assetKeys[nameKey]?.let { return it }
        }
        for (alias in aliases) {
            val aliasKey = normalizeKey(alias)
            if (aliasKey.isNotEmpty()) {
                assetKeys[aliasKey]?.let { return it }
            }
        }

        val nameTokens = nameKey.split(' ').filter { it.isNotEmpty() }.toSet()
        if (nameTokens.isEmpty()) return null
        val nameNums = nameTokens.filter { it.any(Char::isDigit) }.toSet()

        return assetKeys.entries
            .mapNotNull { (assetKey, filename) ->
                val aTokens = assetKey.split(' ').filter { it.isNotEmpty() }.toSet()
                if (aTokens.size < 2 || !aTokens.all { it in nameTokens }) return@mapNotNull null
                val aNums = aTokens.filter { it.any(Char::isDigit) }.toSet()
                if (aNums.isNotEmpty() && nameNums.isNotEmpty() && aNums != nameNums) {
                    return@mapNotNull null
                }
                aTokens.size to filename
            }
            .maxByOrNull { it.first }
            ?.second
    }
}

object ProductImageStore {
    private const val ASSETS_DIR = "products"
    private const val LOCAL_DIR = "product_images"

    private sealed interface CachedBitmap {
        data class Found(val bitmap: ImageBitmap) : CachedBitmap
        data object Missing : CachedBitmap
    }

    var version by mutableIntStateOf(0)
        private set

    private val cache = ConcurrentHashMap<String, CachedBitmap>()

    @Volatile
    private var cachedAssetIndex: Map<String, String>? = null

    private fun assetIndex(context: Context): Map<String, String> {
        cachedAssetIndex?.let { return it }
        val list = runCatching { context.assets.list(ASSETS_DIR)?.toList().orEmpty() }.getOrDefault(emptyList())
        return ProductImageMatcher.buildAssetIndex(list).also { cachedAssetIndex = it }
    }

    private fun customFile(context: Context, productId: String): File =
        File(File(context.filesDir, LOCAL_DIR), "$productId.jpg")

    fun hasCustomImage(context: Context, productId: String): Boolean =
        productId.isNotBlank() && customFile(context, productId).exists()

    fun saveCustomImage(context: Context, productId: String, jpegBytes: ByteArray): Boolean {
        if (productId.isBlank() || jpegBytes.isEmpty()) return false
        return runCatching {
            val file = customFile(context, productId)
            file.parentFile?.mkdirs()
            file.writeBytes(jpegBytes)
            cache.remove("custom:$productId")
            version++
            true
        }.getOrDefault(false)
    }

    fun deleteCustomImage(context: Context, productId: String) {
        if (productId.isBlank()) return
        runCatching {
            customFile(context, productId).delete()
            cache.remove("custom:$productId")
            version++
        }
    }

    fun loadBitmap(
        context: Context,
        productId: String,
        name: String,
        aliases: List<String> = emptyList(),
    ): ImageBitmap? {
        if (productId.isNotBlank()) {
            val customKey = "custom:$productId"
            val customFile = customFile(context, productId)
            if (customFile.exists()) {
                val entry = cache.getOrPut(customKey) {
                    val bmp = runCatching { BitmapFactory.decodeFile(customFile.absolutePath)?.asImageBitmap() }.getOrNull()
                    if (bmp != null) CachedBitmap.Found(bmp) else CachedBitmap.Missing
                }
                if (entry is CachedBitmap.Found) return entry.bitmap
            }
        }

        val assetName = ProductImageMatcher.matchAsset(productId, name, aliases, assetIndex(context))
            ?: return null
        val assetKey = "asset:$assetName"
        val entry = cache.getOrPut(assetKey) {
            val bmp = runCatching {
                context.assets.open("$ASSETS_DIR/$assetName").use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
            if (bmp != null) CachedBitmap.Found(bmp) else CachedBitmap.Missing
        }
        return (entry as? CachedBitmap.Found)?.bitmap
    }
}
