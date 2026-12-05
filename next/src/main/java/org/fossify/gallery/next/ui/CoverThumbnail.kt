package org.fossify.gallery.next.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.Collections
import java.util.LinkedHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_CACHE_ENTRIES = 64
private const val DECODE_TARGET_PX = 256
private const val FADE_IN_MS = 180

private val thumbnailCache: MutableMap<String, Bitmap?> =
    Collections.synchronizedMap(
        object : LinkedHashMap<String, Bitmap?>(MAX_CACHE_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap?>?): Boolean {
                return size > MAX_CACHE_ENTRIES
            }
        },
    )

private val placeholderTones = intArrayOf(
    0xFFC9D4C8.toInt(),
    0xFFC9D0DC.toInt(),
    0xFFD6CFC6.toInt(),
    0xFFD4C9D2.toInt(),
    0xFFC8D4D6.toInt(),
    0xFFD8D2C4.toInt(),
    0xFFCDD3C4.toInt(),
    0xFFD5C9C6.toInt(),
)

@Composable
fun CoverThumbnail(
    path: String?,
    modifier: Modifier = Modifier,
) {
    val cachedOnCompose = remember(path) { path?.let { thumbnailCache[it] } }
    var bitmap by remember(path) { mutableStateOf(cachedOnCompose) }
    LaunchedEffect(path) {
        if (path == null) {
            bitmap = null
            return@LaunchedEffect
        }
        val cached = thumbnailCache[path]
        if (cached != null) {
            bitmap = cached
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) { decodeSampled(path) }
        thumbnailCache[path] = decoded
        bitmap = decoded
    }
    val hashedPlaceholder = remember(path) { path?.let { placeholderColorFor(it) } }
    val placeholder = hashedPlaceholder ?: MaterialTheme.colorScheme.surfaceVariant
    val imageAlpha by animateFloatAsState(
        targetValue = if (bitmap != null) 1f else 0f,
        animationSpec = if (cachedOnCompose != null) tween(0) else tween(FADE_IN_MS),
        label = "coverThumbFade",
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(placeholder),
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = imageAlpha },
            )
        }
    }
}

private fun placeholderColorFor(path: String): Color {
    val index = Math.floorMod(path.hashCode(), placeholderTones.size)
    return Color(placeholderTones[index])
}

private fun decodeSampled(path: String): Bitmap? {
    val file = File(path)
    if (!file.isFile) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val sample = sampleSize(bounds.outWidth, bounds.outHeight, DECODE_TARGET_PX)
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, opts)
    } catch (_: Exception) {
        null
    }
}

private fun sampleSize(width: Int, height: Int, target: Int): Int {
    var sample = 1
    var w = width
    var h = height
    while (w / 2 >= target && h / 2 >= target) {
        w /= 2
        h /= 2
        sample *= 2
    }
    return sample.coerceAtLeast(1)
}
