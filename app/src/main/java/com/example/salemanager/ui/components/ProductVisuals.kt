package com.example.salemanager.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.salemanager.data.ai.ImageEncoder
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private data class SwatchColors(val bg: Color, val fg: Color)

private val SwatchPalette = listOf(
    SwatchColors(HitasColors.InfoTint, HitasColors.OnInfoTint),
    SwatchColors(HitasColors.WarningTint, HitasColors.OnWarningTint),
    SwatchColors(HitasColors.AccentTint, HitasColors.OnAccentTint),
    SwatchColors(HitasColors.PositiveTint, HitasColors.OnPositiveTint),
    SwatchColors(HitasColors.PurpleTint, HitasColors.Ink),
)

@Composable
fun CategorySwatch(
    category: String,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cornerRadius: Dp = 12.dp,
) {
    val key = category.ifBlank { name }.trim()
    val palette = remember(key) {
        SwatchPalette[Math.floorMod(key.hashCode(), SwatchPalette.size)]
    }
    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "?"
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(palette.bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = palette.fg,
            fontSize = (size.value * 0.34f).sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun ProductThumbnail(
    productId: String,
    name: String,
    category: String,
    aliases: List<String> = emptyList(),
    previewBytes: ByteArray? = null,
    size: Dp = 54.dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val version = ProductImageStore.version
    val previewBitmap = remember(previewBytes) {
        previewBytes?.let { bytes ->
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    var asyncBitmap by remember(productId, name, aliases, version) {
        val (hit, bmp) = if (previewBytes == null) {
            ProductImageStore.getCachedBitmap(context, productId, name, aliases)
        } else {
            true to null
        }
        mutableStateOf(if (hit) bmp else null)
    }
    LaunchedEffect(productId, name, aliases, previewBytes, version) {
        if (previewBytes == null) {
            val (hit, _) = ProductImageStore.getCachedBitmap(context, productId, name, aliases)
            if (!hit) {
                asyncBitmap = withContext(Dispatchers.IO) {
                    ProductImageStore.loadBitmap(context, productId, name, aliases)
                }
            }
        }
    }
    val bitmap = previewBitmap ?: asyncBitmap

    val shape = RoundedCornerShape(cornerRadius)
    if (bitmap != null) {
        Surface(
            modifier = modifier.size(size),
            shape = shape,
            color = HitasColors.DarkImageBg,
            border = BorderStroke(0.5.dp, HitasColors.Border),
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape),
            )
        }
    } else {
        CategorySwatch(
            category = category,
            name = name,
            size = size,
            cornerRadius = cornerRadius,
            modifier = modifier,
        )
    }
}

@Composable
fun LocationPhotoPreview(
    productId: String,
    previewBytes: ByteArray? = null,
    modifier: Modifier = Modifier,
    onClick: (androidx.compose.ui.graphics.ImageBitmap) -> Unit = {},
) {
    val context = LocalContext.current
    val version = ProductImageStore.version
    val previewBitmap = remember(previewBytes) {
        previewBytes?.let { bytes ->
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    var asyncBitmap by remember(productId, version) {
        val (hit, bmp) = if (previewBytes == null) {
            ProductImageStore.getCachedLocationBitmap(context, productId)
        } else {
            true to null
        }
        mutableStateOf(if (hit) bmp else null)
    }
    LaunchedEffect(productId, previewBytes, version) {
        if (previewBytes == null) {
            val (hit, _) = ProductImageStore.getCachedLocationBitmap(context, productId)
            if (!hit) {
                asyncBitmap = withContext(Dispatchers.IO) {
                    ProductImageStore.loadLocationBitmap(context, productId)
                }
            }
        }
    }
    val bitmap = previewBitmap ?: asyncBitmap
    if (bitmap != null) {
        val shape = GlassTokens.InnerCardShape
        Surface(
            modifier = modifier.clip(shape),
            shape = shape,
            color = HitasColors.DarkImageBg,
            border = BorderStroke(0.5.dp, HitasColors.Border),
            onClick = { onClick(bitmap) },
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = "Ảnh vị trí trong tiệm",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape),
            )
        }
    }
}

@Composable
fun StatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 7.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color),
    )
}

val SparkleVector: ImageVector by lazy {
    ImageVector.Builder("HitasSparkleVector", 24.dp, 24.dp, 24f, 24f)
        .path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 2.5f)
            lineTo(14.3f, 9.7f)
            lineTo(21.5f, 12f)
            lineTo(14.3f, 14.3f)
            lineTo(12f, 21.5f)
            lineTo(9.7f, 14.3f)
            lineTo(2.5f, 12f)
            lineTo(9.7f, 9.7f)
            close()
        }
        .build()
}

val CameraLineVector: ImageVector by lazy {
    ImageVector.Builder("HitasCameraLineVector", 24.dp, 24.dp, 24f, 24f)
        .path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(4f, 8f)
            lineTo(7.5f, 8f)
            lineTo(9.2f, 5.5f)
            lineTo(14.8f, 5.5f)
            lineTo(16.5f, 8f)
            lineTo(20f, 8f)
            arcTo(2f, 2f, 0f, false, true, 22f, 10f)
            lineTo(22f, 18f)
            arcTo(2f, 2f, 0f, false, true, 20f, 20f)
            lineTo(4f, 20f)
            arcTo(2f, 2f, 0f, false, true, 2f, 18f)
            lineTo(2f, 10f)
            arcTo(2f, 2f, 0f, false, true, 4f, 8f)
            close()
            moveTo(12f, 10.5f)
            arcTo(3.5f, 3.5f, 0f, true, true, 11.99f, 10.5f)
            close()
        }
        .build()
}

val GalleryLineVector: ImageVector by lazy {
    ImageVector.Builder("HitasGalleryLineVector", 24.dp, 24.dp, 24f, 24f)
        .path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(5f, 3f)
            lineTo(19f, 3f)
            arcTo(2f, 2f, 0f, false, true, 21f, 5f)
            lineTo(21f, 19f)
            arcTo(2f, 2f, 0f, false, true, 19f, 21f)
            lineTo(5f, 21f)
            arcTo(2f, 2f, 0f, false, true, 3f, 19f)
            lineTo(3f, 5f)
            arcTo(2f, 2f, 0f, false, true, 5f, 3f)
            close()
            moveTo(8.5f, 7.5f)
            arcTo(1.2f, 1.2f, 0f, true, true, 8.49f, 7.5f)
            close()
            moveTo(21f, 15f)
            lineTo(16f, 10f)
            lineTo(5f, 21f)
        }
        .build()
}

val ArrowUpVector: ImageVector by lazy {
    ImageVector.Builder("HitasArrowUpVector", 24.dp, 24.dp, 24f, 24f)
        .path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.1f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12f, 19f)
            lineTo(12f, 5f)
            moveTo(6f, 11f)
            lineTo(12f, 5f)
            lineTo(18f, 11f)
        }
        .build()
}

object PhotoCaptureHelper {
    fun createTempImageUri(context: Context): Pair<Uri, File> {
        val file = File(context.cacheDir, "scan_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return uri to file
    }

    fun decodeAndEncodeJpeg(
        context: Context,
        uri: Uri,
        maxEdge: Int = 1280,
        quality: Int = 85,
    ): ByteArray? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        if (longest > maxEdge) {
            while (longest / (sampleSize * 2) >= maxEdge) {
                sampleSize *= 2
            }
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val raw = BitmapFactory.decodeStream(stream, null, decodeOpts) ?: return@use null
            try {
                ImageEncoder.toJpeg(raw, maxEdge = maxEdge, quality = quality)
            } finally {
                raw.recycle()
            }
        }
    }.getOrNull()
}
