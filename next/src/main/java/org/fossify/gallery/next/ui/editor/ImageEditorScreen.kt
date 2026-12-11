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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
import org.fossify.gallery.next.editor.cropAspectRatio
import org.fossify.gallery.next.editor.cropHandleAt
import org.fossify.gallery.next.editor.cropPixelRect
import org.fossify.gallery.next.editor.dragCrop
import org.fossify.gallery.next.editor.CropAspect
import org.fossify.gallery.next.editor.CropHandle
import org.fossify.gallery.next.editor.NormalizedCrop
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
    var saveMenuOpen by remember { mutableStateOf(false) }
    var widthText by remember { mutableStateOf("") }
    var heightText by remember { mutableStateOf("") }
    val savedMessage = stringResource(R.string.edit_saved)
    val failedMessage = stringResource(R.string.edit_save_failed)
    val unsupportedMessage = stringResource(R.string.edit_overwrite_unsupported)
    val invalidSizeMessage = stringResource(R.string.edit_resize_invalid)
    val undoLabel = stringResource(R.string.edit_undo)
    val moreLabel = stringResource(R.string.action_more)
    val overwriteLabel = stringResource(R.string.edit_overwrite)
    val saveCopyLabel = stringResource(R.string.edit_save_as_folder)
    val savePickLabel = stringResource(R.string.edit_save_as_pick)
    val saveOutputLabel = stringResource(R.string.edit_save_output)

    LaunchedEffect(path) {
        model.prepare(path)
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
                    // Same stage token as the video matte: a dark neutral instead of
                    // pure black, so the editor does not read as a hole in the page.
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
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
                            // The stage is a theme surface now, not a black hole.
                            color = MaterialTheme.colorScheme.onSurface,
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
                            val density = LocalDensity.current
                            val minCropPx = with(density) { 32.dp.toPx() } /
                                fitted.scale.coerceAtLeast(0.01f)
                            CropOverlay(
                                fitted = fitted,
                                crop = model.crop,
                                aspect = cropAspectRatio(model.cropAspect),
                                imageWidth = shown.width,
                                imageHeight = shown.height,
                                minSizePx = minCropPx,
                                onCrop = { model.crop = it },
                            )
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
            // Fixed height for both tools: the panel used to grow and shrink with its
            // content, which resized the canvas and moved the photo ~63dp whenever the
            // user switched between crop and draw.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(EditorPanelHeight),
            ) {
                when (model.tool) {
                    EditorTool.Crop -> CropControls(
                        crop = model.crop,
                        aspect = model.cropAspect,
                        imageWidth = model.base?.width ?: 0,
                        imageHeight = model.base?.height ?: 0,
                        widthText = widthText,
                        heightText = heightText,
                        onAspect = { model.chooseCropAspect(it) },
                        onWidth = { widthText = it },
                        onHeight = { heightText = it },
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
            val canSave = model.base != null && !model.saving
            val saveToFolder: () -> Unit = {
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
            }
            val saveToOutput: () -> Unit = {
                val target = outputUri
                if (target != null) {
                    scope.launch {
                        val ok = saveBitmap(model, failedMessage, savedMessage, context) { bitmap ->
                            val wrote = writeToDestination(context, target, bitmap, model.capturedExif)
                            if (wrote && target.scheme.equals("file", ignoreCase = true)) {
                                target.path?.let { scanMediaFile(context, it) }
                            }
                            wrote
                        }
                        if (ok) {
                            onSaved(target)
                            model.release()
                        }
                    }
                }
            }
            val startOverwrite: () -> Unit = {
                val ext = extensionOf(path)
                if (!overwriteFormatSupported(ext)) {
                    Toast.makeText(context, unsupportedMessage, Toast.LENGTH_SHORT).show()
                } else {
                    confirmOverwrite = true
                }
            }
            // Undo stays a 48dp icon, saving becomes one primary button plus an
            // overflow: five text buttons in a scrolling row had no hierarchy and the
            // disabled undo was nearly invisible.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { model.undo() },
                    enabled = model.undoAvailable && !model.saving,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = undoLabel,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Box {
                    IconButton(
                        onClick = { saveMenuOpen = true },
                        enabled = canSave,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = moreLabel,
                        )
                    }
                    DropdownMenu(
                        expanded = saveMenuOpen,
                        onDismissRequest = { saveMenuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(text = overwriteLabel) },
                            onClick = {
                                saveMenuOpen = false
                                startOverwrite()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(text = saveCopyLabel) },
                            onClick = {
                                saveMenuOpen = false
                                saveToFolder()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(text = savePickLabel) },
                            onClick = {
                                saveMenuOpen = false
                                createDocument.launch(pickerJpegName(File(path).name))
                            },
                        )
                        if (outputUri != null) {
                            DropdownMenuItem(
                                text = { Text(text = saveOutputLabel) },
                                onClick = {
                                    saveMenuOpen = false
                                    saveToOutput()
                                },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { if (outputUri != null) saveToOutput() else saveToFolder() },
                    enabled = canSave,
                ) {
                    Text(text = if (outputUri != null) saveOutputLabel else saveCopyLabel)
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

private val EditorControlRow = 48.dp
private val EditorActionRow = 40.dp

/** Three 48dp parameter rows plus one 40dp action row; shared by crop and draw. */
private val EditorPanelHeight = EditorControlRow * 3 + EditorActionRow

@Composable
private fun EditorToolPicker(
    tool: EditorTool,
    onTool: (EditorTool) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Filters were removed (D048). Crop is the entry tool, so the picker only offers
    // the two tools that still have a panel.
    val crop = stringResource(R.string.edit_tool_crop)
    val draw = stringResource(R.string.edit_tool_draw)
    ButtonGroup(
        overflowIndicator = { menuState ->
            ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
        },
        modifier = modifier,
    ) {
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
private fun CropControls(
    crop: NormalizedCrop,
    aspect: CropAspect,
    imageWidth: Int,
    imageHeight: Int,
    widthText: String,
    heightText: String,
    onAspect: (CropAspect) -> Unit,
    onWidth: (String) -> Unit,
    onHeight: (String) -> Unit,
    onApplyCrop: () -> Unit,
    onRotate: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onResize: () -> Unit,
    enabled: Boolean,
) {
    // A ratio is a mode now, so it is a selection group rather than four one-shot
    // actions. D041 kept these as chips while they only applied a rect; the drag
    // surface makes the mode visible and the ToggleButton tells the truth.
    val aspectLabels = CropAspect.entries.map { option ->
        option to stringResource(
            when (option) {
                CropAspect.Free -> R.string.edit_aspect_free
                CropAspect.Square -> R.string.edit_aspect_1_1
                CropAspect.FourThree -> R.string.edit_aspect_4_3
                CropAspect.SixteenNine -> R.string.edit_aspect_16_9
            },
        )
    }
    val pixels = if (imageWidth > 0 && imageHeight > 0) {
        cropPixelRect(imageWidth, imageHeight, crop)
    } else {
        null
    }
    val widthLabel = stringResource(R.string.edit_resize_width)
    val heightLabel = stringResource(R.string.edit_resize_height)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(EditorControlRow),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ButtonGroup(
                overflowIndicator = { menuState ->
                    ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(EditorControlRow),
            ) {
                aspectLabels.forEach { (option, label) ->
                    toggleableItem(
                        checked = aspect == option,
                        label = label,
                        onCheckedChange = { checked -> if (checked) onAspect(option) },
                        weight = 1f,
                        enabled = enabled,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(EditorControlRow),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = widthLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SizeField(
                value = widthText,
                onValueChange = onWidth,
                enabled = enabled,
                modifier = Modifier.weight(1f).padding(start = 8.dp, end = 12.dp),
            )
            Text(
                text = heightLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SizeField(
                value = heightText,
                onValueChange = onHeight,
                enabled = enabled,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(EditorControlRow),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = pixels?.let { "${it.width} × ${it.height}" } ?: "—",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onResize, enabled = enabled) {
                Text(text = stringResource(R.string.edit_resize_apply))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(EditorActionRow)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(onClick = onApplyCrop, enabled = enabled) {
                Text(text = stringResource(R.string.edit_crop_apply))
            }
            TextButton(onClick = onRotate, enabled = enabled) {
                Text(text = stringResource(R.string.edit_rotate))
            }
            TextButton(onClick = onFlipH, enabled = enabled) {
                Text(text = stringResource(R.string.edit_flip_h))
            }
            TextButton(onClick = onFlipV, enabled = enabled) {
                Text(text = stringResource(R.string.edit_flip_v))
            }
        }
    }
}

/** 40dp rounded field, so the size inputs share the panel's control height. */
@Composable
private fun SizeField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Box(contentAlignment = Alignment.Center) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            )
        }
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
    val modeLabels = listOf(
        BrushMode.Color to stringResource(R.string.edit_brush_color),
        BrushMode.Mosaic to stringResource(R.string.edit_brush_mosaic),
        BrushMode.Blur to stringResource(R.string.edit_brush_blur),
    )
    val colors = listOf(
        0xFFFFFFFF.toInt(),
        0xFF000000.toInt(),
        0xFFE53935.toInt(),
        0xFFFDD835.toInt(),
        0xFF43A047.toInt(),
        0xFF1E88E5.toInt(),
        0xFF8E24AA.toInt(),
    )
    val colorActive = mode == BrushMode.Color
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(EditorControlRow),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.edit_brush_width),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp),
            )
            FlatSlider(
                value = width,
                onValueChange = onWidth,
                valueRange = 4f..72f,
                tickMarkCount = 45,
                valueFormat = { it.roundToInt().toString() + "px" },
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(EditorControlRow),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ButtonGroup(
                overflowIndicator = { menuState ->
                    ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(EditorControlRow),
            ) {
                // Radio semantics: the brush has one mode at a time. D040.
                modeLabels.forEach { (option, label) ->
                    toggleableItem(
                        checked = mode == option,
                        label = label,
                        onCheckedChange = { checked -> if (checked) onMode(option) },
                        weight = 1f,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(EditorControlRow),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            colors.forEach { swatch ->
                val selected = colorActive && swatch == color
                val swatchColor = Color(swatch)
                val swatchLuminance =
                    swatchColor.red * 0.299f + swatchColor.green * 0.587f + swatchColor.blue * 0.114f
                val restingRing = if (swatchLuminance > 0.6f) {
                    Color.Black.copy(alpha = 0.55f)
                } else {
                    Color.White.copy(alpha = 0.9f)
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .then(
                            if (colorActive) {
                                Modifier.clickable { onColor(swatch) }
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(
                                if (colorActive) swatchColor else swatchColor.copy(alpha = 0.38f),
                                CircleShape,
                            )
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    restingRing
                                },
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }
        // The fourth 40dp slot is intentionally empty for draw: the panel height is
        // shared with crop so switching tools never resizes the canvas.
    }
}

@Composable
private fun CropOverlay(
    fitted: org.fossify.gallery.next.editor.FittedImage,
    crop: NormalizedCrop,
    aspect: Float?,
    imageWidth: Int,
    imageHeight: Int,
    minSizePx: Float,
    onCrop: (NormalizedCrop) -> Unit,
) {
    val density = LocalDensity.current
    val slopPx = with(density) { 24.dp.toPx() }
    val liveCrop = rememberUpdatedState(crop)
    var startCrop by remember { mutableStateOf(crop) }
    var startPos by remember { mutableStateOf(Offset.Zero) }
    var handle by remember { mutableStateOf<CropHandle?>(null) }
    // A short lift tells the user the rect is now editable instead of a still image.
    val handles = remember { Animatable(0f) }
    LaunchedEffect(Unit) { handles.animateTo(1f, tween(120)) }

    fun edgesOf(value: NormalizedCrop): FloatArray = floatArrayOf(
        fitted.offsetX + value.left * fitted.displayedWidth,
        fitted.offsetY + value.top * fitted.displayedHeight,
        fitted.offsetX + value.right * fitted.displayedWidth,
        fitted.offsetY + value.bottom * fitted.displayedHeight,
    )

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(fitted, aspect, imageWidth, imageHeight, minSizePx) {
                detectDragGestures(
                    onDragStart = { position ->
                        val edges = edgesOf(liveCrop.value)
                        val hit = cropHandleAt(
                            x = position.x,
                            y = position.y,
                            left = edges[0],
                            top = edges[1],
                            right = edges[2],
                            bottom = edges[3],
                            slop = slopPx,
                        )
                        if (hit != null) {
                            handle = hit
                            startCrop = liveCrop.value
                            startPos = position
                        }
                    },
                    onDrag = { change, _ ->
                        val grabbed = handle ?: return@detectDragGestures
                        val scale = fitted.scale.coerceAtLeast(0.01f)
                        onCrop(
                            dragCrop(
                                crop = startCrop,
                                handle = grabbed,
                                dxPx = (change.position.x - startPos.x) / scale,
                                dyPx = (change.position.y - startPos.y) / scale,
                                imageWidth = imageWidth,
                                imageHeight = imageHeight,
                                aspect = aspect,
                                minSizePx = minSizePx,
                            ),
                        )
                        change.consume()
                    },
                    onDragEnd = { handle = null },
                    onDragCancel = { handle = null },
                )
            },
    ) {
        val edges = edgesOf(liveCrop.value)
        val left = edges[0]
        val top = edges[1]
        val right = edges[2]
        val bottom = edges[3]
        val width = (right - left).coerceAtLeast(0f)
        val height = (bottom - top).coerceAtLeast(0f)
        val dim = Color.Black.copy(alpha = 0.55f)
        drawRect(dim, Offset(0f, 0f), Size(size.width, top.coerceAtLeast(0f)))
        drawRect(dim, Offset(0f, bottom), Size(size.width, (size.height - bottom).coerceAtLeast(0f)))
        drawRect(dim, Offset(0f, top), Size(left.coerceAtLeast(0f), height))
        drawRect(dim, Offset(right, top), Size((size.width - right).coerceAtLeast(0f), height))

        drawRect(
            Color.White,
            topLeft = Offset(left, top),
            size = Size(width, height),
            style = Stroke(width = 1.5.dp.toPx()),
        )
        val grid = Color.White.copy(alpha = 0.35f)
        val gridWidth = 1.dp.toPx()
        for (step in 1..2) {
            val x = left + width * step / 3f
            val y = top + height * step / 3f
            drawLine(grid, Offset(x, top), Offset(x, bottom), gridWidth)
            drawLine(grid, Offset(left, y), Offset(right, y), gridWidth)
        }

        val alpha = handles.value
        if (alpha <= 0.01f) return@Canvas
        val arm = 18.dp.toPx()
        val stroke = 3.dp.toPx()
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(Color.White.copy(alpha = alpha), Offset(x, y), Offset(x + dx * arm, y), stroke, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = alpha), Offset(x, y), Offset(x, y + dy * arm), stroke, StrokeCap.Round)
        }
        corner(left, top, 1f, 1f)
        corner(right, top, -1f, 1f)
        corner(left, bottom, 1f, -1f)
        corner(right, bottom, -1f, -1f)
        val bar = 22.dp.toPx()
        val thin = 3.dp.toPx()
        val edgeColor = Color.White.copy(alpha = alpha * 0.85f)
        drawLine(edgeColor, Offset(left + width / 2f - bar / 2f, top), Offset(left + width / 2f + bar / 2f, top), thin, StrokeCap.Round)
        drawLine(edgeColor, Offset(left + width / 2f - bar / 2f, bottom), Offset(left + width / 2f + bar / 2f, bottom), thin, StrokeCap.Round)
        drawLine(edgeColor, Offset(left, top + height / 2f - bar / 2f), Offset(left, top + height / 2f + bar / 2f), thin, StrokeCap.Round)
        drawLine(edgeColor, Offset(right, top + height / 2f - bar / 2f), Offset(right, top + height / 2f + bar / 2f), thin, StrokeCap.Round)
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
