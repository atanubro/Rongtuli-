package com.example.engine

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class MlModelInfo(
    val name: String,
    val engine: String,
    val version: String,
    val description: String
)

object OnDeviceMlEngine {

    val availableModels: List<MlModelInfo> = listOf(
        MlModelInfo(
            name = "Subject & Portrait Segmentation",
            engine = "ML Kit Selfie Segmentation + Saliency Fallback",
            version = "16.0.0-beta6",
            description = "Instant offline foreground cutout for Background Remover, Changer, Portrait Blur, and Passport Studio."
        ),
        MlModelInfo(
            name = "Facial Landmark Detector",
            engine = "ML Kit Face Detection",
            version = "16.1.7",
            description = "Locates face bounds, eyes, nose, and mouth offline for portrait retouching and passport head alignment."
        ),
        MlModelInfo(
            name = "Harmonic Diffusion Inpainter",
            engine = "Native On-Device DSP",
            version = "1.0.0",
            description = "Removes unwanted objects, wires, and blemishes locally using multi-pass boundary diffusion."
        )
    )

    /**
     * Produces a foreground alpha mask (ARGB_8888 where white+alpha=255 is foreground, alpha=0 is background).
     * Runs Google ML Kit Selfie Segmentation offline first, falling back to border-color saliency segmentation
     * if no human subject is detected or ML Kit isn't available in the runtime environment.
     */
    suspend fun segmentSubject(source: Bitmap, featherRadius: Float = 2f): Bitmap = withContext(Dispatchers.Default) {
        val mlMask = runMlKitSelfieSegmentation(source)
        val rawMask = if (mlMask != null && hasMeaningfulForeground(mlMask)) {
            mlMask
        } else {
            mlMask?.recycle()
            computeBorderSaliencyMask(source)
        }
        val r = featherRadius.roundToInt()
        if (r >= 1) {
            ImageEffectsProcessor.featherAlphaMask(rawMask, r).also { rawMask.recycle() }
        } else rawMask
    }

    private suspend fun runMlKitSelfieSegmentation(source: Bitmap): Bitmap? = runCatching {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        val segmenter = Segmentation.getClient(options)
        val input = InputImage.fromBitmap(source, 0)
        suspendCancellableCoroutine<Bitmap?> { cont ->
            segmenter.process(input)
                .addOnSuccessListener { mask ->
                    val mw = mask.width
                    val mh = mask.height
                    val buf = mask.buffer
                    buf.rewind()
                    val pixels = IntArray(mw * mh)
                    for (i in pixels.indices) {
                        val conf = buf.float.coerceIn(0f, 1f)
                        val alpha = ((conf - 0.35f) / 0.45f).coerceIn(0f, 1f)
                        val aInt = (alpha * 255f).roundToInt()
                        pixels[i] = Color.argb(aInt, 255, 255, 255)
                    }
                    val bmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
                    bmp.setPixels(pixels, 0, mw, 0, 0, mw, mh)
                    segmenter.close()
                    if (cont.isActive) cont.resume(bmp)
                }
                .addOnFailureListener {
                    segmenter.close()
                    if (cont.isActive) cont.resume(null)
                }
        }
    }.getOrNull()

    private fun hasMeaningfulForeground(mask: Bitmap): Boolean {
        val stepX = max(1, mask.width / 24)
        val stepY = max(1, mask.height / 24)
        var fg = 0
        var total = 0
        for (y in 0 until mask.height step stepY) {
            for (x in 0 until mask.width step stepX) {
                total++
                if (Color.alpha(mask.getPixel(x, y)) > 140) fg++
            }
        }
        val ratio = fg.toFloat() / max(1, total)
        return ratio in 0.04f..0.96f
    }

    /**
     * Border-color distance + center-weighted saliency segmentation fallback for objects/products.
     */
    private fun computeBorderSaliencyMask(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val px = IntArray(w * h)
        source.getPixels(px, 0, w, 0, 0, w, h)

        var bgR = 0L; var bgG = 0L; var bgB = 0L; var count = 0
        for (x in 0 until w step max(1, w / 40)) {
            val topC = px[x]; val botC = px[(h - 1) * w + x]
            bgR += Color.red(topC) + Color.red(botC)
            bgG += Color.green(topC) + Color.green(botC)
            bgB += Color.blue(topC) + Color.blue(botC)
            count += 2
        }
        for (y in 0 until h step max(1, h / 40)) {
            val leftC = px[y * w]; val rightC = px[y * w + w - 1]
            bgR += Color.red(leftC) + Color.red(rightC)
            bgG += Color.green(leftC) + Color.green(rightC)
            bgB += Color.blue(leftC) + Color.blue(rightC)
            count += 2
        }
        val avgR = (bgR / max(1, count)).toFloat()
        val avgG = (bgG / max(1, count)).toFloat()
        val avgB = (bgB / max(1, count)).toFloat()

        val out = IntArray(w * h)
        val cx = w * 0.5f
        val cy = h * 0.5f
        for (y in 0 until h) {
            val row = y * w
            val ny = (y - cy) / max(1f, cy)
            for (x in 0 until w) {
                val c = px[row + x]
                val dr = Color.red(c) - avgR
                val dg = Color.green(c) - avgG
                val db = Color.blue(c) - avgB
                val colorDist = kotlin.math.sqrt(dr * dr + dg * dg + db * db) / 255f
                val nx = (x - cx) / max(1f, cx)
                val centerPrior = (1f - (nx * nx * 0.65f + ny * ny * 0.65f)).coerceIn(0f, 1f)
                val score = colorDist * 0.85f + centerPrior * 0.35f
                val alpha = ((score - 0.34f) / 0.24f).coerceIn(0f, 1f)
                out[row + x] = Color.argb((alpha * 255f).roundToInt(), 255, 255, 255)
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Detects the primary face and normalized facial landmarks offline via ML Kit Face Detection.
     */
    suspend fun detectPrimaryFace(source: Bitmap): DetectedFaceData? = withContext(Dispatchers.Default) {
        runCatching {
            val opts = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .build()
            val detector = FaceDetection.getClient(opts)
            val input = InputImage.fromBitmap(source, 0)
            val w = source.width.toFloat().coerceAtLeast(1f)
            val h = source.height.toFloat().coerceAtLeast(1f)
            suspendCancellableCoroutine<DetectedFaceData?> { cont ->
                detector.process(input)
                    .addOnSuccessListener { faces ->
                        val primary = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
                        val result = primary?.let { f ->
                            val b = f.boundingBox
                            val leftEye = f.getLandmark(FaceLandmark.LEFT_EYE)?.position
                            val rightEye = f.getLandmark(FaceLandmark.RIGHT_EYE)?.position
                            val mouth = f.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position
                                ?: f.getLandmark(FaceLandmark.MOUTH_LEFT)?.position
                            val nose = f.getLandmark(FaceLandmark.NOSE_BASE)?.position
                            DetectedFaceData(
                                boundsNorm = RectF(
                                    (b.left / w).coerceIn(0f, 1f),
                                    (b.top / h).coerceIn(0f, 1f),
                                    (b.right / w).coerceIn(0f, 1f),
                                    (b.bottom / h).coerceIn(0f, 1f)
                                ),
                                leftEyeNorm = leftEye?.let { PointF(it.x / w, it.y / h) },
                                rightEyeNorm = rightEye?.let { PointF(it.x / w, it.y / h) },
                                mouthNorm = mouth?.let { PointF(it.x / w, it.y / h) },
                                noseNorm = nose?.let { PointF(it.x / w, it.y / h) }
                            )
                        }
                        detector.close()
                        if (cont.isActive) cont.resume(result)
                    }
                    .addOnFailureListener {
                        detector.close()
                        if (cont.isActive) cont.resume(null)
                    }
            }
        }.getOrNull()
    }

    /**
     * Applies user MASK_ERASE / MASK_RESTORE brush strokes non-destructively on top of the subject mask.
     */
    fun applyManualMaskStrokes(baseMask: Bitmap, strokes: List<DrawingStroke>): Bitmap {
        val out = baseMask.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val dim = min(w, h)

        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            val sw = (stroke.widthRatio * dim).coerceAtLeast(6f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = sw
                if (stroke.tool == BrushToolType.MASK_ERASE) {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                } else {
                    color = Color.WHITE
                }
                if (stroke.hardness < 0.85f) {
                    maskFilter = BlurMaskFilter(((1f - stroke.hardness) * sw * 0.45f).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                }
            }
            if (stroke.points.size == 1) {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(stroke.points[0].x * w, stroke.points[0].y * h, sw / 2f, paint)
            } else {
                val path = Path()
                stroke.points.forEachIndexed { idx, pt ->
                    if (idx == 0) path.moveTo(pt.x * w, pt.y * h) else path.lineTo(pt.x * w, pt.y * h)
                }
                canvas.drawPath(path, paint)
            }
        }
        return out
    }
}
