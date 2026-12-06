package com.example.ui.tools

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.engine.AspectRatioPreset
import com.example.engine.BatchItemStatus
import com.example.engine.BatchQueueItem
import com.example.engine.ExportFormat
import com.example.engine.FilterPreset
import com.example.engine.QuickColorFilter
import com.example.ui.StudioViewModel
import com.example.ui.editor.ComposeColorMatrixSuite
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioRose
import java.io.File
import kotlin.math.roundToInt

private val BATCH_ASPECT_CHOICES = listOf(
    AspectRatioPreset.ORIGINAL,
    AspectRatioPreset.SQUARE,
    AspectRatioPreset.R4_5,
    AspectRatioPreset.R16_9,
    AspectRatioPreset.R3_2
)

private val BATCH_STUDIO_PRESETS = listOf(
    FilterPreset.ORIGINAL,
    FilterPreset.NATURAL,
    FilterPreset.CINEMATIC,
    FilterPreset.WARM,
    FilterPreset.COOL,
    FilterPreset.VINTAGE,
    FilterPreset.DRAMATIC,
    FilterPreset.BW,
    FilterPreset.HDR
)

private val BATCH_EXPORT_FORMATS = listOf(
    ExportFormat.JPEG,
    ExportFormat.PNG,
    ExportFormat.WEBP_LOSSY,
    ExportFormat.WEBP_LOSSLESS
)

@Composable
fun BatchProcessorScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onOpenProcessedInEditor: (File) -> Unit
) {
    val state by viewModel.batchState.collectAsStateWithLifecycle()
    val config = state.config

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(30)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.addBatchUris(uris)
        }
    }

    val livePreviewColorFilter = remember(config.quickColorFilter, config.quickFilterIntensity) {
        ComposeColorMatrixSuite.buildComposeColorFilter(config.quickColorFilter, config.quickFilterIntensity)
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("batch_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Batch Photo Processor", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${state.items.size} selected • ${config.summaryText()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (config.hasAnyVisualOperation()) {
                IconButton(
                    onClick = viewModel::resetBatchConfig,
                    enabled = !state.isProcessing,
                    modifier = Modifier.testTag("batch_reset_config_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reset batch operations")
                }
            }
        }

        // Live Progress Banner
        AnimatedVisibility(visible = state.isProcessing) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Processing ${state.processedCount}/${state.totalCount}: ${state.currentItemName.orEmpty()}",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = viewModel::cancelBatchProcessing,
                            modifier = Modifier.testTag("batch_cancel_btn")
                        ) {
                            Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(16.dp), tint = StudioRose)
                            Spacer(Modifier.width(4.dp))
                            Text("Cancel", color = StudioRose)
                        }
                    }
                    LinearProgressIndicator(
                        progress = { state.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = StudioCyan
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Multi-Image Gallery Selection & Live Queue Strip
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Selected Gallery Queue (${state.items.size})", style = MaterialTheme.typography.titleMedium)
                            if (state.items.isNotEmpty() && !state.isProcessing) {
                                TextButton(
                                    onClick = viewModel::clearBatchQueue,
                                    modifier = Modifier.testTag("batch_clear_queue_btn")
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Clear")
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    multiPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !state.isProcessing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("batch_select_gallery_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Select Photos")
                            }
                            FilledTonalButton(
                                onClick = viewModel::addBatchSamplePhotos,
                                enabled = !state.isProcessing,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("batch_add_samples_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("+ Samples")
                            }
                        }

                        if (state.items.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Collections,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column {
                                        Text("No photos queued yet", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Pick up to 30 photos from your gallery to apply the same filter, crop, or enhancement to all at once.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.items, key = { it.id }) { item ->
                                    BatchQueueThumbCard(
                                        item = item,
                                        liveColorFilter = livePreviewColorFilter,
                                        canRemove = !state.isProcessing,
                                        onRemove = { viewModel.removeBatchItem(item.id) },
                                        onOpenOutput = { path ->
                                            val f = File(path)
                                            if (f.exists()) onOpenProcessedInEditor(f)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. ColorMatrix Filter Suite (Instant Live Preview on Queue)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("ColorMatrix Filter Suite", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickColorFilter.entries.forEach { qf ->
                                FilterChip(
                                    selected = config.quickColorFilter == qf,
                                    onClick = {
                                        viewModel.updateBatchConfig {
                                            it.copy(quickColorFilter = qf, quickFilterIntensity = 1f)
                                        }
                                    },
                                    label = { Text(qf.label) },
                                    modifier = Modifier.testTag("batch_cm_${qf.name.lowercase()}")
                                )
                            }
                        }
                        if (config.quickColorFilter != QuickColorFilter.NONE) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Filter Strength", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${(config.quickFilterIntensity * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioCyan
                                )
                            }
                            Slider(
                                value = config.quickFilterIntensity,
                                onValueChange = { v ->
                                    viewModel.updateBatchConfig { it.copy(quickFilterIntensity = v) }
                                },
                                valueRange = 0f..1f
                            )
                        }

                        Spacer(Modifier.height(2.dp))
                        Text("Studio LUT Preset", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BATCH_STUDIO_PRESETS.forEach { preset ->
                                FilterChip(
                                    selected = config.studioFilter == preset,
                                    onClick = {
                                        viewModel.updateBatchConfig { it.copy(studioFilter = preset) }
                                    },
                                    label = { Text(preset.label) },
                                    modifier = Modifier.testTag("batch_lut_${preset.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // 3. Batch Operations: Auto-Enhance, Tone, Crop Aspect, Rotate/Flip & Watermark
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Batch Operations & Geometry", style = MaterialTheme.typography.titleMedium)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("Auto-Enhance Tone & Contrast", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "Histogram analysis per photo offline",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = config.autoEnhance,
                                onCheckedChange = { checked ->
                                    viewModel.updateBatchConfig { it.copy(autoEnhance = checked) }
                                },
                                modifier = Modifier.testTag("batch_auto_enhance_switch")
                            )
                        }

                        BatchSliderRow(
                            label = "Brightness",
                            value = config.brightness,
                            range = -50f..50f,
                            onChange = { v -> viewModel.updateBatchConfig { it.copy(brightness = v) } }
                        )
                        BatchSliderRow(
                            label = "Contrast",
                            value = config.contrast,
                            range = -50f..50f,
                            onChange = { v -> viewModel.updateBatchConfig { it.copy(contrast = v) } }
                        )
                        BatchSliderRow(
                            label = "Saturation",
                            value = config.saturation,
                            range = -50f..50f,
                            onChange = { v -> viewModel.updateBatchConfig { it.copy(saturation = v) } }
                        )

                        Text("Center Crop Aspect Ratio", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BATCH_ASPECT_CHOICES.forEach { aspect ->
                                FilterChip(
                                    selected = config.cropAspect == aspect,
                                    onClick = { viewModel.updateBatchConfig { it.copy(cropAspect = aspect) } },
                                    label = { Text(aspect.label) },
                                    modifier = Modifier.testTag("batch_crop_${aspect.name.lowercase()}")
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.updateBatchConfig {
                                        it.copy(rotation90 = (it.rotation90 + 90) % 360)
                                    }
                                },
                                modifier = Modifier.testTag("batch_rotate_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Rotate (${config.rotation90}°)")
                            }
                            FilterChip(
                                selected = config.flipHorizontal,
                                onClick = {
                                    viewModel.updateBatchConfig { it.copy(flipHorizontal = !it.flipHorizontal) }
                                },
                                leadingIcon = { Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Flip H") },
                                modifier = Modifier.testTag("batch_flip_chip")
                            )
                        }

                        OutlinedTextField(
                            value = config.watermarkText,
                            onValueChange = { txt ->
                                viewModel.updateBatchConfig { it.copy(watermarkText = txt.take(40)) }
                            },
                            label = { Text("Optional Watermark Stamp (e.g. © Studio)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("batch_watermark_input")
                        )
                    }
                }
            }

            // 4. Export Settings Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Batch Export Output", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BATCH_EXPORT_FORMATS.forEach { fmt ->
                                FilterChip(
                                    selected = config.exportFormat == fmt,
                                    onClick = { viewModel.updateBatchConfig { it.copy(exportFormat = fmt) } },
                                    label = { Text(fmt.label) }
                                )
                            }
                        }
                        if (config.exportFormat == ExportFormat.JPEG || config.exportFormat == ExportFormat.WEBP_LOSSY) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Export Quality", style = MaterialTheme.typography.bodySmall)
                                Text("${config.exportQuality}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = config.exportQuality.toFloat(),
                                onValueChange = { v ->
                                    viewModel.updateBatchConfig { it.copy(exportQuality = v.roundToInt()) }
                                },
                                valueRange = 50f..100f
                            )
                        }
                    }
                }
            }
        }

        // Sticky Bottom Execute Button
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Button(
                onClick = viewModel::runBatchProcessing,
                enabled = state.items.isNotEmpty() && !state.isProcessing,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(52.dp)
                    .testTag("batch_run_all_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
            ) {
                if (state.isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Processing ${state.processedCount} of ${state.totalCount}...")
                } else {
                    Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Apply & Save All (${state.items.size})")
                }
            }
        }
    }
}

@Composable
private fun BatchQueueThumbCard(
    item: BatchQueueItem,
    liveColorFilter: androidx.compose.ui.graphics.ColorFilter?,
    canRemove: Boolean,
    onRemove: () -> Unit,
    onOpenOutput: (String) -> Unit
) {
    val imageModel: Any? = when {
        item.outputPath != null && File(item.outputPath).exists() -> File(item.outputPath)
        item.uri != null -> item.uri
        item.sampleResId != null -> item.sampleResId
        else -> null
    }
    val showLiveFilter = item.status != BatchItemStatus.COMPLETED

    Column(
        modifier = Modifier
            .width(114.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(
                width = if (item.status == BatchItemStatus.COMPLETED) 1.5.dp else 1.dp,
                color = when (item.status) {
                    BatchItemStatus.COMPLETED -> StudioEmerald
                    BatchItemStatus.PROCESSING -> StudioCyan
                    BatchItemStatus.FAILED -> StudioRose
                    BatchItemStatus.QUEUED -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                },
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(enabled = item.outputPath != null) {
                item.outputPath?.let(onOpenOutput)
            }
            .testTag("batch_queue_item_${item.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            if (imageModel != null) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (showLiveFilter) liveColorFilter else null,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (canRemove) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xBB070B14),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(24.dp)
                        .clickable(onClick = onRemove)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Remove ${item.displayName}",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Status overlay chip
            val statusColor = when (item.status) {
                BatchItemStatus.COMPLETED -> StudioEmerald
                BatchItemStatus.PROCESSING -> StudioCyan
                BatchItemStatus.FAILED -> StudioRose
                BatchItemStatus.QUEUED -> Color(0xFF94A3B8)
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xCC070B14),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    when (item.status) {
                        BatchItemStatus.COMPLETED -> Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = statusColor, modifier = Modifier.size(12.dp))
                        BatchItemStatus.FAILED -> Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = statusColor, modifier = Modifier.size(12.dp))
                        BatchItemStatus.PROCESSING -> CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.5.dp, color = statusColor)
                        BatchItemStatus.QUEUED -> {}
                    }
                    Text(
                        text = when (item.status) {
                            BatchItemStatus.QUEUED -> "Queued"
                            BatchItemStatus.PROCESSING -> "Running"
                            BatchItemStatus.COMPLETED -> "Saved"
                            BatchItemStatus.FAILED -> "Failed"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.outputDimensions != null && item.outputSizeBytes != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "${item.outputSizeBytes / 1024} KB",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioEmerald,
                        maxLines = 1
                    )
                    Icon(Icons.Filled.OpenInNew, contentDescription = "Open in Editor", tint = StudioCyan, modifier = Modifier.size(11.dp))
                }
            } else {
                Text(
                    text = item.errorMessage ?: "Ready",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.errorMessage != null) StudioRose else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BatchSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(86.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${value.roundToInt()}",
            style = MaterialTheme.typography.labelSmall,
            color = if (value != 0f) StudioCyan else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(34.dp)
        )
    }
}
