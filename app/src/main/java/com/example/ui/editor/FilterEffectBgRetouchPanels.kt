package com.example.ui.editor

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.engine.BackgroundMode
import com.example.engine.BrushToolType
import com.example.engine.FilterPreset
import com.example.engine.PortraitBeautyConfig
import com.example.engine.QuickColorFilter
import com.example.engine.SpecialEffectType
import com.example.ui.EditorToolTab
import com.example.ui.EditorUiState
import com.example.ui.StudioViewModel
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import java.io.File

@Composable
fun FiltersPanel(
    state: EditorUiState,
    viewModel: StudioViewModel
) {
    val thumbModel: Any? = state.document.sourceImagePath
        .takeIf { it.isNotBlank() && File(it).exists() }
        ?.let { File(it) }
        ?: state.originalBitmap

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Real-Time Compose ColorMatrix Filter Suite (Original, Grayscale, Sepia, High Contrast)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "ColorMatrix Filters (Instant GPU)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                if (state.document.quickColorFilter != QuickColorFilter.NONE) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                        PrecisionSliderRow(
                            label = "${state.document.quickColorFilter.label} Strength",
                            value = state.document.quickFilterIntensity * 100f,
                            range = 0f..100f,
                            defaultValue = 100f,
                            unit = "%",
                            onValueChange = { v ->
                                viewModel.updateDocument(recordUndo = false) {
                                    it.copy(quickFilterIntensity = v / 100f)
                                }
                            },
                            testTagKey = "colormatrix_intensity_slider"
                        )
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(QuickColorFilter.entries, key = { it.name }) { qf ->
                        val selected = state.document.quickColorFilter == qf
                        val previewFilter = ComposeColorMatrixSuite.buildComposeColorFilter(qf, 1f)
                        Column(
                            modifier = Modifier
                                .width(78.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    viewModel.updateDocument(recordUndo = true) {
                                        it.copy(quickColorFilter = qf, quickFilterIntensity = 1f)
                                    }
                                }
                                .testTag("colormatrix_filter_${qf.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) StudioCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumbModel != null) {
                                    AsyncImage(
                                        model = thumbModel,
                                        contentDescription = qf.label,
                                        contentScale = ContentScale.Crop,
                                        colorFilter = previewFilter,
                                        modifier = Modifier.matchParentSize()
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = qf.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) StudioCyan else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 2. Pro Studio LUT Presets
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Studio Presets",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                if (state.document.filter != FilterPreset.ORIGINAL) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                        PrecisionSliderRow(
                            label = "Preset Intensity",
                            value = state.document.filterIntensity * 100f,
                            range = 0f..100f,
                            defaultValue = 100f,
                            unit = "%",
                            onValueChange = { v ->
                                viewModel.updateDocument(recordUndo = false) { it.copy(filterIntensity = v / 100f) }
                            }
                        )
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(FilterPreset.entries, key = { it.name }) { preset ->
                        val selected = state.document.filter == preset
                        val thumb = state.filterThumbs[preset]
                        Column(
                            modifier = Modifier
                                .width(74.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    viewModel.updateDocument { it.copy(filter = preset) }
                                }
                                .testTag("filter_item_${preset.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) StudioCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = preset.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize()
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) StudioCyan else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EffectsPanel(
    state: EditorUiState,
    viewModel: StudioViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.document.specialEffect != SpecialEffectType.NONE) {
            PrecisionSliderRow(
                label = "Effect Intensity",
                value = state.document.effectIntensity * 100f,
                range = 5f..100f,
                defaultValue = 65f,
                unit = "%",
                onValueChange = { v ->
                    viewModel.updateDocument(recordUndo = false) { it.copy(effectIntensity = v / 100f) }
                }
            )
        }

        if (state.document.specialEffect == SpecialEffectType.COLOUR_SPLASH ||
            state.document.specialEffect == SpecialEffectType.SELECTIVE_COLOUR
        ) {
            PrecisionSliderRow(
                label = "Keep Hue",
                value = state.document.selectiveHueTarget,
                range = 0f..360f,
                defaultValue = 0f,
                unit = "°",
                onValueChange = { v ->
                    viewModel.updateDocument(recordUndo = false) { it.copy(selectiveHueTarget = v) }
                }
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SpecialEffectType.entries, key = { it.name }) { fx ->
                FilterChip(
                    selected = state.document.specialEffect == fx,
                    onClick = {
                        if (fx == SpecialEffectType.BACKGROUND_BLUR && state.subjectMask == null) {
                            viewModel.runAutoBackgroundRemove(BackgroundMode.ORIGINAL)
                        }
                        viewModel.updateDocument { it.copy(specialEffect = fx) }
                    },
                    label = { Text(fx.label) },
                    modifier = Modifier.testTag("effect_chip_${fx.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
fun BackgroundPanel(
    state: EditorUiState,
    viewModel: StudioViewModel,
    onPickBgImage: () -> Unit
) {
    val bg = state.document.background
    val solidSwatches = listOf(
        AndroidColor.WHITE, 0xFFE2E8F0.toInt(), 0xFFDBEAFE.toInt(),
        0xFF0F172A.toInt(), 0xFF1D4ED8.toInt(), 0xFF059669.toInt(),
        0xFFDC2626.toInt(), 0xFFF59E0B.toInt(), 0xFF7C3AED.toInt()
    )
    val gradientPresets = listOf(
        0xFF1E3A8A.toInt() to 0xFF06B6D4.toInt(),
        0xFF7C3AED.toInt() to 0xFFEC4899.toInt(),
        0xFF0F172A.toInt() to 0xFF334155.toInt(),
        0xFFEA580C.toInt() to 0xFFFACC15.toInt(),
        0xFF059669.toInt() to 0xFF34D399.toInt()
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.runAutoBackgroundRemove(BackgroundMode.TRANSPARENT) },
                    modifier = Modifier.testTag("bg_auto_remove_btn")
                ) {
                    Icon(Icons.Filled.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Auto Remove BG")
                }
                BackgroundMode.entries.forEach { mode ->
                    FilterChip(
                        selected = bg.mode == mode,
                        onClick = {
                            if (mode == BackgroundMode.IMAGE) {
                                onPickBgImage()
                            } else if (mode != BackgroundMode.ORIGINAL && state.subjectMask == null) {
                                viewModel.runAutoBackgroundRemove(mode)
                            } else {
                                viewModel.updateDocument { it.copy(background = it.background.copy(mode = mode)) }
                            }
                        },
                        label = { Text(mode.label) }
                    )
                }
            }
        }

        // Manual Mask Erase / Restore tools
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.activeBrush == BrushToolType.MASK_ERASE,
                    onClick = { viewModel.setBrushConfig(tool = BrushToolType.MASK_ERASE) },
                    label = { Text("Manual Erase Brush") }
                )
                FilterChip(
                    selected = state.activeBrush == BrushToolType.MASK_RESTORE,
                    onClick = { viewModel.setBrushConfig(tool = BrushToolType.MASK_RESTORE) },
                    label = { Text("Restore FG Brush") }
                )
                FilledTonalButton(onClick = onPickBgImage) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Custom BG Photo")
                }
            }
        }

        if (bg.mode == BackgroundMode.SOLID) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    solidSwatches.forEach { col ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(if (bg.solidColor == col) 2.5.dp else 1.dp, if (bg.solidColor == col) StudioCyan else Color.Gray, CircleShape)
                                .clickable {
                                    viewModel.updateDocument { it.copy(background = it.background.copy(solidColor = col)) }
                                }
                        )
                    }
                }
            }
        }

        if (bg.mode == BackgroundMode.GRADIENT) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    gradientPresets.forEach { (c1, c2) ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(c1), Color(c2))))
                                .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                                .clickable {
                                    viewModel.updateDocument {
                                        it.copy(background = it.background.copy(gradientStart = c1, gradientEnd = c2))
                                    }
                                }
                        )
                    }
                }
            }
        }

        if (bg.mode != BackgroundMode.ORIGINAL) {
            item {
                if (bg.mode == BackgroundMode.BLUR) {
                    PrecisionSliderRow("BG Blur", bg.blurRadius, 3f..30f, 18f, "px", { v ->
                        viewModel.updateDocument(recordUndo = false) { it.copy(background = it.background.copy(blurRadius = v)) }
                    })
                }
                PrecisionSliderRow("Edge Feather", bg.edgeFeather, 0f..12f, 2f, "px", { v ->
                    viewModel.updateDocument(recordUndo = false) { it.copy(background = it.background.copy(edgeFeather = v)) }
                })
                PrecisionSliderRow("Subject Shadow", bg.shadowOpacity * 100f, 0f..100f, 0f, "%", { v ->
                    viewModel.updateDocument(recordUndo = false) { it.copy(background = it.background.copy(shadowOpacity = v / 100f)) }
                })
                PrecisionSliderRow("Subject Scale", bg.foregroundScale * 100f, 50f..150f, 100f, "%", { v ->
                    viewModel.updateDocument(recordUndo = false) { it.copy(background = it.background.copy(foregroundScale = v / 100f)) }
                })
                PrecisionSliderRow("Offset X", bg.foregroundOffsetX * 100f, -40f..40f, 0f, "%", { v ->
                    viewModel.updateDocument(recordUndo = false) { it.copy(background = it.background.copy(foregroundOffsetX = v / 100f)) }
                })
                PrecisionSliderRow("Offset Y", bg.foregroundOffsetY * 100f, -40f..40f, 0f, "%", { v ->
                    viewModel.updateDocument(recordUndo = false) { it.copy(background = it.background.copy(foregroundOffsetY = v / 100f)) }
                })
            }
        }
    }
}

@Composable
fun PortraitRetouchPanel(
    state: EditorUiState,
    viewModel: StudioViewModel
) {
    val p = state.document.portrait

    fun updateP(block: (PortraitBeautyConfig) -> PortraitBeautyConfig) {
        viewModel.updateDocument(recordUndo = true) { it.copy(portrait = block(it.portrait)) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (state.detectedFace != null) StudioEmerald.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clickable(enabled = state.detectedFace != null) { viewModel.toggleFaceOverlay() }
                            .testTag("portrait_face_overlay_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                if (state.showFaceOverlay) Icons.Filled.Visibility else Icons.Filled.Face,
                                contentDescription = "Toggle ML Kit face landmarks overlay",
                                tint = if (state.detectedFace != null) StudioEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    state.detectedFace != null && state.showFaceOverlay -> "ML Kit Face Box: ON"
                                    state.detectedFace != null -> "ML Kit Face Detected"
                                    else -> "Portrait Auto-Zone"
                                },
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    Button(
                        onClick = viewModel::runAutoPortraitRetouch,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("portrait_auto_retouch_btn")
                    ) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Auto Retouch", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }

                // Quick Portrait Skin & Lighting Presets + Spot Heal + Reset
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val presets = listOf(
                        "Natural Soft" to PortraitBeautyConfig(skinSmoothing = 0.38f, faceBrightness = 0.16f, portraitLighting = 0.26f, eyeEnhancement = 0.18f),
                        "Studio Glow" to PortraitBeautyConfig(skinSmoothing = 0.55f, blemishRemoval = 0.35f, faceBrightness = 0.30f, portraitLighting = 0.58f, darkCircleReduction = 0.28f, eyeEnhancement = 0.30f),
                        "Warm Contour" to PortraitBeautyConfig(skinSmoothing = 0.48f, faceBrightness = 0.22f, portraitLighting = 0.65f, skinToneShift = 0.18f, eyeEnhancement = 0.26f)
                    )
                    presets.forEach { (label, presetCfg) ->
                        FilterChip(
                            selected = p == presetCfg,
                            onClick = {
                                viewModel.updateDocument(actionLabel = "Portrait: $label") {
                                    it.copy(portrait = presetCfg)
                                }
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("portrait_preset_${label.lowercase().replace(' ', '_')}")
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            viewModel.setBrushConfig(tool = BrushToolType.OBJECT_REMOVE)
                            viewModel.setActiveTool(EditorToolTab.DRAWING)
                            viewModel.showMessage("Paint over blemishes or unwanted objects to remove")
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Spot Heal", style = MaterialTheme.typography.labelSmall)
                    }
                    if (!p.isDefault()) {
                        OutlinedButton(
                            onClick = viewModel::resetPortraitEdits,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("portrait_reset_btn")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        item {
            PrecisionSliderRow("Skin Smooth", p.skinSmoothing * 100f, 0f..100f, 0f, "%", { v -> updateP { it.copy(skinSmoothing = v / 100f) } }, testTagKey = "portrait_skin_smooth_slider")
            PrecisionSliderRow("Studio Lighting", p.portraitLighting * 100f, 0f..100f, 0f, "%", { v -> updateP { it.copy(portraitLighting = v / 100f) } }, testTagKey = "portrait_lighting_slider")
            PrecisionSliderRow("Face Brightness", p.faceBrightness * 100f, 0f..100f, 0f, "%", { v -> updateP { it.copy(faceBrightness = v / 100f) } }, testTagKey = "portrait_brightness_slider")
            PrecisionSliderRow("Blemish Soften", p.blemishRemoval * 100f, 0f..100f, 0f, "%", { v -> updateP { it.copy(blemishRemoval = v / 100f) } })
            PrecisionSliderRow("Dark Circles", p.darkCircleReduction * 100f, 0f..100f, 0f, "%", { v -> updateP { it.copy(darkCircleReduction = v / 100f) } })
            PrecisionSliderRow("Teeth Whiten", p.teethWhitening * 100f, 0f..100f, 0f, "%", { v -> updateP { it.copy(teethWhitening = v / 100f) } })
            PrecisionSliderRow("Eye Enhance", p.eyeEnhancement * 100f, 0f..100f, 0f, "%", { v -> updateP { it.copy(eyeEnhancement = v / 100f) } })
            PrecisionSliderRow("Red-Eye Fix", p.redEyeCorrection * 100f, 0f..100f, 0f, "%", { v -> updateP { it.copy(redEyeCorrection = v / 100f) } })
            PrecisionSliderRow("Skin Tone", p.skinToneShift * 100f, -100f..100f, 0f, "", { v -> updateP { it.copy(skinToneShift = v / 100f) } })
            PrecisionSliderRow("Portrait Blur", p.portraitBlur * 100f, 0f..100f, 0f, "%", { v ->
                if (v > 5f && state.subjectMask == null) viewModel.runAutoBackgroundRemove(BackgroundMode.ORIGINAL)
                updateP { it.copy(portraitBlur = v / 100f) }
            })
        }
    }
}
