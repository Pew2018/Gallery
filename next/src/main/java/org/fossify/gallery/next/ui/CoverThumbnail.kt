package org.fossify.gallery.next.ui

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import com.awxkee.jxlcoder.JxlCoder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.fossify.gallery.next.viewer.viewerSampleSize
import org.fossify.gallery.next.editor.applyOrientation
import org.fossify.gallery.next.editor.orientationDegrees
import org.fossify.gallery.next.viewer.CropWindow
import org.fossify.gallery.next.viewer.pixelsAfterExifQuarterTurns
import org.fossify.gallery.next.viewer.THUMB_CORNER_DP

private const val DECODE_TARGET_PX = 256
private const val CACHE_KB = 24 * 1024

/**
 * Viewer decodes are far larger than covers, so they get their own budget:
 * a quarter of the heap, clamped so a small device still keeps two pages and
 * a tablet does not hold the whole album.
 */
private const val VIEWER_CACHE_FRACTION = 4
private const val VIEWER_CACHE_MIN_KB = 16 * 1024
private const val VIEWER_CACHE_MAX_KB = 128 * 1024

/** Decoders at once. A fling must not start ten 12 MB decodes in parallel. */
private const val VIEWER_DECODE_PARALLELISM = 2

private val videoExtensions = setOf(
    "mp4", "mkv", "webm", "3gp", "mov", "avi", "m4v", "ts", "mpeg", "mpg",
)

private val thumbnailCache = object : LruCache<String, Bitmap>(CACHE_KB) {
    override fun sizeOf(key: String, value: Bitmap): Int {
        return (value.byteCount / 1024).coerceAtLeast(1)
    }
}

private val viewerDecodeGate = PriorityGate(VIEWER_DECODE_PARALLELISM)
private val coverDecodeGate = Semaphore(3)

/**
 * While a viewer covers the grid, cells that scroll into view behind it only need
 * their geometry (for the close flight landing), not their cover bitmaps. The
 * cell the close is landing on is exempt so its cover is ready when the flight
 * finishes on it.
 */
internal data class CoverDecodePolicy(
    val defer: Boolean = false,
    val allowId: String? = null,
)

internal val LocalCoverDecodePolicy = staticCompositionLocalOf { CoverDecodePolicy() }

internal fun shouldDeferCoverDecode(policy: CoverDecodePolicy, path: String?): Boolean =
    policy.defer && path != policy.allowId

internal fun coverCacheKey(path: String, modifiedAt: Long): String =
    if (modifiedAt > 0L) "$modifiedAt|$path" else path

/**
 * Viewer bitmaps, keyed by path + decode target. The page itself keeps a strong
 * reference while it is composed; this cache is what makes a back-swipe and the
 * neighbour prefetch share one decode instead of decoding the same file twice.
 */
private val viewerBitmapCache = object : LruCache<String, Bitmap>(viewerCacheKb()) {
    override fun sizeOf(key: String, value: Bitmap): Int {
        return (value.byteCount / 1024).coerceAtLeast(1)
    }
}

private fun viewerCacheKb(): Int {
    val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
    return (maxKb / VIEWER_CACHE_FRACTION).coerceIn(VIEWER_CACHE_MIN_KB, VIEWER_CACHE_MAX_KB)
}

private fun viewerCacheKey(path: String, target: Int): String = "$target|$path"

/**
 * Decoded viewer bitmap at [target] long edge.
 *
 * [cache] is false for the zoom-time high-resolution decode: it is both rare and
 * large enough to evict every base page if it were kept.
 */
/** The bitmap the viewer is already showing, if this target is still in the cache. */
internal fun peekViewerBitmap(path: String, target: Int): Bitmap? {
    val cached = viewerBitmapCache.get(viewerCacheKey(path, target)) ?: return null
    return cached.takeUnless { it.isRecycled }
}

internal suspend fun loadViewerBitmap(
    path: String,
    target: Int,
    cache: Boolean = true,
    /**
     * True for the page on screen, false for the neighbour pre-decodes. Urgent work
     * goes ahead of queued neighbours, so a swipe never waits behind pages that have
     * already been passed.
     */
    urgent: Boolean = true,
): Bitmap? {
    val key = viewerCacheKey(path, target)
    if (cache) viewerBitmapCache.get(key)?.let { return it }
    val decoded = viewerDecodeGate.withPermit(urgent) {
        // A cancelled waiter (the page left the viewport while queued) must not
        // start a decode just to throw the result away.
        currentCoroutineContext().ensureActive()
        withContext(Dispatchers.IO) {
            runCatching { decodeViewerBitmap(path, target) }.getOrNull()
        }
    } ?: return null
    // Cancelled while the blocking decode was running: drop the result instead of
    // caching a page nobody is waiting for.
    currentCoroutineContext().ensureActive()
    if (cache) viewerBitmapCache.put(key, decoded)
    return decoded
}

/**
 * Moves a finished decode onto the GPU.
 *
 * The copy happens before the bitmap is published to composition, so the zoom
 * frame that first draws it does not upload an ARGB buffer. Below API 28 the
 * software bitmap is kept: hardware copies are unreliable there.
 */
internal fun promoteViewerBitmap(bitmap: Bitmap): Bitmap {
    if (Build.VERSION.SDK_INT < 28) return bitmap
    if (bitmap.isRecycled || bitmap.config == Bitmap.Config.HARDWARE) return bitmap
    val hardware = runCatching { bitmap.copy(Bitmap.Config.HARDWARE, false) }.getOrNull()
        ?: return bitmap
    if (hardware !== bitmap && !bitmap.isRecycled) bitmap.recycle()
    return hardware
}

/** Drops every decoded viewer bitmap. Used by the settings "clear thumbnails" action. */
internal fun clearViewerBitmapCache() {
    viewerBitmapCache.evictAll()
}

/** Drops grid and album covers. The viewer cache is separate. */
internal fun clearCoverThumbnailCache() {
    thumbnailCache.evictAll()
}

/** Drops viewer decodes of one file so an in-place edit is not shown from the old bitmap. */
internal fun evictViewerBitmaps(path: String) {
    val suffix = "|$path"
    val keys = viewerBitmapCache.snapshot().keys.filter { it.endsWith(suffix) }
    keys.forEach { viewerBitmapCache.remove(it) }
}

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
    mediaStoreId: Long? = null,
    video: Boolean = false,
    modifiedAt: Long = 0L,
    contentScale: ContentScale = ContentScale.Crop,
    /**
     * Source window, in 0..1 of the decoded bitmap, stretched to fill the box. Takes
     * precedence over [contentScale]: a flying thumbnail draws exactly the crop the grid
     * was showing, and the window is the only thing that changes as the box grows (D065).
     */
    crop: CropWindow? = null,
    /**
     * Draw-phase crop. Used by the viewer flight so the window can change every
     * frame without recomposing the page. Takes precedence over [crop].
     */
    cropSource: (() -> CropWindow)? = null,
    cornerRadius: Dp = THUMB_CORNER_DP.dp,
    drawPlaceholder: Boolean = true,
    /**
     * Overrides the hashed photo placeholder. Video uses black so a seek never
     * flashes a bright rectangle on a dark screen.
     */
    placeholderColor: Color? = null,
) {
    val context = LocalContext.current
    val cacheKey = path?.let { coverCacheKey(it, modifiedAt) }
    val cachedOnCompose = remember(cacheKey) { cacheKey?.let { thumbnailCache.get(it) } }
    var bitmap by remember(cacheKey) { mutableStateOf(cachedOnCompose) }
    val deferDecode = shouldDeferCoverDecode(LocalCoverDecodePolicy.current, path)
    LaunchedEffect(cacheKey, mediaStoreId, video, deferDecode) {
        if (path == null || cacheKey == null) {
            bitmap = null
            return@LaunchedEffect
        }
        val cached = thumbnailCache.get(cacheKey)
        if (cached != null) {
            bitmap = cached
            return@LaunchedEffect
        }
        // Behind an open viewer a fresh cell only needs its bounds; decoding its
        // cover here would compete with the pager's own image decodes and is not
        // visible until the viewer closes.
        if (deferDecode) return@LaunchedEffect
        val decoded = coverDecodeGate.withPermit {
            withContext(Dispatchers.IO) {
                decodeCover(context.contentResolver, path, mediaStoreId, video, context.filesDir)
            }
        }
        if (decoded != null) {
            withContext(NonCancellable) { thumbnailCache.put(cacheKey, decoded) }
            bitmap = decoded
        }
    }
    val hashedPlaceholder = remember(path) { path?.let { imagePlaceholderColor(it) } }
    val placeholder = placeholderColor ?: hashedPlaceholder ?: MaterialTheme.colorScheme.surfaceVariant
    val bmp = bitmap
    // In flight this layer must never paint a matte. A missing bitmap used to fall back
    // to the placeholder colour, which is the window surface in a light theme: a white
    // square that grew with the animation. Drawing nothing lets the cell underneath show
    // through instead (D068).
    val paintPlaceholder = shouldPaintPlaceholder(
        hasBitmap = bmp != null,
        drawPlaceholder = drawPlaceholder,
        inFlight = crop != null || cropSource != null,
    )
    Box(
        modifier = modifier
            .then(
                if (cornerRadius > 0.dp) {
                    Modifier.clip(RoundedCornerShape(cornerRadius))
                } else {
                    Modifier
                },
            )
            .background(if (paintPlaceholder) placeholder else Color.Transparent),
    ) {
        val image = remember(bmp) { bmp?.asImageBitmap() }
        if (image != null) {
            if (crop != null || cropSource != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val window = cropSource?.invoke() ?: crop
                    if (window != null) drawImageCropped(image, window)
                }
            } else {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/**
 * Whether a thumbnail should fill its box with a placeholder colour.
 *
 * True for a grid cell that has not decoded yet, false for anything in flight: a flight
 * is drawn over the cell that is still on screen, so painting a matte there turns a
 * one-frame delay into a visible flash of the window colour (D068).
 */
internal fun shouldPaintPlaceholder(
    hasBitmap: Boolean,
    drawPlaceholder: Boolean,
    inFlight: Boolean,
): Boolean {
    if (inFlight) return false
    return !hasBitmap || drawPlaceholder
}

/**
 * Draws [crop] of [image] stretched over the whole drawing area.
 *
 * This is the one rasteriser for "show this window of this photo": the viewer's flight
 * and the page under it both go through it, so their pixels agree frame for frame. For a
 * window that matches the box aspect it is identical to `ContentScale.Crop`.
 */
internal fun DrawScope.drawImageCropped(
    image: ImageBitmap,
    crop: CropWindow,
    alpha: Float = 1f,
) {
    if (image.width <= 0 || image.height <= 0) return
    if (size.width <= 1f || size.height <= 1f) return
    val srcW = (image.width * crop.width).roundToInt().coerceIn(1, image.width)
    val srcH = (image.height * crop.height).roundToInt().coerceIn(1, image.height)
    val srcX = (image.width * crop.left).roundToInt().coerceIn(0, image.width - srcW)
    val srcY = (image.height * crop.top).roundToInt().coerceIn(0, image.height - srcH)
    drawImage(
        image = image,
        srcOffset = IntOffset(srcX, srcY),
        srcSize = IntSize(srcW, srcH),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(
            size.width.roundToInt().coerceAtLeast(1),
            size.height.roundToInt().coerceAtLeast(1),
        ),
        alpha = alpha,
    )
}

internal fun decodeViewerBitmap(path: String, maxPx: Int): Bitmap? {
    val target = maxPx.coerceIn(DECODE_TARGET_PX, 4096)
    if (isJpegXlPath(path)) return decodeJpegXl(path, target)
    return decodeSampled(path, target, ::viewerSampleSize)
}

private fun isJpegXlPath(path: String): Boolean =
    path.substringAfterLast('.', "").equals("jxl", ignoreCase = true)

private fun decodeJpegXl(path: String, maxPx: Int): Bitmap? {
    val file = File(path)
    if (!file.isFile) return null
    return try {
        val bytes = file.readBytes()
        val size = JxlCoder.getSize(bytes) ?: return null
        val sample = viewerSampleSize(size.width, size.height, maxPx)
        val width = (size.width / sample).coerceAtLeast(1)
        val height = (size.height / sample).coerceAtLeast(1)
        if (sample <= 1) JxlCoder.decode(bytes) else JxlCoder.decodeSampled(bytes, width, height)
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }
}

internal fun readOrientedVideoSize(path: String): Pair<Int, Int>? {
    val file = File(path)
    if (!file.isFile) return null
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toIntOrNull() ?: return null
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toIntOrNull() ?: return null
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            ?.toIntOrNull() ?: 0
        pixelsAfterExifQuarterTurns(width, height, rotation / 90)
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

internal fun readOrientedImageSize(path: String): Pair<Int, Int>? {
    val file = File(path)
    if (!file.isFile) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val degrees = orientationDegrees(readExifOrientation(path))
        pixelsAfterExifQuarterTurns(bounds.outWidth, bounds.outHeight, degrees / 90)
    } catch (_: Exception) {
        null
    }
}

/** One prefetch per key at a time; the viewer hero warm-up and the neighbour loop may ask for the same cover. */
private val coverPrefetchInFlight = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

internal suspend fun prefetchCoverThumbnail(
    resolver: ContentResolver,
    path: String,
    mediaStoreId: Long?,
    video: Boolean,
    modifiedAt: Long = 0L,
    filesDir: File? = null,
) {
    val key = coverCacheKey(path, modifiedAt)
    if (thumbnailCache.get(key) != null) return
    val mine = CompletableDeferred<Unit>()
    val existing = coverPrefetchInFlight.putIfAbsent(key, mine)
    if (existing != null) {
        existing.await()
        return
    }
    try {
        val decoded = coverDecodeGate.withPermit {
            withContext(Dispatchers.IO) {
                decodeCover(resolver, path, mediaStoreId, video, filesDir)
            }
        }
        if (decoded != null) withContext(NonCancellable) { thumbnailCache.put(key, decoded) }
    } finally {
        coverPrefetchInFlight.remove(key, mine)
        mine.complete(Unit)
    }
}

/**
 * Whether a cover may come from MediaStore's generated thumbnail. Videos never do:
 * MediaStore chooses its own representative frame, while a video cover must match the
 * first frame the fullscreen player shows before playback starts. Images keep the
 * system thumbnail on API 29+ because it is already oriented and cheap to load.
 */
internal fun coverUsesStoreThumbnail(video: Boolean, sdkInt: Int, mediaStoreId: Long?): Boolean =
    !video && sdkInt >= 29 && mediaStoreId != null

/** Sample time of a video cover: the first frame, before playback starts. */
internal const val VIDEO_FIRST_FRAME_US = 0L

private fun decodeCover(
    resolver: ContentResolver,
    path: String,
    mediaStoreId: Long?,
    video: Boolean,
    filesDir: File?,
): Bitmap? {
    val treatAsVideo = video || isVideoPath(path)
    if (coverUsesStoreThumbnail(treatAsVideo, Build.VERSION.SDK_INT, mediaStoreId)) {
        val uri = Uri.withAppendedPath(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            mediaStoreId.toString(),
        )
        val loaded = loadStoreThumbnail(resolver, uri)
        if (loaded != null) return loaded
    }
    if (isJpegXlPath(path)) return decodeJpegXl(path, DECODE_TARGET_PX)
    if (treatAsVideo) {
        return decodeVideoCover(filesDir, path)
    }
    return decodeSampled(path, DECODE_TARGET_PX) ?: decodeVideoCover(filesDir, path)
}

/**
 * Video cover: memory cache (above) -> disk cache -> first frame decode -> disk write.
 * The cache key follows the file's mtime and length, so a replaced clip misses at once.
 * Only videos use the disk tier; image covers keep their existing system-thumbnail path.
 */
private fun decodeVideoCover(filesDir: File?, path: String): Bitmap? {
    val file = File(path)
    if (!file.isFile) return null
    val dir = filesDir?.let(::videoThumbnailCacheDir)
    val key = if (dir != null) {
        videoThumbCacheKey(path, file.lastModified(), file.length())
    } else {
        null
    }
    if (dir != null && key != null) {
        val bytes = readVideoThumbnailBytes(dir, key)
        if (bytes != null) {
            val cached = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (cached != null) return cached
            // A truncated or unreadable entry is deleted so the next open retries cleanly.
            deleteVideoThumbnail(dir, key)
        }
    }
    val frame = decodeFirstVideoFrame(path) ?: return null
    if (dir != null && key != null && filesDir != null) {
        val encoded = encodeVideoThumbnail(frame)
        if (encoded != null) {
            writeVideoThumbnail(
                dir,
                key,
                encoded,
                videoThumbnailCacheLimitBytesFor(filesDir),
            )
        }
    }
    return frame
}

/** WebP q75 for the same 256px frame (10-40 KB); JPEG q80 is the fallback when WebP fails. */
private fun encodeVideoThumbnail(bitmap: Bitmap): ByteArray? {
    val webp = compressThumbnail(bitmap, webpFormat(), VIDEO_THUMB_QUALITY)
    if (webp != null && webp.size <= VIDEO_THUMB_MAX_ENTRY_BYTES) return webp
    val jpeg = compressThumbnail(bitmap, Bitmap.CompressFormat.JPEG, VIDEO_THUMB_JPEG_QUALITY)
    return jpeg?.takeIf { it.size <= VIDEO_THUMB_MAX_ENTRY_BYTES }
}

private fun webpFormat(): Bitmap.CompressFormat =
    if (Build.VERSION.SDK_INT >= 30) {
        Bitmap.CompressFormat.WEBP_LOSSY
    } else {
        @Suppress("DEPRECATION")
        Bitmap.CompressFormat.WEBP
    }

private fun compressThumbnail(
    bitmap: Bitmap,
    format: Bitmap.CompressFormat,
    quality: Int,
): ByteArray? = try {
    val out = ByteArrayOutputStream()
    if (bitmap.compress(format, quality, out)) out.toByteArray() else null
} catch (_: Exception) {
    null
}

private const val VIDEO_THUMB_QUALITY = 75
private const val VIDEO_THUMB_JPEG_QUALITY = 80

private fun loadStoreThumbnail(resolver: ContentResolver, uri: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT < 29) return null
    return try {
        resolver.loadThumbnail(uri, Size(DECODE_TARGET_PX, DECODE_TARGET_PX), null)
    } catch (_: Exception) {
        null
    }
}

private fun decodeFirstVideoFrame(path: String): Bitmap? {
    val file = File(path)
    if (!file.isFile) return null
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        // Same decoded size as the image cover target: scale to fit DECODE_TARGET_PX
        // square while preserving the clip's aspect ratio.
        if (Build.VERSION.SDK_INT >= 27) {
            retriever.getScaledFrameAtTime(
                VIDEO_FIRST_FRAME_US,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                DECODE_TARGET_PX,
                DECODE_TARGET_PX,
            )
        } else {
            retriever.getFrameAtTime(
                VIDEO_FIRST_FRAME_US,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            )?.let { frame -> scaleDown(frame, DECODE_TARGET_PX) }
        }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private fun decodeSampled(
    path: String,
    target: Int,
    chooseSample: (Int, Int, Int) -> Int = ::sampleSize,
): Bitmap? {
    val file = File(path)
    if (!file.isFile) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = chooseSample(bounds.outWidth, bounds.outHeight, target)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(path, opts) ?: return null
        applyFileOrientation(decoded, path)
    } catch (_: Exception) {
        null
    }
}

private fun readExifOrientation(path: String): String? {
    return try {
        ExifInterface(path).getAttribute(ExifInterface.TAG_ORIENTATION)
    } catch (_: Exception) {
        null
    }
}

/** File decodes are upright pixels. MediaStore thumbnails are already oriented. */
private fun applyFileOrientation(bitmap: Bitmap, path: String): Bitmap {
    val orientation = readExifOrientation(path) ?: return bitmap
    val oriented = applyOrientation(bitmap, orientation)
    if (oriented !== bitmap && !bitmap.isRecycled) bitmap.recycle()
    return oriented
}

private fun scaleDown(frame: Bitmap, target: Int): Bitmap {
    val sample = sampleSize(frame.width, frame.height, target)
    if (sample <= 1) return frame
    val scaled = Bitmap.createScaledBitmap(
        frame,
        (frame.width / sample).coerceAtLeast(1),
        (frame.height / sample).coerceAtLeast(1),
        true,
    )
    if (scaled != frame) frame.recycle()
    return scaled
}

private fun isVideoPath(path: String): Boolean {
    val ext = path.substringAfterLast('.', "").lowercase()
    return ext in videoExtensions
}

/**
 * The stand-in colour for one photo, stable for its path.
 *
 * This is what a cell shows before its bitmap arrives, and what the closing
 * cell keeps showing while that photo flies back, so the slot reads as this
 * picture rather than as an anonymous empty well (D075).
 */
internal fun imagePlaceholderColor(path: String): Color {
    val index = Math.floorMod(path.hashCode(), placeholderTones.size)
    return Color(placeholderTones[index])
}

/**
 * Largest power-of-two sample that keeps the longest edge at or above [target].
 * Sampling on the long edge only: requiring both edges to stay >= target meant a
 * tall screenshot (e.g. 1080x8000) never downsampled and decoded fully in memory.
 */
internal fun sampleSize(width: Int, height: Int, target: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sample = 1
    var longest = maxOf(width, height)
    while (longest / (sample * 2) >= target) {
        sample *= 2
    }
    return sample.coerceAtLeast(1)
}
