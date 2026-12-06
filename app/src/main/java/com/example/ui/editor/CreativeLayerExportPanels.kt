package com.example.ui.editor

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StudioSettings
import com.example.engine.BlendModeType
import com.example.engine.BrushToolType
import com.example.engine.ExportFormat
import com.example.engine.ExportOptions
import com.example.engine.FrameStyle
import com.example.engine.LayerType
import com.example.engine.ResolutionPreset
import com.example.ui.EditorToolTab
import com.example.ui.EditorUiState
import com.example.ui.StudioViewModel
import com.example.ui.theme.StudioCyan
import java.io.File
import kotlin.math.roundToInt

private val STUDIO_SWATCHES = listOf(
    AndroidColor.WHITE, AndroidColor.BLACK, 0xFF3B82F6.toInt(), 0xFF22D3EE.toInt(),
    0xFF10B981.toInt(), 0xFFF59E0B.toInt(), 0xFFF43F5E.toInt(), 0xFFA855F7.toInt(), 0xFFFFD700.toInt()
)

@Composable
fun DrawingPanel(
    state: EditorUiState,
    viewModel: StudioViewModel
) {
    val drawTools = BrushToolType.entries.filter {
        it != BrushToolType.MASK_ERASE && it != BrushToolType.MASK_RESTORE
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(drawTools, key = { it.name }) { tool ->
                    FilterChip(
                        selected = state.activeBrush == tool,
                        onClick = { viewModel.setBrushConfig(tool = tool) },
                        label = { Text(tool.label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                STUDIO_SWATCHES.forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .border(if (state.brushColor == c) 2.5.dp else 1.dp, if (state.brushColor == c) StudioCyan else Color.Gray, CircleShape)
                            .clickable { viewModel.setBrushConfig(color = c) }
                    )
                }
                if (state.activeBrush in listOf(BrushToolType.RECTANGLE, BrushToolType.CIRCLE, BrushToolType.POLYGON)) {
                    FilterChip(
                        selected = state.shapeFilled,
                        onClick = { viewModel.setBrushConfig(filled = !state.shapeFilled) },
                        label = { Text(if (state.shapeFilled) "Filled" else "Outline") }
                    )
                }
            }
        }
        item {
            PrecisionSliderRow("Size", state.brushWidthRatio * 1000f, 5f..120f, 22f, "px", { v ->
                viewModel.setBrushConfig(widthRatio = v / 1000f)
            })
            PrecisionSliderRow("Opacity", state.brushOpacity * 100f, 10f..100f, 100f, "%", { v ->
                viewModel.setBrushConfig(opacity = v / 100f)
            })
            PrecisionSliderRow("Hardness", state.brushHardness * 100f, 10f..100f, 85f, "%", { v ->
                viewModel.setBrushConfig(hardness = v / 100f)
            })
        }
    }
}

@Composable
fun TextPanel(
    state: EditorUiState,
    viewModel: StudioViewModel,
    onImportFont: () -> Unit
) {
    val selectedTextLayer = state.document.layers.find { it.id == state.selectedLayerId && it.type == LayerType.TEXT }
        ?: state.document.layers.lastOrNull { it.type == LayerType.TEXT }
    var showAddDialog by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }

    val fonts = listOf(
        "space_grotesk" to "Space",
        "plus_jakarta" to "Jakarta",
        "jetbrains_mono" to "Mono",
        "playfair" to "Playfair",
        "pacifico" to "Pacifico",
        "serif" to "Serif"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        inputText = selectedTextLayer?.textStyle?.text ?: "Photo Studio Pro"
                        showAddDialog = true
                    },
                    modifier = Modifier.testTag("text_add_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Text")
                }
                FilledTonalButton(onClick = { viewModel.addWatermarkLayer() }) { Text("Watermark") }
                FilledTonalButton(onClick = { viewModel.addTimestampWatermark() }) {
                    Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Date Stamp")
                }
                FilledTonalButton(onClick = {
                    viewModel.setBrushConfig(tool = BrushToolType.PENCIL, color = AndroidColor.WHITE, widthRatio = 0.012f)
                    viewModel.setActiveTool(EditorToolTab.DRAWING)
                    viewModel.showMessage("Draw your digital signature directly on the canvas")
                }) {
                    Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Signature")
                }
                OutlinedButton(onClick = onImportFont) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import Font")
                }
            }
        }

        if (selectedTextLayer != null && selectedTextLayer.textStyle != null) {
            val style = selectedTextLayer.textStyle
            val lid = selectedTextLayer.id

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    fonts.forEach { (key, label) ->
                        FilterChip(
                            selected = style.fontKey == key,
                            onClick = { viewModel.updateLayer(lid) { it.copy(textStyle = style.copy(fontKey = key)) } },
                            label = { Text(label) }
                        )
                    }
                    IconButton(onClick = { viewModel.updateLayer(lid) { it.copy(textStyle = style.copy(bold = !style.bold)) } }) {
                        Icon(Icons.Filled.FormatBold, contentDescription = "Bold", tint = if (style.bold) StudioCyan else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { viewModel.updateLayer(lid) { it.copy(textStyle = style.copy(italic = !style.italic)) } }) {
                        Icon(Icons.Filled.FormatItalic, contentDescription = "Italic", tint = if (style.italic) StudioCyan else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { viewModel.updateLayer(lid) { it.copy(textStyle = style.copy(underline = !style.underline)) } }) {
                        Icon(Icons.Filled.FormatUnderlined, contentDescription = "Underline", tint = if (style.underline) StudioCyan else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilterChip(
                        selected = style.gradientColor2 != null,
                        onClick = {
                            val nextG = if (style.gradientColor2 == null) 0xFF22D3EE.toInt() else null
                            viewModel.updateLayer(lid) { it.copy(textStyle = style.copy(gradientColor2 = nextG)) }
                        },
                        label = { Text("Gradient") }
                    )
                    FilterChip(
                        selected = style.bgColor != AndroidColor.TRANSPARENT,
                        onClick = {
                            val nextBg = if (style.bgColor == AndroidColor.TRANSPARENT) 0x990F172A.toInt() else AndroidColor.TRANSPARENT
                            viewModel.updateLayer(lid) { it.copy(textStyle = style.copy(bgColor = nextBg)) }
                        },
                        label = { Text("Backdrop") }
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    STUDIO_SWATCHES.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(if (style.color == c) 2.5.dp else 1.dp, if (style.color == c) StudioCyan else Color.Gray, CircleShape)
                                .clickable { viewModel.updateLayer(lid) { it.copy(textStyle = style.copy(color = c)) } }
                        )
                    }
                }
            }

            item {
                PrecisionSliderRow("Size", selectedTextLayer.scale * 100f, 35f..250f, 100f, "%", { v ->
                    viewModel.updateLayer(lid) { it.copy(scale = v / 100f) }
                })
                PrecisionSliderRow("Rotation", selectedTextLayer.rotation, -180f..180f, 0f, "°", { v ->
                    viewModel.updateLayer(lid) { it.copy(rotation = v) }
                })
                PrecisionSliderRow("Curved Arc", style.curveAmount * 100f, -100f..100f, 0f, "", { v ->
                    viewModel.updateLayer(lid) { it.copy(textStyle = style.copy(curveAmount = v / 100f)) }
                })
                PrecisionSliderRow("Outline", style.outlineWidth, 0f..12f, 0f, "px", { v ->
                    viewModel.updateLayer(lid) { it.copy(textStyle = style.copy(outlineWidth = v)) }
                })
                PrecisionSliderRow("Shadow", style.shadowRadius, 0f..20f, 6f, "px", { v ->
                    viewModel.updateLayer(lid) { it.copy(textStyle = style.copy(shadowRadius = v)) }
                })
                PrecisionSliderRow("Spacing", style.letterSpacing * 100f, -10f..60f, 0f, "", { v ->
                    viewModel.updateLayer(lid) { it.copy(textStyle = style.copy(letterSpacing = v / 100f)) }
                })
                PrecisionSliderRow("Opacity", selectedTextLayer.opacity * 100f, 10f..100f, 100f, "%", { v ->
                    viewModel.updateLayer(lid) { it.copy(opacity = v / 100f) }
                })
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Unicode Text (EN / हिन्दी / বাংলা)") },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text("Enter text...") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (inputText.isNotBlank()) viewModel.addTextLayer(inputText.trim())
                    showAddDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun StickersPanel(
    state: EditorUiState,
    viewModel: StudioViewModel,
    onPickLogoImage: () -> Unit
) {
    val stickers = listOf(
        "✨", "🔥", "❤️", "⭐", "🎉", "🎂", "💐", "👑", "📸", "🎬",
        "🌈", "🦋", "🌸", "🏆", "💎", "🚀", "⚡", "🎵", "📍", "🏷️",
        "🇮🇳", "✈️", "💍", "☀️"
    )
    val selectedOverlay = state.document.layers.find {
        it.id == state.selectedLayerId && (it.type == LayerType.STICKER || (it.type == LayerType.IMAGE && it.id != "base_image"))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = onPickLogoImage) {
                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Custom Logo / Image")
            }
            Text("Drag on canvas to move", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(stickers) { glyph ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { viewModel.addStickerLayer(glyph, "Sticker $glyph") }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(glyph, fontSize = 24.sp)
                    }
                }
            }
        }

        if (selectedOverlay != null) {
            PrecisionSliderRow("Scale", selectedOverlay.scale * 100f, 30f..280f, 100f, "%", { v ->
                viewModel.updateLayer(selectedOverlay.id) { it.copy(scale = v / 100f) }
            })
            PrecisionSliderRow("Rotate", selectedOverlay.rotation, -180f..180f, 0f, "°", { v ->
                viewModel.updateLayer(selectedOverlay.id) { it.copy(rotation = v) }
            })
        }
    }
}

@Composable
fun FramesPanel(
    state: EditorUiState,
    viewModel: StudioViewModel
) {
    val activeFrame = state.document.layers.lastOrNull { it.type == LayerType.FRAME }
    val presets = listOf(
        FrameStyle(0.04f, AndroidColor.WHITE, 0f, "Classic White"),
        FrameStyle(0.06f, 0xFF0B1120.toInt(), 0.03f, "Darkroom"),
        FrameStyle(0.035f, 0xFF22D3EE.toInt(), 0.06f, "Neon Cyan"),
        FrameStyle(0.05f, 0xFFD97706.toInt(), 0.02f, "Gold Gallery"),
        FrameStyle(0.07f, 0xFFF8FAFC.toInt(), 0.08f, "Rounded Matte")
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = activeFrame == null,
                    onClick = viewModel::removeFrameLayer,
                    label = { Text("No Frame") }
                )
            }
            items(presets) { preset ->
                FilterChip(
                    selected = activeFrame?.frameStyle?.styleName == preset.styleName,
                    onClick = { viewModel.addFrameLayer(preset) },
                    label = { Text(preset.styleName) }
                )
            }
        }
        activeFrame?.frameStyle?.let { fs ->
            PrecisionSliderRow("Border Width", fs.borderWidthRatio * 100f, 1f..15f, 4f, "%", { v ->
                viewModel.updateLayer(activeFrame.id) { it.copy(frameStyle = fs.copy(borderWidthRatio = v / 100f)) }
            })
            PrecisionSliderRow("Corner Radius", fs.cornerRadiusRatio * 100f, 0f..20f, 0f, "%", { v ->
                viewModel.updateLayer(activeFrame.id) { it.copy(frameStyle = fs.copy(cornerRadiusRatio = v / 100f)) }
            })
        }
    }
}

@Composable
fun LayersPanel(
    state: EditorUiState,
    viewModel: StudioViewModel
) {
    val layers = state.document.layers.reversed() // top-most layer first in UI
    val selected = state.document.layers.find { it.id == state.selectedLayerId }
    var renameLayerId by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(onClick = viewModel::addAdjustmentLayer, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Adjustment Layer", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(onClick = viewModel::mergeVisibleLayers, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                Icon(Icons.Filled.MergeType, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Merge Visible", style = MaterialTheme.typography.labelMedium)
            }
        }

        if (selected != null) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Blend:", style = MaterialTheme.typography.labelSmall)
                BlendModeType.entries.forEach { bm ->
                    FilterChip(
                        selected = selected.blendMode == bm,
                        onClick = { viewModel.updateLayer(selected.id) { it.copy(blendMode = bm) } },
                        label = { Text(bm.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            PrecisionSliderRow("Layer Opacity", selected.opacity * 100f, 0f..100f, 100f, "%", { v ->
                viewModel.updateLayer(selected.id) { it.copy(opacity = v / 100f) }
            })
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(layers, key = { it.id }) { layer ->
                val isSel = layer.id == state.selectedLayerId
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = if (isSel) BorderStroke(1.dp, StudioCyan) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.selectLayer(layer.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(layer.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            Text("${layer.type.label} • ${layer.blendMode.label} • ${(layer.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.updateLayer(layer.id) { it.copy(visible = !it.visible) } }, modifier = Modifier.size(32.dp)) {
                            Icon(if (layer.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, contentDescription = "Toggle visibility", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { viewModel.updateLayer(layer.id) { it.copy(locked = !it.locked) } }, modifier = Modifier.size(32.dp)) {
                            Icon(if (layer.locked) Icons.Filled.Lock else Icons.Filled.LockOpen, contentDescription = "Toggle lock", modifier = Modifier.size(16.dp))
                        }
                        if (layer.id != "base_image") {
                            IconButton(onClick = { viewModel.moveLayerOrder(layer.id, moveUp = true) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(15.dp))
                            }
                            IconButton(onClick = { viewModel.moveLayerOrder(layer.id, moveUp = false) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(15.dp))
                            }
                            IconButton(onClick = { renameLayerId = layer.id; renameText = layer.name }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Filled.Edit, contentDescription = "Rename", modifier = Modifier.size(15.dp))
                            }
                            IconButton(onClick = { viewModel.duplicateLayer(layer.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(15.dp))
                            }
                            IconButton(onClick = { viewModel.deleteLayer(layer.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    renameLayerId?.let { targetId ->
        AlertDialog(
            onDismissRequest = { renameLayerId = null },
            title = { Text("Rename Layer") },
            text = {
                OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameText.isNotBlank()) viewModel.updateLayer(targetId) { it.copy(name = renameText.trim()) }
                    renameLayerId = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameLayerId = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ExportDialog(
    state: EditorUiState,
    settings: StudioSettings,
    lastExportedFile: File?,
    onDismiss: () -> Unit,
    onExport: (ExportOptions) -> Unit,
    onShareLast: (File) -> Unit
) {
    var fileName by remember { mutableStateOf(state.document.projectName.replace(" ", "_")) }
    var format by remember { mutableStateOf(settings.defaultExportFormat) }
    var quality by remember { mutableIntStateOf(settings.defaultQuality.coerceIn(0, 100)) }
    var resolution by remember { mutableStateOf(ResolutionPreset.ORIGINAL) }
    var resolutionScale by remember { mutableFloatStateOf(1.0f) }
    var preserveExif by remember { mutableStateOf(false) }
    var stripGps by remember { mutableStateOf(true) }

    val baseSrcW = state.previewBitmap?.width ?: 1080
    val baseSrcH = state.previewBitmap?.height ?: 1080

    val (outW, outH) = remember(baseSrcW, baseSrcH, resolution, resolutionScale) {
        val (presetW, presetH) = when (resolution) {
            ResolutionPreset.ORIGINAL, ResolutionPreset.CUSTOM -> baseSrcW to baseSrcH
            else -> {
                val maxEdge = (resolution.maxLongEdge ?: maxOf(baseSrcW, baseSrcH)).coerceAtMost(6144)
                val aspect = baseSrcW.toFloat() / baseSrcH.coerceAtLeast(1).toFloat()
                if (baseSrcW >= baseSrcH) {
                    maxEdge to (maxEdge / aspect).roundToInt().coerceAtLeast(16)
                } else {
                    (maxEdge * aspect).roundToInt().coerceAtLeast(16) to maxEdge
                }
            }
        }
        val scaledW = (presetW * resolutionScale).roundToInt().coerceIn(16, 6144)
        val scaledH = (presetH * resolutionScale).roundToInt().coerceIn(16, 6144)
        scaledW to scaledH
    }

    val estKb = remember(outW, outH, format, quality) {
        val px = outW.toLong() * outH.toLong()
        when (format) {
            ExportFormat.PNG -> (px * 1.4f / 1024f).toLong().coerceAtLeast(24)
            ExportFormat.BMP -> (px * 3L / 1024L).coerceAtLeast(24)
            ExportFormat.ICO -> 48L
            else -> (px * (0.03f + quality * 0.0055f) / 1024f).toLong().coerceAtLeast(8)
        }
    }

    val qualityTierLabel = when {
        quality <= 20 -> "Ultra Compact"
        quality <= 50 -> "Web Draft"
        quality <= 80 -> "Balanced"
        quality <= 94 -> "High Quality"
        else -> "Maximum"
    }

    val scalePercent = (resolutionScale * 100f).roundToInt()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export Settings") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("File Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_filename_input")
                )

                Text("Format", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExportFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = format == fmt,
                            onClick = { format = fmt },
                            label = { Text(fmt.label) },
                            modifier = Modifier.testTag("export_format_${fmt.name.lowercase()}")
                        )
                    }
                }

                // JPEG / Lossy Compression Quality (Full 0-100%)
                if (format == ExportFormat.JPEG || format == ExportFormat.WEBP_LOSSY) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${if (format == ExportFormat.JPEG) "JPEG" else "WebP"} Compression Quality",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "$quality% • $qualityTierLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioCyan
                            )
                        }
                        Slider(
                            value = quality.toFloat(),
                            onValueChange = { quality = it.roundToInt().coerceIn(0, 100) },
                            valueRange = 0f..100f,
                            modifier = Modifier.testTag("export_quality_slider")
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(10, 40, 75, 92, 100).forEach { qPreset ->
                                FilterChip(
                                    selected = quality == qPreset,
                                    onClick = { quality = qPreset },
                                    label = { Text("$qPreset%") }
                                )
                            }
                        }
                    }
                }

                // Resolution Scale (10% - 200%) + Preset Selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Resolution Scale", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "$scalePercent% ($outW × $outH px)",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioCyan
                        )
                    }
                    Slider(
                        value = resolutionScale,
                        onValueChange = { v ->
                            resolutionScale = ((v * 20f).roundToInt() / 20f).coerceIn(0.1f, 2.0f)
                        },
                        valueRange = 0.1f..2.0f,
                        modifier = Modifier.testTag("export_scale_slider")
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0.25f to "25%", 0.5f to "50%", 0.75f to "75%", 1.0f to "100%", 1.5f to "150%", 2.0f to "200%").forEach { (sc, lbl) ->
                            FilterChip(
                                selected = kotlin.math.abs(resolutionScale - sc) < 0.02f,
                                onClick = { resolutionScale = sc },
                                label = { Text(lbl) },
                                modifier = Modifier.testTag("export_scale_${lbl.removeSuffix("%")}")
                            )
                        }
                    }
                }

                Text("Base Resolution Preset", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ResolutionPreset.entries.filter { it != ResolutionPreset.CUSTOM }.forEach { res ->
                        FilterChip(
                            selected = resolution == res,
                            onClick = { resolution = res },
                            label = { Text(res.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Remove GPS Location", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = stripGps, onCheckedChange = { stripGps = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Preserve Camera EXIF", style = MaterialTheme.typography.bodySmall)
                    Checkbox(checked = preserveExif, onCheckedChange = { preserveExif = it })
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Output: $outW × $outH px • Est. ~$estKb KB • Original photo is never overwritten",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (lastExportedFile != null && lastExportedFile.exists()) {
                    OutlinedButton(
                        onClick = { onShareLast(lastExportedFile) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Exported Image")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onExport(
                        ExportOptions(
                            fileName = fileName,
                            format = format,
                            quality = quality,
                            resolutionPreset = resolution,
                            resolutionScale = resolutionScale,
                            preserveExif = preserveExif,
                            stripGps = stripGps
                        )
                    )
                },
                modifier = Modifier.testTag("export_confirm_btn")
            ) {
                Text("Save to Gallery")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
