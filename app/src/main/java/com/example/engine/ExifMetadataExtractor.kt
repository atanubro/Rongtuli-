package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Structured EXIF and technical metadata extracted from a selected photo via [ExifInterface].
 */
data class ImageExifMetadata(
    val displayName: String = "Image",
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val fileSizeBytes: Long = 0L,
    val dateTaken: String? = null,
    val cameraMake: String? = null,
    val cameraModel: String? = null,
    val lensMake: String? = null,
    val lensModel: String? = null,
    val focalLength: String? = null,
    val aperture: String? = null,
    val shutterSpeed: String? = null,
    val iso: String? = null,
    val flash: String? = null,
    val whiteBalance: String? = null,
    val orientation: String? = null,
    val colorSpace: String? = null,
    val software: String? = null,
    val gpsCoordinates: String? = null
) {
    val dimensionsLabel: String
        get() = if (widthPx > 0 && heightPx > 0) "$widthPx × $heightPx px" else "Unknown"

    val megapixelsLabel: String
        get() = if (widthPx > 0 && heightPx > 0) {
            String.format(Locale.US, "%.1f MP", (widthPx.toLong() * heightPx.toLong()) / 1_000_000.0)
        } else "—"

    val fileSizeLabel: String
        get() = when {
            fileSizeBytes <= 0L -> "Unknown"
            fileSizeBytes >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB", fileSizeBytes / (1024.0 * 1024.0))
            else -> "${(fileSizeBytes / 1024L).coerceAtLeast(1L)} KB"
        }

    val cameraDisplayName: String?
        get() {
            val make = cameraMake?.trim().orEmpty()
            val model = cameraModel?.trim().orEmpty()
            return when {
                make.isNotEmpty() && model.isNotEmpty() ->
                    if (model.startsWith(make, ignoreCase = true)) model else "$make $model"
                model.isNotEmpty() -> model
                make.isNotEmpty() -> make
                else -> null
            }
        }

    val lensDisplayName: String?
        get() {
            val make = lensMake?.trim().orEmpty()
            val model = lensModel?.trim().orEmpty()
            return when {
                make.isNotEmpty() && model.isNotEmpty() ->
                    if (model.startsWith(make, ignoreCase = true)) model else "$make $model"
                model.isNotEmpty() -> model
                make.isNotEmpty() -> make
                else -> null
            }
        }

    val hasCameraExif: Boolean
        get() = dateTaken != null ||
            cameraDisplayName != null ||
            lensDisplayName != null ||
            focalLength != null ||
            aperture != null ||
            shutterSpeed != null ||
            iso != null ||
            gpsCoordinates != null
}

/**
 * Extracts EXIF metadata (date taken, camera model, lens info, exposure settings, GPS, etc.)
 * from gallery URIs or local files using [androidx.exifinterface.media.ExifInterface].
 */
object ExifMetadataExtractor {

    suspend fun extractFromUri(
        context: Context,
        uri: Uri,
        fallbackWidth: Int = 0,
        fallbackHeight: Int = 0
    ): ImageExifMetadata = withContext(Dispatchers.IO) {
        var displayName = uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifBlank { "Selected Photo" }
        var fileSize = 0L

        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                    }
                }
        }
        if (fileSize <= 0L) {
            fileSize = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
            }.getOrDefault(0L)
        }

        val parsed = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                extractFromExifInterface(
                    exif = exif,
                    displayName = displayName,
                    fileSizeBytes = fileSize,
                    fallbackWidth = fallbackWidth,
                    fallbackHeight = fallbackHeight
                )
            }
        }.getOrNull()

        parsed ?: ImageExifMetadata(
            displayName = displayName,
            widthPx = fallbackWidth,
            heightPx = fallbackHeight,
            fileSizeBytes = fileSize
        )
    }

    suspend fun extractFromFile(
        file: File,
        fallbackWidth: Int = 0,
        fallbackHeight: Int = 0
    ): ImageExifMetadata = withContext(Dispatchers.IO) {
        if (!file.exists()) {
            return@withContext ImageExifMetadata(
                displayName = file.name,
                widthPx = fallbackWidth,
                heightPx = fallbackHeight
            )
        }
        runCatching {
            val exif = ExifInterface(file.absolutePath)
            extractFromExifInterface(
                exif = exif,
                displayName = file.name,
                fileSizeBytes = file.length(),
                fallbackWidth = fallbackWidth,
                fallbackHeight = fallbackHeight
            )
        }.getOrElse {
            ImageExifMetadata(
                displayName = file.name,
                widthPx = fallbackWidth,
                heightPx = fallbackHeight,
                fileSizeBytes = file.length()
            )
        }
    }

    fun extractFromExifInterface(
        exif: ExifInterface,
        displayName: String = "Image",
        fileSizeBytes: Long = 0L,
        fallbackWidth: Int = 0,
        fallbackHeight: Int = 0
    ): ImageExifMetadata {
        val exifW = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
            .takeIf { it > 0 }
            ?: exif.getAttributeInt(ExifInterface.TAG_PIXEL_X_DIMENSION, 0)
        val exifH = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
            .takeIf { it > 0 }
            ?: exif.getAttributeInt(ExifInterface.TAG_PIXEL_Y_DIMENSION, 0)

        val dateRaw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            ?: exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED)
            ?: exif.getAttribute(ExifInterface.TAG_DATETIME)

        val focalMm = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
        val focal35 = exif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0)
        val focalLabel = when {
            focalMm > 0.0 && focal35 > 0 ->
                String.format(Locale.US, "%.1f mm (%d mm eq.)", focalMm, focal35)
            focalMm > 0.0 -> String.format(Locale.US, "%.1f mm", focalMm)
            focal35 > 0 -> "$focal35 mm"
            else -> null
        }

        val fNumber = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, -1.0)
        val apertureLabel = if (fNumber > 0.0) String.format(Locale.US, "f/%.1f", fNumber) else null

        val exposureSec = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, -1.0)
        val shutterLabel = formatShutterSpeed(exposureSec)

        val isoVal = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
            ?: @Suppress("DEPRECATION") exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)
        val isoLabel = isoVal?.trim()?.takeIf { it.isNotEmpty() }?.let { "ISO $it" }

        val flashInt = exif.getAttributeInt(ExifInterface.TAG_FLASH, -1)
        val flashLabel = when {
            flashInt < 0 -> null
            (flashInt and 1) == 1 -> "Fired"
            else -> "Did not fire"
        }

        val wbInt = exif.getAttributeInt(ExifInterface.TAG_WHITE_BALANCE, -1)
        val wbLabel = when (wbInt) {
            ExifInterface.WHITE_BALANCE_AUTO.toInt() -> "Auto"
            ExifInterface.WHITE_BALANCE_MANUAL.toInt() -> "Manual"
            else -> null
        }

        val orientInt = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)
        val orientLabel = when (orientInt) {
            ExifInterface.ORIENTATION_NORMAL -> "Normal (0°)"
            ExifInterface.ORIENTATION_ROTATE_90 -> "Rotated 90° CW"
            ExifInterface.ORIENTATION_ROTATE_180 -> "Rotated 180°"
            ExifInterface.ORIENTATION_ROTATE_270 -> "Rotated 270° CW"
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> "Flipped Horizontal"
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> "Flipped Vertical"
            else -> null
        }

        val colorSpaceInt = exif.getAttributeInt(ExifInterface.TAG_COLOR_SPACE, -1)
        val colorSpaceLabel = when (colorSpaceInt) {
            ExifInterface.COLOR_SPACE_S_RGB -> "sRGB"
            ExifInterface.COLOR_SPACE_UNCALIBRATED -> "Wide Gamut / Uncalibrated"
            else -> null
        }

        val latLong = exif.latLong
        val gpsLabel = if (latLong != null && latLong.size == 2 && (latLong[0] != 0.0 || latLong[1] != 0.0)) {
            val latDir = if (latLong[0] >= 0) "N" else "S"
            val lonDir = if (latLong[1] >= 0) "E" else "W"
            String.format(Locale.US, "%.4f° %s, %.4f° %s", abs(latLong[0]), latDir, abs(latLong[1]), lonDir)
        } else null

        return ImageExifMetadata(
            displayName = displayName,
            widthPx = if (fallbackWidth > 0) fallbackWidth else exifW,
            heightPx = if (fallbackHeight > 0) fallbackHeight else exifH,
            fileSizeBytes = fileSizeBytes,
            dateTaken = formatExifDate(dateRaw),
            cameraMake = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()?.takeIf { it.isNotEmpty() },
            cameraModel = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()?.takeIf { it.isNotEmpty() },
            lensMake = exif.getAttribute(ExifInterface.TAG_LENS_MAKE)?.trim()?.takeIf { it.isNotEmpty() },
            lensModel = exif.getAttribute(ExifInterface.TAG_LENS_MODEL)?.trim()?.takeIf { it.isNotEmpty() },
            focalLength = focalLabel,
            aperture = apertureLabel,
            shutterSpeed = shutterLabel,
            iso = isoLabel,
            flash = flashLabel,
            whiteBalance = wbLabel,
            orientation = orientLabel,
            colorSpace = colorSpaceLabel,
            software = exif.getAttribute(ExifInterface.TAG_SOFTWARE)?.trim()?.takeIf { it.isNotEmpty() },
            gpsCoordinates = gpsLabel
        )
    }

    internal fun formatExifDate(raw: String?): String? {
        val cleaned = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        // Standard EXIF date: "YYYY:MM:DD HH:MM:SS" -> "YYYY-MM-DD  HH:MM:SS"
        return if (cleaned.length >= 10 && cleaned[4] == ':' && cleaned[7] == ':') {
            cleaned.substring(0, 4) + "-" + cleaned.substring(5, 7) + "-" + cleaned.substring(8)
        } else {
            cleaned
        }
    }

    internal fun formatShutterSpeed(exposureSeconds: Double): String? {
        if (exposureSeconds <= 0.0) return null
        return if (exposureSeconds < 1.0) {
            val denom = (1.0 / exposureSeconds).roundToInt().coerceAtLeast(1)
            "1/$denom s"
        } else {
            String.format(Locale.US, "%.1f s", exposureSeconds)
        }
    }
}
