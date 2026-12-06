package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ArtisticColorPreset
import com.example.engine.AutoEnhanceResult
import com.example.engine.SmartEnhanceMode
import com.example.ui.EditorUiState
import com.example.ui.StudioViewModel
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import kotlin.math.roundToInt

/**
 * Dedicated 'Presets' tab for applying pre-configured artistic color grading presets
 * (Vintage, Cinematic, B&W High Contrast, Golden Hour, Moody Film, Crisp Vivid, etc.)
 * powered by live Jetpack Compose ColorMatrix combinations.
 */
@Composable
fun PresetsPanel(
    state: EditorUiState,
    viewModel: StudioViewModel
) {
    val activePreset = state.document.artisticPreset
    val intensity = state.document.artisticPresetIntensity
    val thumbBmp = remember(state.previewBitmap, state.originalBitmap) {
        state.previewBitmap ?: state.originalBitmap
    }
    val thumbImage = remember(thumbBmp) { thumbBmp?.asImageBitmap() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("presets_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header Row with Auto-Enhance Quick Action
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ColorLens,
                    contentDescription = null,
                    tint = StudioCyan,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "Artistic Color Presets",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = if (activePreset == ArtisticColorPreset.NONE) {
                            "Compose ColorMatrix looks"
                        } else {
                            "${activePreset.label} • ${(intensity * 100).roundToInt()}% strength"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioCyan
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (state.document.smartEnhance == SmartEnhanceMode.AUTO_ENHANCE) {
                    StudioEmerald.copy(alpha = 0.22f)
                } else {
                    ElectricBlue.copy(alpha = 0.24f)
                },
                border = BorderStroke(
                    1.dp,
                    if (state.document.smartEnhance == SmartEnhanceMode.AUTO_ENHANCE) StudioEmerald else StudioCyan
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { viewModel.runAutoEnhance() }
                    .testTag("presets_auto_enhance_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoFixHigh,
                        contentDescription = "Auto-Enhance from histogram",
                        tint = StudioCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Auto-Enhance",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
        }

        // Horizontal Visual Preset Gallery using live Compose ColorMatrix ColorFilter previews
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("presets_strip"),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(ArtisticColorPreset.entries, key = { it.name }) { preset ->
                val selected = activePreset == preset
                val previewFilter = remember(preset) {
                    ComposeColorMatrixSuite.buildPresetColorFilter(preset, 1f)
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) ElectricBlue.copy(alpha = 0.24f) else Color(0xFF151E31),
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) StudioCyan else Color(0xFF1E293B)
                    ),
                    modifier = Modifier
                        .width(96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { viewModel.setArtisticPreset(preset) }
                        .testTag("preset_card_${preset.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(82.dp, 62.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF070B14))
                        ) {
                            if (thumbImage != null) {
                                Image(
                                    bitmap = thumbImage,
                                    contentDescription = "${preset.label} preset preview",
                                    contentScale = ContentScale.Crop,
                                    colorFilter = previewFilter,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Image,
                                    contentDescription = null,
                                    tint = Color(0xFF475569),
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Selected preset",
                                    tint = StudioEmerald,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) Color.White else Color(0xFFE2E8F0),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = preset.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) StudioCyan else Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Intensity Slider when an Artistic Preset is active
        if (activePreset != ArtisticColorPreset.NONE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Strength",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFCBD5E1)
                )
                Slider(
                    value = intensity,
                    onValueChange = viewModel::setArtisticPresetIntensity,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = StudioCyan,
                        activeTrackColor = ElectricBlue,
                        inactiveTrackColor = Color(0xFF1E293B)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .testTag("preset_intensity_slider")
                )
                Text(
                    text = "${(intensity * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = StudioCyan,
                    modifier = Modifier.width(40.dp)
                )
            }
        }
    }
}

/**
 * Compact Luminance Histogram + One-Tap Auto-Enhance card displaying
 * histogram-derived Brightness, Contrast, and Saturation corrections.
 */
@Composable
fun HistogramAutoEnhanceCard(
    analysis: AutoEnhanceResult?,
    isApplied: Boolean,
    onApplyAutoEnhance: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0C1220),
        border = BorderStroke(
            width = 1.dp,
            color = if (isApplied) StudioEmerald.copy(alpha = 0.7f) else Color(0xFF1E293B)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("histogram_auto_enhance_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Histogram Auto-Enhance",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    val summary = if (analysis != null) {
                        val b = formatSigned(analysis.adjustments.brightness)
                        val c = formatSigned(analysis.adjustments.contrast)
                        val s = formatSigned(analysis.adjustments.saturation)
                        "Bright $b • Contrast $c • Sat $s"
                    } else {
                        "Balances brightness, contrast & saturation"
                    }
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isApplied) StudioEmerald else StudioCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onApplyAutoEnhance,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isApplied) StudioEmerald else ElectricBlue
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("smart_auto_enhance_btn")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isApplied) "Re-Apply" else "Auto-Enhance",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }

            // Live 32-bin Luminance Histogram Sparkline
            if (analysis != null && analysis.histogramBins.isNotEmpty()) {
                val bins = analysis.histogramBins
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF070B14))
                        .padding(horizontal = 4.dp, vertical = 3.dp)
                        .testTag("histogram_sparkline_canvas")
                ) {
                    val count = bins.size.coerceAtLeast(1)
                    val barGap = 2f
                    val barW = ((size.width - barGap * (count - 1)) / count).coerceAtLeast(1f)
                    val gradient = Brush.verticalGradient(listOf(StudioCyan, ElectricBlue.copy(alpha = 0.55f)))
                    bins.forEachIndexed { idx, norm ->
                        val barH = (norm * size.height).coerceAtLeast(2f)
                        val x = idx * (barW + barGap)
                        drawRoundRect(
                            brush = gradient,
                            topLeft = Offset(x, size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Mean Lum: ${analysis.meanLuminance.roundToInt()}/255",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                    Text(
                        text = "Range: ${analysis.dynamicRangeSpan}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                    Text(
                        text = "Sat: ${(analysis.meanSaturation * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        }
    }
}

private fun formatSigned(value: Float): String {
    val iv = value.roundToInt()
    return if (iv >= 0) "+$iv" else "$iv"
}
