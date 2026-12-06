package com.example.ui.tools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.CollageAspectRatio
import com.example.engine.CollageEngine
import com.example.engine.CollageGridTemplate
import com.example.engine.CollageStyleConfig
import com.example.engine.ExportFormat
import com.example.engine.ExportOptions
import com.example.engine.ImageCodecManager
import com.example.ui.StudioViewModel
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun CollageScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onOpenInEditor: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photos = remember { mutableStateListOf<Bitmap>() }
    var gridTemplate by remember { mutableStateOf(CollageGridTemplate.QUAD_GRID) }
    var aspectRatio by remember { mutableStateOf(CollageAspectRatio.SQUARE_1_1) }
    var themePreset by remember { mutableStateOf(CollageEngine.themePresets.first()) }
    var spacingPx by remember { mutableFloatStateOf(18f) }
    var outerMarginPx by remember { mutableFloatStateOf(20f) }
    var cornerRadiusPx by remember { mutableFloatStateOf(22f) }
    var borderWidthPx by remember { mutableFloatStateOf(0f) }
    var captionText by remember { mutableStateOf("") }
    var selectedSlotIndex by remember { mutableIntStateOf(-1) }
    var replaceTargetIndex by remember { mutableIntStateOf(-1) }
    var renderedCollage by remember { mutableStateOf<Bitmap?>(null) }

    val activeStyle = remember(
        aspectRatio, spacingPx, outerMarginPx, cornerRadiusPx, borderWidthPx, themePreset, captionText
    ) {
        CollageStyleConfig(
            aspectRatio = aspectRatio,
            spacingPx = spacingPx,
            outerMarginPx = outerMarginPx,
            cornerRadiusPx = cornerRadiusPx,
            borderWidthPx = borderWidthPx,
            borderColor = themePreset.borderColor,
            bgStart = themePreset.bgStart,
            bgEnd = themePreset.bgEnd,
            titleColor = themePreset.titleColor,
            caption = captionText.ifBlank { themePreset.defaultBadge }
        )
    }

    val multiPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val loaded = uris.take(20 - photos.size).mapNotNull { uri ->
                    ImageCodecManager.decodeUri(context, uri, maxDim = 900)
                }
                val prevSize = photos.size
                photos.addAll(loaded)
                if (prevSize == 0) {
                    gridTemplate = autoPickTemplateForCount(photos.size)
                }
            }
        }
    }

    val singleCellPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val idx = replaceTargetIndex
        replaceTargetIndex = -1
        if (uri != null && idx >= 0) {
            scope.launch {
                val bmp = ImageCodecManager.decodeUri(context, uri, maxDim = 900) ?: return@launch
                if (idx < photos.size) {
                    photos[idx] = bmp
                } else {
                    photos.add(bmp)
                }
                selectedSlotIndex = -1
            }
        }
    }

    LaunchedEffect(photos.toList(), gridTemplate, activeStyle, selectedSlotIndex) {
        if (photos.isEmpty()) {
            renderedCollage = null
            return@LaunchedEffect
        }
        renderedCollage = withContext(Dispatchers.Default) {
            CollageEngine.renderCollage(
                photos = photos.toList(),
                template = gridTemplate,
                style = activeStyle,
                maxDimension = 1080,
                selectedSlotIndex = selectedSlotIndex
            )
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0C1220))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("collage_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column {
                    Text(
                        text = "Collage Studio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = "${photos.size} photos • ${gridTemplate.label} • ${aspectRatio.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioCyan
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (photos.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                val exportBmp = withContext(Dispatchers.Default) {
                                    CollageEngine.renderCollage(
                                        photos = photos.toList(),
                                        template = gridTemplate,
                                        style = activeStyle,
                                        maxDimension = 1600,
                                        selectedSlotIndex = -1
                                    )
                                }
                                val (file, _) = viewModel.repository.importBitmapForProject(exportBmp, "collage")
                                exportBmp.recycle()
                                viewModel.openImageUri(Uri.fromFile(file), onReady = onOpenInEditor)
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("collage_edit_in_studio_btn")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val exportBmp = withContext(Dispatchers.Default) {
                                    CollageEngine.renderCollage(
                                        photos = photos.toList(),
                                        template = gridTemplate,
                                        style = activeStyle,
                                        maxDimension = 1600,
                                        selectedSlotIndex = -1
                                    )
                                }
                                val res = ImageCodecManager.exportToGallery(
                                    context,
                                    exportBmp,
                                    ExportOptions(
                                        fileName = "Rongtuli_Collage_${System.currentTimeMillis()}",
                                        format = ExportFormat.JPEG,
                                        quality = 94
                                    )
                                )
                                exportBmp.recycle()
                                viewModel.repository.recordSavedExport(res)
                                viewModel.showMessage("Collage saved to Gallery (${res.width}×${res.height})")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("collage_save_btn")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }
        }

        // 2. Interactive Live Collage Preview (Tap cell to select, tap another cell to swap!)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(14.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0A0F1C))
                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(18.dp))
                .testTag("collage_preview_box"),
            contentAlignment = Alignment.Center
        ) {
            val previewBmp = renderedCollage
            if (previewBmp != null) {
                val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val bmpW = previewBmp.width.toFloat().coerceAtLeast(1f)
                val bmpH = previewBmp.height.toFloat().coerceAtLeast(1f)
                val fit = min(boxW / bmpW, boxH / bmpH)
                val drawW = bmpW * fit
                val drawH = bmpH * fit
                val offsetX = (boxW - drawW) / 2f
                val offsetY = (boxH - drawH) / 2f

                Image(
                    bitmap = previewBmp.asImageBitmap(),
                    contentDescription = "Interactive photo collage grid preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(photos.size, gridTemplate, activeStyle, selectedSlotIndex, drawW, drawH) {
                            detectTapGestures { tapOffset ->
                                val nx = ((tapOffset.x - offsetX) / drawW).coerceIn(0f, 1f)
                                val ny = ((tapOffset.y - offsetY) / drawH).coerceIn(0f, 1f)
                                val hitIdx = CollageEngine.hitTestSlot(nx, ny, gridTemplate, photos.size, activeStyle)
                                if (hitIdx >= 0) {
                                    if (selectedSlotIndex < 0) {
                                        selectedSlotIndex = hitIdx
                                    } else if (selectedSlotIndex == hitIdx) {
                                        selectedSlotIndex = -1
                                    } else {
                                        // Swap two populated cells!
                                        if (selectedSlotIndex < photos.size && hitIdx < photos.size) {
                                            val tmp = photos[selectedSlotIndex]
                                            photos[selectedSlotIndex] = photos[hitIdx]
                                            photos[hitIdx] = tmp
                                            viewModel.showMessage("Swapped photos in slots ${selectedSlotIndex + 1} & ${hitIdx + 1}")
                                        }
                                        selectedSlotIndex = -1
                                    }
                                } else {
                                    selectedSlotIndex = -1
                                }
                            }
                        }
                )

                // Contextual floating cell toolbar when a cell is tapped
                if (selectedSlotIndex >= 0) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xE60B1120),
                        border = BorderStroke(1.dp, StudioCyan),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(10.dp)
                            .testTag("collage_cell_action_bar")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Slot ${selectedSlotIndex + 1}: tap another cell to swap",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ElectricBlue,
                                modifier = Modifier
                                    .clickable {
                                        replaceTargetIndex = selectedSlotIndex
                                        singleCellPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                    .testTag("collage_replace_cell_btn")
                            ) {
                                Text(
                                    text = "Replace",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (selectedSlotIndex < photos.size && photos.size > 1) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Remove photo from slot",
                                    tint = Color(0xFFF87171),
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable {
                                            photos.removeAt(selectedSlotIndex)
                                            selectedSlotIndex = -1
                                        }
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Deselect cell",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { selectedSlotIndex = -1 }
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xAA0B1120),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Tap any cell to swap or replace photo",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioCyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Icon(Icons.Filled.GridView, contentDescription = null, modifier = Modifier.size(48.dp), tint = StudioCyan)
                    Text(
                        text = "Select multiple photos to arrange into customizable grid templates",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF94A3B8),
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                multiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                            modifier = Modifier.testTag("collage_pick_photos_btn")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Photos")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val s = BitmapFactory.decodeResource(context.resources, R.drawable.img_sample_studio_1796529274050)
                                    val h = BitmapFactory.decodeResource(context.resources, R.drawable.img_studio_hero_1796529283167)
                                    val icon = BitmapFactory.decodeResource(context.resources, R.drawable.ic_rongtuli_icon_fg)
                                    withContext(Dispatchers.Main) {
                                        if (s != null) photos.add(s)
                                        if (h != null) photos.add(h)
                                        if (icon != null) photos.add(icon)
                                        if (s != null) photos.add(s)
                                        gridTemplate = CollageGridTemplate.QUAD_GRID
                                    }
                                }
                            },
                            modifier = Modifier.testTag("collage_demo_photos_btn")
                        ) { Text("Demo 4 Photos", color = Color.White) }
                    }
                }
            }
        }

        // 3. Customizable Grid Templates & Layout Controls Panel
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(276.dp)
        ) {
            LazyColumn(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick photo management actions
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { multiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            enabled = photos.size < 20,
                            modifier = Modifier.testTag("collage_add_more_btn")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Photos (${photos.size}/20)")
                        }
                        OutlinedButton(
                            onClick = {
                                if (photos.size >= 2) {
                                    val shuffled = photos.shuffled()
                                    photos.clear()
                                    photos.addAll(shuffled)
                                    selectedSlotIndex = -1
                                }
                            },
                            modifier = Modifier.testTag("collage_shuffle_btn")
                        ) {
                            Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Shuffle")
                        }
                        if (photos.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    photos.clear()
                                    selectedSlotIndex = -1
                                }
                            ) { Text("Clear") }
                        }
                    }
                }

                // Visual Wireframe Grid Template Picker
                item {
                    Text("Grid Templates", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("collage_template_strip")
                    ) {
                        items(CollageGridTemplate.entries, key = { it.name }) { tpl ->
                            val selected = gridTemplate == tpl
                            val previewSlots = remember(tpl, photos.size) {
                                CollageEngine.computeSlots(tpl, photos.size.coerceAtLeast(tpl.idealCount))
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) ElectricBlue.copy(alpha = 0.24f) else Color(0xFF151E31),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) StudioCyan else Color(0xFF1E293B)
                                ),
                                modifier = Modifier
                                    .width(74.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        gridTemplate = tpl
                                        selectedSlotIndex = -1
                                    }
                                    .testTag("collage_template_${tpl.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Canvas(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFF070B14))
                                            .padding(3.dp)
                                    ) {
                                        val gap = 2.5f
                                        previewSlots.forEach { slot ->
                                            val x = slot.left * size.width + gap * 0.5f
                                            val y = slot.top * size.height + gap * 0.5f
                                            val w = ((slot.right - slot.left) * size.width - gap).coerceAtLeast(2f)
                                            val h = ((slot.bottom - slot.top) * size.height - gap).coerceAtLeast(2f)
                                            drawRoundRect(
                                                color = if (selected) StudioCyan else Color(0xFF64748B),
                                                topLeft = Offset(x, y),
                                                size = Size(w, h),
                                                cornerRadius = CornerRadius(3f, 3f)
                                            )
                                        }
                                    }
                                    Text(
                                        text = tpl.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) Color.White else Color(0xFFCBD5E1),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Aspect Ratio & Theme Swatches
                item {
                    Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CollageAspectRatio.entries.forEach { ratio ->
                            FilterChip(
                                selected = aspectRatio == ratio,
                                onClick = { aspectRatio = ratio },
                                label = { Text(ratio.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("collage_ratio_${ratio.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text("Background & Frame Theme", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CollageEngine.themePresets.forEach { preset ->
                            FilterChip(
                                selected = themePreset == preset,
                                onClick = { themePreset = preset },
                                label = { Text(preset.name, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Grid Customization Sliders
                item {
                    CollageSliderItem("Cell Spacing", "${spacingPx.roundToInt()}px", spacingPx, 0f..48f) { spacingPx = it }
                    CollageSliderItem("Outer Margin", "${outerMarginPx.roundToInt()}px", outerMarginPx, 0f..48f) { outerMarginPx = it }
                    CollageSliderItem("Corner Radius", "${cornerRadiusPx.roundToInt()}px", cornerRadiusPx, 0f..64f) { cornerRadiusPx = it }
                    CollageSliderItem("Cell Border", "${borderWidthPx.roundToInt()}px", borderWidthPx, 0f..12f) { borderWidthPx = it }

                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = captionText,
                        onValueChange = { captionText = it },
                        label = { Text("Optional Collage Title / Caption") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun CollageSliderItem(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(valueText, style = MaterialTheme.typography.labelSmall, color = StudioCyan, fontWeight = FontWeight.SemiBold)
    }
    Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.height(34.dp))
}

private fun autoPickTemplateForCount(count: Int): CollageGridTemplate = when (count) {
    2 -> CollageGridTemplate.SPLIT_VERTICAL
    3 -> CollageGridTemplate.TRIO_HERO_TOP
    4 -> CollageGridTemplate.QUAD_GRID
    5 -> CollageGridTemplate.FIVE_GALLERY
    6 -> CollageGridTemplate.SIX_GRID
    9 -> CollageGridTemplate.NINE_GRID
    else -> CollageGridTemplate.AUTO_GRID
}
