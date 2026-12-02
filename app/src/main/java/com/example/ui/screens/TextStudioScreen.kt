package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.engine.BitmapUtils
import com.example.engine.ExportFormat
import com.example.engine.StudioTextAlign
import com.example.engine.TextLayerItem
import com.example.engine.TextStudioRenderer
import com.example.engine.TextStudioState
import com.example.engine.TextStylePreset
import com.example.ui.components.CheckerboardBackground
import com.example.ui.components.ColorSwatchPickerRow
import com.example.ui.components.CompactSliderRow
import com.example.ui.components.ExportImageDialog
import com.example.ui.components.StudioEditorToolbar
import com.example.ui.components.studioKeyboardShortcuts
import com.example.ui.theme.StudioFontOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun TextStudioScreen(
    state: TextStudioState,
    canUndo: Boolean,
    canRedo: Boolean,
    settings: StudioSettings,
    onOpenMenu: (() -> Unit)?,
    onBack: () -> Unit,
    onUpdate: ((TextStudioState) -> TextStudioState) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onReset: () -> Unit,
    onSendToBannerMaker: () -> Unit,
    onRecordExport: (String, ExportFormat, Int, Int, Long, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var working by remember(state) { mutableStateOf(state) }
    var activeLayerId by remember { mutableStateOf<String?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (isFullscreen) isFullscreen = false else onBack()
    }

    val previewBitmap = remember(working) {
        TextStudioRenderer.render(context, working, width = 760, height = 760)
    }

    val performExport: (String, ExportFormat, Int, Boolean) -> Unit = { name, format, quality, share ->
        scope.launch {
            val fullBmp = withContext(Dispatchers.Default) {
                TextStudioRenderer.render(context, working, width = 1440, height = 1440)
            }
            if (share) {
                BitmapUtils.shareBitmap(context, fullBmp, name, format, quality)
                    .onSuccess { context.startActivity(it) }
                    .onFailure { onShowMessage("Share failed: ${it.localizedMessage}") }
            } else {
                BitmapUtils.saveBitmapToGalleryWithInfo(context, fullBmp, name, format, quality)
                    .onSuccess { info ->
                        onRecordExport(info.fileName, format, info.width, info.height, info.byteSize, info.uri.toString(), "TextStudio")
                        onShowMessage("Typography exported to Gallery")
                    }
                    .onFailure { onShowMessage("Export failed: ${it.localizedMessage}") }
            }
            fullBmp.recycle()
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
            title = "Text Studio",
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
                        if (working.transparentBackground) {
                            CheckerboardBackground(modifier = Modifier.fillMaxSize())
                        }
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "Text Studio preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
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
                        OutlinedTextField(
                            value = working.text,
                            onValueChange = {
                                working = working.copy(text = it)
                                onUpdate { working }
                            },
                            label = { Text("Typography Text") },
                            modifier = Modifier.fillMaxWidth().testTag("text_studio_input")
                        )

                        Button(
                            onClick = {
                                onUpdate { working }
                                onSendToBannerMaker()
                                onShowMessage("Added text layer to Banner Maker")
                            },
                            modifier = Modifier.fillMaxWidth().testTag("send_text_to_banner_button")
                        ) {
                            Icon(Icons.Filled.Send, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Send to Banner Maker")
                        }

                        // Multi-Text Layers Selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Text Layers (${1 + working.extraLayers.size})", style = MaterialTheme.typography.titleSmall)
                            OutlinedButton(
                                onClick = {
                                    val newItem = TextLayerItem(
                                        name = "Subtext ${working.extraLayers.size + 1}",
                                        text = "STUDIO EDITION",
                                        offsetY = (0.20f + working.extraLayers.size * 0.1f).coerceAtMost(0.4f)
                                    )
                                    working = working.copy(extraLayers = working.extraLayers + newItem)
                                    activeLayerId = newItem.id
                                    onUpdate { working }
                                },
                                modifier = Modifier.testTag("text_add_extra_layer_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Add Layer")
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = activeLayerId == null,
                                onClick = { activeLayerId = null },
                                label = { Text("Primary Headline") }
                            )
                            working.extraLayers.forEach { layer ->
                                FilterChip(
                                    selected = activeLayerId == layer.id,
                                    onClick = { activeLayerId = layer.id },
                                    label = { Text(layer.name) }
                                )
                            }
                        }

                        val selectedExtra = working.extraLayers.firstOrNull { it.id == activeLayerId }
                        if (selectedExtra != null) {
                            val updateExtra: ((TextLayerItem) -> TextLayerItem) -> Unit = { fn ->
                                working = working.copy(
                                    extraLayers = working.extraLayers.map {
                                        if (it.id == selectedExtra.id) fn(it) else it
                                    }
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Editing ${selectedExtra.name}", style = MaterialTheme.typography.titleSmall)
                                        Row {
                                            IconButton(onClick = {
                                                updateExtra { it.copy(visible = !it.visible) }
                                                onUpdate { working }
                                            }) {
                                                Icon(
                                                    if (selectedExtra.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                                    contentDescription = "Toggle layer visibility"
                                                )
                                            }
                                            IconButton(onClick = {
                                                val dup = selectedExtra.duplicate()
                                                working = working.copy(extraLayers = working.extraLayers + dup)
                                                activeLayerId = dup.id
                                                onUpdate { working }
                                            }) {
                                                Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate layer")
                                            }
                                            IconButton(onClick = {
                                                working = working.copy(extraLayers = working.extraLayers.filterNot { it.id == selectedExtra.id })
                                                activeLayerId = null
                                                onUpdate { working }
                                            }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete layer", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = selectedExtra.text,
                                        onValueChange = { txt ->
                                            updateExtra { it.copy(text = txt) }
                                            onUpdate { working }
                                        },
                                        label = { Text("Sub-layer Text") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    CompactSliderRow(
                                        label = "Size",
                                        value = selectedExtra.fontSizePx,
                                        valueRange = 20f..160f,
                                        valueDisplay = "${selectedExtra.fontSizePx.roundToInt()}px",
                                        onValueChange = { v -> updateExtra { it.copy(fontSizePx = v) } },
                                        onValueChangeFinished = { onUpdate { working } }
                                    )
                                    CompactSliderRow(
                                        label = "Offset X",
                                        value = selectedExtra.offsetX,
                                        valueRange = -0.45f..0.45f,
                                        valueDisplay = "${(selectedExtra.offsetX * 100).roundToInt()}%",
                                        onValueChange = { v -> updateExtra { it.copy(offsetX = v) } },
                                        onValueChangeFinished = { onUpdate { working } }
                                    )
                                    CompactSliderRow(
                                        label = "Offset Y",
                                        value = selectedExtra.offsetY,
                                        valueRange = -0.45f..0.45f,
                                        valueDisplay = "${(selectedExtra.offsetY * 100).roundToInt()}%",
                                        onValueChange = { v -> updateExtra { it.copy(offsetY = v) } },
                                        onValueChangeFinished = { onUpdate { working } }
                                    )
                                    ColorSwatchPickerRow(
                                        label = "Sub-layer Color",
                                        selectedHex = selectedExtra.textColorHex,
                                        onSelectHex = { hex ->
                                            updateExtra { it.copy(textColorHex = hex) }
                                            onUpdate { working }
                                        }
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Background Pill", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = selectedExtra.textBgEnabled,
                                            onCheckedChange = { en ->
                                                updateExtra { it.copy(textBgEnabled = en) }
                                                onUpdate { working }
                                            }
                                        )
                                    }
                                    if (selectedExtra.textBgEnabled) {
                                        ColorSwatchPickerRow(
                                            label = "Pill Color",
                                            selectedHex = selectedExtra.textBgHex,
                                            onSelectHex = { hex ->
                                                updateExtra { it.copy(textBgHex = hex) }
                                                onUpdate { working }
                                            }
                                        )
                                    }
                                }
                            }
                            HorizontalDivider()
                        }

                        Text("Text Style Presets", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextStylePreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = working.stylePreset == preset,
                                    onClick = {
                                        working = working.applyPreset(preset)
                                        onUpdate { working }
                                    },
                                    label = { Text(preset.label) }
                                )
                            }
                        }

                        Text("Font Family", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StudioFontOption.entries.forEach { font ->
                                FilterChip(
                                    selected = working.fontId == font.id,
                                    onClick = {
                                        working = working.copy(fontId = font.id)
                                        onUpdate { working }
                                    },
                                    label = { Text(font.displayName) }
                                )
                            }
                        }

                        Text("Style & Alignment", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = working.isBold,
                                onClick = { working = working.copy(isBold = !working.isBold); onUpdate { working } },
                                label = { Text("Bold") }
                            )
                            FilterChip(
                                selected = working.isItalic,
                                onClick = { working = working.copy(isItalic = !working.isItalic); onUpdate { working } },
                                label = { Text("Italic") }
                            )
                            FilterChip(
                                selected = working.isUnderline,
                                onClick = { working = working.copy(isUnderline = !working.isUnderline); onUpdate { working } },
                                label = { Text("Underline") }
                            )
                            StudioTextAlign.entries.forEach { al ->
                                FilterChip(
                                    selected = working.alignment == al,
                                    onClick = { working = working.copy(alignment = al); onUpdate { working } },
                                    label = { Text(al.label) }
                                )
                            }
                        }

                        CompactSliderRow(
                            label = "Font Size",
                            value = working.fontSizePx,
                            valueRange = 24f..220f,
                            valueDisplay = "${working.fontSizePx.roundToInt()}px",
                            onValueChange = { working = working.copy(fontSizePx = it) },
                            onValueChangeFinished = { onUpdate { working } }
                        )
                        CompactSliderRow(
                            label = "Letter Spacing",
                            value = working.letterSpacingEm,
                            valueRange = -0.05f..0.45f,
                            valueDisplay = String.format("%.2f em", working.letterSpacingEm),
                            onValueChange = { working = working.copy(letterSpacingEm = it) },
                            onValueChangeFinished = { onUpdate { working } }
                        )
                        CompactSliderRow(
                            label = "Line Spacing",
                            value = working.lineSpacingMult,
                            valueRange = 0.8f..2.2f,
                            valueDisplay = String.format("%.2fx", working.lineSpacingMult),
                            onValueChange = { working = working.copy(lineSpacingMult = it) },
                            onValueChangeFinished = { onUpdate { working } }
                        )
                        CompactSliderRow(
                            label = "Curved Arc Text",
                            value = working.curvatureDeg,
                            valueRange = -180f..180f,
                            valueDisplay = if (kotlin.math.abs(working.curvatureDeg) <= 4f) "Straight" else "${working.curvatureDeg.roundToInt()}°",
                            onValueChange = { working = working.copy(curvatureDeg = it) },
                            onValueChangeFinished = { onUpdate { working } }
                        )
                        CompactSliderRow(
                            label = "Rotation",
                            value = working.rotationDeg,
                            valueRange = -180f..180f,
                            valueDisplay = "${working.rotationDeg.roundToInt()}°",
                            onValueChange = { working = working.copy(rotationDeg = it) },
                            onValueChangeFinished = { onUpdate { working } }
                        )
                        CompactSliderRow(
                            label = "Opacity",
                            value = working.opacity,
                            valueRange = 0.1f..1f,
                            valueDisplay = "${(working.opacity * 100).roundToInt()}%",
                            onValueChange = { working = working.copy(opacity = it) },
                            onValueChangeFinished = { onUpdate { working } }
                        )
                        CompactSliderRow(
                            label = "Position X",
                            value = working.offsetX,
                            valueRange = -0.42f..0.42f,
                            valueDisplay = "${(working.offsetX * 100).roundToInt()}%",
                            onValueChange = { working = working.copy(offsetX = it) },
                            onValueChangeFinished = { onUpdate { working } }
                        )
                        CompactSliderRow(
                            label = "Position Y",
                            value = working.offsetY,
                            valueRange = -0.42f..0.42f,
                            valueDisplay = "${(working.offsetY * 100).roundToInt()}%",
                            onValueChange = { working = working.copy(offsetY = it) },
                            onValueChangeFinished = { onUpdate { working } }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Text Background Box / Pill", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = working.textBgEnabled,
                                onCheckedChange = { working = working.copy(textBgEnabled = it); onUpdate { working } }
                            )
                        }
                        if (working.textBgEnabled) {
                            ColorSwatchPickerRow(
                                label = "Box Color",
                                selectedHex = working.textBgHex,
                                onSelectHex = { working = working.copy(textBgHex = it); onUpdate { working } }
                            )
                            CompactSliderRow(
                                label = "Box Padding",
                                value = working.textBgPaddingPx,
                                valueRange = 8f..72f,
                                valueDisplay = "${working.textBgPaddingPx.roundToInt()}px",
                                onValueChange = { working = working.copy(textBgPaddingPx = it) },
                                onValueChangeFinished = { onUpdate { working } }
                            )
                            CompactSliderRow(
                                label = "Box Corner Radius",
                                value = working.textBgCornerPx,
                                valueRange = 0f..80f,
                                valueDisplay = "${working.textBgCornerPx.roundToInt()}px",
                                onValueChange = { working = working.copy(textBgCornerPx = it) },
                                onValueChangeFinished = { onUpdate { working } }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Text Gradient Fill", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = working.useGradient,
                                onCheckedChange = { working = working.copy(useGradient = it); onUpdate { working } }
                            )
                        }
                        if (working.useGradient) {
                            ColorSwatchPickerRow(
                                label = "Gradient Start",
                                selectedHex = working.gradientStartHex,
                                onSelectHex = { working = working.copy(gradientStartHex = it); onUpdate { working } }
                            )
                            ColorSwatchPickerRow(
                                label = "Gradient End",
                                selectedHex = working.gradientEndHex,
                                onSelectHex = { working = working.copy(gradientEndHex = it); onUpdate { working } }
                            )
                        } else {
                            ColorSwatchPickerRow(
                                label = "Text Color",
                                selectedHex = working.textColorHex,
                                onSelectHex = { working = working.copy(textColorHex = it); onUpdate { working } }
                            )
                        }

                        CompactSliderRow(
                            label = "Text Outline Width",
                            value = working.outlineWidth,
                            valueRange = 0f..16f,
                            valueDisplay = "${working.outlineWidth.roundToInt()}px",
                            onValueChange = { working = working.copy(outlineWidth = it) },
                            onValueChangeFinished = { onUpdate { working } }
                        )
                        if (working.outlineWidth > 0.5f) {
                            ColorSwatchPickerRow(
                                label = "Outline Color",
                                selectedHex = working.outlineColorHex,
                                onSelectHex = { working = working.copy(outlineColorHex = it); onUpdate { working } }
                            )
                        }
                        CompactSliderRow(
                            label = "Text Shadow Blur",
                            value = working.shadowRadius,
                            valueRange = 0f..32f,
                            valueDisplay = "${working.shadowRadius.roundToInt()}px",
                            onValueChange = { working = working.copy(shadowRadius = it) },
                            onValueChangeFinished = { onUpdate { working } }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Transparent PNG Backdrop", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = working.transparentBackground,
                                onCheckedChange = { working = working.copy(transparentBackground = it); onUpdate { working } }
                            )
                        }
                        if (!working.transparentBackground) {
                            ColorSwatchPickerRow(
                                label = "Backdrop Color",
                                selectedHex = working.backdropHex,
                                onSelectHex = { working = working.copy(backdropHex = it); onUpdate { working } }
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
            defaultTitle = "zchilucxs_text",
            defaultFormat = ExportFormat.PNG,
            defaultQuality = settings.defaultExportQuality,
            allowTransparentPng = working.transparentBackground,
            onDismiss = { showExportDialog = false },
            onConfirmSaveToGallery = { name, fmt, q -> performExport(name, fmt, q, false) },
            onConfirmShare = { name, fmt, q -> performExport(name, fmt, q, true) }
        )
    }
}
