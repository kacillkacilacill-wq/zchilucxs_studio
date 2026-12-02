package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.local.SavedPaletteEntity
import com.example.data.local.StudioSettings
import com.example.engine.BitmapUtils
import com.example.engine.ColorEngine
import com.example.engine.ExportFormat
import com.example.engine.PaletteHarmony
import com.example.ui.components.ColorSwatchPickerRow
import com.example.ui.components.CompactSliderRow
import com.example.ui.components.ExportImageDialog
import com.example.ui.components.StudioEditorToolbar
import com.example.ui.components.studioKeyboardShortcuts
import com.example.ui.viewmodel.ColorStudioState
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ColorStudioTab(val label: String) {
    PICKER("Picker"),
    PALETTE("Palette"),
    GRADIENT("Gradient"),
    DUOTONE("Duotone & Overlay")
}

@Composable
fun ColorStudioScreen(
    state: ColorStudioState,
    sampleBitmap: Bitmap?,
    savedPalettes: List<SavedPaletteEntity> = emptyList(),
    canUndo: Boolean,
    canRedo: Boolean,
    settings: StudioSettings,
    onOpenMenu: (() -> Unit)?,
    onBack: () -> Unit,
    onUpdate: ((ColorStudioState) -> ColorStudioState) -> Unit,
    onLoadSampleUri: (Uri, (String) -> Unit) -> Unit,
    onExtractFromPhoto: () -> Unit = {},
    onSavePalette: (String, List<String>, String) -> Unit = { _, _, _ -> },
    onDeletePalette: (String) -> Unit = {},
    onRecordExport: (String, ExportFormat, Int, Int, Long, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onReset: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(ColorStudioTab.PICKER) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var duotonePreview by remember { mutableStateOf<Bitmap?>(null) }

    BackHandler {
        if (isFullscreen) isFullscreen = false else onBack()
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onLoadSampleUri(uri, onShowMessage) }
    )

    val activeColor = remember(state.activeHex) { ColorEngine.parseHex(state.activeHex) }
    val rgb = remember(activeColor) { ColorEngine.toRgb(activeColor) }
    val hsl = remember(activeColor) { ColorEngine.toHsl(activeColor) }
    val paletteColors = remember(activeColor, state.harmony) {
        ColorEngine.generatePalette(activeColor, state.harmony)
    }

    LaunchedEffect(
        sampleBitmap,
        state.duotoneEnabled,
        state.duotoneShadowHex,
        state.duotoneHighlightHex,
        state.overlayEnabled,
        state.overlayHex,
        state.overlayIntensity
    ) {
        val src = sampleBitmap ?: return@LaunchedEffect
        duotonePreview = if (!state.duotoneEnabled && !state.overlayEnabled) {
            src
        } else {
            ColorEngine.applyDuotoneAndOverlay(
                source = src,
                duotoneEnabled = state.duotoneEnabled,
                shadowColor = ColorEngine.parseHex(state.duotoneShadowHex),
                highlightColor = ColorEngine.parseHex(state.duotoneHighlightHex),
                overlayEnabled = state.overlayEnabled,
                overlayColor = ColorEngine.parseHex(state.overlayHex),
                overlayIntensity = state.overlayIntensity
            )
        }
    }

    val performExport: (String, ExportFormat, Int, Boolean) -> Unit = { name, format, quality, share ->
        scope.launch {
            val bmpToExport = when (selectedTab) {
                ColorStudioTab.DUOTONE -> duotonePreview ?: sampleBitmap
                ColorStudioTab.GRADIENT -> {
                    val out = Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(out)
                    val c1 = ColorEngine.parseHex(state.gradientStartHex).toArgb()
                    val c2 = ColorEngine.parseHex(state.gradientEndHex).toArgb()
                    val rad = state.gradientAngleDeg * PI / 180.0
                    val dx = (cos(rad) * 540f).toFloat()
                    val dy = (sin(rad) * 540f).toFloat()
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(540f - dx, 540f - dy, 540f + dx, 540f + dy, c1, c2, Shader.TileMode.CLAMP)
                    }
                    canvas.drawRect(0f, 0f, 1080f, 1080f, paint)
                    out
                }
                else -> {
                    val out = Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(out)
                    val colW = 1080f / paletteColors.size
                    paletteColors.forEachIndexed { idx, col ->
                        val p = Paint().apply { color = col.toArgb() }
                        canvas.drawRect(idx * colW, 0f, (idx + 1) * colW, 1080f, p)
                    }
                    out
                }
            }
            if (bmpToExport == null) {
                onShowMessage("Nothing to export yet.")
            } else {
                if (share) {
                    BitmapUtils.shareBitmap(context, bmpToExport, name, format, quality)
                        .onSuccess { context.startActivity(it) }
                        .onFailure { onShowMessage("Share failed: ${it.localizedMessage}") }
                } else {
                    BitmapUtils.saveBitmapToGalleryWithInfo(context, bmpToExport, name, format, quality)
                        .onSuccess { info ->
                            onRecordExport(info.fileName, format, info.width, info.height, info.byteSize, info.uri.toString(), "ColorStudio")
                            onShowMessage("Exported color asset to Gallery")
                        }
                        .onFailure { onShowMessage("Export failed: ${it.localizedMessage}") }
                }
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
                onZoomIn = { zoom = (zoom + 0.2f).coerceAtMost(2.5f) },
                onZoomOut = { zoom = (zoom - 0.2f).coerceAtLeast(0.6f) },
                onExport = { showExportDialog = true }
            )
    ) {
        StudioEditorToolbar(
            title = "Color Studio",
            canUndo = canUndo,
            canRedo = canRedo,
            zoomLabel = "${(zoom * 100).roundToInt()}%",
            isFullscreen = isFullscreen,
            onOpenMenu = onOpenMenu,
            onUndo = onUndo,
            onRedo = onRedo,
            onZoomIn = { zoom = (zoom + 0.2f).coerceAtMost(2.5f) },
            onZoomOut = { zoom = (zoom - 0.2f).coerceAtLeast(0.6f) },
            onReset = { zoom = 1f; onReset() },
            onToggleFullscreen = { isFullscreen = !isFullscreen },
            onExport = { showExportDialog = true }
        )

        if (!isFullscreen) {
            TabRow(selectedTabIndex = selectedTab.ordinal) {
                ColorStudioTab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = { Text(tab.label, maxLines = 1) }
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                ColorStudioTab.PICKER -> {
                    // Big live swatch card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = activeColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .graphicsLayer(scaleX = zoom, scaleY = zoom)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${state.activeHex.uppercase()} • RGB(${rgb.r}, ${rgb.g}, ${rgb.b})",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(state.activeHex.uppercase()))
                                onShowMessage("Copied ${state.activeHex.uppercase()}")
                            }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy HEX", tint = Color.White)
                            }
                        }
                    }

                    if (!isFullscreen) {
                        Text("Interactive Color Wheel", style = MaterialTheme.typography.titleSmall)
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            InteractiveColorWheel(
                                hueDeg = hsl.h,
                                satPct = hsl.s,
                                lightnessPct = hsl.l,
                                onPickHs = { h, s ->
                                    val c = ColorEngine.fromHsl(h, s, hsl.l.coerceIn(18f, 82f))
                                    onUpdate { it.copy(activeHex = ColorEngine.toHex(c)) }
                                }
                            )
                        }
                        var hexInput by remember(state.activeHex) { mutableStateOf(state.activeHex) }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = hexInput,
                                onValueChange = { hexInput = it },
                                label = { Text("HEX Input") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("color_hex_input")
                            )
                            Button(onClick = {
                                val parsed = ColorEngine.parseHex(hexInput, activeColor)
                                onUpdate { it.copy(activeHex = ColorEngine.toHex(parsed)) }
                            }) {
                                Text("Apply")
                            }
                        }

                        Text("HSL Sliders", style = MaterialTheme.typography.titleSmall)
                        CompactSliderRow(
                            label = "Hue",
                            value = hsl.h,
                            valueRange = 0f..360f,
                            valueDisplay = "${hsl.h.roundToInt()}°",
                            onValueChange = { h ->
                                val c = ColorEngine.fromHsl(h, hsl.s, hsl.l)
                                onUpdate { it.copy(activeHex = ColorEngine.toHex(c)) }
                            }
                        )
                        CompactSliderRow(
                            label = "Saturation",
                            value = hsl.s,
                            valueRange = 0f..100f,
                            valueDisplay = "${hsl.s.roundToInt()}%",
                            onValueChange = { s ->
                                val c = ColorEngine.fromHsl(hsl.h, s, hsl.l)
                                onUpdate { it.copy(activeHex = ColorEngine.toHex(c)) }
                            }
                        )
                        CompactSliderRow(
                            label = "Lightness",
                            value = hsl.l,
                            valueRange = 0f..100f,
                            valueDisplay = "${hsl.l.roundToInt()}%",
                            onValueChange = { l ->
                                val c = ColorEngine.fromHsl(hsl.h, hsl.s, l)
                                onUpdate { it.copy(activeHex = ColorEngine.toHex(c)) }
                            }
                        )

                        Text("RGB Channels", style = MaterialTheme.typography.titleSmall)
                        CompactSliderRow(
                            label = "Red",
                            value = rgb.r.toFloat(),
                            valueRange = 0f..255f,
                            valueDisplay = "${rgb.r}",
                            onValueChange = { r ->
                                val c = ColorEngine.fromRgb(r.roundToInt(), rgb.g, rgb.b)
                                onUpdate { it.copy(activeHex = ColorEngine.toHex(c)) }
                            }
                        )
                        CompactSliderRow(
                            label = "Green",
                            value = rgb.g.toFloat(),
                            valueRange = 0f..255f,
                            valueDisplay = "${rgb.g}",
                            onValueChange = { g ->
                                val c = ColorEngine.fromRgb(rgb.r, g.roundToInt(), rgb.b)
                                onUpdate { it.copy(activeHex = ColorEngine.toHex(c)) }
                            }
                        )
                        CompactSliderRow(
                            label = "Blue",
                            value = rgb.b.toFloat(),
                            valueRange = 0f..255f,
                            valueDisplay = "${rgb.b}",
                            onValueChange = { b ->
                                val c = ColorEngine.fromRgb(rgb.r, rgb.g, b.roundToInt())
                                onUpdate { it.copy(activeHex = ColorEngine.toHex(c)) }
                            }
                        )

                        ColorSwatchPickerRow(
                            label = "Preset Studio Colors",
                            selectedHex = state.activeHex,
                            onSelectHex = { hex -> onUpdate { it.copy(activeHex = hex) } }
                        )
                    }
                }

                ColorStudioTab.PALETTE -> {
                    Text("Harmony Mode", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaletteHarmony.entries.forEach { harm ->
                            FilterChip(
                                selected = state.harmony == harm,
                                onClick = { onUpdate { it.copy(harmony = harm) } },
                                label = { Text(harm.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .graphicsLayer(scaleX = zoom, scaleY = zoom)
                    ) {
                        paletteColors.forEach { col ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .background(col)
                                    .clickable {
                                        val hex = ColorEngine.toHex(col)
                                        clipboard.setText(AnnotatedString(hex))
                                        onUpdate { it.copy(activeHex = hex) }
                                        onShowMessage("Selected & copied $hex")
                                    }
                            )
                        }
                    }

                    paletteColors.forEachIndexed { i, col ->
                        val hex = ColorEngine.toHex(col)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text("Swatch ${i + 1} — $hex", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                                OutlinedButton(onClick = {
                                    clipboard.setText(AnnotatedString(hex))
                                    onShowMessage("Copied $hex")
                                }) {
                                    Text("Copy")
                                }
                            }
                        }
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Extract Palette from Photo", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = {
                            onExtractFromPhoto()
                            onShowMessage("Extracted colors from studio photo")
                        }) {
                            Icon(Icons.Filled.Colorize, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Extract")
                        }
                    }
                    if (state.extractedColors.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(12.dp)),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            state.extractedColors.forEach { hex ->
                                val col = ColorEngine.parseHex(hex)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .background(col)
                                        .clickable {
                                            clipboard.setText(AnnotatedString(hex))
                                            onUpdate { it.copy(activeHex = hex) }
                                            onShowMessage("Picked $hex from photo")
                                        }
                                )
                            }
                        }
                    }

                    var paletteTitle by remember { mutableStateOf("") }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = paletteTitle,
                            onValueChange = { paletteTitle = it },
                            label = { Text("Save Palette Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val hexes = paletteColors.map { ColorEngine.toHex(it) }
                            onSavePalette(paletteTitle.ifBlank { "${state.harmony.label} ${state.activeHex}" }, hexes, state.harmony.label)
                            paletteTitle = ""
                            onShowMessage("Palette saved to local library")
                        }) {
                            Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save")
                        }
                    }

                    if (savedPalettes.isNotEmpty()) {
                        Text("Saved Palettes (${savedPalettes.size})", style = MaterialTheme.typography.titleSmall)
                        savedPalettes.forEach { sp ->
                            val cols = sp.colorsCsv.split(",").filter { it.isNotBlank() }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    cols.firstOrNull()?.let { firstHex ->
                                        onUpdate { st -> st.copy(activeHex = firstHex) }
                                        onShowMessage("Loaded ${sp.name}")
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sp.name, style = MaterialTheme.typography.labelLarge)
                                        Text(sp.harmonyName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            cols.forEach { hex ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .clip(CircleShape)
                                                        .background(ColorEngine.parseHex(hex))
                                                )
                                            }
                                        }
                                    }
                                    IconButton(onClick = { onDeletePalette(sp.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete saved palette", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                ColorStudioTab.GRADIENT -> {
                    val c1 = ColorEngine.parseHex(state.gradientStartHex)
                    val c2 = ColorEngine.parseHex(state.gradientEndHex)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .graphicsLayer(scaleX = zoom, scaleY = zoom)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(listOf(c1, c2)))
                    )
                    if (!isFullscreen) {
                        ColorSwatchPickerRow(
                            label = "Gradient Start",
                            selectedHex = state.gradientStartHex,
                            onSelectHex = { hex -> onUpdate { it.copy(gradientStartHex = hex) } }
                        )
                        ColorSwatchPickerRow(
                            label = "Gradient End",
                            selectedHex = state.gradientEndHex,
                            onSelectHex = { hex -> onUpdate { it.copy(gradientEndHex = hex) } }
                        )
                        CompactSliderRow(
                            label = "Gradient Angle",
                            value = state.gradientAngleDeg,
                            valueRange = 0f..360f,
                            valueDisplay = "${state.gradientAngleDeg.roundToInt()}°",
                            onValueChange = { ang -> onUpdate { it.copy(gradientAngleDeg = ang) } }
                        )
                    }
                }

                ColorStudioTab.DUOTONE -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.33f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                        contentAlignment = Alignment.Center
                    ) {
                        duotonePreview?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Duotone & Overlay preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(scaleX = zoom, scaleY = zoom)
                            )
                        }
                    }

                    if (!isFullscreen) {
                        Button(
                            onClick = {
                                mediaPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Upload Photo for Duotone / Overlay")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Duotone", style = MaterialTheme.typography.titleSmall)
                            Switch(
                                checked = state.duotoneEnabled,
                                onCheckedChange = { onUpdate { st -> st.copy(duotoneEnabled = it) } }
                            )
                        }
                        if (state.duotoneEnabled) {
                            ColorSwatchPickerRow(
                                label = "Shadow Tint",
                                selectedHex = state.duotoneShadowHex,
                                onSelectHex = { hex -> onUpdate { it.copy(duotoneShadowHex = hex) } }
                            )
                            ColorSwatchPickerRow(
                                label = "Highlight Tint",
                                selectedHex = state.duotoneHighlightHex,
                                onSelectHex = { hex -> onUpdate { it.copy(duotoneHighlightHex = hex) } }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Color Overlay", style = MaterialTheme.typography.titleSmall)
                            Switch(
                                checked = state.overlayEnabled,
                                onCheckedChange = { onUpdate { st -> st.copy(overlayEnabled = it) } }
                            )
                        }
                        if (state.overlayEnabled) {
                            ColorSwatchPickerRow(
                                label = "Overlay Color",
                                selectedHex = state.overlayHex,
                                onSelectHex = { hex -> onUpdate { it.copy(overlayHex = hex) } }
                            )
                            CompactSliderRow(
                                label = "Overlay Opacity",
                                value = state.overlayIntensity,
                                valueRange = 0f..0.9f,
                                valueDisplay = "${(state.overlayIntensity * 100).roundToInt()}%",
                                onValueChange = { v -> onUpdate { it.copy(overlayIntensity = v) } }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        ExportImageDialog(
            defaultTitle = "zchilucxs_color_${selectedTab.name.lowercase()}",
            defaultFormat = settings.defaultExportFormat,
            defaultQuality = settings.defaultExportQuality,
            onDismiss = { showExportDialog = false },
            onConfirmSaveToGallery = { name, fmt, q -> performExport(name, fmt, q, false) },
            onConfirmShare = { name, fmt, q -> performExport(name, fmt, q, true) }
        )
    }
}

@Composable
private fun InteractiveColorWheel(
    hueDeg: Float,
    satPct: Float,
    lightnessPct: Float,
    onPickHs: (Float, Float) -> Unit
) {
    val hueColors = remember {
        listOf(
            Color.Red,
            Color.Yellow,
            Color.Green,
            Color.Cyan,
            Color.Blue,
            Color.Magenta,
            Color.Red
        )
    }
    Box(
        modifier = Modifier
            .size(196.dp)
            .clip(CircleShape)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val dx = offset.x - cx
                    val dy = offset.y - cy
                    val r = (minOf(cx, cy)).coerceAtLeast(1f)
                    val angle = ((atan2(dy, dx) * 180.0 / PI).toFloat() + 360f) % 360f
                    val sat = ((hypot(dx, dy) / r) * 100f).coerceIn(0f, 100f)
                    onPickHs(angle, sat)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val dx = change.position.x - cx
                    val dy = change.position.y - cy
                    val r = (minOf(cx, cy)).coerceAtLeast(1f)
                    val angle = ((atan2(dy, dx) * 180.0 / PI).toFloat() + 360f) % 360f
                    val sat = ((hypot(dx, dy) / r) * 100f).coerceIn(0f, 100f)
                    onPickHs(angle, sat)
                }
            }
    ) {
        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                brush = Brush.sweepGradient(hueColors, center),
                radius = radius,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
            val rad = hueDeg * PI / 180.0
            val dist = (satPct / 100f).coerceIn(0f, 1f) * radius
            val px = center.x + (cos(rad) * dist).toFloat()
            val py = center.y + (sin(rad) * dist).toFloat()
            drawCircle(
                color = Color.White,
                radius = 9.dp.toPx(),
                center = Offset(px, py),
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = ColorEngine.fromHsl(hueDeg, satPct, lightnessPct),
                radius = 6.dp.toPx(),
                center = Offset(px, py)
            )
        }
    }
}
