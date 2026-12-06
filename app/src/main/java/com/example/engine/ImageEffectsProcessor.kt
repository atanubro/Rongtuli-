package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object ImageEffectsProcessor {

    /**
     * Fast separable horizontal + vertical box blur (approximates Gaussian cleanly in O(N) time).
     */
    fun fastBoxBlur(source: Bitmap, radius: Int, passes: Int = 2): Bitmap {
        val r = radius.coerceIn(1, 40)
        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        val tmp = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val div = r * 2 + 1

        repeat(passes.coerceIn(1, 3)) {
            // Horizontal pass
            for (y in 0 until h) {
                val row = y * w
                var aSum = 0; var rSum = 0; var gSum = 0; var bSum = 0
                for (dx in -r..r) {
                    val c = src[row + dx.coerceIn(0, w - 1)]
                    aSum += (c ushr 24) and 0xFF
                    rSum += (c ushr 16) and 0xFF
                    gSum += (c ushr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (x in 0 until w) {
                    tmp[row + x] = ((aSum / div) shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                    val oldC = src[row + (x - r).coerceIn(0, w - 1)]
                    val newC = src[row + (x + r + 1).coerceIn(0, w - 1)]
                    aSum += ((newC ushr 24) and 0xFF) - ((oldC ushr 24) and 0xFF)
                    rSum += ((newC ushr 16) and 0xFF) - ((oldC ushr 16) and 0xFF)
                    gSum += ((newC ushr 8) and 0xFF) - ((oldC ushr 8) and 0xFF)
                    bSum += (newC and 0xFF) - (oldC and 0xFF)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                var aSum = 0; var rSum = 0; var gSum = 0; var bSum = 0
                for (dy in -r..r) {
                    val c = tmp[dy.coerceIn(0, h - 1) * w + x]
                    aSum += (c ushr 24) and 0xFF
                    rSum += (c ushr 16) and 0xFF
                    gSum += (c ushr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (y in 0 until h) {
                    src[y * w + x] = ((aSum / div) shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                    val oldC = tmp[(y - r).coerceIn(0, h - 1) * w + x]
                    val newC = tmp[(y + r + 1).coerceIn(0, h - 1) * w + x]
                    aSum += ((newC ushr 24) and 0xFF) - ((oldC ushr 24) and 0xFF)
                    rSum += ((newC ushr 16) and 0xFF) - ((oldC ushr 16) and 0xFF)
                    gSum += ((newC ushr 8) and 0xFF) - ((oldC ushr 8) and 0xFF)
                    bSum += (newC and 0xFF) - (oldC and 0xFF)
                }
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(src, 0, w, 0, 0, w, h)
        }
    }

    fun featherAlphaMask(mask: Bitmap, radius: Int): Bitmap {
        if (radius <= 0) return mask.copy(Bitmap.Config.ARGB_8888, false)
        return fastBoxBlur(mask, radius.coerceIn(1, 14), 1)
    }

    fun applyUnsharpMask(source: Bitmap, amount: Float): Bitmap {
        val w = source.width; val h = source.height
        val blurred = fastBoxBlur(source, 2, 1)
        val orig = IntArray(w * h)
        val blur = IntArray(w * h)
        source.getPixels(orig, 0, w, 0, 0, w, h)
        blurred.getPixels(blur, 0, w, 0, 0, w, h)
        blurred.recycle()

        for (i in orig.indices) {
            val oc = orig[i]; val bc = blur[i]
            val a = (oc ushr 24) and 0xFF
            val r = (((oc ushr 16) and 0xFF) + (((oc ushr 16) and 0xFF) - ((bc ushr 16) and 0xFF)) * amount).roundToInt().coerceIn(0, 255)
            val g = (((oc ushr 8) and 0xFF) + (((oc ushr 8) and 0xFF) - ((bc ushr 8) and 0xFF)) * amount).roundToInt().coerceIn(0, 255)
            val b = ((oc and 0xFF) + ((oc and 0xFF) - (bc and 0xFF)) * amount).roundToInt().coerceIn(0, 255)
            orig[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(orig, 0, w, 0, 0, w, h) }
    }

    fun applySmartEnhance(source: Bitmap, mode: SmartEnhanceMode): Bitmap = when (mode) {
        SmartEnhanceMode.NONE, SmartEnhanceMode.AUTO_ENHANCE -> source
        SmartEnhanceMode.DENOISE -> {
            val w = source.width; val h = source.height
            val smooth = fastBoxBlur(source, 2, 1)
            val orig = IntArray(w * h); val sm = IntArray(w * h)
            source.getPixels(orig, 0, w, 0, 0, w, h)
            smooth.getPixels(sm, 0, w, 0, 0, w, h)
            smooth.recycle()
            for (i in orig.indices) {
                val oc = orig[i]; val sc = sm[i]
                val dr = abs(((oc ushr 16) and 0xFF) - ((sc ushr 16) and 0xFF))
                val dg = abs(((oc ushr 8) and 0xFF) - ((sc ushr 8) and 0xFF))
                val db = abs((oc and 0xFF) - (sc and 0xFF))
                val diff = (dr + dg + db) / 3f
                // Edge-preserving bilateral-like blend
                val wSmooth = (1f - (diff / 34f)).coerceIn(0f, 0.72f)
                val a = (oc ushr 24) and 0xFF
                val r = (((oc ushr 16) and 0xFF) * (1f - wSmooth) + ((sc ushr 16) and 0xFF) * wSmooth).roundToInt()
                val g = (((oc ushr 8) and 0xFF) * (1f - wSmooth) + ((sc ushr 8) and 0xFF) * wSmooth).roundToInt()
                val b = ((oc and 0xFF) * (1f - wSmooth) + (sc and 0xFF) * wSmooth).roundToInt()
                orig[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(orig, 0, w, 0, 0, w, h) }
        }
        SmartEnhanceMode.UPSCALE_2X -> {
            val targetW = (source.width * 2).coerceAtMost(2400)
            val targetH = (source.height * 2).coerceAtMost(2400)
            val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
            val sharp = applyUnsharpMask(scaled, 0.55f)
            scaled.recycle()
            sharp
        }
        SmartEnhanceMode.RESTORE_OLD -> {
            val den = applySmartEnhance(source, SmartEnhanceMode.DENOISE)
            val adj = ImageAdjustments(contrast = 22f, clarity = 20f, dehaze = 18f, shadows = 12f, highlights = -10f, sharpness = 26f)
            val out = ImageProcessor.applyAdjustmentsAndFilter(den, adj, FilterPreset.NATURAL, 0.5f)
            den.recycle()
            out
        }
        SmartEnhanceMode.COLORIZE_BW -> {
            val w = source.width; val h = source.height
            val px = IntArray(w * h)
            source.getPixels(px, 0, w, 0, 0, w, h)
            for (y in 0 until h) {
                val yFrac = y.toFloat() / max(1, h)
                val row = y * w
                for (x in 0 until w) {
                    val c = px[row + x]
                    val a = (c ushr 24) and 0xFF
                    val lum = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f
                    // Warm natural skin/midtones + sky-cool upper highlights + earthy shadows
                    val skyHint = ((1f - yFrac) * lum * 28f).coerceAtLeast(0f)
                    val warmMid = (4f * lum * (1f - lum)) * 32f
                    val r = (lum * 255f + warmMid * 0.9f - skyHint * 0.35f).roundToInt().coerceIn(0, 255)
                    val g = (lum * 255f + warmMid * 0.35f + skyHint * 0.15f).roundToInt().coerceIn(0, 255)
                    val b = (lum * 255f - warmMid * 0.45f + skyHint * 0.9f).roundToInt().coerceIn(0, 255)
                    px[row + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(px, 0, w, 0, 0, w, h) }
        }
    }

    /**
     * Multi-pass harmonic diffusion inpainting for offline Object & Blemish Removal.
     */
    fun applyObjectRemovalInpaint(source: Bitmap, strokes: List<DrawingStroke>): Bitmap {
        if (strokes.isEmpty()) return source
        val w = source.width; val h = source.height
        val maskBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val mc = Canvas(maskBmp)
        val dim = min(w, h).toFloat()
        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            val sw = (stroke.widthRatio * dim).coerceAtLeast(8f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = sw
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            if (stroke.points.size == 1) {
                paint.style = Paint.Style.FILL
                mc.drawCircle(stroke.points[0].x * w, stroke.points[0].y * h, sw / 2f, paint)
            } else {
                val p = Path()
                stroke.points.forEachIndexed { idx, pt ->
                    if (idx == 0) p.moveTo(pt.x * w, pt.y * h) else p.lineTo(pt.x * w, pt.y * h)
                }
                mc.drawPath(p, paint)
            }
        }

        val px = IntArray(w * h)
        val maskPx = IntArray(w * h)
        source.getPixels(px, 0, w, 0, 0, w, h)
        maskBmp.getPixels(maskPx, 0, w, 0, 0, w, h)
        maskBmp.recycle()

        val maskedIndices = ArrayList<Int>()
        val isMasked = BooleanArray(w * h)
        for (i in maskPx.indices) {
            if (Color.alpha(maskPx[i]) > 64) {
                isMasked[i] = true
                maskedIndices.add(i)
            }
        }
        if (maskedIndices.isEmpty()) return source

        val rArr = FloatArray(w * h) { Color.red(px[it]).toFloat() }
        val gArr = FloatArray(w * h) { Color.green(px[it]).toFloat() }
        val bArr = FloatArray(w * h) { Color.blue(px[it]).toFloat() }

        // Harmonic relaxation passes diffusing known surrounding boundary colors cleanly inward
        repeat(28) {
            for (idx in maskedIndices) {
                val x = idx % w
                val y = idx / w
                var sr = 0f; var sg = 0f; var sb = 0f; var wt = 0f
                val neighbors = intArrayOf(
                    if (x > 0) idx - 1 else -1,
                    if (x < w - 1) idx + 1 else -1,
                    if (y > 0) idx - w else -1,
                    if (y < h - 1) idx + w else -1
                )
                for (n in neighbors) {
                    if (n >= 0) {
                        val weight = if (!isMasked[n]) 2.0f else 1.0f
                        sr += rArr[n] * weight
                        sg += gArr[n] * weight
                        sb += bArr[n] * weight
                        wt += weight
                    }
                }
                if (wt > 0f) {
                    rArr[idx] = sr / wt
                    gArr[idx] = sg / wt
                    bArr[idx] = sb / wt
                }
            }
        }

        for (idx in maskedIndices) {
            val a = (px[idx] ushr 24) and 0xFF
            px[idx] = (a shl 24) or
                (rArr[idx].roundToInt().coerceIn(0, 255) shl 16) or
                (gArr[idx].roundToInt().coerceIn(0, 255) shl 8) or
                bArr[idx].roundToInt().coerceIn(0, 255)
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(px, 0, w, 0, 0, w, h) }
    }

    /**
     * Analyzes the ML Kit detected face region (skin texture variance, face luminance vs
     * background luminance, and landmark presence) to compute automatic skin smoothing
     * and studio portrait lighting settings.
     */
    fun computeAutoPortraitRetouch(
        source: Bitmap,
        faceData: DetectedFaceData?
    ): PortraitAutoAnalysis {
        val maxDim = 256
        val scale = min(1f, maxDim.toFloat() / max(source.width, source.height).toFloat())
        val w = max(16, (source.width * scale).roundToInt())
        val h = max(16, (source.height * scale).roundToInt())
        val small = if (scale < 1f) Bitmap.createScaledBitmap(source, w, h, true) else source
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        val blurred = fastBoxBlur(small, 3, 1)
        val blurPx = IntArray(w * h)
        blurred.getPixels(blurPx, 0, w, 0, 0, w, h)
        blurred.recycle()
        if (small !== source) small.recycle()

        val fLeft = ((faceData?.boundsNorm?.left ?: 0.25f) * w).roundToInt().coerceIn(0, w - 1)
        val fTop = ((faceData?.boundsNorm?.top ?: 0.15f) * h).roundToInt().coerceIn(0, h - 1)
        val fRight = ((faceData?.boundsNorm?.right ?: 0.75f) * w).roundToInt().coerceIn(fLeft + 1, w)
        val fBottom = ((faceData?.boundsNorm?.bottom ?: 0.68f) * h).roundToInt().coerceIn(fTop + 1, h)

        var faceLumSum = 0.0
        var faceCount = 0
        var bgLumSum = 0.0
        var bgCount = 0
        var skinVarSum = 0.0
        var skinCount = 0

        for (y in 0 until h) {
            val row = y * w
            val inY = y in fTop until fBottom
            for (x in 0 until w) {
                val i = row + x
                val c = px[i]
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                val lum = (r * 77 + g * 150 + b * 29) shr 8

                if (inY && x in fLeft until fRight) {
                    faceLumSum += lum
                    faceCount++
                    val isSkin = r > 70 && g > 38 && b > 18 && r > g && r > b && abs(r - g) > 10
                    if (isSkin) {
                        val bc = blurPx[i]
                        val diff = (abs(r - ((bc ushr 16) and 0xFF)) +
                            abs(g - ((bc ushr 8) and 0xFF)) +
                            abs(b - (bc and 0xFF))) / 3.0
                        skinVarSum += diff
                        skinCount++
                    }
                } else {
                    bgLumSum += lum
                    bgCount++
                }
            }
        }

        val faceLum = (faceLumSum / max(1, faceCount)).toFloat()
        val bgLum = (bgLumSum / max(1, bgCount)).toFloat()
        val skinVar = (skinVarSum / max(1, skinCount)).toFloat()

        // Higher local texture variance -> slightly stronger skin smoothing (natural ceiling 0.72)
        val autoSkinSmooth = (0.34f + (skinVar / 26f) * 0.36f).coerceIn(0.32f, 0.72f)
        val autoBlemish = (autoSkinSmooth * 0.62f).coerceIn(0.18f, 0.48f)

        // Underexposed or backlit face -> boost face brightness & studio key lighting
        val backlitGap = (bgLum - faceLum).coerceAtLeast(0f)
        val autoFaceBright = (((142f - faceLum) / 140f) * 0.55f + (backlitGap / 180f) * 0.28f)
            .coerceIn(0.06f, 0.62f)
        val autoLighting = (0.30f + (backlitGap / 150f) * 0.35f + ((135f - faceLum).coerceAtLeast(0f) / 160f) * 0.22f)
            .coerceIn(0.26f, 0.72f)

        val hasEyeLandmarks = faceData?.leftEyeNorm != null || faceData?.rightEyeNorm != null
        val autoConfig = PortraitBeautyConfig(
            skinSmoothing = autoSkinSmooth,
            blemishRemoval = autoBlemish,
            faceBrightness = autoFaceBright,
            darkCircleReduction = if (hasEyeLandmarks) 0.26f else 0.14f,
            eyeEnhancement = if (hasEyeLandmarks) 0.28f else 0.12f,
            portraitLighting = autoLighting
        )

        return PortraitAutoAnalysis(
            config = autoConfig,
            faceDetected = faceData != null,
            faceLuminance = faceLum,
            backgroundLuminance = bgLum,
            skinTextureVariance = skinVar
        )
    }

    /**
     * Portrait Beauty Retouch pipeline (skin smooth, blemish soften, face brightness, dark circles,
     * teeth whitening, eye enhance, red-eye fix, skin tone, studio lighting, portrait bokeh blur).
     */
    fun applyPortraitBeauty(
        source: Bitmap,
        cfg: PortraitBeautyConfig,
        faceData: DetectedFaceData?,
        subjectMask: Bitmap?
    ): Bitmap {
        if (cfg.isDefault()) return source
        val w = source.width; val h = source.height
        val px = IntArray(w * h)
        source.getPixels(px, 0, w, 0, 0, w, h)

        val smoothAmt = max(cfg.skinSmoothing, cfg.blemishRemoval * 0.85f)
        val smoothPx = if (smoothAmt > 0.02f) {
            val b = fastBoxBlur(source, (3 + smoothAmt * 6).roundToInt(), 1)
            IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h); b.recycle() }
        } else null

        val blurBgPx = if (cfg.portraitBlur > 0.02f) {
            val b = fastBoxBlur(source, (4 + cfg.portraitBlur * 18).roundToInt(), 2)
            IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h); b.recycle() }
        } else null

        val maskPx = if (blurBgPx != null && subjectMask != null) {
            val m = if (subjectMask.width != w || subjectMask.height != h) {
                Bitmap.createScaledBitmap(subjectMask, w, h, true)
            } else subjectMask
            IntArray(w * h).also { m.getPixels(it, 0, w, 0, 0, w, h); if (m !== subjectMask) m.recycle() }
        } else null

        val fLeft = ((faceData?.boundsNorm?.left ?: 0.25f) * w)
        val fTop = ((faceData?.boundsNorm?.top ?: 0.15f) * h)
        val fRight = ((faceData?.boundsNorm?.right ?: 0.75f) * w)
        val fBottom = ((faceData?.boundsNorm?.bottom ?: 0.68f) * h)
        val fCx = (fLeft + fRight) * 0.5f
        val fCy = (fTop + fBottom) * 0.5f
        val fRx = max(16f, (fRight - fLeft) * 0.58f)
        val fRy = max(16f, (fBottom - fTop) * 0.58f)

        val eyeL = faceData?.leftEyeNorm?.let { it.x * w to it.y * h }
        val eyeR = faceData?.rightEyeNorm?.let { it.x * w to it.y * h }
        val mouth = faceData?.mouthNorm?.let { it.x * w to it.y * h }
        val eyeRad = fRx * 0.24f

        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val i = row + x
                val c = px[i]
                val a = (c ushr 24) and 0xFF
                var r = ((c ushr 16) and 0xFF).toFloat()
                var g = ((c ushr 8) and 0xFF).toFloat()
                var b = (c and 0xFF).toFloat()

                // Face elliptical weight
                val dx = (x - fCx) / fRx
                val dy = (y - fCy) / fRy
                val faceDist = dx * dx + dy * dy
                val faceWeight = (1f - faceDist).coerceIn(0f, 1f)

                // Protect ML Kit eye & mouth regions so skin smoothing keeps features crisp
                val nearLeftEye = eyeL != null && hypot(x - eyeL.first, y - eyeL.second) < eyeRad * 0.95f
                val nearRightEye = eyeR != null && hypot(x - eyeR.first, y - eyeR.second) < eyeRad * 0.95f
                val nearMouth = mouth != null && hypot(x - mouth.first, y - mouth.second) < fRx * 0.28f
                val protectFeature = nearLeftEye || nearRightEye || nearMouth

                // Skin color detector (YCbCr heuristic)
                val isSkin = r > 75f && g > 40f && b > 20f && r > g && r > b && abs(r - g) > 12f

                // 1. Skin smoothing & blemish softening (feature-preserving bilateral-like blend)
                if (smoothPx != null && faceWeight > 0.05f && isSkin && !protectFeature) {
                    val sc = smoothPx[i]
                    val sr = ((sc ushr 16) and 0xFF).toFloat()
                    val sg = ((sc ushr 8) and 0xFF).toFloat()
                    val sb = (sc and 0xFF).toFloat()
                    val edgeDiff = (abs(r - sr) + abs(g - sg) + abs(b - sb)) / 3f
                    val preserve = (1f - edgeDiff / 40f).coerceIn(0f, 1f)
                    val blend = smoothAmt * 0.80f * faceWeight * preserve
                    r = r * (1f - blend) + sr * blend
                    g = g * (1f - blend) + sg * blend
                    b = b * (1f - blend) + sb * blend
                }

                // 2. Face brightness, skin tone warmth, and studio portrait lighting
                if (faceWeight > 0.05f) {
                    val lift = (cfg.faceBrightness * 32f + cfg.portraitLighting * 26f) * faceWeight
                    r += lift + cfg.skinToneShift * 18f * faceWeight
                    g += lift + cfg.skinToneShift * 6f * faceWeight
                    b += lift - cfg.skinToneShift * 14f * faceWeight
                } else if (cfg.portraitLighting > 0.02f) {
                    val dimFactor = 1f - cfg.portraitLighting * 0.26f * min(1f, (faceDist - 1f) * 0.5f)
                    r *= dimFactor; g *= dimFactor; b *= dimFactor
                }

                // 3. Eye enhancement, red-eye fix, dark circle lift
                if (eyeL != null || eyeR != null) {
                    val dL = eyeL?.let { hypot(x - it.first, y - it.second) } ?: 9999f
                    val dR = eyeR?.let { hypot(x - it.first, y - it.second) } ?: 9999f
                    val dEye = min(dL, dR)
                    if (dEye < eyeRad) {
                        val ew = 1f - dEye / eyeRad
                        if (cfg.eyeEnhancement > 0.02f) {
                            val boost = 1f + cfg.eyeEnhancement * 0.25f * ew
                            r = (r - 128f) * boost + 128f + cfg.eyeEnhancement * 14f * ew
                            g = (g - 128f) * boost + 128f + cfg.eyeEnhancement * 14f * ew
                            b = (b - 128f) * boost + 128f + cfg.eyeEnhancement * 16f * ew
                        }
                        if (cfg.redEyeCorrection > 0.02f && r > (g + b) * 0.75f && r > 90f) {
                            val avgGb = (g + b) * 0.5f
                            r = r * (1f - cfg.redEyeCorrection * 0.85f) + avgGb * (cfg.redEyeCorrection * 0.85f)
                        }
                    }
                    // Under-eye dark circles region
                    if (cfg.darkCircleReduction > 0.02f) {
                        val uL = eyeL?.let { hypot(x - it.first, y - (it.second + eyeRad * 0.7f)) } ?: 9999f
                        val uR = eyeR?.let { hypot(x - it.first, y - (it.second + eyeRad * 0.7f)) } ?: 9999f
                        val dU = min(uL, uR)
                        if (dU < eyeRad * 0.9f) {
                            val uw = (1f - dU / (eyeRad * 0.9f)) * cfg.darkCircleReduction * 28f
                            r += uw; g += uw; b += uw * 0.9f
                        }
                    }
                }

                // 4. Teeth whitening near mouth
                if (cfg.teethWhitening > 0.02f && mouth != null) {
                    val dM = hypot(x - mouth.first, y - mouth.second)
                    if (dM < fRx * 0.35f) {
                        val lum = (r + g + b) / 3f
                        if (lum > 110f && r >= b) {
                            val tw = (1f - dM / (fRx * 0.35f)) * cfg.teethWhitening
                            val target = min(255f, lum + tw * 32f)
                            r = r * (1f - tw * 0.5f) + target * (tw * 0.5f)
                            g = g * (1f - tw * 0.5f) + target * (tw * 0.5f)
                            b = b * (1f - tw * 0.65f) + target * (tw * 0.65f)
                        }
                    }
                }

                // 5. Portrait depth blur outside subject mask (or outside face zone)
                if (blurBgPx != null) {
                    val fgAlpha = if (maskPx != null) {
                        Color.alpha(maskPx[i]) / 255f
                    } else {
                        (1f - ((faceDist - 0.8f) / 1.4f)).coerceIn(0f, 1f)
                    }
                    if (fgAlpha < 0.98f) {
                        val bc = blurBgPx[i]
                        r = r * fgAlpha + Color.red(bc) * (1f - fgAlpha)
                        g = g * fgAlpha + Color.green(bc) * (1f - fgAlpha)
                        b = b * fgAlpha + Color.blue(bc) * (1f - fgAlpha)
                    }
                }

                px[i] = (a shl 24) or
                    (r.roundToInt().coerceIn(0, 255) shl 16) or
                    (g.roundToInt().coerceIn(0, 255) shl 8) or
                    b.roundToInt().coerceIn(0, 255)
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(px, 0, w, 0, 0, w, h) }
    }

    /**
     * All 23 professional Special Effects with real intensity control.
     */
    fun applySpecialEffect(
        source: Bitmap,
        effect: SpecialEffectType,
        intensity: Float,
        subjectMask: Bitmap? = null,
        selectiveHueTarget: Float = 0f
    ): Bitmap {
        val t = intensity.coerceIn(0f, 1f)
        if (effect == SpecialEffectType.NONE || t <= 0.01f) return source
        val w = source.width; val h = source.height

        return when (effect) {
            SpecialEffectType.NONE -> source
            SpecialEffectType.GAUSSIAN_BLUR -> fastBoxBlur(source, (2 + t * 22).roundToInt(), 2)
            SpecialEffectType.BACKGROUND_BLUR, SpecialEffectType.BOKEH -> {
                val blurred = fastBoxBlur(source, (4 + t * 22).roundToInt(), 2)
                val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val pxS = IntArray(w * h); val pxB = IntArray(w * h)
                source.getPixels(pxS, 0, w, 0, 0, w, h)
                blurred.getPixels(pxB, 0, w, 0, 0, w, h)
                blurred.recycle()
                val maskPx = subjectMask?.let { m ->
                    val scaled = if (m.width != w || m.height != h) Bitmap.createScaledBitmap(m, w, h, true) else m
                    IntArray(w * h).also { scaled.getPixels(it, 0, w, 0, 0, w, h); if (scaled !== m) scaled.recycle() }
                }
                val cx = w * 0.5f; val cy = h * 0.5f; val maxR = hypot(cx, cy).coerceAtLeast(1f)
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val fg = if (maskPx != null) Color.alpha(maskPx[i]) / 255f
                        else (1f - (hypot(x - cx, y - cy) / maxR) * 1.35f).coerceIn(0f, 1f)
                        val sc = pxS[i]; val bc = pxB[i]
                        val a = (sc ushr 24) and 0xFF
                        var r = (Color.red(sc) * fg + Color.red(bc) * (1f - fg))
                        var g = (Color.green(sc) * fg + Color.green(bc) * (1f - fg))
                        var b = (Color.blue(sc) * fg + Color.blue(bc) * (1f - fg))
                        if (effect == SpecialEffectType.BOKEH && fg < 0.4f && (r + g + b) > 540f) {
                            r = min(255f, r * 1.18f); g = min(255f, g * 1.15f); b = min(255f, b * 1.12f)
                        }
                        pxS[i] = (a shl 24) or (r.roundToInt().coerceIn(0, 255) shl 16) or
                            (g.roundToInt().coerceIn(0, 255) shl 8) or b.roundToInt().coerceIn(0, 255)
                    }
                }
                out.setPixels(pxS, 0, w, 0, 0, w, h)
                out
            }
            SpecialEffectType.TILT_SHIFT -> {
                val blurred = fastBoxBlur(source, (4 + t * 18).roundToInt(), 2)
                val pxS = IntArray(w * h); val pxB = IntArray(w * h)
                source.getPixels(pxS, 0, w, 0, 0, w, h)
                blurred.getPixels(pxB, 0, w, 0, 0, w, h)
                blurred.recycle()
                for (y in 0 until h) {
                    val dist = abs(y.toFloat() / h - 0.5f)
                    val blurW = ((dist - 0.14f) / 0.28f).coerceIn(0f, 1f)
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val sc = pxS[i]; val bc = pxB[i]
                        val a = (sc ushr 24) and 0xFF
                        val r = (Color.red(sc) * (1f - blurW) + Color.red(bc) * blurW).roundToInt()
                        val g = (Color.green(sc) * (1f - blurW) + Color.green(bc) * blurW).roundToInt()
                        val b = (Color.blue(sc) * (1f - blurW) + Color.blue(bc) * blurW).roundToInt()
                        pxS[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                    }
                }
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(pxS, 0, w, 0, 0, w, h) }
            }
            SpecialEffectType.MOTION_BLUR -> {
                val len = (4 + t * 20).roundToInt()
                val src = IntArray(w * h); val out = IntArray(w * h)
                source.getPixels(src, 0, w, 0, 0, w, h)
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        var sr = 0; var sg = 0; var sb = 0; var cnt = 0
                        for (dx in -len..len step 2) {
                            val c = src[row + (x + dx).coerceIn(0, w - 1)]
                            sr += (c ushr 16) and 0xFF; sg += (c ushr 8) and 0xFF; sb += c and 0xFF; cnt++
                        }
                        val a = (src[row + x] ushr 24) and 0xFF
                        out[row + x] = (a shl 24) or ((sr / cnt) shl 16) or ((sg / cnt) shl 8) or (sb / cnt)
                    }
                }
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(out, 0, w, 0, 0, w, h) }
            }
            SpecialEffectType.RADIAL_BLUR -> {
                val src = IntArray(w * h); val out = IntArray(w * h)
                source.getPixels(src, 0, w, 0, 0, w, h)
                val cx = w * 0.5f; val cy = h * 0.5f
                val samples = 7
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        var sr = 0; var sg = 0; var sb = 0
                        val dx = x - cx; val dy = y - cy
                        for (k in 0 until samples) {
                            val scale = 1f - (k.toFloat() / samples) * t * 0.14f
                            val sx = (cx + dx * scale).roundToInt().coerceIn(0, w - 1)
                            val sy = (cy + dy * scale).roundToInt().coerceIn(0, h - 1)
                            val c = src[sy * w + sx]
                            sr += (c ushr 16) and 0xFF; sg += (c ushr 8) and 0xFF; sb += c and 0xFF
                        }
                        val a = (src[row + x] ushr 24) and 0xFF
                        out[row + x] = (a shl 24) or ((sr / samples) shl 16) or ((sg / samples) shl 8) or (sb / samples)
                    }
                }
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(out, 0, w, 0, 0, w, h) }
            }
            SpecialEffectType.GLOW, SpecialEffectType.BLOOM -> {
                val blur = fastBoxBlur(source, (6 + t * 14).roundToInt(), 2)
                val pxS = IntArray(w * h); val pxB = IntArray(w * h)
                source.getPixels(pxS, 0, w, 0, 0, w, h)
                blur.getPixels(pxB, 0, w, 0, 0, w, h)
                blur.recycle()
                val gain = if (effect == SpecialEffectType.BLOOM) t * 0.72f else t * 0.52f
                for (i in pxS.indices) {
                    val sc = pxS[i]; val bc = pxB[i]
                    val a = (sc ushr 24) and 0xFF
                    val br = Color.red(bc); val bg = Color.green(bc); val bb = Color.blue(bc)
                    val mask = if (effect == SpecialEffectType.BLOOM) ((br + bg + bb) / 765f).let { it * it } else 1f
                    // Screen blend
                    val r = (255f - (255f - Color.red(sc)) * (255f - br * gain * mask) / 255f).roundToInt().coerceIn(0, 255)
                    val g = (255f - (255f - Color.green(sc)) * (255f - bg * gain * mask) / 255f).roundToInt().coerceIn(0, 255)
                    val b = (255f - (255f - Color.blue(sc)) * (255f - bb * gain * mask) / 255f).roundToInt().coerceIn(0, 255)
                    pxS[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(pxS, 0, w, 0, 0, w, h) }
            }
            SpecialEffectType.LIGHT_LEAK, SpecialEffectType.LENS_FLARE -> {
                val out = source.copy(Bitmap.Config.ARGB_8888, true)
                val canvas = Canvas(out)
                val fx = if (effect == SpecialEffectType.LIGHT_LEAK) w * 0.08f else w * 0.78f
                val fy = if (effect == SpecialEffectType.LIGHT_LEAK) h * 0.25f else h * 0.22f
                val radius = max(w, h) * (0.45f + t * 0.35f)
                val c1 = if (effect == SpecialEffectType.LIGHT_LEAK) Color.argb((t * 175).roundToInt(), 255, 110, 48)
                else Color.argb((t * 200).roundToInt(), 180, 240, 255)
                val c2 = if (effect == SpecialEffectType.LIGHT_LEAK) Color.argb((t * 95).roundToInt(), 255, 45, 130)
                else Color.argb((t * 110).roundToInt(), 60, 140, 255)
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(fx, fy, radius, intArrayOf(c1, c2, Color.TRANSPARENT), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
                out
            }
            SpecialEffectType.PIXELATE, SpecialEffectType.MOSAIC -> {
                val cell = (4 + t * 24).roundToInt().coerceAtLeast(3)
                val px = IntArray(w * h)
                source.getPixels(px, 0, w, 0, 0, w, h)
                for (by in 0 until h step cell) {
                    for (bx in 0 until w step cell) {
                        val c = px[min(h - 1, by + cell / 2) * w + min(w - 1, bx + cell / 2)]
                        val maxY = min(h, by + cell)
                        val maxX = min(w, bx + cell)
                        for (y in by until maxY) {
                            val row = y * w
                            for (x in bx until maxX) {
                                px[row + x] = if (effect == SpecialEffectType.MOSAIC && (x == bx || y == by)) {
                                    Color.argb(Color.alpha(c), (Color.red(c) * 0.65f).toInt(), (Color.green(c) * 0.65f).toInt(), (Color.blue(c) * 0.65f).toInt())
                                } else c
                            }
                        }
                    }
                }
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(px, 0, w, 0, 0, w, h) }
            }
            SpecialEffectType.GLITCH -> {
                val shift = (3 + t * 22).roundToInt()
                val src = IntArray(w * h); val out = IntArray(w * h)
                source.getPixels(src, 0, w, 0, 0, w, h)
                for (y in 0 until h) {
                    val row = y * w
                    val sliceShift = if ((y / 18) % 3 == 0) shift else -shift / 2
                    for (x in 0 until w) {
                        val cR = src[row + (x + sliceShift).coerceIn(0, w - 1)]
                        val cG = src[row + x]
                        val cB = src[row + (x - sliceShift).coerceIn(0, w - 1)]
                        out[row + x] = (Color.alpha(cG) shl 24) or (Color.red(cR) shl 16) or (Color.green(cG) shl 8) or Color.blue(cB)
                    }
                }
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(out, 0, w, 0, 0, w, h) }
            }
            SpecialEffectType.OIL_PAINT, SpecialEffectType.CARTOON -> {
                val smooth = fastBoxBlur(source, (2 + t * 5).roundToInt(), 1)
                val px = IntArray(w * h)
                smooth.getPixels(px, 0, w, 0, 0, w, h)
                smooth.recycle()
                val levels = if (effect == SpecialEffectType.CARTOON) 5 else 8
                val step = 255f / levels
                val orig = IntArray(w * h)
                source.getPixels(orig, 0, w, 0, 0, w, h)
                for (y in 1 until h - 1) {
                    val row = y * w
                    for (x in 1 until w - 1) {
                        val i = row + x
                        val c = px[i]
                        var r = (Color.red(c) / step).roundToInt() * step
                        var g = (Color.green(c) / step).roundToInt() * step
                        var b = (Color.blue(c) / step).roundToInt() * step
                        if (effect == SpecialEffectType.CARTOON) {
                            val gx = abs(lum(orig[i + 1]) - lum(orig[i - 1]))
                            val gy = abs(lum(orig[i + w]) - lum(orig[i - w]))
                            if (gx + gy > 68) {
                                r *= 0.2f; g *= 0.2f; b *= 0.2f
                            }
                        }
                        px[i] = (Color.alpha(c) shl 24) or (r.roundToInt().coerceIn(0, 255) shl 16) or
                            (g.roundToInt().coerceIn(0, 255) shl 8) or b.roundToInt().coerceIn(0, 255)
                    }
                }
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(px, 0, w, 0, 0, w, h) }
            }
            SpecialEffectType.SKETCH, SpecialEffectType.EMBOSS -> {
                val src = IntArray(w * h); val out = IntArray(w * h)
                source.getPixels(src, 0, w, 0, 0, w, h)
                for (y in 1 until h - 1) {
                    val row = y * w
                    for (x in 1 until w - 1) {
                        val i = row + x
                        val a = Color.alpha(src[i])
                        val v = if (effect == SpecialEffectType.SKETCH) {
                            val gx = abs(lum(src[i + 1]) - lum(src[i - 1]))
                            val gy = abs(lum(src[i + w]) - lum(src[i - w]))
                            (255 - ((gx + gy) * (1.2f + t * 1.4f)).roundToInt()).coerceIn(0, 255)
                        } else {
                            (128 + ((lum(src[i + w + 1]) - lum(src[i - w - 1])) * (0.8f + t * 1.2f)).roundToInt()).coerceIn(0, 255)
                        }
                        out[i] = (a shl 24) or (v shl 16) or (v shl 8) or v
                    }
                }
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(out, 0, w, 0, 0, w, h) }
            }
            SpecialEffectType.DUOTONE, SpecialEffectType.SOLARIZE, SpecialEffectType.POSTERIZE,
            SpecialEffectType.NEGATIVE, SpecialEffectType.COLOUR_SPLASH, SpecialEffectType.SELECTIVE_COLOUR -> {
                val px = IntArray(w * h)
                source.getPixels(px, 0, w, 0, 0, w, h)
                val hsv = FloatArray(3)
                val levels = (8 - (t * 5).roundToInt()).coerceIn(2, 8)
                val pStep = 255f / levels
                for (i in px.indices) {
                    val c = px[i]
                    val a = (c ushr 24) and 0xFF
                    val r0 = Color.red(c).toFloat()
                    val g0 = Color.green(c).toFloat()
                    val b0 = Color.blue(c).toFloat()
                    var r = r0; var g = g0; var b = b0

                    when (effect) {
                        SpecialEffectType.NEGATIVE -> { r = 255f - r0; g = 255f - g0; b = 255f - b0 }
                        SpecialEffectType.SOLARIZE -> {
                            val thr = 128f
                            r = if (r0 > thr) 255f - r0 else r0
                            g = if (g0 > thr) 255f - g0 else g0
                            b = if (b0 > thr) 255f - b0 else b0
                        }
                        SpecialEffectType.POSTERIZE -> {
                            r = (r0 / pStep).roundToInt() * pStep
                            g = (g0 / pStep).roundToInt() * pStep
                            b = (b0 / pStep).roundToInt() * pStep
                        }
                        SpecialEffectType.DUOTONE -> {
                            val n = (0.299f * r0 + 0.587f * g0 + 0.114f * b0) / 255f
                            // Electric Indigo shadows -> Luminous Cyan highlights
                            r = 20f + n * 40f
                            g = 32f + n * 195f
                            b = 98f + n * 155f
                        }
                        SpecialEffectType.COLOUR_SPLASH, SpecialEffectType.SELECTIVE_COLOUR -> {
                            Color.RGBToHSV(r0.toInt(), g0.toInt(), b0.toInt(), hsv)
                            val diff = min(abs(hsv[0] - selectiveHueTarget), 360f - abs(hsv[0] - selectiveHueTarget))
                            val keepRange = if (effect == SpecialEffectType.COLOUR_SPLASH) 34f else 48f
                            if (diff > keepRange) {
                                val gray = 0.299f * r0 + 0.587f * g0 + 0.114f * b0
                                r = gray; g = gray; b = gray
                            } else if (effect == SpecialEffectType.SELECTIVE_COLOUR) {
                                r = min(255f, r0 * 1.12f); g = min(255f, g0 * 1.12f); b = min(255f, b0 * 1.12f)
                            }
                        }
                        else -> Unit
                    }

                    val fr = (r0 + (r - r0) * t).roundToInt().coerceIn(0, 255)
                    val fg = (g0 + (g - g0) * t).roundToInt().coerceIn(0, 255)
                    val fb = (b0 + (b - b0) * t).roundToInt().coerceIn(0, 255)
                    px[i] = (a shl 24) or (fr shl 16) or (fg shl 8) or fb
                }
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(px, 0, w, 0, 0, w, h) }
            }
        }
    }

    private fun lum(c: Int): Int = (((c ushr 16) and 0xFF) * 77 + ((c ushr 8) and 0xFF) * 150 + (c and 0xFF) * 29) shr 8
}
