package com.example.ui.tools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.DetectedFaceData
import com.example.engine.ExportFormat
import com.example.engine.ExportOptions
import com.example.engine.ImageCodecManager
import com.example.engine.OnDeviceMlEngine
import com.example.ui.StudioViewModel
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class PassportPreset(
    val country: String,
    val specLabel: String,
    val widthMm: Float,
    val heightMm: Float,
    val requiredBg: String
)

private val PASSPORT_PRESETS = listOf(
    PassportPreset("India Passport / Visa", "35 × 45 mm", 35f, 45f, "Plain White"),
    PassportPreset("US Passport / Visa", "2 × 2 in (51×51 mm)", 50.8f, 50.8f, "Plain White"),
    PassportPreset("UK / EU / Schengen", "35 × 45 mm", 35f, 45f, "Light Gray / White"),
    PassportPreset("India PAN / OCI", "35 × 25 mm", 25f, 35f, "Plain White"),
    PassportPreset("Japan Visa", "45 × 45 mm", 45f, 45f, "Plain White"),
    PassportPreset("Custom Size", "User defined", 35f, 45f, "Custom")
)

private enum class DimUnit(val label: String) { MM("mm"), CM("cm"), INCH("in"), PX("px") }

@Composable
fun PassportScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBmp by remember { mutableStateOf<Bitmap?>(null) }
    var subjectMask by remember { mutableStateOf<Bitmap?>(null) }
    var faceData by remember { mutableStateOf<DetectedFaceData?>(null) }
    var renderedPhoto by remember { mutableStateOf<Bitmap?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }

    var selectedPreset by remember { mutableStateOf(PASSPORT_PRESETS.first()) }
    var customW by remember { mutableStateOf("35") }
    var customH by remember { mutableStateOf("45") }
    var unit by remember { mutableStateOf(DimUnit.MM) }
    var dpi by remember { mutableIntStateOf(300) }
    var bgColor by remember { mutableIntStateOf(AndroidColor.WHITE) }
    var removeBg by remember { mutableStateOf(true) }
    var showGuides by remember { mutableStateOf(true) }
    var isA4Paper by remember { mutableStateOf(true) }
    var copies by remember { mutableIntStateOf(8) }
    var zoomAdjust by remember { mutableFloatStateOf(1f) }
    var yOffsetAdjust by remember { mutableFloatStateOf(0f) }

    val widthMm = remember(selectedPreset, customW, unit, dpi) {
        if (selectedPreset.country != "Custom Size") selectedPreset.widthMm
        else {
            val v = customW.toFloatOrNull() ?: 35f
            when (unit) {
                DimUnit.MM -> v
                DimUnit.CM -> v * 10f
                DimUnit.INCH -> v * 25.4f
                DimUnit.PX -> (v / dpi) * 25.4f
            }.coerceIn(15f, 150f)
        }
    }
    val heightMm = remember(selectedPreset, customH, unit, dpi) {
        if (selectedPreset.country != "Custom Size") selectedPreset.heightMm
        else {
            val v = customH.toFloatOrNull() ?: 45f
            when (unit) {
                DimUnit.MM -> v
                DimUnit.CM -> v * 10f
                DimUnit.INCH -> v * 25.4f
                DimUnit.PX -> (v / dpi) * 25.4f
            }.coerceIn(15f, 150f)
        }
    }

    val pixelW = ((widthMm / 25.4f) * dpi).roundToInt().coerceIn(200, 1800)
    val pixelH = ((heightMm / 25.4f) * dpi).roundToInt().coerceIn(200, 1800)

    fun loadAndAnalyze(bmp: Bitmap) {
        scope.launch {
            isAnalyzing = true
            sourceBmp = bmp
            faceData = OnDeviceMlEngine.detectPrimaryFace(bmp)
            subjectMask = OnDeviceMlEngine.segmentSubject(bmp, featherRadius = 2f)
            isAnalyzing = false
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageCodecManager.decodeUri(context, uri, maxDim = 1800)
                if (bmp != null) loadAndAnalyze(bmp)
            }
        }
    }

    LaunchedEffect(sourceBmp, subjectMask, faceData, pixelW, pixelH, bgColor, removeBg, zoomAdjust, yOffsetAdjust) {
        val src = sourceBmp ?: return@LaunchedEffect
        renderedPhoto = withContext(Dispatchers.Default) {
            renderPassportPhoto(
                src = src,
                mask = if (removeBg) subjectMask else null,
                face = faceData,
                outW = pixelW,
                outH = pixelH,
                bgColor = bgColor,
                zoomFactor = zoomAdjust,
                yOffsetNorm = yOffsetAdjust
            )
        }
    }

    BackHandler(onBack = onBack)

    val bgSwatches = listOf(
        AndroidColor.WHITE to "White",
        0xFFE0F2FE.toInt() to "Sky Blue",
        0xFF2563EB.toInt() to "Official Blue",
        0xFFF1F5F9.toInt() to "Light Gray",
        0xFFDC2626.toInt() to "Red"
    )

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
                    Text("Passport Photo Studio", style = MaterialTheme.typography.titleLarge)
                    Text("${widthMm.roundToInt()}×${heightMm.roundToInt()} mm • ${pixelW}×${pixelH} px @ $dpi DPI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (renderedPhoto != null) {
                Button(
                    onClick = {
                        val photo = renderedPhoto ?: return@Button
                        scope.launch {
                            val pdfFile = ImageCodecManager.exportPassportPrintablePdf(
                                context, photo, widthMm, heightMm, isA4Paper, copies
                            )
                            viewModel.showMessage("Printable ${if (isA4Paper) "A4" else "4×6\""} PDF created ($copies copies)")
                            ImageCodecManager.shareFile(context, pdfFile, "application/pdf")
                        }
                    },
                    modifier = Modifier.testTag("passport_export_pdf_btn")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF")
                }
            }
        }

        // Preview Box with Official Head Position Oval & Eye-Line Guides
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(16.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0A0F1C)),
            contentAlignment = Alignment.Center
        ) {
            if (isAnalyzing) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = StudioCyan)
                    Text("Detecting face landmarks & cutting background...", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            } else if (renderedPhoto != null) {
                Box(
                    modifier = Modifier
                        .aspectRatio(widthMm / heightMm)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(2.dp, StudioCyan, RoundedCornerShape(6.dp))
                ) {
                    Image(
                        bitmap = renderedPhoto!!.asImageBitmap(),
                        contentDescription = "Passport photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (showGuides) {
                        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                            // Head oval guide
                            drawOval(
                                color = Color(0xCC22D3EE),
                                topLeft = Offset(size.width * 0.22f, size.height * 0.12f),
                                size = Size(size.width * 0.56f, size.height * 0.58f),
                                style = Stroke(width = 3f, pathEffect = dash)
                            )
                            // Eye alignment line
                            drawLine(
                                color = Color(0xBB10B981),
                                start = Offset(0f, size.height * 0.38f),
                                end = Offset(size.width, size.height * 0.38f),
                                strokeWidth = 2.5f,
                                pathEffect = dash
                            )
                        }
                    }
                }
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    shape = CircleShape,
                    color = Color(0xCC0B1120)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Face, contentDescription = null, tint = if (faceData != null) StudioEmerald else Color.Gray, modifier = Modifier.size(14.dp))
                        Text(if (faceData != null) "Face Auto-Centered" else "Manual Align", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(48.dp), tint = StudioCyan)
                    Text("Select a portrait for ID / Passport Studio", color = Color(0xFF94A3B8))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.testTag("passport_pick_photo_btn")
                        ) { Text("Pick Portrait") }
                        OutlinedButton(onClick = {
                            scope.launch(Dispatchers.IO) {
                                val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.img_sample_studio_1796529274050)
                                if (bmp != null) withContext(Dispatchers.Main) { loadAndAnalyze(bmp) }
                            }
                        }) { Text("Try Studio Portrait") }
                    }
                }
            }
        }

        // Settings Panel
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth().height(274.dp)
        ) {
            LazyColumn(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text("Country & Size Presets", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PASSPORT_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = selectedPreset == preset,
                                onClick = { selectedPreset = preset },
                                label = { Text("${preset.country} (${preset.specLabel})") }
                            )
                        }
                    }
                }

                if (selectedPreset.country == "Custom Size") {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = customW, onValueChange = { customW = it }, label = { Text("Width") }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(value = customH, onValueChange = { customH = it }, label = { Text("Height") }, modifier = Modifier.weight(1f), singleLine = true)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                            DimUnit.entries.forEach { u ->
                                FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u.label) })
                            }
                        }
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Text("ML Background Replace", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(checked = removeBg, onCheckedChange = { removeBg = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        bgSwatches.forEach { (col, name) ->
                            FilterChip(
                                selected = bgColor == col,
                                onClick = { bgColor = col },
                                label = { Text(name) },
                                leadingIcon = {
                                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(col)).border(1.dp, Color.Gray, CircleShape))
                                }
                            )
                        }
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("DPI & Head Guides", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(150, 300, 600).forEach { d ->
                                FilterChip(selected = dpi == d, onClick = { dpi = d }, label = { Text("$d") })
                            }
                            FilterChip(selected = showGuides, onClick = { showGuides = !showGuides }, label = { Text("Guides") })
                        }
                    }
                    Text("Zoom & Vertical Head Framing", style = MaterialTheme.typography.bodySmall)
                    Slider(value = zoomAdjust, onValueChange = { zoomAdjust = it }, valueRange = 0.7f..1.6f)
                    Slider(value = yOffsetAdjust, onValueChange = { yOffsetAdjust = it }, valueRange = -0.25f..0.25f)
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Print Sheet:", style = MaterialTheme.typography.labelLarge)
                        FilterChip(selected = isA4Paper, onClick = { isA4Paper = true }, label = { Text("A4 Sheet") })
                        FilterChip(selected = !isA4Paper, onClick = { isA4Paper = false }, label = { Text("4×6 in") })
                        FilterChip(selected = true, onClick = { copies = if (copies >= 12) 4 else copies + 2 }, label = { Text("$copies Copies") })
                    }
                }

                if (renderedPhoto != null) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FilledTonalButton(
                                onClick = {
                                    val p = renderedPhoto ?: return@FilledTonalButton
                                    scope.launch {
                                        val res = ImageCodecManager.exportToGallery(
                                            context, p, ExportOptions("Passport_${selectedPreset.country.take(8)}", ExportFormat.JPEG, 96, dpi = dpi)
                                        )
                                        viewModel.repository.recordSavedExport(res)
                                        viewModel.showMessage("Passport JPG saved (${res.width}×${res.height})")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save JPG")
                            }
                            OutlinedButton(
                                onClick = {
                                    val p = renderedPhoto ?: return@OutlinedButton
                                    scope.launch {
                                        val res = ImageCodecManager.exportToGallery(
                                            context, p, ExportOptions("Passport_${selectedPreset.country.take(8)}", ExportFormat.PNG, 100, dpi = dpi)
                                        )
                                        viewModel.repository.recordSavedExport(res)
                                        viewModel.showMessage("Passport PNG saved")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Save PNG") }
                        }
                    }
                }
            }
        }
    }
}

private fun renderPassportPhoto(
    src: Bitmap,
    mask: Bitmap?,
    face: DetectedFaceData?,
    outW: Int,
    outH: Int,
    bgColor: Int,
    zoomFactor: Float,
    yOffsetNorm: Float
): Bitmap {
    // Prepare cutout or raw subject
    val subject = if (mask != null) {
        val cutout = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(cutout)
        c.drawBitmap(src, 0f, 0f, null)
        val mp = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        val scaledMask = if (mask.width != src.width || mask.height != src.height) {
            Bitmap.createScaledBitmap(mask, src.width, src.height, true)
        } else mask
        c.drawBitmap(scaledMask, 0f, 0f, mp)
        if (scaledMask !== mask) scaledMask.recycle()
        cutout
    } else src

    val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(bgColor)

    val targetAspect = outW.toFloat() / outH.toFloat()
    val cropH: Float
    val cropW: Float
    val centerX: Float
    val centerY: Float

    if (face != null) {
        val faceH = face.boundsNorm.height() * src.height
        // Official passport framing: face height occupies ~48% of total photo height
        cropH = (faceH / (0.48f * zoomFactor)).coerceIn(src.height * 0.25f, src.height.toFloat())
        cropW = cropH * targetAspect
        centerX = face.boundsNorm.centerX() * src.width
        centerY = (face.boundsNorm.centerY() * src.height) + (cropH * (0.08f + yOffsetNorm))
    } else {
        cropH = (src.height / zoomFactor).coerceAtMost(src.height.toFloat())
        cropW = (cropH * targetAspect).coerceAtMost(src.width.toFloat())
        centerX = src.width * 0.5f
        centerY = src.height * (0.45f + yOffsetNorm)
    }

    val left = (centerX - cropW / 2f).coerceIn(0f, (src.width - cropW).coerceAtLeast(0f))
    val top = (centerY - cropH / 2f).coerceIn(0f, (src.height - cropH).coerceAtLeast(0f))
    val srcRect = android.graphics.Rect(
        left.toInt(),
        top.toInt(),
        (left + cropW).toInt().coerceAtMost(src.width),
        (top + cropH).toInt().coerceAtMost(src.height)
    )
    canvas.drawBitmap(subject, srcRect, RectF(0f, 0f, outW.toFloat(), outH.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    if (subject !== src) subject.recycle()
    return out
}
