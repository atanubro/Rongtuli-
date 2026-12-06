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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.WatermarkAnchor
import com.example.engine.WatermarkConfig
import com.example.engine.WatermarkMode
import com.example.ui.EditorUiState
import com.example.ui.StudioViewModel
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import kotlin.math.roundToInt

private val WatermarkFontChoices = listOf(
    "space_grotesk" to "Space Grotesk",
    "plus_jakarta" to "Plus Jakarta",
    "playfair" to "Playfair",
    "pacifico" to "Pacifico",
    "jetbrains_mono" to "Mono"
)

private val WatermarkColorSwatches = listOf(
    AndroidColor.WHITE to "White",
    0xFF0F172A.toInt() to "Ink",
    0xFF06B6D4.toInt() to "Cyan",
    0xFF3B82F6.toInt() to "Blue",
    0xFFFACC15.toInt() to "Gold",
    0xFFF43F5E.toInt() to "Coral",
    0xFF10B981.toInt() to "Emerald"
)

private val AnchorGridRows = listOf(
    listOf(WatermarkAnchor.TOP_LEFT, WatermarkAnchor.TOP_CENTER, WatermarkAnchor.TOP_RIGHT),
    listOf(WatermarkAnchor.MIDDLE_LEFT, WatermarkAnchor.CENTER, WatermarkAnchor.MIDDLE_RIGHT),
    listOf(WatermarkAnchor.BOTTOM_LEFT, WatermarkAnchor.BOTTOM_CENTER, WatermarkAnchor.BOTTOM_RIGHT)
)

@Composable
fun WatermarkPanel(
    state: EditorUiState,
    viewModel: StudioViewModel,
    onPickWatermarkImage: () -> Unit
) {
    val wm = state.document.watermark

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Header & Mode Switcher (Off / Text / Image)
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
                    imageVector = Icons.Filled.BrandingWatermark,
                    contentDescription = null,
                    tint = StudioCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Watermark Studio",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
            if (wm.mode != WatermarkMode.NONE) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1E293B),
                    modifier = Modifier
                        .clickable { viewModel.clearWatermark() }
                        .testTag("watermark_remove_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove watermark", tint = Color(0xFFF87171), modifier = Modifier.size(14.dp))
                        Text("Remove", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF87171))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple(WatermarkMode.NONE, "Off", Icons.Filled.Close),
                Triple(WatermarkMode.TEXT, "Text Mark", Icons.Filled.TextFields),
                Triple(WatermarkMode.IMAGE, "Image Logo", Icons.Filled.Image)
            ).forEach { (mode, label, icon) ->
                val selected = wm.mode == mode
                FilterChip(
                    selected = selected,
                    onClick = {
                        when (mode) {
                            WatermarkMode.NONE -> viewModel.clearWatermark()
                            WatermarkMode.TEXT -> viewModel.updateWatermark(actionLabel = "Watermark: Text") { cur ->
                                cur.copy(mode = WatermarkMode.TEXT, text = cur.text.ifBlank { "© Rongtuli" })
                            }
                            WatermarkMode.IMAGE -> {
                                if (wm.imagePath.isNullOrBlank()) {
                                    viewModel.useBundledIconAsWatermark()
                                } else {
                                    viewModel.updateWatermark(actionLabel = "Watermark: Image") { cur ->
                                        cur.copy(mode = WatermarkMode.IMAGE)
                                    }
                                }
                            }
                        }
                    },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlue.copy(alpha = 0.28f),
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = StudioCyan,
                        containerColor = Color(0xFF151E31),
                        labelColor = Color(0xFF94A3B8)
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = Color(0xFF1E293B),
                        selectedBorderColor = StudioCyan
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("watermark_mode_${mode.name.lowercase()}")
                )
            }
        }

        if (wm.mode == WatermarkMode.NONE) {
            Text(
                text = "Choose Text Mark or Image Logo to protect and brand your photo with adjustable opacity, position, and tiling.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF94A3B8)
            )
            return@Column
        }

        // 2. Mode-specific Customization
        if (wm.mode == WatermarkMode.TEXT) {
            OutlinedTextField(
                value = wm.text,
                onValueChange = { next ->
                    viewModel.updateWatermark(coalesceKey = "watermark_text") { cur ->
                        cur.copy(text = next)
                    }
                },
                label = { Text("Watermark Text") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = StudioCyan,
                    unfocusedBorderColor = Color(0xFF334155),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = StudioCyan,
                    unfocusedLabelColor = Color(0xFF94A3B8)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("watermark_text_input")
            )

            // Font chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WatermarkFontChoices.forEach { (key, name) ->
                    val selected = wm.fontKey == key
                    FilterChip(
                        selected = selected,
                        onClick = {
                            viewModel.updateWatermark(actionLabel = "Watermark Font: $name") { it.copy(fontKey = key) }
                        },
                        label = { Text(name, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.3f),
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            // Color Swatches & Style Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WatermarkColorSwatches.forEach { (argb, label) ->
                        val active = wm.textColor == argb
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) StudioCyan else Color(0xFF475569),
                                    shape = CircleShape
                                )
                                .clickable {
                                    viewModel.updateWatermark(actionLabel = "Watermark Color: $label") {
                                        it.copy(textColor = argb)
                                    }
                                }
                                .testTag("watermark_color_${label.lowercase()}")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = wm.shadowEnabled,
                    onClick = {
                        viewModel.updateWatermark(actionLabel = "Watermark Shadow") { it.copy(shadowEnabled = !it.shadowEnabled) }
                    },
                    label = { Text("Shadow", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("watermark_shadow_chip")
                )
                FilterChip(
                    selected = wm.badgeBackground,
                    onClick = {
                        viewModel.updateWatermark(actionLabel = "Watermark Pill") { it.copy(badgeBackground = !it.badgeBackground) }
                    },
                    label = { Text("Pill Badge", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("watermark_badge_chip")
                )
                FilterChip(
                    selected = wm.tiled,
                    onClick = {
                        viewModel.updateWatermark(actionLabel = if (!wm.tiled) "Watermark: Tiled" else "Watermark: Single") {
                            it.copy(tiled = !it.tiled)
                        }
                    },
                    leadingIcon = { Icon(Icons.Filled.GridOn, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = { Text("Tile", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("watermark_tile_chip")
                )
            }
        } else if (wm.mode == WatermarkMode.IMAGE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPickWatermarkImage,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("watermark_pick_image_btn")
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick Logo / PNG", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { viewModel.useBundledIconAsWatermark() },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (wm.imagePath == WatermarkConfig.BUNDLED_ICON_KEY) StudioCyan else Color(0xFF334155)
                    ),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("watermark_bundled_icon_btn")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rongtuli Mark", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (wm.imagePath == WatermarkConfig.BUNDLED_ICON_KEY) {
                        "Active: Rongtuli Studio Emblem"
                    } else if (!wm.imagePath.isNullOrBlank()) {
                        "Active: Custom Image Logo"
                    } else {
                        "Select a PNG or logo from Gallery"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioEmerald
                )
                FilterChip(
                    selected = wm.tiled,
                    onClick = {
                        viewModel.updateWatermark(actionLabel = if (!wm.tiled) "Watermark: Tiled" else "Watermark: Single") {
                            it.copy(tiled = !it.tiled)
                        }
                    },
                    leadingIcon = { Icon(Icons.Filled.GridOn, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = { Text("Tile Pattern", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("watermark_tile_chip")
                )
            }
        }

        // 3. Shared Precision Controls: Opacity, Scale, Rotation
        WatermarkSliderRow(
            label = "Opacity",
            valueText = "${(wm.opacity * 100).roundToInt()}%",
            value = wm.opacity,
            valueRange = 0.05f..1f,
            testTagName = "watermark_opacity_slider",
            onValueChange = { next ->
                viewModel.updateWatermark(coalesceKey = "watermark_opacity") { it.copy(opacity = next) }
            }
        )

        WatermarkSliderRow(
            label = "Size",
            valueText = "${(wm.scale * 100).roundToInt()}%",
            value = wm.scale,
            valueRange = 0.25f..2.0f,
            testTagName = "watermark_scale_slider",
            onValueChange = { next ->
                viewModel.updateWatermark(coalesceKey = "watermark_scale") { it.copy(scale = next) }
            }
        )

        WatermarkSliderRow(
            label = "Rotation",
            valueText = "${wm.rotation.roundToInt()}°",
            value = wm.rotation,
            valueRange = -45f..45f,
            testTagName = "watermark_rotation_slider",
            onValueChange = { next ->
                viewModel.updateWatermark(coalesceKey = "watermark_rotation") { it.copy(rotation = next) }
            }
        )

        // 4. Position Controls (9-Point Anchor Grid + Fine X/Y Sliders)
        if (!wm.tiled) {
            Text(
                text = "Position Preset • or drag directly on photo",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF94A3B8)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0C1220))
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnchorGridRows.forEach { rowAnchors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowAnchors.forEach { anchor ->
                            val isSelected = wm.anchor == anchor
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) ElectricBlue.copy(alpha = 0.35f) else Color(0xFF151E31),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) StudioCyan else Color(0xFF1E293B)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clickable { viewModel.setWatermarkAnchor(anchor) }
                                    .testTag("watermark_anchor_${anchor.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = anchor.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) Color.White else Color(0xFF94A3B8),
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            }

            WatermarkSliderRow(
                label = "Horizontal (X)",
                valueText = "${(wm.posX * 100).roundToInt()}%",
                value = wm.posX,
                valueRange = 0.05f..0.95f,
                testTagName = "watermark_pos_x_slider",
                onValueChange = { nextX ->
                    viewModel.updateWatermark(coalesceKey = "watermark_pos") {
                        it.copy(posX = nextX, anchor = WatermarkAnchor.CUSTOM)
                    }
                }
            )

            WatermarkSliderRow(
                label = "Vertical (Y)",
                valueText = "${(wm.posY * 100).roundToInt()}%",
                value = wm.posY,
                valueRange = 0.05f..0.95f,
                testTagName = "watermark_pos_y_slider",
                onValueChange = { nextY ->
                    viewModel.updateWatermark(coalesceKey = "watermark_pos") {
                        it.copy(posY = nextY, anchor = WatermarkAnchor.CUSTOM)
                    }
                }
            )
        }
    }
}

@Composable
private fun WatermarkSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    testTagName: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color(0xFFCBD5E1))
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = StudioCyan, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = StudioCyan,
                activeTrackColor = ElectricBlue,
                inactiveTrackColor = Color(0xFF1E293B)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .testTag(testTagName)
        )
    }
}
