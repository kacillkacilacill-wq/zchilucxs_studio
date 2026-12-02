package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.data.local.StudioSettings
import com.example.engine.BackgroundMode
import com.example.engine.BackgroundPreset
import com.example.engine.BackgroundRenderer
import com.example.engine.BackgroundStudioState
import com.example.engine.BgGradientType
import com.example.engine.BitmapUtils
import com.example.engine.ExportFormat
import com.example.engine.PatternType
import com.example.engine.TextureType
import com.example.ui.components.CheckerboardBackground
import com.example.ui.components.ColorSwatchPickerRow
import com.example.ui.components.CompactSliderRow
import com.example.ui.components.ExportImageDialog
import com.example.ui.components.StudioEditorToolbar
import com.example.ui.components.studioKeyboardShortcuts
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun BackgroundStudioScreen(
    state: BackgroundStudioState,
    customBitmap: Bitmap?,
    canUndo: Boolean,
    canRedo: Boolean,
    settings: StudioSettings,
    onOpenMenu: (() -> Unit)?,
    onBack: () -> Unit,
    onUpdate: ((BackgroundStudioState) -> BackgroundStudioState) -> Unit,
    onLoadCustomImage: (Uri, (String) -> Unit) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onReset: () -> Unit,
    onRecordExport: (String, ExportFormat, Int, Int, Long, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var working by remember(state) { mutableStateOf(state) }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (isFullscreen) isFullscreen = false else onBack()
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                onLoadCustomImage(uri, onShowMessage)
                working = working.copy(mode = BackgroundMode.IMAGE)
                onUpdate { working }
            }
        }
    )

    LaunchedEffect(working, customBitmap) {
        isRendering = true
        renderedBitmap = BackgroundRenderer.render(working, customBitmap, width = 720, height = 720)
        isRendering = false
    }

    val performExport: (String, ExportFormat, Int, Boolean) -> Unit = { name, format, quality, share ->
        scope.launch {
            isRendering = true
            val fullBmp = BackgroundRenderer.render(working, customBitmap, width = 1440, height = 1440)
            if (share) {
                BitmapUtils.shareBitmap(context, fullBmp, name, format, quality)
                    .onSuccess { context.startActivity(it) }
                    .onFailure { onShowMessage("Share failed: ${it.localizedMessage}") }
            } else {
                BitmapUtils.saveBitmapToGalleryWithInfo(context, fullBmp, name, format, quality)
                    .onSuccess { info ->
                        onRecordExport(info.fileName, format, info.width, info.height, info.byteSize, info.uri.toString(), "BackgroundStudio")
                        onShowMessage("Background exported to Gallery")
                    }
                    .onFailure { onShowMessage("Export failed: ${it.localizedMessage}") }
            }
            fullBmp.recycle()
            isRendering = false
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
            title = "Background Studio",
            canUndo = canUndo,
            canRedo = canRedo,
            zoomLabel = "${(zoom * 100).roundToInt()}%",
            isFullscreen = isFullscreen,
            onOpenMenu = onOpenMenu,
            onUndo = onUndo,
            onRedo = onRedo,
            onZoomIn = { zoom = (zoom + 0.2f).coerceAtMost(3f) },
            onZoomOut = { zoom = (zoom - 0.2f).coerceAtLeast(0.5f) },
            onReset = { zoom = 1f; onReset() },
            onToggleFullscreen = { isFullscreen = !isFullscreen },
            onExport = { showExportDialog = true }
        )

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 800.dp && !isFullscreen

            val previewPane: @Composable (Modifier) -> Unit = { mod ->
                Box(
                    modifier = mod
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer(scaleX = zoom, scaleY = zoom)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        CheckerboardBackground(modifier = Modifier.fillMaxSize())
                        renderedBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Background Studio preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (isRendering) {
                            CircularProgressIndicator(
                                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                            )
                        }
                    }
                }
            }

            val controlsPane: @Composable (Modifier) -> Unit = { mod ->
                Surface(color = MaterialTheme.colorScheme.surface, modifier = mod) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Quick Background Presets", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BackgroundPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        working = working.applyPreset(preset)
                                        onUpdate { working }
                                    },
                                    label = { Text(preset.label) }
                                )
                            }
                        }

                        Text("Background Mode", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BackgroundMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = working.mode == mode,
                                    onClick = {
                                        working = working.copy(mode = mode)
                                        onUpdate { working }
                                    },
                                    label = { Text(mode.label) }
                                )
                            }
                        }

                        when (working.mode) {
                            BackgroundMode.SOLID -> {
                                ColorSwatchPickerRow(
                                    label = "Solid Color",
                                    selectedHex = working.solidHex,
                                    onSelectHex = { working = working.copy(solidHex = it); onUpdate { working } }
                                )
                            }
                            BackgroundMode.GRADIENT -> {
                                Text("Gradient Type", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    BgGradientType.entries.forEach { gt ->
                                        FilterChip(
                                            selected = working.gradientType == gt,
                                            onClick = { working = working.copy(gradientType = gt); onUpdate { working } },
                                            label = { Text(gt.label) }
                                        )
                                    }
                                }
                                ColorSwatchPickerRow(
                                    label = "Start Color",
                                    selectedHex = working.gradientStartHex,
                                    onSelectHex = { working = working.copy(gradientStartHex = it); onUpdate { working } }
                                )
                                ColorSwatchPickerRow(
                                    label = "End Color",
                                    selectedHex = working.gradientEndHex,
                                    onSelectHex = { working = working.copy(gradientEndHex = it); onUpdate { working } }
                                )
                                if (working.gradientType == BgGradientType.LINEAR) {
                                    CompactSliderRow(
                                        label = "Angle",
                                        value = working.gradientAngleDeg,
                                        valueRange = 0f..360f,
                                        valueDisplay = "${working.gradientAngleDeg.roundToInt()}°",
                                        onValueChange = { working = working.copy(gradientAngleDeg = it) },
                                        onValueChangeFinished = { onUpdate { working } }
                                    )
                                }
                            }
                            BackgroundMode.PATTERN -> {
                                Text("Pattern Style", style = MaterialTheme.typography.titleSmall)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PatternType.entries.forEach { pt ->
                                        FilterChip(
                                            selected = working.patternType == pt,
                                            onClick = { working = working.copy(patternType = pt); onUpdate { working } },
                                            label = { Text(pt.label) }
                                        )
                                    }
                                }
                                ColorSwatchPickerRow(
                                    label = "Base Color",
                                    selectedHex = working.patternBgHex,
                                    onSelectHex = { working = working.copy(patternBgHex = it); onUpdate { working } }
                                )
                                ColorSwatchPickerRow(
                                    label = "Pattern Accent",
                                    selectedHex = working.patternFgHex,
                                    onSelectHex = { working = working.copy(patternFgHex = it); onUpdate { working } }
                                )
                                CompactSliderRow(
                                    label = "Pattern Scale",
                                    value = working.patternScale,
                                    valueRange = 0.4f..2.5f,
                                    valueDisplay = String.format("%.1fx", working.patternScale),
                                    onValueChange = { working = working.copy(patternScale = it) },
                                    onValueChangeFinished = { onUpdate { working } }
                                )
                            }
                            BackgroundMode.TEXTURE -> {
                                Text("Texture Generator", style = MaterialTheme.typography.titleSmall)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextureType.entries.forEach { tt ->
                                        FilterChip(
                                            selected = working.textureType == tt,
                                            onClick = { working = working.copy(textureType = tt); onUpdate { working } },
                                            label = { Text(tt.label) }
                                        )
                                    }
                                }
                                ColorSwatchPickerRow(
                                    label = "Texture Base",
                                    selectedHex = working.textureBaseHex,
                                    onSelectHex = { working = working.copy(textureBaseHex = it); onUpdate { working } }
                                )
                                ColorSwatchPickerRow(
                                    label = "Texture Accent",
                                    selectedHex = working.textureAccentHex,
                                    onSelectHex = { working = working.copy(textureAccentHex = it); onUpdate { working } }
                                )
                                CompactSliderRow(
                                    label = "Texture Intensity",
                                    value = working.textureIntensity,
                                    valueRange = 0.1f..1f,
                                    valueDisplay = "${(working.textureIntensity * 100).roundToInt()}%",
                                    onValueChange = { working = working.copy(textureIntensity = it) },
                                    onValueChangeFinished = { onUpdate { working } }
                                )
                            }
                            BackgroundMode.IMAGE -> {
                                Button(
                                    onClick = {
                                        mediaPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("bg_upload_image_button")
                                ) {
                                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Upload Custom Background")
                                }
                                CompactSliderRow(
                                    label = "Image Zoom",
                                    value = working.imageScale,
                                    valueRange = 0.6f..2.5f,
                                    valueDisplay = String.format("%.2fx", working.imageScale),
                                    onValueChange = { working = working.copy(imageScale = it) },
                                    onValueChangeFinished = { onUpdate { working } }
                                )
                                CompactSliderRow(
                                    label = "Image Rotation",
                                    value = working.imageRotationDeg,
                                    valueRange = -180f..180f,
                                    valueDisplay = "${working.imageRotationDeg.roundToInt()}°",
                                    onValueChange = { working = working.copy(imageRotationDeg = it) },
                                    onValueChangeFinished = { onUpdate { working } }
                                )
                                CompactSliderRow(
                                    label = "Offset X",
                                    value = working.imageOffsetX,
                                    valueRange = -0.5f..0.5f,
                                    valueDisplay = "${(working.imageOffsetX * 100).roundToInt()}%",
                                    onValueChange = { working = working.copy(imageOffsetX = it) },
                                    onValueChangeFinished = { onUpdate { working } }
                                )
                                CompactSliderRow(
                                    label = "Offset Y",
                                    value = working.imageOffsetY,
                                    valueRange = -0.5f..0.5f,
                                    valueDisplay = "${(working.imageOffsetY * 100).roundToInt()}%",
                                    onValueChange = { working = working.copy(imageOffsetY = it) },
                                    onValueChangeFinished = { onUpdate { working } }
                                )
                            }
                            BackgroundMode.TRANSPARENT -> {
                                Text(
                                    "Transparent background active. Export as PNG to preserve full alpha transparency.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (working.mode != BackgroundMode.TRANSPARENT) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Color Tint Overlay", style = MaterialTheme.typography.bodyLarge)
                                Switch(
                                    checked = working.overlayEnabled,
                                    onCheckedChange = { working = working.copy(overlayEnabled = it); onUpdate { working } }
                                )
                            }
                            if (working.overlayEnabled) {
                                ColorSwatchPickerRow(
                                    label = "Overlay Tint",
                                    selectedHex = working.overlayHex,
                                    onSelectHex = { working = working.copy(overlayHex = it); onUpdate { working } }
                                )
                                CompactSliderRow(
                                    label = "Overlay Opacity",
                                    value = working.overlayAlpha,
                                    valueRange = 0.05f..0.85f,
                                    valueDisplay = "${(working.overlayAlpha * 100).roundToInt()}%",
                                    onValueChange = { working = working.copy(overlayAlpha = it) },
                                    onValueChangeFinished = { onUpdate { working } }
                                )
                            }
                            CompactSliderRow(
                                label = "Background Blur",
                                value = working.blurRadius.toFloat(),
                                valueRange = 0f..25f,
                                valueDisplay = "${working.blurRadius}px",
                                onValueChange = { working = working.copy(blurRadius = it.roundToInt()) },
                                onValueChangeFinished = { onUpdate { working } }
                            )
                            CompactSliderRow(
                                label = "Opacity Adjustment",
                                value = working.opacity,
                                valueRange = 0.05f..1f,
                                valueDisplay = "${(working.opacity * 100).roundToInt()}%",
                                onValueChange = { working = working.copy(opacity = it) },
                                onValueChangeFinished = { onUpdate { working } }
                            )
                        }
                    }
                }
            }

            if (isFullscreen) {
                previewPane(Modifier.fillMaxSize())
            } else if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    previewPane(Modifier.weight(1.1f).fillMaxHeight())
                    controlsPane(Modifier.width(400.dp).fillMaxHeight())
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    previewPane(Modifier.weight(0.95f).fillMaxWidth())
                    controlsPane(Modifier.weight(1.15f).fillMaxWidth())
                }
            }
        }
    }

    if (showExportDialog) {
        ExportImageDialog(
            defaultTitle = "zchilucxs_background",
            defaultFormat = if (working.mode == BackgroundMode.TRANSPARENT) ExportFormat.PNG else settings.defaultExportFormat,
            defaultQuality = settings.defaultExportQuality,
            allowTransparentPng = working.mode == BackgroundMode.TRANSPARENT || working.opacity < 0.99f,
            onDismiss = { showExportDialog = false },
            onConfirmSaveToGallery = { name, fmt, q -> performExport(name, fmt, q, false) },
            onConfirmShare = { name, fmt, q -> performExport(name, fmt, q, true) }
        )
    }
}
