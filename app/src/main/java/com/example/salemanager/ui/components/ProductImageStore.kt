package com.example.salemanager.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.salemanager.domain.TextFold
import java.io.File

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
    private const val LOCATION_DIR = "location_images"
    private const val MAX_CACHE_ENTRIES = 120
    private const val MAX_THUMB_EDGE = 256
    private const val MAX_LOCATION_EDGE = 768

    private sealed interface CachedBitmap {
        data class Found(val bitmap: ImageBitmap) : CachedBitmap
        data object Missing : CachedBitmap
    }

    var version by mutableIntStateOf(0)
        private set

    private val cacheLock = Any()
    private val cache = object : LinkedHashMap<String, CachedBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedBitmap>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    private fun getCached(key: String): CachedBitmap? = synchronized(cacheLock) { cache[key] }

    private fun putCached(key: String, value: CachedBitmap) {
        synchronized(cacheLock) { cache[key] = value }
    }

    private fun removeCached(key: String) {
        synchronized(cacheLock) { cache.remove(key) }
    }

    private fun computeSampleSize(bounds: BitmapFactory.Options, maxEdge: Int): Int {
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        if (longest > maxEdge) {
            while (longest / (sample * 2) >= maxEdge) {
                sample *= 2
            }
        }
        return sample
    }

    private fun decodeSampledFile(file: File, maxEdge: Int = MAX_THUMB_EDGE): ImageBitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val opts = BitmapFactory.Options().apply { inSampleSize = computeSampleSize(bounds, maxEdge) }
        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
    }.getOrNull()

    private fun decodeSampledAsset(context: Context, assetPath: String): ImageBitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = computeSampleSize(bounds, MAX_THUMB_EDGE) }
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
        }
    }.getOrNull()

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
            removeCached("custom:$productId")
            version++
            true
        }.getOrDefault(false)
    }

    fun deleteCustomImage(context: Context, productId: String) {
        if (productId.isBlank()) return
        runCatching {
            customFile(context, productId).delete()
            removeCached("custom:$productId")
            version++
        }
    }

    private fun locationFile(context: Context, productId: String): File =
        File(File(context.filesDir, LOCATION_DIR), "$productId.jpg")

    fun hasLocationImage(context: Context, productId: String): Boolean =
        productId.isNotBlank() && locationFile(context, productId).exists()

    fun saveLocationImage(context: Context, productId: String, jpegBytes: ByteArray): Boolean {
        if (productId.isBlank() || jpegBytes.isEmpty()) return false
        return runCatching {
            val file = locationFile(context, productId)
            file.parentFile?.mkdirs()
            file.writeBytes(jpegBytes)
            removeCached("loc:$productId")
            version++
            true
        }.getOrDefault(false)
    }

    fun deleteLocationImage(context: Context, productId: String) {
        if (productId.isBlank()) return
        runCatching {
            locationFile(context, productId).delete()
            removeCached("loc:$productId")
            version++
        }
    }

    fun getCachedLocationBitmap(context: Context, productId: String): Pair<Boolean, ImageBitmap?> {
        if (productId.isBlank()) return true to null
        return when (val cached = getCached("loc:$productId")) {
            is CachedBitmap.Found -> true to cached.bitmap
            CachedBitmap.Missing -> true to null
            null -> false to null
        }
    }

    fun loadLocationBitmap(context: Context, productId: String): ImageBitmap? {
        if (productId.isBlank()) return null
        val key = "loc:$productId"
        when (val cached = getCached(key)) {
            is CachedBitmap.Found -> return cached.bitmap
            CachedBitmap.Missing -> return null
            null -> Unit
        }
        val file = locationFile(context, productId)
        val entry = if (file.exists()) {
            decodeSampledFile(file, MAX_LOCATION_EDGE)?.let { CachedBitmap.Found(it) } ?: CachedBitmap.Missing
        } else {
            CachedBitmap.Missing
        }
        putCached(key, entry)
        return (entry as? CachedBitmap.Found)?.bitmap
    }

    /**
     * Non-blocking in-memory cache lookup. Returns (true to bitmap-or-null) on hit,
     * or (false to null) when disk/asset decoding is needed off the main thread.
     */
    fun getCachedBitmap(
        context: Context,
        productId: String,
        name: String,
        aliases: List<String> = emptyList(),
    ): Pair<Boolean, ImageBitmap?> {
        if (productId.isNotBlank()) {
            when (val cached = getCached("custom:$productId")) {
                is CachedBitmap.Found -> return true to cached.bitmap
                CachedBitmap.Missing -> Unit
                null -> return false to null
            }
        }
        val assetName = ProductImageMatcher.matchAsset(productId, name, aliases, assetIndex(context))
            ?: return true to null
        return when (val cachedAsset = getCached("asset:$assetName")) {
            is CachedBitmap.Found -> true to cachedAsset.bitmap
            CachedBitmap.Missing -> true to null
            null -> false to null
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
            when (val cached = getCached(customKey)) {
                is CachedBitmap.Found -> return cached.bitmap
                CachedBitmap.Missing -> Unit
                null -> {
                    val file = customFile(context, productId)
                    val entry = if (file.exists()) {
                        decodeSampledFile(file)?.let { CachedBitmap.Found(it) } ?: CachedBitmap.Missing
                    } else {
                        CachedBitmap.Missing
                    }
                    putCached(customKey, entry)
                    if (entry is CachedBitmap.Found) return entry.bitmap
                }
            }
        }

        val assetName = ProductImageMatcher.matchAsset(productId, name, aliases, assetIndex(context))
            ?: return null
        val assetKey = "asset:$assetName"
        val cachedAsset = getCached(assetKey)
        if (cachedAsset != null) {
            return (cachedAsset as? CachedBitmap.Found)?.bitmap
        }
        val entry = decodeSampledAsset(context, "$ASSETS_DIR/$assetName")
            ?.let { CachedBitmap.Found(it) }
            ?: CachedBitmap.Missing
        putCached(assetKey, entry)
        return (entry as? CachedBitmap.Found)?.bitmap
    }
}
