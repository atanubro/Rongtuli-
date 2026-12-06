package com.example.ui.editor

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.FilterFrames
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PhotoFilter
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.StudioSettings
import com.example.engine.BrushToolType
import com.example.engine.DrawingStroke
import com.example.engine.ImageCodecManager
import com.example.engine.ImageExifMetadata
import com.example.engine.LayerType
import com.example.engine.StrokePoint
import com.example.engine.WatermarkAnchor
import com.example.ui.EditorToolTab
import com.example.ui.EditorUiState
import com.example.ui.StudioViewModel
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.StudioCyan
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun EditorScreen(
    viewModel: StudioViewModel,
    state: EditorUiState,
    settings: StudioSettings,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    var showExportDialog by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showExifSheet by remember { mutableStateOf(false) }
    var lastExportedFile by remember { mutableStateOf<java.io.File?>(null) }

    val customBgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let { viewModel.setCustomBackgroundUri(it) }
    }
    val overlayLogoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let { viewModel.addImageOverlayLayer(it) }
    }
    val watermarkImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let { viewModel.setWatermarkImageUri(it) }
    }
    val customFontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val outFile = java.io.File(context.filesDir, "custom_font_${System.currentTimeMillis()}.ttf")
                context.contentResolver.openInputStream(uri)?.use { inp ->
                    outFile.outputStream().use { out -> inp.copyTo(out) }
                }
                val selId = state.selectedLayerId
                if (selId != null) {
                    viewModel.updateLayer(selId) { layer ->
                        val ts = layer.textStyle ?: return@updateLayer layer
                        layer.copy(textStyle = ts.copy(fontKey = outFile.absolutePath))
                    }
                    viewModel.showMessage("Custom font imported")
                }
            }.onFailure { viewModel.showMessage("Could not load font file") }
        }
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B14))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Top Toolbar
        if (!state.fullScreenPreview) {
            EditorTopToolbar(
                canUndo = historyState.canUndo,
                canRedo = historyState.canRedo,
                historyCount = historyState.undoCount,
                hasCameraExif = state.exifMetadata?.hasCameraExif == true,
                compareActive = state.showBeforeAfter,
                layersActive = state.activeTool == EditorToolTab.LAYERS,
                onBack = onBack,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onHistory = { showHistorySheet = true },
                onExifInfo = { showExifSheet = true },
                onCompare = viewModel::toggleBeforeAfter,
                onLayers = { viewModel.setActiveTool(EditorToolTab.LAYERS) },
                onSave = { viewModel.saveCurrentProject() },
                onExport = { showExportDialog = true }
            )
        }

        // 2. Central Interactive Workspace Canvas
        val liveColorFilter = remember(
            state.document.quickColorFilter,
            state.document.quickFilterIntensity,
            state.document.artisticPreset,
            state.document.artisticPresetIntensity
        ) {
            ComposeColorMatrixSuite.buildCombinedComposeColorFilter(
                quickFilter = state.document.quickColorFilter,
                quickIntensity = state.document.quickFilterIntensity,
                artisticPreset = state.document.artisticPreset,
                presetIntensity = state.document.artisticPresetIntensity
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (state.activeTool == EditorToolTab.CROP && !state.fullScreenPreview && !state.showBeforeAfter) {
                InteractiveCropCanvas(
                    sourceImagePath = state.document.sourceImagePath,
                    fallbackBitmap = state.originalBitmap,
                    cropTransform = state.document.cropTransform,
                    liveColorFilter = liveColorFilter,
                    onCropRectChanged = { l, t, r, b ->
                        viewModel.updateDocument(recordUndo = true) { doc ->
                            doc.copy(
                                cropTransform = doc.cropTransform.copy(
                                    cropLeft = l,
                                    cropTop = t,
                                    cropRight = r,
                                    cropBottom = b
                                )
                            )
                        }
                    }
                )
            } else {
                InteractiveEditorCanvas(
                    state = state,
                    viewModel = viewModel,
                    liveColorFilter = liveColorFilter,
                    onTapInfo = { showExifSheet = true }
                )
            }

            // Fullscreen Preview toggle pill
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clickable { viewModel.toggleFullScreen() }
                    .testTag("editor_fullscreen_btn"),
                shape = CircleShape,
                color = Color(0xAA0B1120)
            ) {
                Icon(
                    imageVector = if (state.fullScreenPreview) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                    contentDescription = "Toggle full screen preview",
                    tint = Color.White,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(20.dp)
                )
            }

            // Live processing indicator
            if (state.isProcessing) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xDD0B1120)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = StudioCyan)
                        Text(state.statusMessage ?: "Processing...", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // 3. Expandable Tool Control Panel + 12-Tool Bottom Dock
        if (!state.fullScreenPreview) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Active Tool Panel
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 128.dp, max = 236.dp)
                    ) {
                        when (state.activeTool) {
                            EditorToolTab.ADJUST -> AdjustPanel(state = state, viewModel = viewModel)
                            EditorToolTab.PRESETS -> PresetsPanel(state = state, viewModel = viewModel)
                            EditorToolTab.CROP -> CropPanel(state = state, viewModel = viewModel)
                            EditorToolTab.RESIZE -> ResizeCanvasPanel(state = state, viewModel = viewModel)
                            EditorToolTab.FILTERS -> FiltersPanel(state = state, viewModel = viewModel)
                            EditorToolTab.EFFECTS -> EffectsPanel(state = state, viewModel = viewModel)
                            EditorToolTab.WATERMARK -> WatermarkPanel(
                                state = state,
                                viewModel = viewModel,
                                onPickWatermarkImage = {
                                    watermarkImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            )
                            EditorToolTab.HISTORY -> VisualHistoryPanel(
                                historyState = historyState,
                                historyThumbnails = state.historyThumbnails,
                                fallbackBitmap = state.previewBitmap ?: state.originalBitmap,
                                onUndo = viewModel::undo,
                                onRedo = viewModel::redo,
                                onJumpToIndex = viewModel::jumpToHistory,
                                onOpenFullSheet = { showHistorySheet = true }
                            )
                            EditorToolTab.BACKGROUND -> BackgroundPanel(
                                state = state,
                                viewModel = viewModel,
                                onPickBgImage = {
                                    customBgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            )
                            EditorToolTab.RETOUCH -> PortraitRetouchPanel(state = state, viewModel = viewModel)
                            EditorToolTab.DRAWING -> DrawingPanel(state = state, viewModel = viewModel)
                            EditorToolTab.TEXT -> TextPanel(
                                state = state,
                                viewModel = viewModel,
                                onImportFont = { customFontPicker.launch(arrayOf("font/*", "application/x-font-ttf", "*/*")) }
                            )
                            EditorToolTab.STICKERS -> StickersPanel(
                                state = state,
                                viewModel = viewModel,
                                onPickLogoImage = {
                                    overlayLogoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            )
                            EditorToolTab.FRAMES -> FramesPanel(state = state, viewModel = viewModel)
                            EditorToolTab.LAYERS -> LayersPanel(state = state, viewModel = viewModel)
                        }
                    }

                    // Bottom Tool Dock
                    EditorBottomToolDock(
                        activeTool = state.activeTool,
                        onSelectTool = viewModel::setActiveTool
                    )
                }
            }
        }
    }

    if (showHistorySheet) {
        EditHistoryBottomSheet(
            historyState = historyState,
            historyThumbnails = state.historyThumbnails,
            fallbackBitmap = state.previewBitmap ?: state.originalBitmap,
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            onJumpToIndex = { idx ->
                viewModel.jumpToHistory(idx)
                showHistorySheet = false
            },
            onClearHistory = {
                viewModel.clearEditHistory()
                showHistorySheet = false
            },
            onDismiss = { showHistorySheet = false }
        )
    }

    if (showExifSheet) {
        val meta = state.exifMetadata ?: ImageExifMetadata(
            displayName = state.document.projectName,
            widthPx = state.originalBitmap?.width ?: 0,
            heightPx = state.originalBitmap?.height ?: 0
        )
        ExifMetadataBottomSheet(
            metadata = meta,
            onDismiss = { showExifSheet = false }
        )
    }

    if (showExportDialog) {
        ExportDialog(
            state = state,
            settings = settings,
            lastExportedFile = lastExportedFile,
            onDismiss = { showExportDialog = false },
            onExport = { opts ->
                viewModel.exportCurrentProject(opts) { res ->
                    lastExportedFile = res?.savedFile
                }
            },
            onShareLast = { file ->
                ImageCodecManager.shareFile(context, file, "image/*")
            }
        )
    }
}

@Composable
private fun EditorTopToolbar(
    canUndo: Boolean,
    canRedo: Boolean,
    historyCount: Int,
    hasCameraExif: Boolean,
    compareActive: Boolean,
    layersActive: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onHistory: () -> Unit,
    onExifInfo: () -> Unit,
    onCompare: () -> Unit,
    onLayers: () -> Unit,
    onSave: () -> Unit,
    onExport: () -> Unit
) {
    Surface(
        color = Color(0xFF0C1220),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.size(40.dp).testTag("editor_undo_btn")) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (canUndo) Color.White else Color(0xFF475569)
                    )
                }
                IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.size(40.dp).testTag("editor_redo_btn")) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (canRedo) Color.White else Color(0xFF475569)
                    )
                }
                IconButton(onClick = onHistory, modifier = Modifier.size(40.dp).testTag("editor_history_btn")) {
                    Icon(
                        Icons.Filled.History,
                        contentDescription = "Edit history stack ($historyCount steps)",
                        tint = if (historyCount > 0) StudioCyan else Color.White
                    )
                }
                IconButton(onClick = onExifInfo, modifier = Modifier.size(40.dp).testTag("editor_exif_info_btn")) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = "Image EXIF metadata",
                        tint = if (hasCameraExif) StudioCyan else Color.White
                    )
                }
                IconButton(onClick = onCompare, modifier = Modifier.size(40.dp).testTag("editor_compare_btn")) {
                    Icon(
                        Icons.Filled.Compare,
                        contentDescription = "Before and after comparison",
                        tint = if (compareActive) StudioCyan else Color.White
                    )
                }
                IconButton(onClick = onLayers, modifier = Modifier.size(40.dp).testTag("editor_layers_btn")) {
                    Icon(
                        Icons.Filled.Layers,
                        contentDescription = "Layers",
                        tint = if (layersActive) StudioCyan else Color.White
                    )
                }
                IconButton(onClick = onSave, modifier = Modifier.size(40.dp).testTag("editor_save_btn")) {
                    Icon(Icons.Filled.Save, contentDescription = "Save Project", tint = Color.White)
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ElectricBlue,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .clickable(onClick = onExport)
                    .testTag("editor_export_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("Export", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun InteractiveEditorCanvas(
    state: EditorUiState,
    viewModel: StudioViewModel,
    liveColorFilter: androidx.compose.ui.graphics.ColorFilter?,
    onTapInfo: () -> Unit
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    val liveStrokePoints = remember { mutableStateListOf<StrokePoint>() }

    val isDrawingActive = state.activeTool == EditorToolTab.DRAWING ||
        (state.activeTool == EditorToolTab.BACKGROUND &&
            (state.activeBrush == BrushToolType.MASK_ERASE || state.activeBrush == BrushToolType.MASK_RESTORE))

    val isDraggingWatermark = !isDrawingActive && !state.showBeforeAfter &&
        state.activeTool == EditorToolTab.WATERMARK &&
        state.document.watermark.isActive() &&
        !state.document.watermark.tiled

    val selectedLayer = state.document.layers.find { it.id == state.selectedLayerId }
    val isDraggingOverlayLayer = !isDrawingActive && !isDraggingWatermark && !state.showBeforeAfter &&
        (state.activeTool == EditorToolTab.TEXT || state.activeTool == EditorToolTab.STICKERS) &&
        selectedLayer != null && !selectedLayer.locked &&
        (selectedLayer.type == LayerType.TEXT || selectedLayer.type == LayerType.STICKER ||
            (selectedLayer.type == LayerType.IMAGE && selectedLayer.id != "base_image"))

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B14))
            .testTag("editor_canvas_box"),
        contentAlignment = Alignment.Center
    ) {
        val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val previewBmp: Bitmap? = state.previewBitmap
        val origBmp: Bitmap? = state.originalBitmap

        if (previewBmp == null) {
            Text("No image loaded", color = Color.Gray)
            return@BoxWithConstraints
        }

        val imgW = previewBmp.width.toFloat().coerceAtLeast(1f)
        val imgH = previewBmp.height.toFloat().coerceAtLeast(1f)
        val baseFitScale = min(boxW / imgW, boxH / imgH) * 0.94f
        val drawW = imgW * baseFitScale * zoom
        val drawH = imgH * baseFitScale * zoom
        val imgLeft = (boxW - drawW) / 2f + pan.x
        val imgTop = (boxH - drawH) / 2f + pan.y

        val gestureModifier = when {
            state.showBeforeAfter -> Modifier.pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    splitFraction = ((change.position.x - imgLeft) / drawW).coerceIn(0.05f, 0.95f)
                }
            }
            isDrawingActive -> Modifier.pointerInput(state.activeBrush, state.brushColor, state.brushWidthRatio, zoom, pan) {
                detectDragGestures(
                    onDragStart = { offset ->
                        liveStrokePoints.clear()
                        val nx = ((offset.x - imgLeft) / drawW).coerceIn(0f, 1f)
                        val ny = ((offset.y - imgTop) / drawH).coerceIn(0f, 1f)
                        liveStrokePoints.add(StrokePoint(nx, ny))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val nx = ((change.position.x - imgLeft) / drawW).coerceIn(0f, 1f)
                        val ny = ((change.position.y - imgTop) / drawH).coerceIn(0f, 1f)
                        liveStrokePoints.add(StrokePoint(nx, ny))
                    },
                    onDragEnd = {
                        if (liveStrokePoints.isNotEmpty()) {
                            viewModel.addStroke(
                                DrawingStroke(
                                    tool = state.activeBrush,
                                    points = liveStrokePoints.toList(),
                                    color = state.brushColor,
                                    widthRatio = state.brushWidthRatio,
                                    opacity = state.brushOpacity,
                                    hardness = state.brushHardness,
                                    filled = state.shapeFilled,
                                    polygonSides = state.polygonSides
                                )
                            )
                            liveStrokePoints.clear()
                        }
                    },
                    onDragCancel = { liveStrokePoints.clear() }
                )
            }.pointerInput(state.activeBrush, state.brushColor, zoom, pan) {
                detectTapGestures { offset ->
                    val nx = ((offset.x - imgLeft) / drawW).coerceIn(0f, 1f)
                    val ny = ((offset.y - imgTop) / drawH).coerceIn(0f, 1f)
                    viewModel.addStroke(
                        DrawingStroke(
                            tool = state.activeBrush,
                            points = listOf(StrokePoint(nx, ny)),
                            color = state.brushColor,
                            widthRatio = state.brushWidthRatio,
                            opacity = state.brushOpacity,
                            hardness = state.brushHardness
                        )
                    )
                }
            }
            isDraggingWatermark -> Modifier.pointerInput(drawW, drawH) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    viewModel.updateWatermark(coalesceKey = "watermark_pos") { wm ->
                        wm.copy(
                            posX = (wm.posX + dragAmount.x / drawW).coerceIn(0.05f, 0.95f),
                            posY = (wm.posY + dragAmount.y / drawH).coerceIn(0.05f, 0.95f),
                            anchor = WatermarkAnchor.CUSTOM
                        )
                    }
                }
            }
            isDraggingOverlayLayer -> Modifier.pointerInput(selectedLayer?.id, drawW, drawH) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val lid = selectedLayer?.id ?: return@detectDragGestures
                    viewModel.updateLayer(lid) { l ->
                        l.copy(
                            x = (l.x + dragAmount.x / drawW).coerceIn(0.05f, 0.95f),
                            y = (l.y + dragAmount.y / drawH).coerceIn(0.05f, 0.95f)
                        )
                    }
                }
            }
            else -> Modifier
                .pointerInput(Unit) {
                    detectTransformGestures { _, gesturePan, gestureZoom, _ ->
                        val nextZoom = (zoom * gestureZoom).coerceIn(0.8f, 6f)
                        zoom = nextZoom
                        pan = if (nextZoom <= 1.02f) Offset.Zero else pan + gesturePan
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        if (zoom > 1.2f) {
                            zoom = 1f; pan = Offset.Zero
                        } else {
                            zoom = 2.2f
                        }
                    })
                }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(gestureModifier)
        ) {
            val dstOffset = IntOffset(imgLeft.roundToInt(), imgTop.roundToInt())
            val dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1))

            // 1. Transparent Checkerboard Backdrop behind image bounds
            val cell = 18f
            val cols = (drawW / cell).toInt() + 1
            val rows = (drawH / cell).toInt() + 1
            clipRect(imgLeft, imgTop, imgLeft + drawW, imgTop + drawH) {
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        drawRect(
                            color = if ((r + c) % 2 == 0) Color(0xFF1F2937) else Color(0xFF334155),
                            topLeft = Offset(imgLeft + c * cell, imgTop + r * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
            }

            // 2. Render Edited Preview Bitmap (or Before/After Split)
            val previewImg = previewBmp.asImageBitmap()
            if (state.showBeforeAfter && origBmp != null) {
                val splitX = imgLeft + drawW * splitFraction
                clipRect(imgLeft, imgTop, splitX, imgTop + drawH) {
                    drawImage(image = origBmp.asImageBitmap(), dstOffset = dstOffset, dstSize = dstSize)
                }
                clipRect(splitX, imgTop, imgLeft + drawW, imgTop + drawH) {
                    drawImage(
                        image = previewImg,
                        dstOffset = dstOffset,
                        dstSize = dstSize,
                        colorFilter = liveColorFilter
                    )
                }
                drawLine(
                    color = StudioCyan,
                    start = Offset(splitX, imgTop),
                    end = Offset(splitX, imgTop + drawH),
                    strokeWidth = 4f
                )
                drawCircle(color = StudioCyan, radius = 16f, center = Offset(splitX, imgTop + drawH / 2f))
            } else {
                drawImage(
                    image = previewImg,
                    dstOffset = dstOffset,
                    dstSize = dstSize,
                    colorFilter = liveColorFilter
                )
            }

            // 3. Live in-progress drawing / object removal / mask stroke feedback
            if (liveStrokePoints.isNotEmpty()) {
                val strokeColor = when (state.activeBrush) {
                    BrushToolType.OBJECT_REMOVE -> Color(0xBBF43F5E)
                    BrushToolType.MASK_ERASE -> Color(0xBBEF4444)
                    BrushToolType.MASK_RESTORE -> Color(0xBB10B981)
                    else -> Color(state.brushColor).copy(alpha = state.brushOpacity)
                }
                val path = Path()
                liveStrokePoints.forEachIndexed { idx, pt ->
                    val sx = imgLeft + pt.x * drawW
                    val sy = imgTop + pt.y * drawH
                    if (idx == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
                }
                drawPath(
                    path = path,
                    color = strokeColor,
                    style = Stroke(
                        width = (state.brushWidthRatio * min(drawW, drawH)).coerceAtLeast(4f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // 4. Optional ML Kit Face Detection bounding box & facial landmarks guide in Retouch mode
            val face = state.detectedFace
            if (state.activeTool == EditorToolTab.RETOUCH && state.showFaceOverlay && face != null && !state.showBeforeAfter) {
                val fl = imgLeft + face.boundsNorm.left * drawW
                val ft = imgTop + face.boundsNorm.top * drawH
                val fw = (face.boundsNorm.right - face.boundsNorm.left) * drawW
                val fh = (face.boundsNorm.bottom - face.boundsNorm.top) * drawH
                drawRect(
                    color = StudioCyan.copy(alpha = 0.8f),
                    topLeft = Offset(fl, ft),
                    size = Size(fw, fh),
                    style = Stroke(width = 3f)
                )
                listOfNotNull(face.leftEyeNorm, face.rightEyeNorm, face.noseNorm, face.mouthNorm).forEach { pt ->
                    drawCircle(
                        color = StudioCyan,
                        radius = 6f,
                        center = Offset(imgLeft + pt.x * drawW, imgTop + pt.y * drawH)
                    )
                }
            }
        }

        // Before / After Pill Indicators
        if (state.showBeforeAfter) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(shape = CircleShape, color = Color(0xCC0B1120)) {
                    Text("BEFORE", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
                Surface(shape = CircleShape, color = ElectricBlue.copy(alpha = 0.85f)) {
                    Text("AFTER", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
        }

        // Resolution, Zoom & EXIF Info HUD pill
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clickable(onClick = onTapInfo)
                .testTag("canvas_exif_hud_pill"),
            shape = CircleShape,
            color = Color(0xAA0B1120)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Info, contentDescription = "View EXIF info", tint = StudioCyan, modifier = Modifier.size(13.dp))
                Text(
                    text = "${previewBmp.width}×${previewBmp.height} • ${(zoom * 100).roundToInt()}% • EXIF",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE2E8F0)
                )
            }
        }
    }
}

@Composable
private fun EditorBottomToolDock(
    activeTool: EditorToolTab,
    onSelectTool: (EditorToolTab) -> Unit
) {
    val items: List<Pair<EditorToolTab, ImageVector>> = listOf(
        EditorToolTab.ADJUST to Icons.Filled.Tune,
        EditorToolTab.PRESETS to Icons.Filled.ColorLens,
        EditorToolTab.CROP to Icons.Filled.Crop,
        EditorToolTab.FILTERS to Icons.Filled.PhotoFilter,
        EditorToolTab.WATERMARK to Icons.Filled.BrandingWatermark,
        EditorToolTab.HISTORY to Icons.Filled.History,
        EditorToolTab.EFFECTS to Icons.Filled.AutoAwesome,
        EditorToolTab.BACKGROUND to Icons.Filled.Wallpaper,
        EditorToolTab.RETOUCH to Icons.Filled.FaceRetouchingNatural,
        EditorToolTab.DRAWING to Icons.Filled.Brush,
        EditorToolTab.TEXT to Icons.Filled.Title,
        EditorToolTab.STICKERS to Icons.Filled.EmojiEmotions,
        EditorToolTab.FRAMES to Icons.Filled.FilterFrames,
        EditorToolTab.LAYERS to Icons.Filled.Layers,
        EditorToolTab.RESIZE to Icons.Filled.AspectRatio
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0C1220))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (tab, icon) ->
            val selected = activeTool == tab
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) ElectricBlue.copy(alpha = 0.22f) else Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) StudioCyan.copy(alpha = 0.7f) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelectTool(tab) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("editor_tab_${tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = tab.label,
                    tint = if (selected) StudioCyan else Color(0xFF94A3B8),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) Color.White else Color(0xFF94A3B8)
                )
            }
        }
    }
}
