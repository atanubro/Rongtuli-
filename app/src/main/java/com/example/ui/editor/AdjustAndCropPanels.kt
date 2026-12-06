package com.example.ui.editor

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.engine.AspectRatioPreset
import com.example.engine.ImageAdjustments
import com.example.engine.SmartEnhanceMode
import com.example.ui.EditorToolTab
import com.example.ui.EditorUiState
import com.example.ui.StudioViewModel
import kotlin.math.roundToInt

private data class SliderSpec(
    val key: String,
    val label: String,
    val value: Float,
    val range: ClosedFloatingPointRange<Float>,
    val defaultValue: Float = 0f,
    val onChange: (Float) -> Unit
)

@Composable
fun AdjustPanel(
    state: EditorUiState,
    viewModel: StudioViewModel
) {
    val adj = state.document.adjustments
    val categories = listOf("Light", "Color", "Detail", "Curves & Levels", "Smart AI")
    var selectedCategory by remember { mutableIntStateOf(0) }

    fun updateAdj(block: (ImageAdjustments) -> ImageAdjustments) {
        viewModel.updateDocument(recordUndo = true) { it.copy(adjustments = block(it.adjustments)) }
    }

    val sliders: List<SliderSpec> = when (selectedCategory) {
        0 -> listOf(
            SliderSpec("brightness", "Brightness", adj.brightness, -100f..100f) { v -> updateAdj { it.copy(brightness = v) } },
            SliderSpec("contrast", "Contrast", adj.contrast, -100f..100f) { v -> updateAdj { it.copy(contrast = v) } },
            SliderSpec("exposure", "Exposure", adj.exposure, -200f..200f) { v -> updateAdj { it.copy(exposure = v) } },
            SliderSpec("highlights", "Highlights", adj.highlights, -100f..100f) { v -> updateAdj { it.copy(highlights = v) } },
            SliderSpec("shadows", "Shadows", adj.shadows, -100f..100f) { v -> updateAdj { it.copy(shadows = v) } },
            SliderSpec("gamma", "Gamma", adj.gamma, -100f..100f) { v -> updateAdj { it.copy(gamma = v) } },
            SliderSpec("black_point", "Black Point", adj.blackPoint, -100f..100f) { v -> updateAdj { it.copy(blackPoint = v) } },
            SliderSpec("white_point", "White Point", adj.whitePoint, -100f..100f) { v -> updateAdj { it.copy(whitePoint = v) } }
        )
        1 -> listOf(
            SliderSpec("saturation", "Saturation", adj.saturation, -100f..100f) { v -> updateAdj { it.copy(saturation = v) } },
            SliderSpec("vibrance", "Vibrance", adj.vibrance, -100f..100f) { v -> updateAdj { it.copy(vibrance = v) } },
            SliderSpec("temperature", "Temperature", adj.temperature, -100f..100f) { v -> updateAdj { it.copy(temperature = v) } },
            SliderSpec("tint", "Tint", adj.tint, -100f..100f) { v -> updateAdj { it.copy(tint = v) } },
            SliderSpec("warmth", "Warmth", adj.warmth, -100f..100f) { v -> updateAdj { it.copy(warmth = v) } },
            SliderSpec("wb_kelvin", "White Balance", adj.whiteBalanceKelvin, -100f..100f) { v -> updateAdj { it.copy(whiteBalanceKelvin = v) } },
            SliderSpec("hue", "Hue", adj.hue, -180f..180f) { v -> updateAdj { it.copy(hue = v) } },
            SliderSpec("red_bal", "RGB Red", adj.redBalance, -100f..100f) { v -> updateAdj { it.copy(redBalance = v) } },
            SliderSpec("green_bal", "RGB Green", adj.greenBalance, -100f..100f) { v -> updateAdj { it.copy(greenBalance = v) } },
            SliderSpec("blue_bal", "RGB Blue", adj.blueBalance, -100f..100f) { v -> updateAdj { it.copy(blueBalance = v) } },
            SliderSpec("hsl_hue", "HSL Hue Shift", adj.hslHue, -100f..100f) { v -> updateAdj { it.copy(hslHue = v) } },
            SliderSpec("hsl_sat", "HSL Saturation", adj.hslSat, -100f..100f) { v -> updateAdj { it.copy(hslSat = v) } },
            SliderSpec("hsl_lum", "HSL Luminance", adj.hslLum, -100f..100f) { v -> updateAdj { it.copy(hslLum = v) } }
        )
        2 -> listOf(
            SliderSpec("sharpness", "Sharpness", adj.sharpness, 0f..100f) { v -> updateAdj { it.copy(sharpness = v) } },
            SliderSpec("clarity", "Clarity", adj.clarity, -100f..100f) { v -> updateAdj { it.copy(clarity = v) } },
            SliderSpec("structure", "Structure", adj.structure, 0f..100f) { v -> updateAdj { it.copy(structure = v) } },
            SliderSpec("dehaze", "Dehaze", adj.dehaze, -100f..100f) { v -> updateAdj { it.copy(dehaze = v) } },
            SliderSpec("noise_red", "Noise Reduction", adj.noiseReduction, 0f..100f) { v -> updateAdj { it.copy(noiseReduction = v) } },
            SliderSpec("fade", "Fade", adj.fade, 0f..100f) { v -> updateAdj { it.copy(fade = v) } },
            SliderSpec("grain", "Film Grain", adj.grain, 0f..100f) { v -> updateAdj { it.copy(grain = v) } },
            SliderSpec("vignette", "Vignette", adj.vignette, 0f..100f) { v -> updateAdj { it.copy(vignette = v) } }
        )
        3 -> listOf(
            SliderSpec("curve_sh", "Tone Curve: Shadows", adj.curveShadows, -100f..100f) { v -> updateAdj { it.copy(curveShadows = v) } },
            SliderSpec("curve_mid", "Tone Curve: Midtones", adj.curveMidtones, -100f..100f) { v -> updateAdj { it.copy(curveMidtones = v) } },
            SliderSpec("curve_hi", "Tone Curve: Highlights", adj.curveHighlights, -100f..100f) { v -> updateAdj { it.copy(curveHighlights = v) } },
            SliderSpec("lvl_black", "Levels: Input Black", adj.levelsBlack, 0f..80f, 0f) { v -> updateAdj { it.copy(levelsBlack = v) } },
            SliderSpec("lvl_white", "Levels: Input White", adj.levelsWhite, 20f..100f, 100f) { v -> updateAdj { it.copy(levelsWhite = v) } }
        )
        else -> emptyList()
    }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEachIndexed { idx, title ->
                    FilterChip(
                        selected = selectedCategory == idx,
                        onClick = { selectedCategory = idx },
                        label = { Text(title, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
            IconButton(
                onClick = viewModel::runAutoEnhance,
                modifier = Modifier.size(36.dp).testTag("adjust_quick_auto_enhance_btn")
            ) {
                Icon(
                    Icons.Filled.AutoFixHigh,
                    contentDescription = "Auto-Enhance brightness, contrast and saturation from histogram",
                    tint = if (state.document.smartEnhance == SmartEnhanceMode.AUTO_ENHANCE) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = viewModel::resetAllEdits,
                modifier = Modifier.size(36.dp).testTag("adjust_reset_all_btn")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Reset all adjustments", modifier = Modifier.size(18.dp))
            }
        }

        if (selectedCategory == 4) {
            // Histogram-based Auto-Enhance + Offline Smart Tools
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                HistogramAutoEnhanceCard(
                    analysis = state.autoEnhanceResult,
                    isApplied = state.document.smartEnhance == SmartEnhanceMode.AUTO_ENHANCE,
                    onApplyAutoEnhance = viewModel::runAutoEnhance
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        SmartEnhanceMode.UPSCALE_2X,
                        SmartEnhanceMode.RESTORE_OLD,
                        SmartEnhanceMode.COLORIZE_BW,
                        SmartEnhanceMode.DENOISE,
                        SmartEnhanceMode.NONE
                    ).forEach { mode ->
                        FilterChip(
                            selected = state.document.smartEnhance == mode,
                            onClick = { viewModel.updateDocument { it.copy(smartEnhance = mode) } },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(sliders, key = { it.key }) { spec ->
                    PrecisionSliderRow(
                        label = spec.label,
                        value = spec.value,
                        range = spec.range,
                        defaultValue = spec.defaultValue,
                        onValueChange = spec.onChange,
                        testTagKey = "slider_${spec.key}"
                    )
                }
            }
        }
    }
}

@Composable
fun PrecisionSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    defaultValue: Float = 0f,
    unit: String = "",
    onValueChange: (Float) -> Unit,
    testTagKey: String = ""
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(116.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier
                .weight(1f)
                .then(if (testTagKey.isNotEmpty()) Modifier.testTag(testTagKey) else Modifier)
        )
        Text(
            text = "${value.roundToInt()}$unit",
            style = MaterialTheme.typography.labelSmall,
            color = if (value != defaultValue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(42.dp)
        )
        if (value != defaultValue) {
            IconButton(onClick = { onValueChange(defaultValue) }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Filled.Refresh, contentDescription = "Reset $label", modifier = Modifier.size(14.dp))
            }
        } else {
            Spacer(Modifier.width(28.dp))
        }
    }
}

@Composable
fun CropPanel(
    state: EditorUiState,
    viewModel: StudioViewModel
) {
    val ct = state.document.cropTransform
    val srcW = (state.originalBitmap?.width ?: 1000).toFloat()
    val srcH = (state.originalBitmap?.height ?: 1000).toFloat()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Aspect Ratio Presets (all 11 requested ratios)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AspectRatioPreset.entries.forEach { preset ->
                FilterChip(
                    selected = ct.aspectPreset == preset,
                    onClick = {
                        val targetRatio = when (preset) {
                            AspectRatioPreset.FREE -> null
                            AspectRatioPreset.ORIGINAL -> srcW / srcH
                            else -> preset.ratio
                        }
                        if (targetRatio == null) {
                            viewModel.updateDocument { it.copy(cropTransform = it.cropTransform.copy(aspectPreset = preset, cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f)) }
                        } else {
                            val currentRatio = srcW / srcH
                            val (cl, ctTop, cr, cb) = if (targetRatio > currentRatio) {
                                val hFrac = (currentRatio / targetRatio).coerceIn(0.2f, 1f)
                                val pad = (1f - hFrac) / 2f
                                listOf(0f, pad, 1f, 1f - pad)
                            } else {
                                val wFrac = (targetRatio / currentRatio).coerceIn(0.2f, 1f)
                                val pad = (1f - wFrac) / 2f
                                listOf(pad, 0f, 1f - pad, 1f)
                            }
                            viewModel.updateDocument {
                                it.copy(
                                    cropTransform = it.cropTransform.copy(
                                        aspectPreset = preset,
                                        cropLeft = cl,
                                        cropTop = ctTop,
                                        cropRight = cr,
                                        cropBottom = cb
                                    )
                                )
                            }
                        }
                    },
                    label = { Text(preset.label, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        // Apply Trim, Rotate & Flip actions
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val cropW = ((ct.cropRight - ct.cropLeft) * srcW).roundToInt().coerceAtLeast(1)
                    val cropH = ((ct.cropBottom - ct.cropTop) * srcH).roundToInt().coerceAtLeast(1)
                    viewModel.setActiveTool(EditorToolTab.ADJUST)
                    viewModel.showMessage("Cropped to ${cropW}×${cropH} px")
                },
                modifier = Modifier.testTag("crop_apply_btn")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Apply Trim")
            }
            FilledTonalButton(onClick = {
                viewModel.updateDocument { it.copy(cropTransform = it.cropTransform.copy(rotation90 = (it.cropTransform.rotation90 + 270) % 360)) }
            }) {
                Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("-90°")
            }
            FilledTonalButton(onClick = {
                viewModel.updateDocument { it.copy(cropTransform = it.cropTransform.copy(rotation90 = (it.cropTransform.rotation90 + 90) % 360)) }
            }) {
                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("+90°")
            }
            FilledTonalButton(onClick = {
                viewModel.updateDocument { it.copy(cropTransform = it.cropTransform.copy(flipH = !it.cropTransform.flipH)) }
            }) {
                Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Flip H")
            }
            FilledTonalButton(onClick = {
                viewModel.updateDocument { it.copy(cropTransform = it.cropTransform.copy(flipV = !it.cropTransform.flipV)) }
            }) {
                Text("Flip V")
            }
            OutlinedButton(
                onClick = {
                    viewModel.updateDocument { it.copy(cropTransform = com.example.engine.CropTransform()) }
                },
                modifier = Modifier.testTag("crop_reset_btn")
            ) {
                Text("Reset")
            }
        }

        LazyColumn {
            item {
                PrecisionSliderRow("Straighten", ct.straightenDegrees, -45f..45f, 0f, "°", { v ->
                    viewModel.updateDocument { it.copy(cropTransform = it.cropTransform.copy(straightenDegrees = v)) }
                })
                PrecisionSliderRow("Perspective X", ct.perspectiveX * 100f, -30f..30f, 0f, "", { v ->
                    viewModel.updateDocument { it.copy(cropTransform = it.cropTransform.copy(perspectiveX = v / 100f)) }
                })
                PrecisionSliderRow("Perspective Y", ct.perspectiveY * 100f, -30f..30f, 0f, "", { v ->
                    viewModel.updateDocument { it.copy(cropTransform = it.cropTransform.copy(perspectiveY = v / 100f)) }
                })
                PrecisionSliderRow("Skew H", ct.skewX * 100f, -35f..35f, 0f, "", { v ->
                    viewModel.updateDocument { it.copy(cropTransform = it.cropTransform.copy(skewX = v / 100f)) }
                })
                PrecisionSliderRow("Skew V", ct.skewY * 100f, -35f..35f, 0f, "", { v ->
                    viewModel.updateDocument { it.copy(cropTransform = it.cropTransform.copy(skewY = v / 100f)) }
                })
            }
        }
    }
}

@Composable
fun ResizeCanvasPanel(
    state: EditorUiState,
    viewModel: StudioViewModel
) {
    val ct = state.document.cropTransform
    var percent by remember { mutableStateOf(100f) }
    val curW = state.previewBitmap?.width ?: 1000
    val curH = state.previewBitmap?.height ?: 1000
    val bgColors = listOf(
        AndroidColor.TRANSPARENT, AndroidColor.WHITE, AndroidColor.BLACK,
        0xFF0F172A.toInt(), 0xFF3B82F6.toInt(), 0xFFF59E0B.toInt()
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Text(
                "Current Output: ${(curW * percent / 100f).roundToInt()} × ${(curH * percent / 100f).roundToInt()} px",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            PrecisionSliderRow("Scale %", percent, 25f..200f, 100f, "%", { v ->
                percent = v
                viewModel.updateDocument {
                    it.copy(
                        cropTransform = it.cropTransform.copy(
                            resizeWidth = (curW * v / 100f).roundToInt(),
                            resizeHeight = (curH * v / 100f).roundToInt()
                        )
                    )
                }
            })
            PrecisionSliderRow("Canvas Margin", ct.canvasPaddingRatio * 100f, 0f..35f, 0f, "%", { v ->
                viewModel.updateDocument { it.copy(cropTransform = it.cropTransform.copy(canvasPaddingRatio = v / 100f)) }
            })
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Text("Canvas Fill:", style = MaterialTheme.typography.bodySmall)
                bgColors.forEach { col ->
                    val selected = ct.canvasBgColor == col
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (col == AndroidColor.TRANSPARENT) Color(0xFF334155) else Color(col))
                            .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                            .clickable {
                                viewModel.updateDocument { it.copy(cropTransform = it.cropTransform.copy(canvasBgColor = col)) }
                            }
                    )
                }
            }
        }
    }
}
