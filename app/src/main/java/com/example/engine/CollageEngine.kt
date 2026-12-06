package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class CollageCellSlot(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val rotationDeg: Float = 0f
)

enum class CollageGridTemplate(val label: String, val idealCount: Int) {
    AUTO_GRID("Auto Grid", 4),
    SPLIT_VERTICAL("2 Split H", 2),
    SPLIT_HORIZONTAL("2 Stack V", 2),
    TRIO_HERO_TOP("3 Hero Top", 3),
    TRIO_HERO_LEFT("3 Hero Left", 3),
    TRIO_COLUMNS("3 Strips", 3),
    QUAD_GRID("2×2 Grid", 4),
    QUAD_FEATURED("4 Editorial", 4),
    QUAD_MOSAIC("4 Mosaic", 4),
    FIVE_GALLERY("5 Gallery", 5),
    SIX_GRID("3×2 Grid", 6),
    NINE_GRID("3×3 Grid", 9)
}

enum class CollageAspectRatio(val label: String, val width: Int, val height: Int) {
    SQUARE_1_1("1:1", 1280, 1280),
    PORTRAIT_4_5("4:5", 1080, 1350),
    STORY_9_16("9:16", 1080, 1920),
    CLASSIC_3_2("3:2", 1440, 960),
    WIDE_16_9("16:9", 1600, 900)
}

data class CollageThemePreset(
    val name: String,
    val bgStart: Int,
    val bgEnd: Int,
    val borderColor: Int,
    val titleColor: Int,
    val defaultBadge: String
)

data class CollageStyleConfig(
    val aspectRatio: CollageAspectRatio = CollageAspectRatio.SQUARE_1_1,
    val spacingPx: Float = 20f,
    val outerMarginPx: Float = 22f,
    val cornerRadiusPx: Float = 24f,
    val borderWidthPx: Float = 0f,
    val borderColor: Int = Color.WHITE,
    val bgStart: Int = 0xFF0B1120.toInt(),
    val bgEnd: Int = 0xFF1E293B.toInt(),
    val titleColor: Int = Color.WHITE,
    val caption: String = ""
)

object CollageEngine {

    val themePresets: List<CollageThemePreset> = listOf(
        CollageThemePreset("Studio Dark", 0xFF0B1120.toInt(), 0xFF1E293B.toInt(), 0xFF38BDF8.toInt(), Color.WHITE, ""),
        CollageThemePreset("Gallery White", 0xFFF8FAFC.toInt(), 0xFFE2E8F0.toInt(), 0xFFCBD5E1.toInt(), 0xFF0F172A.toInt(), ""),
        CollageThemePreset("Warm Cream", 0xFFFFFBEB.toInt(), 0xFFFEF3C7.toInt(), 0xFFF59E0B.toInt(), 0xFF78350F.toInt(), "Memories"),
        CollageThemePreset("Neon Night", 0xFF1E1B4B.toInt(), 0xFF0F172A.toInt(), 0xFF06B6D4.toInt(), Color.WHITE, "Night Vibes"),
        CollageThemePreset("Rose Blush", 0xFFFDF2F8.toInt(), 0xFFFCE7F3.toInt(), 0xFFEC4899.toInt(), 0xFF831843.toInt(), "Forever"),
        CollageThemePreset("Ocean Teal", 0xFF0369A1.toInt(), 0xFF06B6D4.toInt(), Color.WHITE, Color.WHITE, "Travel Log")
    )

    /**
     * Returns normalized (0f..1f) cell slots for [template] and [photoCount].
     */
    fun computeSlots(template: CollageGridTemplate, photoCount: Int): List<CollageCellSlot> {
        val count = max(1, photoCount)
        return when (template) {
            CollageGridTemplate.SPLIT_VERTICAL -> listOf(
                CollageCellSlot(0f, 0f, 0.5f, 1f),
                CollageCellSlot(0.5f, 0f, 1f, 1f)
            )
            CollageGridTemplate.SPLIT_HORIZONTAL -> listOf(
                CollageCellSlot(0f, 0f, 1f, 0.5f),
                CollageCellSlot(0f, 0.5f, 1f, 1f)
            )
            CollageGridTemplate.TRIO_HERO_TOP -> listOf(
                CollageCellSlot(0f, 0f, 1f, 0.56f),
                CollageCellSlot(0f, 0.56f, 0.5f, 1f),
                CollageCellSlot(0.5f, 0.56f, 1f, 1f)
            )
            CollageGridTemplate.TRIO_HERO_LEFT -> listOf(
                CollageCellSlot(0f, 0f, 0.56f, 1f),
                CollageCellSlot(0.56f, 0f, 1f, 0.5f),
                CollageCellSlot(0.56f, 0.5f, 1f, 1f)
            )
            CollageGridTemplate.TRIO_COLUMNS -> listOf(
                CollageCellSlot(0f, 0f, 1f / 3f, 1f),
                CollageCellSlot(1f / 3f, 0f, 2f / 3f, 1f),
                CollageCellSlot(2f / 3f, 0f, 1f, 1f)
            )
            CollageGridTemplate.QUAD_GRID -> listOf(
                CollageCellSlot(0f, 0f, 0.5f, 0.5f),
                CollageCellSlot(0.5f, 0f, 1f, 0.5f),
                CollageCellSlot(0f, 0.5f, 0.5f, 1f),
                CollageCellSlot(0.5f, 0.5f, 1f, 1f)
            )
            CollageGridTemplate.QUAD_FEATURED -> listOf(
                CollageCellSlot(0f, 0f, 0.58f, 1f),
                CollageCellSlot(0.58f, 0f, 1f, 1f / 3f),
                CollageCellSlot(0.58f, 1f / 3f, 1f, 2f / 3f),
                CollageCellSlot(0.58f, 2f / 3f, 1f, 1f)
            )
            CollageGridTemplate.QUAD_MOSAIC -> listOf(
                CollageCellSlot(0f, 0f, 0.62f, 0.48f),
                CollageCellSlot(0.62f, 0f, 1f, 0.48f),
                CollageCellSlot(0f, 0.48f, 0.38f, 1f),
                CollageCellSlot(0.38f, 0.48f, 1f, 1f)
            )
            CollageGridTemplate.FIVE_GALLERY -> listOf(
                CollageCellSlot(0f, 0f, 0.5f, 0.54f),
                CollageCellSlot(0.5f, 0f, 1f, 0.54f),
                CollageCellSlot(0f, 0.54f, 1f / 3f, 1f),
                CollageCellSlot(1f / 3f, 0.54f, 2f / 3f, 1f),
                CollageCellSlot(2f / 3f, 0.54f, 1f, 1f)
            )
            CollageGridTemplate.SIX_GRID -> buildUniformGrid(cols = 3, rows = 2, count = 6)
            CollageGridTemplate.NINE_GRID -> buildUniformGrid(cols = 3, rows = 3, count = 9)
            CollageGridTemplate.AUTO_GRID -> {
                val cols = ceil(sqrt(count.toDouble())).toInt().coerceAtLeast(1)
                val rows = ceil(count.toDouble() / cols).toInt().coerceAtLeast(1)
                buildUniformGrid(cols = cols, rows = rows, count = count)
            }
        }
    }

    private fun buildUniformGrid(cols: Int, rows: Int, count: Int): List<CollageCellSlot> {
        val slots = ArrayList<CollageCellSlot>(count)
        val cw = 1f / cols
        val ch = 1f / rows
        for (idx in 0 until count) {
            val r = idx / cols
            val c = idx % cols
            slots.add(CollageCellSlot(c * cw, r * ch, (c + 1) * cw, (r + 1) * ch))
        }
        return slots
    }

    fun computePixelRects(
        slots: List<CollageCellSlot>,
        canvasW: Int,
        canvasH: Int,
        style: CollageStyleConfig
    ): List<RectF> {
        val scaleRef = min(canvasW, canvasH) / 1280f
        val margin = (style.outerMarginPx * scaleRef).coerceAtLeast(0f)
        val halfGap = (style.spacingPx * scaleRef * 0.5f).coerceAtLeast(0f)
        val topHeader = if (style.caption.isNotBlank()) (88f * scaleRef) else 0f

        val contentLeft = margin
        val contentTop = margin + topHeader
        val contentW = (canvasW - margin * 2f).coerceAtLeast(32f)
        val contentH = (canvasH - margin * 2f - topHeader).coerceAtLeast(32f)

        return slots.map { slot ->
            val rawL = contentLeft + slot.left * contentW
            val rawT = contentTop + slot.top * contentH
            val rawR = contentLeft + slot.right * contentW
            val rawB = contentTop + slot.bottom * contentH

            val insetL = if (slot.left > 0.001f) halfGap else 0f
            val insetT = if (slot.top > 0.001f) halfGap else 0f
            val insetR = if (slot.right < 0.999f) halfGap else 0f
            val insetB = if (slot.bottom < 0.999f) halfGap else 0f

            RectF(
                rawL + insetL,
                rawT + insetT,
                max(rawL + insetL + 8f, rawR - insetR),
                max(rawT + insetT + 8f, rawB - insetB)
            )
        }
    }

    /**
     * Hit-tests a normalized point (0..1, 0..1) on the collage canvas and returns the slot index, or -1.
     */
    fun hitTestSlot(
        normX: Float,
        normY: Float,
        template: CollageGridTemplate,
        photoCount: Int,
        style: CollageStyleConfig
    ): Int {
        val w = style.aspectRatio.width
        val h = style.aspectRatio.height
        val px = normX * w
        val py = normY * h
        val slots = computeSlots(template, photoCount)
        val rects = computePixelRects(slots, w, h, style)
        return rects.indexOfFirst { it.contains(px, py) }
    }

    /**
     * Renders the multi-photo collage onto an ARGB_8888 Bitmap according to [template] and [style].
     */
    fun renderCollage(
        photos: List<Bitmap>,
        template: CollageGridTemplate,
        style: CollageStyleConfig = CollageStyleConfig(),
        maxDimension: Int = 1280,
        selectedSlotIndex: Int = -1
    ): Bitmap {
        val targetRatio = style.aspectRatio
        val longest = max(targetRatio.width, targetRatio.height).toFloat()
        val downScale = min(1f, maxDimension.toFloat() / longest)
        val outW = max(64, (targetRatio.width * downScale).roundToInt())
        val outH = max(64, (targetRatio.height * downScale).roundToInt())

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // 1. Background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, outW.toFloat(), outH.toFloat(),
                style.bgStart, style.bgEnd, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), bgPaint)

        val slots = computeSlots(template, max(1, photos.size))
        val rects = computePixelRects(slots, outW, outH, style)
        val scaleRef = min(outW, outH) / 1280f
        val cornerRadius = (style.cornerRadiusPx * scaleRef).coerceAtLeast(0f)
        val borderWidth = (style.borderWidthPx * scaleRef).coerceAtLeast(0f)
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val emptyCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3364748B }

        rects.forEachIndexed { idx, rect ->
            val slot = slots[idx]
            canvas.save()
            if (slot.rotationDeg != 0f) {
                canvas.rotate(slot.rotationDeg, rect.centerX(), rect.centerY())
            }
            val clipPath = Path().apply { addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW) }

            val photo = photos.getOrNull(idx)
            if (photo != null) {
                canvas.save()
                canvas.clipPath(clipPath)
                val srcAspect = photo.width.toFloat() / photo.height.toFloat().coerceAtLeast(1f)
                val dstAspect = rect.width() / rect.height().coerceAtLeast(1f)
                val srcRect = if (srcAspect > dstAspect) {
                    val cropW = (photo.height * dstAspect).roundToInt().coerceIn(1, photo.width)
                    val left = ((photo.width - cropW) / 2).coerceAtLeast(0)
                    Rect(left, 0, left + cropW, photo.height)
                } else {
                    val cropH = (photo.width / dstAspect).roundToInt().coerceIn(1, photo.height)
                    val top = ((photo.height - cropH) / 2).coerceAtLeast(0)
                    Rect(0, top, photo.width, top + cropH)
                }
                canvas.drawBitmap(photo, srcRect, rect, bmpPaint)
                canvas.restore()
            } else {
                canvas.drawPath(clipPath, emptyCellPaint)
            }

            if (borderWidth > 0.5f) {
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = borderWidth
                    color = style.borderColor
                }
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)
            }

            if (idx == selectedSlotIndex) {
                val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = (6f * scaleRef).coerceAtLeast(3f)
                    color = 0xFF06B6D4.toInt()
                }
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, selPaint)
            }

            canvas.restore()
        }

        // Optional top title/caption
        if (style.caption.isNotBlank()) {
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.titleColor
                textSize = (42f * scaleRef).coerceAtLeast(14f)
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }
            canvas.drawText(style.caption, outW / 2f, (60f * scaleRef) + (style.outerMarginPx * scaleRef * 0.5f), tp)
        }

        return out
    }
}
