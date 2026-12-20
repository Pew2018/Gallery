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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import org.fossify.gallery.next.ui.ExpressiveActionItem
import org.fossify.gallery.next.ui.ExpressiveDropdownMenu
import org.fossify.gallery.next.ui.ExpressiveMenuGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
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
import org.fossify.gallery.next.editor.brushContentOn
import org.fossify.gallery.next.editor.brushDraftUsesColor
import org.fossify.gallery.next.editor.cropAspectRatio
import org.fossify.gallery.next.editor.cropHandleAt
import org.fossify.gallery.next.editor.cropPixelRect
import org.fossify.gallery.next.editor.dragCrop
import org.fossify.gallery.next.editor.CropAspect
import org.fossify.gallery.next.editor.CropHandle
import org.fossify.gallery.next.editor.NormalizedCrop
import org.fossify.gallery.next.editor.fitImage
import org.fossify.gallery.next.editor.hsvToArgb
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
import org.fossify.gallery.next.viewer.ViewerRect
import org.fossify.gallery.next.media.extensionOf
import androidx.activity.compose.PredictiveBackHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import org.fossify.gallery.next.ui.AppAlertDialog
import org.fossify.gallery.next.ui.AppDialogButton
import org.fossify.gallery.next.ui.appSheetContainerColor
import org.fossify.gallery.next.ui.appSheetDragHandle
import org.fossify.gallery.next.ui.appSheetShape
import org.fossify.gallery.next.ui.AppButton
import org.fossify.gallery.next.ui.AppFilledTonalButton
import org.fossify.gallery.next.ui.AppSwitch
import org.fossify.gallery.next.ui.LocalM2Roles
import org.fossify.gallery.next.ui.AppTextButton
import org.fossify.gallery.next.ui.AppOutlinedTextField
import org.fossify.gallery.next.ui.AppLoadingIndicator
import org.fossify.gallery.next.ui.AppButtonGroup
import org.fossify.gallery.next.ui.AppModalBottomSheet
import org.fossify.gallery.next.ui.M2SheetBodyStyle
import org.fossify.gallery.next.ui.AppTopBar
import org.fossify.gallery.next.ui.AppIconButton
import org.fossify.gallery.next.ui.M2FixedTabRow
import org.fossify.gallery.next.ui.M2TabItem
import org.fossify.gallery.next.ui.M2ChoiceChip
import org.fossify.gallery.next.ui.M2Tokens
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import org.fossify.gallery.next.ui.AppSheetTitle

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
    /**
     * False while the viewer is still carrying the photograph. The stage stays
     * empty so the flying copy is the only picture.
     */
    showPhoto: Boolean = true,
    /** False until the flight has landed and the working bitmap is the one on screen. */
    controlsEnabled: Boolean = true,
    onStageBounds: (ViewerRect) -> Unit = {},
    onBusy: (Boolean) -> Unit = {},
    onBitmapReady: (Boolean) -> Unit = {},
    onLoadFailed: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val model = viewModel<ImageEditorViewModel>(key = "image-editor")
    val scope = rememberCoroutineScope()
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val draft = remember { mutableStateListOf<BrushPoint>() }
    var coverage by remember { mutableStateOf<Bitmap?>(null) }
    val coverageRef = remember { arrayOf<Bitmap?>(null) }
    val coverageGeneration = remember { intArrayOf(0) }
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
    // The two sentences the removed caption used to carry, shown on demand instead.
    val aboutTitle = stringResource(R.string.edit_about)
    val aboutBody = stringResource(R.string.edit_caption)
    var aboutOpen by remember { mutableStateOf(false) }
    val savedMessage = stringResource(R.string.edit_saved_kept_exif)
    val nothingMessage = stringResource(R.string.edit_nothing_to_save)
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
        if (!model.hasEditsToWrite()) {
            Toast.makeText(context, nothingMessage, Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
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
        AppAlertDialog(
            onDismissRequest = { confirmOverwrite = false },
            title = { Text(text = stringResource(R.string.edit_overwrite)) },
            text = { Text(text = stringResource(R.string.edit_overwrite_confirm, model.outputLongEdge())) },
            confirmButton = {
                AppDialogButton(onClick = {
                    confirmOverwrite = false
                    if (!model.hasEditsToWrite()) {
                        Toast.makeText(context, nothingMessage, Toast.LENGTH_SHORT).show()
                        return@AppDialogButton
                    }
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
                AppDialogButton(onClick = { confirmOverwrite = false }) {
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
    if (aboutOpen) {
        @OptIn(ExperimentalMaterial3Api::class)
        AppModalBottomSheet(
            onDismissRequest = { aboutOpen = false },
            shape = appSheetShape(),
            containerColor = appSheetContainerColor(),
            dragHandle = appSheetDragHandle(),
        ) {
            val material2 = LocalThemeStyle.current == ThemeStyle.Material2
            Column(
                modifier = Modifier
                    .padding(horizontal = if (material2) 16.dp else 24.dp)
                    .padding(bottom = if (material2) 16.dp else 24.dp),
            ) {
                AppSheetTitle(text = aboutTitle)
                if (material2) {
                    Text(
                        text = aboutBody,
                        style = M2SheetBodyStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    Text(
                        text = aboutBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
    val bitmapReady = (model.base ?: model.preview)?.isRecycled == false
    SideEffect {
        onBusy(model.saving || confirmOverwrite)
        onBitmapReady(bitmapReady)
        onLoadFailed(model.loadFailed)
    }
    val editorStyle = LocalThemeStyle.current
    val material2 = editorStyle == ThemeStyle.Material2
    val fluent = editorStyle == ThemeStyle.Fluent
    val usesTopBar = material2 || fluent
    val m2StatusBar = LocalM2Roles.current.statusBar
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .then(
                    if (usesTopBar) {
                        Modifier
                    } else {
                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    },
                ),
        ) {
            if (usesTopBar) {
                AppTopBar(
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    fluentTitle = stringResource(R.string.edit_title),
                    title = {
                        Text(
                            text = stringResource(R.string.edit_title),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    actions = {
                        AppIconButton(
                            onClick = { aboutOpen = true },
                            enabled = !model.saving,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = stringResource(R.string.edit_about),
                            )
                        }
                        AppTextButton(onClick = requestClose, enabled = !model.saving) {
                            Text(text = stringResource(R.string.system_close))
                        }
                    },
                )
            }
            Column(
                modifier = if (usesTopBar) {
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                } else {
                    Modifier.fillMaxSize()
                },
            ) {
            if (!usesTopBar) {
            // D063: the caption that used to sit here explained a promise ("saving keeps the
            // capture info, pixels are already upright") the user cannot act on. It cost a
            // line of canvas on every visit, so it is gone; the promise is now said once, when
            // a save actually happens, and the orientation detail lives behind the info button.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.edit_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = { aboutOpen = true }, enabled = !model.saving) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.edit_about),
                    )
                }
                AppTextButton(onClick = requestClose, enabled = !model.saving) {
                    Text(text = stringResource(R.string.system_close))
                }
            }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // D053: one stage colour for both tools. This used to be
                    // surfaceContainerLowest (white under a light theme), while the crop
                    // tool dims everything outside the frame with 55% black — the same
                    // window showed a white letterbox while brushing and a mid-grey one
                    // while cropping. A fixed dark stage makes the scrim read as "the part
                    // of the picture you are discarding" only, and both tools share it.
                    .background(EditorStageColor)
                    .onSizeChanged { viewSize = it }
                    .onGloballyPositioned { coordinates ->
                        val bounds = coordinates.boundsInRoot()
                        onStageBounds(
                            ViewerRect(bounds.left, bounds.top, bounds.right, bounds.bottom),
                        )
                    },
            ) {
                val shown = model.preview ?: model.base
                when {
                    !showPhoto && !model.loadFailed -> Unit
                    model.loading && shown == null -> {
                        AppLoadingIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    model.loadFailed || shown == null -> {
                        Text(
                            text = stringResource(R.string.edit_load_failed),
                            // The stage is dark in both themes (D053), so the message takes
                            // a light role rather than the page's onSurface.
                            color = EditorStageContent,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(16.dp),
                        )
                    }
                    shown.isRecycled -> Unit
                    !showPhoto -> Unit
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
                                                draft.clear()
                                                if (point != null) draft.add(point)
                                                if (!brushDraftUsesColor(model.brushMode) && !shown.isRecycled) {
                                                    val mode = model.brushMode
                                                    val width = model.brushWidth
                                                    val source = shown
                                                    val generation = ++coverageGeneration[0]
                                                    scope.launch(Dispatchers.Default) {
                                                        val next = brushCoverageBitmap(source, mode, width)
                                                        withContext(Dispatchers.Main.immediate) {
                                                            if (generation == coverageGeneration[0]) replaceCoverage(next)
                                                            else if (next != null && !next.isRecycled) next.recycle()
                                                        }
                                                    }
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
                                                if (point != null) draft.add(point)
                                                change.consume()
                                            },
                                            onDragEnd = {
                                                val points = draft.toList()
                                                draft.clear()
                                                coverageGeneration[0]++
                                                replaceCoverage(null)
                                                if (points.isNotEmpty()) model.addStroke(points)
                                            },
                                            onDragCancel = {
                                                draft.clear()
                                                coverageGeneration[0]++
                                                replaceCoverage(null)
                                            },
                                        )
                                    },
                            )
                        }
                        if (model.saving) {
                            AppLoadingIndicator(modifier = Modifier.align(Alignment.Center))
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
                    // Four rows at the current font tier: the panel still never resizes the
                    // canvas when the tool changes, it only grows with the system font.
                    .height(editorRow() * 4),
            ) {
                // The two panels share the grid, so the swap can fade instead of cutting.
                // Height is fixed above, so neither the canvas nor the photo moves.
                val panelFade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
                val panelScale = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
                AnimatedContent(
                    targetState = model.tool,
                    transitionSpec = {
                        (fadeIn(panelFade) + scaleIn(initialScale = 0.97f, animationSpec = panelScale)) togetherWith
                            fadeOut(panelFade)
                    },
                    label = "editor-tool-panel",
                ) { tool ->
                    when (tool) {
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
                            onReset = {
                                model.crop = NormalizedCrop.Full
                                model.cropAspect = CropAspect.Free
                            },
                            // Returns whether the size was accepted: the sheet stays open on a
                            // bad number so the user can correct it instead of reopening.
                            onResize = {
                                val width = widthText.trim().toIntOrNull()
                                val height = heightText.trim().toIntOrNull()
                                val ok = width != null && height != null && model.applyResize(width, height)
                                if (!ok) {
                                    Toast.makeText(context, invalidSizeMessage, Toast.LENGTH_SHORT).show()
                                }
                                ok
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
            }
            val canSave = model.base != null && !model.saving
            val saveToFolder: () -> Unit = saveToFolder@{
                if (!model.hasEditsToWrite()) {
                    Toast.makeText(context, nothingMessage, Toast.LENGTH_SHORT).show()
                    return@saveToFolder
                }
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
            val saveToOutput: () -> Unit = saveToOutput@{
                val target = outputUri
                if (!model.hasEditsToWrite()) {
                    Toast.makeText(context, nothingMessage, Toast.LENGTH_SHORT).show()
                    return@saveToOutput
                }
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
            val startOverwrite: () -> Unit = startOverwrite@{
                if (!model.hasEditsToWrite()) {
                    Toast.makeText(context, nothingMessage, Toast.LENGTH_SHORT).show()
                    return@startOverwrite
                }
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
                AppIconButton(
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
                    AppIconButton(
                        onClick = { saveMenuOpen = true },
                        enabled = canSave,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = moreLabel,
                        )
                    }
                    val saveRows = buildList {
                        add(Triple(overwriteLabel, Icons.Filled.Save, startOverwrite))
                        add(Triple(saveCopyLabel, Icons.Filled.Folder, { saveToFolder() }))
                        add(Triple(savePickLabel, Icons.AutoMirrored.Filled.DriveFileMove, {
                            if (!model.hasEditsToWrite()) {
                                Toast.makeText(context, nothingMessage, Toast.LENGTH_SHORT).show()
                            } else {
                                createDocument.launch(pickerJpegName(File(path).name))
                            }
                        }))
                        if (outputUri != null) {
                            add(Triple(saveOutputLabel, Icons.Filled.Download, saveToOutput))
                        }
                    }
                    ExpressiveDropdownMenu(
                        expanded = saveMenuOpen,
                        onDismissRequest = { saveMenuOpen = false },
                    ) {
                        ExpressiveMenuGroup(index = 0, count = 1) {
                            saveRows.forEachIndexed { index, (label, icon, action) ->
                                ExpressiveActionItem(
                                    onClick = {
                                        saveMenuOpen = false
                                        action()
                                    },
                                    text = label,
                                    icon = icon,
                                    index = index,
                                    count = saveRows.size,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                AppButton(
                    onClick = { if (outputUri != null) saveToOutput() else saveToFolder() },
                    enabled = canSave,
                ) {
                    Text(text = if (outputUri != null) saveOutputLabel else saveCopyLabel)
                }
            }
            }
        }
    }
    if (material2) {
        Spacer(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(m2StatusBar),
        )
    }
    }
    if (!controlsEnabled) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        }
                    }
                },
        )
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
                AppTextButton(onClick = onClose) {
                    Text(text = stringResource(R.string.system_close))
                }
            }
        }
    }


private suspend fun saveBitmap(
    model: ImageEditorViewModel,
    failedMessage: String,
    savedMessageWithExif: String,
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
    // Said here instead of in a permanent caption: the capture-info promise only matters when
    // a file was actually written.
    Toast.makeText(
        context,
        if (ok) savedMessageWithExif else failedMessage,
        Toast.LENGTH_SHORT,
    ).show()
    return ok
}

/**
 * The editor stage: a fixed dark neutral, not a theme surface (D053).
 *
 * The crop tool dims everything outside the frame with 55% black. On a light stage that
 * turned the letterbox mid-grey while the brush tool kept it white, so switching tools
 * changed the background of the same picture. On a dark stage the dim is only visible on
 * the picture itself — which is the part it is meant to darken — and both tools agree in
 * light and dark themes.
 */
private val EditorStageColor = Color(0xFF16181C)

/** Text that sits directly on [EditorStageColor]. */
private val EditorStageContent = Color(0xE6FFFFFF)

private val EditorControlRow = 48.dp
/** Row height for the current font tier; the panel is four of these (D059). */
@Composable
private fun editorRow(): androidx.compose.ui.unit.Dp =
    org.fossify.gallery.next.ui.editorRowHeight(org.fossify.gallery.next.ui.rememberFontTier())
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
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2FixedTabRow(
            tabs = listOf(
                M2TabItem(
                    label = crop,
                    icon = { EditorToolIcon(R.drawable.photos_ic_crop_18dp) },
                ),
                M2TabItem(
                    label = draw,
                    icon = { EditorToolIcon(R.drawable.photos_ic_gesture_18dp) },
                ),
            ),
            selectedIndex = if (tool == EditorTool.Crop) 0 else 1,
            onSelect = { index -> onTool(if (index == 0) EditorTool.Crop else EditorTool.Draw) },
            modifier = modifier,
        )
        return
    }
    AppButtonGroup(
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
    onReset: () -> Unit,
    onResize: () -> Boolean,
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
    var resizeOpen by remember { mutableStateOf(false) }
    // D055: the panel is four rows on the grid every tool shares (48/48/48/40), so
    // switching tools still never resizes the canvas. The two inline size fields moved
    // into a sheet: they were 40dp boxes with centred text, they pushed the row count to
    // five, and the action row that followed had to scroll horizontally to fit.
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(editorRow()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (LocalThemeStyle.current == ThemeStyle.Material2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    aspectLabels.forEach { (option, label) ->
                        M2ChoiceChip(
                            label = label,
                            selected = aspect == option,
                            onClick = { onAspect(option) },
                            enabled = enabled,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
            AppButtonGroup(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(editorRow()),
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
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(editorRow()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = pixels?.let { "${it.width} × ${it.height} px" } ?: "—",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.weight(1f))
            AppTextButton(onClick = { resizeOpen = true }, enabled = enabled) {
                Text(text = stringResource(R.string.edit_resize_open))
            }
        }
        if (LocalThemeStyle.current == ThemeStyle.Material2) {
            Row(
                modifier = Modifier.fillMaxWidth().height(editorRow()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val actions = listOf(
                    stringResource(R.string.edit_crop_reset) to onReset,
                    stringResource(R.string.edit_rotate) to onRotate,
                    stringResource(R.string.edit_flip_h) to onFlipH,
                    stringResource(R.string.edit_flip_v) to onFlipV,
                )
                actions.forEach { (label, action) ->
                    AppTextButton(
                        onClick = action,
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            AppButton(
                onClick = onApplyCrop,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(EditorActionRow),
            ) {
                Text(text = stringResource(R.string.edit_crop_apply))
            }
        } else {
        Row(
            modifier = Modifier.fillMaxWidth().height(editorRow()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppTextButton(onClick = onReset, enabled = enabled) {
                Text(text = stringResource(R.string.edit_crop_reset))
            }
            Spacer(modifier = Modifier.weight(1f))
            AppTextButton(onClick = onRotate, enabled = enabled) {
                Text(text = stringResource(R.string.edit_rotate))
            }
            AppTextButton(onClick = onFlipH, enabled = enabled) {
                Text(text = stringResource(R.string.edit_flip_h))
            }
            AppTextButton(onClick = onFlipV, enabled = enabled) {
                Text(text = stringResource(R.string.edit_flip_v))
            }
        }
        // One primary action, filled and full width. "Apply crop" used to be the first of
        // four equal text buttons, so the destructive-looking row hid the only step that
        // finishes the job.
        AppFilledTonalButton(
            onClick = onApplyCrop,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(EditorActionRow),
        ) {
            Text(text = stringResource(R.string.edit_crop_apply))
        }
        }
    }
    if (resizeOpen) {
        ResizeSheet(
            widthText = widthText,
            heightText = heightText,
            imageWidth = imageWidth,
            imageHeight = imageHeight,
            onWidth = onWidth,
            onHeight = onHeight,
            onDismiss = { resizeOpen = false },
            onApply = { if (onResize()) resizeOpen = false },
        )
    }
}

/**
 * Output size editor. It owns no size state of its own: the screen keeps the two strings and
 * resets them from the bitmap, so cancelling leaves the fields exactly as they were.
 *
 * The lock mirrors the other field with the source bitmap's aspect ratio, which is what
 * "keep proportions" means before the resize happens — the crop already ran, so the current
 * bitmap's ratio is the one the user is about to stretch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResizeSheet(
    widthText: String,
    heightText: String,
    imageWidth: Int,
    imageHeight: Int,
    onWidth: (String) -> Unit,
    onHeight: (String) -> Unit,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
) {
    var locked by remember { mutableStateOf(true) }
    val aspect = if (imageWidth > 0 && imageHeight > 0) {
        imageWidth.toFloat() / imageHeight.toFloat()
    } else {
        1f
    }
    fun linkFromWidth(text: String) {
        onWidth(text)
        if (!locked) return
        val width = text.trim().toIntOrNull() ?: return
        onHeight((width / aspect).roundToInt().coerceAtLeast(1).toString())
    }
    fun linkFromHeight(text: String) {
        onHeight(text)
        if (!locked) return
        val height = text.trim().toIntOrNull() ?: return
        onWidth((height * aspect).roundToInt().coerceAtLeast(1).toString())
    }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = appSheetShape(),
        containerColor = appSheetContainerColor(MaterialTheme.colorScheme.surfaceContainerLow),
        dragHandle = appSheetDragHandle(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = if (LocalThemeStyle.current == ThemeStyle.Material2) 16.dp else 24.dp)
                .then(
                    if (LocalThemeStyle.current == ThemeStyle.Material2) {
                        Modifier.padding(bottom = 4.dp)
                    } else {
                        Modifier
                    },
                ),
        ) {
            AppSheetTitle(text = stringResource(R.string.edit_resize_title))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppOutlinedTextField(
                    value = widthText,
                    onValueChange = ::linkFromWidth,
                    label = { Text(text = stringResource(R.string.edit_resize_width)) },
                    fluentLabel = stringResource(R.string.edit_resize_width),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                AppOutlinedTextField(
                    value = heightText,
                    onValueChange = ::linkFromHeight,
                    label = { Text(text = stringResource(R.string.edit_resize_height)) },
                    fluentLabel = stringResource(R.string.edit_resize_height),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.edit_resize_lock),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(modifier = Modifier.weight(1f))
                AppSwitch(checked = locked, onCheckedChange = { locked = it })
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppTextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.album_cancel))
                }
                Spacer(modifier = Modifier.width(8.dp))
                AppButton(onClick = onApply) {
                    Text(text = stringResource(R.string.edit_resize_apply))
                }
            }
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
    // Six curated swatches plus the custom entry. Seven 40dp targets fit one row at 360dp
    // without scrolling, so the custom colour stays discoverable (D054).
    val colors = listOf(
        0xFFFFFFFF.toInt(),
        0xFF000000.toInt(),
        0xFFE53935.toInt(),
        0xFFFDD835.toInt(),
        0xFF43A047.toInt(),
        0xFF1E88E5.toInt(),
    )
    val colorActive = mode == BrushMode.Color
    var pickerOpen by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(editorRow()),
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
            modifier = Modifier.fillMaxWidth().height(editorRow()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (LocalThemeStyle.current == ThemeStyle.Material2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    modeLabels.forEach { (option, label) ->
                        M2ChoiceChip(
                            label = label,
                            selected = mode == option,
                            onClick = { onMode(option) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
            AppButtonGroup(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(editorRow()),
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
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(editorRow()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            colors.forEach { swatch ->
                BrushSwatch(
                    argb = swatch,
                    selected = colorActive && swatch == color,
                    enabled = colorActive,
                    onClick = { onColor(swatch) },
                )
            }
            CustomColorSwatch(
                argb = color,
                enabled = colorActive,
                onClick = { pickerOpen = true },
            )
        }
        if (pickerOpen) {
            BrushColorSheet(
                initialArgb = color,
                onDismiss = { pickerOpen = false },
                onPick = onColor,
            )
        }
        // The fourth 40dp slot is intentionally empty for draw: the panel height is
        // shared with crop so switching tools never resizes the canvas.
    }
}

/**
 * One brush colour. Selected is a 2dp primary ring with a check mark in the colour that
 * stays readable on the swatch, so the state does not rest on hue alone (D054).
 */
@Composable
private fun BrushSwatch(
    argb: Int,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val swatchColor = Color(argb)
    val luminance = swatchColor.red * 0.299f + swatchColor.green * 0.587f + swatchColor.blue * 0.114f
    val restingRing = if (luminance > 0.6f) {
        Color.Black.copy(alpha = 0.55f)
    } else {
        Color.White.copy(alpha = 0.9f)
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(
                    if (enabled) swatchColor else swatchColor.copy(alpha = 0.38f),
                    CircleShape,
                )
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else restingRing,
                    shape = CircleShape,
                ),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Color(brushContentOn(argb)),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * The custom-colour entry: the current colour inside a hue ring, which reads as "pick any
 * colour" without a label. Disabled with the rest of the row outside brush-color mode.
 */
@Composable
private fun CustomColorSwatch(
    argb: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val ring = remember {
        Brush.sweepGradient(
            List(13) { index -> Color(hsvToArgb(index * 30f, 1f, 1f)) },
        )
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(
                    if (enabled) Color(argb) else Color(argb).copy(alpha = 0.38f),
                    CircleShape,
                )
                .border(
                    width = 3.dp,
                    brush = if (enabled) ring else SolidColor(Color(argb).copy(alpha = 0.38f)),
                    shape = CircleShape,
                ),
        )
        Icon(
            imageVector = Icons.Filled.Palette,
            contentDescription = stringResource(R.string.edit_brush_custom),
            tint = Color(brushContentOn(argb)),
            modifier = Modifier.size(16.dp),
        )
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
    // The thirds grid fades in while a handle is held and leaves again on release.
    val thirds = remember { Animatable(0f) }
    LaunchedEffect(handle) {
        thirds.animateTo(if (handle != null) 0.3f else 0f, tween(120))
    }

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

        // D055: one hairline frame instead of a heavy border plus four edge tabs. The whole
        // edge is draggable (CropHandle covers all eight), so the tabs only added clutter;
        // the edge that is actually being dragged gets a bar instead.
        drawRect(
            Color.White.copy(alpha = 0.92f),
            topLeft = Offset(left, top),
            size = Size(width, height),
            style = Stroke(width = 1.dp.toPx()),
        )
        // Rule-of-thirds only while a handle is held: the grid is an aiming aid, not part
        // of the resting frame.
        val gridAlpha = thirds.value
        if (gridAlpha > 0.01f) {
            val grid = Color.White.copy(alpha = gridAlpha)
            val gridWidth = 1.dp.toPx()
            for (step in 1..2) {
                val x = left + width * step / 3f
                val y = top + height * step / 3f
                drawLine(grid, Offset(x, top), Offset(x, bottom), gridWidth)
                drawLine(grid, Offset(left, y), Offset(right, y), gridWidth)
            }
        }
        val grabbed = handle
        if (grabbed != null && grabbed != CropHandle.Move) {
            val bar = 3.dp.toPx()
            val inset = 10.dp.toPx()
            val edgeColor = Color.White.copy(alpha = 0.95f)
            when (grabbed) {
                CropHandle.Top ->
                    drawLine(edgeColor, Offset(left + inset, top), Offset(right - inset, top), bar, StrokeCap.Round)
                CropHandle.Bottom ->
                    drawLine(edgeColor, Offset(left + inset, bottom), Offset(right - inset, bottom), bar, StrokeCap.Round)
                CropHandle.Left ->
                    drawLine(edgeColor, Offset(left, top + inset), Offset(left, bottom - inset), bar, StrokeCap.Round)
                CropHandle.Right ->
                    drawLine(edgeColor, Offset(right, top + inset), Offset(right, bottom - inset), bar, StrokeCap.Round)
                else -> Unit
            }
        }

        val alpha = handles.value
        if (alpha <= 0.01f) return@Canvas
        val arm = 14.dp.toPx()
        val stroke = 2.5.dp.toPx()
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(Color.White.copy(alpha = alpha), Offset(x, y), Offset(x + dx * arm, y), stroke, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = alpha), Offset(x, y), Offset(x, y + dy * arm), stroke, StrokeCap.Round)
        }
        corner(left, top, 1f, 1f)
        corner(right, top, -1f, 1f)
        corner(left, bottom, 1f, -1f)
        corner(right, bottom, -1f, -1f)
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
