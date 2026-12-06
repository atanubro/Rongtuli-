package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import android.graphics.RectF
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import com.example.engine.ArtisticColorPreset
import com.example.engine.AspectRatioPreset
import com.example.engine.BackgroundConfig
import com.example.engine.BackgroundMode
import com.example.engine.BatchOperationConfig
import com.example.engine.BatchProcessor
import com.example.engine.BlendModeType
import com.example.engine.BrushToolType
import com.example.engine.CollageAspectRatio
import com.example.engine.CollageEngine
import com.example.engine.CollageGridTemplate
import com.example.engine.CollageStyleConfig
import com.example.engine.CropTransform
import com.example.engine.DetectedFaceData
import com.example.engine.DrawingStroke
import com.example.engine.EditorDocument
import com.example.engine.EditorLayer
import com.example.engine.ExifMetadataExtractor
import com.example.engine.ExportFormat
import com.example.engine.ExportOptions
import com.example.engine.FilterPreset
import com.example.engine.ImageAdjustments
import com.example.engine.ImageCodecManager
import com.example.engine.ImageEffectsProcessor
import com.example.engine.ImageProcessor
import com.example.engine.LayerType
import com.example.engine.QuickColorFilter
import com.example.engine.ResolutionPreset
import com.example.engine.SpecialEffectType
import com.example.engine.StrokePoint
import com.example.engine.TextLayerStyle
import com.example.engine.WatermarkAnchor
import com.example.engine.WatermarkConfig
import com.example.engine.WatermarkMode
import com.example.ui.UndoRedoStackManager
import com.example.ui.editor.ComposeColorMatrixSuite
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhotoStudioProTest {

    private fun createTestBitmap(w: Int = 64, h: Int = 64): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val r = (x * 4).coerceAtMost(255)
                val g = (y * 4).coerceAtMost(255)
                val b = ((x + y) * 2).coerceAtMost(255)
                bmp.setPixel(x, y, Color.argb(255, r, g, b))
            }
        }
        return bmp
    }

    @Test
    fun appNameMatchesRongtuli() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Rongtuli (রঙতুলি)", context.getString(R.string.app_name))
    }

    @Test
    fun editorDocumentJsonRoundTripPreservesAllState() {
        val original = EditorDocument(
            projectId = "proj-123",
            projectName = "Editorial Shoot",
            sourceImagePath = "/tmp/src.png",
            adjustments = ImageAdjustments(brightness = 24f, contrast = 15f, exposure = -10f, vignette = 35f),
            filter = FilterPreset.CINEMATIC,
            filterIntensity = 0.8f,
            specialEffect = SpecialEffectType.DUOTONE,
            effectIntensity = 0.5f,
            cropTransform = CropTransform(rotation90 = 90, flipH = true, straightenDegrees = 5f),
            background = BackgroundConfig(mode = BackgroundMode.GRADIENT, edgeFeather = 4f),
            layers = listOf(
                EditorLayer(id = "base_image", name = "Original Image", type = LayerType.IMAGE),
                EditorLayer(
                    id = "txt_1",
                    name = "Title",
                    type = LayerType.TEXT,
                    opacity = 0.9f,
                    blendMode = BlendModeType.OVERLAY,
                    textStyle = TextLayerStyle(text = "नमस्ते বাংলা Pro", fontKey = "space_grotesk", bold = true)
                )
            )
        )
        val restored = EditorDocument.fromJsonString(original.toJsonString())
        assertEquals(original.projectId, restored.projectId)
        assertEquals(original.projectName, restored.projectName)
        assertEquals(original.adjustments.brightness, restored.adjustments.brightness, 0.01f)
        assertEquals(original.filter, restored.filter)
        assertEquals(original.specialEffect, restored.specialEffect)
        assertEquals(original.cropTransform.rotation90, restored.cropTransform.rotation90)
        assertEquals(original.background.mode, restored.background.mode)
        assertEquals(2, restored.layers.size)
        assertEquals("नमस्ते বাংলা Pro", restored.layers[1].textStyle?.text)
        assertEquals(BlendModeType.OVERLAY, restored.layers[1].blendMode)
    }

    @Test
    fun imageProcessorAdjustmentsAndFiltersModifyPixels() {
        val src = createTestBitmap(48, 48)
        val bw = ImageProcessor.applyAdjustmentsAndFilter(src, ImageAdjustments(), FilterPreset.BW, 1f)
        val p = bw.getPixel(30, 10)
        assertEquals(Color.red(p), Color.green(p))
        assertEquals(Color.green(p), Color.blue(p))

        val auto = ImageProcessor.computeAutoEnhance(src)
        assertTrue(auto.vibrance > 0f)
        bw.recycle()
        src.recycle()
    }

    @Test
    fun imageProcessorGeometryRotatesAndCrops() {
        val src = createTestBitmap(80, 40)
        val rotated = ImageProcessor.applyGeometry(src, CropTransform(rotation90 = 90))
        assertEquals(40, rotated.width)
        assertEquals(80, rotated.height)
        rotated.recycle()

        val cropped = ImageProcessor.applyGeometry(src, CropTransform(cropLeft = 0.25f, cropRight = 0.75f))
        assertEquals(40, cropped.width)
        assertEquals(40, cropped.height)
        cropped.recycle()
        src.recycle()
    }

    @Test
    fun specialEffectsAndObjectInpaintingProduceValidBitmaps() {
        val src = createTestBitmap(48, 48)
        val neg = ImageEffectsProcessor.applySpecialEffect(src, SpecialEffectType.NEGATIVE, 1f)
        val origC = src.getPixel(10, 10)
        val negC = neg.getPixel(10, 10)
        assertEquals(255 - Color.red(origC), Color.red(negC))
        neg.recycle()

        val stroke = DrawingStroke(
            tool = BrushToolType.OBJECT_REMOVE,
            points = listOf(StrokePoint(0.4f, 0.5f), StrokePoint(0.6f, 0.5f)),
            widthRatio = 0.1f
        )
        val inpainted = ImageEffectsProcessor.applyObjectRemovalInpaint(src, listOf(stroke))
        assertEquals(src.width, inpainted.width)
        assertEquals(src.height, inpainted.height)
        inpainted.recycle()
        src.recycle()
    }

    @Test
    fun codecManagerEncodesBmpIcoPngAndJpegValidHeaders() {
        val src = createTestBitmap(32, 32)
        val bmpBytes = ImageCodecManager.encodeToBytes(src, ExportFormat.BMP, 100)
        assertTrue(bmpBytes.size > 54)
        assertEquals('B'.code.toByte(), bmpBytes[0])
        assertEquals('M'.code.toByte(), bmpBytes[1])

        val icoBytes = ImageCodecManager.encodeToBytes(src, ExportFormat.ICO, 100)
        assertTrue(icoBytes.size > 22)
        assertEquals(0.toByte(), icoBytes[0])
        assertEquals(1.toByte(), icoBytes[2]) // ICONDIR type = 1

        val jpgBytes = ImageCodecManager.encodeToBytes(src, ExportFormat.JPEG, 85, targetMaxKb = 50)
        assertTrue(jpgBytes.isNotEmpty())
        assertNotEquals(0, jpgBytes.size)
        src.recycle()
    }

    @Test
    fun composeColorMatrixSuiteAppliesGrayscaleSepiaAndHighContrast() {
        val grayMat = ComposeColorMatrixSuite.buildMatrixValues(QuickColorFilter.GRAYSCALE, 1f)
        assertEquals(20, grayMat.size)
        val sepiaMat = ComposeColorMatrixSuite.buildMatrixValues(QuickColorFilter.SEPIA, 1f)
        assertEquals(0.393f, sepiaMat[0], 0.001f)
        val halfContrast = ComposeColorMatrixSuite.buildMatrixValues(QuickColorFilter.HIGH_CONTRAST, 0.5f)
        assertEquals(1.275f, halfContrast[0], 0.01f)

        val src = createTestBitmap(40, 40)
        val grayBmp = ImageProcessor.applyQuickColorFilter(src, QuickColorFilter.GRAYSCALE, 1f)
        val gp = grayBmp.getPixel(30, 8)
        assertTrue(kotlin.math.abs(Color.red(gp) - Color.green(gp)) <= 2)
        assertTrue(kotlin.math.abs(Color.green(gp) - Color.blue(gp)) <= 2)
        grayBmp.recycle()

        val sepiaBmp = ImageProcessor.applyQuickColorFilter(src, QuickColorFilter.SEPIA, 1f)
        val sp = sepiaBmp.getPixel(30, 20)
        assertTrue(Color.red(sp) >= Color.blue(sp))
        sepiaBmp.recycle()

        val hcBmp = ImageProcessor.applyQuickColorFilter(src, QuickColorFilter.HIGH_CONTRAST, 1f)
        assertEquals(src.width, hcBmp.width)
        assertEquals(src.height, hcBmp.height)
        hcBmp.recycle()

        val doc = EditorDocument(
            quickColorFilter = QuickColorFilter.SEPIA,
            quickFilterIntensity = 0.75f,
            cropTransform = CropTransform(cropLeft = 0.1f, cropTop = 0.2f, cropRight = 0.8f, cropBottom = 0.9f)
        )
        val restored = EditorDocument.fromJsonString(doc.toJsonString())
        assertEquals(QuickColorFilter.SEPIA, restored.quickColorFilter)
        assertEquals(0.75f, restored.quickFilterIntensity, 0.001f)
        assertEquals(0.1f, restored.cropTransform.cropLeft, 0.001f)
        assertEquals(0.9f, restored.cropTransform.cropBottom, 0.001f)
        src.recycle()
    }

    @Test
    fun undoRedoStackManagerTracksRevertsCoalescesAndJumpsHistory() {
        val base = EditorDocument(projectName = "Session")
        val manager = UndoRedoStackManager(initialSnapshot = base, initialLabel = "Original")

        assertFalse(manager.state.value.canUndo)
        assertFalse(manager.state.value.canRedo)

        // 1. Apply crop
        val cropped = base.copy(cropTransform = CropTransform(cropLeft = 0.1f, cropRight = 0.9f))
        assertTrue(manager.record(cropped, label = "Crop (Free)", nowMs = 1000L))
        assertEquals(1, manager.state.value.undoCount)
        assertEquals("Crop (Free)", manager.state.value.current.label)

        // 2. Apply ColorMatrix filter
        val filtered = cropped.copy(quickColorFilter = QuickColorFilter.SEPIA)
        assertTrue(manager.record(filtered, label = "Filter: Sepia", nowMs = 2000L))
        assertEquals(2, manager.state.value.undoCount)
        assertEquals(QuickColorFilter.SEPIA, manager.state.value.current.snapshot.quickColorFilter)

        // 3. Coalesce rapid slider drags within window into a single stack entry
        val adj1 = filtered.copy(adjustments = ImageAdjustments(brightness = 10f))
        val adj2 = filtered.copy(adjustments = ImageAdjustments(brightness = 25f))
        manager.record(adj1, label = "Tone & Color Adjust", coalesceKey = "adjustments", nowMs = 3000L)
        manager.record(adj2, label = "Tone & Color Adjust", coalesceKey = "adjustments", nowMs = 3200L)
        assertEquals(3, manager.state.value.undoCount)
        assertEquals(25f, manager.state.value.current.snapshot.adjustments.brightness, 0.01f)

        // 4. Undo twice -> back to cropped state without Sepia
        val undone1 = manager.undo()
        assertEquals("Tone & Color Adjust", undone1?.label)
        val undone2 = manager.undo()
        assertEquals("Filter: Sepia", undone2?.label)
        assertEquals(QuickColorFilter.NONE, manager.state.value.current.snapshot.quickColorFilter)
        assertEquals(2, manager.state.value.redoCount)

        // 5. Redo restores Sepia filter
        val redone = manager.redo()
        assertEquals("Filter: Sepia", redone?.label)
        assertEquals(QuickColorFilter.SEPIA, manager.state.value.current.snapshot.quickColorFilter)

        // 6. Jump directly back to Original (index 0)
        val jumped = manager.jumpToIndex(0)
        assertEquals("Original", jumped?.label)
        assertFalse(manager.state.value.canUndo)
        assertEquals(3, manager.state.value.redoCount)

        // 7. New edit after undo clears redo branch
        val newBranch = base.copy(quickColorFilter = QuickColorFilter.GRAYSCALE)
        manager.record(newBranch, label = "Filter: Grayscale", nowMs = 5000L)
        assertFalse(manager.state.value.canRedo)
        assertEquals(1, manager.state.value.undoCount)
        assertEquals(QuickColorFilter.GRAYSCALE, manager.state.value.current.snapshot.quickColorFilter)
    }

    @Test
    fun batchProcessorAppliesUniformFilterCropAndRotationToMultipleBitmaps() {
        val inputs = listOf(createTestBitmap(80, 40), createTestBitmap(60, 100))
        val config = BatchOperationConfig(
            quickColorFilter = QuickColorFilter.GRAYSCALE,
            quickFilterIntensity = 1f,
            cropAspect = AspectRatioPreset.SQUARE,
            rotation90 = 90,
            autoEnhance = true,
            watermarkText = "© Studio"
        )

        val outputs = inputs.map { bmp -> BatchProcessor.processBitmap(bmp, config) }
        outputs.forEach { out ->
            // 1:1 center crop + 90 deg rotation preserves square dimensions
            assertEquals(out.width, out.height)
            // Grayscale filter ensures R == G == B on image pixels (check top-left away from bottom-right watermark)
            val px = out.getPixel(4, 4)
            assertTrue(kotlin.math.abs(Color.red(px) - Color.green(px)) <= 2)
            assertTrue(kotlin.math.abs(Color.green(px) - Color.blue(px)) <= 2)
            out.recycle()
        }
        inputs.forEach { it.recycle() }
    }

    @Test
    fun exifMetadataExtractorParsesCameraLensDateAndExposure() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val src = createTestBitmap(64, 48)
        val tempJpeg = File(context.cacheDir, "exif_test_sample.jpg")
        val jpegBytes = ImageCodecManager.encodeToBytes(src, ExportFormat.JPEG, 92)
        FileOutputStream(tempJpeg).use { it.write(jpegBytes) }

        val exif = ExifInterface(tempJpeg.absolutePath)
        exif.setAttribute(ExifInterface.TAG_MAKE, "Fujifilm")
        exif.setAttribute(ExifInterface.TAG_MODEL, "X-T5")
        exif.setAttribute(ExifInterface.TAG_LENS_MODEL, "XF 23mm f/1.4 R LM WR")
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:11:18 17:42:10")
        exif.setAttribute(ExifInterface.TAG_FOCAL_LENGTH, "230/10")
        exif.setAttribute(ExifInterface.TAG_F_NUMBER, "1.4")
        exif.setAttribute(ExifInterface.TAG_EXPOSURE_TIME, "0.004")
        exif.setAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, "160")
        exif.saveAttributes()

        val extracted = runBlocking { ExifMetadataExtractor.extractFromFile(tempJpeg, 64, 48) }
        assertTrue(extracted.hasCameraExif)
        assertEquals("Fujifilm X-T5", extracted.cameraDisplayName)
        assertEquals("XF 23mm f/1.4 R LM WR", extracted.lensDisplayName)
        assertEquals("2026-11-18 17:42:10", extracted.dateTaken)
        assertEquals("23.0 mm", extracted.focalLength)
        assertEquals("f/1.4", extracted.aperture)
        assertEquals("1/250 s", extracted.shutterSpeed)
        assertEquals("ISO 160", extracted.iso)

        tempJpeg.delete()
        src.recycle()
    }

    @Test
    fun exportOptionsAppliesResolutionScaleAndFullZeroToHundredJpegQuality() {
        val src = createTestBitmap(100, 80)

        val halfScaled = ImageCodecManager.applyExportResolution(
            src,
            ExportOptions(resolutionPreset = ResolutionPreset.ORIGINAL, resolutionScale = 0.5f)
        )
        assertEquals(50, halfScaled.width)
        assertEquals(40, halfScaled.height)
        halfScaled.recycle()

        val upScaled = ImageCodecManager.applyExportResolution(
            src,
            ExportOptions(resolutionPreset = ResolutionPreset.ORIGINAL, resolutionScale = 1.5f)
        )
        assertEquals(150, upScaled.width)
        assertEquals(120, upScaled.height)
        upScaled.recycle()

        val q0 = ImageCodecManager.encodeToBytes(src, ExportFormat.JPEG, quality = 0)
        val q100 = ImageCodecManager.encodeToBytes(src, ExportFormat.JPEG, quality = 100)
        assertTrue(q0.isNotEmpty())
        assertTrue(q100.isNotEmpty())
        assertTrue(q100.size >= q0.size)
        src.recycle()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun watermarkConfigRendersTextAndImageWithOpacityPositionAndJsonRoundTrip() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. JSON round-trip for WatermarkConfig inside EditorDocument
        val wmCfg = WatermarkConfig(
            mode = WatermarkMode.TEXT,
            text = "© Atanu Studio",
            fontKey = "playfair",
            textColor = Color.YELLOW,
            bold = true,
            shadowEnabled = true,
            badgeBackground = true,
            opacity = 0.72f,
            scale = 1.25f,
            rotation = -15f,
            anchor = WatermarkAnchor.TOP_LEFT,
            posX = 0.22f,
            posY = 0.18f,
            tiled = false
        )
        val docWithWm = EditorDocument(projectName = "Watermarked", watermark = wmCfg)
        val restored = EditorDocument.fromJsonString(docWithWm.toJsonString())
        assertEquals(WatermarkMode.TEXT, restored.watermark.mode)
        assertEquals("© Atanu Studio", restored.watermark.text)
        assertEquals("playfair", restored.watermark.fontKey)
        assertEquals(0.72f, restored.watermark.opacity, 0.001f)
        assertEquals(1.25f, restored.watermark.scale, 0.001f)
        assertEquals(-15f, restored.watermark.rotation, 0.01f)
        assertEquals(WatermarkAnchor.TOP_LEFT, restored.watermark.anchor)
        assertEquals(0.22f, restored.watermark.posX, 0.001f)
        assertEquals(0.18f, restored.watermark.posY, 0.001f)
        assertTrue(restored.watermark.badgeBackground)

        // 2. Render text watermark (single + tiled) without errors
        val baseDark = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(20, 30, 40)) }
        val textRendered = ImageProcessor.renderDocument(context, baseDark, docWithWm, maxDimension = 120)
        assertEquals(120, textRendered.width)
        assertEquals(120, textRendered.height)
        val tiledRendered = ImageProcessor.renderDocument(
            context,
            baseDark,
            docWithWm.copy(watermark = wmCfg.copy(tiled = true)),
            maxDimension = 120
        )
        assertEquals(120, tiledRendered.width)

        // 3. Render Image watermark with adjustable opacity and position
        val logoFile = File(context.cacheDir, "test_wm_logo.png")
        val redLogo = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        FileOutputStream(logoFile).use { redLogo.compress(Bitmap.CompressFormat.PNG, 100, it) }
        redLogo.recycle()

        val highOpacityTopLeft = EditorDocument(
            watermark = WatermarkConfig(
                mode = WatermarkMode.IMAGE,
                imagePath = logoFile.absolutePath,
                opacity = 0.9f,
                scale = 1.0f,
                anchor = WatermarkAnchor.TOP_LEFT,
                posX = 0.2f,
                posY = 0.2f
            )
        )
        val lowOpacityTopLeft = highOpacityTopLeft.copy(
            watermark = highOpacityTopLeft.watermark.copy(opacity = 0.25f)
        )
        val bottomRightWm = highOpacityTopLeft.copy(
            watermark = highOpacityTopLeft.watermark.copy(
                anchor = WatermarkAnchor.BOTTOM_RIGHT,
                posX = 0.8f,
                posY = 0.8f
            )
        )

        val imgHigh = ImageProcessor.renderDocument(context, baseDark, highOpacityTopLeft, maxDimension = 120)
        val imgLow = ImageProcessor.renderDocument(context, baseDark, lowOpacityTopLeft, maxDimension = 120)
        val imgBR = ImageProcessor.renderDocument(context, baseDark, bottomRightWm, maxDimension = 120)

        // Top-left (24, 24) should be strongly tinted red at high opacity and noticeably redder than at low opacity
        val highTopLeftR = Color.red(imgHigh.getPixel(24, 24))
        val lowTopLeftR = Color.red(imgLow.getPixel(24, 24))
        val brTopLeftR = Color.red(imgBR.getPixel(24, 24))
        val brBottomRightR = Color.red(imgBR.getPixel(96, 96))

        assertTrue("High opacity watermark should increase red channel at top-left", highTopLeftR > lowTopLeftR)
        assertTrue("Low opacity watermark should still tint top-left above base", lowTopLeftR > 25)
        assertEquals("Moving watermark to bottom-right leaves top-left unchanged", 20, brTopLeftR)
        assertTrue("Bottom-right watermark should tint bottom-right pixel", brBottomRightR > 150)

        logoFile.delete()
        imgHigh.recycle()
        imgLow.recycle()
        imgBR.recycle()
        textRendered.recycle()
        tiledRendered.recycle()
        baseDark.recycle()
    }

    @Test
    fun visualHistoryWorkflowProducesStepThumbnailsAndJumpsToAnyPoint() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val src = createTestBitmap(100, 60)

        val baseDoc = EditorDocument(projectName = "Workflow")
        val manager = UndoRedoStackManager(initialSnapshot = baseDoc, initialLabel = "Original")

        val grayDoc = baseDoc.copy(quickColorFilter = QuickColorFilter.GRAYSCALE)
        manager.record(grayDoc, label = "Filter: Grayscale", nowMs = 1000L)

        val croppedDoc = grayDoc.copy(
            cropTransform = CropTransform(cropLeft = 0.2f, cropTop = 0f, cropRight = 0.8f, cropBottom = 1f)
        )
        manager.record(croppedDoc, label = "Crop (1:1)", nowMs = 2000L)

        val wmDoc = croppedDoc.copy(
            watermark = WatermarkConfig(mode = WatermarkMode.TEXT, text = "© Rongtuli", opacity = 0.8f)
        )
        manager.record(wmDoc, label = "Watermark: Text", nowMs = 3000L)

        val timeline = manager.state.value.timeline
        assertEquals(4, timeline.size)

        // Generate visual thumbnail for every step in the timeline (mirrors StudioViewModel.scheduleHistoryThumbnailSync)
        val thumbs = timeline.associate { entry ->
            entry.id to ImageProcessor.renderDocument(
                context = context,
                originalSource = src,
                doc = entry.snapshot,
                maxDimension = 120,
                bakeQuickColorFilter = true
            )
        }
        assertEquals(4, thumbs.size)

        // Verify Step 0 (Original) keeps 100x60 aspect and full color
        val t0 = thumbs.getValue(timeline[0].id)
        assertEquals(100, t0.width)
        assertEquals(60, t0.height)

        // Verify Step 1 (Grayscale) baked grayscale into its visual thumbnail
        val t1 = thumbs.getValue(timeline[1].id)
        val gPx = t1.getPixel(50, 20)
        assertTrue(kotlin.math.abs(Color.red(gPx) - Color.green(gPx)) <= 2)
        assertTrue(kotlin.math.abs(Color.green(gPx) - Color.blue(gPx)) <= 2)

        // Verify Step 2 (Crop) reflects cropped 60x60 square geometry in its visual thumbnail
        val t2 = thumbs.getValue(timeline[2].id)
        assertEquals(60, t2.width)
        assertEquals(60, t2.height)

        // Jump directly back to Step 1 (Filter: Grayscale) and verify state matches
        val restoredStep1 = manager.jumpToIndex(1)
        assertEquals("Filter: Grayscale", restoredStep1?.label)
        assertEquals(QuickColorFilter.GRAYSCALE, manager.state.value.current.snapshot.quickColorFilter)
        assertEquals(WatermarkMode.NONE, manager.state.value.current.snapshot.watermark.mode)
        assertEquals(0f, manager.state.value.current.snapshot.cropTransform.cropLeft, 0.001f)

        // Jump forward to Step 3 (Watermark: Text) and verify watermark restored
        val restoredStep3 = manager.jumpToIndex(3)
        assertEquals("Watermark: Text", restoredStep3?.label)
        assertEquals(WatermarkMode.TEXT, manager.state.value.current.snapshot.watermark.mode)

        thumbs.values.forEach { it.recycle() }
        src.recycle()
    }

    @Test
    fun artisticColorPresetsComposeColorMatricesAndJsonRoundTrip() {
        val src = createTestBitmap(48, 48)

        // Verify Compose ColorMatrix combinations for Vintage, Cinematic, and B&W High Contrast
        val vintageMat = ComposeColorMatrixSuite.buildPresetMatrixValues(ArtisticColorPreset.VINTAGE, 1f)
        val cinemaMat = ComposeColorMatrixSuite.buildPresetMatrixValues(ArtisticColorPreset.CINEMATIC, 1f)
        val bwHcMat = ComposeColorMatrixSuite.buildPresetMatrixValues(ArtisticColorPreset.BW_HIGH_CONTRAST, 1f)
        assertEquals(20, vintageMat.size)
        assertEquals(20, cinemaMat.size)
        assertEquals(20, bwHcMat.size)
        assertTrue(ComposeColorMatrixSuite.buildPresetColorFilter(ArtisticColorPreset.VINTAGE, 0.8f) != null)
        assertTrue(ComposeColorMatrixSuite.buildPresetColorFilter(ArtisticColorPreset.NONE, 1f) == null)

        // B&W High Contrast produces monochrome pixels (R == G == B)
        val bwBmp = ImageProcessor.applyArtisticPreset(src, ArtisticColorPreset.BW_HIGH_CONTRAST, 1f)
        val bwPx = bwBmp.getPixel(36, 12)
        assertTrue(kotlin.math.abs(Color.red(bwPx) - Color.green(bwPx)) <= 2)
        assertTrue(kotlin.math.abs(Color.green(bwPx) - Color.blue(bwPx)) <= 2)
        bwBmp.recycle()

        // Vintage produces warm-shifted pixels on neutral gray
        val gray = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(128, 128, 128)) }
        val vintageGray = ImageProcessor.applyArtisticPreset(gray, ArtisticColorPreset.VINTAGE, 1f)
        val vp = vintageGray.getPixel(12, 12)
        assertTrue("Vintage preset should warm red above blue", Color.red(vp) > Color.blue(vp))
        vintageGray.recycle()

        // Cinematic modifies pixels distinctly from original
        val cinemaBmp = ImageProcessor.applyArtisticPreset(src, ArtisticColorPreset.CINEMATIC, 1f)
        assertNotEquals(src.getPixel(24, 24), cinemaBmp.getPixel(24, 24))
        cinemaBmp.recycle()

        // JSON persistence round-trip
        val doc = EditorDocument(
            artisticPreset = ArtisticColorPreset.CINEMATIC,
            artisticPresetIntensity = 0.85f
        )
        val restored = EditorDocument.fromJsonString(doc.toJsonString())
        assertEquals(ArtisticColorPreset.CINEMATIC, restored.artisticPreset)
        assertEquals(0.85f, restored.artisticPresetIntensity, 0.001f)

        gray.recycle()
        src.recycle()
    }

    @Test
    fun histogramAutoEnhanceAdjustsBrightnessContrastAndSaturationByImageProfile() {
        // 1. Underexposed, flat, desaturated dark image
        val darkFlat = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(42, 44, 46))
        }
        val darkReport = ImageProcessor.analyzeHistogramAndAutoEnhance(darkFlat)
        assertEquals(32, darkReport.histogramBins.size)
        assertTrue("Dark image should receive positive brightness boost", darkReport.adjustments.brightness > 20f)
        assertTrue("Flat histogram image should receive positive contrast boost", darkReport.adjustments.contrast > 20f)
        assertTrue("Desaturated image should receive positive saturation boost", darkReport.adjustments.saturation > 15f)
        darkFlat.recycle()

        // 2. Overexposed, highly saturated bright image
        val brightVivid = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(248, 224, 20))
        }
        val brightReport = ImageProcessor.analyzeHistogramAndAutoEnhance(brightVivid)
        assertEquals(32, brightReport.histogramBins.size)
        assertTrue("Overexposed image should receive negative brightness correction", brightReport.adjustments.brightness < -10f)
        assertTrue(
            "Vivid image should receive less saturation boost than desaturated image",
            brightReport.adjustments.saturation < darkReport.adjustments.saturation
        )
        brightVivid.recycle()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun collageEngineRendersCustomizableGridTemplatesAspectRatiosAndHitTests() {
        // Verify customizable grid templates compute expected cell slot counts
        assertEquals(2, CollageEngine.computeSlots(CollageGridTemplate.SPLIT_VERTICAL, 2).size)
        assertEquals(3, CollageEngine.computeSlots(CollageGridTemplate.TRIO_HERO_TOP, 3).size)
        assertEquals(4, CollageEngine.computeSlots(CollageGridTemplate.QUAD_GRID, 4).size)
        assertEquals(5, CollageEngine.computeSlots(CollageGridTemplate.FIVE_GALLERY, 5).size)
        assertEquals(6, CollageEngine.computeSlots(CollageGridTemplate.SIX_GRID, 6).size)
        assertEquals(9, CollageEngine.computeSlots(CollageGridTemplate.NINE_GRID, 9).size)
        assertEquals(7, CollageEngine.computeSlots(CollageGridTemplate.AUTO_GRID, 7).size)

        // Create 4 distinct solid-color bitmaps
        val redBmp = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(220, 40, 40)) }
        val greenBmp = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(40, 200, 50)) }
        val blueBmp = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(40, 70, 230)) }
        val yellowBmp = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(235, 220, 30)) }

        val style = CollageStyleConfig(
            aspectRatio = CollageAspectRatio.PORTRAIT_4_5,
            spacingPx = 16f,
            outerMarginPx = 16f,
            cornerRadiusPx = 0f
        )

        val collage = CollageEngine.renderCollage(
            photos = listOf(redBmp, greenBmp, blueBmp, yellowBmp),
            template = CollageGridTemplate.QUAD_GRID,
            style = style,
            maxDimension = 400
        )

        // Verify 4:5 portrait dimensions scaled to maxDimension = 400 -> 320 x 400
        assertEquals(320, collage.width)
        assertEquals(400, collage.height)

        // Verify each quadrant rendered its assigned photo color
        val topLeft = collage.getPixel(collage.width / 4, collage.height / 4)
        val topRight = collage.getPixel((collage.width * 3) / 4, collage.height / 4)
        val bottomLeft = collage.getPixel(collage.width / 4, (collage.height * 3) / 4)
        val bottomRight = collage.getPixel((collage.width * 3) / 4, (collage.height * 3) / 4)

        assertTrue("Top-left cell should be red", Color.red(topLeft) > 180 && Color.green(topLeft) < 80)
        assertTrue("Top-right cell should be green", Color.green(topRight) > 160 && Color.red(topRight) < 80)
        assertTrue("Bottom-left cell should be blue", Color.blue(bottomLeft) > 180 && Color.red(bottomLeft) < 80)
        assertTrue("Bottom-right cell should be yellow", Color.red(bottomRight) > 180 && Color.green(bottomRight) > 180 && Color.blue(bottomRight) < 80)

        // Verify hit-testing maps normalized touch coordinates to exact cell indices
        assertEquals(0, CollageEngine.hitTestSlot(0.25f, 0.25f, CollageGridTemplate.QUAD_GRID, 4, style))
        assertEquals(1, CollageEngine.hitTestSlot(0.75f, 0.25f, CollageGridTemplate.QUAD_GRID, 4, style))
        assertEquals(2, CollageEngine.hitTestSlot(0.25f, 0.75f, CollageGridTemplate.QUAD_GRID, 4, style))
        assertEquals(3, CollageEngine.hitTestSlot(0.75f, 0.75f, CollageGridTemplate.QUAD_GRID, 4, style))

        collage.recycle()
        redBmp.recycle(); greenBmp.recycle(); blueBmp.recycle(); yellowBmp.recycle()
    }

    @Test
    fun portraitRetouchAutoAnalyzesMlKitFaceRegionForSkinSmoothingAndLighting() {
        // Synthetic backlit portrait: bright background, underexposed noisy skin face region, sharp eye landmark
        val w = 100
        val h = 100
        val portrait = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val color = if (x in 25 until 75 && y in 20 until 70) {
                    if ((x + y) % 2 == 0) Color.rgb(122, 82, 58) else Color.rgb(94, 58, 36)
                } else {
                    Color.rgb(215, 220, 225)
                }
                portrait.setPixel(x, y, color)
            }
        }
        // Sharp eye center pixel at left eye landmark (38, 38)
        portrait.setPixel(38, 38, Color.rgb(32, 34, 38))

        val faceData = DetectedFaceData(
            boundsNorm = RectF(0.25f, 0.20f, 0.75f, 0.70f),
            leftEyeNorm = PointF(0.38f, 0.38f),
            rightEyeNorm = PointF(0.62f, 0.38f),
            mouthNorm = PointF(0.50f, 0.58f),
            noseNorm = PointF(0.50f, 0.48f)
        )

        val analysis = ImageEffectsProcessor.computeAutoPortraitRetouch(portrait, faceData)
        assertTrue("ML Kit face should be marked detected", analysis.faceDetected)
        assertTrue("Backlit face should be darker than background", analysis.faceLuminance < analysis.backgroundLuminance)
        assertTrue("Noisy skin texture should produce measurable variance", analysis.skinTextureVariance > 4f)
        assertTrue("Auto skin smoothing should be enabled", analysis.config.skinSmoothing > 0.35f)
        assertTrue("Auto studio lighting should be enabled", analysis.config.portraitLighting > 0.35f)
        assertTrue("Auto face brightness should lift underexposed face", analysis.config.faceBrightness > 0.15f)
        assertTrue("Auto eye enhancement should engage when eye landmarks exist", analysis.config.eyeEnhancement > 0.20f)

        val retouched = ImageEffectsProcessor.applyPortraitBeauty(portrait, analysis.config, faceData, null)

        // Forehead skin pixels (50, 28) & (51, 28): should be brightened and have reduced texture contrast
        val origA = portrait.getPixel(50, 28)
        val origB = portrait.getPixel(51, 28)
        val retA = retouched.getPixel(50, 28)
        val retB = retouched.getPixel(51, 28)

        val origAvgR = (Color.red(origA) + Color.red(origB)) / 2f
        val retAvgR = (Color.red(retA) + Color.red(retB)) / 2f
        assertTrue("Face skin should be lifted in brightness by portrait lighting", retAvgR > origAvgR + 10f)

        val origDiff = kotlin.math.abs(Color.red(origA) - Color.red(origB))
        val retDiff = kotlin.math.abs(Color.red(retA) - Color.red(retB))
        assertTrue("Skin smoothing should reduce pixel-to-pixel skin texture roughness", retDiff < origDiff)

        // Background corner pixel (5, 5) should be gently dimmed by studio lighting vignette
        val bgBefore = portrait.getPixel(5, 5)
        val bgAfter = retouched.getPixel(5, 5)
        assertTrue("Background should dim slightly under portrait studio lighting", Color.red(bgAfter) < Color.red(bgBefore))

        retouched.recycle()
        portrait.recycle()
    }
}
