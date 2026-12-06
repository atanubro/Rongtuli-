package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object ImageProcessor {

    /**
     * Analyzes the image's luminance & saturation histograms to compute balanced
     * brightness, contrast, and saturation adjustments alongside a 32-bin histogram sparkline.
     */
    fun analyzeHistogramAndAutoEnhance(source: Bitmap): AutoEnhanceResult {
        val maxDim = 256
        val scale = min(1f, maxDim.toFloat() / max(source.width, source.height).toFloat())
        val w = max(8, (source.width * scale).toInt())
        val h = max(8, (source.height * scale).toInt())
        val small = if (scale < 1f) Bitmap.createScaledBitmap(source, w, h, true) else source
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        if (small !== source) small.recycle()

        val hist = IntArray(256)
        var rSum = 0.0
        var gSum = 0.0
        var bSum = 0.0
        var lumSum = 0.0
        var satSum = 0.0

        for (c in px) {
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            rSum += r
            gSum += g
            bSum += b
            val lum = (r * 77 + g * 150 + b * 29) shr 8
            lumSum += lum
            hist[lum.coerceIn(0, 255)]++

            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val sat = if (maxC > 0) (maxC - minC).toFloat() / maxC.toFloat() else 0f
            satSum += sat
        }

        val total = px.size.coerceAtLeast(1)
        val rAvg = rSum / total
        val bAvg = bSum / total
        val meanLum = (lumSum / total).toFloat()
        val meanSat = (satSum / total).toFloat()

        var cum = 0
        var p2 = 0
        var p50 = 128
        var p98 = 255
        var found2 = false
        var found50 = false
        for (i in 0..255) {
            cum += hist[i]
            val frac = cum.toFloat() / total
            if (!found2 && frac >= 0.02f) { p2 = i; found2 = true }
            if (!found50 && frac >= 0.50f) { p50 = i; found50 = true }
            if (frac >= 0.98f) { p98 = i; break }
        }

        val span = (p98 - p2).coerceAtLeast(1)

        // 1. Brightness: shift dark/bright histograms toward balanced midtone luminance (~128)
        val brightnessAdj = (((128f - meanLum) * 0.42f) + ((126f - p50) * 0.22f))
            .coerceIn(-48f, 52f)

        // 2. Contrast: expand narrow/flat histograms and gently tame clipped high-contrast scenes
        val contrastAdj = ((224f - span) * 0.25f)
            .coerceIn(-12f, 44f)

        // 3. Saturation: boost muted/flat images and protect already vivid scenes from clipping
        val saturationAdj = ((0.44f - meanSat) * 72f)
            .coerceIn(-14f, 36f)

        val tempCorrection = ((bAvg - rAvg) * 0.20).coerceIn(-16.0, 16.0).toFloat()
        val shadowsLift = if (p2 < 24) 14f else 6f
        val highlightsRecover = if (p98 > 235) -14f else -4f
        val vibranceBoost = (14f + (0.40f - meanSat).coerceIn(0f, 0.3f) * 20f).coerceIn(8f, 24f)

        // Build 32 normalized histogram bins for live darkroom sparkline UI
        val bucketCount = 32
        val rawBuckets = FloatArray(bucketCount)
        var maxBucket = 1f
        for (bIdx in 0 until bucketCount) {
            var sum = 0
            val start = bIdx * 8
            for (k in start until start + 8) sum += hist[k]
            rawBuckets[bIdx] = sum.toFloat()
            if (rawBuckets[bIdx] > maxBucket) maxBucket = rawBuckets[bIdx]
        }
        val normalizedBins = rawBuckets.map { (it / maxBucket).coerceIn(0f, 1f) }

        val adjustments = ImageAdjustments(
            brightness = brightnessAdj,
            contrast = contrastAdj,
            saturation = saturationAdj,
            shadows = shadowsLift,
            highlights = highlightsRecover,
            vibrance = vibranceBoost,
            clarity = 12f,
            sharpness = 14f,
            temperature = tempCorrection
        )

        return AutoEnhanceResult(
            adjustments = adjustments,
            meanLuminance = meanLum,
            medianLuminance = p50,
            dynamicRangeSpan = span,
            meanSaturation = meanSat,
            histogramBins = normalizedBins
        )
    }

    /**
     * Real histogram percentile analyzer returning optimal non-destructive Auto-Enhance sliders.
     */
    fun computeAutoEnhance(source: Bitmap): ImageAdjustments =
        analyzeHistogramAndAutoEnhance(source).adjustments

    /**
     * Applies crop, rotation, straighten, flip, perspective correction, skew, canvas resize, and pixel resize.
     */
    fun applyGeometry(source: Bitmap, t: CropTransform): Bitmap {
        var current = source

        // 1. Crop normalized rect
        val l = (t.cropLeft.coerceIn(0f, 0.95f) * current.width).roundToInt().coerceIn(0, current.width - 1)
        val top = (t.cropTop.coerceIn(0f, 0.95f) * current.height).roundToInt().coerceIn(0, current.height - 1)
        val r = (t.cropRight.coerceIn(t.cropLeft + 0.05f, 1f) * current.width).roundToInt().coerceAtMost(current.width)
        val b = (t.cropBottom.coerceIn(t.cropTop + 0.05f, 1f) * current.height).roundToInt().coerceAtMost(current.height)
        val cw = (r - l).coerceAtLeast(8).coerceAtMost(current.width - l)
        val ch = (b - top).coerceAtLeast(8).coerceAtMost(current.height - top)
        if (l > 0 || top > 0 || cw < current.width || ch < current.height) {
            current = Bitmap.createBitmap(current, l, top, cw, ch)
        }

        // 2. Rotate90, straighten, flip, skew, perspective
        val hasTransform = t.rotation90 % 360 != 0 || abs(t.straightenDegrees) > 0.1f ||
            t.flipH || t.flipV || abs(t.skewX) > 0.005f || abs(t.skewY) > 0.005f ||
            abs(t.perspectiveX) > 0.005f || abs(t.perspectiveY) > 0.005f

        if (hasTransform) {
            val w = current.width.toFloat()
            val h = current.height.toFloat()
            val matrix = Matrix()

            if (abs(t.perspectiveX) > 0.005f || abs(t.perspectiveY) > 0.005f) {
                val dx = w * t.perspectiveX * 0.35f
                val dy = h * t.perspectiveY * 0.35f
                val srcPts = floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h)
                val dstPts = floatArrayOf(
                    max(0f, dx), max(0f, dy),
                    w - max(0f, dx), max(0f, -dy),
                    w - max(0f, -dx), h - max(0f, -dy),
                    max(0f, -dx), h - max(0f, dy)
                )
                matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)
            }
            if (abs(t.skewX) > 0.005f || abs(t.skewY) > 0.005f) {
                matrix.postSkew(t.skewX, t.skewY, w / 2f, h / 2f)
            }
            if (t.flipH || t.flipV) {
                matrix.postScale(if (t.flipH) -1f else 1f, if (t.flipV) -1f else 1f, w / 2f, h / 2f)
            }
            val totalAngle = t.rotation90.toFloat() + t.straightenDegrees
            if (abs(totalAngle) > 0.05f) {
                matrix.postRotate(totalAngle, w / 2f, h / 2f)
            }
            val bounds = RectF(0f, 0f, w, h)
            matrix.mapRect(bounds)
            val outW = bounds.width().roundToInt().coerceAtLeast(1)
            val outH = bounds.height().roundToInt().coerceAtLeast(1)
            matrix.postTranslate(-bounds.left, -bounds.top)
            val transformed = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(transformed)
            canvas.drawBitmap(current, matrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            if (current !== source) current.recycle()
            current = transformed
        }

        // 3. Canvas padding resize
        if (t.canvasPaddingRatio > 0.005f) {
            val pad = (min(current.width, current.height) * t.canvasPaddingRatio).roundToInt()
            val padded = Bitmap.createBitmap(current.width + pad * 2, current.height + pad * 2, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(padded)
            if (t.canvasBgColor != Color.TRANSPARENT) {
                canvas.drawColor(t.canvasBgColor)
            }
            canvas.drawBitmap(current, pad.toFloat(), pad.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))
            if (current !== source) current.recycle()
            current = padded
        }

        return current
    }

    /**
     * Applies ALL 27 professional adjustments + ALL 20 filters with real intensity blending.
     */
    fun applyAdjustmentsAndFilter(
        source: Bitmap,
        adj: ImageAdjustments,
        filter: FilterPreset,
        filterIntensity: Float
    ): Bitmap {
        val filterAdj = presetToAdjustments(filter)
        val fI = if (filter == FilterPreset.ORIGINAL) 0f else filterIntensity.coerceIn(0f, 1f)

        val eff = mergeAdjustments(adj, filterAdj, fI)
        val hasTintFilter = filter != FilterPreset.ORIGINAL && fI > 0.01f
        if (eff.isDefault() && !hasTintFilter) return source

        var working = source
        if (eff.noiseReduction > 2f) {
            val den = ImageEffectsProcessor.applySmartEnhance(working, SmartEnhanceMode.DENOISE)
            if (working !== source) working.recycle()
            working = den
        }

        val w = working.width; val h = working.height
        val px = IntArray(w * h)
        working.getPixels(px, 0, w, 0, 0, w, h)

        val expMult = 2.0.pow((eff.exposure / 100.0)).toFloat()
        val brightOff = eff.brightness * 1.15f + eff.hslLum * 0.85f
        val contrastFactor = ((100f + eff.contrast + eff.dehaze * 0.45f) / 100f).coerceIn(0.15f, 2.5f)
        val satFactor = ((100f + eff.saturation + eff.hslSat) / 100f).coerceIn(0f, 2.5f)
        val vibFactor = eff.vibrance / 100f
        val gammaVal = (1f - eff.gamma / 180f).coerceIn(0.35f, 2.5f)
        val tempShift = (eff.temperature + eff.warmth * 0.8f + eff.whiteBalanceKelvin * 0.9f) * 0.45f
        val tintShift = eff.tint * 0.40f
        val rBal = 1f + eff.redBalance / 150f
        val gBal = 1f + eff.greenBalance / 150f
        val bBal = 1f + eff.blueBalance / 150f
        val hueShift = eff.hue + eff.hslHue * 1.2f
        val doHue = abs(hueShift) > 0.5f

        val blackIn = ((eff.levelsBlack * 1.8f) + max(0f, -eff.blackPoint * 0.45f)).coerceIn(0f, 180f)
        val whiteIn = ((eff.levelsWhite * 2.55f) - max(0f, -eff.whitePoint * 0.45f)).coerceIn(blackIn + 15f, 255f)
        val levelScale = 255f / (whiteIn - blackIn)
        val blackLift = (eff.fade * 0.55f) + max(0f, eff.blackPoint * 0.35f)
        val whiteGain = 1f + max(0f, eff.whitePoint * 0.004f)
        val dehazeDark = max(0f, eff.dehaze) * 0.25f

        // Precompute 256-entry tonal curve LUT for high-speed shadows/midtones/highlights/gamma/levels/fade
        val lut = IntArray(256)
        for (v in 0..255) {
            var n = ((v - blackIn) * levelScale).coerceIn(0f, 255f) / 255f
            if (abs(gammaVal - 1f) > 0.01f) n = n.pow(gammaVal)

            // Tonal shadows / midtones / highlights curve
            val shadowMask = (1f - n) * (1f - n)
            val highMask = n * n
            val midMask = 4f * n * (1f - n)
            n += ((eff.shadows + eff.curveShadows) / 300f) * shadowMask
            n += ((eff.highlights + eff.curveHighlights) / 300f) * highMask
            n += (eff.curveMidtones / 280f) * midMask
            n = n.coerceIn(0f, 1f)

            var out = n * 255f * expMult * whiteGain + brightOff - dehazeDark
            out = (out - 128f) * contrastFactor + 128f
            out = out * (1f - blackLift / 255f) + blackLift
            lut[v] = out.roundToInt().coerceIn(0, 255)
        }

        val cx = w * 0.5f; val cy = h * 0.5f; val maxR = hypot(cx, cy).coerceAtLeast(1f)
        val doVignette = eff.vignette > 0.5f
        val vigAmt = eff.vignette / 100f
        val doGrain = eff.grain > 0.5f
        val grainAmt = eff.grain * 0.45f
        val hsv = FloatArray(3)

        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val i = row + x
                val c = px[i]
                val a = (c ushr 24) and 0xFF
                var r = lut[(c ushr 16) and 0xFF].toFloat()
                var g = lut[(c ushr 8) and 0xFF].toFloat()
                var b = lut[c and 0xFF].toFloat()

                // White balance, temperature, tint, RGB balance
                r = (r * rBal + tempShift).coerceIn(0f, 255f)
                g = (g * gBal - tintShift * 0.6f).coerceIn(0f, 255f)
                b = (b * bBal - tempShift + tintShift * 0.5f).coerceIn(0f, 255f)

                // Saturation & Vibrance
                val gray = 0.299f * r + 0.587f * g + 0.114f * b
                val maxCh = max(r, max(g, b))
                val minCh = min(r, min(g, b))
                val curSat = if (maxCh > 1f) (maxCh - minCh) / maxCh else 0f
                val effSat = (satFactor + vibFactor * (1f - curSat)).coerceIn(0f, 2.6f)
                r = (gray + (r - gray) * effSat).coerceIn(0f, 255f)
                g = (gray + (g - gray) * effSat).coerceIn(0f, 255f)
                b = (gray + (b - gray) * effSat).coerceIn(0f, 255f)

                // Hue rotation
                if (doHue) {
                    Color.RGBToHSV(r.toInt(), g.toInt(), b.toInt(), hsv)
                    hsv[0] = ((hsv[0] + hueShift) % 360f + 360f) % 360f
                    val hc = Color.HSVToColor(hsv)
                    r = ((hc ushr 16) and 0xFF).toFloat()
                    g = ((hc ushr 8) and 0xFF).toFloat()
                    b = (hc and 0xFF).toFloat()
                }

                // Special signature filter color matrices (Sepia, B&W, Cinematic Teal-Orange, Pro Grade)
                if (hasTintFilter) {
                    val tinted = applyFilterSignature(r, g, b, filter)
                    r += (tinted[0] - r) * fI
                    g += (tinted[1] - g) * fI
                    b += (tinted[2] - b) * fI
                }

                // Film Grain (fast deterministic hash noise)
                if (doGrain) {
                    val hash = (((x * 374761393 + y * 668265263) xor (x * y * 1274126177)) and 0xFF) / 127.5f - 1f
                    val gNoise = hash * grainAmt
                    r = (r + gNoise).coerceIn(0f, 255f)
                    g = (g + gNoise).coerceIn(0f, 255f)
                    b = (b + gNoise).coerceIn(0f, 255f)
                }

                // Vignette
                if (doVignette) {
                    val dist = hypot(x - cx, y - cy) / maxR
                    val factor = (1f - vigAmt * (dist * dist * 0.92f)).coerceIn(0.12f, 1f)
                    r *= factor; g *= factor; b *= factor
                }

                px[i] = (a shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or
                    (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
            }
        }

        var result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(px, 0, w, 0, 0, w, h) }
        if (working !== source) working.recycle()

        // Sharpness, Clarity, and Structure via unsharp mask
        val detailAmt = ((eff.sharpness * 0.011f) + (eff.clarity * 0.008f) + (eff.structure * 0.009f)).coerceIn(-0.4f, 1.4f)
        if (abs(detailAmt) > 0.04f) {
            val sharpened = ImageEffectsProcessor.applyUnsharpMask(result, detailAmt)
            result.recycle()
            result = sharpened
        }
        return result
    }

    private fun applyFilterSignature(r: Float, g: Float, b: Float, filter: FilterPreset): FloatArray {
        val lum = 0.299f * r + 0.587f * g + 0.114f * b
        return when (filter) {
            FilterPreset.BW -> floatArrayOf(lum, lum, lum)
            FilterPreset.SEPIA -> floatArrayOf(
                min(255f, r * 0.393f + g * 0.769f + b * 0.189f),
                min(255f, r * 0.349f + g * 0.686f + b * 0.168f),
                min(255f, r * 0.272f + g * 0.534f + b * 0.131f)
            )
            FilterPreset.CINEMATIC -> {
                // Teal shadows + warm golden highlights
                val shadowW = (1f - lum / 255f)
                val highW = lum / 255f
                floatArrayOf(
                    (r + highW * 16f - shadowW * 10f).coerceIn(0f, 255f),
                    (g + shadowW * 6f + highW * 4f).coerceIn(0f, 255f),
                    (b + shadowW * 20f - highW * 12f).coerceIn(0f, 255f)
                )
            }
            FilterPreset.PRO_GRADE -> {
                val highW = lum / 255f
                floatArrayOf(
                    (r * 1.04f + highW * 8f).coerceIn(0f, 255f),
                    (g * 1.01f).coerceIn(0f, 255f),
                    (b * 0.96f + (1f - highW) * 14f).coerceIn(0f, 255f)
                )
            }
            FilterPreset.VINTAGE -> floatArrayOf(
                (r * 0.96f + 16f).coerceIn(0f, 255f),
                (g * 0.92f + 10f).coerceIn(0f, 255f),
                (b * 0.80f + 18f).coerceIn(0f, 255f)
            )
            else -> floatArrayOf(r, g, b)
        }
    }

    private fun presetToAdjustments(preset: FilterPreset): ImageAdjustments = when (preset) {
        FilterPreset.ORIGINAL -> ImageAdjustments()
        FilterPreset.NATURAL -> ImageAdjustments(contrast = 8f, vibrance = 12f, clarity = 6f)
        FilterPreset.PORTRAIT -> ImageAdjustments(exposure = 8f, warmth = 10f, shadows = 14f, highlights = -10f, vibrance = 8f)
        FilterPreset.LANDSCAPE -> ImageAdjustments(contrast = 16f, vibrance = 24f, clarity = 18f, dehaze = 14f)
        FilterPreset.VINTAGE -> ImageAdjustments(contrast = -6f, saturation = -22f, warmth = 18f, fade = 26f, grain = 18f, vignette = 24f)
        FilterPreset.RETRO -> ImageAdjustments(contrast = 12f, saturation = -14f, temperature = 20f, tint = -10f, fade = 20f, grain = 22f)
        FilterPreset.CINEMATIC -> ImageAdjustments(contrast = 20f, highlights = -14f, shadows = 10f, saturation = -10f, clarity = 14f, vignette = 28f)
        FilterPreset.BW -> ImageAdjustments(contrast = 22f, saturation = -100f, clarity = 14f)
        FilterPreset.SEPIA -> ImageAdjustments(contrast = 6f, warmth = 22f, fade = 10f, vignette = 18f)
        FilterPreset.HDR -> ImageAdjustments(contrast = 26f, shadows = 36f, highlights = -34f, clarity = 30f, structure = 28f, vibrance = 26f)
        FilterPreset.WARM -> ImageAdjustments(temperature = 28f, warmth = 22f, vibrance = 10f)
        FilterPreset.COOL -> ImageAdjustments(temperature = -28f, blueBalance = 14f, contrast = 8f)
        FilterPreset.MATTE -> ImageAdjustments(contrast = -10f, fade = 38f, saturation = -16f, blackPoint = 18f)
        FilterPreset.DRAMATIC -> ImageAdjustments(contrast = 38f, shadows = -16f, clarity = 28f, saturation = -18f, vignette = 38f)
        FilterPreset.GOLDEN_HOUR -> ImageAdjustments(exposure = 10f, temperature = 34f, warmth = 26f, highlights = -12f, vibrance = 18f)
        FilterPreset.NIGHT -> ImageAdjustments(exposure = -14f, contrast = 24f, temperature = -22f, blueBalance = 18f, shadows = -12f, vignette = 30f)
        FilterPreset.FOOD -> ImageAdjustments(exposure = 10f, contrast = 14f, warmth = 16f, saturation = 24f, clarity = 16f, sharpness = 20f)
        FilterPreset.FILM -> ImageAdjustments(contrast = 10f, saturation = -12f, fade = 18f, grain = 26f, tint = 8f, warmth = 8f)
        FilterPreset.PASTEL -> ImageAdjustments(exposure = 14f, contrast = -16f, saturation = -14f, fade = 22f, highlights = -18f, shadows = 24f)
        FilterPreset.PRO_GRADE -> ImageAdjustments(contrast = 18f, shadows = 12f, highlights = -16f, vibrance = 14f, clarity = 16f, vignette = 16f)
    }

    private fun mergeAdjustments(a: ImageAdjustments, f: ImageAdjustments, w: Float): ImageAdjustments {
        if (w <= 0.001f) return a
        return a.copy(
            brightness = a.brightness + f.brightness * w,
            contrast = a.contrast + f.contrast * w,
            exposure = a.exposure + f.exposure * w,
            saturation = a.saturation + f.saturation * w,
            vibrance = a.vibrance + f.vibrance * w,
            highlights = a.highlights + f.highlights * w,
            shadows = a.shadows + f.shadows * w,
            temperature = a.temperature + f.temperature * w,
            tint = a.tint + f.tint * w,
            warmth = a.warmth + f.warmth * w,
            sharpness = a.sharpness + f.sharpness * w,
            clarity = a.clarity + f.clarity * w,
            structure = a.structure + f.structure * w,
            blueBalance = a.blueBalance + f.blueBalance * w,
            blackPoint = a.blackPoint + f.blackPoint * w,
            fade = a.fade + f.fade * w,
            grain = a.grain + f.grain * w,
            vignette = a.vignette + f.vignette * w,
            dehaze = a.dehaze + f.dehaze * w
        )
    }

    /**
     * Complete non-destructive multi-layer rendering pipeline!
     * Preserves original source bitmap and composites geometry, inpainting, background replacement,
     * adjustments, filters, portrait beauty, special effects, drawing, text, stickers, and frames.
     */
    fun renderDocument(
        context: Context,
        originalSource: Bitmap,
        doc: EditorDocument,
        subjectMask: Bitmap? = null,
        faceData: DetectedFaceData? = null,
        maxDimension: Int = 1440,
        bakeQuickColorFilter: Boolean = true
    ): Bitmap {
        // Scale down for fast interactive preview while keeping full quality on export
        val baseScaled = scaleDownIfNeeded(originalSource, maxDimension)
        val geom = applyGeometry(baseScaled, doc.cropTransform)
        if (baseScaled !== originalSource && baseScaled !== geom) baseScaled.recycle()

        // Smart Enhance stage
        var processed = if (doc.smartEnhance != SmartEnhanceMode.NONE && doc.smartEnhance != SmartEnhanceMode.AUTO_ENHANCE) {
            ImageEffectsProcessor.applySmartEnhance(geom, doc.smartEnhance).also {
                if (geom !== originalSource) geom.recycle()
            }
        } else geom

        // Object removal / blemish inpainting stage
        if (doc.objectRemovalStrokes.isNotEmpty()) {
            val inpainted = ImageEffectsProcessor.applyObjectRemovalInpaint(processed, doc.objectRemovalStrokes)
            if (processed !== originalSource) processed.recycle()
            processed = inpainted
        }

        // Adjustments + Filter stage
        val adjOut = applyAdjustmentsAndFilter(processed, doc.adjustments, doc.filter, doc.filterIntensity)
        if (adjOut !== processed && processed !== originalSource) processed.recycle()
        processed = adjOut

        // Compute effective subject mask scaled to processed dimensions if needed
        val effectiveMask: Bitmap? = if (subjectMask != null &&
            (doc.background.mode != BackgroundMode.ORIGINAL ||
                doc.specialEffect == SpecialEffectType.BACKGROUND_BLUR ||
                doc.specialEffect == SpecialEffectType.BOKEH ||
                doc.portrait.portraitBlur > 0.02f)
        ) {
            val transformedMask = applyGeometry(subjectMask, doc.cropTransform)
            val sizedMask = if (transformedMask.width != processed.width || transformedMask.height != processed.height) {
                Bitmap.createScaledBitmap(transformedMask, processed.width, processed.height, true).also {
                    if (transformedMask !== subjectMask) transformedMask.recycle()
                }
            } else transformedMask
            val strokedMask = if (doc.maskStrokes.isNotEmpty()) {
                OnDeviceMlEngine.applyManualMaskStrokes(sizedMask, doc.maskStrokes).also {
                    if (sizedMask !== subjectMask) sizedMask.recycle()
                }
            } else sizedMask
            if (doc.background.edgeFeather >= 1f && doc.background.mode != BackgroundMode.ORIGINAL) {
                ImageEffectsProcessor.featherAlphaMask(strokedMask, doc.background.edgeFeather.roundToInt()).also {
                    if (strokedMask !== subjectMask) strokedMask.recycle()
                }
            } else strokedMask
        } else null

        // Portrait Beauty stage
        if (!doc.portrait.isDefault()) {
            val beauty = ImageEffectsProcessor.applyPortraitBeauty(processed, doc.portrait, faceData, effectiveMask)
            if (beauty !== processed && processed !== originalSource) processed.recycle()
            processed = beauty
        }

        // Special Effect stage
        if (doc.specialEffect != SpecialEffectType.NONE && doc.effectIntensity > 0.01f) {
            val fx = ImageEffectsProcessor.applySpecialEffect(
                processed, doc.specialEffect, doc.effectIntensity, effectiveMask, doc.selectiveHueTarget
            )
            if (fx !== processed && processed !== originalSource) processed.recycle()
            processed = fx
        }

        // Background replacement / cutout stage
        if (doc.background.mode != BackgroundMode.ORIGINAL && effectiveMask != null) {
            val bgComposited = compositeBackground(processed, effectiveMask, doc.background)
            if (processed !== originalSource) processed.recycle()
            processed = bgComposited
        }

        if (effectiveMask != null && effectiveMask !== subjectMask) effectiveMask.recycle()

        // Create final canvas & composite all non-destructive layers in order!
        val outW = processed.width
        val outH = processed.height
        val finalBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(finalBitmap)

        val baseLayer = doc.layers.firstOrNull { it.id == "base_image" }
        if (baseLayer == null || baseLayer.visible) {
            val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = ((baseLayer?.opacity ?: 1f) * 255f).toInt().coerceIn(0, 255)
            }
            canvas.drawBitmap(processed, 0f, 0f, basePaint)
        }

        // Composite additional layers above base image
        for (layer in doc.layers) {
            if (!layer.visible || layer.id == "base_image") continue
            val layerAlpha = (layer.opacity * 255f).toInt().coerceIn(0, 255)
            if (layerAlpha <= 0) continue

            when (layer.type) {
                LayerType.ADJUSTMENT -> {
                    val delta = layer.adjustmentDelta ?: continue
                    if (!delta.isDefault()) {
                        val adjCopy = applyAdjustmentsAndFilter(finalBitmap, delta, FilterPreset.ORIGINAL, 0f)
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = layerAlpha }
                        applyBlendMode(p, layer.blendMode)
                        canvas.drawBitmap(adjCopy, 0f, 0f, p)
                        adjCopy.recycle()
                    }
                }
                LayerType.IMAGE -> {
                    val path = layer.imagePath ?: continue
                    val overlayBmp = runCatching { BitmapFactory.decodeFile(path) }.getOrNull() ?: continue
                    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = layerAlpha }
                    applyBlendMode(p, layer.blendMode)
                    canvas.save()
                    canvas.translate(layer.x * outW, layer.y * outH)
                    canvas.rotate(layer.rotation)
                    val targetW = outW * 0.5f * layer.scale
                    val aspect = overlayBmp.height.toFloat() / max(1, overlayBmp.width).toFloat()
                    val targetH = targetW * aspect
                    canvas.drawBitmap(overlayBmp, null, RectF(-targetW / 2f, -targetH / 2f, targetW / 2f, targetH / 2f), p)
                    canvas.restore()
                    overlayBmp.recycle()
                }
                LayerType.DRAWING -> {
                    renderDrawingLayer(canvas, finalBitmap, layer, outW, outH)
                }
                LayerType.TEXT -> {
                    renderTextLayer(context, canvas, layer, outW, outH)
                }
                LayerType.STICKER -> {
                    renderStickerLayer(canvas, layer, outW, outH)
                }
                LayerType.FRAME -> {
                    renderFrameLayer(canvas, layer, outW, outH)
                }
            }
        }

        if (doc.watermark.isActive()) {
            renderWatermark(context, canvas, doc.watermark, outW, outH)
        }

        if (processed !== originalSource) processed.recycle()
        var outputBitmap = finalBitmap
        if (bakeQuickColorFilter) {
            if (doc.quickColorFilter != QuickColorFilter.NONE && doc.quickFilterIntensity > 0.001f) {
                val filtered = applyQuickColorFilter(outputBitmap, doc.quickColorFilter, doc.quickFilterIntensity)
                outputBitmap.recycle()
                outputBitmap = filtered
            }
            if (doc.artisticPreset != ArtisticColorPreset.NONE && doc.artisticPresetIntensity > 0.001f) {
                val graded = applyArtisticPreset(outputBitmap, doc.artisticPreset, doc.artisticPresetIntensity)
                outputBitmap.recycle()
                outputBitmap = graded
            }
        }
        return outputBitmap
    }

    /**
     * Bakes a Compose ArtisticColorPreset ColorMatrix combination into a Bitmap
     * for pixel-accurate full-res exports and visual history thumbnails.
     */
    fun applyArtisticPreset(source: Bitmap, preset: ArtisticColorPreset, intensity: Float = 1f): Bitmap {
        val t = intensity.coerceIn(0f, 1f)
        if (preset == ArtisticColorPreset.NONE || t <= 0.001f) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }
        val values = com.example.ui.editor.ComposeColorMatrixSuite.buildPresetMatrixValues(preset, t)
        return applyColorMatrixValues(source, values)
    }

    /**
     * Bakes the Jetpack Compose ColorMatrix suite (Grayscale, Sepia, High Contrast) into a Bitmap
     * using identical 5x4 ColorMatrix coefficients for pixel-accurate exports.
     */
    fun applyQuickColorFilter(source: Bitmap, filter: QuickColorFilter, intensity: Float = 1f): Bitmap {
        val t = intensity.coerceIn(0f, 1f)
        if (filter == QuickColorFilter.NONE || t <= 0.001f) return source.copy(Bitmap.Config.ARGB_8888, false)
        val identity = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        val target = when (filter) {
            QuickColorFilter.NONE -> identity
            QuickColorFilter.GRAYSCALE -> ColorMatrix().apply { setSaturation(0f) }.array
            QuickColorFilter.SEPIA -> floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f,     0f,     0f,     1f, 0f
            )
            QuickColorFilter.HIGH_CONTRAST -> floatArrayOf(
                1.55f, 0f,    0f,    0f, -68f,
                0f,    1.55f, 0f,    0f, -68f,
                0f,    0f,    1.55f, 0f, -68f,
                0f,    0f,    0f,    1f,  0f
            )
        }
        val blended = FloatArray(20) { i -> identity[i] + (target[i] - identity[i]) * t }
        return applyColorMatrixValues(source, blended)
    }

    private fun applyColorMatrixValues(source: Bitmap, m: FloatArray): Bitmap {
        val w = source.width
        val h = source.height
        val px = IntArray(w * h)
        source.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val c = px[i]
            val a = (c ushr 24) and 0xFF
            val r = ((c ushr 16) and 0xFF).toFloat()
            val g = ((c ushr 8) and 0xFF).toFloat()
            val b = (c and 0xFF).toFloat()
            val nr = (m[0] * r + m[1] * g + m[2] * b + m[3] * a + m[4]).roundToInt().coerceIn(0, 255)
            val ng = (m[5] * r + m[6] * g + m[7] * b + m[8] * a + m[9]).roundToInt().coerceIn(0, 255)
            val nb = (m[10] * r + m[11] * g + m[12] * b + m[13] * a + m[14]).roundToInt().coerceIn(0, 255)
            val na = (m[15] * r + m[16] * g + m[17] * b + m[18] * a + m[19]).roundToInt().coerceIn(0, 255)
            px[i] = (na shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(px, 0, w, 0, 0, w, h) }
    }

    private fun compositeBackground(subject: Bitmap, mask: Bitmap, cfg: BackgroundConfig): Bitmap {
        val w = subject.width; val h = subject.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // 1. Draw chosen background
        when (cfg.mode) {
            BackgroundMode.ORIGINAL -> canvas.drawBitmap(subject, 0f, 0f, null)
            BackgroundMode.TRANSPARENT -> { /* Keep alpha 0 checkerboard transparency */ }
            BackgroundMode.SOLID -> canvas.drawColor(cfg.solidColor)
            BackgroundMode.GRADIENT -> {
                val gp = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, w.toFloat(), h.toFloat(),
                        cfg.gradientStart, cfg.gradientEnd, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), gp)
            }
            BackgroundMode.BLUR -> {
                val bgBlur = ImageEffectsProcessor.fastBoxBlur(subject, cfg.blurRadius.roundToInt().coerceIn(3, 30), 2)
                canvas.drawBitmap(bgBlur, 0f, 0f, null)
                bgBlur.recycle()
            }
            BackgroundMode.IMAGE -> {
                val bgBmp = cfg.bgImagePath?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
                if (bgBmp != null) {
                    canvas.drawBitmap(bgBmp, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                    bgBmp.recycle()
                } else {
                    canvas.drawColor(cfg.solidColor)
                }
            }
        }

        // 2. Cut out subject using alpha mask
        val cutout = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cc = Canvas(cutout)
        cc.drawBitmap(subject, 0f, 0f, null)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        cc.drawBitmap(mask, 0f, 0f, maskPaint)

        // 3. Optional realistic subject drop shadow
        if (cfg.shadowOpacity > 0.02f) {
            val shadowBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val sc = Canvas(shadowBmp)
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((cfg.shadowOpacity * 190).toInt().coerceIn(0, 210), 0, 0, 0)
            }
            sc.drawBitmap(mask.extractAlpha(), 0f, 0f, sp)
            val blurredShadow = ImageEffectsProcessor.fastBoxBlur(shadowBmp, 10, 1)
            shadowBmp.recycle()
            canvas.save()
            canvas.translate(cfg.foregroundOffsetX * w, (cfg.foregroundOffsetY + cfg.shadowOffsetY) * h)
            canvas.scale(cfg.foregroundScale, cfg.foregroundScale, w / 2f, h / 2f)
            canvas.drawBitmap(blurredShadow, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            blurredShadow.recycle()
        }

        // 4. Draw foreground subject with user scale & offset
        canvas.save()
        canvas.translate(cfg.foregroundOffsetX * w, cfg.foregroundOffsetY * h)
        canvas.scale(cfg.foregroundScale, cfg.foregroundScale, w / 2f, h / 2f)
        canvas.drawBitmap(cutout, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
        cutout.recycle()
        return out
    }

    private fun renderDrawingLayer(canvas: Canvas, currentBitmap: Bitmap, layer: EditorLayer, w: Int, h: Int) {
        if (layer.strokes.isEmpty()) return
        val dim = min(w, h).toFloat()
        val offscreen = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val oc = Canvas(offscreen)

        for (stroke in layer.strokes) {
            if (stroke.points.isEmpty()) continue
            val sw = (stroke.widthRatio * dim).coerceAtLeast(3f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = stroke.color
                alpha = (stroke.opacity * 255f).toInt().coerceIn(10, 255)
                strokeWidth = sw
                style = if (stroke.filled) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                if (stroke.hardness < 0.75f) {
                    val blurR = ((1f - stroke.hardness) * sw * 0.55f).coerceAtLeast(1f)
                    maskFilter = BlurMaskFilter(blurR, BlurMaskFilter.Blur.NORMAL)
                }
            }

            when (stroke.tool) {
                BrushToolType.PENCIL -> {
                    paint.strokeWidth = (sw * 0.45f).coerceAtLeast(2f)
                    drawFreehandPath(oc, stroke.points, w, h, paint)
                }
                BrushToolType.MARKER -> {
                    paint.strokeCap = Paint.Cap.SQUARE
                    paint.alpha = (stroke.opacity * 210f).toInt()
                    drawFreehandPath(oc, stroke.points, w, h, paint)
                }
                BrushToolType.HIGHLIGHTER -> {
                    paint.strokeCap = Paint.Cap.SQUARE
                    paint.alpha = (stroke.opacity * 105f).toInt()
                    paint.strokeWidth = sw * 1.6f
                    drawFreehandPath(oc, stroke.points, w, h, paint)
                }
                BrushToolType.ERASER -> {
                    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    drawFreehandPath(oc, stroke.points, w, h, paint)
                }
                BrushToolType.DODGE -> {
                    paint.color = Color.WHITE
                    paint.alpha = (stroke.opacity * 75f).toInt()
                    paint.maskFilter = BlurMaskFilter((sw * 0.5f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
                    drawFreehandPath(oc, stroke.points, w, h, paint)
                }
                BrushToolType.BURN -> {
                    paint.color = Color.BLACK
                    paint.alpha = (stroke.opacity * 85f).toInt()
                    paint.maskFilter = BlurMaskFilter((sw * 0.5f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
                    drawFreehandPath(oc, stroke.points, w, h, paint)
                }
                BrushToolType.CLONE_STAMP, BrushToolType.HEALING_BRUSH, BrushToolType.SMUDGE -> {
                    // Sample color/pixels offset from the stroke start and dab smoothly along path
                    val startPt = stroke.points.first()
                    val sx = (startPt.x * w).toInt().coerceIn(0, w - 1)
                    val sy = (startPt.y * h).toInt().coerceIn(0, h - 1)
                    val sampled = currentBitmap.getPixel(sx, sy)
                    paint.color = sampled
                    paint.alpha = if (stroke.tool == BrushToolType.SMUDGE) 115 else 210
                    paint.maskFilter = BlurMaskFilter((sw * 0.35f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
                    drawFreehandPath(oc, stroke.points, w, h, paint)
                }
                BrushToolType.FLOOD_FILL -> {
                    val p0 = stroke.points.first()
                    performFloodFill(currentBitmap, (p0.x * w).toInt(), (p0.y * h).toInt(), stroke.color, 44)
                }
                BrushToolType.LINE -> {
                    val a = stroke.points.first(); val b = stroke.points.last()
                    oc.drawLine(a.x * w, a.y * h, b.x * w, b.y * h, paint)
                }
                BrushToolType.ARROW -> {
                    val a = stroke.points.first(); val b = stroke.points.last()
                    val x1 = a.x * w; val y1 = a.y * h; val x2 = b.x * w; val y2 = b.y * h
                    oc.drawLine(x1, y1, x2, y2, paint)
                    val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                    val headLen = (sw * 3.2f).coerceAtLeast(18f)
                    val pArrow = Path().apply {
                        moveTo(x2, y2)
                        lineTo((x2 - headLen * cos(angle - PI / 6)).toFloat(), (y2 - headLen * sin(angle - PI / 6)).toFloat())
                        moveTo(x2, y2)
                        lineTo((x2 - headLen * cos(angle + PI / 6)).toFloat(), (y2 - headLen * sin(angle + PI / 6)).toFloat())
                    }
                    oc.drawPath(pArrow, paint)
                }
                BrushToolType.RECTANGLE -> {
                    val a = stroke.points.first(); val b = stroke.points.last()
                    val rect = RectF(min(a.x, b.x) * w, min(a.y, b.y) * h, max(a.x, b.x) * w, max(a.y, b.y) * h)
                    oc.drawRect(rect, paint)
                }
                BrushToolType.CIRCLE -> {
                    val a = stroke.points.first(); val b = stroke.points.last()
                    val rect = RectF(min(a.x, b.x) * w, min(a.y, b.y) * h, max(a.x, b.x) * w, max(a.y, b.y) * h)
                    oc.drawOval(rect, paint)
                }
                BrushToolType.POLYGON -> {
                    val a = stroke.points.first(); val b = stroke.points.last()
                    val cx = a.x * w; val cy = a.y * h
                    val r = hypot((b.x - a.x) * w, (b.y - a.y) * h).coerceAtLeast(12f)
                    val sides = stroke.polygonSides.coerceIn(3, 12)
                    val poly = Path()
                    for (k in 0 until sides) {
                        val ang = -PI / 2 + k * 2 * PI / sides
                        val px = (cx + r * cos(ang)).toFloat()
                        val py = (cy + r * sin(ang)).toFloat()
                        if (k == 0) poly.moveTo(px, py) else poly.lineTo(px, py)
                    }
                    poly.close()
                    oc.drawPath(poly, paint)
                }
                else -> drawFreehandPath(oc, stroke.points, w, h, paint)
            }
        }

        val compositePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = (layer.opacity * 255f).toInt().coerceIn(0, 255)
        }
        applyBlendMode(compositePaint, layer.blendMode)
        canvas.drawBitmap(offscreen, 0f, 0f, compositePaint)
        offscreen.recycle()
    }

    private fun drawFreehandPath(canvas: Canvas, pts: List<StrokePoint>, w: Int, h: Int, paint: Paint) {
        if (pts.size == 1) {
            val prevStyle = paint.style
            paint.style = Paint.Style.FILL
            canvas.drawCircle(pts[0].x * w, pts[0].y * h, paint.strokeWidth / 2f, paint)
            paint.style = prevStyle
            return
        }
        val path = Path()
        pts.forEachIndexed { idx, pt ->
            val x = pt.x * w; val y = pt.y * h
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, paint)
    }

    private fun performFloodFill(bitmap: Bitmap, startX: Int, startY: Int, fillColor: Int, tolerance: Int) {
        val w = bitmap.width; val h = bitmap.height
        if (startX !in 0 until w || startY !in 0 until h) return
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val target = px[startY * w + startX]
        if (target == fillColor) return
        val tR = Color.red(target); val tG = Color.green(target); val tB = Color.blue(target)
        val visited = BooleanArray(w * h)
        val stack = IntArray(w * h)
        var top = 0
        val startIdx = startY * w + startX
        stack[top++] = startIdx
        visited[startIdx] = true

        while (top > 0) {
            val cur = stack[--top]
            px[cur] = fillColor
            val cx = cur % w; val cy = cur / w
            val neighbors = intArrayOf(
                if (cx > 0) cur - 1 else -1,
                if (cx < w - 1) cur + 1 else -1,
                if (cy > 0) cur - w else -1,
                if (cy < h - 1) cur + w else -1
            )
            for (n in neighbors) {
                if (n >= 0 && !visited[n]) {
                    val c = px[n]
                    val diff = abs(Color.red(c) - tR) + abs(Color.green(c) - tG) + abs(Color.blue(c) - tB)
                    if (diff <= tolerance * 3) {
                        visited[n] = true
                        stack[top++] = n
                    }
                }
            }
        }
        bitmap.setPixels(px, 0, w, 0, 0, w, h)
    }

    private fun renderTextLayer(context: Context, canvas: Canvas, layer: EditorLayer, w: Int, h: Int) {
        val style = layer.textStyle ?: return
        if (style.text.isBlank()) return
        val dim = min(w, h).toFloat()
        val fontSize = (style.fontSizeRatio * dim * layer.scale).coerceIn(14f, dim * 0.45f)
        val tf = resolveTypeface(context, style.fontKey, style.bold, style.italic)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = fontSize
            typeface = tf
            color = style.color
            alpha = (layer.opacity * 255f).toInt().coerceIn(0, 255)
            isUnderlineText = style.underline
            letterSpacing = style.letterSpacing
            textAlign = when (style.align) {
                0 -> Paint.Align.LEFT
                2 -> Paint.Align.RIGHT
                else -> Paint.Align.CENTER
            }
            if (style.shadowRadius > 0.5f) {
                setShadowLayer(style.shadowRadius, 0f, style.shadowRadius * 0.4f, Color.argb(180, 0, 0, 0))
            }
        }
        applyBlendMode(paint, layer.blendMode)

        val lines = style.text.split("\n")
        val lineHeight = fontSize * style.lineSpacing
        val maxLineW = lines.maxOfOrNull { paint.measureText(it) } ?: 0f
        val totalH = lineHeight * lines.size

        canvas.save()
        canvas.translate(layer.x * w, layer.y * h)
        canvas.rotate(layer.rotation)

        // Optional text background pill
        if (style.bgColor != Color.TRANSPARENT) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.bgColor
                alpha = ((Color.alpha(style.bgColor) * layer.opacity)).toInt().coerceIn(0, 255)
            }
            val padX = fontSize * 0.45f
            val padY = fontSize * 0.25f
            val rect = RectF(-maxLineW / 2f - padX, -totalH / 2f - padY, maxLineW / 2f + padX, totalH / 2f + padY)
            canvas.drawRoundRect(rect, fontSize * 0.28f, fontSize * 0.28f, bgPaint)
        }

        // Optional gradient fill
        if (style.gradientColor2 != null) {
            paint.shader = LinearGradient(
                -maxLineW / 2f, -totalH / 2f, maxLineW / 2f, totalH / 2f,
                style.color, style.gradientColor2, Shader.TileMode.CLAMP
            )
        }

        val outlinePaint = if (style.outlineWidth > 0.5f) {
            Paint(paint).apply {
                shader = null
                this.style = Paint.Style.STROKE
                strokeWidth = style.outlineWidth * (dim / 400f).coerceAtLeast(1f)
                color = style.outlineColor
                strokeJoin = Paint.Join.ROUND
            }
        } else null

        if (abs(style.curveAmount) > 0.05f && lines.size == 1) {
            // Curved arc text path
            val radius = (maxLineW / (abs(style.curveAmount) * 2.2f)).coerceIn(fontSize * 1.5f, dim * 3f)
            val arcPath = Path()
            if (style.curveAmount > 0f) {
                val rect = RectF(-radius, -fontSize * 0.4f, radius, radius * 2f - fontSize * 0.4f)
                arcPath.addArc(rect, 195f, 150f)
            } else {
                val rect = RectF(-radius, -radius * 2f + fontSize * 0.4f, radius, fontSize * 0.4f)
                arcPath.addArc(rect, 165f, -150f)
            }
            outlinePaint?.let { canvas.drawTextOnPath(lines[0], arcPath, 0f, 0f, it) }
            canvas.drawTextOnPath(lines[0], arcPath, 0f, 0f, paint)
        } else {
            val startY = -totalH / 2f + fontSize * 0.85f
            lines.forEachIndexed { idx, line ->
                val yOff = startY + idx * lineHeight
                outlinePaint?.let { canvas.drawText(line, 0f, yOff, it) }
                canvas.drawText(line, 0f, yOff, paint)
            }
        }
        canvas.restore()
    }

    private fun renderStickerLayer(canvas: Canvas, layer: EditorLayer, w: Int, h: Int) {
        val glyph = layer.stickerGlyph ?: return
        val dim = min(w, h).toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = (dim * 0.16f * layer.scale).coerceIn(24f, dim * 0.7f)
            textAlign = Paint.Align.CENTER
            alpha = (layer.opacity * 255f).toInt().coerceIn(0, 255)
        }
        applyBlendMode(paint, layer.blendMode)
        canvas.save()
        canvas.translate(layer.x * w, layer.y * h)
        canvas.rotate(layer.rotation)
        val fm = paint.fontMetrics
        canvas.drawText(glyph, 0f, -(fm.ascent + fm.descent) / 2f, paint)
        canvas.restore()
    }

    private fun renderFrameLayer(canvas: Canvas, layer: EditorLayer, w: Int, h: Int) {
        val frame = layer.frameStyle ?: return
        val dim = min(w, h).toFloat()
        val bw = (frame.borderWidthRatio * dim).coerceAtLeast(4f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = bw
            color = frame.borderColor
            alpha = (layer.opacity * 255f).toInt().coerceIn(0, 255)
        }
        val half = bw / 2f
        val rect = RectF(half, half, w - half, h - half)
        val cr = frame.cornerRadiusRatio * dim
        if (cr > 1f) {
            canvas.drawRoundRect(rect, cr, cr, paint)
        } else {
            canvas.drawRect(rect, paint)
        }
    }

    /**
     * Renders a non-destructive customizable Text or Image watermark onto [canvas]
     * with adjustable opacity, position (normalized X/Y), scale, rotation, and optional tiling.
     */
    fun renderWatermark(context: Context, canvas: Canvas, cfg: WatermarkConfig, w: Int, h: Int) {
        if (!cfg.isActive()) return
        val dim = min(w, h).toFloat().coerceAtLeast(1f)
        val alphaInt = (cfg.opacity.coerceIn(0.05f, 1f) * 255f).roundToInt().coerceIn(1, 255)
        val scale = cfg.scale.coerceIn(0.25f, 2f)

        when (cfg.mode) {
            WatermarkMode.NONE -> return
            WatermarkMode.TEXT -> {
                val label = cfg.text.trim()
                if (label.isEmpty()) return
                val fontSize = (dim * 0.055f * scale).coerceIn(12f, dim * 0.35f)
                val tf = resolveTypeface(context, cfg.fontKey, cfg.bold, italic = false)
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = fontSize
                    typeface = tf
                    color = cfg.textColor
                    alpha = alphaInt
                    textAlign = Paint.Align.CENTER
                    if (cfg.shadowEnabled) {
                        val shadowAlpha = (alphaInt * 0.7f).roundToInt().coerceIn(0, 220)
                        setShadowLayer(
                            (fontSize * 0.14f).coerceAtLeast(2f),
                            0f,
                            (fontSize * 0.06f).coerceAtLeast(1f),
                            Color.argb(shadowAlpha, 0, 0, 0)
                        )
                    }
                }
                val lines = label.split("\n")
                val lineHeight = fontSize * 1.22f
                val maxLineW = lines.maxOfOrNull { textPaint.measureText(it) } ?: fontSize
                val totalH = lineHeight * lines.size

                fun drawTextStamp(cx: Float, cy: Float, angle: Float) {
                    canvas.save()
                    canvas.translate(cx, cy)
                    canvas.rotate(angle)
                    if (cfg.badgeBackground) {
                        val padX = fontSize * 0.5f
                        val padY = fontSize * 0.28f
                        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.argb((alphaInt * 0.58f).roundToInt().coerceIn(1, 200), 11, 17, 32)
                        }
                        val rect = RectF(-maxLineW / 2f - padX, -totalH / 2f - padY, maxLineW / 2f + padX, totalH / 2f + padY)
                        canvas.drawRoundRect(rect, fontSize * 0.32f, fontSize * 0.32f, bgPaint)
                    }
                    val startY = -totalH / 2f + fontSize * 0.85f
                    lines.forEachIndexed { idx, line ->
                        canvas.drawText(line, 0f, startY + idx * lineHeight, textPaint)
                    }
                    canvas.restore()
                }

                if (cfg.tiled) {
                    val stepX = (maxLineW + fontSize * 2.2f).coerceAtLeast(dim * 0.32f)
                    val stepY = (totalH + fontSize * 2.4f).coerceAtLeast(dim * 0.24f)
                    val tileAngle = if (abs(cfg.rotation) < 1f) -25f else cfg.rotation
                    var row = 0
                    var y = stepY * 0.35f
                    while (y < h + stepY) {
                        val xOffset = if (row % 2 == 1) stepX * 0.5f else 0f
                        var x = -stepX * 0.2f + xOffset
                        while (x < w + stepX) {
                            drawTextStamp(x, y, tileAngle)
                            x += stepX
                        }
                        y += stepY
                        row++
                    }
                } else {
                    drawTextStamp(cfg.posX.coerceIn(0.05f, 0.95f) * w, cfg.posY.coerceIn(0.05f, 0.95f) * h, cfg.rotation)
                }
            }
            WatermarkMode.IMAGE -> {
                val path = cfg.imagePath ?: return
                val wmBmp = runCatching {
                    if (path == WatermarkConfig.BUNDLED_ICON_KEY) {
                        BitmapFactory.decodeResource(context.resources, R.drawable.ic_rongtuli_icon_fg)
                    } else {
                        BitmapFactory.decodeFile(path)
                    }
                }.getOrNull() ?: return

                val targetW = (dim * 0.28f * scale).coerceIn(20f, dim * 0.85f)
                val aspect = wmBmp.height.toFloat() / max(1, wmBmp.width).toFloat()
                val targetH = (targetW * aspect).coerceIn(20f, dim * 0.85f)
                val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = alphaInt
                }

                fun drawImageStamp(cx: Float, cy: Float, angle: Float) {
                    canvas.save()
                    canvas.translate(cx, cy)
                    canvas.rotate(angle)
                    val dst = RectF(-targetW / 2f, -targetH / 2f, targetW / 2f, targetH / 2f)
                    canvas.drawBitmap(wmBmp, null, dst, imgPaint)
                    canvas.restore()
                }

                if (cfg.tiled) {
                    val stepX = (targetW * 1.9f).coerceAtLeast(dim * 0.32f)
                    val stepY = (targetH * 1.9f).coerceAtLeast(dim * 0.28f)
                    val tileAngle = if (abs(cfg.rotation) < 1f) -22f else cfg.rotation
                    var row = 0
                    var y = stepY * 0.35f
                    while (y < h + stepY) {
                        val xOffset = if (row % 2 == 1) stepX * 0.5f else 0f
                        var x = -stepX * 0.1f + xOffset
                        while (x < w + stepX) {
                            drawImageStamp(x, y, tileAngle)
                            x += stepX
                        }
                        y += stepY
                        row++
                    }
                } else {
                    drawImageStamp(cfg.posX.coerceIn(0.05f, 0.95f) * w, cfg.posY.coerceIn(0.05f, 0.95f) * h, cfg.rotation)
                }
                wmBmp.recycle()
            }
        }
    }

    private fun resolveTypeface(context: Context, key: String, bold: Boolean, italic: Boolean): Typeface {
        val base = when (key) {
            "space_grotesk" -> runCatching { ResourcesCompat.getFont(context, R.font.space_grotesk) }.getOrNull()
            "plus_jakarta" -> runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull()
            "jetbrains_mono" -> runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }.getOrNull()
            "playfair" -> runCatching { ResourcesCompat.getFont(context, R.font.playfair_display) }.getOrNull()
            "pacifico" -> runCatching { ResourcesCompat.getFont(context, R.font.pacifico) }.getOrNull()
            "serif" -> Typeface.SERIF
            "monospace" -> Typeface.MONOSPACE
            else -> runCatching {
                if (key.startsWith("/")) Typeface.createFromFile(key) else Typeface.SANS_SERIF
            }.getOrNull()
        } ?: Typeface.SANS_SERIF

        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return Typeface.create(base, style)
    }

    private fun applyBlendMode(paint: Paint, mode: BlendModeType) {
        if (mode == BlendModeType.NORMAL) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            paint.blendMode = when (mode) {
                BlendModeType.NORMAL -> android.graphics.BlendMode.SRC_OVER
                BlendModeType.MULTIPLY -> android.graphics.BlendMode.MULTIPLY
                BlendModeType.SCREEN -> android.graphics.BlendMode.SCREEN
                BlendModeType.OVERLAY -> android.graphics.BlendMode.OVERLAY
                BlendModeType.DARKEN -> android.graphics.BlendMode.DARKEN
                BlendModeType.LIGHTEN -> android.graphics.BlendMode.LIGHTEN
                BlendModeType.SOFT_LIGHT -> android.graphics.BlendMode.SOFT_LIGHT
                BlendModeType.HARD_LIGHT -> android.graphics.BlendMode.HARD_LIGHT
                BlendModeType.DIFFERENCE -> android.graphics.BlendMode.DIFFERENCE
            }
        } else {
            val pd = when (mode) {
                BlendModeType.MULTIPLY -> PorterDuff.Mode.MULTIPLY
                BlendModeType.SCREEN -> PorterDuff.Mode.SCREEN
                BlendModeType.OVERLAY -> PorterDuff.Mode.OVERLAY
                BlendModeType.DARKEN -> PorterDuff.Mode.DARKEN
                BlendModeType.LIGHTEN -> PorterDuff.Mode.LIGHTEN
                else -> PorterDuff.Mode.SRC_OVER
            }
            paint.xfermode = PorterDuffXfermode(pd)
        }
    }

    fun scaleDownIfNeeded(source: Bitmap, maxDim: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxDim || maxDim <= 0) return source
        val scale = maxDim.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            source,
            max(1, (source.width * scale).roundToInt()),
            max(1, (source.height * scale).roundToInt()),
            true
        )
    }
}
