package org.fossify.gallery.next.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

const val EDITOR_MAX_EDGE = 2048
const val EDITOR_MAX_OUTPUT_EDGE = 8192
const val EDITOR_HISTORY_LIMIT = 3

private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "mov", "3gp")

enum class BrushMode {
    Color,
    Mosaic,
    Blur,
}

data class BrushPoint(val x: Float, val y: Float)

data class BrushStroke(
    val mode: BrushMode,
    val widthPx: Float,
    val colorArgb: Int,
    val points: List<BrushPoint>,
)

/** Edits recorded so a save can replay them on a larger decode than the 2048 preview. */
sealed class EditorOp {
    data class Draw(val strokes: List<BrushStroke>, val spaceWidth: Int, val spaceHeight: Int) : EditorOp()
    data class Rotate(val degrees: Int) : EditorOp()
    data class Flip(val horizontal: Boolean) : EditorOp()
    data class Crop(val crop: NormalizedCrop) : EditorOp()
    data class Resize(val width: Int, val height: Int) : EditorOp()
}

data class NormalizedCrop(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    companion object {
        val Full = NormalizedCrop(0f, 0f, 1f, 1f)
    }
}

data class PixelRect(val left: Int, val top: Int, val width: Int, val height: Int)

data class FittedImage(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
    val displayedWidth: Float,
    val displayedHeight: Float,
)

fun isVideoEditTarget(mime: String?, path: String): Boolean {
    val type = mime?.lowercase()?.substringBefore(';')?.trim().orEmpty()
    if (type.startsWith("video/")) return true
    val name = path.substringAfterLast('/')
    val dot = name.lastIndexOf('.')
    if (dot <= 0 || dot == name.lastIndex) return false
    return name.substring(dot + 1).lowercase() in VIDEO_EXTENSIONS
}

fun overwriteFormatSupported(extension: String): Boolean {
    val ext = extension.lowercase().removePrefix(".")
    return ext == "jpg" || ext == "jpeg" || ext == "png" || ext == "webp"
}

fun editedCopyName(displayName: String): String {
    val name = displayName.substringAfterLast('/')
    val dot = name.lastIndexOf('.')
    return if (dot > 0) {
        name.substring(0, dot) + "_edited" + name.substring(dot)
    } else {
        name + "_edited"
    }
}

fun saveAsFileName(displayName: String): String {
    val edited = editedCopyName(displayName)
    val ext = edited.substringAfterLast('.', "")
    if (overwriteFormatSupported(ext)) return edited
    val base = if (edited.contains('.')) edited.substringBeforeLast('.') else edited
    return "$base.jpg"
}

fun pickerJpegName(displayName: String): String {
    val saved = saveAsFileName(displayName)
    val dot = saved.lastIndexOf('.')
    val base = if (dot > 0) saved.substring(0, dot) else saved
    return "$base.jpg"
}

fun dropLastStroke(strokes: List<BrushStroke>): List<BrushStroke> =
    if (strokes.isEmpty()) emptyList() else strokes.dropLast(1)

/** Crop ratio modes. [Free] lets width and height move independently. */
enum class CropAspect {
    Free,
    Square,
    FourThree,
    SixteenNine,
}

/** Which part of the crop rect a finger grabbed. */
enum class CropHandle {
    TopLeft,
    Top,
    TopRight,
    Right,
    BottomRight,
    Bottom,
    BottomLeft,
    Left,
    Move,
}

/** Target width / height for [aspect], or null when the crop is free. */
fun cropAspectRatio(aspect: CropAspect): Float? = when (aspect) {
    CropAspect.Free -> null
    CropAspect.Square -> 1f
    CropAspect.FourThree -> 4f / 3f
    CropAspect.SixteenNine -> 16f / 9f
}

/**
 * Rebuilds [crop] at [aspect], keeping its centre and, where possible, its size.
 * A full-bleed crop becomes the largest rect of that ratio that fits the image,
 * which is what the ratio chips should produce.
 */
fun cropForAspect(
    crop: NormalizedCrop,
    aspect: Float?,
    imageWidth: Int,
    imageHeight: Int,
): NormalizedCrop {
    if (aspect == null || aspect <= 0f || imageWidth <= 0 || imageHeight <= 0) {
        return clampCrop(crop)
    }
    val w = imageWidth.toFloat()
    val h = imageHeight.toFloat()
    val current = cropPixelRect(imageWidth, imageHeight, crop)
    val maxW = if (w / h > aspect) h * aspect else w
    val maxH = if (w / h > aspect) h else w / aspect
    var cw = current.width.toFloat().coerceAtMost(maxW)
    var ch = cw / aspect
    if (ch > maxH) {
        ch = maxH
        cw = ch * aspect
    }
    val cx = current.left + current.width / 2f
    val cy = current.top + current.height / 2f
    val left = (cx - cw / 2f).coerceIn(0f, w - cw)
    val top = (cy - ch / 2f).coerceIn(0f, h - ch)
    return clampCrop(
        NormalizedCrop(
            left = left / w,
            top = top / h,
            right = (left + cw) / w,
            bottom = (top + ch) / h,
        ),
    )
}

/**
 * Handle under the finger, in view px. [slop] is the half-width of the hit band,
 * so a 24dp slop gives the 48dp target the platform asks for. Corners win over
 * edges, edges win over the move region.
 */
fun cropHandleAt(
    x: Float,
    y: Float,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    slop: Float,
): CropHandle? {
    if (x < left - slop || x > right + slop || y < top - slop || y > bottom + slop) return null
    val nearLeft = abs(x - left) <= slop
    val nearRight = abs(x - right) <= slop
    val nearTop = abs(y - top) <= slop
    val nearBottom = abs(y - bottom) <= slop
    if (nearLeft && nearTop) return CropHandle.TopLeft
    if (nearRight && nearTop) return CropHandle.TopRight
    if (nearLeft && nearBottom) return CropHandle.BottomLeft
    if (nearRight && nearBottom) return CropHandle.BottomRight
    if (nearLeft) return CropHandle.Left
    if (nearRight) return CropHandle.Right
    if (nearTop) return CropHandle.Top
    if (nearBottom) return CropHandle.Bottom
    return CropHandle.Move
}

/**
 * One drag step in image pixels. [dxPx]/[dyPx] are measured from the start of
 * the gesture, so callers should pass the total delta against the crop captured
 * at drag start, not a per-frame delta.
 *
 * Free mode moves the grabbed edge(s). A locked [aspect] keeps the ratio: a
 * corner drag anchors the opposite corner and the dominant axis leads; an edge
 * drag scales the rect around its centre. Everything is clamped to the image and
 * to [minSizePx] on both axes.
 */
fun dragCrop(
    crop: NormalizedCrop,
    handle: CropHandle,
    dxPx: Float,
    dyPx: Float,
    imageWidth: Int,
    imageHeight: Int,
    aspect: Float?,
    minSizePx: Float,
): NormalizedCrop {
    val w = imageWidth.coerceAtLeast(1).toFloat()
    val h = imageHeight.coerceAtLeast(1).toFloat()
    var l = crop.left * w
    var t = crop.top * h
    var r = crop.right * w
    var b = crop.bottom * h
    val minW = minSizePx.coerceIn(1f, w)
    val minH = minSizePx.coerceIn(1f, h)

    if (handle == CropHandle.Move) {
        val shiftX = dxPx.coerceIn(-l, w - r)
        val shiftY = dyPx.coerceIn(-t, h - b)
        l += shiftX
        r += shiftX
        t += shiftY
        b += shiftY
    } else if (aspect == null || aspect <= 0f) {
        if (handle == CropHandle.Left || handle == CropHandle.TopLeft || handle == CropHandle.BottomLeft) {
            l = (l + dxPx).coerceIn(0f, r - minW)
        }
        if (handle == CropHandle.Right || handle == CropHandle.TopRight || handle == CropHandle.BottomRight) {
            r = (r + dxPx).coerceIn(l + minW, w)
        }
        if (handle == CropHandle.Top || handle == CropHandle.TopLeft || handle == CropHandle.TopRight) {
            t = (t + dyPx).coerceIn(0f, b - minH)
        }
        if (handle == CropHandle.Bottom || handle == CropHandle.BottomLeft || handle == CropHandle.BottomRight) {
            b = (b + dyPx).coerceIn(t + minH, h)
        }
    } else {
        val movesLeft = handle == CropHandle.Left ||
            handle == CropHandle.TopLeft ||
            handle == CropHandle.BottomLeft
        val movesRight = handle == CropHandle.Right ||
            handle == CropHandle.TopRight ||
            handle == CropHandle.BottomRight
        val movesTop = handle == CropHandle.Top ||
            handle == CropHandle.TopLeft ||
            handle == CropHandle.TopRight
        val movesBottom = handle == CropHandle.Bottom ||
            handle == CropHandle.BottomLeft ||
            handle == CropHandle.BottomRight
        val corner = (movesLeft || movesRight) && (movesTop || movesBottom)
        if (corner) {
            val anchorX = if (movesLeft) r else l
            val anchorY = if (movesTop) b else t
            val rawW = abs((if (movesLeft) l + dxPx else r + dxPx) - anchorX)
            val rawH = abs((if (movesTop) t + dyPx else b + dyPx) - anchorY)
            var cw: Float
            var ch: Float
            if (abs(dxPx) >= abs(dyPx)) {
                cw = rawW
                ch = cw / aspect
            } else {
                ch = rawH
                cw = ch * aspect
            }
            val maxW = (if (movesLeft) anchorX else w - anchorX).coerceAtLeast(1f)
            val maxH = (if (movesTop) anchorY else h - anchorY).coerceAtLeast(1f)
            cw = cw.coerceIn(minW.coerceAtMost(maxW), maxW)
            ch = cw / aspect
            if (ch > maxH) {
                ch = maxH
                cw = ch * aspect
            }
            if (ch < minH.coerceAtMost(maxH)) {
                ch = minH.coerceAtMost(maxH)
                cw = ch * aspect
            }
            l = if (movesLeft) anchorX - cw else anchorX
            r = l + cw
            t = if (movesTop) anchorY - ch else anchorY
            b = t + ch
        } else {
            val cx = (l + r) / 2f
            val cy = (t + b) / 2f
            var cw: Float
            var ch: Float
            if (movesLeft || movesRight) {
                cw = if (movesLeft) r - (l + dxPx) else (r + dxPx) - l
                cw = cw.coerceIn(minW.coerceAtMost(w), w)
                ch = cw / aspect
                if (ch > h) {
                    ch = h
                    cw = ch * aspect
                }
            } else {
                ch = if (movesTop) b - (t + dyPx) else (b + dyPx) - t
                ch = ch.coerceIn(minH.coerceAtMost(h), h)
                cw = ch * aspect
                if (cw > w) {
                    cw = w
                    ch = cw / aspect
                }
            }
            l = (cx - cw / 2f).coerceIn(0f, w - cw)
            r = l + cw
            t = (cy - ch / 2f).coerceIn(0f, h - ch)
            b = t + ch
        }
    }
    return clampCrop(NormalizedCrop(l / w, t / h, r / w, b / h))
}

fun clampCrop(crop: NormalizedCrop, minSpan: Float = 0.02f): NormalizedCrop {
    val span = minSpan.coerceIn(0.01f, 0.5f)
    var left = crop.left.coerceIn(0f, 1f)
    var top = crop.top.coerceIn(0f, 1f)
    var right = crop.right.coerceIn(0f, 1f)
    var bottom = crop.bottom.coerceIn(0f, 1f)
    if (right < left) {
        val swap = left
        left = right
        right = swap
    }
    if (bottom < top) {
        val swap = top
        top = bottom
        bottom = swap
    }
    if (right - left < span) {
        right = (left + span).coerceAtMost(1f)
        left = (right - span).coerceAtLeast(0f)
    }
    if (bottom - top < span) {
        bottom = (top + span).coerceAtMost(1f)
        top = (bottom - span).coerceAtLeast(0f)
    }
    return NormalizedCrop(left, top, right, bottom)
}

fun cropPixelRect(imageWidth: Int, imageHeight: Int, crop: NormalizedCrop): PixelRect {
    val safeW = imageWidth.coerceAtLeast(1)
    val safeH = imageHeight.coerceAtLeast(1)
    val c = clampCrop(crop)
    val left = (c.left * safeW).roundToInt().coerceIn(0, safeW - 1)
    val top = (c.top * safeH).roundToInt().coerceIn(0, safeH - 1)
    val right = (c.right * safeW).roundToInt().coerceIn(left + 1, safeW)
    val bottom = (c.bottom * safeH).roundToInt().coerceIn(top + 1, safeH)
    return PixelRect(left, top, right - left, bottom - top)
}

fun centeredCropForAspect(
    imageWidth: Int,
    imageHeight: Int,
    aspectWidth: Float,
    aspectHeight: Float,
): NormalizedCrop {
    if (imageWidth <= 0 || imageHeight <= 0 || aspectWidth <= 0f || aspectHeight <= 0f) {
        return NormalizedCrop.Full
    }
    val target = aspectWidth / aspectHeight
    val image = imageWidth.toFloat() / imageHeight.toFloat()
    return if (image > target) {
        val cropW = target / image
        val left = ((1f - cropW) / 2f).coerceIn(0f, 1f)
        NormalizedCrop(left, 0f, (left + cropW).coerceAtMost(1f), 1f)
    } else {
        val cropH = image / target
        val top = ((1f - cropH) / 2f).coerceIn(0f, 1f)
        NormalizedCrop(0f, top, 1f, (top + cropH).coerceAtMost(1f))
    }
}

fun sizeAfterRotation(width: Int, height: Int, degreesClockwise: Int): Pair<Int, Int> {
    val degrees = ((degreesClockwise % 360) + 360) % 360
    return if (degrees == 90 || degrees == 270) height to width else width to height
}

fun fittedSize(width: Int, height: Int, maxWidth: Int, maxHeight: Int): Pair<Int, Int> {
    if (width <= 0 || height <= 0 || maxWidth <= 0 || maxHeight <= 0) return 1 to 1
    if (width <= maxWidth && height <= maxHeight) return width to height
    val scale = min(maxWidth.toFloat() / width, maxHeight.toFloat() / height)
    val w = (width * scale).roundToInt().coerceAtLeast(1)
    val h = (height * scale).roundToInt().coerceAtLeast(1)
    return w to h
}

fun boundedSize(width: Int, height: Int): Pair<Int, Int>? {
    if (width <= 0 || height <= 0) return null
    if (width > EDITOR_MAX_OUTPUT_EDGE || height > EDITOR_MAX_OUTPUT_EDGE) return null
    return width to height
}

fun sampleSizeFor(width: Int, height: Int, maxEdge: Int): Int {
    if (width <= 0 || height <= 0 || maxEdge <= 0) return 1
    var sample = 1
    while (width / sample > maxEdge || height / sample > maxEdge) {
        val next = sample shl 1
        if (next <= sample) break
        sample = next
    }
    return sample
}

fun mosaicBlockSize(strokeWidthPx: Float): Int = strokeWidthPx.toInt().coerceIn(8, 48)

/** Color strokes preview the brush color. Mosaic and blur preview the effect itself. */
fun brushDraftUsesColor(mode: BrushMode): Boolean = mode == BrushMode.Color

/**
 * Pixelated or blurred copy of [source] used as the stroke shader.
 * The caller owns the bitmap. Color mode has no coverage bitmap.
 */
fun brushCoverageBitmap(source: Bitmap, mode: BrushMode, widthPx: Float): Bitmap? {
    if (brushDraftUsesColor(mode) || source.isRecycled || source.width <= 0 || source.height <= 0) {
        return null
    }
    return try {
        when (mode) {
            BrushMode.Color -> null
            BrushMode.Mosaic -> pixelate(source, mosaicBlockSize(widthPx))
            BrushMode.Blur -> blurForBrush(source, widthPx)
        }
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }
}

fun fitImage(viewWidth: Float, viewHeight: Float, imageWidth: Int, imageHeight: Int): FittedImage {
    if (viewWidth <= 0f || viewHeight <= 0f || imageWidth <= 0 || imageHeight <= 0) {
        return FittedImage(1f, 0f, 0f, 0f, 0f)
    }
    val scale = min(viewWidth / imageWidth, viewHeight / imageHeight)
    val displayedWidth = imageWidth * scale
    val displayedHeight = imageHeight * scale
    return FittedImage(
        scale = scale,
        offsetX = (viewWidth - displayedWidth) / 2f,
        offsetY = (viewHeight - displayedHeight) / 2f,
        displayedWidth = displayedWidth,
        displayedHeight = displayedHeight,
    )
}

fun viewToImage(
    viewX: Float,
    viewY: Float,
    fitted: FittedImage,
    imageWidth: Int,
    imageHeight: Int,
): BrushPoint? {
    if (fitted.scale <= 0f || imageWidth <= 0 || imageHeight <= 0) return null
    val x = (viewX - fitted.offsetX) / fitted.scale
    val y = (viewY - fitted.offsetY) / fitted.scale
    if (x < 0f || y < 0f || x > imageWidth.toFloat() || y > imageHeight.toFloat()) return null
    return BrushPoint(x, y)
}

fun imageToView(point: BrushPoint, fitted: FittedImage): Pair<Float, Float> =
    fitted.offsetX + point.x * fitted.scale to fitted.offsetY + point.y * fitted.scale

fun flippedNormalizedPoint(x: Float, y: Float, horizontal: Boolean): Pair<Float, Float> =
    if (horizontal) (1f - x) to y else x to (1f - y)

fun flatten(base: Bitmap, strokes: List<BrushStroke>): Bitmap =
    renderStrokes(base, strokes)

fun rotateBitmap(source: Bitmap, degreesClockwise: Int): Bitmap {
    val degrees = ((degreesClockwise % 360) + 360) % 360
    if (degrees == 0) return source
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

fun flipBitmap(source: Bitmap, horizontal: Boolean): Bitmap {
    val matrix = Matrix().apply {
        if (horizontal) postScale(-1f, 1f) else postScale(1f, -1f)
    }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

fun cropBitmap(source: Bitmap, crop: NormalizedCrop): Bitmap {
    val rect = cropPixelRect(source.width, source.height, crop)
    if (rect.left == 0 && rect.top == 0 && rect.width == source.width && rect.height == source.height) {
        return source
    }
    val subset = Bitmap.createBitmap(source, rect.left, rect.top, rect.width, rect.height)
    if (subset === source) return source
    val copy = subset.copy(Bitmap.Config.ARGB_8888, true)
    if (copy != null && copy !== subset) {
        subset.recycle()
        return copy
    }
    // A subset may share the source pixel buffer. The caller recycles the source
    // right after this returns, so hand back an independent bitmap instead of a
    // view that would die with it.
    val independent = Bitmap.createBitmap(subset.width, subset.height, Bitmap.Config.ARGB_8888)
    Canvas(independent).drawBitmap(subset, 0f, 0f, null)
    if (subset !== source) subset.recycle()
    return independent
}

fun resizeBitmap(source: Bitmap, width: Int, height: Int): Bitmap {
    val w = width.coerceIn(1, EDITOR_MAX_OUTPUT_EDGE)
    val h = height.coerceIn(1, EDITOR_MAX_OUTPUT_EDGE)
    if (w == source.width && h == source.height) return source
    return Bitmap.createScaledBitmap(source, w, h, true)
}

fun renderStrokes(source: Bitmap, strokes: List<BrushStroke>): Bitmap {
    if (strokes.isEmpty()) return source
    var current = source
    for (stroke in strokes) {
        if (stroke.points.isEmpty()) continue
        val next = appendStroke(current, stroke)
        if (current !== source && current !== next && !current.isRecycled) current.recycle()
        current = next
    }
    return current
}

/** One stroke on a copy of [flat]. Mosaic and blur sample [flat] before the stroke is drawn. */
fun appendStroke(flat: Bitmap, stroke: BrushStroke): Bitmap {
    if (stroke.points.isEmpty() || flat.isRecycled || flat.width <= 0 || flat.height <= 0) return flat
    val result = flat.copy(Bitmap.Config.ARGB_8888, true) ?: return flat
    val canvas = Canvas(result)
    when (stroke.mode) {
        BrushMode.Color -> canvas.drawPath(pathOf(stroke), colorPaint(stroke))
        BrushMode.Mosaic -> drawShaderStroke(canvas, stroke, pixelate(result, mosaicBlockSize(stroke.widthPx)))
        BrushMode.Blur -> drawShaderStroke(canvas, stroke, blurForBrush(result, stroke.widthPx))
    }
    return result
}

fun decodeEditorBitmap(path: String, orientation: String?, maxEdge: Int = EDITOR_MAX_EDGE): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxEdge)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(path, opts) ?: return null
        val oriented = applyOrientation(decoded, orientation)
        if (oriented !== decoded && !decoded.isRecycled) decoded.recycle()
        oriented
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }
}

fun applyOrientation(bitmap: Bitmap, orientation: String?): Bitmap {
    val degrees = orientationDegrees(orientation)
    val mirror = orientationMirrored(orientation)
    if (degrees == 0 && !mirror) return bitmap
    val matrix = Matrix()
    if (mirror) matrix.postScale(-1f, 1f)
    if (degrees != 0) matrix.postRotate(degrees.toFloat())
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

private fun pathOf(stroke: BrushStroke): Path {
    val path = Path()
    val points = stroke.points
    path.moveTo(points[0].x, points[0].y)
    if (points.size == 1) {
        path.lineTo(points[0].x + 0.01f, points[0].y)
    } else {
        for (index in 1 until points.size) {
            path.lineTo(points[index].x, points[index].y)
        }
    }
    return path
}

private fun colorPaint(stroke: BrushStroke): Paint {
    return Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = stroke.widthPx.coerceAtLeast(1f)
        color = stroke.colorArgb
    }
}

private fun drawShaderStroke(canvas: Canvas, stroke: BrushStroke, shaderBitmap: Bitmap) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = stroke.widthPx.coerceAtLeast(1f)
        shader = BitmapShader(shaderBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }
    canvas.drawPath(pathOf(stroke), paint)
    if (!shaderBitmap.isRecycled) shaderBitmap.recycle()
}

private fun pixelate(source: Bitmap, block: Int): Bitmap {
    val step = block.coerceAtLeast(1)
    val smallW = (source.width / step).coerceAtLeast(1)
    val smallH = (source.height / step).coerceAtLeast(1)
    val small = Bitmap.createScaledBitmap(source, smallW, smallH, false)
    val big = Bitmap.createScaledBitmap(small, source.width, source.height, false)
    if (small !== big && !small.isRecycled) small.recycle()
    return big
}

private fun blurForBrush(source: Bitmap, strokeWidth: Float): Bitmap {
    val divisor = 4
    val w = (source.width / divisor).coerceAtLeast(1)
    val h = (source.height / divisor).coerceAtLeast(1)
    val small = Bitmap.createScaledBitmap(source, w, h, true)
    val radius = (strokeWidth / divisor).toInt().coerceIn(1, 8)
    val blurred = boxBlur(small, radius)
    if (blurred !== small && !small.isRecycled) small.recycle()
    val full = Bitmap.createScaledBitmap(blurred, source.width, source.height, true)
    if (!blurred.isRecycled) blurred.recycle()
    return full
}

private fun boxBlur(source: Bitmap, radius: Int): Bitmap {
    val r = radius.coerceIn(1, 16)
    val w = source.width
    val h = source.height
    if (w <= 1 || h <= 1) return source
    val src = IntArray(w * h)
    source.getPixels(src, 0, w, 0, 0, w, h)
    val horizontal = IntArray(src.size)
    blurHorizontal(src, horizontal, w, h, r)
    val vertical = IntArray(src.size)
    blurVertical(horizontal, vertical, w, h, r)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(vertical, 0, w, 0, 0, w, h)
    return out
}

private fun blurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
    val span = radius * 2 + 1
    for (y in 0 until h) {
        val row = y * w
        var a = 0
        var r = 0
        var g = 0
        var b = 0
        for (i in -radius..radius) {
            val color = src[row + i.coerceIn(0, w - 1)]
            a += color ushr 24
            r += (color shr 16) and 0xff
            g += (color shr 8) and 0xff
            b += color and 0xff
        }
        for (x in 0 until w) {
            dst[row + x] = packAverage(a, r, g, b, span)
            val remove = src[row + (x - radius).coerceIn(0, w - 1)]
            val add = src[row + (x + radius + 1).coerceIn(0, w - 1)]
            a += (add ushr 24) - (remove ushr 24)
            r += ((add shr 16) and 0xff) - ((remove shr 16) and 0xff)
            g += ((add shr 8) and 0xff) - ((remove shr 8) and 0xff)
            b += (add and 0xff) - (remove and 0xff)
        }
    }
}

private fun blurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
    val span = radius * 2 + 1
    for (x in 0 until w) {
        var a = 0
        var r = 0
        var g = 0
        var b = 0
        for (i in -radius..radius) {
            val color = src[x + i.coerceIn(0, h - 1) * w]
            a += color ushr 24
            r += (color shr 16) and 0xff
            g += (color shr 8) and 0xff
            b += color and 0xff
        }
        for (y in 0 until h) {
            dst[x + y * w] = packAverage(a, r, g, b, span)
            val remove = src[x + (y - radius).coerceIn(0, h - 1) * w]
            val add = src[x + (y + radius + 1).coerceIn(0, h - 1) * w]
            a += (add ushr 24) - (remove ushr 24)
            r += ((add shr 16) and 0xff) - ((remove shr 16) and 0xff)
            g += ((add shr 8) and 0xff) - ((remove shr 8) and 0xff)
            b += (add and 0xff) - (remove and 0xff)
        }
    }
}

fun editorSaveEdge(orientedWidth: Int, orientedHeight: Int): Int {
    val longEdge = max(orientedWidth, orientedHeight)
    if (longEdge <= 0) return EDITOR_MAX_EDGE
    return longEdge.coerceAtMost(EDITOR_MAX_OUTPUT_EDGE)
}

fun orientedFileSize(path: String, orientation: String?): Pair<Int, Int>? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    return sizeAfterRotation(bounds.outWidth, bounds.outHeight, orientationDegrees(orientation))
}

/**
 * An empty plan has nothing to write. A failed replay must not fall back to the preview bitmap.
 */
fun acceptReplayForSave(hasPlan: Boolean, replayProduced: Boolean): Boolean =
    hasPlan && replayProduced

fun pendingSaveOps(
    strokes: List<BrushStroke>,
    crop: NormalizedCrop,
    spaceWidth: Int,
    spaceHeight: Int,
): List<EditorOp> {
    val ops = ArrayList<EditorOp>(2)
    if (strokes.isNotEmpty() && spaceWidth > 0 && spaceHeight > 0) {
        ops += EditorOp.Draw(strokes, spaceWidth, spaceHeight)
    }
    if (crop != NormalizedCrop.Full) ops += EditorOp.Crop(crop)
    return ops
}

fun scaleStroke(stroke: BrushStroke, fromW: Int, fromH: Int, toW: Int, toH: Int): BrushStroke {
    if (fromW <= 0 || fromH <= 0 || (fromW == toW && fromH == toH)) return stroke
    val sx = toW.toFloat() / fromW
    val sy = toH.toFloat() / fromH
    val widthScale = max(sx, sy)
    return stroke.copy(
        widthPx = stroke.widthPx * widthScale,
        points = stroke.points.map { BrushPoint(it.x * sx, it.y * sy) },
    )
}

/** Pixel size of replaying [ops] onto a file of [sourceWidth] x [sourceHeight]. */
fun editorReplaySize(sourceWidth: Int, sourceHeight: Int, ops: List<EditorOp>): Pair<Int, Int> {
    if (sourceWidth <= 0 || sourceHeight <= 0) return 0 to 0
    val edge = editorSaveEdge(sourceWidth, sourceHeight)
    val sample = sampleSizeFor(sourceWidth, sourceHeight, edge)
    var width = (sourceWidth / sample).coerceAtLeast(1)
    var height = (sourceHeight / sample).coerceAtLeast(1)
    for (op in ops) {
        when (op) {
            is EditorOp.Rotate -> {
                val next = sizeAfterRotation(width, height, op.degrees)
                width = next.first
                height = next.second
            }
            is EditorOp.Crop -> {
                val rect = cropPixelRect(width, height, op.crop)
                width = rect.width
                height = rect.height
            }
            is EditorOp.Resize -> {
                width = op.width
                height = op.height
            }
            is EditorOp.Draw, is EditorOp.Flip -> Unit
        }
    }
    return width to height
}

fun replayEditorOps(path: String, orientation: String?, maxEdge: Int, ops: List<EditorOp>): Bitmap? {
    var bitmap = decodeEditorBitmap(path, orientation, maxEdge) ?: return null
    for (op in ops) {
        val next = try {
            when (op) {
                is EditorOp.Draw -> {
                    val scaled = op.strokes.map { scaleStroke(it, op.spaceWidth, op.spaceHeight, bitmap.width, bitmap.height) }
                    renderStrokes(bitmap, scaled)
                }
                is EditorOp.Rotate -> rotateBitmap(bitmap, op.degrees)
                is EditorOp.Flip -> flipBitmap(bitmap, op.horizontal)
                is EditorOp.Crop -> cropBitmap(bitmap, op.crop)
                is EditorOp.Resize -> resizeBitmap(bitmap, op.width, op.height)
            }
        } catch (_: OutOfMemoryError) {
            if (!bitmap.isRecycled) bitmap.recycle()
            return null
        }
        if (next !== bitmap && !bitmap.isRecycled) bitmap.recycle()
        bitmap = next
    }
    return bitmap
}

private fun packAverage(a: Int, r: Int, g: Int, b: Int, span: Int): Int {
    val aa = (a / span).coerceIn(0, 255)
    val rr = (r / span).coerceIn(0, 255)
    val gg = (g / span).coerceIn(0, 255)
    val bb = (b / span).coerceIn(0, 255)
    return (aa shl 24) or (rr shl 16) or (gg shl 8) or bb
}
