package com.qalamnotes.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders WHERE isDeleted = 0 ORDER BY sortOrder ASC, name ASC")
    fun observeActiveFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getAllFolders(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(folders: List<FolderEntity>)

    @Query("UPDATE folders SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromNotes(folderId: String)
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags")
    suspend fun getAllTags(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tag: TagEntity)

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTag(tagId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun linkNoteTag(crossRef: NoteTagCrossRef)

    @Query("DELETE FROM note_tags WHERE noteId = :noteId AND tagId = :tagId")
    suspend fun unlinkNoteTag(noteId: String, tagId: String)

    @Query("DELETE FROM note_tags WHERE noteId = :noteId")
    suspend fun clearTagsForNote(noteId: String)

    @Query("""
        SELECT t.* FROM tags t
        INNER JOIN note_tags nt ON t.id = nt.tagId
        WHERE nt.noteId = :noteId
        ORDER BY t.name ASC
    """)
    fun observeTagsForNote(noteId: String): Flow<List<TagEntity>>

    @Query("""
        SELECT t.* FROM tags t
        INNER JOIN note_tags nt ON t.id = nt.tagId
        WHERE nt.noteId = :noteId
    """)
    suspend fun getTagsForNote(noteId: String): List<TagEntity>

    @Query("SELECT noteId FROM note_tags WHERE tagId = :tagId")
    suspend fun getNoteIdsByTag(tagId: String): List<String>

    @Query("SELECT * FROM note_tags")
    fun observeAllNoteTags(): Flow<List<NoteTagCrossRef>>
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    fun observeNoteById(id: String): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: String): NoteEntity?

    @Query("SELECT * FROM notes")
    suspend fun getAllNotes(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE isDirty = 1")
    suspend fun getDirtyNotes(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteEntity)

    @Update
    suspend fun update(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteForever(id: String)

    @Query("DELETE FROM notes WHERE isDeleted = 1")
    suspend fun emptyTrash()

    @Query("DELETE FROM notes WHERE isDeleted = 1 AND deletedAt IS NOT NULL AND deletedAt < :threshold")
    suspend fun purgeExpiredTrash(threshold: Long)

    @Query("UPDATE notes SET isDeleted = 1, deletedAt = :now, updatedAt = :now, isDirty = 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun moveToTrash(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET isDeleted = 0, deletedAt = NULL, updatedAt = :now, isDirty = 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun restoreFromTrash(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET isPinned = :pinned, updatedAt = :now, isDirty = 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET isFavorite = :favorite, updatedAt = :now, isDirty = 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET isArchived = :archived, updatedAt = :now, isDirty = 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET isLocked = :locked, updatedAt = :now, isDirty = 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun setLocked(id: String, locked: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET folderId = :folderId, updatedAt = :now, isDirty = 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun moveToFolder(id: String, folderId: String?, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET driveFileId = :driveFileId, isDirty = 0, syncStatus = :status WHERE id = :id")
    suspend fun markSynced(id: String, driveFileId: String?, status: String = "SYNCED")

    @Query("UPDATE notes SET syncStatus = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: String)
}

@Dao
interface StrokeDao {
    @Query("SELECT * FROM strokes WHERE noteId = :noteId AND pageIndex = :pageIndex ORDER BY zOrder ASC, createdAt ASC")
    suspend fun getStrokesForPage(noteId: String, pageIndex: Int): List<StrokeEntity>

    @Query("SELECT * FROM strokes WHERE noteId = :noteId ORDER BY pageIndex ASC, zOrder ASC, createdAt ASC")
    suspend fun getAllStrokesForNote(noteId: String): List<StrokeEntity>

    @Query("SELECT * FROM strokes WHERE noteId = :noteId ORDER BY pageIndex ASC, zOrder ASC")
    fun observeStrokesForNote(noteId: String): Flow<List<StrokeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(strokes: List<StrokeEntity>)

    @Query("DELETE FROM strokes WHERE noteId = :noteId AND pageIndex = :pageIndex")
    suspend fun clearPage(noteId: String, pageIndex: Int)

    @Query("DELETE FROM strokes WHERE noteId = :noteId")
    suspend fun clearNote(noteId: String)

    @Query("SELECT COUNT(*) FROM strokes WHERE noteId = :noteId")
    suspend fun countForNote(noteId: String): Int
}

@Dao
interface SyncLogDao {
    @Query("SELECT * FROM sync_logs ORDER BY timestamp DESC LIMIT 40")
    fun observeLogs(): Flow<List<SyncLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: SyncLogEntity)

    @Query("DELETE FROM sync_logs")
    suspend fun clear()
}
