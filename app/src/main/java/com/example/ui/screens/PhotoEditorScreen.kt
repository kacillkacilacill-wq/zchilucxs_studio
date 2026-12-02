package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.StudioSettings
import com.example.engine.BitmapUtils
import com.example.engine.CropAspect
import com.example.engine.FilterPreset
import com.example.engine.FrameStyle
import com.example.engine.PhotoAdjustments
import com.example.engine.PhotoProcessor
import com.example.ui.components.ColorSwatchPickerRow
import com.example.ui.components.CompactSliderRow
import com.example.ui.components.ExportImageDialog
import com.example.ui.components.SaveProjectDialog
import com.example.ui.components.StudioEditorToolbar
import com.example.ui.components.studioKeyboardShortcuts
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class PhotoToolTab(val label: String) {
    LIGHT("Light"),
    COLOR("Color"),
    FX("Effects"),
    PRESETS("Presets"),
    TRANSFORM("Transform"),
    FRAME("Frame")
}

@Composable
fun PhotoEditorScreen(
    sourceBitmap: Bitmap?,
    adjustments: PhotoAdjustments,
    canUndo: Boolean,
    canRedo: Boolean,
    settings: StudioSettings,
    isMemberSignedIn: Boolean,
    onOpenMenu: (() -> Unit)?,
    onBack: () -> Unit,
    onLoadPhotoUri: (android.net.Uri, (String) -> Unit) -> Unit,
    onUpdateAdjustments: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onReset: () -> Unit,
    onSaveLocal: (String) -> Unit,
    onSaveCloud: ((String, PhotoAdjustments, Int, Int) -> Unit)?,
    onRecordExport: (String, com.example.engine.ExportFormat, Int, Int, Long, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var workingAdj by remember(adjustments) { mutableStateOf(adjustments) }
    var processedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var showOriginalCompare by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(PhotoToolTab.LIGHT) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (isFullscreen) isFullscreen = false else onBack()
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                onLoadPhotoUri(uri, onShowMessage)
            }
        }
    )

    // Real-time debounced preview render
    LaunchedEffect(sourceBitmap, workingAdj) {
        val src = sourceBitmap ?: return@LaunchedEffect
        isProcessing = true
        delay(35)
        val result = PhotoProcessor.apply(src, workingAdj, isPreview = true)
        processedBitmap = result
        isProcessing = false
    }

    val commitAdj: (PhotoAdjustments) -> Unit = { next ->
        workingAdj = next
        onUpdateAdjustments { next }
    }

    val performExport: (String, com.example.engine.ExportFormat, Int, Boolean) -> Unit =
        { name, format, quality, share ->
            val src = sourceBitmap
            if (src == null) {
                onShowMessage("Please load an image first.")
            } else {
                scope.launch {
                    isProcessing = true
                    val fullRes = PhotoProcessor.apply(src, workingAdj, isPreview = false)
                    if (share) {
                        val res = BitmapUtils.shareBitmap(context, fullRes, name, format, quality)
                        res.onSuccess { intent -> context.startActivity(intent) }
                            .onFailure { onShowMessage("Share failed: ${it.localizedMessage}") }
                    } else {
                        val res = BitmapUtils.saveBitmapToGalleryWithInfo(context, fullRes, name, format, quality)
                        res.onSuccess { info ->
                            onRecordExport(info.fileName, format, info.width, info.height, info.byteSize, info.uri.toString(), "PhotoEditor")
                            onShowMessage("Exported photo (${info.width}×${info.height}) to Pictures/zChiLucxs Studio")
                        }.onFailure { onShowMessage("Export failed: ${it.localizedMessage}") }
                    }
                    if (fullRes != src) fullRes.recycle()
                    isProcessing = false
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
                onZoomIn = { zoom = (zoom + 0.25f).coerceAtMost(4f) },
                onZoomOut = { zoom = (zoom - 0.25f).coerceAtLeast(0.5f) },
                onSave = { showSaveDialog = true },
                onExport = { showExportDialog = true }
            )
    ) {
        StudioEditorToolbar(
            title = "Photo Editor",
            canUndo = canUndo,
            canRedo = canRedo,
            zoomLabel = "${(zoom * 100).roundToInt()}%",
            isFullscreen = isFullscreen,
            onOpenMenu = onOpenMenu,
            onUndo = onUndo,
            onRedo = onRedo,
            onZoomIn = { zoom = (zoom + 0.25f).coerceAtMost(4f) },
            onZoomOut = {
                zoom = (zoom - 0.25f).coerceAtLeast(0.5f)
                if (zoom <= 1f) { panX = 0f; panY = 0f }
            },
            onReset = {
                zoom = 1f; panX = 0f; panY = 0f
                onReset()
            },
            onToggleFullscreen = { isFullscreen = !isFullscreen },
            onSaveProject = { showSaveDialog = true },
            onExport = { showExportDialog = true }
        )

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 780.dp && !isFullscreen

            val previewPane: @Composable (Modifier) -> Unit = { mod ->
                Box(
                    modifier = mod
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                zoom = (zoom * gestureZoom).coerceIn(0.5f, 4f)
                                if (zoom > 1f) {
                                    panX += pan.x
                                    panY += pan.y
                                } else {
                                    panX = 0f
                                    panY = 0f
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val displayBmp = if (showOriginalCompare) sourceBitmap else (processedBitmap ?: sourceBitmap)
                    if (displayBmp != null) {
                        Image(
                            bitmap = displayBmp.asImageBitmap(),
                            contentDescription = "Photo editor preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp)
                                .graphicsLayer(
                                    scaleX = zoom,
                                    scaleY = zoom,
                                    translationX = panX,
                                    translationY = panY
                                )
                        )
                    } else {
                        Text("Tap Upload Photo to begin editing")
                    }

                    // Top-left floating upload & compare buttons
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("photo_upload_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Upload", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (showOriginalCompare) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showOriginalCompare = !showOriginalCompare }
                                .testTag("photo_compare_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Compare, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (showOriginalCompare) "Original" else "Preview",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    if (isProcessing) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                                Text("Rendering…", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            val controlsPane: @Composable (Modifier) -> Unit = { mod ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = mod
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        TabRow(selectedTabIndex = selectedTab.ordinal) {
                            PhotoToolTab.entries.forEach { tab ->
                                Tab(
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab },
                                    text = { Text(tab.label, maxLines = 1) }
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (selectedTab) {
                                PhotoToolTab.LIGHT -> {
                                    CompactSliderRow(
                                        label = "Brightness",
                                        value = workingAdj.brightness,
                                        valueRange = -100f..100f,
                                        valueDisplay = "${workingAdj.brightness.roundToInt()}",
                                        onValueChange = { workingAdj = workingAdj.copy(brightness = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Contrast",
                                        value = workingAdj.contrast,
                                        valueRange = -100f..100f,
                                        valueDisplay = "${workingAdj.contrast.roundToInt()}",
                                        onValueChange = { workingAdj = workingAdj.copy(contrast = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Exposure",
                                        value = workingAdj.exposure,
                                        valueRange = -2f..2f,
                                        valueDisplay = String.format("%.2f EV", workingAdj.exposure),
                                        onValueChange = { workingAdj = workingAdj.copy(exposure = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Highlights",
                                        value = workingAdj.highlights,
                                        valueRange = -100f..100f,
                                        valueDisplay = "${workingAdj.highlights.roundToInt()}",
                                        onValueChange = { workingAdj = workingAdj.copy(highlights = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Shadows",
                                        value = workingAdj.shadows,
                                        valueRange = -100f..100f,
                                        valueDisplay = "${workingAdj.shadows.roundToInt()}",
                                        onValueChange = { workingAdj = workingAdj.copy(shadows = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    Text("Tone Curves", style = MaterialTheme.typography.titleSmall)
                                    CompactSliderRow(
                                        label = "Curve Shadows",
                                        value = workingAdj.curveShadows,
                                        valueRange = -100f..100f,
                                        valueDisplay = "${workingAdj.curveShadows.roundToInt()}",
                                        onValueChange = { workingAdj = workingAdj.copy(curveShadows = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Curve Midtones",
                                        value = workingAdj.curveMidtones,
                                        valueRange = -100f..100f,
                                        valueDisplay = "${workingAdj.curveMidtones.roundToInt()}",
                                        onValueChange = { workingAdj = workingAdj.copy(curveMidtones = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Curve Highlights",
                                        value = workingAdj.curveHighlights,
                                        valueRange = -100f..100f,
                                        valueDisplay = "${workingAdj.curveHighlights.roundToInt()}",
                                        onValueChange = { workingAdj = workingAdj.copy(curveHighlights = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                }
                                PhotoToolTab.COLOR -> {
                                    CompactSliderRow(
                                        label = "Saturation",
                                        value = workingAdj.saturation,
                                        valueRange = 0f..200f,
                                        valueDisplay = "${workingAdj.saturation.roundToInt()}%",
                                        onValueChange = { workingAdj = workingAdj.copy(saturation = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Vibrance",
                                        value = workingAdj.vibrance,
                                        valueRange = -100f..100f,
                                        valueDisplay = "${workingAdj.vibrance.roundToInt()}",
                                        onValueChange = { workingAdj = workingAdj.copy(vibrance = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Temperature",
                                        value = workingAdj.temperature,
                                        valueRange = -100f..100f,
                                        valueDisplay = "${workingAdj.temperature.roundToInt()}",
                                        onValueChange = { workingAdj = workingAdj.copy(temperature = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Tint",
                                        value = workingAdj.tint,
                                        valueRange = -100f..100f,
                                        valueDisplay = "${workingAdj.tint.roundToInt()}",
                                        onValueChange = { workingAdj = workingAdj.copy(tint = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    Text("HSL Shift", style = MaterialTheme.typography.titleSmall)
                                    CompactSliderRow(
                                        label = "Hue Shift",
                                        value = workingAdj.hslHueShift,
                                        valueRange = -180f..180f,
                                        valueDisplay = "${workingAdj.hslHueShift.roundToInt()}°",
                                        onValueChange = { workingAdj = workingAdj.copy(hslHueShift = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "HSL Saturation",
                                        value = workingAdj.hslSaturationShift,
                                        valueRange = -100f..100f,
                                        valueDisplay = "${workingAdj.hslSaturationShift.roundToInt()}",
                                        onValueChange = { workingAdj = workingAdj.copy(hslSaturationShift = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "HSL Lightness",
                                        value = workingAdj.hslLightnessShift,
                                        valueRange = -100f..100f,
                                        valueDisplay = "${workingAdj.hslLightnessShift.roundToInt()}",
                                        onValueChange = { workingAdj = workingAdj.copy(hslLightnessShift = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    ToggleRow("Grayscale", workingAdj.grayscale) {
                                        commitAdj(workingAdj.copy(grayscale = it))
                                    }
                                    ToggleRow("Sepia Tone", workingAdj.sepia) {
                                        commitAdj(workingAdj.copy(sepia = it))
                                    }
                                    ToggleRow("Negative / Invert", workingAdj.negative) {
                                        commitAdj(workingAdj.copy(negative = it))
                                    }
                                    ToggleRow("Duotone Effect", workingAdj.duotoneEnabled) {
                                        commitAdj(workingAdj.copy(duotoneEnabled = it))
                                    }
                                    if (workingAdj.duotoneEnabled) {
                                        ColorSwatchPickerRow(
                                            label = "Duotone Shadow",
                                            selectedHex = workingAdj.duotoneShadowHex,
                                            onSelectHex = { commitAdj(workingAdj.copy(duotoneShadowHex = it)) }
                                        )
                                        ColorSwatchPickerRow(
                                            label = "Duotone Highlight",
                                            selectedHex = workingAdj.duotoneHighlightHex,
                                            onSelectHex = { commitAdj(workingAdj.copy(duotoneHighlightHex = it)) }
                                        )
                                    }
                                }
                                PhotoToolTab.FX -> {
                                    CompactSliderRow(
                                        label = "Sharpness",
                                        value = workingAdj.sharpness,
                                        valueRange = 0f..100f,
                                        valueDisplay = "${workingAdj.sharpness.roundToInt()}%",
                                        onValueChange = { workingAdj = workingAdj.copy(sharpness = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Blur",
                                        value = workingAdj.blur,
                                        valueRange = 0f..25f,
                                        valueDisplay = "${workingAdj.blur.roundToInt()}px",
                                        onValueChange = { workingAdj = workingAdj.copy(blur = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Vignette",
                                        value = workingAdj.vignette,
                                        valueRange = 0f..100f,
                                        valueDisplay = "${workingAdj.vignette.roundToInt()}%",
                                        onValueChange = { workingAdj = workingAdj.copy(vignette = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Film Grain",
                                        value = workingAdj.grain,
                                        valueRange = 0f..100f,
                                        valueDisplay = "${workingAdj.grain.roundToInt()}%",
                                        onValueChange = { workingAdj = workingAdj.copy(grain = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Color Noise",
                                        value = workingAdj.noise,
                                        valueRange = 0f..100f,
                                        valueDisplay = "${workingAdj.noise.roundToInt()}%",
                                        onValueChange = { workingAdj = workingAdj.copy(noise = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Pixelate",
                                        value = workingAdj.pixelate.toFloat(),
                                        valueRange = 1f..40f,
                                        valueDisplay = if (workingAdj.pixelate <= 1) "Off" else "${workingAdj.pixelate}px",
                                        onValueChange = { workingAdj = workingAdj.copy(pixelate = it.roundToInt()) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Master Opacity",
                                        value = workingAdj.masterOpacity,
                                        valueRange = 0.1f..1f,
                                        valueDisplay = "${(workingAdj.masterOpacity * 100).roundToInt()}%",
                                        onValueChange = { workingAdj = workingAdj.copy(masterOpacity = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                }
                                PhotoToolTab.PRESETS -> {
                                    Text("Filter Presets", style = MaterialTheme.typography.titleMedium)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterPreset.entries.forEach { preset ->
                                            FilterChip(
                                                selected = workingAdj.filterPreset == preset,
                                                onClick = { commitAdj(workingAdj.withPreset(preset)) },
                                                label = { Text(preset.label) }
                                            )
                                        }
                                    }
                                }
                                PhotoToolTab.TRANSFORM -> {
                                    Text("Crop Aspect Ratio", style = MaterialTheme.typography.titleMedium)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CropAspect.entries.forEach { aspect ->
                                            FilterChip(
                                                selected = workingAdj.cropAspect == aspect,
                                                onClick = { commitAdj(workingAdj.copy(cropAspect = aspect)) },
                                                label = { Text(aspect.label) }
                                            )
                                        }
                                    }
                                    CompactSliderRow(
                                        label = "Crop Zoom",
                                        value = workingAdj.cropZoom,
                                        valueRange = 1f..2.5f,
                                        valueDisplay = String.format("%.2fx", workingAdj.cropZoom),
                                        onValueChange = { workingAdj = workingAdj.copy(cropZoom = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { commitAdj(workingAdj.copy(quarterTurns = (workingAdj.quarterTurns + 3) % 4)) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.RotateLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("-90°")
                                        }
                                        OutlinedButton(
                                            onClick = { commitAdj(workingAdj.copy(quarterTurns = (workingAdj.quarterTurns + 1) % 4)) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("+90°")
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { commitAdj(workingAdj.copy(flipHorizontal = !workingAdj.flipHorizontal)) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Flip H")
                                        }
                                        OutlinedButton(
                                            onClick = { commitAdj(workingAdj.copy(flipVertical = !workingAdj.flipVertical)) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Flip V")
                                        }
                                    }
                                    CompactSliderRow(
                                        label = "Fine Angle",
                                        value = workingAdj.fineRotation,
                                        valueRange = -45f..45f,
                                        valueDisplay = "${workingAdj.fineRotation.roundToInt()}°",
                                        onValueChange = { workingAdj = workingAdj.copy(fineRotation = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Perspective H",
                                        value = workingAdj.perspectiveH,
                                        valueRange = -0.28f..0.28f,
                                        valueDisplay = String.format("%.2f", workingAdj.perspectiveH),
                                        onValueChange = { workingAdj = workingAdj.copy(perspectiveH = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    CompactSliderRow(
                                        label = "Perspective V",
                                        value = workingAdj.perspectiveV,
                                        valueRange = -0.28f..0.28f,
                                        valueDisplay = String.format("%.2f", workingAdj.perspectiveV),
                                        onValueChange = { workingAdj = workingAdj.copy(perspectiveV = it) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )

                                    var widthInput by remember(workingAdj.resizeWidth) {
                                        mutableStateOf(if (workingAdj.resizeWidth > 0) workingAdj.resizeWidth.toString() else "")
                                    }
                                    var heightInput by remember(workingAdj.resizeHeight) {
                                        mutableStateOf(if (workingAdj.resizeHeight > 0) workingAdj.resizeHeight.toString() else "")
                                    }
                                    Text("Export Resize (Optional px)", style = MaterialTheme.typography.titleSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = widthInput,
                                            onValueChange = {
                                                widthInput = it.filter { c -> c.isDigit() }
                                                commitAdj(workingAdj.copy(resizeWidth = widthInput.toIntOrNull() ?: 0))
                                            },
                                            label = { Text("Width") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = heightInput,
                                            onValueChange = {
                                                heightInput = it.filter { c -> c.isDigit() }
                                                commitAdj(workingAdj.copy(resizeHeight = heightInput.toIntOrNull() ?: 0))
                                            },
                                            label = { Text("Height") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                PhotoToolTab.FRAME -> {
                                    Text("Frame Presets", style = MaterialTheme.typography.titleMedium)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FrameStyle.entries.forEach { style ->
                                            FilterChip(
                                                selected = workingAdj.frameStyle == style,
                                                onClick = { commitAdj(workingAdj.copy(frameStyle = style)) },
                                                label = { Text(style.label) }
                                            )
                                        }
                                    }
                                    CompactSliderRow(
                                        label = "Border Thickness",
                                        value = workingAdj.borderWidth.toFloat(),
                                        valueRange = 0f..48f,
                                        valueDisplay = "${workingAdj.borderWidth}px",
                                        onValueChange = { workingAdj = workingAdj.copy(borderWidth = it.roundToInt()) },
                                        onValueChangeFinished = { commitAdj(workingAdj) }
                                    )
                                    ColorSwatchPickerRow(
                                        label = "Border Color",
                                        selectedHex = workingAdj.borderColorHex,
                                        onSelectHex = { commitAdj(workingAdj.copy(borderColorHex = it)) }
                                    )
                                    Text("Watermark Stamp", style = MaterialTheme.typography.titleSmall)
                                    OutlinedTextField(
                                        value = workingAdj.watermarkText,
                                        onValueChange = { text ->
                                            workingAdj = workingAdj.copy(watermarkText = text)
                                            commitAdj(workingAdj)
                                        },
                                        label = { Text("Watermark Text (Optional)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (workingAdj.watermarkText.isNotBlank()) {
                                        CompactSliderRow(
                                            label = "Watermark Opacity",
                                            value = workingAdj.watermarkOpacity,
                                            valueRange = 0.1f..1f,
                                            valueDisplay = "${(workingAdj.watermarkOpacity * 100).roundToInt()}%",
                                            onValueChange = { workingAdj = workingAdj.copy(watermarkOpacity = it) },
                                            onValueChangeFinished = { commitAdj(workingAdj) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isFullscreen) {
                previewPane(Modifier.fillMaxSize())
            } else if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    previewPane(Modifier.weight(1.25f).fillMaxHeight())
                    controlsPane(Modifier.width(380.dp).fillMaxHeight())
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    previewPane(Modifier.weight(1f).fillMaxWidth())
                    controlsPane(Modifier.weight(1.05f).fillMaxWidth())
                }
            }
        }
    }

    if (showExportDialog) {
        ExportImageDialog(
            defaultTitle = "zchilucxs_photo",
            defaultFormat = settings.defaultExportFormat,
            defaultQuality = settings.defaultExportQuality,
            onDismiss = { showExportDialog = false },
            onConfirmSaveToGallery = { name, fmt, q -> performExport(name, fmt, q, false) },
            onConfirmShare = { name, fmt, q -> performExport(name, fmt, q, true) }
        )
    }

    if (showSaveDialog) {
        SaveProjectDialog(
            defaultTitle = "Photo Edit ${workingAdj.filterPreset.label}",
            isMemberSignedIn = isMemberSignedIn,
            onDismiss = { showSaveDialog = false },
            onSaveLocal = { title ->
                onSaveLocal(title)
                onShowMessage("Saved locally to My Projects")
            },
            onSaveCloud = onSaveCloud?.let { saveCloud ->
                { title ->
                    val w = processedBitmap?.width ?: sourceBitmap?.width ?: 1080
                    val h = processedBitmap?.height ?: sourceBitmap?.height ?: 1080
                    saveCloud(title, workingAdj, w, h)
                }
            }
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
