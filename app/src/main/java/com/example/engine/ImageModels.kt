package com.example.engine

import android.graphics.Color
import android.graphics.PointF
import android.graphics.RectF
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs

enum class FilterPreset(val label: String) {
    ORIGINAL("Original"),
    NATURAL("Natural"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape"),
    VINTAGE("Vintage"),
    RETRO("Retro"),
    CINEMATIC("Cinematic"),
    BW("B&W"),
    SEPIA("Sepia"),
    HDR("HDR"),
    WARM("Warm"),
    COOL("Cool"),
    MATTE("Matte"),
    DRAMATIC("Dramatic"),
    GOLDEN_HOUR("Golden"),
    NIGHT("Night"),
    FOOD("Food"),
    FILM("Film"),
    PASTEL("Pastel"),
    PRO_GRADE("Pro Grade")
}

enum class QuickColorFilter(val label: String) {
    NONE("Original"),
    GRAYSCALE("Grayscale"),
    SEPIA("Sepia"),
    HIGH_CONTRAST("High Contrast")
}

enum class ArtisticColorPreset(val label: String, val subtitle: String) {
    NONE("Original", "No grade"),
    VINTAGE("Vintage", "Warm faded film"),
    CINEMATIC("Cinematic", "Teal & amber"),
    BW_HIGH_CONTRAST("B&W High Contrast", "Dramatic mono"),
    GOLDEN_HOUR("Golden Hour", "Sunlit warmth"),
    MOODY_FILM("Moody Film", "Deep matte tones"),
    CRISP_VIVID("Crisp Vivid", "Punchy color"),
    NORDIC_COOL("Nordic Cool", "Cool cyan slate"),
    SUNSET_MATTE("Sunset Matte", "Soft rose fade")
}

data class AutoEnhanceResult(
    val adjustments: ImageAdjustments,
    val meanLuminance: Float,
    val medianLuminance: Int,
    val dynamicRangeSpan: Int,
    val meanSaturation: Float,
    val histogramBins: List<Float>
)

enum class SpecialEffectType(val label: String) {
    NONE("None"),
    GAUSSIAN_BLUR("Gaussian Blur"),
    MOTION_BLUR("Motion Blur"),
    RADIAL_BLUR("Radial Blur"),
    TILT_SHIFT("Tilt Shift"),
    BACKGROUND_BLUR("BG Blur"),
    BOKEH("Bokeh"),
    GLOW("Glow"),
    BLOOM("Bloom"),
    LIGHT_LEAK("Light Leak"),
    LENS_FLARE("Lens Flare"),
    DUOTONE("Duotone"),
    GLITCH("Glitch"),
    PIXELATE("Pixelate"),
    MOSAIC("Mosaic"),
    OIL_PAINT("Oil Paint"),
    SKETCH("Sketch"),
    CARTOON("Cartoon"),
    EMBOSS("Emboss"),
    SOLARIZE("Solarize"),
    POSTERIZE("Posterize"),
    NEGATIVE("Negative"),
    COLOUR_SPLASH("Color Splash"),
    SELECTIVE_COLOUR("Selective Color")
}

enum class SmartEnhanceMode(val label: String) {
    NONE("Off"),
    AUTO_ENHANCE("Auto Tone"),
    UPSCALE_2X("Upscale 2×"),
    RESTORE_OLD("Restore Photo"),
    COLORIZE_BW("Colorize B&W"),
    DENOISE("Smart Denoise")
}

enum class AspectRatioPreset(val label: String, val ratio: Float?) {
    FREE("Free", null),
    ORIGINAL("Original", null),
    SQUARE("1:1", 1f),
    R4_3("4:3", 4f / 3f),
    R3_2("3:2", 3f / 2f),
    R16_9("16:9", 16f / 9f),
    R9_16("9:16", 9f / 16f),
    R4_5("4:5", 4f / 5f),
    R5_4("5:4", 5f / 4f),
    R2_3("2:3", 2f / 3f),
    PASSPORT("Passport", 35f / 45f)
}

enum class BackgroundMode(val label: String) {
    ORIGINAL("Original"),
    TRANSPARENT("Transparent"),
    SOLID("Solid"),
    GRADIENT("Gradient"),
    BLUR("Blur"),
    IMAGE("Photo")
}

enum class BlendModeType(val label: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    OVERLAY("Overlay"),
    DARKEN("Darken"),
    LIGHTEN("Lighten"),
    SOFT_LIGHT("Soft Light"),
    HARD_LIGHT("Hard Light"),
    DIFFERENCE("Difference")
}

enum class LayerType(val label: String) {
    IMAGE("Image"),
    TEXT("Text"),
    STICKER("Sticker"),
    DRAWING("Drawing"),
    ADJUSTMENT("Adjustment"),
    FRAME("Frame")
}

enum class BrushToolType(val label: String) {
    PAINTBRUSH("Brush"),
    PENCIL("Pencil"),
    MARKER("Marker"),
    HIGHLIGHTER("Highlighter"),
    ERASER("Eraser"),
    OBJECT_REMOVE("Object Remove"),
    CLONE_STAMP("Clone Stamp"),
    HEALING_BRUSH("Heal Brush"),
    SMUDGE("Smudge"),
    DODGE("Dodge"),
    BURN("Burn"),
    FLOOD_FILL("Fill"),
    COLOR_PICKER("Eyedropper"),
    LINE("Line"),
    ARROW("Arrow"),
    RECTANGLE("Rectangle"),
    CIRCLE("Circle"),
    POLYGON("Polygon"),
    MASK_ERASE("Mask Erase"),
    MASK_RESTORE("Mask Restore")
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    JPEG("JPG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
    WEBP_LOSSY("WebP", "webp", "image/webp"),
    WEBP_LOSSLESS("WebP Lossless", "webp", "image/webp"),
    BMP("BMP", "bmp", "image/bmp"),
    ICO("ICO", "ico", "image/x-icon")
}

enum class ResolutionPreset(val label: String, val maxLongEdge: Int?) {
    ORIGINAL("Original", null),
    HD("HD", 1280),
    FULL_HD("Full HD", 1920),
    QHD_2K("2K", 2560),
    UHD_4K("4K", 3840),
    UHD_8K("8K", 7680),
    CUSTOM("Custom", null)
}

data class DetectedFaceData(
    val boundsNorm: RectF,
    val leftEyeNorm: PointF? = null,
    val rightEyeNorm: PointF? = null,
    val mouthNorm: PointF? = null,
    val noseNorm: PointF? = null
)

data class ImageAdjustments(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val exposure: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val gamma: Float = 0f,
    val blackPoint: Float = 0f,
    val whitePoint: Float = 0f,
    val saturation: Float = 0f,
    val vibrance: Float = 0f,
    val temperature: Float = 0f,
    val tint: Float = 0f,
    val warmth: Float = 0f,
    val whiteBalanceKelvin: Float = 0f,
    val hue: Float = 0f,
    val redBalance: Float = 0f,
    val greenBalance: Float = 0f,
    val blueBalance: Float = 0f,
    val hslHue: Float = 0f,
    val hslSat: Float = 0f,
    val hslLum: Float = 0f,
    val sharpness: Float = 0f,
    val clarity: Float = 0f,
    val structure: Float = 0f,
    val dehaze: Float = 0f,
    val noiseReduction: Float = 0f,
    val fade: Float = 0f,
    val grain: Float = 0f,
    val vignette: Float = 0f,
    val curveShadows: Float = 0f,
    val curveMidtones: Float = 0f,
    val curveHighlights: Float = 0f,
    val levelsBlack: Float = 0f,
    val levelsWhite: Float = 100f
) {
    fun isDefault(): Boolean =
        abs(brightness) < 0.01f && abs(contrast) < 0.01f && abs(exposure) < 0.01f &&
            abs(highlights) < 0.01f && abs(shadows) < 0.01f && abs(gamma) < 0.01f &&
            abs(blackPoint) < 0.01f && abs(whitePoint) < 0.01f &&
            abs(saturation) < 0.01f && abs(vibrance) < 0.01f && abs(temperature) < 0.01f &&
            abs(tint) < 0.01f && abs(warmth) < 0.01f && abs(whiteBalanceKelvin) < 0.01f &&
            abs(hue) < 0.01f && abs(redBalance) < 0.01f && abs(greenBalance) < 0.01f &&
            abs(blueBalance) < 0.01f && abs(hslHue) < 0.01f && abs(hslSat) < 0.01f &&
            abs(hslLum) < 0.01f && abs(sharpness) < 0.01f && abs(clarity) < 0.01f &&
            abs(structure) < 0.01f && abs(dehaze) < 0.01f && abs(noiseReduction) < 0.01f &&
            abs(fade) < 0.01f && abs(grain) < 0.01f && abs(vignette) < 0.01f &&
            abs(curveShadows) < 0.01f && abs(curveMidtones) < 0.01f && abs(curveHighlights) < 0.01f &&
            abs(levelsBlack) < 0.01f && abs(levelsWhite - 100f) < 0.01f

    fun toJson(): JSONObject = JSONObject().apply {
        put("brightness", brightness); put("contrast", contrast); put("exposure", exposure)
        put("highlights", highlights); put("shadows", shadows); put("gamma", gamma)
        put("blackPoint", blackPoint); put("whitePoint", whitePoint)
        put("saturation", saturation); put("vibrance", vibrance); put("temperature", temperature)
        put("tint", tint); put("warmth", warmth); put("whiteBalanceKelvin", whiteBalanceKelvin)
        put("hue", hue); put("redBalance", redBalance); put("greenBalance", greenBalance); put("blueBalance", blueBalance)
        put("hslHue", hslHue); put("hslSat", hslSat); put("hslLum", hslLum)
        put("sharpness", sharpness); put("clarity", clarity); put("structure", structure)
        put("dehaze", dehaze); put("noiseReduction", noiseReduction)
        put("fade", fade); put("grain", grain); put("vignette", vignette)
        put("curveShadows", curveShadows); put("curveMidtones", curveMidtones); put("curveHighlights", curveHighlights)
        put("levelsBlack", levelsBlack); put("levelsWhite", levelsWhite)
    }

    companion object {
        fun fromJson(j: JSONObject?): ImageAdjustments {
            if (j == null) return ImageAdjustments()
            return ImageAdjustments(
                brightness = j.optDouble("brightness", 0.0).toFloat(),
                contrast = j.optDouble("contrast", 0.0).toFloat(),
                exposure = j.optDouble("exposure", 0.0).toFloat(),
                highlights = j.optDouble("highlights", 0.0).toFloat(),
                shadows = j.optDouble("shadows", 0.0).toFloat(),
                gamma = j.optDouble("gamma", 0.0).toFloat(),
                blackPoint = j.optDouble("blackPoint", 0.0).toFloat(),
                whitePoint = j.optDouble("whitePoint", 0.0).toFloat(),
                saturation = j.optDouble("saturation", 0.0).toFloat(),
                vibrance = j.optDouble("vibrance", 0.0).toFloat(),
                temperature = j.optDouble("temperature", 0.0).toFloat(),
                tint = j.optDouble("tint", 0.0).toFloat(),
                warmth = j.optDouble("warmth", 0.0).toFloat(),
                whiteBalanceKelvin = j.optDouble("whiteBalanceKelvin", 0.0).toFloat(),
                hue = j.optDouble("hue", 0.0).toFloat(),
                redBalance = j.optDouble("redBalance", 0.0).toFloat(),
                greenBalance = j.optDouble("greenBalance", 0.0).toFloat(),
                blueBalance = j.optDouble("blueBalance", 0.0).toFloat(),
                hslHue = j.optDouble("hslHue", 0.0).toFloat(),
                hslSat = j.optDouble("hslSat", 0.0).toFloat(),
                hslLum = j.optDouble("hslLum", 0.0).toFloat(),
                sharpness = j.optDouble("sharpness", 0.0).toFloat(),
                clarity = j.optDouble("clarity", 0.0).toFloat(),
                structure = j.optDouble("structure", 0.0).toFloat(),
                dehaze = j.optDouble("dehaze", 0.0).toFloat(),
                noiseReduction = j.optDouble("noiseReduction", 0.0).toFloat(),
                fade = j.optDouble("fade", 0.0).toFloat(),
                grain = j.optDouble("grain", 0.0).toFloat(),
                vignette = j.optDouble("vignette", 0.0).toFloat(),
                curveShadows = j.optDouble("curveShadows", 0.0).toFloat(),
                curveMidtones = j.optDouble("curveMidtones", 0.0).toFloat(),
                curveHighlights = j.optDouble("curveHighlights", 0.0).toFloat(),
                levelsBlack = j.optDouble("levelsBlack", 0.0).toFloat(),
                levelsWhite = j.optDouble("levelsWhite", 100.0).toFloat()
            )
        }
    }
}

data class CropTransform(
    val aspectPreset: AspectRatioPreset = AspectRatioPreset.FREE,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val rotation90: Int = 0,
    val straightenDegrees: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val perspectiveX: Float = 0f,
    val perspectiveY: Float = 0f,
    val skewX: Float = 0f,
    val skewY: Float = 0f,
    val canvasPaddingRatio: Float = 0f,
    val canvasBgColor: Int = Color.TRANSPARENT,
    val resizeWidth: Int = 0,
    val resizeHeight: Int = 0
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("aspectPreset", aspectPreset.name)
        put("cropLeft", cropLeft); put("cropTop", cropTop); put("cropRight", cropRight); put("cropBottom", cropBottom)
        put("rotation90", rotation90); put("straightenDegrees", straightenDegrees)
        put("flipH", flipH); put("flipV", flipV)
        put("perspectiveX", perspectiveX); put("perspectiveY", perspectiveY)
        put("skewX", skewX); put("skewY", skewY)
        put("canvasPaddingRatio", canvasPaddingRatio); put("canvasBgColor", canvasBgColor)
        put("resizeWidth", resizeWidth); put("resizeHeight", resizeHeight)
    }

    companion object {
        fun fromJson(j: JSONObject?): CropTransform {
            if (j == null) return CropTransform()
            return CropTransform(
                aspectPreset = runCatching { AspectRatioPreset.valueOf(j.optString("aspectPreset", "FREE")) }.getOrDefault(AspectRatioPreset.FREE),
                cropLeft = j.optDouble("cropLeft", 0.0).toFloat(),
                cropTop = j.optDouble("cropTop", 0.0).toFloat(),
                cropRight = j.optDouble("cropRight", 1.0).toFloat(),
                cropBottom = j.optDouble("cropBottom", 1.0).toFloat(),
                rotation90 = j.optInt("rotation90", 0),
                straightenDegrees = j.optDouble("straightenDegrees", 0.0).toFloat(),
                flipH = j.optBoolean("flipH", false),
                flipV = j.optBoolean("flipV", false),
                perspectiveX = j.optDouble("perspectiveX", 0.0).toFloat(),
                perspectiveY = j.optDouble("perspectiveY", 0.0).toFloat(),
                skewX = j.optDouble("skewX", 0.0).toFloat(),
                skewY = j.optDouble("skewY", 0.0).toFloat(),
                canvasPaddingRatio = j.optDouble("canvasPaddingRatio", 0.0).toFloat(),
                canvasBgColor = j.optInt("canvasBgColor", Color.TRANSPARENT),
                resizeWidth = j.optInt("resizeWidth", 0),
                resizeHeight = j.optInt("resizeHeight", 0)
            )
        }
    }
}

data class BackgroundConfig(
    val mode: BackgroundMode = BackgroundMode.ORIGINAL,
    val solidColor: Int = Color.WHITE,
    val gradientStart: Int = 0xFF1E3A8A.toInt(),
    val gradientEnd: Int = 0xFF06B6D4.toInt(),
    val blurRadius: Float = 18f,
    val bgImagePath: String? = null,
    val edgeFeather: Float = 2f,
    val shadowOpacity: Float = 0f,
    val shadowOffsetY: Float = 0.03f,
    val foregroundScale: Float = 1f,
    val foregroundOffsetX: Float = 0f,
    val foregroundOffsetY: Float = 0f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("mode", mode.name)
        put("solidColor", solidColor); put("gradientStart", gradientStart); put("gradientEnd", gradientEnd)
        put("blurRadius", blurRadius); put("bgImagePath", bgImagePath ?: JSONObject.NULL)
        put("edgeFeather", edgeFeather); put("shadowOpacity", shadowOpacity); put("shadowOffsetY", shadowOffsetY)
        put("foregroundScale", foregroundScale); put("foregroundOffsetX", foregroundOffsetX); put("foregroundOffsetY", foregroundOffsetY)
    }

    companion object {
        fun fromJson(j: JSONObject?): BackgroundConfig {
            if (j == null) return BackgroundConfig()
            val bgPath = if (j.isNull("bgImagePath")) null else j.optString("bgImagePath").ifBlank { null }
            return BackgroundConfig(
                mode = runCatching { BackgroundMode.valueOf(j.optString("mode", "ORIGINAL")) }.getOrDefault(BackgroundMode.ORIGINAL),
                solidColor = j.optInt("solidColor", Color.WHITE),
                gradientStart = j.optInt("gradientStart", 0xFF1E3A8A.toInt()),
                gradientEnd = j.optInt("gradientEnd", 0xFF06B6D4.toInt()),
                blurRadius = j.optDouble("blurRadius", 18.0).toFloat(),
                bgImagePath = bgPath,
                edgeFeather = j.optDouble("edgeFeather", 2.0).toFloat(),
                shadowOpacity = j.optDouble("shadowOpacity", 0.0).toFloat(),
                shadowOffsetY = j.optDouble("shadowOffsetY", 0.03).toFloat(),
                foregroundScale = j.optDouble("foregroundScale", 1.0).toFloat(),
                foregroundOffsetX = j.optDouble("foregroundOffsetX", 0.0).toFloat(),
                foregroundOffsetY = j.optDouble("foregroundOffsetY", 0.0).toFloat()
            )
        }
    }
}

data class PortraitAutoAnalysis(
    val config: PortraitBeautyConfig,
    val faceDetected: Boolean,
    val faceLuminance: Float,
    val backgroundLuminance: Float,
    val skinTextureVariance: Float
)

data class PortraitBeautyConfig(
    val skinSmoothing: Float = 0f,
    val blemishRemoval: Float = 0f,
    val faceBrightness: Float = 0f,
    val darkCircleReduction: Float = 0f,
    val teethWhitening: Float = 0f,
    val eyeEnhancement: Float = 0f,
    val redEyeCorrection: Float = 0f,
    val skinToneShift: Float = 0f,
    val portraitLighting: Float = 0f,
    val portraitBlur: Float = 0f
) {
    fun isDefault(): Boolean =
        skinSmoothing < 0.01f && blemishRemoval < 0.01f && faceBrightness < 0.01f &&
            darkCircleReduction < 0.01f && teethWhitening < 0.01f && eyeEnhancement < 0.01f &&
            redEyeCorrection < 0.01f && abs(skinToneShift) < 0.01f &&
            portraitLighting < 0.01f && portraitBlur < 0.01f

    fun toJson(): JSONObject = JSONObject().apply {
        put("skinSmoothing", skinSmoothing); put("blemishRemoval", blemishRemoval)
        put("faceBrightness", faceBrightness); put("darkCircleReduction", darkCircleReduction)
        put("teethWhitening", teethWhitening); put("eyeEnhancement", eyeEnhancement)
        put("redEyeCorrection", redEyeCorrection); put("skinToneShift", skinToneShift)
        put("portraitLighting", portraitLighting); put("portraitBlur", portraitBlur)
    }

    companion object {
        fun fromJson(j: JSONObject?): PortraitBeautyConfig {
            if (j == null) return PortraitBeautyConfig()
            return PortraitBeautyConfig(
                skinSmoothing = j.optDouble("skinSmoothing", 0.0).toFloat(),
                blemishRemoval = j.optDouble("blemishRemoval", 0.0).toFloat(),
                faceBrightness = j.optDouble("faceBrightness", 0.0).toFloat(),
                darkCircleReduction = j.optDouble("darkCircleReduction", 0.0).toFloat(),
                teethWhitening = j.optDouble("teethWhitening", 0.0).toFloat(),
                eyeEnhancement = j.optDouble("eyeEnhancement", 0.0).toFloat(),
                redEyeCorrection = j.optDouble("redEyeCorrection", 0.0).toFloat(),
                skinToneShift = j.optDouble("skinToneShift", 0.0).toFloat(),
                portraitLighting = j.optDouble("portraitLighting", 0.0).toFloat(),
                portraitBlur = j.optDouble("portraitBlur", 0.0).toFloat()
            )
        }
    }
}

data class StrokePoint(val x: Float, val y: Float)

data class DrawingStroke(
    val tool: BrushToolType = BrushToolType.PAINTBRUSH,
    val points: List<StrokePoint> = emptyList(),
    val color: Int = Color.WHITE,
    val widthRatio: Float = 0.022f,
    val opacity: Float = 1f,
    val hardness: Float = 0.85f,
    val filled: Boolean = false,
    val polygonSides: Int = 5
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("tool", tool.name)
        put("color", color); put("widthRatio", widthRatio); put("opacity", opacity)
        put("hardness", hardness); put("filled", filled); put("polygonSides", polygonSides)
        put("points", JSONArray().apply {
            points.forEach { pt -> put(JSONObject().put("x", pt.x).put("y", pt.y)) }
        })
    }

    companion object {
        fun fromJson(j: JSONObject): DrawingStroke {
            val ptsArr = j.optJSONArray("points")
            val pts = buildList {
                if (ptsArr != null) {
                    for (i in 0 until ptsArr.length()) {
                        val p = ptsArr.optJSONObject(i) ?: continue
                        add(StrokePoint(p.optDouble("x", 0.0).toFloat(), p.optDouble("y", 0.0).toFloat()))
                    }
                }
            }
            return DrawingStroke(
                tool = runCatching { BrushToolType.valueOf(j.optString("tool", "PAINTBRUSH")) }.getOrDefault(BrushToolType.PAINTBRUSH),
                points = pts,
                color = j.optInt("color", Color.WHITE),
                widthRatio = j.optDouble("widthRatio", 0.022).toFloat(),
                opacity = j.optDouble("opacity", 1.0).toFloat(),
                hardness = j.optDouble("hardness", 0.85).toFloat(),
                filled = j.optBoolean("filled", false),
                polygonSides = j.optInt("polygonSides", 5)
            )
        }
    }
}

data class TextLayerStyle(
    val text: String = "Photo Studio Pro",
    val fontKey: String = "space_grotesk",
    val fontSizeRatio: Float = 0.07f,
    val color: Int = Color.WHITE,
    val gradientColor2: Int? = null,
    val bgColor: Int = Color.TRANSPARENT,
    val outlineColor: Int = Color.BLACK,
    val outlineWidth: Float = 0f,
    val shadowRadius: Float = 6f,
    val bold: Boolean = true,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val align: Int = 1,
    val letterSpacing: Float = 0f,
    val lineSpacing: Float = 1.2f,
    val curveAmount: Float = 0f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("text", text); put("fontKey", fontKey); put("fontSizeRatio", fontSizeRatio)
        put("color", color); put("gradientColor2", gradientColor2 ?: JSONObject.NULL)
        put("bgColor", bgColor); put("outlineColor", outlineColor); put("outlineWidth", outlineWidth)
        put("shadowRadius", shadowRadius); put("bold", bold); put("italic", italic); put("underline", underline)
        put("align", align); put("letterSpacing", letterSpacing); put("lineSpacing", lineSpacing); put("curveAmount", curveAmount)
    }

    companion object {
        fun fromJson(j: JSONObject?): TextLayerStyle? {
            if (j == null) return null
            return TextLayerStyle(
                text = j.optString("text", ""),
                fontKey = j.optString("fontKey", "space_grotesk"),
                fontSizeRatio = j.optDouble("fontSizeRatio", 0.07).toFloat(),
                color = j.optInt("color", Color.WHITE),
                gradientColor2 = if (j.isNull("gradientColor2")) null else j.optInt("gradientColor2"),
                bgColor = j.optInt("bgColor", Color.TRANSPARENT),
                outlineColor = j.optInt("outlineColor", Color.BLACK),
                outlineWidth = j.optDouble("outlineWidth", 0.0).toFloat(),
                shadowRadius = j.optDouble("shadowRadius", 6.0).toFloat(),
                bold = j.optBoolean("bold", true),
                italic = j.optBoolean("italic", false),
                underline = j.optBoolean("underline", false),
                align = j.optInt("align", 1),
                letterSpacing = j.optDouble("letterSpacing", 0.0).toFloat(),
                lineSpacing = j.optDouble("lineSpacing", 1.2).toFloat(),
                curveAmount = j.optDouble("curveAmount", 0.0).toFloat()
            )
        }
    }
}

data class FrameStyle(
    val borderWidthRatio: Float = 0.04f,
    val borderColor: Int = Color.WHITE,
    val cornerRadiusRatio: Float = 0f,
    val styleName: String = "Classic White"
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("borderWidthRatio", borderWidthRatio)
        put("borderColor", borderColor)
        put("cornerRadiusRatio", cornerRadiusRatio)
        put("styleName", styleName)
    }

    companion object {
        fun fromJson(j: JSONObject?): FrameStyle? {
            if (j == null) return null
            return FrameStyle(
                borderWidthRatio = j.optDouble("borderWidthRatio", 0.04).toFloat(),
                borderColor = j.optInt("borderColor", Color.WHITE),
                cornerRadiusRatio = j.optDouble("cornerRadiusRatio", 0.0).toFloat(),
                styleName = j.optString("styleName", "Classic White")
            )
        }
    }
}

data class EditorLayer(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Layer",
    val type: LayerType = LayerType.IMAGE,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val opacity: Float = 1f,
    val blendMode: BlendModeType = BlendModeType.NORMAL,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val textStyle: TextLayerStyle? = null,
    val stickerGlyph: String? = null,
    val imagePath: String? = null,
    val strokes: List<DrawingStroke> = emptyList(),
    val adjustmentDelta: ImageAdjustments? = null,
    val frameStyle: FrameStyle? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("type", type.name)
        put("visible", visible); put("locked", locked); put("opacity", opacity)
        put("blendMode", blendMode.name); put("x", x); put("y", y); put("scale", scale); put("rotation", rotation)
        textStyle?.let { put("textStyle", it.toJson()) }
        stickerGlyph?.let { put("stickerGlyph", it) }
        imagePath?.let { put("imagePath", it) }
        if (strokes.isNotEmpty()) put("strokes", JSONArray().apply { strokes.forEach { put(it.toJson()) } })
        adjustmentDelta?.let { put("adjustmentDelta", it.toJson()) }
        frameStyle?.let { put("frameStyle", it.toJson()) }
    }

    companion object {
        fun fromJson(j: JSONObject): EditorLayer {
            val sArr = j.optJSONArray("strokes")
            val strokes = buildList {
                if (sArr != null) {
                    for (i in 0 until sArr.length()) {
                        sArr.optJSONObject(i)?.let { add(DrawingStroke.fromJson(it)) }
                    }
                }
            }
            return EditorLayer(
                id = j.optString("id", UUID.randomUUID().toString()),
                name = j.optString("name", "Layer"),
                type = runCatching { LayerType.valueOf(j.optString("type", "IMAGE")) }.getOrDefault(LayerType.IMAGE),
                visible = j.optBoolean("visible", true),
                locked = j.optBoolean("locked", false),
                opacity = j.optDouble("opacity", 1.0).toFloat(),
                blendMode = runCatching { BlendModeType.valueOf(j.optString("blendMode", "NORMAL")) }.getOrDefault(BlendModeType.NORMAL),
                x = j.optDouble("x", 0.5).toFloat(),
                y = j.optDouble("y", 0.5).toFloat(),
                scale = j.optDouble("scale", 1.0).toFloat(),
                rotation = j.optDouble("rotation", 0.0).toFloat(),
                textStyle = TextLayerStyle.fromJson(j.optJSONObject("textStyle")),
                stickerGlyph = if (j.has("stickerGlyph") && !j.isNull("stickerGlyph")) j.optString("stickerGlyph") else null,
                imagePath = if (j.has("imagePath") && !j.isNull("imagePath")) j.optString("imagePath") else null,
                strokes = strokes,
                adjustmentDelta = j.optJSONObject("adjustmentDelta")?.let { ImageAdjustments.fromJson(it) },
                frameStyle = FrameStyle.fromJson(j.optJSONObject("frameStyle"))
            )
        }
    }
}

enum class WatermarkMode(val label: String) {
    NONE("Off"),
    TEXT("Text"),
    IMAGE("Image")
}

enum class WatermarkAnchor(val label: String, val defaultX: Float, val defaultY: Float) {
    TOP_LEFT("Top Left", 0.18f, 0.12f),
    TOP_CENTER("Top Center", 0.50f, 0.12f),
    TOP_RIGHT("Top Right", 0.82f, 0.12f),
    MIDDLE_LEFT("Mid Left", 0.18f, 0.50f),
    CENTER("Center", 0.50f, 0.50f),
    MIDDLE_RIGHT("Mid Right", 0.82f, 0.50f),
    BOTTOM_LEFT("Bottom Left", 0.18f, 0.88f),
    BOTTOM_CENTER("Bottom Center", 0.50f, 0.88f),
    BOTTOM_RIGHT("Bottom Right", 0.82f, 0.88f),
    CUSTOM("Custom", 0.50f, 0.50f)
}

data class WatermarkConfig(
    val mode: WatermarkMode = WatermarkMode.NONE,
    val text: String = "© Rongtuli",
    val fontKey: String = "space_grotesk",
    val textColor: Int = Color.WHITE,
    val bold: Boolean = true,
    val shadowEnabled: Boolean = true,
    val badgeBackground: Boolean = false,
    val imagePath: String? = null,
    val opacity: Float = 0.65f,       // 0.05..1.0
    val scale: Float = 1.0f,          // 0.25..2.0
    val rotation: Float = 0f,         // -45..45 degrees
    val anchor: WatermarkAnchor = WatermarkAnchor.BOTTOM_RIGHT,
    val posX: Float = WatermarkAnchor.BOTTOM_RIGHT.defaultX, // 0.05..0.95
    val posY: Float = WatermarkAnchor.BOTTOM_RIGHT.defaultY, // 0.05..0.95
    val tiled: Boolean = false
) {
    fun isActive(): Boolean = when (mode) {
        WatermarkMode.NONE -> false
        WatermarkMode.TEXT -> text.isNotBlank()
        WatermarkMode.IMAGE -> !imagePath.isNullOrBlank()
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("mode", mode.name)
        put("text", text)
        put("fontKey", fontKey)
        put("textColor", textColor)
        put("bold", bold)
        put("shadowEnabled", shadowEnabled)
        put("badgeBackground", badgeBackground)
        if (imagePath != null) put("imagePath", imagePath)
        put("opacity", opacity)
        put("scale", scale)
        put("rotation", rotation)
        put("anchor", anchor.name)
        put("posX", posX)
        put("posY", posY)
        put("tiled", tiled)
    }

    companion object {
        const val BUNDLED_ICON_KEY = "__bundled_rongtuli_icon__"

        fun fromJson(j: JSONObject?): WatermarkConfig = if (j == null) WatermarkConfig() else WatermarkConfig(
            mode = runCatching { WatermarkMode.valueOf(j.optString("mode", "NONE")) }.getOrDefault(WatermarkMode.NONE),
            text = j.optString("text", "© Rongtuli"),
            fontKey = j.optString("fontKey", "space_grotesk"),
            textColor = j.optInt("textColor", Color.WHITE),
            bold = j.optBoolean("bold", true),
            shadowEnabled = j.optBoolean("shadowEnabled", true),
            badgeBackground = j.optBoolean("badgeBackground", false),
            imagePath = if (j.has("imagePath") && !j.isNull("imagePath")) j.optString("imagePath") else null,
            opacity = j.optDouble("opacity", 0.65).toFloat().coerceIn(0.05f, 1f),
            scale = j.optDouble("scale", 1.0).toFloat().coerceIn(0.25f, 2f),
            rotation = j.optDouble("rotation", 0.0).toFloat().coerceIn(-45f, 45f),
            anchor = runCatching { WatermarkAnchor.valueOf(j.optString("anchor", "BOTTOM_RIGHT")) }.getOrDefault(WatermarkAnchor.BOTTOM_RIGHT),
            posX = j.optDouble("posX", WatermarkAnchor.BOTTOM_RIGHT.defaultX.toDouble()).toFloat().coerceIn(0.05f, 0.95f),
            posY = j.optDouble("posY", WatermarkAnchor.BOTTOM_RIGHT.defaultY.toDouble()).toFloat().coerceIn(0.05f, 0.95f),
            tiled = j.optBoolean("tiled", false)
        )
    }
}

data class EditorDocument(
    val projectId: String = UUID.randomUUID().toString(),
    val projectName: String = "Untitled Edit",
    val sourceImagePath: String = "",
    val adjustments: ImageAdjustments = ImageAdjustments(),
    val filter: FilterPreset = FilterPreset.ORIGINAL,
    val filterIntensity: Float = 1f,
    val quickColorFilter: QuickColorFilter = QuickColorFilter.NONE,
    val quickFilterIntensity: Float = 1f,
    val artisticPreset: ArtisticColorPreset = ArtisticColorPreset.NONE,
    val artisticPresetIntensity: Float = 1f,
    val specialEffect: SpecialEffectType = SpecialEffectType.NONE,
    val effectIntensity: Float = 0.65f,
    val selectiveHueTarget: Float = 0f,
    val smartEnhance: SmartEnhanceMode = SmartEnhanceMode.NONE,
    val cropTransform: CropTransform = CropTransform(),
    val background: BackgroundConfig = BackgroundConfig(),
    val portrait: PortraitBeautyConfig = PortraitBeautyConfig(),
    val watermark: WatermarkConfig = WatermarkConfig(),
    val maskStrokes: List<DrawingStroke> = emptyList(),
    val objectRemovalStrokes: List<DrawingStroke> = emptyList(),
    val layers: List<EditorLayer> = listOf(
        EditorLayer(id = "base_image", name = "Original Image", type = LayerType.IMAGE)
    )
) {
    fun toJsonString(): String = JSONObject().apply {
        put("projectId", projectId)
        put("projectName", projectName)
        put("sourceImagePath", sourceImagePath)
        put("adjustments", adjustments.toJson())
        put("filter", filter.name)
        put("filterIntensity", filterIntensity)
        put("quickColorFilter", quickColorFilter.name)
        put("quickFilterIntensity", quickFilterIntensity)
        put("artisticPreset", artisticPreset.name)
        put("artisticPresetIntensity", artisticPresetIntensity)
        put("specialEffect", specialEffect.name)
        put("effectIntensity", effectIntensity)
        put("selectiveHueTarget", selectiveHueTarget)
        put("smartEnhance", smartEnhance.name)
        put("cropTransform", cropTransform.toJson())
        put("background", background.toJson())
        put("portrait", portrait.toJson())
        put("watermark", watermark.toJson())
        put("maskStrokes", JSONArray().apply { maskStrokes.forEach { put(it.toJson()) } })
        put("objectRemovalStrokes", JSONArray().apply { objectRemovalStrokes.forEach { put(it.toJson()) } })
        put("layers", JSONArray().apply { layers.forEach { put(it.toJson()) } })
    }.toString()

    companion object {
        fun fromJsonString(jsonStr: String): EditorDocument = runCatching {
            val j = JSONObject(jsonStr)
            val maskList = buildList {
                val arr = j.optJSONArray("maskStrokes")
                if (arr != null) for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { add(DrawingStroke.fromJson(it)) }
            }
            val objList = buildList {
                val arr = j.optJSONArray("objectRemovalStrokes")
                if (arr != null) for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { add(DrawingStroke.fromJson(it)) }
            }
            val layerList = buildList {
                val arr = j.optJSONArray("layers")
                if (arr != null) for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { add(EditorLayer.fromJson(it)) }
            }.ifEmpty { listOf(EditorLayer(id = "base_image", name = "Original Image", type = LayerType.IMAGE)) }

            EditorDocument(
                projectId = j.optString("projectId", UUID.randomUUID().toString()),
                projectName = j.optString("projectName", "Untitled Edit"),
                sourceImagePath = j.optString("sourceImagePath", ""),
                adjustments = ImageAdjustments.fromJson(j.optJSONObject("adjustments")),
                filter = runCatching { FilterPreset.valueOf(j.optString("filter", "ORIGINAL")) }.getOrDefault(FilterPreset.ORIGINAL),
                filterIntensity = j.optDouble("filterIntensity", 1.0).toFloat(),
                quickColorFilter = runCatching { QuickColorFilter.valueOf(j.optString("quickColorFilter", "NONE")) }.getOrDefault(QuickColorFilter.NONE),
                quickFilterIntensity = j.optDouble("quickFilterIntensity", 1.0).toFloat(),
                artisticPreset = runCatching { ArtisticColorPreset.valueOf(j.optString("artisticPreset", "NONE")) }.getOrDefault(ArtisticColorPreset.NONE),
                artisticPresetIntensity = j.optDouble("artisticPresetIntensity", 1.0).toFloat().coerceIn(0f, 1f),
                specialEffect = runCatching { SpecialEffectType.valueOf(j.optString("specialEffect", "NONE")) }.getOrDefault(SpecialEffectType.NONE),
                effectIntensity = j.optDouble("effectIntensity", 0.65).toFloat(),
                selectiveHueTarget = j.optDouble("selectiveHueTarget", 0.0).toFloat(),
                smartEnhance = runCatching { SmartEnhanceMode.valueOf(j.optString("smartEnhance", "NONE")) }.getOrDefault(SmartEnhanceMode.NONE),
                cropTransform = CropTransform.fromJson(j.optJSONObject("cropTransform")),
                background = BackgroundConfig.fromJson(j.optJSONObject("background")),
                portrait = PortraitBeautyConfig.fromJson(j.optJSONObject("portrait")),
                watermark = WatermarkConfig.fromJson(j.optJSONObject("watermark")),
                maskStrokes = maskList,
                objectRemovalStrokes = objList,
                layers = layerList
            )
        }.getOrElse { EditorDocument() }
    }
}
