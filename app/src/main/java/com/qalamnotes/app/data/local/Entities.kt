package com.qalamnotes.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.qalamnotes.app.data.model.PageTemplate
import com.qalamnotes.app.data.model.PaperColor
import com.qalamnotes.app.data.model.SyncStatus

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String = "#2563EB",
    val iconName: String = "folder",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val driveFileId: String? = null
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String = "#2563EB",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "notes",
    indices = [
        Index(value = ["folderId"]),
        Index(value = ["updatedAt"]),
        Index(value = ["isDeleted"]),
        Index(value = ["isArchived"])
    ]
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String = "",
    val bodyText: String = "",
    val formatJson: String = "{}",
    val checklistJson: String = "[]",
    val folderId: String? = null,
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val isLocked: Boolean = false,
    val isArchived: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val pageTemplate: String = PageTemplate.LINED.name,
    val paperColorHex: String = PaperColor.WHITE.hex,
    val pageCount: Int = 1,
    val ocrText: String = "",
    val audioJson: String = "[]",
    val imagesJson: String = "[]",
    val pdfPath: String? = null,
    val pdfPageCount: Int = 0,
    val strokeCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncVersion: Int = 1,
    val driveFileId: String? = null,
    val syncStatus: String = SyncStatus.LOCAL_ONLY.name,
    val isDirty: Boolean = true,
    val deviceId: String = "",
    val collaboratorsJson: String = "[]",
    val isSharedLive: Boolean = false,
    val lastEditedBy: String = ""
)

@Entity(
    tableName = "note_tags",
    primaryKeys = ["noteId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["tagId"])]
)
data class NoteTagCrossRef(
    val noteId: String,
    val tagId: String
)

@Entity(
    tableName = "strokes",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["noteId", "pageIndex"])]
)
data class StrokeEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val pageIndex: Int = 0,
    val tool: String,
    val colorInt: Int,
    val width: Float,
    val alpha: Float,
    val pointsJson: String,
    val isShapeSnapped: Boolean = false,
    val zOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_logs")
data class SyncLogEntity(
    @PrimaryKey val id: String,
    val timestamp: Long = System.currentTimeMillis(),
    val direction: String, // PUSH, PULL, FULL, BACKUP, RESTORE
    val status: String,    // SUCCESS, WARNING, ERROR
    val message: String,
    val affectedCount: Int = 0
)
