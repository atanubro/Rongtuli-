package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import java.util.UUID
import kotlin.math.min

enum class BatchItemStatus {
    QUEUED,
    PROCESSING,
    COMPLETED,
    FAILED
}

data class BatchQueueItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri? = null,
    val sampleResId: Int? = null,
    val displayName: String,
    val status: BatchItemStatus = BatchItemStatus.QUEUED,
    val outputPath: String? = null,
    val outputDimensions: String? = null,
    val outputSizeBytes: Long? = null,
    val errorMessage: String? = null
)

/**
 * Uniform operation recipe applied across every image in a batch queue.
 */
data class BatchOperationConfig(
    val quickColorFilter: QuickColorFilter = QuickColorFilter.NONE,
    val quickFilterIntensity: Float = 1f,
    val studioFilter: FilterPreset = FilterPreset.ORIGINAL,
    val studioFilterIntensity: Float = 1f,
    val autoEnhance: Boolean = false,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val rotation90: Int = 0,
    val flipHorizontal: Boolean = false,
    val cropAspect: AspectRatioPreset = AspectRatioPreset.ORIGINAL,
    val watermarkText: String = "",
    val exportFormat: ExportFormat = ExportFormat.JPEG,
    val exportQuality: Int = 92,
    val maxOutputDimension: Int = 2048
) {
    fun hasAnyVisualOperation(): Boolean =
        quickColorFilter != QuickColorFilter.NONE ||
            studioFilter != FilterPreset.ORIGINAL ||
            autoEnhance ||
            brightness != 0f ||
            contrast != 0f ||
            saturation != 0f ||
            rotation90 != 0 ||
            flipHorizontal ||
            (cropAspect != AspectRatioPreset.ORIGINAL && cropAspect != AspectRatioPreset.FREE) ||
            watermarkText.isNotBlank()

    fun summaryText(): String {
        val parts = mutableListOf<String>()
        if (quickColorFilter != QuickColorFilter.NONE) parts.add(quickColorFilter.label)
        if (studioFilter != FilterPreset.ORIGINAL) parts.add(studioFilter.label)
        if (autoEnhance) parts.add("Auto Enhance")
        if (brightness != 0f) parts.add("Bright ${brightness.toInt()}")
        if (contrast != 0f) parts.add("Contrast ${contrast.toInt()}")
        if (saturation != 0f) parts.add("Sat ${saturation.toInt()}")
        if (rotation90 != 0) parts.add("${rotation90}°")
        if (flipHorizontal) parts.add("Flip H")
        if (cropAspect != AspectRatioPreset.ORIGINAL && cropAspect != AspectRatioPreset.FREE) {
            parts.add("Crop ${cropAspect.label}")
        }
        if (watermarkText.isNotBlank()) parts.add("Watermark")
        if (parts.isEmpty()) parts.add("Format Export (${exportFormat.label})")
        return parts.joinToString(" • ")
    }
}

data class BatchUiState(
    val items: List<BatchQueueItem> = emptyList(),
    val config: BatchOperationConfig = BatchOperationConfig(),
    val isProcessing: Boolean = false,
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val currentItemName: String? = null
) {
    val completedCount: Int get() = items.count { it.status == BatchItemStatus.COMPLETED }
    val failedCount: Int get() = items.count { it.status == BatchItemStatus.FAILED }
    val progressFraction: Float
        get() = if (totalCount <= 0) 0f else (processedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
}

/**
 * Deterministic 100% offline batch processing engine that applies uniform filters,
 * adjustments, center-aspect cropping, rotation/flip, and optional watermarking across
 * multiple photos.
 */
object BatchProcessor {

    fun buildCropTransformForAspect(
        sourceWidth: Int,
        sourceHeight: Int,
        config: BatchOperationConfig
    ): CropTransform {
        val targetRatio = when (config.cropAspect) {
            AspectRatioPreset.ORIGINAL, AspectRatioPreset.FREE -> null
            else -> config.cropAspect.ratio
        }
        var cl = 0f
        var ct = 0f
        var cr = 1f
        var cb = 1f

        if (targetRatio != null && sourceWidth > 0 && sourceHeight > 0) {
            val currentRatio = sourceWidth.toFloat() / sourceHeight.toFloat()
            if (targetRatio > currentRatio) {
                val hFrac = (currentRatio / targetRatio).coerceIn(0.15f, 1f)
                val pad = (1f - hFrac) / 2f
                ct = pad
                cb = 1f - pad
            } else {
                val wFrac = (targetRatio / currentRatio).coerceIn(0.15f, 1f)
                val pad = (1f - wFrac) / 2f
                cl = pad
                cr = 1f - pad
            }
        }

        return CropTransform(
            rotation90 = ((config.rotation90 % 360) + 360) % 360,
            flipH = config.flipHorizontal,
            aspectPreset = config.cropAspect,
            cropLeft = cl,
            cropTop = ct,
            cropRight = cr,
            cropBottom = cb
        )
    }

    /**
     * Runs the full offline batch operation recipe on a single [Bitmap] and returns a new processed [Bitmap].
     */
    fun processBitmap(
        source: Bitmap,
        config: BatchOperationConfig
    ): Bitmap {
        // 1. Scale down huge inputs first to stay fast & memory-safe
        var working = ImageProcessor.scaleDownIfNeeded(source, config.maxOutputDimension)
        fun swap(next: Bitmap) {
            if (working !== source && working !== next) working.recycle()
            working = next
        }

        // 2. Geometry: center aspect crop, rotation, flip
        val cropTransform = buildCropTransformForAspect(working.width, working.height, config)
        if (cropTransform.rotation90 != 0 ||
            cropTransform.flipH ||
            cropTransform.cropLeft > 0.001f ||
            cropTransform.cropTop > 0.001f ||
            cropTransform.cropRight < 0.999f ||
            cropTransform.cropBottom < 0.999f
        ) {
            swap(ImageProcessor.applyGeometry(working, cropTransform))
        }

        // 3. Auto-enhance + manual brightness/contrast/saturation + Studio LUT filter
        val baseAdj = if (config.autoEnhance) {
            ImageProcessor.computeAutoEnhance(working)
        } else {
            ImageAdjustments()
        }
        val mergedAdj = baseAdj.copy(
            brightness = (baseAdj.brightness + config.brightness).coerceIn(-100f, 100f),
            contrast = (baseAdj.contrast + config.contrast).coerceIn(-100f, 100f),
            saturation = (baseAdj.saturation + config.saturation).coerceIn(-100f, 100f)
        )
        if (mergedAdj != ImageAdjustments() || config.studioFilter != FilterPreset.ORIGINAL) {
            swap(
                ImageProcessor.applyAdjustmentsAndFilter(
                    source = working,
                    adj = mergedAdj,
                    filter = config.studioFilter,
                    filterIntensity = config.studioFilterIntensity
                )
            )
        }

        // 4. Instant Compose ColorMatrix filter (Grayscale, Sepia, High Contrast)
        if (config.quickColorFilter != QuickColorFilter.NONE && config.quickFilterIntensity > 0.001f) {
            swap(
                ImageProcessor.applyQuickColorFilter(
                    source = working,
                    filter = config.quickColorFilter,
                    intensity = config.quickFilterIntensity
                )
            )
        }

        // 5. Optional subtle bottom-right batch watermark
        if (config.watermarkText.isNotBlank()) {
            val out = working.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(out)
            val textSize = (min(out.width, out.height) * 0.042f).coerceIn(16f, 96f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(210, 255, 255, 255)
                this.textSize = textSize
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
                setShadowLayer(textSize * 0.16f, 2f, 2f, Color.argb(180, 0, 0, 0))
            }
            val pad = textSize * 0.85f
            canvas.drawText(config.watermarkText.trim(), out.width - pad, out.height - pad, paint)
            swap(out)
        }

        // Always return an independent bitmap copy if no mutation occurred so caller can safely recycle
        return if (working === source) source.copy(Bitmap.Config.ARGB_8888, false) else working
    }

    /**
     * Convenience helper to decode, process, and export one [BatchQueueItem].
     */
    suspend fun processAndExportItem(
        context: Context,
        item: BatchQueueItem,
        config: BatchOperationConfig,
        index: Int
    ): ExportResult? {
        val decoded: Bitmap = when {
            item.uri != null -> ImageCodecManager.decodeUri(context, item.uri, maxDim = config.maxOutputDimension)
            item.sampleResId != null -> {
                val opts = android.graphics.BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                android.graphics.BitmapFactory.decodeResource(context.resources, item.sampleResId, opts)
            }
            else -> null
        } ?: return null

        val processed = processBitmap(decoded, config)
        if (decoded !== processed) decoded.recycle()

        val safeName = item.displayName
            .substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
            .ifBlank { "Batch_${index + 1}" }

        val exportOpts = ExportOptions(
            fileName = "${safeName}_batch",
            format = config.exportFormat,
            quality = config.exportQuality,
            resolutionPreset = ResolutionPreset.ORIGINAL
        )
        val result = ImageCodecManager.exportToGallery(context, processed, exportOpts)
        processed.recycle()
        return result
    }
}
