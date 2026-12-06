package com.example.ui.tools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.ExportFormat
import com.example.engine.ExportOptions
import com.example.engine.ImageCodecManager
import com.example.engine.ResolutionPreset
import com.example.ui.StudioViewModel
import com.example.ui.theme.StudioEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class BatchItem(
    val name: String,
    val bitmap: Bitmap,
    val originalBytes: Long,
    val resultBytes: Long? = null,
    val resultDims: String? = null
)

private data class ResizePresetSpec(val label: String, val width: Int, val height: Int, val targetKb: Int? = null)

private val UTILITY_RESIZE_PRESETS = listOf(
    ResizePresetSpec("Original", 0, 0),
    ResizePresetSpec("WhatsApp HD", 1280, 1280, 350),
    ResizePresetSpec("Instagram 1080", 1080, 1080),
    ResizePresetSpec("Facebook Post", 1200, 630),
    ResizePresetSpec("Web Hero", 1600, 900, 250),
    ResizePresetSpec("Online Form ≤100KB", 600, 600, 95),
    ResizePresetSpec("Doc Upload ≤200KB", 1000, 1000, 195)
)

@Composable
fun ConverterResizerScreen(
    initialMode: String, // "converter", "resizer", "compressor"
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val batchItems = remember { mutableStateListOf<BatchItem>() }

    var format by remember {
        mutableStateOf(
            when (initialMode) {
                "compressor" -> ExportFormat.JPEG
                "converter" -> ExportFormat.PNG
                else -> ExportFormat.JPEG
            }
        )
    }
    var quality by remember { mutableIntStateOf(if (initialMode == "compressor") 72 else 90) }
    var resizePercent by remember { mutableIntStateOf(100) }
    var usePixelMode by remember { mutableStateOf(false) }
    var customW by remember { mutableStateOf("1080") }
    var customH by remember { mutableStateOf("1080") }
    var keepAspect by remember { mutableStateOf(true) }
    var targetKbText by remember { mutableStateOf(if (initialMode == "compressor") "200" else "") }
    var dpi by remember { mutableIntStateOf(300) }
    var isRunning by remember { mutableStateOf(false) }
    var showCapabilities by remember { mutableStateOf(initialMode == "converter") }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                uris.forEachIndexed { idx, uri ->
                    val bmp = ImageCodecManager.decodeUri(context, uri, maxDim = 2400) ?: return@forEachIndexed
                    val origSize = runCatching {
                        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
                    }.getOrDefault(0L).takeIf { it > 0L } ?: (bmp.width.toLong() * bmp.height.toLong())
                    batchItems.add(BatchItem("Image_${batchItems.size + idx + 1}", bmp, origSize))
                }
            }
        }
    }

    BackHandler(onBack = onBack)

    val title = when (initialMode) {
        "converter" -> "Batch Image Converter"
        "compressor" -> "Photo Compressor"
        else -> "Batch Image Resizer"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    Text("${batchItems.size} queued • 100% offline batch processing", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            IconButton(onClick = { showCapabilities = !showCapabilities }) {
                Icon(Icons.Filled.Info, contentDescription = "Codec compatibility info")
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Queue selection buttons
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { multiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f).testTag("batch_pick_images_btn")
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Select Images")
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.img_sample_studio_1796529274050)
                                if (bmp != null) {
                                    val bytes = ImageCodecManager.encodeToBytes(bmp, ExportFormat.JPEG, 95).size.toLong()
                                    withContext(Dispatchers.Main) {
                                        batchItems.add(BatchItem("Studio_Sample_${batchItems.size + 1}", bmp, bytes))
                                    }
                                }
                            }
                        }
                    ) { Text("+ Sample") }
                }
            }

            // Quick Social & Form Presets
            item {
                Text("Quick Platform & Upload Presets", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UTILITY_RESIZE_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                if (preset.width > 0) {
                                    usePixelMode = true
                                    customW = preset.width.toString()
                                    customH = preset.height.toString()
                                } else {
                                    usePixelMode = false
                                    resizePercent = 100
                                }
                                targetKbText = preset.targetKb?.toString() ?: ""
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }

            // Output Format Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Output Format & Compression", style = MaterialTheme.typography.titleMedium)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ExportFormat.entries.forEach { fmt ->
                                FilterChip(selected = format == fmt, onClick = { format = fmt }, label = { Text(fmt.label) })
                            }
                        }
                        if (format == ExportFormat.JPEG || format == ExportFormat.WEBP_LOSSY) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Compression Quality", style = MaterialTheme.typography.bodySmall)
                                Text("$quality%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(value = quality.toFloat(), onValueChange = { quality = it.roundToInt() }, valueRange = 15f..100f)

                            OutlinedTextField(
                                value = targetKbText,
                                onValueChange = { targetKbText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Optional Target Max Size (KB, e.g. 100)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(
                                "Lossless / Alpha-preserving format active (${format.label}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioEmerald
                            )
                        }
                    }
                }
            }

            // Resize & DPI Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Resize Dimensions", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = !usePixelMode, onClick = { usePixelMode = false }, label = { Text("By %") })
                                FilterChip(selected = usePixelMode, onClick = { usePixelMode = true }, label = { Text("By Pixels") })
                            }
                        }
                        if (!usePixelMode) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Scale Percentage", style = MaterialTheme.typography.bodySmall)
                                Text("$resizePercent%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(value = resizePercent.toFloat(), onValueChange = { resizePercent = it.roundToInt() }, valueRange = 10f..200f)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = customW, onValueChange = { customW = it.filter(Char::isDigit) }, label = { Text("Width (px)") }, modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = customH, onValueChange = { customH = it.filter(Char::isDigit) }, label = { Text("Height (px)") }, modifier = Modifier.weight(1f), singleLine = true)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Maintain Aspect Ratio", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = keepAspect, onCheckedChange = { keepAspect = it })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("DPI Metadata:", style = MaterialTheme.typography.bodySmall)
                            listOf(72, 150, 300, 600).forEach { d ->
                                FilterChip(selected = dpi == d, onClick = { dpi = d }, label = { Text("$d") })
                            }
                        }
                    }
                }
            }

            // Queued Images + Before/After Size Comparison
            items(batchItems.indices.toList()) { idx ->
                val item = batchItems[idx]
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Original: ${item.bitmap.width}×${item.bitmap.height} • ${(item.originalBytes / 1024).coerceAtLeast(1)} KB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.resultBytes != null) {
                                Text(
                                    "Output: ${item.resultDims} • ${(item.resultBytes / 1024).coerceAtLeast(1)} KB (${format.label})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioEmerald
                                )
                            }
                        }
                        if (item.resultBytes != null) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Done", tint = StudioEmerald)
                        }
                    }
                }
            }

            // Codec Limitations & Read-Only Disclosure Card
            if (showCapabilities) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Codec & Format Support (Device Honest Status)", style = MaterialTheme.typography.titleSmall)
                            ImageCodecManager.getCodecCapabilities().forEach { cap ->
                                val badge = when {
                                    cap.canImport && cap.canExport -> "Read + Write"
                                    cap.canImport -> "Read-Only Import"
                                    else -> "OS Unsupported"
                                }
                                Text(
                                    "${cap.format} [$badge]: ${cap.notes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Batch Execute Button
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp) {
            Button(
                onClick = {
                    if (batchItems.isEmpty() || isRunning) return@Button
                    scope.launch {
                        isRunning = true
                        val targetKb = targetKbText.toIntOrNull()
                        val updated = mutableListOf<BatchItem>()
                        for (item in batchItems) {
                            val bmp = item.bitmap
                            val (outW, outH) = if (!usePixelMode) {
                                (bmp.width * resizePercent / 100f).roundToInt().coerceAtLeast(16) to
                                    (bmp.height * resizePercent / 100f).roundToInt().coerceAtLeast(16)
                            } else {
                                val reqW = customW.toIntOrNull()?.coerceIn(16, 6144) ?: bmp.width
                                val reqH = customH.toIntOrNull()?.coerceIn(16, 6144) ?: bmp.height
                                if (keepAspect) {
                                    val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                                    reqW to (reqW / aspect).roundToInt().coerceAtLeast(16)
                                } else reqW to reqH
                            }
                            val res = ImageCodecManager.exportToGallery(
                                context = context,
                                bitmap = bmp,
                                options = ExportOptions(
                                    fileName = "${item.name}_converted",
                                    format = format,
                                    quality = quality,
                                    resolutionPreset = ResolutionPreset.CUSTOM,
                                    customWidth = outW,
                                    customHeight = outH,
                                    dpi = dpi,
                                    targetMaxKb = targetKb
                                )
                            )
                            viewModel.repository.recordSavedExport(res)
                            updated.add(item.copy(resultBytes = res.fileSizeBytes, resultDims = "${res.width}×${res.height}"))
                        }
                        batchItems.clear()
                        batchItems.addAll(updated)
                        isRunning = false
                        viewModel.showMessage("Processed ${updated.size} image(s) to Pictures/Photo Studio Pro")
                    }
                },
                enabled = batchItems.isNotEmpty() && !isRunning,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(52.dp)
                    .testTag("batch_process_btn"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isRunning) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("Processing Batch...")
                } else {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Convert & Save All (${batchItems.size})")
                }
            }
        }
    }
}
