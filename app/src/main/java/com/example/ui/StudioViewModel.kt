package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ProjectEntity
import com.example.data.SavedExportEntity
import com.example.data.SettingsStore
import com.example.data.StudioDatabase
import com.example.data.StudioRepository
import com.example.data.StudioSettings
import com.example.engine.ArtisticColorPreset
import com.example.engine.AutoEnhanceResult
import com.example.engine.BackgroundConfig
import com.example.engine.BackgroundMode
import com.example.engine.BatchItemStatus
import com.example.engine.BatchOperationConfig
import com.example.engine.BatchProcessor
import com.example.engine.BatchQueueItem
import com.example.engine.BatchUiState
import com.example.engine.BlendModeType
import com.example.engine.BrushToolType
import com.example.engine.CropTransform
import com.example.engine.DetectedFaceData
import com.example.engine.DrawingStroke
import com.example.engine.EditorDocument
import com.example.engine.EditorLayer
import com.example.engine.ExifMetadataExtractor
import com.example.engine.ExportFormat
import com.example.engine.ExportOptions
import com.example.engine.ExportResult
import com.example.engine.FilterPreset
import com.example.engine.FrameStyle
import com.example.engine.ImageAdjustments
import com.example.engine.ImageCodecManager
import com.example.engine.ImageEffectsProcessor
import com.example.engine.ImageExifMetadata
import com.example.engine.ImageProcessor
import com.example.engine.LayerType
import com.example.engine.OnDeviceMlEngine
import com.example.engine.PortraitAutoAnalysis
import com.example.engine.PortraitBeautyConfig
import com.example.engine.QuickColorFilter
import com.example.engine.SmartEnhanceMode
import com.example.engine.SpecialEffectType
import com.example.engine.TextLayerStyle
import com.example.engine.WatermarkAnchor
import com.example.engine.WatermarkConfig
import com.example.engine.WatermarkMode
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class EditorToolTab(val label: String) {
    ADJUST("Adjust"),
    PRESETS("Presets"),
    CROP("Crop"),
    FILTERS("Filters"),
    EFFECTS("Effects"),
    WATERMARK("Watermark"),
    HISTORY("History"),
    BACKGROUND("Background"),
    RETOUCH("Retouch"),
    DRAWING("Drawing"),
    TEXT("Text"),
    STICKERS("Stickers"),
    FRAMES("Frames"),
    LAYERS("Layers"),
    RESIZE("Resize")
}

data class EditorUiState(
    val isActive: Boolean = false,
    val document: EditorDocument = EditorDocument(),
    val undoStack: List<EditorDocument> = emptyList(),
    val redoStack: List<EditorDocument> = emptyList(),
    val originalBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val filterThumbs: Map<FilterPreset, Bitmap> = emptyMap(),
    val historyThumbnails: Map<String, Bitmap> = emptyMap(),
    val autoEnhanceResult: AutoEnhanceResult? = null,
    val portraitAutoAnalysis: PortraitAutoAnalysis? = null,
    val showFaceOverlay: Boolean = false,
    val subjectMask: Bitmap? = null,
    val detectedFace: DetectedFaceData? = null,
    val exifMetadata: ImageExifMetadata? = null,
    val activeTool: EditorToolTab = EditorToolTab.ADJUST,
    val selectedLayerId: String? = "base_image",
    val activeBrush: BrushToolType = BrushToolType.PAINTBRUSH,
    val brushColor: Int = 0xFF3B82F6.toInt(),
    val brushWidthRatio: Float = 0.022f,
    val brushOpacity: Float = 1f,
    val brushHardness: Float = 0.85f,
    val shapeFilled: Boolean = false,
    val polygonSides: Int = 5,
    val isProcessing: Boolean = false,
    val showBeforeAfter: Boolean = false,
    val fullScreenPreview: Boolean = false,
    val statusMessage: String? = null
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val db = StudioDatabase.getInstance(appContext)
    val repository = StudioRepository(appContext, db.studioDao())
    private val settingsStore = SettingsStore(appContext)

    val settings: StateFlow<StudioSettings> = settingsStore.settingsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), StudioSettings()
    )

    val projects: StateFlow<List<ProjectEntity>> = repository.projects.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val savedExports: StateFlow<List<SavedExportEntity>> = repository.savedExports.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val historyManager = UndoRedoStackManager(
        initialSnapshot = EditorDocument(),
        initialLabel = "Original",
        maxCapacity = 40
    )
    val historyState: StateFlow<UndoRedoState<EditorDocument>> = historyManager.state

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _batchState = MutableStateFlow(BatchUiState())
    val batchState: StateFlow<BatchUiState> = _batchState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _storageStats = MutableStateFlow(Pair(0L, 0L)) // cacheBytes to storageBytes
    val storageStats: StateFlow<Pair<Long, Long>> = _storageStats.asStateFlow()

    private val _recoverableDraft = MutableStateFlow<ProjectEntity?>(null)
    val recoverableDraft: StateFlow<ProjectEntity?> = _recoverableDraft.asStateFlow()

    private var renderJob: Job? = null
    private var historyThumbJob: Job? = null
    private var historyThumbSource: Bitmap? = null
    private var autoSaveJob: Job? = null
    private var batchJob: Job? = null
    private var pendingCameraFile: File? = null

    init {
        refreshStorageStats()
        viewModelScope.launch {
            _recoverableDraft.value = repository.getLatestDraft()
        }
    }

    fun consumeSnackbar() { _snackbarMessage.value = null }
    fun showMessage(msg: String) { _snackbarMessage.value = msg }

    fun refreshStorageStats() {
        viewModelScope.launch {
            val cache = repository.getCacheSizeBytes()
            val storage = repository.getStorageUsageBytes()
            _storageStats.value = cache to storage
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            repository.clearCache()
            refreshStorageStats()
            showMessage("Cache cleared successfully")
        }
    }

    // --- Settings updates ---
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { settingsStore.setLanguage(lang) }
    fun setTheme(theme: ThemePreference) = viewModelScope.launch { settingsStore.setTheme(theme) }
    fun setDefaultFormat(fmt: ExportFormat) = viewModelScope.launch { settingsStore.setDefaultExportFormat(fmt) }
    fun setDefaultQuality(q: Int) = viewModelScope.launch { settingsStore.setDefaultQuality(q) }
    fun setAutoSave(enabled: Boolean) = viewModelScope.launch { settingsStore.setAutoSave(enabled) }
    fun setTextScale(scale: Float) = viewModelScope.launch { settingsStore.setTextScale(scale) }

    // --- Camera Capture helper ---
    fun createCameraCaptureUri(): Uri {
        val dir = File(appContext.cacheDir, "captures").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        pendingCameraFile = file
        return FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
    }

    fun getPendingCameraUri(): Uri? = pendingCameraFile?.takeIf { it.exists() }?.let { Uri.fromFile(it) }

    // --- Opening images / projects / templates into Pro Editor ---
    fun openImageUri(
        uri: Uri,
        initialTool: EditorToolTab = EditorToolTab.ADJUST,
        autoAction: String? = null,
        onReady: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _editorState.update { it.copy(isProcessing = true, statusMessage = "Loading image...") }
            val imported = repository.importImageForProject(uri)
            if (imported == null) {
                _editorState.update { it.copy(isProcessing = false, statusMessage = null) }
                showMessage("Could not decode image format on this device")
                return@launch
            }
            val (file, bmp) = imported
            val exif = ExifMetadataExtractor.extractFromUri(appContext, uri, bmp.width, bmp.height)
            val doc = EditorDocument(
                projectId = UUID.randomUUID().toString(),
                projectName = "Edit ${SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date())}",
                sourceImagePath = file.absolutePath
            )
            initEditorSession(doc, bmp, initialTool, autoAction, exif)
            onReady()
        }
    }

    fun openSamplePhoto(
        initialTool: EditorToolTab = EditorToolTab.ADJUST,
        autoAction: String? = null,
        onReady: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _editorState.update { it.copy(isProcessing = true, statusMessage = "Preparing Studio Sample...") }
            val bmp = withContext(Dispatchers.IO) {
                val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                BitmapFactory.decodeResource(appContext.resources, R.drawable.img_sample_studio_1796529274050, opts)
            }
            if (bmp == null) {
                _editorState.update { it.copy(isProcessing = false, statusMessage = null) }
                showMessage("Failed to load sample studio photo")
                return@launch
            }
            val (file, savedBmp) = repository.importBitmapForProject(bmp, "sample")
            val exif = ImageExifMetadata(
                displayName = "Studio Portrait Sample.png",
                widthPx = savedBmp.width,
                heightPx = savedBmp.height,
                fileSizeBytes = file.length(),
                orientation = "Normal (0°)",
                colorSpace = "sRGB",
                software = "Rongtuli (রঙতুলি) Sample"
            )
            val doc = EditorDocument(
                projectId = UUID.randomUUID().toString(),
                projectName = "Studio Portrait Sample",
                sourceImagePath = file.absolutePath
            )
            initEditorSession(doc, savedBmp, initialTool, autoAction, exif)
            onReady()
        }
    }

    fun openTemplateCanvas(
        title: String,
        subtitle: String,
        width: Int,
        height: Int,
        gradStart: Int,
        gradEnd: Int,
        accentColor: Int,
        onReady: () -> Unit
    ) {
        viewModelScope.launch {
            _editorState.update { it.copy(isProcessing = true, statusMessage = "Creating template...") }
            val bmp = withContext(Dispatchers.Default) {
                val b = Bitmap.createBitmap(width.coerceIn(320, 2048), height.coerceIn(320, 2048), Bitmap.Config.ARGB_8888)
                val c = Canvas(b)
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, b.width.toFloat(), b.height.toFloat(), gradStart, gradEnd, Shader.TileMode.CLAMP)
                }
                c.drawRect(0f, 0f, b.width.toFloat(), b.height.toFloat(), p)
                // Decorative geometric studio light accent
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = b.width * 0.015f
                    color = accentColor
                    alpha = 64
                }
                c.drawCircle(b.width * 0.82f, b.height * 0.22f, b.width * 0.28f, ringPaint)
                c.drawCircle(b.width * 0.16f, b.height * 0.82f, b.width * 0.22f, ringPaint)
                b
            }
            val (file, savedBmp) = repository.importBitmapForProject(bmp, "tpl")
            val titleLayer = EditorLayer(
                name = "Headline",
                type = LayerType.TEXT,
                x = 0.5f,
                y = 0.42f,
                textStyle = TextLayerStyle(
                    text = title,
                    fontKey = "space_grotesk",
                    fontSizeRatio = 0.095f,
                    color = Color.WHITE,
                    bold = true,
                    shadowRadius = 10f
                )
            )
            val subLayer = EditorLayer(
                name = "Subtitle",
                type = LayerType.TEXT,
                x = 0.5f,
                y = 0.56f,
                textStyle = TextLayerStyle(
                    text = subtitle,
                    fontKey = "plus_jakarta",
                    fontSizeRatio = 0.045f,
                    color = accentColor,
                    bold = false,
                    bgColor = 0x55000000
                )
            )
            val doc = EditorDocument(
                projectId = UUID.randomUUID().toString(),
                projectName = title,
                sourceImagePath = file.absolutePath,
                layers = listOf(
                    EditorLayer(id = "base_image", name = "Template Background", type = LayerType.IMAGE),
                    titleLayer,
                    subLayer
                )
            )
            val tplExif = ImageExifMetadata(
                displayName = "$title.png",
                widthPx = savedBmp.width,
                heightPx = savedBmp.height,
                fileSizeBytes = file.length(),
                orientation = "Normal (0°)",
                colorSpace = "sRGB",
                software = "Rongtuli (রঙতুলি) Template"
            )
            initEditorSession(doc, savedBmp, EditorToolTab.TEXT, null, tplExif)
            onReady()
        }
    }

    fun openProject(entity: ProjectEntity, onReady: () -> Unit) {
        viewModelScope.launch {
            _editorState.update { it.copy(isProcessing = true, statusMessage = "Opening project...") }
            val doc = EditorDocument.fromJsonString(entity.documentJson)
            val bmp = repository.loadBitmapFromPath(doc.sourceImagePath)
            if (bmp == null) {
                _editorState.update { it.copy(isProcessing = false, statusMessage = null) }
                showMessage("Source image file missing for this project")
                return@launch
            }
            val exif = ExifMetadataExtractor.extractFromFile(File(doc.sourceImagePath), bmp.width, bmp.height)
            initEditorSession(doc, bmp, EditorToolTab.ADJUST, null, exif)
            _recoverableDraft.value = null
            onReady()
        }
    }

    private fun initEditorSession(
        doc: EditorDocument,
        sourceBmp: Bitmap,
        initialTool: EditorToolTab,
        autoAction: String?,
        exifMetadata: ImageExifMetadata? = null
    ) {
        historyManager.reset(doc, initialLabel = "Original")
        historyThumbJob?.cancel()
        historyThumbSource = ImageProcessor.scaleDownIfNeeded(sourceBmp, 240)
        _editorState.value = EditorUiState(
            isActive = true,
            document = doc,
            undoStack = emptyList(),
            redoStack = emptyList(),
            originalBitmap = sourceBmp,
            previewBitmap = sourceBmp,
            historyThumbnails = emptyMap(),
            exifMetadata = exifMetadata ?: ImageExifMetadata(
                displayName = doc.projectName,
                widthPx = sourceBmp.width,
                heightPx = sourceBmp.height
            ),
            activeTool = initialTool,
            selectedLayerId = doc.layers.lastOrNull()?.id ?: "base_image",
            isProcessing = false
        )
        scheduleRender(immediate = true)
        scheduleHistoryThumbnailSync(refreshCurrentId = historyManager.state.value.current.id, immediate = true)
        generateFilterThumbnails(sourceBmp)
        // Analyze image histogram in background for instant histogram sparkline & Auto-Enhance preview
        viewModelScope.launch(Dispatchers.Default) {
            val analysis = ImageProcessor.analyzeHistogramAndAutoEnhance(sourceBmp)
            _editorState.update { it.copy(autoEnhanceResult = analysis) }
        }
        // Run non-blocking background face detection so Portrait & Beauty tools have live landmarks immediately
        viewModelScope.launch {
            val face = OnDeviceMlEngine.detectPrimaryFace(sourceBmp)
            _editorState.update { it.copy(detectedFace = face) }
        }
        when (autoAction) {
            "bg_remove" -> runAutoBackgroundRemove(BackgroundMode.TRANSPARENT)
            "bg_change" -> runAutoBackgroundRemove(BackgroundMode.GRADIENT)
            "auto_enhance" -> runAutoEnhance()
            "object_remove" -> {
                _editorState.update { it.copy(activeTool = EditorToolTab.DRAWING, activeBrush = BrushToolType.OBJECT_REMOVE) }
                showMessage("Paint over any object or blemish to remove it offline")
            }
            "add_text" -> addTextLayer("Photo Studio Pro")
        }
    }

    private fun generateFilterThumbnails(source: Bitmap) {
        viewModelScope.launch(Dispatchers.Default) {
            val mini = ImageProcessor.scaleDownIfNeeded(source, 110)
            val map = LinkedHashMap<FilterPreset, Bitmap>()
            for (preset in FilterPreset.entries) {
                map[preset] = if (preset == FilterPreset.ORIGINAL) {
                    mini.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    ImageProcessor.applyAdjustmentsAndFilter(mini, ImageAdjustments(), preset, 1f)
                }
            }
            if (mini !== source) mini.recycle()
            _editorState.update { it.copy(filterThumbs = map) }
        }
    }

    // --- Non-Destructive Document Mutations + StateFlow Undo/Redo Stack Manager ---
    fun updateDocument(
        recordUndo: Boolean = true,
        actionLabel: String? = null,
        coalesceKey: String? = null,
        transform: (EditorDocument) -> EditorDocument
    ) {
        val currentDoc = _editorState.value.document
        val updated = transform(currentDoc)
        if (updated == currentDoc) return

        val resolvedLabel = actionLabel ?: inferEditActionLabel(currentDoc, updated)
        val resolvedCoalesceKey = coalesceKey ?: inferCoalesceKey(currentDoc, updated)

        if (recordUndo) {
            historyManager.record(updated, label = resolvedLabel, coalesceKey = resolvedCoalesceKey)
        } else {
            historyManager.replaceCurrent(updated)
        }
        syncEditorWithHistory()
        scheduleRender()
        scheduleHistoryThumbnailSync(refreshCurrentId = historyManager.state.value.current.id)
        scheduleAutoSave()
    }

    fun undo() {
        val undone = historyManager.undo() ?: return
        syncEditorWithHistory()
        scheduleRender(immediate = true)
        scheduleHistoryThumbnailSync()
        showMessage("Undid: ${undone.label}")
    }

    fun redo() {
        val redone = historyManager.redo() ?: return
        syncEditorWithHistory()
        scheduleRender(immediate = true)
        scheduleHistoryThumbnailSync()
        showMessage("Redid: ${redone.label}")
    }

    fun jumpToHistory(index: Int) {
        val entry = historyManager.jumpToIndex(index) ?: return
        syncEditorWithHistory()
        scheduleRender(immediate = true)
        scheduleHistoryThumbnailSync()
        showMessage("Restored: ${entry.label}")
    }

    fun clearEditHistory() {
        historyManager.clearHistory("Current State")
        syncEditorWithHistory()
        scheduleHistoryThumbnailSync(refreshCurrentId = historyManager.state.value.current.id, immediate = true)
        showMessage("Edit history cleared")
    }

    private fun syncEditorWithHistory() {
        val hs = historyManager.state.value
        val activeIds = hs.timeline.mapTo(HashSet()) { it.id }
        _editorState.update { st ->
            st.copy(
                document = hs.current.snapshot,
                undoStack = hs.undoStack.map { it.snapshot },
                redoStack = hs.redoStack.map { it.snapshot },
                historyThumbnails = st.historyThumbnails.filterKeys { it in activeIds }
            )
        }
    }

    private fun scheduleHistoryThumbnailSync(refreshCurrentId: String? = null, immediate: Boolean = false) {
        historyThumbJob?.cancel()
        historyThumbJob = viewModelScope.launch {
            if (!immediate) delay(90)
            val st = _editorState.value
            val src = historyThumbSource ?: st.originalBitmap ?: return@launch
            val hs = historyManager.state.value
            val timeline = hs.timeline
            val existing = st.historyThumbnails
            val activeIds = timeline.mapTo(HashSet()) { it.id }

            val toRender = timeline.filter { entry ->
                entry.id !in existing || entry.id == refreshCurrentId
            }
            if (toRender.isEmpty() && existing.keys.all { it in activeIds }) return@launch

            val updatedMap = LinkedHashMap<String, Bitmap>()
            existing.forEach { (id, bmp) ->
                if (id in activeIds && id != refreshCurrentId) updatedMap[id] = bmp
            }

            for (entry in toRender) {
                val thumb = withContext(Dispatchers.Default) {
                    ImageProcessor.renderDocument(
                        context = appContext,
                        originalSource = src,
                        doc = entry.snapshot,
                        subjectMask = st.subjectMask,
                        faceData = st.detectedFace,
                        maxDimension = 160,
                        bakeQuickColorFilter = true
                    )
                }
                updatedMap[entry.id] = thumb
            }

            _editorState.update { cur ->
                val curIds = historyManager.state.value.timeline.mapTo(HashSet()) { it.id }
                cur.copy(historyThumbnails = updatedMap.filterKeys { it in curIds })
            }
        }
    }

    private fun inferEditActionLabel(oldDoc: EditorDocument, newDoc: EditorDocument): String = when {
        oldDoc.artisticPreset != newDoc.artisticPreset ->
            if (newDoc.artisticPreset == ArtisticColorPreset.NONE) "Preset: Original" else "Preset: ${newDoc.artisticPreset.label}"
        oldDoc.artisticPresetIntensity != newDoc.artisticPresetIntensity -> "Preset Intensity"
        oldDoc.quickColorFilter != newDoc.quickColorFilter ->
            if (newDoc.quickColorFilter == QuickColorFilter.NONE) "Filter: Original" else "Filter: ${newDoc.quickColorFilter.label}"
        oldDoc.filter != newDoc.filter -> "Filter: ${newDoc.filter.label}"
        oldDoc.cropTransform.rotation90 != newDoc.cropTransform.rotation90 -> "Rotate ${newDoc.cropTransform.rotation90}°"
        oldDoc.cropTransform.flipH != newDoc.cropTransform.flipH -> "Flip Horizontal"
        oldDoc.cropTransform.flipV != newDoc.cropTransform.flipV -> "Flip Vertical"
        oldDoc.cropTransform.cropLeft != newDoc.cropTransform.cropLeft ||
            oldDoc.cropTransform.cropTop != newDoc.cropTransform.cropTop ||
            oldDoc.cropTransform.cropRight != newDoc.cropTransform.cropRight ||
            oldDoc.cropTransform.cropBottom != newDoc.cropTransform.cropBottom ->
            "Crop (${newDoc.cropTransform.aspectPreset.label})"
        oldDoc.cropTransform != newDoc.cropTransform -> "Geometry & Transform"
        oldDoc.specialEffect != newDoc.specialEffect -> "Effect: ${newDoc.specialEffect.label}"
        oldDoc.smartEnhance != newDoc.smartEnhance -> "Enhance: ${newDoc.smartEnhance.label}"
        oldDoc.background != newDoc.background -> "Background: ${newDoc.background.mode.label}"
        oldDoc.portrait != newDoc.portrait -> "Portrait Retouch"
        oldDoc.watermark != newDoc.watermark -> when {
            newDoc.watermark.mode == WatermarkMode.NONE -> "Remove Watermark"
            oldDoc.watermark.mode != newDoc.watermark.mode -> "Watermark: ${newDoc.watermark.mode.label}"
            oldDoc.watermark.opacity != newDoc.watermark.opacity -> "Watermark Opacity"
            oldDoc.watermark.posX != newDoc.watermark.posX ||
                oldDoc.watermark.posY != newDoc.watermark.posY ||
                oldDoc.watermark.anchor != newDoc.watermark.anchor -> "Watermark Position"
            oldDoc.watermark.tiled != newDoc.watermark.tiled ->
                if (newDoc.watermark.tiled) "Watermark: Tiled" else "Watermark: Single"
            else -> "Watermark: ${newDoc.watermark.mode.label}"
        }
        oldDoc.maskStrokes != newDoc.maskStrokes -> "Mask Brush"
        oldDoc.objectRemovalStrokes != newDoc.objectRemovalStrokes -> "Object Heal"
        oldDoc.layers.size > newDoc.layers.size -> "Delete Layer"
        oldDoc.layers.size < newDoc.layers.size -> "Add ${newDoc.layers.lastOrNull()?.name ?: "Layer"}"
        oldDoc.layers != newDoc.layers -> "Edit Layer"
        oldDoc.adjustments != newDoc.adjustments -> "Tone & Color Adjust"
        else -> "Edit"
    }

    private fun inferCoalesceKey(oldDoc: EditorDocument, newDoc: EditorDocument): String? = when {
        oldDoc.artisticPreset == newDoc.artisticPreset &&
            oldDoc.artisticPresetIntensity != newDoc.artisticPresetIntensity -> "artistic_preset_intensity"
        oldDoc.adjustments != newDoc.adjustments &&
            oldDoc.filter == newDoc.filter &&
            oldDoc.quickColorFilter == newDoc.quickColorFilter &&
            oldDoc.artisticPreset == newDoc.artisticPreset &&
            oldDoc.cropTransform == newDoc.cropTransform -> "adjustments"
        oldDoc.portrait != newDoc.portrait -> "portrait"
        oldDoc.watermark != newDoc.watermark && oldDoc.watermark.mode == newDoc.watermark.mode -> when {
            oldDoc.watermark.opacity != newDoc.watermark.opacity -> "watermark_opacity"
            oldDoc.watermark.scale != newDoc.watermark.scale -> "watermark_scale"
            oldDoc.watermark.rotation != newDoc.watermark.rotation -> "watermark_rotation"
            oldDoc.watermark.posX != newDoc.watermark.posX || oldDoc.watermark.posY != newDoc.watermark.posY -> "watermark_pos"
            oldDoc.watermark.text != newDoc.watermark.text -> "watermark_text"
            else -> null
        }
        oldDoc.cropTransform.straightenDegrees != newDoc.cropTransform.straightenDegrees ||
            oldDoc.cropTransform.perspectiveX != newDoc.cropTransform.perspectiveX ||
            oldDoc.cropTransform.perspectiveY != newDoc.cropTransform.perspectiveY ||
            oldDoc.cropTransform.skewX != newDoc.cropTransform.skewX ||
            oldDoc.cropTransform.skewY != newDoc.cropTransform.skewY -> "geometry_slider"
        else -> null
    }

    fun resetAllEdits() {
        updateDocument(actionLabel = "Reset All Edits") { doc ->
            doc.copy(
                adjustments = ImageAdjustments(),
                filter = FilterPreset.ORIGINAL,
                filterIntensity = 1f,
                quickColorFilter = QuickColorFilter.NONE,
                quickFilterIntensity = 1f,
                artisticPreset = ArtisticColorPreset.NONE,
                artisticPresetIntensity = 1f,
                specialEffect = SpecialEffectType.NONE,
                effectIntensity = 0.65f,
                smartEnhance = SmartEnhanceMode.NONE,
                cropTransform = CropTransform(),
                background = BackgroundConfig(),
                portrait = PortraitBeautyConfig(),
                watermark = WatermarkConfig(),
                maskStrokes = emptyList(),
                objectRemovalStrokes = emptyList(),
                layers = listOf(EditorLayer(id = "base_image", name = "Original Image", type = LayerType.IMAGE))
            )
        }
        showMessage("All adjustments reset to original")
    }

    fun setArtisticPreset(preset: ArtisticColorPreset) {
        updateDocument(
            actionLabel = if (preset == ArtisticColorPreset.NONE) "Preset: Original" else "Preset: ${preset.label}"
        ) { doc ->
            doc.copy(
                artisticPreset = preset,
                artisticPresetIntensity = if (preset == ArtisticColorPreset.NONE) 1f else doc.artisticPresetIntensity.coerceAtLeast(0.2f)
            )
        }
    }

    fun setArtisticPresetIntensity(intensity: Float) {
        updateDocument(
            actionLabel = "Preset Intensity",
            coalesceKey = "artistic_preset_intensity"
        ) { doc ->
            doc.copy(artisticPresetIntensity = intensity.coerceIn(0f, 1f))
        }
    }

    // --- Watermark Actions ---
    fun updateWatermark(
        recordUndo: Boolean = true,
        actionLabel: String? = null,
        coalesceKey: String? = null,
        transform: (WatermarkConfig) -> WatermarkConfig
    ) {
        updateDocument(
            recordUndo = recordUndo,
            actionLabel = actionLabel,
            coalesceKey = coalesceKey
        ) { doc ->
            doc.copy(watermark = transform(doc.watermark))
        }
    }

    fun setWatermarkAnchor(anchor: WatermarkAnchor) {
        updateWatermark(actionLabel = "Watermark: ${anchor.label}") { wm ->
            wm.copy(anchor = anchor, posX = anchor.defaultX, posY = anchor.defaultY, tiled = false)
        }
    }

    fun setWatermarkImageUri(uri: Uri) {
        viewModelScope.launch {
            val path = repository.importOverlayFile(uri) ?: run {
                showMessage("Could not load watermark image")
                return@launch
            }
            updateWatermark(actionLabel = "Watermark: Image") { wm ->
                wm.copy(mode = WatermarkMode.IMAGE, imagePath = path)
            }
            showMessage("Image watermark applied")
        }
    }

    fun useBundledIconAsWatermark() {
        updateWatermark(actionLabel = "Watermark: Rongtuli Mark") { wm ->
            wm.copy(mode = WatermarkMode.IMAGE, imagePath = WatermarkConfig.BUNDLED_ICON_KEY)
        }
        showMessage("Rongtuli studio mark applied")
    }

    fun clearWatermark() {
        updateWatermark(actionLabel = "Remove Watermark") { wm ->
            wm.copy(mode = WatermarkMode.NONE)
        }
        showMessage("Watermark removed")
    }

    fun setActiveTool(tab: EditorToolTab) {
        _editorState.update { it.copy(activeTool = tab) }
    }

    fun toggleBeforeAfter() {
        _editorState.update { it.copy(showBeforeAfter = !it.showBeforeAfter) }
    }

    fun toggleFullScreen() {
        _editorState.update { it.copy(fullScreenPreview = !it.fullScreenPreview) }
    }

    fun selectLayer(id: String) {
        _editorState.update { it.copy(selectedLayerId = id) }
    }

    fun setBrushConfig(
        tool: BrushToolType? = null,
        color: Int? = null,
        widthRatio: Float? = null,
        opacity: Float? = null,
        hardness: Float? = null,
        filled: Boolean? = null,
        polygonSides: Int? = null
    ) {
        _editorState.update {
            it.copy(
                activeBrush = tool ?: it.activeBrush,
                brushColor = color ?: it.brushColor,
                brushWidthRatio = widthRatio ?: it.brushWidthRatio,
                brushOpacity = opacity ?: it.brushOpacity,
                brushHardness = hardness ?: it.brushHardness,
                shapeFilled = filled ?: it.shapeFilled,
                polygonSides = polygonSides ?: it.polygonSides
            )
        }
    }

    // --- Smart / ML Actions ---
    fun runAutoEnhance() {
        val src = _editorState.value.originalBitmap ?: return
        viewModelScope.launch {
            _editorState.update { it.copy(isProcessing = true, statusMessage = "Analyzing histogram...") }
            val result = withContext(Dispatchers.Default) { ImageProcessor.analyzeHistogramAndAutoEnhance(src) }
            val adj = result.adjustments
            _editorState.update { it.copy(autoEnhanceResult = result, isProcessing = false, statusMessage = null) }
            updateDocument(actionLabel = "Auto-Enhance") {
                it.copy(adjustments = adj, smartEnhance = SmartEnhanceMode.AUTO_ENHANCE)
            }
            val bStr = formatSignedDelta(adj.brightness)
            val cStr = formatSignedDelta(adj.contrast)
            val sStr = formatSignedDelta(adj.saturation)
            showMessage("Auto-Enhance applied • Bright $bStr, Contrast $cStr, Sat $sStr")
        }
    }

    private fun formatSignedDelta(v: Float): String {
        val iv = kotlin.math.round(v).toInt()
        return if (iv >= 0) "+$iv" else "$iv"
    }

    fun toggleFaceOverlay() {
        _editorState.update { it.copy(showFaceOverlay = !it.showFaceOverlay) }
    }

    fun runAutoPortraitRetouch() {
        val src = _editorState.value.originalBitmap ?: return
        viewModelScope.launch {
            _editorState.update { it.copy(isProcessing = true, statusMessage = "Detecting face via ML Kit...") }
            val face = _editorState.value.detectedFace ?: OnDeviceMlEngine.detectPrimaryFace(src)
            val analysis = withContext(Dispatchers.Default) {
                ImageEffectsProcessor.computeAutoPortraitRetouch(src, face)
            }
            _editorState.update {
                it.copy(
                    detectedFace = face,
                    portraitAutoAnalysis = analysis,
                    showFaceOverlay = face != null,
                    isProcessing = false,
                    statusMessage = null
                )
            }
            updateDocument(actionLabel = "Auto Portrait Retouch") { doc ->
                doc.copy(portrait = analysis.config)
            }
            val smoothPct = (analysis.config.skinSmoothing * 100).toInt()
            val lightPct = (analysis.config.portraitLighting * 100).toInt()
            val label = if (face != null) "ML Kit face detected" else "Portrait auto-zone"
            showMessage("$label • Skin Smooth $smoothPct%, Studio Light $lightPct%")
        }
    }

    fun resetPortraitEdits() {
        updateDocument(actionLabel = "Reset Portrait") { doc ->
            doc.copy(portrait = PortraitBeautyConfig())
        }
        showMessage("Portrait retouching reset")
    }

    fun runAutoBackgroundRemove(targetMode: BackgroundMode = BackgroundMode.TRANSPARENT) {
        val src = _editorState.value.originalBitmap ?: return
        viewModelScope.launch {
            _editorState.update { it.copy(isProcessing = true, statusMessage = "Running on-device ML segmentation...") }
            val existing = _editorState.value.subjectMask
            val mask = existing ?: OnDeviceMlEngine.segmentSubject(src, _editorState.value.document.background.edgeFeather)
            _editorState.update { it.copy(subjectMask = mask, isProcessing = false, statusMessage = null) }
            updateDocument { doc ->
                doc.copy(background = doc.background.copy(mode = targetMode))
            }
            showMessage("Subject segmented offline")
        }
    }

    fun setCustomBackgroundUri(uri: Uri) {
        viewModelScope.launch {
            val path = repository.importOverlayFile(uri) ?: return@launch
            if (_editorState.value.subjectMask == null) {
                runAutoBackgroundRemove(BackgroundMode.IMAGE)
            }
            updateDocument { doc ->
                doc.copy(background = doc.background.copy(mode = BackgroundMode.IMAGE, bgImagePath = path))
            }
        }
    }

    // --- Layer Operations ---
    fun addTextLayer(text: String, style: TextLayerStyle = TextLayerStyle(text = text)) {
        val newLayer = EditorLayer(
            name = text.take(18).ifBlank { "Text Layer" },
            type = LayerType.TEXT,
            textStyle = style.copy(text = text)
        )
        updateDocument { doc -> doc.copy(layers = doc.layers + newLayer) }
        _editorState.update { it.copy(selectedLayerId = newLayer.id) }
    }

    fun addTimestampWatermark() {
        val stamp = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault()).format(Date())
        addTextLayer(
            text = stamp,
            style = TextLayerStyle(
                text = stamp,
                fontKey = "jetbrains_mono",
                fontSizeRatio = 0.038f,
                color = 0xE6FFFFFF.toInt(),
                bgColor = 0x66000000,
                bold = false
            )
        )
    }

    fun addWatermarkLayer(label: String = "© Rongtuli") {
        val newLayer = EditorLayer(
            name = "Watermark",
            type = LayerType.TEXT,
            opacity = 0.45f,
            x = 0.72f,
            y = 0.90f,
            textStyle = TextLayerStyle(
                text = label,
                fontKey = "space_grotesk",
                fontSizeRatio = 0.04f,
                color = Color.WHITE,
                bold = true,
                shadowRadius = 4f
            )
        )
        updateDocument { it.copy(layers = it.layers + newLayer) }
        _editorState.update { it.copy(selectedLayerId = newLayer.id) }
    }

    fun addStickerLayer(glyph: String, label: String = "Sticker") {
        val newLayer = EditorLayer(
            name = label,
            type = LayerType.STICKER,
            stickerGlyph = glyph
        )
        updateDocument { it.copy(layers = it.layers + newLayer) }
        _editorState.update { it.copy(selectedLayerId = newLayer.id) }
    }

    fun addImageOverlayLayer(uri: Uri) {
        viewModelScope.launch {
            val path = repository.importOverlayFile(uri) ?: return@launch
            val newLayer = EditorLayer(
                name = "Overlay Logo",
                type = LayerType.IMAGE,
                imagePath = path,
                scale = 0.65f
            )
            updateDocument { it.copy(layers = it.layers + newLayer) }
            _editorState.update { it.copy(selectedLayerId = newLayer.id) }
        }
    }

    fun addFrameLayer(frame: FrameStyle) {
        updateDocument { doc ->
            val withoutFrame = doc.layers.filterNot { it.type == LayerType.FRAME }
            val newFrame = EditorLayer(name = "${frame.styleName} Frame", type = LayerType.FRAME, frameStyle = frame)
            doc.copy(layers = withoutFrame + newFrame)
        }
    }

    fun removeFrameLayer() {
        updateDocument { doc -> doc.copy(layers = doc.layers.filterNot { it.type == LayerType.FRAME }) }
    }

    fun addAdjustmentLayer() {
        val newLayer = EditorLayer(
            name = "Vivid Boost Layer",
            type = LayerType.ADJUSTMENT,
            opacity = 0.7f,
            blendMode = BlendModeType.OVERLAY,
            adjustmentDelta = ImageAdjustments(contrast = 20f, vibrance = 22f, clarity = 14f)
        )
        updateDocument { it.copy(layers = it.layers + newLayer) }
        _editorState.update { it.copy(selectedLayerId = newLayer.id) }
    }

    fun addStroke(stroke: DrawingStroke) {
        val tool = stroke.tool
        if (tool == BrushToolType.COLOR_PICKER) {
            val preview = _editorState.value.previewBitmap ?: return
            val pt = stroke.points.lastOrNull() ?: return
            val px = (pt.x * preview.width).toInt().coerceIn(0, preview.width - 1)
            val py = (pt.y * preview.height).toInt().coerceIn(0, preview.height - 1)
            val picked = preview.getPixel(px, py)
            setBrushConfig(color = picked, tool = BrushToolType.PAINTBRUSH)
            showMessage("Color sampled: #${Integer.toHexString(picked).uppercase()}")
            return
        }
        if (tool == BrushToolType.MASK_ERASE || tool == BrushToolType.MASK_RESTORE) {
            if (_editorState.value.subjectMask == null) {
                runAutoBackgroundRemove(BackgroundMode.TRANSPARENT)
            }
            updateDocument { doc ->
                doc.copy(maskStrokes = doc.maskStrokes + stroke)
            }
            return
        }
        if (tool == BrushToolType.OBJECT_REMOVE) {
            updateDocument { doc ->
                doc.copy(objectRemovalStrokes = doc.objectRemovalStrokes + stroke)
            }
            return
        }
        updateDocument { doc ->
            val existingDrawing = doc.layers.lastOrNull { it.type == LayerType.DRAWING && !it.locked }
            if (existingDrawing != null) {
                val updated = existingDrawing.copy(strokes = existingDrawing.strokes + stroke)
                doc.copy(layers = doc.layers.map { if (it.id == existingDrawing.id) updated else it })
            } else {
                val newLayer = EditorLayer(
                    name = "Drawing Layer",
                    type = LayerType.DRAWING,
                    strokes = listOf(stroke)
                )
                doc.copy(layers = doc.layers + newLayer)
            }
        }
    }

    fun updateLayer(layerId: String, updater: (EditorLayer) -> EditorLayer) {
        updateDocument { doc ->
            doc.copy(layers = doc.layers.map { if (it.id == layerId) updater(it) else it })
        }
    }

    fun duplicateLayer(layerId: String) {
        updateDocument { doc ->
            val target = doc.layers.find { it.id == layerId } ?: return@updateDocument doc
            val copy = target.copy(
                id = UUID.randomUUID().toString(),
                name = "${target.name} Copy",
                x = (target.x + 0.05f).coerceAtMost(0.92f),
                y = (target.y + 0.05f).coerceAtMost(0.92f)
            )
            doc.copy(layers = doc.layers + copy)
        }
    }

    fun deleteLayer(layerId: String) {
        if (layerId == "base_image") {
            showMessage("Original image layer cannot be deleted (hide it instead)")
            return
        }
        updateDocument { doc -> doc.copy(layers = doc.layers.filterNot { it.id == layerId }) }
        _editorState.update { it.copy(selectedLayerId = "base_image") }
    }

    fun moveLayerOrder(layerId: String, moveUp: Boolean) {
        updateDocument { doc ->
            val list = doc.layers.toMutableList()
            val idx = list.indexOfFirst { it.id == layerId }
            if (idx <= 0) return@updateDocument doc // keep base_image at index 0
            val targetIdx = if (moveUp) (idx + 1).coerceAtMost(list.lastIndex) else (idx - 1).coerceAtLeast(1)
            if (idx == targetIdx) return@updateDocument doc
            val item = list.removeAt(idx)
            list.add(targetIdx, item)
            doc.copy(layers = list)
        }
    }

    fun mergeVisibleLayers() {
        val currentPreview = _editorState.value.previewBitmap ?: return
        viewModelScope.launch {
            val (file, bmp) = repository.importBitmapForProject(currentPreview.copy(Bitmap.Config.ARGB_8888, false), "merged")
            _editorState.update { it.copy(originalBitmap = bmp) }
            historyThumbSource = ImageProcessor.scaleDownIfNeeded(bmp, 240)
            updateDocument { doc ->
                doc.copy(
                    sourceImagePath = file.absolutePath,
                    adjustments = ImageAdjustments(),
                    filter = FilterPreset.ORIGINAL,
                    quickColorFilter = QuickColorFilter.NONE,
                    quickFilterIntensity = 1f,
                    artisticPreset = ArtisticColorPreset.NONE,
                    artisticPresetIntensity = 1f,
                    specialEffect = SpecialEffectType.NONE,
                    background = BackgroundConfig(),
                    portrait = PortraitBeautyConfig(),
                    watermark = WatermarkConfig(),
                    maskStrokes = emptyList(),
                    objectRemovalStrokes = emptyList(),
                    layers = listOf(EditorLayer(id = "base_image", name = "Merged Image", type = LayerType.IMAGE))
                )
            }
            showMessage("Visible layers merged into clean base layer")
        }
    }

    // --- Rendering & Saving ---
    private fun scheduleRender(immediate: Boolean = false) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            if (!immediate) delay(35)
            val st = _editorState.value
            val src = st.originalBitmap ?: return@launch
            val rendered = withContext(Dispatchers.Default) {
                ImageProcessor.renderDocument(
                    context = appContext,
                    originalSource = src,
                    doc = st.document,
                    subjectMask = st.subjectMask,
                    faceData = st.detectedFace,
                    maxDimension = 1200,
                    bakeQuickColorFilter = false
                )
            }
            _editorState.update { it.copy(previewBitmap = rendered) }
        }
    }

    private fun scheduleAutoSave() {
        if (!settings.value.autoSaveEnabled) return
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(2000)
            val st = _editorState.value
            val preview = st.previewBitmap ?: return@launch
            if (st.document.sourceImagePath.isNotBlank()) {
                repository.saveProject(st.document, preview, isDraft = true)
            }
        }
    }

    fun saveCurrentProject(customName: String? = null) {
        viewModelScope.launch {
            val st = _editorState.value
            val preview = st.previewBitmap ?: return@launch
            val bakedPreview = withContext(Dispatchers.Default) {
                var working = preview
                if (st.document.quickColorFilter != QuickColorFilter.NONE) {
                    working = ImageProcessor.applyQuickColorFilter(working, st.document.quickColorFilter, st.document.quickFilterIntensity)
                }
                if (st.document.artisticPreset != ArtisticColorPreset.NONE) {
                    val graded = ImageProcessor.applyArtisticPreset(working, st.document.artisticPreset, st.document.artisticPresetIntensity)
                    if (working !== preview) working.recycle()
                    working = graded
                }
                working
            }
            val namedDoc = if (!customName.isNullOrBlank()) st.document.copy(projectName = customName) else st.document
            _editorState.update { it.copy(document = namedDoc) }
            repository.saveProject(namedDoc, bakedPreview, isDraft = false)
            if (bakedPreview !== preview) bakedPreview.recycle()
            _recoverableDraft.value = null
            refreshStorageStats()
            showMessage("Project saved: ${namedDoc.projectName}")
        }
    }

    fun exportCurrentProject(options: ExportOptions, onResult: (ExportResult?) -> Unit) {
        viewModelScope.launch {
            val st = _editorState.value
            val src = st.originalBitmap ?: run { onResult(null); return@launch }
            _editorState.update { it.copy(isProcessing = true, statusMessage = "Rendering full-resolution export...") }
            val result = runCatching {
                val maxExportDim = when (options.resolutionPreset) {
                    com.example.engine.ResolutionPreset.UHD_8K -> 4096
                    com.example.engine.ResolutionPreset.UHD_4K -> 3840
                    else -> 2800
                }
                val fullRender = withContext(Dispatchers.Default) {
                    ImageProcessor.renderDocument(
                        context = appContext,
                        originalSource = src,
                        doc = st.document,
                        subjectMask = st.subjectMask,
                        faceData = st.detectedFace,
                        maxDimension = maxExportDim
                    )
                }
                val res = ImageCodecManager.exportToGallery(appContext, fullRender, options, st.document.sourceImagePath)
                repository.recordSavedExport(res)
                repository.saveProject(st.document, fullRender, isDraft = false)
                fullRender.recycle()
                refreshStorageStats()
                res
            }.getOrNull()

            _editorState.update { it.copy(isProcessing = false, statusMessage = null) }
            if (result != null) {
                showMessage("Saved ${result.format.label} (${result.width}×${result.height}) to Gallery")
            } else {
                showMessage("Export failed — try lowering resolution or freeing storage")
            }
            onResult(result)
        }
    }

    // --- Project Management actions ---
    fun renameProject(id: String, name: String) = viewModelScope.launch {
        repository.renameProject(id, name)
        showMessage("Project renamed")
    }

    fun duplicateProject(id: String) = viewModelScope.launch {
        repository.duplicateProject(id)
        showMessage("Project duplicated")
    }

    fun deleteProject(entity: ProjectEntity) = viewModelScope.launch {
        repository.deleteProject(entity)
        refreshStorageStats()
        showMessage("Project deleted")
    }

    fun exportProjectBundle(entity: ProjectEntity) = viewModelScope.launch {
        val file = repository.exportProjectJsonFile(entity)
        ImageCodecManager.shareFile(appContext, file, "application/json")
    }

    fun deleteSavedExport(entity: SavedExportEntity) = viewModelScope.launch {
        repository.deleteSavedExport(entity)
        refreshStorageStats()
        showMessage("Saved image removed from history")
    }

    // --- Batch Processing Utility StateFlow & Actions ---
    fun addBatchUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _batchState.update { st ->
            val existingUris = st.items.mapNotNull { it.uri }.toSet()
            val startIdx = st.items.size + 1
            val newItems = uris.filterNot { it in existingUris }.mapIndexed { offset, uri ->
                val rawName = uri.lastPathSegment?.substringAfterLast('/')?.take(28).orEmpty()
                val label = rawName.ifBlank { "Photo_${startIdx + offset}" }
                BatchQueueItem(uri = uri, displayName = label)
            }
            st.copy(items = st.items + newItems)
        }
    }

    fun addBatchSamplePhotos() {
        _batchState.update { st ->
            val idx = st.items.size + 1
            val samples = listOf(
                BatchQueueItem(
                    sampleResId = R.drawable.img_sample_studio_1796529274050,
                    displayName = "Studio_Portrait_$idx"
                ),
                BatchQueueItem(
                    sampleResId = R.drawable.img_studio_hero_1796529283167,
                    displayName = "Studio_Optics_${idx + 1}"
                )
            )
            st.copy(items = st.items + samples)
        }
        showMessage("Added 2 studio sample photos to batch queue")
    }

    fun removeBatchItem(id: String) {
        if (_batchState.value.isProcessing) return
        _batchState.update { st -> st.copy(items = st.items.filterNot { it.id == id }) }
    }

    fun clearBatchQueue() {
        if (_batchState.value.isProcessing) return
        _batchState.update { st ->
            st.copy(items = emptyList(), processedCount = 0, totalCount = 0, currentItemName = null)
        }
    }

    fun updateBatchConfig(transform: (BatchOperationConfig) -> BatchOperationConfig) {
        _batchState.update { st ->
            st.copy(
                config = transform(st.config),
                items = st.items.map { item ->
                    if (item.status == BatchItemStatus.COMPLETED || item.status == BatchItemStatus.FAILED) {
                        item.copy(status = BatchItemStatus.QUEUED, errorMessage = null)
                    } else item
                }
            )
        }
    }

    fun resetBatchConfig() {
        updateBatchConfig { BatchOperationConfig() }
        showMessage("Batch operations reset")
    }

    fun cancelBatchProcessing() {
        batchJob?.cancel()
        batchJob = null
        _batchState.update { st ->
            st.copy(
                isProcessing = false,
                currentItemName = null,
                items = st.items.map {
                    if (it.status == BatchItemStatus.PROCESSING) it.copy(status = BatchItemStatus.QUEUED) else it
                }
            )
        }
        showMessage("Batch processing cancelled")
    }

    fun runBatchProcessing() {
        val current = _batchState.value
        if (current.isProcessing || current.items.isEmpty()) return
        val configSnapshot = current.config
        val queueSnapshot = current.items

        batchJob?.cancel()
        batchJob = viewModelScope.launch {
            _batchState.update {
                it.copy(
                    isProcessing = true,
                    processedCount = 0,
                    totalCount = queueSnapshot.size,
                    currentItemName = queueSnapshot.firstOrNull()?.displayName,
                    items = queueSnapshot.map { item ->
                        item.copy(status = BatchItemStatus.QUEUED, errorMessage = null)
                    }
                )
            }

            var successCount = 0
            var failCount = 0

            for ((idx, item) in queueSnapshot.withIndex()) {
                _batchState.update { st ->
                    st.copy(
                        currentItemName = item.displayName,
                        items = st.items.map {
                            if (it.id == item.id) it.copy(status = BatchItemStatus.PROCESSING) else it
                        }
                    )
                }

                val result = withContext(Dispatchers.Default) {
                    runCatching {
                        BatchProcessor.processAndExportItem(appContext, item, configSnapshot, idx)
                    }.getOrNull()
                }

                if (result != null) {
                    repository.recordSavedExport(result)
                    successCount++
                    _batchState.update { st ->
                        st.copy(
                            processedCount = idx + 1,
                            items = st.items.map {
                                if (it.id == item.id) {
                                    it.copy(
                                        status = BatchItemStatus.COMPLETED,
                                        outputPath = result.savedFile.absolutePath,
                                        outputDimensions = "${result.width}×${result.height}",
                                        outputSizeBytes = result.fileSizeBytes
                                    )
                                } else it
                            }
                        )
                    }
                } else {
                    failCount++
                    _batchState.update { st ->
                        st.copy(
                            processedCount = idx + 1,
                            items = st.items.map {
                                if (it.id == item.id) {
                                    it.copy(
                                        status = BatchItemStatus.FAILED,
                                        errorMessage = "Could not decode or export image"
                                    )
                                } else it
                            }
                        )
                    }
                }
            }

            _batchState.update { it.copy(isProcessing = false, currentItemName = null) }
            refreshStorageStats()
            val summary = if (failCount == 0) {
                "Batch complete: $successCount image(s) saved to Pictures/Photo Studio Pro"
            } else {
                "Batch finished: $successCount saved, $failCount failed"
            }
            showMessage(summary)
        }
    }
}
