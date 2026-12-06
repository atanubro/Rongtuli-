package com.example.ui.editor

import android.graphics.Bitmap
import android.graphics.ColorMatrix as AndroidColorMatrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.engine.ArtisticColorPreset
import com.example.engine.AspectRatioPreset
import com.example.engine.CropTransform
import com.example.engine.QuickColorFilter
import com.example.ui.theme.StudioCyan
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Jetpack Compose ColorMatrix factory for Grayscale, Sepia, and High Contrast filters
 * with smooth intensity interpolation (0f..1f) from identity matrix.
 */
object ComposeColorMatrixSuite {

    private val IDENTITY = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    private val SEPIA = floatArrayOf(
        0.393f, 0.769f, 0.189f, 0f, 0f,
        0.349f, 0.686f, 0.168f, 0f, 0f,
        0.272f, 0.534f, 0.131f, 0f, 0f,
        0f,     0f,     0f,     1f, 0f
    )

    private val HIGH_CONTRAST = floatArrayOf(
        1.55f, 0f,    0f,    0f, -68f,
        0f,    1.55f, 0f,    0f, -68f,
        0f,    0f,    1.55f, 0f, -68f,
        0f,    0f,    0f,    1f,  0f
    )

    fun buildMatrixValues(filter: QuickColorFilter, intensity: Float = 1f): FloatArray {
        val t = intensity.coerceIn(0f, 1f)
        if (filter == QuickColorFilter.NONE || t <= 0.001f) return IDENTITY.copyOf()

        val target: FloatArray = when (filter) {
            QuickColorFilter.NONE -> IDENTITY
            QuickColorFilter.GRAYSCALE -> ColorMatrix().apply { setToSaturation(0f) }.values
            QuickColorFilter.SEPIA -> SEPIA
            QuickColorFilter.HIGH_CONTRAST -> HIGH_CONTRAST
        }

        return FloatArray(20) { i ->
            IDENTITY[i] + (target[i] - IDENTITY[i]) * t
        }
    }

    fun buildComposeColorMatrix(filter: QuickColorFilter, intensity: Float = 1f): ColorMatrix =
        ColorMatrix(buildMatrixValues(filter, intensity))

    fun buildComposeColorFilter(filter: QuickColorFilter, intensity: Float = 1f): ColorFilter? {
        if (filter == QuickColorFilter.NONE || intensity <= 0.001f) return null
        return ColorFilter.colorMatrix(buildComposeColorMatrix(filter, intensity))
    }

    fun buildAndroidColorMatrix(filter: QuickColorFilter, intensity: Float = 1f): AndroidColorMatrix =
        AndroidColorMatrix(buildMatrixValues(filter, intensity))

    /**
     * Builds artistic color grading presets by composing multiple Jetpack Compose
     * ColorMatrix stages (saturation, contrast/brightness, and RGB channel color grading)
     * via [ColorMatrix.timesAssign] and interpolating smoothly by [intensity].
     */
    fun buildPresetColorMatrix(preset: ArtisticColorPreset, intensity: Float = 1f): ColorMatrix {
        val t = intensity.coerceIn(0f, 1f)
        if (preset == ArtisticColorPreset.NONE || t <= 0.001f) return ColorMatrix(IDENTITY.copyOf())

        val composed = ColorMatrix()
        when (preset) {
            ArtisticColorPreset.NONE -> Unit
            ArtisticColorPreset.VINTAGE -> {
                // Warm faded film: slight desaturation + warm amber/sepia channel mix + lifted matte blacks
                val sat = ColorMatrix().apply { setToSaturation(0.76f) }
                val warmTone = ColorMatrix(
                    floatArrayOf(
                        1.08f, 0.08f, 0.02f, 0f, 10f,
                        0.03f, 1.00f, 0.02f, 0f, 6f,
                        0.00f, 0.05f, 0.80f, 0f, 14f,
                        0f,    0f,    0f,    1f, 0f
                    )
                )
                val softContrast = contrastMatrix(contrast = 0.94f, brightnessOffset = 6f)
                composed.timesAssign(softContrast)
                composed.timesAssign(warmTone)
                composed.timesAssign(sat)
            }
            ArtisticColorPreset.CINEMATIC -> {
                // Teal shadows & warm golden highlights with rich theatrical contrast
                val sat = ColorMatrix().apply { setToSaturation(0.90f) }
                val tealAmber = ColorMatrix(
                    floatArrayOf(
                        1.10f, 0.02f, -0.04f, 0f, 4f,
                        0.00f, 1.02f,  0.03f, 0f, 2f,
                        -0.06f, 0.06f, 1.12f, 0f, 8f,
                        0f,     0f,    0f,    1f, 0f
                    )
                )
                val cinemaContrast = contrastMatrix(contrast = 1.18f, brightnessOffset = -6f)
                composed.timesAssign(cinemaContrast)
                composed.timesAssign(tealAmber)
                composed.timesAssign(sat)
            }
            ArtisticColorPreset.BW_HIGH_CONTRAST -> {
                // Pure monochrome saturation matrix combined with steep S-like high contrast
                val mono = ColorMatrix().apply { setToSaturation(0f) }
                val punch = contrastMatrix(contrast = 1.62f, brightnessOffset = -4f)
                composed.timesAssign(punch)
                composed.timesAssign(mono)
            }
            ArtisticColorPreset.GOLDEN_HOUR -> {
                val sat = ColorMatrix().apply { setToSaturation(1.16f) }
                val sunlight = ColorMatrix(
                    floatArrayOf(
                        1.14f, 0.04f, 0f,    0f, 10f,
                        0.02f, 1.04f, 0f,    0f, 5f,
                        0f,    0f,    0.84f, 0f, -6f,
                        0f,    0f,    0f,    1f, 0f
                    )
                )
                val contrast = contrastMatrix(contrast = 1.08f, brightnessOffset = 4f)
                composed.timesAssign(contrast)
                composed.timesAssign(sunlight)
                composed.timesAssign(sat)
            }
            ArtisticColorPreset.MOODY_FILM -> {
                val sat = ColorMatrix().apply { setToSaturation(0.68f) }
                val coolDeep = ColorMatrix(
                    floatArrayOf(
                        0.96f, 0f,    0.04f, 0f, 6f,
                        0f,    0.98f, 0.03f, 0f, 6f,
                        0.02f, 0.04f, 1.04f, 0f, 10f,
                        0f,    0f,    0f,    1f, 0f
                    )
                )
                val deepContrast = contrastMatrix(contrast = 1.22f, brightnessOffset = -12f)
                composed.timesAssign(deepContrast)
                composed.timesAssign(coolDeep)
                composed.timesAssign(sat)
            }
            ArtisticColorPreset.CRISP_VIVID -> {
                val sat = ColorMatrix().apply { setToSaturation(1.32f) }
                val pop = contrastMatrix(contrast = 1.15f, brightnessOffset = 3f)
                composed.timesAssign(pop)
                composed.timesAssign(sat)
            }
            ArtisticColorPreset.NORDIC_COOL -> {
                val sat = ColorMatrix().apply { setToSaturation(0.84f) }
                val slateCyan = ColorMatrix(
                    floatArrayOf(
                        0.90f, 0f,    0.04f, 0f, -2f,
                        0f,    1.01f, 0.04f, 0f, 3f,
                        0.02f, 0.06f, 1.14f, 0f, 10f,
                        0f,    0f,    0f,    1f, 0f
                    )
                )
                val crisp = contrastMatrix(contrast = 1.10f, brightnessOffset = 0f)
                composed.timesAssign(crisp)
                composed.timesAssign(slateCyan)
                composed.timesAssign(sat)
            }
            ArtisticColorPreset.SUNSET_MATTE -> {
                val sat = ColorMatrix().apply { setToSaturation(0.95f) }
                val roseWarm = ColorMatrix(
                    floatArrayOf(
                        1.10f, 0.03f, 0.04f, 0f, 14f,
                        0.01f, 0.96f, 0.03f, 0f, 8f,
                        0.04f, 0.02f, 0.94f, 0f, 16f,
                        0f,    0f,    0f,    1f, 0f
                    )
                )
                val matte = contrastMatrix(contrast = 0.92f, brightnessOffset = 4f)
                composed.timesAssign(matte)
                composed.timesAssign(roseWarm)
                composed.timesAssign(sat)
            }
        }

        val target = composed.values
        val blended = FloatArray(20) { i -> IDENTITY[i] + (target[i] - IDENTITY[i]) * t }
        return ColorMatrix(blended)
    }

    fun buildPresetMatrixValues(preset: ArtisticColorPreset, intensity: Float = 1f): FloatArray =
        buildPresetColorMatrix(preset, intensity).values

    fun buildPresetColorFilter(preset: ArtisticColorPreset, intensity: Float = 1f): ColorFilter? {
        if (preset == ArtisticColorPreset.NONE || intensity <= 0.001f) return null
        return ColorFilter.colorMatrix(buildPresetColorMatrix(preset, intensity))
    }

    /**
     * Composes both any active QuickColorFilter and ArtisticColorPreset into one single GPU ColorFilter.
     */
    fun buildCombinedComposeColorFilter(
        quickFilter: QuickColorFilter,
        quickIntensity: Float,
        artisticPreset: ArtisticColorPreset,
        presetIntensity: Float
    ): ColorFilter? {
        val hasQuick = quickFilter != QuickColorFilter.NONE && quickIntensity > 0.001f
        val hasPreset = artisticPreset != ArtisticColorPreset.NONE && presetIntensity > 0.001f
        if (!hasQuick && !hasPreset) return null

        val combined = ColorMatrix()
        if (hasPreset) {
            combined.timesAssign(buildPresetColorMatrix(artisticPreset, presetIntensity))
        }
        if (hasQuick) {
            combined.timesAssign(buildComposeColorMatrix(quickFilter, quickIntensity))
        }
        return ColorFilter.colorMatrix(combined)
    }

    private fun contrastMatrix(contrast: Float, brightnessOffset: Float = 0f): ColorMatrix {
        val translate = (-0.5f * contrast + 0.5f) * 255f + brightnessOffset
        return ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
}

private enum class CropDragHandle {
    NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT,
    LEFT, RIGHT, TOP, BOTTOM, MOVE
}

/**
 * Interactive Coil + Jetpack Compose image cropping workspace.
 * Displays the full source photo using Coil AsyncImage with a draggable crop region box,
 * corner & edge handles, rule-of-thirds guides, aspect-ratio locking, and live pixel readout.
 */
@Composable
fun InteractiveCropCanvas(
    sourceImagePath: String,
    fallbackBitmap: Bitmap?,
    cropTransform: CropTransform,
    liveColorFilter: ColorFilter?,
    onCropRectChanged: (left: Float, top: Float, right: Float, bottom: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var left by remember { mutableFloatStateOf(cropTransform.cropLeft.coerceIn(0f, 0.9f)) }
    var top by remember { mutableFloatStateOf(cropTransform.cropTop.coerceIn(0f, 0.9f)) }
    var right by remember { mutableFloatStateOf(cropTransform.cropRight.coerceIn(0.1f, 1f)) }
    var bottom by remember { mutableFloatStateOf(cropTransform.cropBottom.coerceIn(0.1f, 1f)) }
    var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }

    // Keep local drag box synchronized when presets or reset buttons change cropTransform
    LaunchedEffect(
        cropTransform.cropLeft,
        cropTransform.cropTop,
        cropTransform.cropRight,
        cropTransform.cropBottom
    ) {
        left = cropTransform.cropLeft.coerceIn(0f, 0.9f)
        top = cropTransform.cropTop.coerceIn(0f, 0.9f)
        right = cropTransform.cropRight.coerceIn(left + 0.08f, 1f)
        bottom = cropTransform.cropBottom.coerceIn(top + 0.08f, 1f)
    }

    val srcW = (fallbackBitmap?.width ?: 1000).coerceAtLeast(1)
    val srcH = (fallbackBitmap?.height ?: 1000).coerceAtLeast(1)
    val lockedRatio: Float? = when (cropTransform.aspectPreset) {
        AspectRatioPreset.FREE -> null
        AspectRatioPreset.ORIGINAL -> srcW.toFloat() / srcH.toFloat()
        else -> cropTransform.aspectPreset.ratio
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070B14))
            .testTag("interactive_crop_canvas"),
        contentAlignment = Alignment.Center
    ) {
        val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val fitScale = min(boxW / srcW.toFloat(), boxH / srcH.toFloat()) * 0.90f
        val drawW = srcW * fitScale
        val drawH = srcH * fitScale
        val imgLeft = (boxW - drawW) / 2f
        val imgTop = (boxH - drawH) / 2f

        // Render full uncropped photo with Coil AsyncImage + live Compose ColorMatrix filter
        val imageModel: Any? = remember(sourceImagePath, fallbackBitmap) {
            val file = File(sourceImagePath)
            if (sourceImagePath.isNotBlank() && file.exists()) file else fallbackBitmap
        }
        if (imageModel != null) {
            AsyncImage(
                model = imageModel,
                contentDescription = "Photo to crop",
                contentScale = ContentScale.Fit,
                colorFilter = liveColorFilter,
                modifier = Modifier
                    .fillMaxSize(0.90f)
                    .testTag("crop_coil_image")
            )
        }

        // Interactive Crop Selection Overlay with touch-friendly corner, edge & move handles
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("crop_drag_overlay")
                .pointerInput(drawW, drawH, imgLeft, imgTop, lockedRatio) {
                    val touchRadius = 56f // Generous touch hit zone for corners/edges
                    val minSize = 0.12f

                    detectDragGestures(
                        onDragStart = { pos ->
                            val cl = imgLeft + left * drawW
                            val ct = imgTop + top * drawH
                            val cr = imgLeft + right * drawW
                            val cb = imgTop + bottom * drawH

                            activeHandle = when {
                                hypot(pos.x - cl, pos.y - ct) <= touchRadius -> CropDragHandle.TOP_LEFT
                                hypot(pos.x - cr, pos.y - ct) <= touchRadius -> CropDragHandle.TOP_RIGHT
                                hypot(pos.x - cl, pos.y - cb) <= touchRadius -> CropDragHandle.BOTTOM_LEFT
                                hypot(pos.x - cr, pos.y - cb) <= touchRadius -> CropDragHandle.BOTTOM_RIGHT
                                abs(pos.x - cl) <= touchRadius * 0.6f && pos.y in ct..cb -> CropDragHandle.LEFT
                                abs(pos.x - cr) <= touchRadius * 0.6f && pos.y in ct..cb -> CropDragHandle.RIGHT
                                abs(pos.y - ct) <= touchRadius * 0.6f && pos.x in cl..cr -> CropDragHandle.TOP
                                abs(pos.y - cb) <= touchRadius * 0.6f && pos.x in cl..cr -> CropDragHandle.BOTTOM
                                pos.x in cl..cr && pos.y in ct..cb -> CropDragHandle.MOVE
                                else -> CropDragHandle.NONE
                            }
                        },
                        onDrag = { change, dragAmount ->
                            if (activeHandle == CropDragHandle.NONE) return@detectDragGestures
                            change.consume()
                            val dx = dragAmount.x / drawW
                            val dy = dragAmount.y / drawH

                            var nL = left
                            var nT = top
                            var nR = right
                            var nB = bottom

                            when (activeHandle) {
                                CropDragHandle.MOVE -> {
                                    val wFrac = right - left
                                    val hFrac = bottom - top
                                    nL = (left + dx).coerceIn(0f, 1f - wFrac)
                                    nT = (top + dy).coerceIn(0f, 1f - hFrac)
                                    nR = nL + wFrac
                                    nB = nT + hFrac
                                }
                                CropDragHandle.TOP_LEFT -> {
                                    nL = (left + dx).coerceIn(0f, right - minSize)
                                    nT = (top + dy).coerceIn(0f, bottom - minSize)
                                }
                                CropDragHandle.TOP_RIGHT -> {
                                    nR = (right + dx).coerceIn(left + minSize, 1f)
                                    nT = (top + dy).coerceIn(0f, bottom - minSize)
                                }
                                CropDragHandle.BOTTOM_LEFT -> {
                                    nL = (left + dx).coerceIn(0f, right - minSize)
                                    nB = (bottom + dy).coerceIn(top + minSize, 1f)
                                }
                                CropDragHandle.BOTTOM_RIGHT -> {
                                    nR = (right + dx).coerceIn(left + minSize, 1f)
                                    nB = (bottom + dy).coerceIn(top + minSize, 1f)
                                }
                                CropDragHandle.LEFT -> nL = (left + dx).coerceIn(0f, right - minSize)
                                CropDragHandle.RIGHT -> nR = (right + dx).coerceIn(left + minSize, 1f)
                                CropDragHandle.TOP -> nT = (top + dy).coerceIn(0f, bottom - minSize)
                                CropDragHandle.BOTTOM -> nB = (bottom + dy).coerceIn(top + minSize, 1f)
                                CropDragHandle.NONE -> Unit
                            }

                            // Enforce aspect ratio constraint if preset is locked
                            if (lockedRatio != null && activeHandle != CropDragHandle.MOVE) {
                                val targetNormRatio = lockedRatio * (drawH / drawW)
                                val curW = (nR - nL).coerceAtLeast(minSize)
                                val desiredH = (curW / targetNormRatio).coerceIn(minSize, 1f)
                                if (activeHandle == CropDragHandle.TOP_LEFT || activeHandle == CropDragHandle.TOP_RIGHT || activeHandle == CropDragHandle.TOP) {
                                    nT = (nB - desiredH).coerceAtLeast(0f)
                                } else {
                                    nB = (nT + desiredH).coerceAtMost(1f)
                                }
                                // Re-sync width if height hit image bounds
                                val actualH = (nB - nT).coerceAtLeast(minSize)
                                val actualW = (actualH * targetNormRatio).coerceIn(minSize, 1f)
                                if (activeHandle == CropDragHandle.TOP_LEFT || activeHandle == CropDragHandle.BOTTOM_LEFT || activeHandle == CropDragHandle.LEFT) {
                                    nL = (nR - actualW).coerceAtLeast(0f)
                                } else {
                                    nR = (nL + actualW).coerceAtMost(1f)
                                }
                            }

                            left = nL
                            top = nT
                            right = nR
                            bottom = nB
                        },
                        onDragEnd = {
                            if (activeHandle != CropDragHandle.NONE) {
                                onCropRectChanged(left, top, right, bottom)
                            }
                            activeHandle = CropDragHandle.NONE
                        },
                        onDragCancel = { activeHandle = CropDragHandle.NONE }
                    )
                }
        ) {
            val cropRect = Rect(
                left = imgLeft + left * drawW,
                top = imgTop + top * drawH,
                right = imgLeft + right * drawW,
                bottom = imgTop + bottom * drawH
            )

            // 1. Darkened scrim outside the crop rectangle
            val scrimPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(imgLeft, imgTop, imgLeft + drawW, imgTop + drawH))
                addRect(cropRect)
            }
            drawPath(path = scrimPath, color = Color(0xAA04070E))

            // 2. Crisp crop rectangle border
            drawRect(
                color = Color.White,
                topLeft = cropRect.topLeft,
                size = cropRect.size,
                style = Stroke(width = 2.5f)
            )

            // 3. Rule-of-thirds composition grid inside the crop area
            val thirdW = cropRect.width / 3f
            val thirdH = cropRect.height / 3f
            val gridColor = Color.White.copy(alpha = 0.42f)
            for (k in 1..2) {
                drawLine(
                    color = gridColor,
                    start = Offset(cropRect.left + thirdW * k, cropRect.top),
                    end = Offset(cropRect.left + thirdW * k, cropRect.bottom),
                    strokeWidth = 1.2f
                )
                drawLine(
                    color = gridColor,
                    start = Offset(cropRect.left, cropRect.top + thirdH * k),
                    end = Offset(cropRect.right, cropRect.top + thirdH * k),
                    strokeWidth = 1.2f
                )
            }

            // 4. Prominent L-shaped luminous cyan corner brackets
            val arm = 26f
            val cornerStroke = 6f
            val corners = listOf(
                Triple(cropRect.topLeft, Offset(arm, 0f), Offset(0f, arm)),
                Triple(cropRect.topRight, Offset(-arm, 0f), Offset(0f, arm)),
                Triple(cropRect.bottomLeft, Offset(arm, 0f), Offset(0f, -arm)),
                Triple(cropRect.bottomRight, Offset(-arm, 0f), Offset(0f, -arm))
            )
            corners.forEach { (origin, hVec, vVec) ->
                drawLine(StudioCyan, origin, origin + hVec, strokeWidth = cornerStroke, cap = StrokeCap.Round)
                drawLine(StudioCyan, origin, origin + vVec, strokeWidth = cornerStroke, cap = StrokeCap.Round)
            }

            // 5. Mid-edge grip bars
            val edgeBar = 18f
            val midX = (cropRect.left + cropRect.right) / 2f
            val midY = (cropRect.top + cropRect.bottom) / 2f
            drawLine(Color.White, Offset(midX - edgeBar, cropRect.top), Offset(midX + edgeBar, cropRect.top), strokeWidth = 5f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(midX - edgeBar, cropRect.bottom), Offset(midX + edgeBar, cropRect.bottom), strokeWidth = 5f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(cropRect.left, midY - edgeBar), Offset(cropRect.left, midY + edgeBar), strokeWidth = 5f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(cropRect.right, midY - edgeBar), Offset(cropRect.right, midY + edgeBar), strokeWidth = 5f, cap = StrokeCap.Round)
        }

        // Live trimmed crop pixel dimensions HUD badge
        val outW = ((right - left) * srcW).roundToInt().coerceAtLeast(1)
        val outH = ((bottom - top) * srcH).roundToInt().coerceAtLeast(1)
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            shape = CircleShape,
            color = Color(0xCC0B1120)
        ) {
            Text(
                text = "Crop: ${outW}×${outH} px • Drag corners to trim",
                style = MaterialTheme.typography.labelSmall,
                color = StudioCyan,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}
