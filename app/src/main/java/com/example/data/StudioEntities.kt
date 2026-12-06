package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sourceImagePath: String,
    val thumbnailPath: String,
    val documentJson: String,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val isDraft: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_exports")
data class SavedExportEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val filePath: String,
    val galleryUri: String?,
    val format: String,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val createdAt: Long = System.currentTimeMillis()
)
