package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.cloud.CloudProject
import com.example.data.cloud.ProjectEditorType
import com.example.data.local.ExportRecordEntity
import com.example.data.local.LocalBackupImportResult
import com.example.data.local.LocalBackupManager
import com.example.data.local.LocalProjectDatabase
import com.example.data.local.LocalProjectEntity
import com.example.data.local.SavedPaletteEntity
import com.example.data.local.SettingsRepository
import com.example.data.local.StudioSettings
import com.example.engine.BackgroundStudioState
import com.example.engine.BannerBgType
import com.example.engine.BannerLayer
import com.example.engine.BannerProjectState
import com.example.engine.BannerRenderer
import com.example.engine.BannerSnapResult
import com.example.engine.BannerTemplate
import com.example.engine.BannerTemplates
import com.example.engine.BitmapUtils
import com.example.engine.CanvasPreset
import com.example.engine.ColorEngine
import com.example.engine.CropAspect
import com.example.engine.ExportFormat
import com.example.engine.ImageMetadataInfo
import com.example.engine.PaletteHarmony
import com.example.engine.PhotoAdjustments
import com.example.engine.TextStudioRenderer
import com.example.engine.TextStudioState
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class ColorStudioState(
    val activeHex: String = "#2563EB",
    val harmony: PaletteHarmony = PaletteHarmony.COMPLEMENTARY,
    val gradientStartHex: String = "#0B0F17",
    val gradientEndHex: String = "#2563EB",
    val gradientAngleDeg: Float = 135f,
    val duotoneEnabled: Boolean = false,
    val duotoneShadowHex: String = "#0B0F17",
    val duotoneHighlightHex: String = "#3B82F6",
    val overlayEnabled: Boolean = false,
    val overlayHex: String = "#2563EB",
    val overlayIntensity: Float = 0.35f,
    val extractedColors: List<String> = emptyList()
)

data class ImageToolsState(
    val sourceUri: Uri? = null,
    val metadata: ImageMetadataInfo? = null,
    val outputFormat: ExportFormat = ExportFormat.WEBP,
    val quality: Int = 85,
    val targetWidth: Int = 1080,
    val targetHeight: Int = 810,
    val lockAspect: Boolean = true,
    val rotateDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropAspect: CropAspect = CropAspect.FREE,
    val cropZoom: Float = 1f,
    val watermarkText: String = "",
    val watermarkOpacity: Float = 0.45f,
    val estimatedOutputBytes: Long = 0L
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val db = LocalProjectDatabase.getInstance(application)
    private val settingsRepo = SettingsRepository(application)
    private val localDao = db.projectDao()
    private val paletteDao = db.savedPaletteDao()
    private val exportDao = db.exportRecordDao()

    val settings: StateFlow<StudioSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StudioSettings())

    val allLocalProjects: StateFlow<List<LocalProjectEntity>> = localDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val localProjects: StateFlow<List<LocalProjectEntity>> = localDao.observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val trashProjects: StateFlow<List<LocalProjectEntity>> = allLocalProjects
        .map { list -> list.filter { it.isDeleted } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val savedPalettes: StateFlow<List<SavedPaletteEntity>> = paletteDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val exportHistory: StateFlow<List<ExportRecordEntity>> = exportDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- Photo Editor State ---
    private val photoHistory = CanvasSnapshotManager(PhotoAdjustments())
    private val _photoAdjustments = MutableStateFlow(PhotoAdjustments())
    val photoAdjustments = _photoAdjustments.asStateFlow()
    private val _photoCanUndo = MutableStateFlow(false)
    val photoCanUndo = _photoCanUndo.asStateFlow()
    private val _photoCanRedo = MutableStateFlow(false)
    val photoCanRedo = _photoCanRedo.asStateFlow()
    private val _photoSourceBitmap = MutableStateFlow<Bitmap?>(null)
    val photoSourceBitmap = _photoSourceBitmap.asStateFlow()
    private val _photoSourceUri = MutableStateFlow<Uri?>(null)
    val photoSourceUri = _photoSourceUri.asStateFlow()
    private val _activePhotoProjectId = MutableStateFlow<String?>(null)
    val activePhotoProjectId = _activePhotoProjectId.asStateFlow()

    // --- Banner Maker State (Snapshot Manager prevents null/cancelled drag state bugs) ---
    private val bannerHistory = CanvasSnapshotManager(BannerProjectState())
    private val _bannerState = MutableStateFlow(BannerProjectState())
    val bannerState = _bannerState.asStateFlow()
    private val _bannerCanUndo = MutableStateFlow(false)
    val bannerCanUndo = _bannerCanUndo.asStateFlow()
    private val _bannerCanRedo = MutableStateFlow(false)
    val bannerCanRedo = _bannerCanRedo.asStateFlow()
    private val _selectedBannerLayerId = MutableStateFlow<String?>(
        _bannerState.value.layers.lastOrNull()?.id
    )
    val selectedBannerLayerId = _selectedBannerLayerId.asStateFlow()
    private val _bannerSnapGuides = MutableStateFlow<BannerSnapResult?>(null)
    val bannerSnapGuides = _bannerSnapGuides.asStateFlow()
    private val _bannerBgBitmap = MutableStateFlow<Bitmap?>(null)
    val bannerBgBitmap = _bannerBgBitmap.asStateFlow()
    private val _bannerLayerBitmaps = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val bannerLayerBitmaps = _bannerLayerBitmaps.asStateFlow()
    private val _activeBannerProjectId = MutableStateFlow<String?>(null)
    val activeBannerProjectId = _activeBannerProjectId.asStateFlow()

    // --- Text Studio State ---
    private val textHistory = CanvasSnapshotManager(TextStudioState())
    private val _textState = MutableStateFlow(TextStudioState())
    val textState = _textState.asStateFlow()
    private val _textCanUndo = MutableStateFlow(false)
    val textCanUndo = _textCanUndo.asStateFlow()
    private val _textCanRedo = MutableStateFlow(false)
    val textCanRedo = _textCanRedo.asStateFlow()

    // --- Background Studio State ---
    private val bgHistory = CanvasSnapshotManager(BackgroundStudioState())
    private val _bgState = MutableStateFlow(BackgroundStudioState())
    val bgState = _bgState.asStateFlow()
    private val _bgCanUndo = MutableStateFlow(false)
    val bgCanUndo = _bgCanUndo.asStateFlow()
    private val _bgCanRedo = MutableStateFlow(false)
    val bgCanRedo = _bgCanRedo.asStateFlow()
    private val _bgCustomBitmap = MutableStateFlow<Bitmap?>(null)
    val bgCustomBitmap = _bgCustomBitmap.asStateFlow()

    // --- Color Studio State ---
    private val colorHistory = CanvasSnapshotManager(ColorStudioState())
    private val _colorState = MutableStateFlow(ColorStudioState())
    val colorState = _colorState.asStateFlow()
    private val _colorCanUndo = MutableStateFlow(false)
    val colorCanUndo = _colorCanUndo.asStateFlow()
    private val _colorCanRedo = MutableStateFlow(false)
    val colorCanRedo = _colorCanRedo.asStateFlow()
    private val _colorSampleBitmap = MutableStateFlow<Bitmap?>(null)
    val colorSampleBitmap = _colorSampleBitmap.asStateFlow()

    // --- Image Tools State ---
    private val toolsHistory = CanvasSnapshotManager(ImageToolsState())
    private val _imageToolsState = MutableStateFlow(ImageToolsState())
    val imageToolsState = _imageToolsState.asStateFlow()
    private val _toolsCanUndo = MutableStateFlow(false)
    val toolsCanUndo = _toolsCanUndo.asStateFlow()
    private val _toolsCanRedo = MutableStateFlow(false)
    val toolsCanRedo = _toolsCanRedo.asStateFlow()
    private val _toolsSourceBitmap = MutableStateFlow<Bitmap?>(null)
    val toolsSourceBitmap = _toolsSourceBitmap.asStateFlow()
    private val _batchStatus = MutableStateFlow<Pair<Int, Int>?>(null)
    val batchStatus = _batchStatus.asStateFlow()

    init {
        viewModelScope.launch {
            val sample = BitmapUtils.decodeDrawableBitmap(application, R.drawable.img_sample_editorial, 1280)
            _photoSourceBitmap.value = sample
            _colorSampleBitmap.value = sample
            _toolsSourceBitmap.value = sample
            sample?.let { bmp ->
                _bannerLayerBitmaps.value = mapOf("sample" to bmp)
                val extracted = ColorEngine.extractPaletteFromBitmap(bmp, 5).map { ColorEngine.toHex(it) }
                val colorInit = _colorState.value.copy(extractedColors = extracted)
                colorHistory.reset(colorInit)
                _colorState.value = colorInit

                val initialBytes = BitmapUtils.estimateCompressedSize(bmp, ExportFormat.WEBP, 85)
                val initTools = _imageToolsState.value.copy(
                    targetWidth = bmp.width,
                    targetHeight = bmp.height,
                    estimatedOutputBytes = initialBytes,
                    metadata = ImageMetadataInfo(
                        width = bmp.width,
                        height = bmp.height,
                        fileSizeBytes = initialBytes,
                        mimeType = "image/jpeg",
                        displayName = "studio_editorial_sample.jpg",
                        orientationLabel = "Normal (0°)",
                        cameraModel = "zChiLucxs Sample Asset"
                    )
                )
                toolsHistory.reset(initTools)
                _imageToolsState.value = initTools
            }

            val initialSettings = settingsRepo.settingsFlow.first()
            if (initialSettings.autosaveEnabled) {
                if (initialSettings.autosavePhotoJson.isNotBlank()) {
                    val restored = PhotoAdjustments.fromJson(initialSettings.autosavePhotoJson)
                    photoHistory.reset(restored)
                    _photoAdjustments.value = restored
                }
                if (initialSettings.autosaveBannerJson.isNotBlank()) {
                    val restored = BannerProjectState.fromJson(initialSettings.autosaveBannerJson)
                    bannerHistory.reset(restored)
                    _bannerState.value = restored
                    _selectedBannerLayerId.value = restored.layers.lastOrNull()?.id
                }
            }
        }
    }

    // --- Photo Editor Actions ---
    fun updatePhotoAdjustments(transform: (PhotoAdjustments) -> PhotoAdjustments) {
        val next = photoHistory.pushImmediate(transform)
        _photoAdjustments.value = next
        _photoCanUndo.value = photoHistory.canUndo
        _photoCanRedo.value = photoHistory.canRedo
        if (settings.value.autosaveEnabled) {
            viewModelScope.launch { settingsRepo.saveAutosavePhoto(next.toJson()) }
        }
    }

    fun undoPhoto() {
        _photoAdjustments.value = photoHistory.undo()
        _photoCanUndo.value = photoHistory.canUndo
        _photoCanRedo.value = photoHistory.canRedo
    }

    fun redoPhoto() {
        _photoAdjustments.value = photoHistory.redo()
        _photoCanUndo.value = photoHistory.canUndo
        _photoCanRedo.value = photoHistory.canRedo
    }

    fun resetPhoto() {
        val fresh = photoHistory.pushImmediate { PhotoAdjustments() }
        _photoAdjustments.value = fresh
        _photoCanUndo.value = photoHistory.canUndo
        _photoCanRedo.value = photoHistory.canRedo
    }

    fun loadPhotoFromUri(uri: Uri, onError: (String) -> Unit) {
        viewModelScope.launch {
            val bmp = BitmapUtils.decodeSampledBitmapFromUri(getApplication(), uri, 1600)
            if (bmp != null) {
                _photoSourceBitmap.value = bmp
                _photoSourceUri.value = uri
            } else {
                onError("Unsupported or unreadable image file.")
            }
        }
    }

    // --- Banner Maker Actions ---
    fun updateBanner(transform: (BannerProjectState) -> BannerProjectState) {
        val next = bannerHistory.pushImmediate(transform)
        _bannerState.value = next
        reconcileBannerSelection(next)
        syncBannerHistoryFlags()
        if (settings.value.autosaveEnabled) {
            viewModelScope.launch { settingsRepo.saveAutosaveBanner(next.toJson()) }
        }
    }

    fun beginBannerGesture() {
        bannerHistory.beginGesture()
    }

    fun dragBannerLayerLive(layerId: String, deltaNormX: Float, deltaNormY: Float) {
        val snapSource = _bannerState.value
        val activeBefore = snapSource.layers.firstOrNull { it.id == layerId } ?: return
        if (activeBefore.locked) return
        bannerHistory.beginGesture()

        val snapResult = BannerRenderer.computeSnapPosition(
            rawX = activeBefore.x + deltaNormX,
            rawY = activeBefore.y + deltaNormY,
            activeLayerId = layerId,
            allLayers = snapSource.layers,
            snapEnabled = snapSource.snapToGuides
        )
        _bannerSnapGuides.value = snapResult

        val dxApplied = snapResult.x - activeBefore.x
        val dyApplied = snapResult.y - activeBefore.y
        val groupId = activeBefore.groupId

        _bannerState.value = bannerHistory.updateLive { current ->
            val updatedLayers = current.layers.map { layer ->
                when {
                    layer.id == layerId -> layer.copyCommon(x = snapResult.x, y = snapResult.y)
                    groupId != null && layer.groupId == groupId && !layer.locked -> layer.copyCommon(
                        x = (layer.x + dxApplied).coerceIn(0.02f, 0.98f),
                        y = (layer.y + dyApplied).coerceIn(0.02f, 0.98f)
                    )
                    else -> layer
                }
            }
            current.copy(layers = updatedLayers)
        }
    }

    fun updateBannerLayerLive(layerId: String, transform: (BannerLayer) -> BannerLayer) {
        bannerHistory.beginGesture()
        _bannerState.value = bannerHistory.updateLive { current ->
            val updatedLayers = current.layers.map { if (it.id == layerId) transform(it) else it }
            current.copy(layers = updatedLayers)
        }
    }

    fun commitBannerLiveEdit() {
        _bannerSnapGuides.value = null
        val committed = bannerHistory.commitGestureSnapshot()
        _bannerState.value = committed
        reconcileBannerSelection(committed)
        syncBannerHistoryFlags()
        if (settings.value.autosaveEnabled) {
            viewModelScope.launch { settingsRepo.saveAutosaveBanner(committed.toJson()) }
        }
    }

    fun cancelBannerLiveEdit() {
        _bannerSnapGuides.value = null
        val reverted = bannerHistory.cancelGesture()
        _bannerState.value = reverted
        reconcileBannerSelection(reverted)
        syncBannerHistoryFlags()
    }

    fun selectBannerLayer(id: String?) {
        _selectedBannerLayerId.value = if (id == null) null else _bannerState.value.layers.firstOrNull { it.id == id }?.id
    }

    fun applyBannerTemplate(template: BannerTemplate) {
        _bannerSnapGuides.value = null
        val templated = bannerHistory.pushImmediate { BannerTemplates.create(template) }
        _bannerState.value = templated
        _selectedBannerLayerId.value = templated.layers.lastOrNull()?.id
        syncBannerHistoryFlags()
        if (settings.value.autosaveEnabled) {
            viewModelScope.launch { settingsRepo.saveAutosaveBanner(templated.toJson()) }
        }
    }

    fun createNewBlankBannerProject() {
        _activeBannerProjectId.value = null
        applyBannerTemplate(BannerTemplate.BLANK)
    }

    fun applyCanvasPreset(preset: CanvasPreset) {
        updateBanner { it.copy(preset = preset) }
    }

    fun addBannerLayer(layer: BannerLayer) {
        updateBanner { it.copy(layers = it.layers + layer) }
        _selectedBannerLayerId.value = layer.id
    }

    fun duplicateSelectedBannerLayer() {
        val selId = _selectedBannerLayerId.value ?: return
        val target = _bannerState.value.layers.firstOrNull { it.id == selId } ?: return
        val copy = target.duplicate()
        addBannerLayer(copy)
    }

    fun deleteBannerLayer(layerId: String) {
        _bannerSnapGuides.value = null
        updateBanner { state ->
            val remaining = state.layers.filterNot { it.id == layerId }
            if (_selectedBannerLayerId.value == layerId) {
                _selectedBannerLayerId.value = remaining.lastOrNull()?.id
            }
            state.copy(layers = remaining)
        }
    }

    fun moveBannerLayerOrder(layerId: String, delta: Int) {
        updateBanner { state ->
            val list = state.layers.toMutableList()
            val idx = list.indexOfFirst { it.id == layerId }
            if (idx < 0) return@updateBanner state
            val newIdx = (idx + delta).coerceIn(0, list.lastIndex)
            if (newIdx == idx) return@updateBanner state
            val item = list.removeAt(idx)
            list.add(newIdx, item)
            state.copy(layers = list)
        }
    }

    fun toggleLayerGroupWithNeighbors(layerId: String) {
        updateBanner { state ->
            val target = state.layers.firstOrNull { it.id == layerId } ?: return@updateBanner state
            val nextGroupId = if (target.groupId != null) null else "grp_${UUID.randomUUID().toString().take(6)}"
            val updated = if (nextGroupId == null) {
                state.layers.map { if (it.groupId == target.groupId) it.copyCommon(groupId = null) else it }
            } else {
                // Group selected layer with all other unlocked visible layers
                state.layers.map { if (it.visible && !it.locked) it.copyCommon(groupId = nextGroupId) else it }
            }
            state.copy(layers = updated)
        }
    }

    fun alignAllLayersCenter() {
        updateBanner { state ->
            state.copy(layers = state.layers.map { if (!it.locked) it.copyCommon(x = 0.5f) else it })
        }
    }

    fun loadBannerBgImage(uri: Uri, onError: (String) -> Unit) {
        viewModelScope.launch {
            val bmp = BitmapUtils.decodeSampledBitmapFromUri(getApplication(), uri, 1600)
            if (bmp != null) {
                _bannerBgBitmap.value = bmp
                updateBanner { it.copy(bgType = BannerBgType.IMAGE) }
            } else {
                onError("Failed to load background image.")
            }
        }
    }

    fun addBannerImageLayer(uri: Uri, label: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            val bmp = BitmapUtils.decodeSampledBitmapFromUri(getApplication(), uri, 1200)
            if (bmp != null) {
                val key = uri.toString()
                _bannerLayerBitmaps.value = _bannerLayerBitmaps.value + (key to bmp)
                val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
                val wf = 0.45f
                val hf = (wf / aspect).coerceIn(0.12f, 0.7f)
                addBannerLayer(
                    BannerLayer.ImageLayer(
                        name = label,
                        widthFraction = wf,
                        heightFraction = hf,
                        imageKey = key
                    )
                )
            } else {
                onError("Unsupported image format.")
            }
        }
    }

    fun undoBanner() {
        _bannerSnapGuides.value = null
        val restored = bannerHistory.undo()
        _bannerState.value = restored
        reconcileBannerSelection(restored)
        syncBannerHistoryFlags()
    }

    fun redoBanner() {
        _bannerSnapGuides.value = null
        val restored = bannerHistory.redo()
        _bannerState.value = restored
        reconcileBannerSelection(restored)
        syncBannerHistoryFlags()
    }

    fun resetBanner() {
        _bannerSnapGuides.value = null
        val fresh = bannerHistory.pushImmediate { BannerTemplates.create(BannerTemplate.BLANK) }
        _bannerState.value = fresh
        _selectedBannerLayerId.value = null
        syncBannerHistoryFlags()
    }

    private fun reconcileBannerSelection(state: BannerProjectState) {
        val sel = _selectedBannerLayerId.value
        if (sel != null && state.layers.none { it.id == sel }) {
            _selectedBannerLayerId.value = state.layers.lastOrNull()?.id
        }
    }

    private fun syncBannerHistoryFlags() {
        _bannerCanUndo.value = bannerHistory.canUndo
        _bannerCanRedo.value = bannerHistory.canRedo
    }

    // --- Text Studio Actions ---
    fun updateTextStudio(transform: (TextStudioState) -> TextStudioState) {
        val next = textHistory.pushImmediate(transform)
        _textState.value = next
        _textCanUndo.value = textHistory.canUndo
        _textCanRedo.value = textHistory.canRedo
    }

    fun undoText() {
        _textState.value = textHistory.undo()
        _textCanUndo.value = textHistory.canUndo
        _textCanRedo.value = textHistory.canRedo
    }

    fun redoText() {
        _textState.value = textHistory.redo()
        _textCanUndo.value = textHistory.canUndo
        _textCanRedo.value = textHistory.canRedo
    }

    fun resetText() {
        val fresh = textHistory.pushImmediate { TextStudioState() }
        _textState.value = fresh
        _textCanUndo.value = textHistory.canUndo
        _textCanRedo.value = textHistory.canRedo
    }

    fun sendTextToBannerMaker() {
        val ts = _textState.value
        val newLayer = BannerLayer.TextLayer(
            name = "Styled Text",
            text = ts.text,
            fontId = ts.fontId,
            fontSizePx = (ts.fontSizePx * 0.85f).coerceIn(28f, 150f),
            colorHex = if (ts.useGradient) ts.gradientStartHex else ts.textColorHex,
            gradientEnabled = ts.useGradient,
            gradientEndHex = ts.gradientEndHex,
            isBold = ts.isBold,
            isItalic = ts.isItalic,
            alignment = ts.alignment,
            shadowRadius = ts.shadowRadius,
            outlineWidth = ts.outlineWidth,
            outlineColorHex = ts.outlineColorHex,
            opacity = ts.opacity,
            rotation = ts.rotationDeg
        )
        addBannerLayer(newLayer)
    }

    // --- Background Studio Actions ---
    fun updateBgStudio(transform: (BackgroundStudioState) -> BackgroundStudioState) {
        val next = bgHistory.pushImmediate(transform)
        _bgState.value = next
        _bgCanUndo.value = bgHistory.canUndo
        _bgCanRedo.value = bgHistory.canRedo
    }

    fun loadBgStudioImage(uri: Uri, onError: (String) -> Unit) {
        viewModelScope.launch {
            val bmp = BitmapUtils.decodeSampledBitmapFromUri(getApplication(), uri, 1400)
            if (bmp != null) {
                _bgCustomBitmap.value = bmp
            } else {
                onError("Failed to read selected image.")
            }
        }
    }

    fun undoBg() {
        _bgState.value = bgHistory.undo()
        _bgCanUndo.value = bgHistory.canUndo
        _bgCanRedo.value = bgHistory.canRedo
    }

    fun redoBg() {
        _bgState.value = bgHistory.redo()
        _bgCanUndo.value = bgHistory.canUndo
        _bgCanRedo.value = bgHistory.canRedo
    }

    fun resetBg() {
        val fresh = bgHistory.pushImmediate { BackgroundStudioState() }
        _bgState.value = fresh
        _bgCanUndo.value = bgHistory.canUndo
        _bgCanRedo.value = bgHistory.canRedo
    }

    // --- Color Studio Actions ---
    fun updateColorStudio(transform: (ColorStudioState) -> ColorStudioState) {
        val next = colorHistory.pushImmediate(transform)
        _colorState.value = next
        _colorCanUndo.value = colorHistory.canUndo
        _colorCanRedo.value = colorHistory.canRedo
    }

    fun loadColorSampleUri(uri: Uri, onError: (String) -> Unit) {
        viewModelScope.launch {
            val bmp = BitmapUtils.decodeSampledBitmapFromUri(getApplication(), uri, 1200)
            if (bmp != null) {
                _colorSampleBitmap.value = bmp
                val extracted = ColorEngine.extractPaletteFromBitmap(bmp, 5).map { ColorEngine.toHex(it) }
                updateColorStudio { it.copy(extractedColors = extracted) }
            } else {
                onError("Unable to load image.")
            }
        }
    }

    fun extractPaletteFromCurrentPhoto() {
        val bmp = _colorSampleBitmap.value ?: _photoSourceBitmap.value ?: return
        viewModelScope.launch {
            val extracted = ColorEngine.extractPaletteFromBitmap(bmp, 5).map { ColorEngine.toHex(it) }
            updateColorStudio {
                it.copy(
                    extractedColors = extracted,
                    activeHex = extracted.firstOrNull() ?: it.activeHex
                )
            }
        }
    }

    fun savePalette(name: String, colors: List<String>, harmony: String) {
        viewModelScope.launch {
            paletteDao.upsert(
                SavedPaletteEntity(
                    id = UUID.randomUUID().toString(),
                    name = name.trim().ifBlank { "Studio Palette" },
                    colorsCsv = colors.joinToString(","),
                    harmonyName = harmony,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun deletePalette(id: String) {
        viewModelScope.launch { paletteDao.deleteById(id) }
    }

    fun undoColor() {
        _colorState.value = colorHistory.undo()
        _colorCanUndo.value = colorHistory.canUndo
        _colorCanRedo.value = colorHistory.canRedo
    }

    fun redoColor() {
        _colorState.value = colorHistory.redo()
        _colorCanUndo.value = colorHistory.canUndo
        _colorCanRedo.value = colorHistory.canRedo
    }

    fun resetColor() {
        val fresh = colorHistory.pushImmediate { ColorStudioState() }
        _colorState.value = fresh
        _colorCanUndo.value = colorHistory.canUndo
        _colorCanRedo.value = colorHistory.canRedo
    }

    // --- Image Tools Actions ---
    fun loadToolsUri(uri: Uri, onError: (String) -> Unit) {
        viewModelScope.launch {
            val bmp = BitmapUtils.decodeSampledBitmapFromUri(getApplication(), uri, 2048)
            val meta = BitmapUtils.inspectImageUri(getApplication(), uri)
            if (bmp != null) {
                _toolsSourceBitmap.value = bmp
                val est = BitmapUtils.estimateCompressedSize(
                    bmp,
                    _imageToolsState.value.outputFormat,
                    _imageToolsState.value.quality
                )
                val next = toolsHistory.pushImmediate { st ->
                    st.copy(
                        sourceUri = uri,
                        metadata = meta ?: ImageMetadataInfo(
                            width = bmp.width,
                            height = bmp.height,
                            fileSizeBytes = est,
                            mimeType = "image/*",
                            displayName = "selected_image",
                            orientationLabel = "Normal",
                            cameraModel = null
                        ),
                        targetWidth = bmp.width,
                        targetHeight = bmp.height,
                        rotateDegrees = 0,
                        flipHorizontal = false,
                        flipVertical = false,
                        cropAspect = CropAspect.FREE,
                        cropZoom = 1f,
                        estimatedOutputBytes = est
                    )
                }
                _imageToolsState.value = next
                _toolsCanUndo.value = toolsHistory.canUndo
                _toolsCanRedo.value = toolsHistory.canRedo
            } else {
                onError("Failed to decode image.")
            }
        }
    }

    fun updateImageTools(transform: (ImageToolsState) -> ImageToolsState) {
        val next = toolsHistory.pushImmediate(transform)
        _imageToolsState.value = next
        _toolsCanUndo.value = toolsHistory.canUndo
        _toolsCanRedo.value = toolsHistory.canRedo
        recomputeToolsEstimate()
    }

    fun batchConvertImages(
        uris: List<Uri>,
        format: ExportFormat,
        quality: Int,
        scalePercent: Int,
        onComplete: (Int, Int) -> Unit
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var successCount = 0
            val total = uris.size
            val ctx = getApplication<Application>()
            uris.forEachIndexed { idx, uri ->
                _batchStatus.value = (idx + 1) to total
                val src = BitmapUtils.decodeSampledBitmapFromUri(ctx, uri, 2048)
                if (src != null) {
                    val mult = (scalePercent.coerceIn(25, 100)) / 100f
                    val tw = (src.width * mult).toInt().coerceAtLeast(32)
                    val th = (src.height * mult).toInt().coerceAtLeast(32)
                    val resized = if (tw != src.width || th != src.height) {
                        Bitmap.createScaledBitmap(src, tw, th, true)
                    } else src
                    val wm = _imageToolsState.value.watermarkText
                    val stamped: Bitmap = if (wm.isNotBlank()) {
                        val copy = resized.copy(Bitmap.Config.ARGB_8888, true)
                        BitmapUtils.applyWatermark(copy, wm, _imageToolsState.value.watermarkOpacity)
                        copy
                    } else resized
                    val res = BitmapUtils.saveBitmapToGalleryWithInfo(
                        ctx,
                        stamped,
                        "zchilucxs_batch_${idx + 1}_${System.currentTimeMillis()}",
                        format,
                        quality
                    )
                    res.onSuccess { info ->
                        successCount++
                        recordExportHistory(info.fileName, format, info.width, info.height, info.byteSize, info.uri.toString(), "BatchTools")
                    }
                    if (stamped != resized && stamped != src) stamped.recycle()
                    if (resized != src) resized.recycle()
                    src.recycle()
                }
            }
            _batchStatus.value = null
            onComplete(successCount, total)
        }
    }

    private fun recomputeToolsEstimate() {
        val bmp = _toolsSourceBitmap.value ?: return
        val st = _imageToolsState.value
        viewModelScope.launch {
            val w = st.targetWidth.coerceIn(16, 4096)
            val h = st.targetHeight.coerceIn(16, 4096)
            val previewScaled = Bitmap.createScaledBitmap(bmp, w.coerceAtMost(1400), h.coerceAtMost(1400), true)
            val bytes = BitmapUtils.estimateCompressedSize(previewScaled, st.outputFormat, st.quality)
            val scaleRatio = (w.toFloat() * h.toFloat()) / (previewScaled.width.toFloat() * previewScaled.height.toFloat()).coerceAtLeast(1f)
            if (previewScaled != bmp) previewScaled.recycle()
            _imageToolsState.value = _imageToolsState.value.copy(
                estimatedOutputBytes = (bytes * scaleRatio).toLong()
            )
        }
    }

    fun undoTools() {
        _imageToolsState.value = toolsHistory.undo()
        _toolsCanUndo.value = toolsHistory.canUndo
        _toolsCanRedo.value = toolsHistory.canRedo
        recomputeToolsEstimate()
    }

    fun redoTools() {
        _imageToolsState.value = toolsHistory.redo()
        _toolsCanUndo.value = toolsHistory.canUndo
        _toolsCanRedo.value = toolsHistory.canRedo
        recomputeToolsEstimate()
    }

    fun resetTools() {
        val bmp = _toolsSourceBitmap.value
        val fresh = toolsHistory.pushImmediate { st ->
            ImageToolsState(
                sourceUri = st.sourceUri,
                metadata = st.metadata,
                targetWidth = bmp?.width ?: 1080,
                targetHeight = bmp?.height ?: 810
            )
        }
        _imageToolsState.value = fresh
        _toolsCanUndo.value = toolsHistory.canUndo
        _toolsCanRedo.value = toolsHistory.canRedo
        recomputeToolsEstimate()
    }

    fun recordExportHistory(
        fileName: String,
        format: ExportFormat,
        width: Int,
        height: Int,
        byteSize: Long,
        uriString: String,
        sourceTool: String
    ) {
        viewModelScope.launch {
            exportDao.insert(
                ExportRecordEntity(
                    id = UUID.randomUUID().toString(),
                    fileName = fileName,
                    format = format.label,
                    width = width,
                    height = height,
                    byteSize = byteSize,
                    uriString = uriString,
                    sourceTool = sourceTool,
                    exportedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun clearExportHistory() {
        viewModelScope.launch { exportDao.clearAll() }
    }

    // --- Local Projects (Room with Folders, Favorites, Soft Delete, Thumbnails, Backup) ---
    fun saveLocalPhotoProject(
        title: String,
        existingId: String? = _activePhotoProjectId.value,
        ownerUsername: String = "guest",
        folder: String = "General"
    ) {
        viewModelScope.launch {
            val id = existingId ?: UUID.randomUUID().toString()
            val adj = _photoAdjustments.value
            val bmp = _photoSourceBitmap.value
            val existing = localDao.getById(id)
            val thumb = bmp?.let { BitmapUtils.saveProjectThumbnail(getApplication(), it, id) }
            localDao.upsert(
                LocalProjectEntity(
                    id = id,
                    title = title.trim().ifBlank { "Photo Edit" },
                    editorType = ProjectEditorType.PHOTO.name,
                    canvasWidth = bmp?.width ?: 1080,
                    canvasHeight = bmp?.height ?: 1080,
                    accentHex = adj.borderColorHex,
                    layerCount = 1,
                    summaryText = "Preset: ${adj.filterPreset.label} • Crop: ${adj.cropAspect.label}",
                    payloadJson = adj.toJson(),
                    imageUriString = _photoSourceUri.value?.toString(),
                    updatedAtMillis = System.currentTimeMillis(),
                    folder = existing?.folder ?: folder,
                    isFavorite = existing?.isFavorite ?: false,
                    isDeleted = false,
                    deletedAtMillis = 0L,
                    thumbnailPath = thumb ?: existing?.thumbnailPath,
                    ownerUsername = existing?.ownerUsername ?: ownerUsername
                )
            )
            _activePhotoProjectId.value = id
        }
    }

    fun saveLocalBannerProject(
        title: String,
        existingId: String? = _activeBannerProjectId.value,
        ownerUsername: String = "guest",
        folder: String = "General"
    ) {
        viewModelScope.launch {
            val id = existingId ?: UUID.randomUUID().toString()
            val st = _bannerState.value
            val existing = localDao.getById(id)
            val thumbBmp = BannerRenderer.render(
                context = getApplication(),
                state = st,
                targetWidth = 360,
                targetHeight = (360f * st.activeHeight / st.activeWidth.coerceAtLeast(1)).toInt().coerceIn(140, 480),
                bgBitmap = _bannerBgBitmap.value,
                layerBitmaps = _bannerLayerBitmaps.value,
                showEditorGrid = false,
                selectedLayerId = null
            )
            val thumbPath = BitmapUtils.saveProjectThumbnail(getApplication(), thumbBmp, id)
            thumbBmp.recycle()

            localDao.upsert(
                LocalProjectEntity(
                    id = id,
                    title = title.trim().ifBlank { "Banner Design" },
                    editorType = ProjectEditorType.BANNER.name,
                    canvasWidth = st.activeWidth,
                    canvasHeight = st.activeHeight,
                    accentHex = st.bgGradientEndHex,
                    layerCount = st.layers.size,
                    summaryText = "${st.preset.label} • ${st.activeWidth}×${st.activeHeight} • ${st.layers.size} layers",
                    payloadJson = st.toJson(),
                    imageUriString = null,
                    updatedAtMillis = System.currentTimeMillis(),
                    folder = existing?.folder ?: folder,
                    isFavorite = existing?.isFavorite ?: false,
                    isDeleted = false,
                    deletedAtMillis = 0L,
                    thumbnailPath = thumbPath ?: existing?.thumbnailPath,
                    ownerUsername = existing?.ownerUsername ?: ownerUsername
                )
            )
            _activeBannerProjectId.value = id
        }
    }

    fun renameLocalProject(id: String, newTitle: String) {
        viewModelScope.launch {
            localDao.rename(id, newTitle.trim().ifBlank { "Untitled" }, System.currentTimeMillis())
        }
    }

    fun toggleProjectFavorite(id: String, favorite: Boolean) {
        viewModelScope.launch {
            localDao.setFavorite(id, favorite, System.currentTimeMillis())
        }
    }

    fun moveProjectToFolder(id: String, folder: String) {
        viewModelScope.launch {
            localDao.setFolder(id, folder.trim().ifBlank { "General" }, System.currentTimeMillis())
        }
    }

    fun duplicateLocalProject(project: LocalProjectEntity) {
        viewModelScope.launch {
            localDao.upsert(
                project.copy(
                    id = UUID.randomUUID().toString(),
                    title = "${project.title} (Copy)",
                    updatedAtMillis = System.currentTimeMillis(),
                    isDeleted = false,
                    deletedAtMillis = 0L
                )
            )
        }
    }

    fun deleteLocalProject(id: String) {
        viewModelScope.launch {
            localDao.softDelete(id, System.currentTimeMillis())
        }
    }

    fun restoreLocalProject(id: String) {
        viewModelScope.launch {
            localDao.restore(id, System.currentTimeMillis())
        }
    }

    fun permanentlyDeleteLocalProject(id: String) {
        viewModelScope.launch {
            localDao.deleteById(id)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            localDao.emptyTrash()
        }
    }

    fun exportSingleProjectToUri(uri: Uri, project: LocalProjectEntity, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val json = LocalBackupManager.exportSingleProjectJson(project)
            onResult(LocalBackupManager.writeTextToUri(getApplication(), uri, json))
        }
    }

    fun importSingleProjectFromUri(uri: Uri, ownerUsername: String, onResult: (Result<LocalProjectEntity>) -> Unit) {
        viewModelScope.launch {
            val txtRes = LocalBackupManager.readTextFromUri(getApplication(), uri)
            txtRes.onSuccess { raw ->
                val parsed = LocalBackupManager.importSingleProjectJson(raw, ownerUsername)
                if (parsed != null) {
                    localDao.upsert(parsed)
                    onResult(Result.success(parsed))
                } else {
                    onResult(Result.failure(IllegalArgumentException("Invalid project JSON file.")))
                }
            }.onFailure { onResult(Result.failure(it)) }
        }
    }

    fun exportFullBackupToUri(uri: Uri, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val projects = localDao.getAllOnce()
            val palettes = paletteDao.getAllOnce()
            val currentSettings = settingsRepo.settingsFlow.first()
            val json = LocalBackupManager.exportFullBackupJson(projects, palettes, currentSettings)
            onResult(LocalBackupManager.writeTextToUri(getApplication(), uri, json))
        }
    }

    fun importFullBackupFromUri(uri: Uri, ownerUsername: String, onResult: (Result<LocalBackupImportResult>) -> Unit) {
        viewModelScope.launch {
            val txtRes = LocalBackupManager.readTextFromUri(getApplication(), uri)
            txtRes.onSuccess { raw ->
                val parsed = LocalBackupManager.parseFullBackupJson(raw, ownerUsername)
                if (parsed != null) {
                    val (projects, palettes) = parsed
                    localDao.upsertAll(projects)
                    paletteDao.upsertAll(palettes)
                    onResult(Result.success(LocalBackupImportResult(projects.size, palettes.size)))
                } else {
                    onResult(Result.failure(IllegalArgumentException("Invalid backup archive format.")))
                }
            }.onFailure { onResult(Result.failure(it)) }
        }
    }

    fun openLocalProject(project: LocalProjectEntity): ProjectEditorType {
        val type = ProjectEditorType.fromRaw(project.editorType)
        when (type) {
            ProjectEditorType.PHOTO -> {
                val adj = PhotoAdjustments.fromJson(project.payloadJson)
                photoHistory.reset(adj)
                _photoAdjustments.value = adj
                _photoCanUndo.value = false
                _photoCanRedo.value = false
                _activePhotoProjectId.value = project.id
                project.imageUriString?.let { uriStr ->
                    loadPhotoFromUri(Uri.parse(uriStr)) {}
                }
            }
            else -> {
                val banner = BannerProjectState.fromJson(project.payloadJson)
                bannerHistory.reset(banner)
                _bannerState.value = banner
                _selectedBannerLayerId.value = banner.layers.lastOrNull()?.id
                _bannerCanUndo.value = false
                _bannerCanRedo.value = false
                _activeBannerProjectId.value = project.id
            }
        }
        return type
    }

    fun openCloudProject(project: CloudProject): ProjectEditorType {
        val type = ProjectEditorType.fromRaw(project.editorType)
        when (type) {
            ProjectEditorType.PHOTO -> {
                val adj = PhotoAdjustments.fromConfigMap(project.config)
                photoHistory.reset(adj)
                _photoAdjustments.value = adj
                _photoCanUndo.value = false
                _photoCanRedo.value = false
                _activePhotoProjectId.value = null
            }
            else -> {
                val banner = BannerProjectState.fromConfigMap(project.config)
                bannerHistory.reset(banner)
                _bannerState.value = banner
                _selectedBannerLayerId.value = banner.layers.lastOrNull()?.id
                _bannerCanUndo.value = false
                _bannerCanRedo.value = false
                _activeBannerProjectId.value = null
            }
        }
        return type
    }

    // --- Settings Actions ---
    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { settingsRepo.setTheme(theme) }
    }

    fun setDefaultExportFormat(format: ExportFormat) {
        viewModelScope.launch { settingsRepo.setExportFormat(format) }
    }

    fun setDefaultExportQuality(quality: Int) {
        viewModelScope.launch { settingsRepo.setExportQuality(quality) }
    }

    fun setShowGridByDefault(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setShowGrid(enabled) }
    }

    fun setAutosaveEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutosaveEnabled(enabled) }
    }

    fun clearAutosaveCache() {
        viewModelScope.launch { settingsRepo.clearAutosaveCache() }
    }
}
