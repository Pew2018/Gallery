package org.fossify.gallery.next.ui.editor

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fossify.gallery.next.editor.BrushMode
import org.fossify.gallery.next.editor.BrushPoint
import org.fossify.gallery.next.editor.BrushStroke
import org.fossify.gallery.next.editor.CropAspect
import org.fossify.gallery.next.editor.EDITOR_HISTORY_LIMIT
import org.fossify.gallery.next.editor.EditorFilter
import org.fossify.gallery.next.editor.NormalizedCrop
import org.fossify.gallery.next.editor.TAG_ORIENTATION
import org.fossify.gallery.next.editor.boundedSize
import org.fossify.gallery.next.editor.cropAspectRatio
import org.fossify.gallery.next.editor.cropForAspect
import org.fossify.gallery.next.editor.cropBitmap
import org.fossify.gallery.next.editor.cropPixelRect
import org.fossify.gallery.next.editor.decodeEditorBitmap
import org.fossify.gallery.next.editor.dropLastStroke
import org.fossify.gallery.next.editor.flipBitmap
import org.fossify.gallery.next.editor.flatten
import org.fossify.gallery.next.editor.readExifAttributeMap
import org.fossify.gallery.next.editor.resizeBitmap
import org.fossify.gallery.next.editor.rotateBitmap

enum class EditorTool {
    Filter,
    Crop,
    Draw,
}

class ImageEditorViewModel : ViewModel() {
    var base by mutableStateOf<Bitmap?>(null)
        private set
    var preview by mutableStateOf<Bitmap?>(null)
        private set
    var strokes by mutableStateOf<List<BrushStroke>>(emptyList())
        private set
    var filter by mutableStateOf(EditorFilter.None)
        private set
    var capturedExif by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var loading by mutableStateOf(false)
        private set
    var loadFailed by mutableStateOf(false)
        private set
    var undoAvailable by mutableStateOf(false)
        private set

    var tool by mutableStateOf(EditorTool.Filter)
    var crop by mutableStateOf(NormalizedCrop.Full)
    var cropAspect by mutableStateOf(CropAspect.Free)
    var brushMode by mutableStateOf(BrushMode.Color)
    var brushWidth by mutableStateOf(24f)
    var brushColor by mutableStateOf(0xFFE53935.toInt())
    var saving by mutableStateOf(false)

    private var loadedPath: String? = null
    private var loadGeneration = 0
    private var released = false
    private val history = ArrayDeque<Bitmap>()
    private var retire: Bitmap? = null

    fun prepare(path: String, startInCrop: Boolean) {
        val sameImage = !released && loadedPath == path && base != null && !base!!.isRecycled
        if (sameImage) return
        val keep = base
        history.toList().forEach { bitmap ->
            if (bitmap !== keep && !bitmap.isRecycled) bitmap.recycle()
        }
        history.clear()
        retire?.let { bitmap ->
            if (bitmap !== keep && !bitmap.isRecycled) bitmap.recycle()
        }
        retire = null
        strokes = emptyList()
        crop = NormalizedCrop.Full
        cropAspect = CropAspect.Free
        tool = if (startInCrop) EditorTool.Crop else EditorTool.Filter
        released = false
        val generation = ++loadGeneration
        loading = true
        loadFailed = false
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val exif = readExifAttributeMap(path)
                val bitmap = decodeEditorBitmap(path, exif[TAG_ORIENTATION])
                exif to bitmap
            }
            if (generation != loadGeneration) {
                loaded.second?.let { if (!it.isRecycled) it.recycle() }
                return@launch
            }
            loading = false
            val bitmap = loaded.second
            if (bitmap == null) {
                loadFailed = true
                return@launch
            }
            val previous = base
            base = bitmap
            preview = bitmap
            capturedExif = loaded.first
            loadedPath = path
            strokes = emptyList()
            filter = EditorFilter.None
            if (previous != null && previous !== bitmap && !previous.isRecycled) previous.recycle()
            touchUndo()
        }
    }

    fun chooseFilter(next: EditorFilter) {
        if (saving || released) return
        filter = next
        refreshPreview()
        touchUndo()
    }

    fun rotateClockwise() {
        commit { rotateBitmap(it, 90) }
    }

    /**
     * Ratio chips are a mode now, not a one-shot action: the rect is rebuilt at
     * the new ratio around its current centre and every later drag keeps it.
     */
    fun chooseCropAspect(next: CropAspect) {
        cropAspect = next
        val current = base ?: return
        crop = cropForAspect(
            crop = crop,
            aspect = cropAspectRatio(next),
            imageWidth = current.width,
            imageHeight = current.height,
        )
    }

    fun flip(horizontal: Boolean) {
        commit { flipBitmap(it, horizontal) }
    }

    fun applyCrop() {
        val current = base ?: return
        val rect = cropPixelRect(current.width, current.height, crop)
        val unchanged = rect.left == 0 && rect.top == 0 &&
            rect.width == current.width && rect.height == current.height &&
            strokes.isEmpty() && filter == EditorFilter.None
        if (unchanged) {
            crop = NormalizedCrop.Full
            cropAspect = CropAspect.Free
            return
        }
        commit { cropBitmap(it, crop) }
    }

    fun applyResize(width: Int, height: Int): Boolean {
        val size = boundedSize(width, height) ?: return false
        val current = base ?: return false
        if (size.first == current.width && size.second == current.height &&
            strokes.isEmpty() && filter == EditorFilter.None
        ) {
            return true
        }
        commit { resizeBitmap(it, size.first, size.second) }
        return true
    }

    fun addStroke(points: List<BrushPoint>) {
        if (saving || released || points.isEmpty()) return
        strokes = strokes + BrushStroke(
            mode = brushMode,
            widthPx = brushWidth,
            colorArgb = brushColor,
            points = points,
        )
        refreshPreview()
        touchUndo()
    }

    fun undo() {
        if (saving || released) return
        if (strokes.isNotEmpty()) {
            strokes = dropLastStroke(strokes)
            refreshPreview()
            touchUndo()
            return
        }
        if (filter != EditorFilter.None) {
            filter = EditorFilter.None
            refreshPreview()
            touchUndo()
            return
        }
        if (history.isEmpty()) return
        val previous = history.removeLast()
        val old = base
        val oldPreview = preview
        base = previous
        preview = previous
        crop = NormalizedCrop.Full
        cropAspect = CropAspect.Free
        recycleUnused(listOfNotNull(old, oldPreview, retire), keep = setOf(previous))
        retire = null
        touchUndo()
    }

    fun copyForSave(): Bitmap? {
        val current = base ?: return null
        val flat = flatten(current, filter, strokes)
        return if (flat === current) current.copy(Bitmap.Config.ARGB_8888, false) else flat
    }

    fun release() {
        if (released && base == null && history.isEmpty()) return
        released = true
        loadGeneration += 1
        val drop = ArrayList<Bitmap>()
        base?.let { drop.add(it) }
        preview?.let { drop.add(it) }
        retire?.let { drop.add(it) }
        drop.addAll(history)
        base = null
        preview = null
        retire = null
        history.clear()
        strokes = emptyList()
        crop = NormalizedCrop.Full
        cropAspect = CropAspect.Free
        loadedPath = null
        recycleUnused(drop, keep = emptySet())
    }

    override fun onCleared() {
        release()
        super.onCleared()
    }

    private fun commit(transform: (Bitmap) -> Bitmap) {
        val current = base ?: return
        if (saving || released) return
        val flat = flatten(current, filter, strokes)
        val snapshot = flat.copy(Bitmap.Config.ARGB_8888, false)
        if (snapshot == null) {
            if (flat !== current) flat.recycle()
            return
        }
        val next = try {
            transform(flat)
        } catch (_: Exception) {
            snapshot.recycle()
            if (flat !== current) flat.recycle()
            return
        } catch (_: OutOfMemoryError) {
            snapshot.recycle()
            if (flat !== current) flat.recycle()
            return
        }
        if (next === flat && flat === current) {
            snapshot.recycle()
            return
        }
        pushHistory(snapshot)
        val oldPreview = preview
        base = next
        preview = next
        strokes = emptyList()
        filter = EditorFilter.None
        // The rect is in the old bitmap's coordinates; a rotate, flip, resize or
        // crop invalidates it. Keep the tool, drop the selection.
        crop = NormalizedCrop.Full
        cropAspect = CropAspect.Free
        recycleUnused(
            listOfNotNull(flat, current, oldPreview, retire).filter { it !== next && it !== snapshot },
            keep = history.toSet() + next,
        )
        retire = null
        touchUndo()
    }

    private fun refreshPreview() {
        val current = base ?: return
        val activeFilter = filter
        val activeStrokes = strokes.toList()
        retire?.let { old ->
            if (old !== current && old !== preview && !history.contains(old) && !old.isRecycled) old.recycle()
        }
        retire = null
        if (activeFilter == EditorFilter.None && activeStrokes.isEmpty()) {
            preview = current
            return
        }
        val rendered = flatten(current, activeFilter, activeStrokes)
        if (released || base !== current) {
            if (rendered !== current && !rendered.isRecycled) rendered.recycle()
            return
        }
        val previous = preview
        preview = rendered
        if (previous != null && previous !== rendered && previous !== current && !history.contains(previous)) {
            retire = previous
        }
    }

    private fun pushHistory(bitmap: Bitmap) {
        history.addLast(bitmap)
        while (history.size > EDITOR_HISTORY_LIMIT) {
            val removed = history.removeFirst()
            if (removed !== base && removed !== preview && !removed.isRecycled) removed.recycle()
        }
    }

    private fun touchUndo() {
        undoAvailable = strokes.isNotEmpty() || filter != EditorFilter.None || history.isNotEmpty()
    }

    private fun recycleUnused(bitmaps: List<Bitmap>, keep: Set<Bitmap>) {
        val seen = HashSet<Bitmap>()
        for (bitmap in bitmaps) {
            if (!seen.add(bitmap)) continue
            if (bitmap in keep || bitmap.isRecycled) continue
            bitmap.recycle()
        }
    }
}
