package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Iso
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhotoSizeSelectActual
import androidx.compose.material.icons.filled.ShutterSpeed
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ImageExifMetadata
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExifMetadataBottomSheet(
    metadata: ImageExifMetadata,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0C1220),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
                .testTag("exif_metadata_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = StudioCyan)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Photo EXIF & File Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = metadata.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Quick Dimensions & Size Overview Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExifStatPill(
                    label = "Dimensions",
                    value = metadata.dimensionsLabel,
                    accent = StudioCyan,
                    modifier = Modifier.weight(1.3f)
                )
                ExifStatPill(
                    label = "Resolution",
                    value = metadata.megapixelsLabel,
                    accent = ElectricBlue,
                    modifier = Modifier.weight(0.85f)
                )
                ExifStatPill(
                    label = "File Size",
                    value = metadata.fileSizeLabel,
                    accent = StudioEmerald,
                    modifier = Modifier.weight(0.85f)
                )
            }

            // Exposure Triangle Badges (Aperture, Shutter, ISO, Focal Length)
            val hasExposure = metadata.aperture != null || metadata.shutterSpeed != null ||
                metadata.iso != null || metadata.focalLength != null
            if (hasExposure) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    metadata.aperture?.let {
                        ExposureBadge(icon = Icons.Filled.Camera, label = "Aperture", value = it, modifier = Modifier.weight(1f))
                    }
                    metadata.shutterSpeed?.let {
                        ExposureBadge(icon = Icons.Filled.ShutterSpeed, label = "Shutter", value = it, modifier = Modifier.weight(1f))
                    }
                    metadata.iso?.let {
                        ExposureBadge(icon = Icons.Filled.Iso, label = "ISO", value = it, modifier = Modifier.weight(1f))
                    }
                }
            }

            // Camera, Lens & Date Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF151E31),
                border = BorderStroke(1.dp, Color(0xFF1E293B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Camera & Capture Info",
                        style = MaterialTheme.typography.labelLarge,
                        color = StudioCyan
                    )

                    ExifRow(
                        icon = Icons.Filled.CalendarToday,
                        label = "Date Taken",
                        value = metadata.dateTaken ?: "Not embedded",
                        testTagKey = "exif_date_taken"
                    )
                    HorizontalDivider(color = Color(0xFF1E293B))
                    ExifRow(
                        icon = Icons.Filled.CameraAlt,
                        label = "Camera Model",
                        value = metadata.cameraDisplayName ?: "Not embedded",
                        testTagKey = "exif_camera_model"
                    )
                    HorizontalDivider(color = Color(0xFF1E293B))
                    ExifRow(
                        icon = Icons.Filled.Camera,
                        label = "Lens Info",
                        value = buildString {
                            val lens = metadata.lensDisplayName
                            val focal = metadata.focalLength
                            when {
                                lens != null && focal != null -> append("$lens • $focal")
                                lens != null -> append(lens)
                                focal != null -> append(focal)
                                else -> append("Not embedded")
                            }
                        },
                        testTagKey = "exif_lens_info"
                    )
                    metadata.flash?.let {
                        HorizontalDivider(color = Color(0xFF1E293B))
                        ExifRow(icon = Icons.Filled.FlashOn, label = "Flash", value = it)
                    }
                    metadata.whiteBalance?.let {
                        HorizontalDivider(color = Color(0xFF1E293B))
                        ExifRow(icon = Icons.Filled.WbSunny, label = "White Balance", value = it)
                    }
                }
            }

            // Technical & Location Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF151E31),
                border = BorderStroke(1.dp, Color(0xFF1E293B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Technical & Location",
                        style = MaterialTheme.typography.labelLarge,
                        color = StudioCyan
                    )
                    ExifRow(
                        icon = Icons.Filled.PhotoSizeSelectActual,
                        label = "Orientation",
                        value = metadata.orientation ?: "Normal (0°)"
                    )
                    metadata.colorSpace?.let {
                        HorizontalDivider(color = Color(0xFF1E293B))
                        ExifRow(icon = Icons.Filled.Memory, label = "Color Space", value = it)
                    }
                    metadata.software?.let {
                        HorizontalDivider(color = Color(0xFF1E293B))
                        ExifRow(icon = Icons.Filled.Memory, label = "Software", value = it)
                    }
                    HorizontalDivider(color = Color(0xFF1E293B))
                    ExifRow(
                        icon = Icons.Filled.LocationOn,
                        label = "GPS Location",
                        value = metadata.gpsCoordinates ?: "No GPS tag",
                        valueColor = if (metadata.gpsCoordinates != null) StudioAmber else Color(0xFF94A3B8)
                    )
                }
            }

            if (!metadata.hasCameraExif) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ElectricBlue.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "This image does not contain camera EXIF headers (common for PNGs, screenshots, or generated canvases). Pick a camera JPEG photo to inspect full camera, lens, and exposure metadata.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExifStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF151E31),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExposureBadge(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ElectricBlue.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(16.dp))
            Spacer(Modifier.height(3.dp))
            Text(value, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
        }
    }
}

@Composable
private fun ExifRow(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color = Color.White,
    testTagKey: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTagKey.isNotEmpty()) Modifier.testTag(testTagKey) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
