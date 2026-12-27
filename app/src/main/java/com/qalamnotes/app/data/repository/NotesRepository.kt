package com.qalamnotes.app.data.repository

import com.qalamnotes.app.core.storage.PreferencesManager
import com.qalamnotes.app.data.local.AppDatabase
import com.qalamnotes.app.data.local.FolderEntity
import com.qalamnotes.app.data.local.NoteEntity
import com.qalamnotes.app.data.local.NoteTagCrossRef
import com.qalamnotes.app.data.local.StrokeEntity
import com.qalamnotes.app.data.local.SyncLogEntity
import com.qalamnotes.app.data.local.TagEntity
import com.qalamnotes.app.data.model.AudioAttachment
import com.qalamnotes.app.data.model.ChecklistItem
import com.qalamnotes.app.data.model.DrawingStroke
import com.qalamnotes.app.data.model.ImageAttachment
import com.qalamnotes.app.data.model.PageTemplate
import com.qalamnotes.app.data.model.PaperColor
import com.qalamnotes.app.data.model.PenTool
import com.qalamnotes.app.data.model.RemoteFolderBundle
import com.qalamnotes.app.data.model.RemoteNoteBundle
import com.qalamnotes.app.data.model.StrokePoint
import com.qalamnotes.app.data.model.SyncStatus
import com.qalamnotes.app.data.model.TextFormatState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class NotesRepository(
    private val db: AppDatabase,
    private val prefs: PreferencesManager
) {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    val allNotes: Flow<List<NoteEntity>> = db.noteDao().observeAllNotes()
    val allFolders: Flow<List<FolderEntity>> = db.folderDao().observeActiveFolders()
    val allTags: Flow<List<TagEntity>> = db.tagDao().observeAllTags()
    val allNoteTags: Flow<List<NoteTagCrossRef>> = db.tagDao().observeAllNoteTags()
    val syncLogs: Flow<List<SyncLogEntity>> = db.syncLogDao().observeLogs()

    fun observeNote(noteId: String): Flow<NoteEntity?> = db.noteDao().observeNoteById(noteId)
    fun observeTagsForNote(noteId: String): Flow<List<TagEntity>> =
        db.tagDao().observeTagsForNote(noteId)

    suspend fun getNoteById(noteId: String): NoteEntity? = db.noteDao().getNoteById(noteId)
    suspend fun getAllNotes(): List<NoteEntity> = db.noteDao().getAllNotes()
    suspend fun getAllFolders(): List<FolderEntity> = db.folderDao().getAllFolders()
    suspend fun getDirtyNotes(): List<NoteEntity> = db.noteDao().getDirtyNotes()

    // --- Decoding helpers ---
    fun decodeFormat(jsonStr: String): TextFormatState =
        runCatching { json.decodeFromString<TextFormatState>(jsonStr) }.getOrDefault(TextFormatState())

    fun encodeFormat(state: TextFormatState): String = json.encodeToString(state)

    fun decodeChecklist(jsonStr: String): List<ChecklistItem> =
        runCatching { json.decodeFromString<List<ChecklistItem>>(jsonStr) }.getOrDefault(emptyList())

    fun encodeChecklist(items: List<ChecklistItem>): String = json.encodeToString(items)

    fun decodeAudio(jsonStr: String): List<AudioAttachment> =
        runCatching { json.decodeFromString<List<AudioAttachment>>(jsonStr) }.getOrDefault(emptyList())

    fun encodeAudio(items: List<AudioAttachment>): String = json.encodeToString(items)

    fun decodeImages(jsonStr: String): List<ImageAttachment> =
        runCatching { json.decodeFromString<List<ImageAttachment>>(jsonStr) }.getOrDefault(emptyList())

    fun encodeImages(items: List<ImageAttachment>): String = json.encodeToString(items)

    fun decodeCollaborators(jsonStr: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(jsonStr) }.getOrDefault(emptyList())

    fun encodeCollaborators(items: List<String>): String = json.encodeToString(items)

    fun decodePoints(jsonStr: String): List<StrokePoint> =
        runCatching { json.decodeFromString<List<StrokePoint>>(jsonStr) }.getOrDefault(emptyList())

    fun encodePoints(points: List<StrokePoint>): String = json.encodeToString(points)

    // --- Note CRUD ---
    suspend fun createNote(
        title: String = "",
        bodyText: String = "",
        folderId: String? = null,
        template: PageTemplate = PageTemplate.LINED,
        paperColor: PaperColor = PaperColor.WHITE,
        checklist: List<ChecklistItem> = emptyList(),
        pdfPath: String? = null,
        pdfPageCount: Int = 0
    ): NoteEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val note = NoteEntity(
            id = UUID.randomUUID().toString(),
            title = title,
            bodyText = bodyText,
            checklistJson = encodeChecklist(checklist),
            folderId = folderId,
            pageTemplate = template.name,
            paperColorHex = paperColor.hex,
            pageCount = maxOf(1, pdfPageCount),
            pdfPath = pdfPath,
            pdfPageCount = pdfPageCount,
            createdAt = now,
            updatedAt = now,
            syncVersion = 1,
            syncStatus = SyncStatus.LOCAL_ONLY.name,
            isDirty = true,
            deviceId = prefs.deviceId
        )
        db.noteDao().upsert(note)
        note
    }

    suspend fun saveNote(note: NoteEntity) = withContext(Dispatchers.IO) {
        val updated = note.copy(
            updatedAt = System.currentTimeMillis(),
            syncVersion = note.syncVersion + 1,
            isDirty = true,
            syncStatus = if (prefs.connectedEmail.value != null) {
                SyncStatus.PENDING.name
            } else {
                SyncStatus.LOCAL_ONLY.name
            },
            deviceId = prefs.deviceId
        )
        db.noteDao().upsert(updated)
    }

    suspend fun duplicateNote(noteId: String): NoteEntity? = withContext(Dispatchers.IO) {
        val original = db.noteDao().getNoteById(noteId) ?: return@withContext null
        val now = System.currentTimeMillis()
        val newId = UUID.randomUUID().toString()
        val copy = original.copy(
            id = newId,
            title = if (original.title.isBlank()) "Copy" else "${original.title} (Copy)",
            isPinned = false,
            driveFileId = null,
            syncStatus = SyncStatus.LOCAL_ONLY.name,
            isDirty = true,
            createdAt = now,
            updatedAt = now,
            deviceId = prefs.deviceId
        )
        db.noteDao().upsert(copy)

        val oldStrokes = db.strokeDao().getAllStrokesForNote(noteId)
        if (oldStrokes.isNotEmpty()) {
            db.strokeDao().insertAll(oldStrokes.map {
                it.copy(id = UUID.randomUUID().toString(), noteId = newId)
            })
        }
        val tags = db.tagDao().getTagsForNote(noteId)
        tags.forEach { db.tagDao().linkNoteTag(NoteTagCrossRef(newId, it.id)) }
        copy
    }

    suspend fun moveToTrash(noteId: String) = db.noteDao().moveToTrash(noteId)
    suspend fun restoreFromTrash(noteId: String) = db.noteDao().restoreFromTrash(noteId)
    suspend fun deleteForever(noteId: String) = db.noteDao().deleteForever(noteId)
    suspend fun emptyTrash() = db.noteDao().emptyTrash()

    suspend fun purgeExpiredTrashIfEnabled() = withContext(Dispatchers.IO) {
        if (prefs.autoEmptyTrash.value) {
            val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
            db.noteDao().purgeExpiredTrash(System.currentTimeMillis() - thirtyDaysMs)
        }
    }

    suspend fun setPinned(noteId: String, pinned: Boolean) = db.noteDao().setPinned(noteId, pinned)
    suspend fun setFavorite(noteId: String, favorite: Boolean) =
        db.noteDao().setFavorite(noteId, favorite)

    suspend fun setArchived(noteId: String, archived: Boolean) =
        db.noteDao().setArchived(noteId, archived)

    suspend fun setLocked(noteId: String, locked: Boolean) = db.noteDao().setLocked(noteId, locked)
    suspend fun moveToFolder(noteId: String, folderId: String?) =
        db.noteDao().moveToFolder(noteId, folderId)

    // --- Strokes ---
    suspend fun loadStrokesForPage(noteId: String, pageIndex: Int): List<DrawingStroke> =
        withContext(Dispatchers.IO) {
            db.strokeDao().getStrokesForPage(noteId, pageIndex).map { it.toDomain() }
        }

    suspend fun loadAllStrokesForNote(noteId: String): List<DrawingStroke> =
        withContext(Dispatchers.IO) {
            db.strokeDao().getAllStrokesForNote(noteId).map { it.toDomain() }
        }

    suspend fun replaceStrokesForPage(
        noteId: String,
        pageIndex: Int,
        strokes: List<DrawingStroke>
    ) = withContext(Dispatchers.IO) {
        db.strokeDao().clearPage(noteId, pageIndex)
        if (strokes.isNotEmpty()) {
            db.strokeDao().insertAll(strokes.mapIndexed { index, stroke ->
                StrokeEntity(
                    id = stroke.id,
                    noteId = noteId,
                    pageIndex = pageIndex,
                    tool = stroke.tool.name,
                    colorInt = stroke.colorInt,
                    width = stroke.width,
                    alpha = stroke.alpha,
                    pointsJson = encodePoints(stroke.points),
                    isShapeSnapped = stroke.isShapeSnapped,
                    zOrder = index
                )
            })
        }
        val totalStrokes = db.strokeDao().countForNote(noteId)
        val note = db.noteDao().getNoteById(noteId)
        if (note != null) {
            db.noteDao().upsert(
                note.copy(
                    strokeCount = totalStrokes,
                    updatedAt = System.currentTimeMillis(),
                    syncVersion = note.syncVersion + 1,
                    isDirty = true,
                    syncStatus = if (prefs.connectedEmail.value != null) {
                        SyncStatus.PENDING.name
                    } else {
                        SyncStatus.LOCAL_ONLY.name
                    }
                )
            )
        }
    }

    private fun StrokeEntity.toDomain(): DrawingStroke = DrawingStroke(
        id = id,
        pageIndex = pageIndex,
        tool = runCatching { PenTool.valueOf(tool) }.getOrDefault(PenTool.BALLPOINT),
        colorInt = colorInt,
        width = width,
        alpha = alpha,
        points = decodePoints(pointsJson),
        isShapeSnapped = isShapeSnapped
    )

    // --- Folders ---
    suspend fun createFolder(name: String, colorHex: String): FolderEntity =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val folder = FolderEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                colorHex = colorHex,
                createdAt = now,
                updatedAt = now
            )
            db.folderDao().upsert(folder)
            folder
        }

    suspend fun deleteFolder(folderId: String) = withContext(Dispatchers.IO) {
        db.folderDao().clearFolderFromNotes(folderId)
        db.folderDao().softDelete(folderId)
    }

    // --- Tags ---
    suspend fun addTagToNote(noteId: String, tagName: String, colorHex: String = "#2563EB") =
        withContext(Dispatchers.IO) {
            val clean = tagName.trim().removePrefix("#")
            if (clean.isEmpty()) return@withContext
            val existing = db.tagDao().findByName(clean)
            val tag = existing ?: TagEntity(
                id = UUID.randomUUID().toString(),
                name = clean,
                colorHex = colorHex
            ).also { db.tagDao().upsert(it) }
            db.tagDao().linkNoteTag(NoteTagCrossRef(noteId, tag.id))
            val note = db.noteDao().getNoteById(noteId)
            if (note != null) saveNote(note)
        }

    suspend fun removeTagFromNote(noteId: String, tagId: String) = withContext(Dispatchers.IO) {
        db.tagDao().unlinkNoteTag(noteId, tagId)
        val note = db.noteDao().getNoteById(noteId)
        if (note != null) saveNote(note)
    }

    // --- Sync Bundle Serialization ---
    suspend fun exportNoteBundle(note: NoteEntity): RemoteNoteBundle = withContext(Dispatchers.IO) {
        val tags = db.tagDao().getTagsForNote(note.id).map { it.name }
        val strokes = loadAllStrokesForNote(note.id)
        RemoteNoteBundle(
            id = note.id,
            title = note.title,
            bodyText = note.bodyText,
            formatState = decodeFormat(note.formatJson),
            checklist = decodeChecklist(note.checklistJson),
            folderId = note.folderId,
            tagNames = tags,
            isPinned = note.isPinned,
            isFavorite = note.isFavorite,
            isLocked = note.isLocked,
            isArchived = note.isArchived,
            isDeleted = note.isDeleted,
            deletedAt = note.deletedAt,
            pageTemplate = note.pageTemplate,
            paperColorHex = note.paperColorHex,
            pageCount = note.pageCount,
            ocrText = note.ocrText,
            audioAttachments = decodeAudio(note.audioJson),
            imageAttachments = decodeImages(note.imagesJson),
            pdfFileName = note.pdfPath?.let { File(it).name },
            pdfPageCount = note.pdfPageCount,
            strokes = strokes,
            createdAt = note.createdAt,
            updatedAt = note.updatedAt,
            syncVersion = note.syncVersion,
            deviceId = note.deviceId,
            collaborators = decodeCollaborators(note.collaboratorsJson),
            isSharedLive = note.isSharedLive,
            lastEditedBy = note.lastEditedBy
        )
    }

    suspend fun importNoteBundle(
        bundle: RemoteNoteBundle,
        driveFileId: String? = null,
        overrideId: String? = null,
        titleSuffix: String = ""
    ): NoteEntity = withContext(Dispatchers.IO) {
        val targetId = overrideId ?: bundle.id
        val existing = db.noteDao().getNoteById(targetId)
        val entity = NoteEntity(
            id = targetId,
            title = bundle.title + titleSuffix,
            bodyText = bundle.bodyText,
            formatJson = encodeFormat(bundle.formatState),
            checklistJson = encodeChecklist(bundle.checklist),
            folderId = bundle.folderId,
            isPinned = bundle.isPinned,
            isFavorite = bundle.isFavorite,
            isLocked = bundle.isLocked,
            isArchived = bundle.isArchived,
            isDeleted = bundle.isDeleted,
            deletedAt = bundle.deletedAt,
            pageTemplate = bundle.pageTemplate,
            paperColorHex = bundle.paperColorHex,
            pageCount = bundle.pageCount,
            ocrText = bundle.ocrText,
            audioJson = encodeAudio(bundle.audioAttachments),
            imagesJson = encodeImages(bundle.imageAttachments),
            pdfPath = existing?.pdfPath,
            pdfPageCount = bundle.pdfPageCount,
            strokeCount = bundle.strokes.size,
            createdAt = bundle.createdAt,
            updatedAt = bundle.updatedAt,
            syncVersion = bundle.syncVersion,
            driveFileId = driveFileId ?: existing?.driveFileId,
            syncStatus = if (driveFileId != null) SyncStatus.SYNCED.name else SyncStatus.LOCAL_ONLY.name,
            isDirty = false,
            deviceId = bundle.deviceId,
            collaboratorsJson = encodeCollaborators(bundle.collaborators),
            isSharedLive = bundle.isSharedLive || bundle.collaborators.isNotEmpty(),
            lastEditedBy = bundle.lastEditedBy
        )
        db.noteDao().upsert(entity)

        // Replace strokes
        db.strokeDao().clearNote(targetId)
        if (bundle.strokes.isNotEmpty()) {
            db.strokeDao().insertAll(bundle.strokes.mapIndexed { index, stroke ->
                StrokeEntity(
                    id = if (overrideId != null) UUID.randomUUID().toString() else stroke.id,
                    noteId = targetId,
                    pageIndex = stroke.pageIndex,
                    tool = stroke.tool.name,
                    colorInt = stroke.colorInt,
                    width = stroke.width,
                    alpha = stroke.alpha,
                    pointsJson = encodePoints(stroke.points),
                    isShapeSnapped = stroke.isShapeSnapped,
                    zOrder = index
                )
            })
        }

        // Sync tags
        db.tagDao().clearTagsForNote(targetId)
        bundle.tagNames.forEach { name ->
            val existingTag = db.tagDao().findByName(name)
            val tag = existingTag ?: TagEntity(
                id = UUID.randomUUID().toString(),
                name = name
            ).also { db.tagDao().upsert(it) }
            db.tagDao().linkNoteTag(NoteTagCrossRef(targetId, tag.id))
        }
        entity
    }

    suspend fun exportFolderBundle(folder: FolderEntity): RemoteFolderBundle =
        RemoteFolderBundle(
            id = folder.id,
            name = folder.name,
            colorHex = folder.colorHex,
            iconName = folder.iconName,
            sortOrder = folder.sortOrder,
            createdAt = folder.createdAt,
            updatedAt = folder.updatedAt,
            isDeleted = folder.isDeleted
        )

    suspend fun importFolderBundle(bundle: RemoteFolderBundle) = withContext(Dispatchers.IO) {
        val existing = db.folderDao().getById(bundle.id)
        if (existing == null || bundle.updatedAt >= existing.updatedAt) {
            db.folderDao().upsert(
                FolderEntity(
                    id = bundle.id,
                    name = bundle.name,
                    colorHex = bundle.colorHex,
                    iconName = bundle.iconName,
                    sortOrder = bundle.sortOrder,
                    createdAt = bundle.createdAt,
                    updatedAt = bundle.updatedAt,
                    isDeleted = bundle.isDeleted,
                    driveFileId = existing?.driveFileId
                )
            )
        }
    }

    suspend fun markNoteSynced(noteId: String, driveFileId: String?) =
        db.noteDao().markSynced(noteId, driveFileId, SyncStatus.SYNCED.name)

    suspend fun logSync(direction: String, status: String, message: String, count: Int = 0) {
        db.syncLogDao().insert(
            SyncLogEntity(
                id = UUID.randomUUID().toString(),
                direction = direction,
                status = status,
                message = message,
                affectedCount = count
            )
        )
    }

    // --- Initial sample content so first launch feels welcoming & showcases features ---
    suspend fun seedInitialDataIfNeeded() = withContext(Dispatchers.IO) {
        if (prefs.hasSeeded) return@withContext
        val studyFolder = createFolder("الدراسة والعمل", "#2563EB")
        val personalFolder = createFolder("أفكار شخصية", "#059669")

        val welcomeNote = createNote(
            title = "أهلاً بك في قلم نوتس ✍️",
            bodyText = "هذا التطبيق صُمم ليعطيك تجربة Samsung Notes كاملة على أي جهاز أندرويد:\n\n" +
                "• كتابة منسقة + قوائم مهام تفاعلية\n" +
                "• لوحة رسم احترافية تدعم حساسية ضغط القلم (Stylus) + هايلايتر + ممحاة + تحديد حر\n" +
                "• استيراد ملفات PDF والتظليل والكتابة عليها وتصديرها\n" +
                "• تسجيل صوتي متزامن مع الملاحظة + إدراج صور\n" +
                "• تحويل خط اليد والصور إلى نص (OCR)\n" +
                "• قفل الملاحظات بالبصمة ورمز PIN\n" +
                "• مزامنة تلقائية مع Google Drive + نسخ احتياطي ZIP\n\n" +
                "جرب التبديل بين تبويبات (نص / رسم / مهام / صوت / PDF) بالأعلى!",
            folderId = studyFolder.id,
            template = PageTemplate.LINED,
            paperColor = PaperColor.WARM_CREAM
        )
        setPinned(welcomeNote.id, true)
        setFavorite(welcomeNote.id, true)
        addTagToNote(welcomeNote.id, "دليل", "#2563EB")

        val sketchNote = createNote(
            title = "لوحة رسم سريعة (Stylus)",
            bodyText = "ملاحظة رسم بقالب شبكي — جرب الضغط الخفيف والقوي بالقلم أو الإصبع!",
            folderId = personalFolder.id,
            template = PageTemplate.GRID,
            paperColor = PaperColor.WHITE
        )
        // Add a smooth sample wave stroke so the thumbnail immediately shows ink preview
        val sampleWave = DrawingStroke(
            id = UUID.randomUUID().toString(),
            pageIndex = 0,
            tool = PenTool.FOUNTAIN,
            colorInt = 0xFF2563EB.toInt(),
            width = 7f,
            points = (0..40).map { i ->
                val x = 90f + i * 18f
                val y = 260f + kotlin.math.sin(i * 0.35).toFloat() * 58f
                StrokePoint(x, y, pressure = 0.35f + (i % 10) * 0.06f)
            }
        )
        val sampleHighlight = DrawingStroke(
            id = UUID.randomUUID().toString(),
            pageIndex = 0,
            tool = PenTool.HIGHLIGHTER,
            colorInt = 0xFFFACC15.toInt(),
            width = 28f,
            alpha = 0.4f,
            points = (0..18).map { i ->
                StrokePoint(110f + i * 34f, 380f, pressure = 0.7f)
            }
        )
        replaceStrokesForPage(sketchNote.id, 0, listOf(sampleHighlight, sampleWave))
        addTagToNote(sketchNote.id, "رسم", "#7C3AED")

        val checklistNote = createNote(
            title = "خطة الأسبوع",
            bodyText = "",
            folderId = personalFolder.id,
            template = PageTemplate.TO_DO,
            paperColor = PaperColor.SAGE_MINT,
            checklist = listOf(
                ChecklistItem(UUID.randomUUID().toString(), "تفعيل مزامنة Google Drive من الإعدادات", false),
                ChecklistItem(UUID.randomUUID().toString(), "تجربة استيراد ملف PDF والكتابة عليه", false),
                ChecklistItem(UUID.randomUUID().toString(), "إنشاء رمز PIN لقفل الملاحظات السرية", true),
                ChecklistItem(UUID.randomUUID().toString(), "تجربة أداة التحديد الحر وتحويل الخط لنص", false)
            )
        )
        addTagToNote(checklistNote.id, "مهام", "#059669")

        prefs.hasSeeded = true
    }
}
