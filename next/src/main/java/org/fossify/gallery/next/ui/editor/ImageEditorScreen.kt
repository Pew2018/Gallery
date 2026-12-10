package org.fossify.gallery.next.ui.editor

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fossify.gallery.next.R
import org.fossify.gallery.next.editor.BrushMode
import org.fossify.gallery.next.editor.BrushPoint
import org.fossify.gallery.next.editor.brushCoverageBitmap
import org.fossify.gallery.next.editor.brushDraftUsesColor
import org.fossify.gallery.next.editor.EditorFilter
import org.fossify.gallery.next.editor.NormalizedCrop
import org.fossify.gallery.next.editor.centeredCropForAspect
import org.fossify.gallery.next.editor.clampCrop
import org.fossify.gallery.next.editor.fitImage
import org.fossify.gallery.next.editor.imageToView
import org.fossify.gallery.next.editor.overwriteFormatSupported
import org.fossify.gallery.next.editor.pickerJpegName
import org.fossify.gallery.next.editor.replaceFileWithBitmap
import org.fossify.gallery.next.editor.saveAsFileName
import org.fossify.gallery.next.editor.scanMediaFile
import org.fossify.gallery.next.editor.viewToImage
import org.fossify.gallery.next.editor.writeNewFile
import org.fossify.gallery.next.editor.writeToDestination
import org.fossify.gallery.next.files.uniqueDestination
import org.fossify.gallery.next.media.extensionOf
import androidx.activity.compose.PredictiveBackHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect

/**
 * Full-screen editor. [LoadingIndicator] is still an experimental material3 API in
 * 1.5.0, so the opt-in sits on the screen rather than being spread over two call
 * sites. D040.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ImageEditorScreen(
    path: String,
    startInCrop: Boolean,
    outputUri: Uri?,
    onClose: () -> Unit,
    onSaved: (Uri?) -> Unit,
) {
    val context = LocalContext.current
    val model = viewModel<ImageEditorViewModel>(key = "image-editor")
    val scope = rememberCoroutineScope()
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var draft by remember { mutableStateOf<List<BrushPoint>>(emptyList()) }
    var coverage by remember { mutableStateOf<Bitmap?>(null) }
    val coverageRef = remember { arrayOf<Bitmap?>(null) }
    fun replaceCoverage(next: Bitmap?) {
        val old = coverageRef[0]
        coverageRef[0] = next
        coverage = next
        if (old != null && old !== next && !old.isRecycled) old.recycle()
    }
    DisposableEffect(Unit) {
        onDispose {
            coverageRef[0]?.let { bitmap ->
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }
    }
    var confirmOverwrite by remember { mutableStateOf(false) }
    var widthText by remember { mutableStateOf("") }
    var heightText by remember { mutableStateOf("") }
    val savedMessage = stringResource(R.string.edit_saved)
    val failedMessage = stringResource(R.string.edit_save_failed)
    val unsupportedMessage = stringResource(R.string.edit_overwrite_unsupported)
    val invalidSizeMessage = stringResource(R.string.edit_resize_invalid)

    LaunchedEffect(path, startInCrop) {
        model.prepare(path, startInCrop)
    }
    LaunchedEffect(model.base) {
        val bitmap = model.base ?: return@LaunchedEffect
        widthText = bitmap.width.toString()
        heightText = bitmap.height.toString()
    }

    val requestClose = {
        if (!model.saving) {
            onClose()
            model.release()
        }
    }

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/jpeg"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = saveBitmap(model, failedMessage, savedMessage, context) { bitmap ->
                writeToDestination(context, uri, bitmap, model.capturedExif)
            }
            if (ok) {
                onSaved(uri)
                model.release()
            }
        }
    }

    if (confirmOverwrite) {
        AlertDialog(
            onDismissRequest = { confirmOverwrite = false },
            title = { Text(text = stringResource(R.string.edit_overwrite)) },
            text = { Text(text = stringResource(R.string.edit_overwrite_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmOverwrite = false
                    scope.launch {
                        val file = File(path)
                        val ok = saveBitmap(model, failedMessage, savedMessage, context) { bitmap ->
                            val wrote = replaceFileWithBitmap(file, bitmap, model.capturedExif)
                            if (wrote) scanMediaFile(context, file.absolutePath)
                            wrote
                        }
                        if (ok) {
                            onSaved(Uri.fromFile(file))
                            model.release()
                        }
                    }
                }) { Text(text = stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOverwrite = false }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }

    if (model.saving || confirmOverwrite) {
        PredictiveBackHandler(enabled = true) { events ->
            try {
                events.collect { }
            } catch (cancelled: CancellationException) {
                throw cancelled
            }
        }
    }
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.edit_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = requestClose, enabled = !model.saving) {
                    Text(text = stringResource(R.string.system_close))
                }
            }
            Text(
                text = stringResource(R.string.edit_caption),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Black)
                    .onSizeChanged { viewSize = it },
            ) {
                val shown = model.preview ?: model.base
                when {
                    model.loading && shown == null -> {
                        LoadingIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    model.loadFailed || shown == null -> {
                        Text(
                            text = stringResource(R.string.edit_load_failed),
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(16.dp),
                        )
                    }
                    shown.isRecycled -> Unit
                    else -> {
                        Image(
                            bitmap = shown.asImageBitmap(),
                            contentDescription = stringResource(R.string.edit_title),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                        val fitted = fitImage(
                            viewSize.width.toFloat(),
                            viewSize.height.toFloat(),
                            shown.width,
                            shown.height,
                        )
                        if (model.tool == EditorTool.Crop) {
                            CropOverlay(fitted = fitted, crop = model.crop)
                        }
                        if (model.tool == EditorTool.Draw && draft.isNotEmpty()) {
                            if (brushDraftUsesColor(model.brushMode)) {
                                DraftStroke(
                                    points = draft,
                                    fitted = fitted,
                                    color = Color(model.brushColor),
                                    width = model.brushWidth * fitted.scale,
                                )
                            } else {
                                val effect = coverage
                                if (effect != null && !effect.isRecycled) {
                                    CoverageDraftStroke(
                                        points = draft,
                                        fitted = fitted,
                                        coverage = effect,
                                        width = model.brushWidth * fitted.scale,
                                    )
                                }
                            }
                        }
                        if (model.tool == EditorTool.Draw) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(
                                        model.brushMode,
                                        model.brushWidth,
                                        model.brushColor,
                                        viewSize,
                                        shown.width,
                                        shown.height,
                                        model.saving,
                                    ) {
                                        if (model.saving) return@pointerInput
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                val point = viewToImage(
                                                    start.x,
                                                    start.y,
                                                    fitted,
                                                    shown.width,
                                                    shown.height,
                                                )
                                                draft = listOfNotNull(point)
                                                if (!brushDraftUsesColor(model.brushMode) && !shown.isRecycled) {
                                                    replaceCoverage(
                                                        brushCoverageBitmap(
                                                            shown,
                                                            model.brushMode,
                                                            model.brushWidth,
                                                        ),
                                                    )
                                                }
                                            },
                                            onDrag = { change, _ ->
                                                val point = viewToImage(
                                                    change.position.x,
                                                    change.position.y,
                                                    fitted,
                                                    shown.width,
                                                    shown.height,
                                                )
                                                if (point != null) draft = draft + point
                                                change.consume()
                                            },
                                            onDragEnd = {
                                                val points = draft
                                                draft = emptyList()
                                                replaceCoverage(null)
                                                if (points.isNotEmpty()) model.addStroke(points)
                                            },
                                            onDragCancel = {
                                                draft = emptyList()
                                                replaceCoverage(null)
                                            },
                                        )
                                    },
                            )
                        }
                        if (model.saving) {
                            LoadingIndicator(modifier = Modifier.align(Alignment.Center))
                        }
                    }
                }
            }
            EditorToolPicker(
                tool = model.tool,
                onTool = { model.tool = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
            ) {
                when (model.tool) {
                    EditorTool.Filter -> FilterRow(model.filter) { model.chooseFilter(it) }
                    EditorTool.Crop -> CropControls(
                        crop = model.crop,
                        widthText = widthText,
                        heightText = heightText,
                        onCrop = { model.crop = clampCrop(it) },
                        onWidth = { widthText = it },
                        onHeight = { heightText = it },
                        onAspect = { w, h ->
                            val bitmap = model.base ?: return@CropControls
                            model.crop = centeredCropForAspect(bitmap.width, bitmap.height, w, h)
                        },
                        onFree = { model.crop = NormalizedCrop.Full },
                        onApplyCrop = { model.applyCrop() },
                        onRotate = { model.rotateClockwise() },
                        onFlipH = { model.flip(horizontal = true) },
                        onFlipV = { model.flip(horizontal = false) },
                        onResize = {
                            val width = widthText.trim().toIntOrNull()
                            val height = heightText.trim().toIntOrNull()
                            if (width == null || height == null || !model.applyResize(width, height)) {
                                Toast.makeText(context, invalidSizeMessage, Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = !model.saving && model.base != null,
                    )
                    EditorTool.Draw -> DrawControls(
                        mode = model.brushMode,
                        width = model.brushWidth,
                        color = model.brushColor,
                        onMode = { model.brushMode = it },
                        onWidth = { model.brushWidth = it },
                        onColor = {
                            model.brushColor = it
                            model.brushMode = BrushMode.Color
                        },
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(
                    onClick = { model.undo() },
                    enabled = model.undoAvailable && !model.saving,
                ) { Text(text = stringResource(R.string.edit_undo)) }
                TextButton(
                    onClick = {
                        val ext = extensionOf(path)
                        if (!overwriteFormatSupported(ext)) {
                            Toast.makeText(context, unsupportedMessage, Toast.LENGTH_SHORT).show()
                        } else {
                            confirmOverwrite = true
                        }
                    },
                    enabled = model.base != null && !model.saving,
                ) { Text(text = stringResource(R.string.edit_overwrite)) }
                TextButton(
                    onClick = {
                        scope.launch {
                            val source = File(path)
                            val parent = source.parentFile
                            if (parent == null) {
                                Toast.makeText(context, failedMessage, Toast.LENGTH_SHORT).show()
                                return@launch
                            }
                            val dest = uniqueDestination(File(parent, saveAsFileName(source.name)))
                            val ok = saveBitmap(model, failedMessage, savedMessage, context) { bitmap ->
                                val wrote = writeNewFile(dest, bitmap, model.capturedExif)
                                if (wrote) scanMediaFile(context, dest.absolutePath)
                                wrote
                            }
                            if (ok) {
                                onSaved(Uri.fromFile(dest))
                                model.release()
                            }
                        }
                    },
                    enabled = model.base != null && !model.saving,
                ) { Text(text = stringResource(R.string.edit_save_as_folder)) }
                TextButton(
                    onClick = { createDocument.launch(pickerJpegName(File(path).name)) },
                    enabled = model.base != null && !model.saving,
                ) { Text(text = stringResource(R.string.edit_save_as_pick)) }
                if (outputUri != null) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                val ok = saveBitmap(model, failedMessage, savedMessage, context) { bitmap ->
                                    val wrote = writeToDestination(context, outputUri, bitmap, model.capturedExif)
                                    if (wrote && outputUri.scheme.equals("file", ignoreCase = true)) {
                                        outputUri.path?.let { scanMediaFile(context, it) }
                                    }
                                    wrote
                                }
                                if (ok) {
                                    onSaved(outputUri)
                                    model.release()
                                }
                            }
                        },
                        enabled = model.base != null && !model.saving,
                    ) { Text(text = stringResource(R.string.edit_save_output)) }
                }
            }
        }
    }
}

@Composable
fun VideoEditRejectedScreen(onClose: () -> Unit) {
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.edit_video_rejected),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = stringResource(R.string.edit_video_rejected_body),
                    style = MaterialTheme.typography.bodyLarge,
                )
                TextButton(onClick = onClose) {
                    Text(text = stringResource(R.string.system_close))
                }
            }
        }
    }


private suspend fun saveBitmap(
    model: ImageEditorViewModel,
    failedMessage: String,
    savedMessage: String,
    context: android.content.Context,
    write: (android.graphics.Bitmap) -> Boolean,
): Boolean {
    if (model.saving) return false
    model.saving = true
    val copy = withContext(Dispatchers.Default) { model.copyForSave() }
    if (copy == null) {
        model.saving = false
        Toast.makeText(context, failedMessage, Toast.LENGTH_SHORT).show()
        return false
    }
    val ok = try {
        withContext(Dispatchers.IO) { write(copy) }
    } catch (_: Exception) {
        false
    } finally {
        if (!copy.isRecycled) copy.recycle()
        model.saving = false
    }
    Toast.makeText(context, if (ok) savedMessage else failedMessage, Toast.LENGTH_SHORT).show()
    return ok
}

@Composable
private fun EditorToolPicker(
    tool: EditorTool,
    onTool: (EditorTool) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filter = stringResource(R.string.edit_tool_filter)
    val crop = stringResource(R.string.edit_tool_crop)
    val draw = stringResource(R.string.edit_tool_draw)
    ButtonGroup(
        overflowIndicator = { menuState ->
            ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
        },
        modifier = modifier,
    ) {
        toggleableItem(
            checked = tool == EditorTool.Filter,
            label = filter,
            onCheckedChange = { checked -> if (checked) onTool(EditorTool.Filter) },
            icon = { EditorToolIcon(R.drawable.photos_ic_filter_list_18dp) },
            weight = 1f,
        )
        toggleableItem(
            checked = tool == EditorTool.Crop,
            label = crop,
            onCheckedChange = { checked -> if (checked) onTool(EditorTool.Crop) },
            icon = { EditorToolIcon(R.drawable.photos_ic_crop_18dp) },
            weight = 1f,
        )
        toggleableItem(
            checked = tool == EditorTool.Draw,
            label = draw,
            onCheckedChange = { checked -> if (checked) onTool(EditorTool.Draw) },
            icon = { EditorToolIcon(R.drawable.photos_ic_gesture_18dp) },
            weight = 1f,
        )
    }
}

@Composable
private fun EditorToolIcon(iconRes: Int) {
    Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        modifier = Modifier.size(18.dp),
    )
}

@Composable
private fun FilterRow(selected: EditorFilter, onSelect: (EditorFilter) -> Unit) {
    val filters = listOf(
        EditorFilter.None to R.string.edit_filter_none,
        EditorFilter.Grayscale to R.string.edit_filter_gray,
        EditorFilter.Sepia to R.string.edit_filter_sepia,
        EditorFilter.Bright to R.string.edit_filter_bright,
        EditorFilter.Contrast to R.string.edit_filter_contrast,
        EditorFilter.Cool to R.string.edit_filter_cool,
        EditorFilter.Warm to R.string.edit_filter_warm,
        EditorFilter.Invert to R.string.edit_filter_invert,
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        filters.forEach { (filter, label) ->
            // Radio semantics: exactly one filter is applied at a time, so this is
            // a selection group, not a set of independent toggles. D040.
            ToggleButton(
                checked = filter == selected,
                onCheckedChange = { if (it) onSelect(filter) },
                modifier = Modifier.semantics { role = Role.RadioButton },
            ) {
                Text(text = stringResource(label))
            }
        }
    }
}

@Composable
private fun CropControls(
    crop: NormalizedCrop,
    widthText: String,
    heightText: String,
    onCrop: (NormalizedCrop) -> Unit,
    onWidth: (String) -> Unit,
    onHeight: (String) -> Unit,
    onAspect: (Float, Float) -> Unit,
    onFree: () -> Unit,
    onApplyCrop: () -> Unit,
    onRotate: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onResize: () -> Unit,
    enabled: Boolean,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Kept as chips on purpose: `selected` is hard-coded false, so these are
        // one-shot actions (apply this ratio), not a selection state. A ToggleButton
        // would invent a checked state that no crop edit ever resets. D040.
        FilterChip(
            selected = false,
            onClick = onFree,
            enabled = enabled,
            label = { Text(text = stringResource(R.string.edit_aspect_free)) },
        )
        FilterChip(
            selected = false,
            onClick = { onAspect(1f, 1f) },
            enabled = enabled,
            label = { Text(text = stringResource(R.string.edit_aspect_1_1)) },
        )
        FilterChip(
            selected = false,
            onClick = { onAspect(4f, 3f) },
            enabled = enabled,
            label = { Text(text = stringResource(R.string.edit_aspect_4_3)) },
        )
        FilterChip(
            selected = false,
            onClick = { onAspect(16f, 9f) },
            enabled = enabled,
            label = { Text(text = stringResource(R.string.edit_aspect_16_9)) },
        )
    }
    CropSlider(stringResource(R.string.edit_crop_left), crop.left) { onCrop(crop.copy(left = it)) }
    CropSlider(stringResource(R.string.edit_crop_top), crop.top) { onCrop(crop.copy(top = it)) }
    CropSlider(stringResource(R.string.edit_crop_right), crop.right) { onCrop(crop.copy(right = it)) }
    CropSlider(stringResource(R.string.edit_crop_bottom), crop.bottom) { onCrop(crop.copy(bottom = it)) }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onApplyCrop, enabled = enabled) { Text(text = stringResource(R.string.edit_crop_apply)) }
        TextButton(onClick = onRotate, enabled = enabled) { Text(text = stringResource(R.string.edit_rotate)) }
        TextButton(onClick = onFlipH, enabled = enabled) { Text(text = stringResource(R.string.edit_flip_h)) }
        TextButton(onClick = onFlipV, enabled = enabled) { Text(text = stringResource(R.string.edit_flip_v)) }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(R.string.edit_resize_width), modifier = Modifier.padding(end = 8.dp))
        androidx.compose.foundation.text.BasicTextField(
            value = widthText,
            onValueChange = onWidth,
            enabled = enabled,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
        )
        Text(text = stringResource(R.string.edit_resize_height), modifier = Modifier.padding(end = 8.dp))
        androidx.compose.foundation.text.BasicTextField(
            value = heightText,
            onValueChange = onHeight,
            enabled = enabled,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.weight(1f),
        )
    }
    TextButton(onClick = onResize, enabled = enabled) { Text(text = stringResource(R.string.edit_resize_apply)) }
}

@Composable
private fun CropSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, modifier = Modifier.padding(end = 8.dp))
        FlatSlider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onChange,
            valueRange = 0f..1f,
            tickMarkCount = 45,
            valueFormat = { (it * 100).roundToInt().toString() + "%" },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DrawControls(
    mode: BrushMode,
    width: Float,
    color: Int,
    onMode: (BrushMode) -> Unit,
    onWidth: (Float) -> Unit,
    onColor: (Int) -> Unit,
) {
    Text(text = stringResource(R.string.edit_brush_width))
    FlatSlider(
        value = width,
        onValueChange = onWidth,
        valueRange = 4f..72f,
        tickMarkCount = 45,
        valueFormat = { it.roundToInt().toString() + "px" },
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Radio semantics: the brush has one mode at a time. D040.
        ToggleButton(
            checked = mode == BrushMode.Color,
            onCheckedChange = { if (it) onMode(BrushMode.Color) },
            modifier = Modifier.semantics { role = Role.RadioButton },
        ) {
            Text(text = stringResource(R.string.edit_brush_color))
        }
        ToggleButton(
            checked = mode == BrushMode.Mosaic,
            onCheckedChange = { if (it) onMode(BrushMode.Mosaic) },
            modifier = Modifier.semantics { role = Role.RadioButton },
        ) {
            Text(text = stringResource(R.string.edit_brush_mosaic))
        }
        ToggleButton(
            checked = mode == BrushMode.Blur,
            onCheckedChange = { if (it) onMode(BrushMode.Blur) },
            modifier = Modifier.semantics { role = Role.RadioButton },
        ) {
            Text(text = stringResource(R.string.edit_brush_blur))
        }
    }
    val colors = listOf(
        0xFFFFFFFF.toInt(),
        0xFF000000.toInt(),
        0xFFE53935.toInt(),
        0xFFFDD835.toInt(),
        0xFF43A047.toInt(),
        0xFF1E88E5.toInt(),
        0xFF8E24AA.toInt(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        colors.forEach { swatch ->
            val selected = mode == BrushMode.Color && swatch == color
            val swatchColor = Color(swatch)
            val swatchLuminance = swatchColor.red * 0.299f + swatchColor.green * 0.587f + swatchColor.blue * 0.114f
            val restingRing = if (swatchLuminance > 0.6f) {
                Color.Black.copy(alpha = 0.55f)
            } else {
                Color.White.copy(alpha = 0.9f)
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(swatchColor, CircleShape)
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else restingRing,
                        shape = CircleShape,
                    )
                    .clickable { onColor(swatch) },
            )
        }
    }
}

@Composable
private fun CropOverlay(
    fitted: org.fossify.gallery.next.editor.FittedImage,
    crop: NormalizedCrop,
) {
    val dim = Color.Black.copy(alpha = 0.45f)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val left = fitted.offsetX + crop.left * fitted.displayedWidth
        val top = fitted.offsetY + crop.top * fitted.displayedHeight
        val right = fitted.offsetX + crop.right * fitted.displayedWidth
        val bottom = fitted.offsetY + crop.bottom * fitted.displayedHeight
        drawRect(dim, Offset(0f, 0f), Size(size.width, top.coerceAtLeast(0f)))
        drawRect(dim, Offset(0f, bottom), Size(size.width, (size.height - bottom).coerceAtLeast(0f)))
        drawRect(dim, Offset(0f, top), Size(left.coerceAtLeast(0f), (bottom - top).coerceAtLeast(0f)))
        drawRect(
            dim,
            Offset(right, top),
            Size((size.width - right).coerceAtLeast(0f), (bottom - top).coerceAtLeast(0f)),
        )
        drawRect(
            Color.White,
            topLeft = Offset(left, top),
            size = Size((right - left).coerceAtLeast(0f), (bottom - top).coerceAtLeast(0f)),
            style = Stroke(width = 2.dp.toPx()),
        )
    }
}

@Composable
private fun CoverageDraftStroke(
    points: List<BrushPoint>,
    fitted: org.fossify.gallery.next.editor.FittedImage,
    coverage: Bitmap,
    width: Float,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (points.isEmpty() || coverage.isRecycled) return@Canvas
        drawIntoCanvas { composeCanvas ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = width.coerceAtLeast(1f)
                val shader = BitmapShader(coverage, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                val matrix = Matrix()
                matrix.setScale(fitted.scale, fitted.scale)
                matrix.postTranslate(fitted.offsetX, fitted.offsetY)
                shader.setLocalMatrix(matrix)
                this.shader = shader
            }
            val path = android.graphics.Path()
            val (startX, startY) = imageToView(points[0], fitted)
            path.moveTo(startX, startY)
            if (points.size == 1) {
                path.lineTo(startX + 0.01f, startY)
            } else {
                for (index in 1 until points.size) {
                    val (x, y) = imageToView(points[index], fitted)
                    path.lineTo(x, y)
                }
            }
            composeCanvas.nativeCanvas.drawPath(path, paint)
        }
    }
}

@Composable
private fun DraftStroke(
    points: List<BrushPoint>,
    fitted: org.fossify.gallery.next.editor.FittedImage,
    color: Color,
    width: Float,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (points.isEmpty()) return@Canvas
        val path = Path()
        points.forEachIndexed { index, point ->
            val (x, y) = imageToView(point, fitted)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = width.coerceAtLeast(1f), cap = StrokeCap.Round),
        )
    }
}
