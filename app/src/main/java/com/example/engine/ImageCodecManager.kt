package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.caverock.androidsvg.SVG
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ExportOptions(
    val fileName: String = "Rongtuli_${System.currentTimeMillis()}",
    val format: ExportFormat = ExportFormat.JPEG,
    val quality: Int = 92,
    val resolutionPreset: ResolutionPreset = ResolutionPreset.ORIGINAL,
    val resolutionScale: Float = 1.0f,
    val customWidth: Int = 0,
    val customHeight: Int = 0,
    val dpi: Int = 300,
    val preserveExif: Boolean = false,
    val stripGps: Boolean = true,
    val targetMaxKb: Int? = null
)

data class ExportResult(
    val savedFile: File,
    val galleryUri: Uri?,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val format: ExportFormat
)

data class FormatCapability(
    val format: String,
    val canImport: Boolean,
    val canExport: Boolean,
    val notes: String
)

object ImageCodecManager {

    fun getCodecCapabilities(): List<FormatCapability> = listOf(
        FormatCapability("JPG / JPEG", true, true, "Full offline decode & encode with quality control & EXIF/GPS options."),
        FormatCapability("PNG", true, true, "Lossless decode & encode with full alpha transparency preservation."),
        FormatCapability("WebP", true, true, "Lossy & Lossless decode/encode with alpha support."),
        FormatCapability("BMP", true, true, "Uncompressed 24-bit Windows BMP offline encoder & decoder."),
        FormatCapability("ICO", true, true, "Multi-icon PNG-in-ICO container export (auto-sized up to 256×256)."),
        FormatCapability("SVG", true, false, "Vector import & high-res rasterization via AndroidSVG (read-only import)."),
        FormatCapability("GIF", true, false, "First-frame raster import supported (read-only)."),
        FormatCapability("HEIC / HEIF", Build.VERSION.SDK_INT >= 28, false, "Device-dependent Android 9+ decode; export to JPG/PNG/WebP."),
        FormatCapability("AVIF", Build.VERSION.SDK_INT >= 31, false, "Device-dependent Android 12+ decode; export to JPG/PNG/WebP."),
        FormatCapability("TIFF / RAW (DNG)", Build.VERSION.SDK_INT >= 28, false, "OS ImageDecoder preview decode where hardware codec exists (read-only).")
    )

    /**
     * Decodes any supported URI (including SVG rasterization & EXIF auto-orientation) safely within memory bounds.
     */
    suspend fun decodeUri(context: Context, uri: Uri, maxDim: Int = 2048): Bitmap? = withContext(Dispatchers.IO) {
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        val pathStr = uri.toString().lowercase()

        // 1. SVG Vector import & rasterization
        if (mime.contains("svg") || pathStr.endsWith(".svg")) {
            return@withContext runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val svg = SVG.getFromInputStream(stream)
                    val vw = svg.documentWidth.takeIf { it > 0f } ?: 1024f
                    val vh = svg.documentHeight.takeIf { it > 0f } ?: 1024f
                    val scale = min(maxDim.toFloat() / max(vw, vh), 2f)
                    val outW = max(64, (vw * scale).roundToInt())
                    val outH = max(64, (vh * scale).roundToInt())
                    svg.setDocumentWidth(outW.toFloat())
                    svg.setDocumentHeight(outH.toFloat())
                    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    svg.renderToCanvas(canvas)
                    bmp
                }
            }.getOrNull()
        }

        // 2. Standard Android ImageDecoder (API 28+) handles JPEG, PNG, WebP, HEIC, AVIF, GIF, BMP, DNG with EXIF rotation
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val src = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val longest = max(info.size.width, info.size.height)
                    if (longest > maxDim) {
                        val s = maxDim.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            max(1, (info.size.width * s).roundToInt()),
                            max(1, (info.size.height * s).roundToInt())
                        )
                    }
                }
            }.getOrNull()
            if (decoded != null) return@withContext decoded
        }

        // 3. Fallback BitmapFactory with inSampleSize & ExifInterface orientation fix
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxDim * 2) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return@runCatching null
            val rotated = fixExifOrientation(context, uri, raw)
            ImageProcessor.scaleDownIfNeeded(rotated, maxDim).also {
                if (it !== rotated) rotated.recycle()
            }
        }.getOrNull()
    }

    private fun fixExifOrientation(context: Context, uri: Uri, bmp: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL) ?: ExifInterface.ORIENTATION_NORMAL
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            else -> return bmp
        }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true).also { bmp.recycle() }
    }

    /**
     * Resizes bitmap according to ExportOptions while guarding against OOM on 8K targets.
     */
    fun applyExportResolution(source: Bitmap, options: ExportOptions): Bitmap {
        val baseW: Int
        val baseH: Int
        when (options.resolutionPreset) {
            ResolutionPreset.ORIGINAL -> {
                baseW = source.width
                baseH = source.height
            }
            ResolutionPreset.CUSTOM -> {
                if (options.customWidth > 0 && options.customHeight > 0) {
                    baseW = options.customWidth.coerceIn(16, 6144)
                    baseH = options.customHeight.coerceIn(16, 6144)
                } else {
                    baseW = source.width
                    baseH = source.height
                }
            }
            else -> {
                val maxEdge = (options.resolutionPreset.maxLongEdge ?: max(source.width, source.height)).coerceAtMost(6144)
                val aspect = source.width.toFloat() / max(1, source.height).toFloat()
                if (source.width >= source.height) {
                    baseW = maxEdge
                    baseH = max(16, (maxEdge / aspect).roundToInt())
                } else {
                    baseH = maxEdge
                    baseW = max(16, (maxEdge * aspect).roundToInt())
                }
            }
        }
        val clampedScale = options.resolutionScale.coerceIn(0.1f, 2.0f)
        val targetW = (baseW * clampedScale).roundToInt().coerceIn(16, 6144)
        val targetH = (baseH * clampedScale).roundToInt().coerceIn(16, 6144)
        if (targetW == source.width && targetH == source.height) return source
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    /**
     * Encodes bitmap to bytes in JPEG, PNG, WebP (lossy/lossless), BMP, or ICO,
     * with optional binary-search target file size in KB!
     */
    fun encodeToBytes(bitmap: Bitmap, format: ExportFormat, quality: Int, targetMaxKb: Int? = null): ByteArray {
        val q = quality.coerceIn(0, 100)
        if (targetMaxKb != null && targetMaxKb > 0 && (format == ExportFormat.JPEG || format == ExportFormat.WEBP_LOSSY)) {
            val targetBytes = targetMaxKb * 1024
            var lo = 0
            var hi = q
            var best = encodeDirect(bitmap, format, lo)
            while (lo <= hi) {
                val mid = (lo + hi) / 2
                val attempt = encodeDirect(bitmap, format, mid)
                if (attempt.size <= targetBytes) {
                    best = attempt
                    lo = mid + 1
                } else {
                    hi = mid - 1
                }
            }
            return best
        }
        return encodeDirect(bitmap, format, q)
    }

    private fun encodeDirect(bitmap: Bitmap, format: ExportFormat, quality: Int): ByteArray {
        return when (format) {
            ExportFormat.JPEG -> {
                // Composite white behind transparent areas so JPEG never turns alpha black
                val opaque = flattenOnWhiteIfAlpha(bitmap)
                ByteArrayOutputStream().use { bos ->
                    opaque.compress(Bitmap.CompressFormat.JPEG, quality, bos)
                    if (opaque !== bitmap) opaque.recycle()
                    bos.toByteArray()
                }
            }
            ExportFormat.PNG -> ByteArrayOutputStream().use { bos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, bos)
                bos.toByteArray()
            }
            ExportFormat.WEBP_LOSSY -> ByteArrayOutputStream().use { bos ->
                val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
                else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
                bitmap.compress(fmt, quality, bos)
                bos.toByteArray()
            }
            ExportFormat.WEBP_LOSSLESS -> ByteArrayOutputStream().use { bos ->
                val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSLESS
                else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
                bitmap.compress(fmt, 100, bos)
                bos.toByteArray()
            }
            ExportFormat.BMP -> encodeWindowsBmp24(bitmap)
            ExportFormat.ICO -> encodePngInIco(bitmap)
        }
    }

    private fun flattenOnWhiteIfAlpha(src: Bitmap): Bitmap {
        if (!src.hasAlpha()) return src
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        c.drawBitmap(src, 0f, 0f, null)
        return out
    }

    /** Real 24-bit Windows BMP encoder. */
    private fun encodeWindowsBmp24(bitmap: Bitmap): ByteArray {
        val w = bitmap.width; val h = bitmap.height
        val rowBytes = w * 3
        val padding = (4 - (rowBytes % 4)) % 4
        val imageSize = (rowBytes + padding) * h
        val fileSize = 54 + imageSize
        val buf = ByteBuffer.allocate(fileSize).order(ByteOrder.LITTLE_ENDIAN)
        // BITMAPFILEHEADER
        buf.put('B'.code.toByte()); buf.put('M'.code.toByte())
        buf.putInt(fileSize); buf.putShort(0); buf.putShort(0); buf.putInt(54)
        // BITMAPINFOHEADER
        buf.putInt(40); buf.putInt(w); buf.putInt(h)
        buf.putShort(1); buf.putShort(24); buf.putInt(0); buf.putInt(imageSize)
        buf.putInt(2835); buf.putInt(2835); buf.putInt(0); buf.putInt(0)
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        for (y in h - 1 downTo 0) {
            val row = y * w
            for (x in 0 until w) {
                val c = px[row + x]
                buf.put((c and 0xFF).toByte())
                buf.put(((c ushr 8) and 0xFF).toByte())
                buf.put(((c ushr 16) and 0xFF).toByte())
            }
            repeat(padding) { buf.put(0) }
        }
        return buf.array()
    }

    /** Real PNG-in-ICO container encoder (max 256×256 per ICO spec). */
    private fun encodePngInIco(bitmap: Bitmap): ByteArray {
        val icoBmp = ImageProcessor.scaleDownIfNeeded(bitmap, 256)
        val pngBytes = encodeDirect(icoBmp, ExportFormat.PNG, 100)
        val wByte = if (icoBmp.width >= 256) 0 else icoBmp.width
        val hByte = if (icoBmp.height >= 256) 0 else icoBmp.height
        if (icoBmp !== bitmap) icoBmp.recycle()

        val buf = ByteBuffer.allocate(22 + pngBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(0); buf.putShort(1); buf.putShort(1) // ICONDIR
        buf.put(wByte.toByte()); buf.put(hByte.toByte()); buf.put(0); buf.put(0)
        buf.putShort(1); buf.putShort(32); buf.putInt(pngBytes.size); buf.putInt(22)
        buf.put(pngBytes)
        return buf.array()
    }

    /**
     * Exports the bitmap to both local Saved Images history & Android Gallery (MediaStore),
     * handling EXIF / GPS stripping without ever overwriting the original file.
     */
    suspend fun exportToGallery(
        context: Context,
        bitmap: Bitmap,
        options: ExportOptions,
        sourceOriginalPath: String? = null
    ): ExportResult = withContext(Dispatchers.IO) {
        val sized = applyExportResolution(bitmap, options)
        val bytes = encodeToBytes(sized, options.format, options.quality, options.targetMaxKb)
        val safeName = options.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "StudioExport" }
        val fullFileName = "$safeName.${options.format.extension}"

        val savedDir = File(context.filesDir, "saved").apply { mkdirs() }
        val localFile = File(savedDir, "${System.currentTimeMillis()}_$fullFileName")
        FileOutputStream(localFile).use { it.write(bytes) }

        // Handle EXIF metadata & GPS removal on JPEG exports
        if (options.format == ExportFormat.JPEG) {
            runCatching {
                val dstExif = ExifInterface(localFile.absolutePath)
                if (options.preserveExif && !sourceOriginalPath.isNullOrBlank() && File(sourceOriginalPath).exists()) {
                    val srcExif = ExifInterface(sourceOriginalPath)
                    val tags = listOf(
                        ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL,
                        ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_EXPOSURE_TIME,
                        ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_ISO_SPEED_RATINGS
                    )
                    tags.forEach { tag ->
                        srcExif.getAttribute(tag)?.let { dstExif.setAttribute(tag, it) }
                    }
                }
                if (options.stripGps) {
                    dstExif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, null)
                    dstExif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, null)
                    dstExif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, null)
                }
                dstExif.setAttribute(ExifInterface.TAG_SOFTWARE, "Rongtuli")
                dstExif.setAttribute(ExifInterface.TAG_X_RESOLUTION, "${options.dpi}/1")
                dstExif.setAttribute(ExifInterface.TAG_Y_RESOLUTION, "${options.dpi}/1")
                dstExif.saveAttributes()
            }
        }

        // Write final bytes to Android MediaStore Gallery (Pictures/Rongtuli)
        val finalBytes = localFile.readBytes()
        val galleryUri = runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fullFileName)
                put(MediaStore.Images.Media.MIME_TYPE, options.format.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Rongtuli")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out: OutputStream -> out.write(finalBytes) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            }
            uri
        }.getOrNull()

        val resW = sized.width; val resH = sized.height
        if (sized !== bitmap) sized.recycle()

        ExportResult(
            savedFile = localFile,
            galleryUri = galleryUri,
            width = resW,
            height = resH,
            fileSizeBytes = finalBytes.size.toLong(),
            format = options.format
        )
    }

    /**
     * Generates a real multi-copy printable PDF sheet (A4 or 4×6 inch) for Passport Photos!
     */
    suspend fun exportPassportPrintablePdf(
        context: Context,
        passportPhoto: Bitmap,
        photoWidthMm: Float,
        photoHeightMm: Float,
        isA4Paper: Boolean,
        copies: Int
    ): File = withContext(Dispatchers.IO) {
        // PostScript points: 72 pt = 1 inch = 25.4 mm
        val ptPerMm = 72f / 25.4f
        val pageW = if (isA4Paper) (210f * ptPerMm).roundToInt() else (152.4f * ptPerMm).roundToInt() // 6x4" landscape
        val pageH = if (isA4Paper) (297f * ptPerMm).roundToInt() else (101.6f * ptPerMm).roundToInt()
        val cellW = photoWidthMm * ptPerMm
        val cellH = photoHeightMm * ptPerMm
        val gap = 4f * ptPerMm
        val margin = 10f * ptPerMm

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
            color = Color.LTGRAY
        }
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        var placed = 0
        var y = margin
        while (y + cellH <= pageH - margin && placed < copies) {
            var x = margin
            while (x + cellW <= pageW - margin && placed < copies) {
                val dst = RectF(x, y, x + cellW, y + cellH)
                canvas.drawBitmap(passportPhoto, null, dst, bmpPaint)
                canvas.drawRect(dst, borderPaint)
                x += cellW + gap
                placed++
            }
            y += cellH + gap
        }

        pdf.finishPage(page)
        val outDir = File(context.filesDir, "saved").apply { mkdirs() }
        val pdfFile = File(outDir, "PassportSheet_${if (isA4Paper) "A4" else "4x6"}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(pdfFile).use { pdf.writeTo(it) }
        pdf.close()
        pdfFile
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share with"))
    }
}
