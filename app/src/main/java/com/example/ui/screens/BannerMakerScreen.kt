package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.ShapeLine
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.local.StudioSettings
import com.example.engine.BannerBgType
import com.example.engine.BannerIconType
import com.example.engine.BannerLayer
import com.example.engine.BannerProjectState
import com.example.engine.BannerRenderer
import com.example.engine.BannerShapeType
import com.example.engine.BannerSnapResult
import com.example.engine.BannerTemplate
import com.example.engine.BgGradientType
import com.example.engine.BitmapUtils
import com.example.engine.CanvasPreset
import com.example.engine.ExportFormat
import com.example.engine.StickerType
import com.example.engine.StudioTextAlign
import com.example.ui.components.ColorSwatchPickerRow
import com.example.ui.components.CompactSliderRow
import com.example.ui.components.ExportImageDialog
import com.example.ui.components.SaveProjectDialog
import com.example.ui.components.StudioEditorToolbar
import com.example.ui.components.studioKeyboardShortcuts
import com.example.ui.theme.StudioFontOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private enum class BannerToolTab(val label: String) {
    ADD("Add"),
    EDIT("Edit"),
    LAYERS("Layers"),
    CANVAS("Canvas"),
    TEMPLATES("Templates")
}

@Composable
fun BannerMakerScreen(
    bannerState: BannerProjectState,
    selectedLayerId: String?,
    snapGuides: BannerSnapResult?,
    bgBitmap: Bitmap?,
    layerBitmaps: Map<String, Bitmap>,
    canUndo: Boolean,
    canRedo: Boolean,
    settings: StudioSettings,
    isMemberSignedIn: Boolean,
    onOpenMenu: (() -> Unit)?,
    onBack: () -> Unit,
    onUpdateBanner: ((BannerProjectState) -> BannerProjectState) -> Unit,
    onBeginGesture: () -> Unit,
    onDragLayerLive: (String, Float, Float) -> Unit,
    onUpdateLayerLive: (String, (BannerLayer) -> BannerLayer) -> Unit,
    onCommitLiveEdit: () -> Unit,
    onSelectLayer: (String?) -> Unit,
    onApplyTemplate: (BannerTemplate) -> Unit,
    onApplyPreset: (CanvasPreset) -> Unit,
    onAddLayer: (BannerLayer) -> Unit,
    onDuplicateSelected: () -> Unit,
    onDeleteLayer: (String) -> Unit,
    onMoveLayerOrder: (String, Int) -> Unit,
    onToggleGroup: (String) -> Unit,
    onAlignAllCenter: () -> Unit,
    onLoadBgImage: (Uri, (String) -> Unit) -> Unit,
    onAddImageLayer: (Uri, String, (String) -> Unit) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onReset: () -> Unit,
    onSaveLocal: (String) -> Unit,
    onSaveCloud: ((String, BannerProjectState) -> Unit)?,
    onRecordExport: (fileName: String, format: ExportFormat, width: Int, height: Int, bytes: Long, uri: String, source: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(BannerToolTab.ADD) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var canvasBoxSize by remember { mutableStateOf(IntSize(600, 600)) }
    var pickMode by remember { mutableStateOf("LAYER_IMAGE") }

    // Stable references inside pointerInput(Unit) so dragging never cancels mid-gesture
    val currentBannerState by rememberUpdatedState(bannerState)
    val currentSelectedLayerId by rememberUpdatedState(selectedLayerId)
    val currentCanvasBoxSize by rememberUpdatedState(canvasBoxSize)

    BackHandler {
        if (isFullscreen) isFullscreen = false else onBack()
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                when (pickMode) {
                    "BG_IMAGE" -> onLoadBgImage(uri, onShowMessage)
                    "LOGO_IMAGE" -> onAddImageLayer(uri, "Logo", onShowMessage)
                    else -> onAddImageLayer(uri, "Uploaded Image", onShowMessage)
                }
            }
        }
    )

    val previewBitmap = remember(
        bannerState,
        bgBitmap,
        layerBitmaps,
        selectedLayerId,
        snapGuides,
        isFullscreen
    ) {
        val aspect = bannerState.activeWidth.toFloat() / bannerState.activeHeight.coerceAtLeast(1)
        val maxDim = 820
        val pw = if (aspect >= 1f) maxDim else (maxDim * aspect).roundToInt().coerceAtLeast(180)
        val ph = if (aspect >= 1f) (maxDim / aspect).roundToInt().coerceAtLeast(180) else maxDim
        BannerRenderer.render(
            context = context,
            state = bannerState,
            targetWidth = pw,
            targetHeight = ph,
            bgBitmap = bgBitmap,
            layerBitmaps = layerBitmaps,
            showEditorGrid = bannerState.showGrid && !isFullscreen,
            selectedLayerId = if (isFullscreen) null else selectedLayerId,
            activeSnapGuides = if (isFullscreen) null else snapGuides
        )
    }

    val selectedLayer = bannerState.layers.firstOrNull { it.id == selectedLayerId }

    val performExport: (String, ExportFormat, Int, Boolean, Int, Int) -> Unit = { name, format, quality, share, wPx, hPx ->
        scope.launch {
            val exportBmp = withContext(Dispatchers.Default) {
                BannerRenderer.render(
                    context = context,
                    state = bannerState,
                    targetWidth = wPx.coerceIn(128, 3072),
                    targetHeight = hPx.coerceIn(128, 3072),
                    bgBitmap = bgBitmap,
                    layerBitmaps = layerBitmaps,
                    showEditorGrid = false,
                    selectedLayerId = null
                )
            }
            if (share) {
                BitmapUtils.shareBitmap(context, exportBmp, name, format, quality)
                    .onSuccess { context.startActivity(it) }
                    .onFailure { onShowMessage("Share failed: ${it.localizedMessage}") }
            } else {
                BitmapUtils.saveBitmapToGalleryWithInfo(context, exportBmp, name, format, quality)
                    .onSuccess { info ->
                        onRecordExport(info.fileName, format, info.width, info.height, info.byteSize, info.uri.toString(), "BannerMaker")
                        onShowMessage("Banner exported (${info.width}×${info.height})")
                    }
                    .onFailure { onShowMessage("Export failed: ${it.localizedMessage}") }
            }
            exportBmp.recycle()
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
                onSave = { showSaveDialog = true },
                onExport = { showExportDialog = true }
            )
    ) {
        StudioEditorToolbar(
            title = "Banner Maker",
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
            onSaveProject = { showSaveDialog = true },
            onExport = { showExportDialog = true }
        )

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 820.dp && !isFullscreen

            val canvasWorkspace: @Composable (Modifier) -> Unit = { mod ->
                Box(
                    modifier = mod
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val ratio = (bannerState.activeWidth.toFloat() / bannerState.activeHeight.coerceAtLeast(1))
                        .coerceIn(0.35f, 2.5f)

                    Box(
                        modifier = Modifier
                            .graphicsLayer(scaleX = zoom, scaleY = zoom)
                            .aspectRatio(ratio)
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                            .onSizeChanged { canvasBoxSize = it }
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val w = currentCanvasBoxSize.width.toFloat().coerceAtLeast(1f)
                                    val h = currentCanvasBoxSize.height.toFloat().coerceAtLeast(1f)
                                    val nx = offset.x / w
                                    val ny = offset.y / h
                                    val hit = currentBannerState.layers.lastOrNull { layer ->
                                        layer.visible &&
                                            abs(nx - layer.x) <= max(layer.widthFraction / 2f, 0.08f) &&
                                            abs(ny - layer.y) <= max(layer.heightFraction / 2f, 0.08f)
                                    }
                                    onSelectLayer(hit?.id)
                                    if (hit != null) selectedTab = BannerToolTab.EDIT
                                }
                            }
                            .pointerInput(Unit) {
                                var draggingLayerId: String? = null
                                detectDragGestures(
                                    onDragStart = { startOffset ->
                                        val w = currentCanvasBoxSize.width.toFloat().coerceAtLeast(1f)
                                        val h = currentCanvasBoxSize.height.toFloat().coerceAtLeast(1f)
                                        val nx = startOffset.x / w
                                        val ny = startOffset.y / h
                                        val layers = currentBannerState.layers
                                        val hit = layers.lastOrNull { layer ->
                                            layer.visible && !layer.locked &&
                                                abs(nx - layer.x) <= max(layer.widthFraction / 2f, 0.08f) &&
                                                abs(ny - layer.y) <= max(layer.heightFraction / 2f, 0.08f)
                                        } ?: layers.firstOrNull { it.id == currentSelectedLayerId && it.visible && !it.locked }
                                        draggingLayerId = hit?.id
                                        if (hit != null) {
                                            onSelectLayer(hit.id)
                                            onBeginGesture()
                                        }
                                    },
                                    onDragEnd = {
                                        if (draggingLayerId != null) {
                                            onCommitLiveEdit()
                                        }
                                        draggingLayerId = null
                                    },
                                    onDragCancel = {
                                        if (draggingLayerId != null) {
                                            onCommitLiveEdit()
                                        }
                                        draggingLayerId = null
                                    }
                                ) { change, dragAmount ->
                                    val activeId = draggingLayerId ?: return@detectDragGestures
                                    change.consume()
                                    val w = currentCanvasBoxSize.width.toFloat().coerceAtLeast(1f)
                                    val h = currentCanvasBoxSize.height.toFloat().coerceAtLeast(1f)
                                    onDragLayerLive(activeId, dragAmount.x / w, dragAmount.y / h)
                                }
                            }
                    ) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "Banner maker canvas",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Size, Grid & Snap quick badges
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                "${bannerState.activeWidth}×${bannerState.activeHeight}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            color = if (bannerState.showGrid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onUpdateBanner { it.copy(showGrid = !it.showGrid) } }
                                .testTag("banner_grid_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.GridOn, contentDescription = "Toggle grid", modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Grid", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Surface(
                            color = if (bannerState.snapToGuides) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onUpdateBanner { it.copy(snapToGuides = !it.snapToGuides) } }
                        ) {
                            Text(
                                "Snap",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            val inspectorPane: @Composable (Modifier) -> Unit = { mod ->
                Surface(color = MaterialTheme.colorScheme.surface, modifier = mod) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        TabRow(selectedTabIndex = selectedTab.ordinal) {
                            BannerToolTab.entries.forEach { tab ->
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
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (selectedTab) {
                                BannerToolTab.ADD -> {
                                    Text("Add Layer Object", style = MaterialTheme.typography.titleMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                onAddLayer(BannerLayer.TextLayer(name = "Headline ${bannerState.layers.size + 1}"))
                                                selectedTab = BannerToolTab.EDIT
                                            },
                                            modifier = Modifier.weight(1f).testTag("banner_add_text")
                                        ) {
                                            Icon(Icons.Filled.TextFields, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Text")
                                        }
                                        Button(
                                            onClick = {
                                                onAddLayer(BannerLayer.ShapeLayer(name = "Shape ${bannerState.layers.size + 1}"))
                                                selectedTab = BannerToolTab.EDIT
                                            },
                                            modifier = Modifier.weight(1f).testTag("banner_add_shape")
                                        ) {
                                            Icon(Icons.Filled.ShapeLine, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Shape")
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                onAddLayer(BannerLayer.IconLayer(name = "Icon ${bannerState.layers.size + 1}"))
                                                selectedTab = BannerToolTab.EDIT
                                            },
                                            modifier = Modifier.weight(1f).testTag("banner_add_icon")
                                        ) {
                                            Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Icon")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                pickMode = "LAYER_IMAGE"
                                                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            modifier = Modifier.weight(1f).testTag("banner_add_image")
                                        ) {
                                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Photo")
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                pickMode = "LOGO_IMAGE"
                                                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            modifier = Modifier.weight(1f).testTag("banner_add_logo")
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Upload Logo")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onAddLayer(BannerLayer.ImageLayer(name = "Sample Photo", imageKey = "sample"))
                                                selectedTab = BannerToolTab.EDIT
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Sample Photo")
                                        }
                                    }

                                    Text("Quick Stickers & Badges", style = MaterialTheme.typography.titleSmall)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        StickerType.entries.forEach { st ->
                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    onAddLayer(
                                                        BannerLayer.StickerLayer(
                                                            name = "Sticker: ${st.label}",
                                                            stickerType = st,
                                                            customLabel = st.badgeText,
                                                            colorHex = st.defaultColorHex
                                                        )
                                                    )
                                                    selectedTab = BannerToolTab.EDIT
                                                },
                                                leadingIcon = {
                                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                                },
                                                label = { Text(st.label) }
                                            )
                                        }
                                    }
                                }

                                BannerToolTab.EDIT -> {
                                    if (selectedLayer == null) {
                                        Text(
                                            "Tap or drag any object on the canvas or pick from Layers to edit.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        BannerLayerEditorPanel(
                                            layer = selectedLayer,
                                            onCommitLayer = { updated ->
                                                onUpdateBanner { st ->
                                                    st.copy(layers = st.layers.map { if (it.id == updated.id) updated else it })
                                                }
                                            },
                                            onLiveLayer = { updated ->
                                                onUpdateLayerLive(updated.id) { updated }
                                            },
                                            onCommitGesture = onCommitLiveEdit,
                                            onToggleGroup = { onToggleGroup(selectedLayer.id) },
                                            onDuplicate = onDuplicateSelected,
                                            onDelete = { onDeleteLayer(selectedLayer.id) }
                                        )
                                    }
                                }

                                BannerToolTab.LAYERS -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Layer Stack (${bannerState.layers.size})",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        if (bannerState.layers.size > 1) {
                                            OutlinedButton(onClick = onAlignAllCenter) {
                                                Text("Align All H")
                                            }
                                        }
                                    }
                                    if (bannerState.layers.isEmpty()) {
                                        Text(
                                            "No layers yet. Add Text, Shapes, Stickers, Icons, or Images.",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        bannerState.layers.asReversed().forEach { layer ->
                                            val isSel = layer.id == selectedLayerId
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { onSelectLayer(layer.id) }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(layer.name, style = MaterialTheme.typography.titleSmall)
                                                        if (layer.groupId != null) {
                                                            Text(
                                                                "Grouped",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                    IconButton(onClick = { onMoveLayerOrder(layer.id, +1) }) {
                                                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                                    }
                                                    IconButton(onClick = { onMoveLayerOrder(layer.id, -1) }) {
                                                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                                    }
                                                    IconButton(onClick = {
                                                        onUpdateBanner { st ->
                                                            st.copy(layers = st.layers.map {
                                                                if (it.id == layer.id) it.copyCommon(visible = !it.visible) else it
                                                            })
                                                        }
                                                    }) {
                                                        Icon(
                                                            if (layer.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                                            contentDescription = "Toggle visibility",
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                    IconButton(onClick = {
                                                        onUpdateBanner { st ->
                                                            st.copy(layers = st.layers.map {
                                                                if (it.id == layer.id) it.copyCommon(locked = !it.locked) else it
                                                            })
                                                        }
                                                    }) {
                                                        Icon(
                                                            if (layer.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                                            contentDescription = "Toggle lock",
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                    IconButton(onClick = { onDeleteLayer(layer.id) }) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "Delete layer", modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                BannerToolTab.CANVAS -> {
                                    Text("Social & Custom Canvas Size", style = MaterialTheme.typography.titleMedium)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CanvasPreset.entries.forEach { preset ->
                                            FilterChip(
                                                selected = bannerState.preset == preset,
                                                onClick = { onApplyPreset(preset) },
                                                label = { Text("${preset.label} (${preset.badge})") }
                                            )
                                        }
                                    }
                                    if (bannerState.preset == CanvasPreset.CUSTOM) {
                                        var cw by remember(bannerState.customWidth) { mutableStateOf(bannerState.customWidth.toString()) }
                                        var ch by remember(bannerState.customHeight) { mutableStateOf(bannerState.customHeight.toString()) }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = cw,
                                                onValueChange = {
                                                    cw = it.filter { c -> c.isDigit() }
                                                    onUpdateBanner { st -> st.copy(customWidth = (cw.toIntOrNull() ?: 1200).coerceIn(256, 4096)) }
                                                },
                                                label = { Text("Width px") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = ch,
                                                onValueChange = {
                                                    ch = it.filter { c -> c.isDigit() }
                                                    onUpdateBanner { st -> st.copy(customHeight = (ch.toIntOrNull() ?: 628).coerceIn(256, 4096)) }
                                                },
                                                label = { Text("Height px") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Text("Canvas Background", style = MaterialTheme.typography.titleMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        BannerBgType.entries.forEach { bgType ->
                                            FilterChip(
                                                selected = bannerState.bgType == bgType,
                                                onClick = { onUpdateBanner { it.copy(bgType = bgType) } },
                                                label = { Text(bgType.label) }
                                            )
                                        }
                                    }
                                    if (bannerState.bgType == BannerBgType.SOLID || bannerState.bgType == BannerBgType.GRADIENT) {
                                        ColorSwatchPickerRow(
                                            label = if (bannerState.bgType == BannerBgType.SOLID) "Background Color" else "Gradient Start",
                                            selectedHex = bannerState.bgColorHex,
                                            onSelectHex = { hex -> onUpdateBanner { it.copy(bgColorHex = hex) } }
                                        )
                                    }
                                    if (bannerState.bgType == BannerBgType.GRADIENT) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            BgGradientType.entries.forEach { gt ->
                                                FilterChip(
                                                    selected = bannerState.bgGradientType == gt,
                                                    onClick = { onUpdateBanner { it.copy(bgGradientType = gt) } },
                                                    label = { Text(gt.label) }
                                                )
                                            }
                                        }
                                        ColorSwatchPickerRow(
                                            label = "Gradient End",
                                            selectedHex = bannerState.bgGradientEndHex,
                                            onSelectHex = { hex -> onUpdateBanner { it.copy(bgGradientEndHex = hex) } }
                                        )
                                        if (bannerState.bgGradientType == BgGradientType.LINEAR) {
                                            CompactSliderRow(
                                                label = "Gradient Angle",
                                                value = bannerState.bgGradientAngle,
                                                valueRange = 0f..360f,
                                                valueDisplay = "${bannerState.bgGradientAngle.roundToInt()}°",
                                                onValueChange = { ang -> onUpdateBanner { it.copy(bgGradientAngle = ang) } }
                                            )
                                        }
                                    }
                                    if (bannerState.bgType == BannerBgType.IMAGE) {
                                        Button(
                                            onClick = {
                                                pickMode = "BG_IMAGE"
                                                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Upload Background Image")
                                        }
                                    }
                                }

                                BannerToolTab.TEMPLATES -> {
                                    Text("Banner & Poster Templates", style = MaterialTheme.typography.titleMedium)
                                    BannerTemplate.entries.forEach { tpl ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onApplyTemplate(tpl) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(tpl.label, style = MaterialTheme.typography.titleSmall)
                                                    Text(
                                                        tpl.subtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text("Apply", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isFullscreen) {
                canvasWorkspace(Modifier.fillMaxSize())
            } else if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    canvasWorkspace(Modifier.weight(1.25f).fillMaxHeight())
                    inspectorPane(Modifier.width(390.dp).fillMaxHeight())
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    canvasWorkspace(Modifier.weight(1f).fillMaxWidth())
                    inspectorPane(Modifier.weight(1.1f).fillMaxWidth())
                }
            }
        }
    }

    if (showExportDialog) {
        ExportImageDialog(
            defaultTitle = "zchilucxs_banner_${bannerState.preset.name.lowercase()}",
            defaultFormat = settings.defaultExportFormat,
            defaultQuality = settings.defaultExportQuality,
            defaultWidth = bannerState.activeWidth,
            defaultHeight = bannerState.activeHeight,
            onDismiss = { showExportDialog = false },
            onConfirmSaveToGallery = { name, fmt, q ->
                performExport(name, fmt, q, false, bannerState.activeWidth, bannerState.activeHeight)
            },
            onConfirmShare = { name, fmt, q ->
                performExport(name, fmt, q, true, bannerState.activeWidth, bannerState.activeHeight)
            },
            onConfirmSaveWithCustomSize = { name, fmt, q, w, h ->
                performExport(name, fmt, q, false, w, h)
            }
        )
    }

    if (showSaveDialog) {
        SaveProjectDialog(
            defaultTitle = "${bannerState.preset.label} Design",
            isMemberSignedIn = isMemberSignedIn,
            onDismiss = { showSaveDialog = false },
            onSaveLocal = { title ->
                onSaveLocal(title)
                onShowMessage("Banner saved locally to My Projects")
            },
            onSaveCloud = onSaveCloud?.let { saveCloud ->
                { title -> saveCloud(title, bannerState) }
            }
        )
    }
}

@Composable
private fun BannerLayerEditorPanel(
    layer: BannerLayer,
    onCommitLayer: (BannerLayer) -> Unit,
    onLiveLayer: (BannerLayer) -> Unit,
    onCommitGesture: () -> Unit,
    onToggleGroup: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Editing: ${layer.name}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Row {
                IconButton(onClick = onToggleGroup) {
                    Icon(
                        Icons.Filled.GroupWork,
                        contentDescription = if (layer.groupId != null) "Ungroup" else "Group with visible layers",
                        tint = if (layer.groupId != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onDuplicate) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate object")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete object", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        Text("Alignment", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(onClick = { onCommitLayer(layer.copyCommon(x = 0.22f)) }) { Text("Left") }
            OutlinedButton(onClick = { onCommitLayer(layer.copyCommon(x = 0.5f)) }) { Text("Center H") }
            OutlinedButton(onClick = { onCommitLayer(layer.copyCommon(x = 0.78f)) }) { Text("Right") }
            OutlinedButton(onClick = { onCommitLayer(layer.copyCommon(y = 0.2f)) }) { Text("Top") }
            OutlinedButton(onClick = { onCommitLayer(layer.copyCommon(y = 0.5f)) }) { Text("Center V") }
            OutlinedButton(onClick = { onCommitLayer(layer.copyCommon(y = 0.8f)) }) { Text("Bottom") }
        }

        when (layer) {
            is BannerLayer.TextLayer -> {
                OutlinedTextField(
                    value = layer.text,
                    onValueChange = { onCommitLayer(layer.copy(text = it)) },
                    label = { Text("Text Content") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Font Family", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioFontOption.entries.forEach { font ->
                        FilterChip(
                            selected = layer.fontId == font.id,
                            onClick = { onCommitLayer(layer.copy(fontId = font.id)) },
                            label = { Text(font.displayName) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = layer.isBold,
                        onClick = { onCommitLayer(layer.copy(isBold = !layer.isBold)) },
                        label = { Text("Bold") }
                    )
                    FilterChip(
                        selected = layer.isItalic,
                        onClick = { onCommitLayer(layer.copy(isItalic = !layer.isItalic)) },
                        label = { Text("Italic") }
                    )
                    StudioTextAlign.entries.forEach { al ->
                        FilterChip(
                            selected = layer.alignment == al,
                            onClick = { onCommitLayer(layer.copy(alignment = al)) },
                            label = { Text(al.label) }
                        )
                    }
                }
                CompactSliderRow(
                    label = "Font Size",
                    value = layer.fontSizePx,
                    valueRange = 20f..160f,
                    valueDisplay = "${layer.fontSizePx.roundToInt()}px",
                    onValueChange = { onLiveLayer(layer.copy(fontSizePx = it)) },
                    onValueChangeFinished = onCommitGesture
                )
                ColorSwatchPickerRow(
                    label = "Text Color",
                    selectedHex = layer.colorHex,
                    onSelectHex = { onCommitLayer(layer.copy(colorHex = it)) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Text Gradient", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = layer.gradientEnabled,
                        onCheckedChange = { onCommitLayer(layer.copy(gradientEnabled = it)) }
                    )
                }
                if (layer.gradientEnabled) {
                    ColorSwatchPickerRow(
                        label = "Gradient End",
                        selectedHex = layer.gradientEndHex,
                        onSelectHex = { onCommitLayer(layer.copy(gradientEndHex = it)) }
                    )
                }
            }

            is BannerLayer.ShapeLayer -> {
                Text("Shape Type", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BannerShapeType.entries.forEach { st ->
                        FilterChip(
                            selected = layer.shapeType == st,
                            onClick = { onCommitLayer(layer.copy(shapeType = st)) },
                            label = { Text(st.label) }
                        )
                    }
                }
                ColorSwatchPickerRow(
                    label = "Fill Color",
                    selectedHex = layer.fillColorHex,
                    onSelectHex = { onCommitLayer(layer.copy(fillColorHex = it)) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Gradient Fill", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = layer.gradientEnabled,
                        onCheckedChange = { onCommitLayer(layer.copy(gradientEnabled = it)) }
                    )
                }
                if (layer.gradientEnabled) {
                    ColorSwatchPickerRow(
                        label = "Gradient End",
                        selectedHex = layer.gradientEndHex,
                        onSelectHex = { onCommitLayer(layer.copy(gradientEndHex = it)) }
                    )
                }
            }

            is BannerLayer.IconLayer -> {
                Text("Icon Symbol", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BannerIconType.entries.forEach { ic ->
                        FilterChip(
                            selected = layer.iconType == ic,
                            onClick = { onCommitLayer(layer.copy(iconType = ic)) },
                            label = { Text("${ic.symbol} ${ic.label}") }
                        )
                    }
                }
                ColorSwatchPickerRow(
                    label = "Icon Color",
                    selectedHex = layer.colorHex,
                    onSelectHex = { onCommitLayer(layer.copy(colorHex = it)) }
                )
            }

            is BannerLayer.ImageLayer -> {
                CompactSliderRow(
                    label = "Corner Radius",
                    value = layer.cornerRadiusPx,
                    valueRange = 0f..120f,
                    valueDisplay = "${layer.cornerRadiusPx.roundToInt()}px",
                    onValueChange = { onLiveLayer(layer.copy(cornerRadiusPx = it)) },
                    onValueChangeFinished = onCommitGesture
                )
                CompactSliderRow(
                    label = "Tint Overlay Opacity",
                    value = layer.overlayAlpha,
                    valueRange = 0f..0.8f,
                    valueDisplay = "${(layer.overlayAlpha * 100).roundToInt()}%",
                    onValueChange = { onLiveLayer(layer.copy(overlayAlpha = it)) },
                    onValueChangeFinished = onCommitGesture
                )
                if (layer.overlayAlpha > 0.02f) {
                    ColorSwatchPickerRow(
                        label = "Overlay Color",
                        selectedHex = layer.overlayHex,
                        onSelectHex = { onCommitLayer(layer.copy(overlayHex = it)) }
                    )
                }
            }

            is BannerLayer.StickerLayer -> {
                OutlinedTextField(
                    value = layer.customLabel,
                    onValueChange = { onCommitLayer(layer.copy(customLabel = it)) },
                    label = { Text("Sticker Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ColorSwatchPickerRow(
                    label = "Badge Color",
                    selectedHex = layer.colorHex,
                    onSelectHex = { onCommitLayer(layer.copy(colorHex = it)) }
                )
                ColorSwatchPickerRow(
                    label = "Badge Text Color",
                    selectedHex = layer.textColorHex,
                    onSelectHex = { onCommitLayer(layer.copy(textColorHex = it)) }
                )
            }
        }

        // Common transform & style controls with live preview + gesture commit
        CompactSliderRow(
            label = "Width (Resize H)",
            value = layer.widthFraction,
            valueRange = 0.08f..1.4f,
            valueDisplay = "${(layer.widthFraction * 100).roundToInt()}%",
            onValueChange = { onLiveLayer(layer.copyCommon(widthFraction = it)) },
            onValueChangeFinished = onCommitGesture
        )
        CompactSliderRow(
            label = "Height (Resize V)",
            value = layer.heightFraction,
            valueRange = 0.02f..1.4f,
            valueDisplay = "${(layer.heightFraction * 100).roundToInt()}%",
            onValueChange = { onLiveLayer(layer.copyCommon(heightFraction = it)) },
            onValueChangeFinished = onCommitGesture
        )
        CompactSliderRow(
            label = "Opacity",
            value = layer.opacity,
            valueRange = 0.05f..1f,
            valueDisplay = "${(layer.opacity * 100).roundToInt()}%",
            onValueChange = { onLiveLayer(layer.copyCommon(opacity = it)) },
            onValueChangeFinished = onCommitGesture
        )
        CompactSliderRow(
            label = "Rotation",
            value = layer.rotation,
            valueRange = -180f..180f,
            valueDisplay = "${layer.rotation.roundToInt()}°",
            onValueChange = { onLiveLayer(layer.copyCommon(rotation = it)) },
            onValueChangeFinished = onCommitGesture
        )
        CompactSliderRow(
            label = "Shadow",
            value = layer.shadowRadius,
            valueRange = 0f..36f,
            valueDisplay = "${layer.shadowRadius.roundToInt()}px",
            onValueChange = { onLiveLayer(layer.copyCommon(shadowRadius = it)) },
            onValueChangeFinished = onCommitGesture
        )
        CompactSliderRow(
            label = "Outline",
            value = layer.outlineWidth,
            valueRange = 0f..16f,
            valueDisplay = "${layer.outlineWidth.roundToInt()}px",
            onValueChange = { onLiveLayer(layer.copyCommon(outlineWidth = it)) },
            onValueChangeFinished = onCommitGesture
        )
        if (layer.outlineWidth > 0.5f) {
            ColorSwatchPickerRow(
                label = "Outline Color",
                selectedHex = layer.outlineColorHex,
                onSelectHex = { onCommitLayer(layer.copyCommon(outlineColorHex = it)) }
            )
        }
    }
}
