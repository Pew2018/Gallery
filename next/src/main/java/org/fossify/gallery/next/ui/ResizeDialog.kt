package org.fossify.gallery.next.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.fossify.gallery.next.R

/** Upper bound the file editor accepts; keeping the dialog to it avoids a silent no-op. */
private const val MaxResizeEdge = 8192

/**
 * The box offered when the dialog opens.
 *
 * A source larger than this is pre-filled at [DefaultLongEdge], so the common case — "make it
 * small enough to send" — is one tap. A source already smaller keeps its own size instead of
 * being shown a number the editor cannot reach: it never upscales.
 */
private const val DefaultLongEdge = 1920

/**
 * Output size for a selection (D061).
 *
 * The old dialog asked for one number, "maximum edge", and applied it as `size x size` to
 * every file. That was a box pretending to be a size. Two fields say what the label always
 * meant, and the lock keeps the source ratio while the user types in either one.
 *
 * [sourcePath] is the first still in the selection. Its bounds only seed the fields; each file
 * is fitted into the box on its own aspect ratio, so a portrait and a landscape shot both end
 * up inside the same 1920 x 1440 instead of being stretched to it.
 */
@Composable
fun ResizeDialog(
    sourcePath: String?,
    onDismiss: () -> Unit,
    onApply: (width: Int, height: Int) -> Unit,
) {
    var sourceSize by remember(sourcePath) { mutableStateOf<IntArray?>(null) }
    var measured by remember(sourcePath) { mutableStateOf(false) }
    var widthText by remember(sourcePath) { mutableStateOf("") }
    var heightText by remember(sourcePath) { mutableStateOf("") }
    var locked by remember(sourcePath) { mutableStateOf(true) }
    LaunchedEffect(sourcePath) {
        sourceSize = withContext(Dispatchers.IO) { readImageBounds(sourcePath) }
        measured = true
    }
    // Seeded once measuring finishes — with the source's own size, or with the default box
    // when the file could not be read, so the dialog is never left with two empty fields.
    LaunchedEffect(measured) {
        if (!measured) return@LaunchedEffect
        val size = sourceSize
        val (w, h) = if (size != null) {
            fitWithin(size[0], size[1], DefaultLongEdge)
        } else {
            DefaultLongEdge to DefaultLongEdge
        }
        widthText = w.toString()
        heightText = h.toString()
    }
    val aspect = sourceSize?.let { it[0].toFloat() / it[1].toFloat() }
    fun linkFromWidth(text: String) {
        widthText = text.filter { it.isDigit() }
        if (!locked) return
        val width = widthText.toIntOrNull() ?: return
        val ratio = aspect ?: return
        heightText = (width / ratio).roundToInt().coerceAtLeast(1).toString()
    }
    fun linkFromHeight(text: String) {
        heightText = text.filter { it.isDigit() }
        if (!locked) return
        val height = heightText.toIntOrNull() ?: return
        val ratio = aspect ?: return
        widthText = (height * ratio).roundToInt().coerceAtLeast(1).toString()
    }
    val width = widthText.toIntOrNull()
    val height = heightText.toIntOrNull()
    val valid = width != null && height != null &&
        width in 1..MaxResizeEdge && height in 1..MaxResizeEdge
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.action_resize)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppOutlinedTextField(
                        value = widthText,
                        onValueChange = ::linkFromWidth,
                        label = { Text(text = stringResource(R.string.edit_resize_width)) },
                        fluentLabel = stringResource(R.string.edit_resize_width),
                        singleLine = true,
                        isError = widthText.isNotEmpty() && !valid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    AppOutlinedTextField(
                        value = heightText,
                        onValueChange = ::linkFromHeight,
                        label = { Text(text = stringResource(R.string.edit_resize_height)) },
                        fluentLabel = stringResource(R.string.edit_resize_height),
                        singleLine = true,
                        isError = heightText.isNotEmpty() && !valid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.edit_resize_lock),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    AppSwitch(
                        checked = locked,
                        onCheckedChange = { checked ->
                            locked = checked
                            if (checked) linkFromWidth(widthText)
                        },
                        // Without a measured source there is no ratio to hold.
                        enabled = aspect != null,
                    )
                }
                if (widthText.isNotEmpty() && heightText.isNotEmpty() && !valid) {
                    Text(
                        text = stringResource(R.string.edit_resize_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        },
        confirmButton = {
            AppDialogButton(
                enabled = valid,
                onClick = { if (width != null && height != null) onApply(width, height) },
            ) {
                Text(text = stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            AppDialogButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.album_cancel))
            }
        },
    )
}

/** [w] x [h] scaled down so the long edge is at most [longEdge]; never scaled up. */
private fun fitWithin(w: Int, h: Int, longEdge: Int): Pair<Int, Int> {
    val longest = maxOf(w, h)
    if (longest <= longEdge) return w to h
    val scale = longEdge.toFloat() / longest
    return (w * scale).roundToInt().coerceAtLeast(1) to
        (h * scale).roundToInt().coerceAtLeast(1)
}

/**
 * Pixel bounds of a still, with the EXIF quarter turns applied.
 *
 * `inJustDecodeBounds` reads the header only. The orientation matters: a phone photo is stored
 * landscape and displayed portrait, so without the swap the two fields would open transposed
 * on roughly half the library.
 */
private fun readImageBounds(path: String?): IntArray? {
    if (path == null) return null
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, options)
    if (options.outWidth <= 0 || options.outHeight <= 0) return null
    val quarterTurned = try {
        when (
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        ) {
            ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_ROTATE_270,
            -> true
            else -> false
        }
    } catch (_: Exception) {
        false
    }
    return if (quarterTurned) {
        intArrayOf(options.outHeight, options.outWidth)
    } else {
        intArrayOf(options.outWidth, options.outHeight)
    }
}
