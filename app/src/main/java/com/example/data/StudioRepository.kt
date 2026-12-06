package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.engine.EditorDocument
import com.example.engine.ExportResult
import com.example.engine.ImageCodecManager
import com.example.engine.ImageProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class StudioRepository(
    private val context: Context,
    private val dao: StudioDao
) {
    val projects: Flow<List<ProjectEntity>> = dao.observeProjects()
    val savedExports: Flow<List<SavedExportEntity>> = dao.observeSavedExports()

    private val projectsDir: File
        get() = File(context.filesDir, "projects").apply { mkdirs() }

    private val thumbsDir: File
        get() = File(context.filesDir, "thumbnails").apply { mkdirs() }

    /**
     * Copies a picked URI into private studio project storage so the user's original gallery
     * photo is NEVER overwritten or lost if moved.
     */
    suspend fun importImageForProject(uri: Uri): Pair<File, Bitmap>? = withContext(Dispatchers.IO) {
        val bmp = ImageCodecManager.decodeUri(context, uri, maxDim = 2400) ?: return@withContext null
        val file = File(projectsDir, "src_${UUID.randomUUID()}.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        file to bmp
    }

    suspend fun importBitmapForProject(bitmap: Bitmap, prefix: String = "studio"): Pair<File, Bitmap> =
        withContext(Dispatchers.IO) {
            val file = File(projectsDir, "${prefix}_${UUID.randomUUID()}.png")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            file to bitmap
        }

    suspend fun importOverlayFile(uri: Uri): String? = withContext(Dispatchers.IO) {
        val bmp = ImageCodecManager.decodeUri(context, uri, maxDim = 1600) ?: return@withContext null
        val file = File(projectsDir, "overlay_${UUID.randomUUID()}.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        file.absolutePath
    }

    suspend fun loadBitmapFromPath(path: String, maxDim: Int = 2400): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isBlank() || !File(path).exists()) return@withContext null
        runCatching {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            val raw = BitmapFactory.decodeFile(path, opts) ?: return@runCatching null
            ImageProcessor.scaleDownIfNeeded(raw, maxDim).also {
                if (it !== raw) raw.recycle()
            }
        }.getOrNull()
    }

    suspend fun saveProject(
        doc: EditorDocument,
        renderedPreview: Bitmap,
        isDraft: Boolean = false
    ): ProjectEntity = withContext(Dispatchers.IO) {
        val thumb = ImageProcessor.scaleDownIfNeeded(renderedPreview, 420)
        val thumbFile = File(thumbsDir, "thumb_${doc.projectId}.jpg")
        FileOutputStream(thumbFile).use { thumb.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        if (thumb !== renderedPreview) thumb.recycle()

        val srcSize = File(doc.sourceImagePath).takeIf { it.exists() }?.length() ?: 0L
        val existing = dao.getProjectById(doc.projectId)
        val entity = ProjectEntity(
            id = doc.projectId,
            name = doc.projectName.ifBlank { "Untitled Edit" },
            sourceImagePath = doc.sourceImagePath,
            thumbnailPath = thumbFile.absolutePath,
            documentJson = doc.toJsonString(),
            width = renderedPreview.width,
            height = renderedPreview.height,
            fileSizeBytes = srcSize,
            isDraft = isDraft,
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertProject(entity)
        entity
    }

    suspend fun getLatestDraft(): ProjectEntity? = dao.getLatestDraft()

    suspend fun renameProject(id: String, newName: String) {
        val existing = dao.getProjectById(id) ?: return
        val updatedDoc = EditorDocument.fromJsonString(existing.documentJson).copy(projectName = newName)
        dao.upsertProject(
            existing.copy(
                name = newName,
                documentJson = updatedDoc.toJsonString(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun duplicateProject(id: String) = withContext(Dispatchers.IO) {
        val existing = dao.getProjectById(id) ?: return@withContext
        val newId = UUID.randomUUID().toString()
        val newName = "${existing.name} (Copy)"
        val newDoc = EditorDocument.fromJsonString(existing.documentJson).copy(
            projectId = newId,
            projectName = newName
        )
        val newThumb = File(thumbsDir, "thumb_$newId.jpg")
        File(existing.thumbnailPath).takeIf { it.exists() }?.copyTo(newThumb, overwrite = true)
        dao.upsertProject(
            existing.copy(
                id = newId,
                name = newName,
                thumbnailPath = newThumb.absolutePath,
                documentJson = newDoc.toJsonString(),
                isDraft = false,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteProject(entity: ProjectEntity) = withContext(Dispatchers.IO) {
        dao.deleteProjectById(entity.id)
        File(entity.thumbnailPath).takeIf { it.exists() }?.delete()
    }

    suspend fun exportProjectJsonFile(entity: ProjectEntity): File = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safe = entity.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val f = File(exportDir, "${safe}.pspproj.json")
        f.writeText(entity.documentJson)
        f
    }

    suspend fun recordSavedExport(result: ExportResult) {
        dao.insertSavedExport(
            SavedExportEntity(
                id = UUID.randomUUID().toString(),
                fileName = result.savedFile.name,
                filePath = result.savedFile.absolutePath,
                galleryUri = result.galleryUri?.toString(),
                format = result.format.label,
                width = result.width,
                height = result.height,
                fileSizeBytes = result.fileSizeBytes
            )
        )
    }

    suspend fun deleteSavedExport(entity: SavedExportEntity) = withContext(Dispatchers.IO) {
        dao.deleteSavedExportById(entity.id)
        File(entity.filePath).takeIf { it.exists() }?.delete()
    }

    suspend fun getCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        dirSize(context.cacheDir)
    }

    suspend fun getStorageUsageBytes(): Long = withContext(Dispatchers.IO) {
        dirSize(projectsDir) + dirSize(thumbsDir) + dirSize(File(context.filesDir, "saved"))
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        dirSize(context.cacheDir)
    }

    private fun dirSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
}
