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
import org.fossify.gallery.next.editor.EditorOp
import org.fossify.gallery.next.editor.NormalizedCrop
import org.fossify.gallery.next.editor.TAG_ORIENTATION
import org.fossify.gallery.next.editor.appendStroke
import org.fossify.gallery.next.editor.boundedSize
import org.fossify.gallery.next.editor.cropAspectRatio
import org.fossify.gallery.next.editor.cropForAspect
import org.fossify.gallery.next.editor.cropBitmap
import org.fossify.gallery.next.editor.cropPixelRect
import org.fossify.gallery.next.editor.decodeEditorBitmap
import org.fossify.gallery.next.editor.dropLastStroke
import org.fossify.gallery.next.editor.editorReplaySize
import org.fossify.gallery.next.editor.editorSaveEdge
import org.fossify.gallery.next.editor.flipBitmap
import org.fossify.gallery.next.editor.flatten
import org.fossify.gallery.next.editor.orientedFileSize
import org.fossify.gallery.next.editor.pendingSaveOps
import org.fossify.gallery.next.editor.readExifAttributeMap
import org.fossify.gallery.next.editor.replayEditorOps
import org.fossify.gallery.next.editor.resizeBitmap
import org.fossify.gallery.next.editor.rotateBitmap

enum class EditorTool {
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
    var capturedExif by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var loading by mutableStateOf(false)
        private set
    var loadFailed by mutableStateOf(false)
        private set
    var undoAvailable by mutableStateOf(false)
        private set

    var tool by mutableStateOf(EditorTool.Crop)
    var crop by mutableStateOf(NormalizedCrop.Full)
    var cropAspect by mutableStateOf(CropAspect.Free)
    var brushMode by mutableStateOf(BrushMode.Color)
    var brushWidth by mutableStateOf(24f)
    var brushColor by mutableStateOf(0xFFE53935.toInt())
    var saving by mutableStateOf(false)

    private var loadedPath: String? = null
    private var sourceOrientation: String? = null
    private var sourceWidth = 0
    private var sourceHeight = 0
    private var loadGeneration = 0
    private var released = false
    private val history = ArrayDeque<Bitmap>()
    private val historyOps = ArrayDeque<List<EditorOp>>()
    private var saveOps: List<EditorOp> = emptyList()
    private var strokeEpoch = 0
    private var retire: Bitmap? = null

    fun prepare(path: String) {
        val sameImage = !released && loadedPath == path && base != null && !base!!.isRecycled
        if (sameImage) return
        val keep = base
        history.toList().forEach { bitmap ->
            if (bitmap !== keep && !bitmap.isRecycled) bitmap.recycle()
        }
        history.clear()
        historyOps.clear()
        saveOps = emptyList()
        strokeEpoch = 0
        sourceWidth = 0
        sourceHeight = 0
        sourceOrientation = null
        retire?.let { bitmap ->
            if (bitmap !== keep && !bitmap.isRecycled) bitmap.recycle()
        }
        retire = null
        strokes = emptyList()
        crop = NormalizedCrop.Full
        cropAspect = CropAspect.Free
        released = false
        val generation = ++loadGeneration
        loading = true
        loadFailed = false
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val exif = readExifAttributeMap(path)
                val orientation = exif[TAG_ORIENTATION]
                val bitmap = decodeEditorBitmap(path, orientation)
                val oriented = orientedFileSize(path, orientation)
                Triple(exif, bitmap, oriented)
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
            sourceOrientation = loaded.first[TAG_ORIENTATION]
            sourceWidth = loaded.third?.first ?: bitmap.width
            sourceHeight = loaded.third?.second ?: bitmap.height
            strokes = emptyList()
            if (previous != null && previous !== bitmap && !previous.isRecycled) previous.recycle()
            touchUndo()
        }
    }

    fun rotateClockwise() {
        val pending = strokes.toList()
        val spaceW = base?.width ?: 0
        val spaceH = base?.height ?: 0
        if (commit { rotateBitmap(it, 90) }) {
            noteCommit(pending, spaceW, spaceH, EditorOp.Rotate(90))
        }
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
        val pending = strokes.toList()
        val spaceW = base?.width ?: 0
        val spaceH = base?.height ?: 0
        if (commit { flipBitmap(it, horizontal) }) {
            noteCommit(pending, spaceW, spaceH, EditorOp.Flip(horizontal))
        }
    }

    fun applyCrop() {
        val current = base ?: return
        val rect = cropPixelRect(current.width, current.height, crop)
        val unchanged = rect.left == 0 && rect.top == 0 &&
            rect.width == current.width && rect.height == current.height &&
            strokes.isEmpty()
        if (unchanged) {
            crop = NormalizedCrop.Full
            cropAspect = CropAspect.Free
            return
        }
        val pending = strokes.toList()
        val spaceW = current.width
        val spaceH = current.height
        val applied = crop
        if (commit { cropBitmap(it, applied) }) {
            noteCommit(pending, spaceW, spaceH, EditorOp.Crop(applied))
        }
    }

    fun applyResize(width: Int, height: Int): Boolean {
        val size = boundedSize(width, height) ?: return false
        val current = base ?: return false
        if (size.first == current.width && size.second == current.height &&
            strokes.isEmpty()
        ) {
            return true
        }
        val pending = strokes.toList()
        val spaceW = current.width
        val spaceH = current.height
        val applied = commit { resizeBitmap(it, size.first, size.second) }
        if (applied) {
            noteCommit(pending, spaceW, spaceH, EditorOp.Resize(size.first, size.second))
        }
        return applied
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
        if (history.isEmpty()) return
        val previous = history.removeLast()
        saveOps = if (historyOps.isNotEmpty()) historyOps.removeLast() else emptyList()
        strokeEpoch = 0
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

    fun outputLongEdge(): Int {
        val current = base ?: return 0
        val plan = saveOps + pendingSaveOps(strokes, crop, current.width, current.height)
        if (plan.isEmpty()) return maxOf(current.width, current.height)
        val replayed = editorReplaySize(sourceWidth, sourceHeight, plan)
        val edge = maxOf(replayed.first, replayed.second)
        return if (edge > 0) edge else maxOf(current.width, current.height)
    }

    fun copyForSave(): Bitmap? {
        val current = base ?: return null
        val plan = saveOps + pendingSaveOps(strokes, crop, current.width, current.height)
        if (plan.isEmpty()) {
            val flat = flatten(current, strokes)
            return if (flat === current) current.copy(Bitmap.Config.ARGB_8888, false) else flat
        }
        val path = loadedPath
        if (path != null) {
            val edge = editorSaveEdge(sourceWidth, sourceHeight)
            val replayed = runCatching {
                replayEditorOps(path, sourceOrientation, edge, plan)
            }.getOrNull()
            if (replayed != null) return replayed
        }
        val flat = flatten(current, strokes)
        val cropped = if (crop == NormalizedCrop.Full) flat else cropBitmap(flat, crop)
        return if (cropped === current) current.copy(Bitmap.Config.ARGB_8888, false) else cropped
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
        historyOps.clear()
        saveOps = emptyList()
        strokeEpoch = 0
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

    private fun commit(transform: (Bitmap) -> Bitmap): Boolean {
        val current = base ?: return false
        if (saving || released) return false
        val flat = flatten(current, strokes)
        val snapshot = flat.copy(Bitmap.Config.ARGB_8888, false)
        if (snapshot == null) {
            if (flat !== current) flat.recycle()
            return false
        }
        val next = try {
            transform(flat)
        } catch (_: Exception) {
            snapshot.recycle()
            if (flat !== current) flat.recycle()
            return false
        } catch (_: OutOfMemoryError) {
            snapshot.recycle()
            if (flat !== current) flat.recycle()
            return false
        }
        if (next === flat && flat === current) {
            snapshot.recycle()
            return false
        }
        pushHistory(snapshot)
        val oldPreview = preview
        base = next
        preview = next
        strokes = emptyList()
        strokeEpoch = 0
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
        return true
    }

    private fun noteCommit(
        pending: List<BrushStroke>,
        spaceWidth: Int,
        spaceHeight: Int,
        transform: EditorOp,
    ) {
        val draw = if (pending.isNotEmpty() && spaceWidth > 0 && spaceHeight > 0) {
            listOf(EditorOp.Draw(pending, spaceWidth, spaceHeight))
        } else {
            emptyList()
        }
        val snapshotOps = saveOps + draw
        historyOps.addLast(snapshotOps)
        saveOps = snapshotOps + transform
        while (historyOps.size > history.size && historyOps.isNotEmpty()) {
            historyOps.removeFirst()
        }
    }

    private fun refreshPreview() {
        val current = base ?: return
        val activeStrokes = strokes.toList()
        retire?.let { old ->
            if (old !== current && old !== preview && !history.contains(old) && !old.isRecycled) old.recycle()
        }
        retire = null
        if (activeStrokes.isEmpty()) {
            preview = current
            strokeEpoch = 0
            return
        }
        val previousFlat = preview?.takeIf { it !== current && !it.isRecycled }
        val rendered = if (previousFlat != null && strokeEpoch == activeStrokes.size - 1) {
            appendStroke(previousFlat, activeStrokes.last())
        } else {
            flatten(current, activeStrokes)
        }
        strokeEpoch = activeStrokes.size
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
            if (historyOps.isNotEmpty()) historyOps.removeFirst()
            if (removed !== base && removed !== preview && !removed.isRecycled) removed.recycle()
        }
    }

    private fun touchUndo() {
        undoAvailable = strokes.isNotEmpty() || history.isNotEmpty()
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
