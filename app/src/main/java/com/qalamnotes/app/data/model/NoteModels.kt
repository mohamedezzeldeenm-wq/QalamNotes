package com.qalamnotes.app.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class PenTool {
    BALLPOINT,
    FOUNTAIN,
    BRUSH,
    MARKER,
    HIGHLIGHTER,
    PENCIL,
    ERASER_STROKE,
    LASSO
}

@Serializable
enum class PageTemplate {
    BLANK,
    LINED,
    WIDE_LINED,
    GRID,
    DOTTED,
    CORNELL,
    WEEKLY_PLANNER,
    TO_DO,
    MUSIC
}

@Serializable
enum class PaperColor(val hex: String) {
    WHITE("#FFFFFF"),
    WARM_CREAM("#FCF7EE"),
    SOFT_YELLOW("#FEFCE8"),
    SAGE_MINT("#F0FDF4"),
    SKY_ICE("#F0F9FF"),
    SLATE_DARK("#1E293B"),
    AMOLED_BLACK("#0B0D11")
}

@Serializable
enum class SyncStatus {
    LOCAL_ONLY,
    SYNCED,
    PENDING,
    ERROR,
    CONFLICT
}

@Serializable
enum class DriveStorageMode {
    VISIBLE_FOLDER,
    APP_DATA_FOLDER
}

@Serializable
enum class ConflictStrategy {
    NEWEST_WINS,
    KEEP_BOTH,
    LOCAL_WINS,
    REMOTE_WINS
}

enum class NoteFilterMode {
    ALL,
    PINNED,
    FAVORITES,
    FOLDER,
    TAG,
    ARCHIVE,
    TRASH
}

enum class SortMode {
    UPDATED_DESC,
    CREATED_DESC,
    TITLE_ASC
}

enum class EditorTab {
    PAGE,
    CHECKLIST,
    AUDIO,
    PDF
}

@Serializable
enum class MeetingLanguageHint {
    AUTO,
    ARABIC,
    ENGLISH
}

@Serializable
data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 0.5f,
    val tilt: Float = 0f,
    val t: Long = 0L
)

@Serializable
data class DrawingStroke(
    val id: String,
    val pageIndex: Int = 0,
    val tool: PenTool = PenTool.BALLPOINT,
    val colorInt: Int = 0xFF0F172A.toInt(),
    val width: Float = 5f,
    val alpha: Float = 1f,
    val points: List<StrokePoint> = emptyList(),
    val isShapeSnapped: Boolean = false
)

@Serializable
data class ChecklistItem(
    val id: String,
    val text: String,
    val isChecked: Boolean = false,
    val indentLevel: Int = 0
)

@Serializable
data class AudioBookmark(
    val id: String,
    val timestampMs: Long,
    val label: String
)

@Serializable
data class AudioAttachment(
    val id: String,
    val filePath: String,
    val title: String,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val bookmarks: List<AudioBookmark> = emptyList(),
    val transcript: String = "",
    val summary: String = "",
    val languageHint: String = MeetingLanguageHint.AUTO.name
)

@Serializable
data class ImageAttachment(
    val id: String,
    val filePath: String,
    val caption: String = "",
    val pageIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val posX: Float = 24f,
    val posY: Float = 140f,
    val widthDp: Float = 200f,
    val heightDp: Float = 160f
)

@Serializable
data class TextFormatState(
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false,
    val headingLevel: Int = 0, // 0=body, 1=H1, 2=H2
    val fontSizeSp: Float = 15f,
    val textColorHex: String? = null,
    val highlightHex: String? = null,
    val alignEnd: Boolean = false,
    val alignCenter: Boolean = false,
    val indentLevel: Int = 0,
    val lineHeightMultiplier: Float = 1.52f
)

@Serializable
data class RemoteNoteBundle(
    val id: String,
    val title: String,
    val bodyText: String,
    val formatState: TextFormatState = TextFormatState(),
    val checklist: List<ChecklistItem> = emptyList(),
    val folderId: String? = null,
    val tagNames: List<String> = emptyList(),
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
    val audioAttachments: List<AudioAttachment> = emptyList(),
    val imageAttachments: List<ImageAttachment> = emptyList(),
    val pdfFileName: String? = null,
    val pdfPageCount: Int = 0,
    val strokes: List<DrawingStroke> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long,
    val syncVersion: Int = 1,
    val deviceId: String = "",
    val collaborators: List<String> = emptyList(),
    val isSharedLive: Boolean = false,
    val lastEditedBy: String = ""
)

@Serializable
data class RemoteFolderBundle(
    val id: String,
    val name: String,
    val colorHex: String,
    val iconName: String,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false
)

@Serializable
data class BackupManifest(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "",
    val folders: List<RemoteFolderBundle> = emptyList(),
    val notes: List<RemoteNoteBundle> = emptyList()
)
