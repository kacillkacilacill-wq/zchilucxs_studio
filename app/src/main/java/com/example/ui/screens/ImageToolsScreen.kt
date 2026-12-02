package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ExportRecordEntity
import com.example.engine.BitmapUtils
import com.example.engine.CropAspect
import com.example.engine.ExportFormat
import com.example.ui.components.CompactSliderRow
import com.example.ui.components.ExportImageDialog
import com.example.ui.components.StudioEditorToolbar
import com.example.ui.components.studioKeyboardShortcuts
import com.example.ui.viewmodel.ImageToolsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun ImageToolsScreen(
    state: ImageToolsState,
    sourceBitmap: Bitmap?,
    exportHistory: List<ExportRecordEntity> = emptyList(),
    batchStatus: Pair<Int, Int>? = null,
    canUndo: Boolean,
    canRedo: Boolean,
    onOpenMenu: (() -> Unit)?,
    onBack: () -> Unit,
    onLoadUri: (Uri, (String) -> Unit) -> Unit,
    onUpdate: ((ImageToolsState) -> ImageToolsState) -> Unit,
    onBatchConvert: (List<Uri>, ExportFormat, Int, Int, (Int, Int) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onRecordExport: (String, ExportFormat, Int, Int, Long, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onClearExportHistory: () -> Unit = {},
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onReset: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var zoom by remember { mutableFloatStateOf(1f) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showCompareOriginal by remember { mutableStateOf(false) }
    var batchScalePercent by remember { mutableIntStateOf(75) }

    BackHandler {
        if (isFullscreen) isFullscreen = false else onBack()
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onLoadUri(uri, onShowMessage) }
    )

    val batchPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                onBatchConvert(uris, state.outputFormat, state.quality, batchScalePercent) { ok, total ->
                    onShowMessage("Batch converted $ok/$total images to ${state.outputFormat.label}")
                }
            }
        }
    )

    val transformedPreview = remember(
        sourceBitmap,
        state.rotateDegrees,
        state.flipHorizontal,
        state.flipVertical,
        state.cropAspect,
        state.cropZoom,
        state.watermarkText,
        state.watermarkOpacity
    ) {
        val src = sourceBitmap ?: return@remember null
        processToolsBitmap(src, state, maxDimension = 1280)
    }

    val performExport: (String, ExportFormat, Int, Boolean) -> Unit = { name, format, quality, share ->
        val src = sourceBitmap
        if (src == null) {
            onShowMessage("Please select an image first.")
        } else {
            scope.launch {
                val outBmp = withContext(Dispatchers.Default) {
                    val processed = processToolsBitmap(src, state, maxDimension = 4096)
                    val w = state.targetWidth.coerceIn(16, 4096)
                    val h = state.targetHeight.coerceIn(16, 4096)
                    val scaled = if (processed.width != w || processed.height != h) {
                        Bitmap.createScaledBitmap(processed, w, h, true)
                    } else processed
                    if (processed != src && processed != scaled) processed.recycle()
                    val finalBmp = if (state.watermarkText.isNotBlank()) {
                        val copy = scaled.copy(Bitmap.Config.ARGB_8888, true)
                        BitmapUtils.applyWatermark(copy, state.watermarkText, state.watermarkOpacity)
                        if (scaled != src) scaled.recycle()
                        copy
                    } else scaled
                    finalBmp
                }
                if (share) {
                    BitmapUtils.shareBitmap(context, outBmp, name, format, quality)
                        .onSuccess { context.startActivity(it) }
                        .onFailure { onShowMessage("Share failed: ${it.localizedMessage}") }
                } else {
                    BitmapUtils.saveBitmapToGalleryWithInfo(context, outBmp, name, format, quality)
                        .onSuccess { info ->
                            onRecordExport(info.fileName, format, info.width, info.height, info.byteSize, info.uri.toString(), "ImageTools")
                            onShowMessage("Saved ${format.label} (${info.width}×${info.height}, ${BitmapUtils.formatBytes(info.byteSize)})")
                        }
                        .onFailure { onShowMessage("Export failed: ${it.localizedMessage}") }
                }
                if (outBmp != src) outBmp.recycle()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .studioKeyboardShortcuts(
                onUndo = onUndo,
                onRedo = onRedo,
                onZoomIn = { zoom = (zoom + 0.2f).coerceAtMost(3f) },
                onZoomOut = { zoom = (zoom - 0.2f).coerceAtLeast(0.5f) },
                onExport = { showExportDialog = true }
            )
    ) {
        StudioEditorToolbar(
            title = "Image Tools",
            canUndo = canUndo,
            canRedo = canRedo,
            zoomLabel = "${(zoom * 100).roundToInt()}%",
            isFullscreen = isFullscreen,
            onOpenMenu = onOpenMenu,
            onUndo = onUndo,
            onRedo = onRedo,
            onZoomIn = { zoom = (zoom + 0.2f).coerceAtMost(3f) },
            onZoomOut = { zoom = (zoom - 0.2f).coerceAtLeast(0.5f) },
            onReset = { zoom = 1f; showCompareOriginal = false; onReset() },
            onToggleFullscreen = { isFullscreen = !isFullscreen },
            onExport = { showExportDialog = true }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.45f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                contentAlignment = Alignment.Center
            ) {
                val shown = if (showCompareOriginal) sourceBitmap else transformedPreview
                shown?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Image tools preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .graphicsLayer(scaleX = zoom, scaleY = zoom)
                    )
                }

                FilterChip(
                    selected = showCompareOriginal,
                    onClick = { showCompareOriginal = !showCompareOriginal },
                    leadingIcon = { Icon(Icons.Filled.Compare, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (showCompareOriginal) "Original" else "Compare") },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                )
            }

            if (!isFullscreen) {
                Button(
                    onClick = {
                        mediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("tools_pick_image_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Select Image from Gallery")
                }

                state.metadata?.let { meta ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Image Information", style = MaterialTheme.typography.titleMedium)
                            InfoLine("File", meta.displayName)
                            InfoLine("Original Size", "${meta.width} × ${meta.height} px (${meta.aspectRatioText})")
                            InfoLine("Source MIME", meta.mimeType)
                            InfoLine("Original File Size", BitmapUtils.formatBytes(meta.fileSizeBytes))
                            InfoLine("Orientation", meta.orientationLabel)
                            meta.cameraModel?.let { InfoLine("Device / EXIF", it) }
                            InfoLine(
                                "Estimated Output",
                                "${BitmapUtils.formatBytes(state.estimatedOutputBytes)} (${state.outputFormat.label})"
                            )
                        }
                    }
                }

                // Format Converter & Compression
                Text("Format Converter (JPG / PNG / WebP)", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExportFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = state.outputFormat == fmt,
                            onClick = { onUpdate { it.copy(outputFormat = fmt) } },
                            label = { Text("Convert to ${fmt.label}") }
                        )
                    }
                }
                if (state.outputFormat != ExportFormat.PNG) {
                    CompactSliderRow(
                        label = "Compressor & Export Quality",
                        value = state.quality.toFloat(),
                        valueRange = 10f..100f,
                        valueDisplay = "${state.quality}%",
                        onValueChange = { q -> onUpdate { it.copy(quality = q.roundToInt()) } }
                    )
                }

                // Crop & Zoom
                Text("Crop Aspect & Zoom", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CropAspect.entries.forEach { aspect ->
                        FilterChip(
                            selected = state.cropAspect == aspect,
                            onClick = { onUpdate { it.copy(cropAspect = aspect) } },
                            label = { Text(aspect.label) }
                        )
                    }
                }
                CompactSliderRow(
                    label = "Crop Zoom",
                    value = state.cropZoom,
                    valueRange = 1f..2.5f,
                    valueDisplay = String.format("%.2fx", state.cropZoom),
                    onValueChange = { z -> onUpdate { it.copy(cropZoom = z) } }
                )

                // Image Resizer
                Text("Image Resizer (px)", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Maintain Aspect Ratio", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = state.lockAspect,
                        onCheckedChange = { lock -> onUpdate { st -> st.copy(lockAspect = lock) } }
                    )
                }
                val aspectRatio = ((sourceBitmap?.width ?: 4).toFloat() / (sourceBitmap?.height ?: 3).coerceAtLeast(1))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    var wText by remember(state.targetWidth) { mutableStateOf(state.targetWidth.toString()) }
                    var hText by remember(state.targetHeight) { mutableStateOf(state.targetHeight.toString()) }
                    OutlinedTextField(
                        value = wText,
                        onValueChange = { raw ->
                            wText = raw.filter { it.isDigit() }
                            val nw = (wText.toIntOrNull() ?: state.targetWidth).coerceIn(16, 4096)
                            val nh = if (state.lockAspect) (nw / aspectRatio).roundToInt().coerceIn(16, 4096) else state.targetHeight
                            onUpdate { it.copy(targetWidth = nw, targetHeight = nh) }
                        },
                        label = { Text("Width") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = hText,
                        onValueChange = { raw ->
                            hText = raw.filter { it.isDigit() }
                            val nh = (hText.toIntOrNull() ?: state.targetHeight).coerceIn(16, 4096)
                            val nw = if (state.lockAspect) (nh * aspectRatio).roundToInt().coerceIn(16, 4096) else state.targetWidth
                            onUpdate { it.copy(targetWidth = nw, targetHeight = nh) }
                        },
                        label = { Text("Height") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.5f to "50%", 0.75f to "75%", 1f to "100%").forEach { (mult, lbl) ->
                        OutlinedButton(
                            onClick = {
                                val bw = sourceBitmap?.width ?: 1080
                                val bh = sourceBitmap?.height ?: 810
                                onUpdate {
                                    it.copy(
                                        targetWidth = (bw * mult).roundToInt().coerceAtLeast(16),
                                        targetHeight = (bh * mult).roundToInt().coerceAtLeast(16)
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(lbl)
                        }
                    }
                }

                // Image Rotator & Flip
                Text("Image Rotator & Flip", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onUpdate { it.copy(rotateDegrees = (it.rotateDegrees + 90) % 360) } },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rotate (${state.rotateDegrees}°)")
                    }
                    OutlinedButton(
                        onClick = { onUpdate { it.copy(flipHorizontal = !it.flipHorizontal) } },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Flip H")
                    }
                    OutlinedButton(
                        onClick = { onUpdate { it.copy(flipVertical = !it.flipVertical) } },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Flip V")
                    }
                }

                // Watermark Stamp
                Text("Watermark Stamp (Optional)", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = state.watermarkText,
                    onValueChange = { txt -> onUpdate { it.copy(watermarkText = txt) } },
                    label = { Text("Watermark Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (state.watermarkText.isNotBlank()) {
                    CompactSliderRow(
                        label = "Watermark Opacity",
                        value = state.watermarkOpacity,
                        valueRange = 0.1f..1f,
                        valueDisplay = "${(state.watermarkOpacity * 100).roundToInt()}%",
                        onValueChange = { op -> onUpdate { it.copy(watermarkOpacity = op) } }
                    )
                }

                Button(
                    onClick = {
                        performExport("zchilucxs_converted", state.outputFormat, state.quality, false)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("tools_quick_convert_export")
                ) {
                    Text("Convert & Save ${state.outputFormat.label} to Gallery")
                }

                HorizontalDivider()

                // Batch Resize & Convert
                Text("Batch Resize & Convert (Multi-Photo)", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(50, 75, 100).forEach { pct ->
                        FilterChip(
                            selected = batchScalePercent == pct,
                            onClick = { batchScalePercent = pct },
                            label = { Text("Scale $pct%") }
                        )
                    }
                }
                if (batchStatus != null) {
                    val (done, total) = batchStatus
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Converting $done of $total…", style = MaterialTheme.typography.labelMedium)
                        LinearProgressIndicator(
                            progress = { if (total > 0) done.toFloat() / total else 0f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            batchPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("tools_batch_convert_button")
                    ) {
                        Icon(Icons.Filled.Collections, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Batch Pick & Convert to ${state.outputFormat.label}")
                    }
                }

                HorizontalDivider()

                // Export History
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent Export History (${exportHistory.size})", style = MaterialTheme.typography.titleMedium)
                    if (exportHistory.isNotEmpty()) {
                        IconButton(onClick = onClearExportHistory) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear export history")
                        }
                    }
                }
                if (exportHistory.isEmpty()) {
                    Text(
                        "No exports recorded yet. Saved files from any editor appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val dateFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
                    exportHistory.take(8).forEach { rec ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.fileName, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "${rec.sourceTool} • ${rec.format} • ${rec.width}×${rec.height} • ${BitmapUtils.formatBytes(rec.byteSize)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    dateFmt.format(Date(rec.exportedAtMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        ExportImageDialog(
            defaultTitle = "zchilucxs_converted",
            defaultFormat = state.outputFormat,
            defaultQuality = state.quality,
            onDismiss = { showExportDialog = false },
            onConfirmSaveToGallery = { name, fmt, q -> performExport(name, fmt, q, false) },
            onConfirmShare = { name, fmt, q -> performExport(name, fmt, q, true) }
        )
    }
}

private fun processToolsBitmap(src: Bitmap, state: ImageToolsState, maxDimension: Int): Bitmap {
    var working = src
    // Apply Crop Aspect + Zoom
    val targetRatio = state.cropAspect.ratio
    val zoom = state.cropZoom.coerceIn(1f, 3f)
    if (targetRatio != null || zoom > 1.01f) {
        val sw = working.width.toFloat()
        val sh = working.height.toFloat()
        val curRatio = sw / sh.coerceAtLeast(1f)
        val (baseW, baseH) = if (targetRatio == null) {
            sw to sh
        } else if (curRatio > targetRatio) {
            (sh * targetRatio) to sh
        } else {
            sw to (sw / targetRatio)
        }
        val cw = (baseW / zoom).roundToInt().coerceIn(8, working.width)
        val ch = (baseH / zoom).roundToInt().coerceIn(8, working.height)
        val cx = ((working.width - cw) / 2).coerceAtLeast(0)
        val cy = ((working.height - ch) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(working, cx, cy, cw, ch)
        if (working != src) working.recycle()
        working = cropped
    }

    val m = Matrix().apply {
        if (state.rotateDegrees != 0) postRotate(state.rotateDegrees.toFloat())
        val sx = if (state.flipHorizontal) -1f else 1f
        val sy = if (state.flipVertical) -1f else 1f
        if (sx != 1f || sy != 1f) postScale(sx, sy)
    }
    if (!m.isIdentity) {
        val rotated = Bitmap.createBitmap(working, 0, 0, working.width, working.height, m, true)
        if (working != src) working.recycle()
        working = rotated
    }

    val longest = maxOf(working.width, working.height)
    if (longest > maxDimension) {
        val ratio = maxDimension.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            working,
            (working.width * ratio).roundToInt().coerceAtLeast(16),
            (working.height * ratio).roundToInt().coerceAtLeast(16),
            true
        )
        if (working != src) working.recycle()
        working = scaled
    }

    if (state.watermarkText.isNotBlank()) {
        val copy = working.copy(Bitmap.Config.ARGB_8888, true)
        BitmapUtils.applyWatermark(copy, state.watermarkText, state.watermarkOpacity)
        if (working != src) working.recycle()
        working = copy
    }
    return working
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium)
    }
}
