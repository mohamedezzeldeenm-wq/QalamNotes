package com.qalamnotes.app.sync

import com.qalamnotes.app.core.storage.PreferencesManager
import com.qalamnotes.app.data.model.ChecklistItem
import com.qalamnotes.app.data.model.DrawingStroke
import com.qalamnotes.app.data.model.RemoteNoteBundle
import com.qalamnotes.app.data.repository.NotesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

data class LiveMergeOutcome(
    val updated: Boolean,
    val mergedBundle: RemoteNoteBundle? = null,
    val statusMessage: String = ""
)

/**
 * Live collaborative note sync via Google Drive Permissions API + active polling (~5s when note is open).
 * Uses CRDT-style union merge for strokes & checklist items so concurrent collaborators
 * never silently erase each other's drawings or tasks.
 */
class LiveCollabEngine(
    private val driveClient: GoogleDriveClient,
    private val repository: NotesRepository,
    private val prefs: PreferencesManager
) {
    /**
     * Ensures the note is uploaded to Drive, then grants live `writer` permission to `collaboratorEmail`.
     */
    suspend fun inviteCollaborator(noteId: String, collaboratorEmail: String): Result<String> =
        withContext(Dispatchers.IO) {
            val cleanEmail = collaboratorEmail.trim().lowercase()
            if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
                return@withContext Result.failure(IllegalArgumentException("Invalid email address"))
            }
            val account = driveClient.getSignedInAccount()
                ?: return@withContext Result.failure(
                    IllegalStateException("Sign in to Google Drive first to share live notes.")
                )
            runCatching {
                val note = repository.getNoteById(noteId)
                    ?: throw IllegalStateException("Note not found")
                val mode = prefs.driveStorageMode.value
                val token = driveClient.getAccessToken(account, mode)
                val folderId = driveClient.ensureSyncFolder(token, mode)

                val existingCollabs = repository.decodeCollaborators(note.collaboratorsJson).toMutableList()
                if (cleanEmail !in existingCollabs) existingCollabs.add(cleanEmail)
                val updatedNote = note.copy(
                    collaboratorsJson = repository.encodeCollaborators(existingCollabs),
                    isSharedLive = true,
                    lastEditedBy = account.email.orEmpty()
                )
                repository.saveNote(updatedNote)

                val bundle = repository.exportNoteBundle(updatedNote)
                val fileName = "${GoogleDriveClient.NOTE_PREFIX}${note.id}${GoogleDriveClient.NOTE_SUFFIX}"
                val fileId = driveClient.uploadOrUpdateJson(
                    token = token,
                    folderId = folderId,
                    fileName = fileName,
                    jsonContent = repository.json.encodeToString(bundle),
                    existingFileId = note.driveFileId,
                    mode = mode
                )
                repository.markNoteSynced(noteId, fileId)

                val shared = driveClient.shareFileWithEmail(token, fileId, cleanEmail, "writer")
                if (!shared) {
                    throw IllegalStateException("Drive permission share failed — check email or Drive access.")
                }
                repository.logSync("SHARE", "SUCCESS", "Shared live note with $cleanEmail", 1)
                "Shared live with $cleanEmail"
            }
        }

    /**
     * Pulls remote collaborator changes for a single open live note, merges strokes/checklists/tags/text,
     * and pushes local dirty changes back to Drive.
     */
    suspend fun syncLiveNote(noteId: String): LiveMergeOutcome = withContext(Dispatchers.IO) {
        val account = driveClient.getSignedInAccount()
            ?: return@withContext LiveMergeOutcome(false, statusMessage = "Not signed in")
        val local = repository.getNoteById(noteId)
            ?: return@withContext LiveMergeOutcome(false)
        val fileId = local.driveFileId ?: return@withContext LiveMergeOutcome(false)

        runCatching {
            val mode = prefs.driveStorageMode.value
            val token = driveClient.getAccessToken(account, mode)
            val remoteJson = driveClient.downloadTextFile(token, fileId)
            val remoteBundle = repository.json.decodeFromString<RemoteNoteBundle>(remoteJson)
            val localBundle = repository.exportNoteBundle(local)

            val shouldMergeRemote = remoteBundle.updatedAt > localBundle.updatedAt ||
                (remoteBundle.deviceId != prefs.deviceId && remoteBundle.syncVersion != localBundle.syncVersion)

            if (shouldMergeRemote) {
                val merged = mergeBundles(localBundle, remoteBundle, prefs.deviceId, account.email.orEmpty())
                repository.importNoteBundle(merged, driveFileId = fileId)
                // If local had unsaved concurrent additions, push the merged result back!
                if (local.isDirty || merged.strokes.size != remoteBundle.strokes.size || merged.checklist.size != remoteBundle.checklist.size) {
                    val folderId = driveClient.ensureSyncFolder(token, mode)
                    driveClient.uploadOrUpdateJson(
                        token = token,
                        folderId = folderId,
                        fileName = "${GoogleDriveClient.NOTE_PREFIX}${local.id}${GoogleDriveClient.NOTE_SUFFIX}",
                        jsonContent = repository.json.encodeToString(merged),
                        existingFileId = fileId,
                        mode = mode
                    )
                }
                LiveMergeOutcome(
                    updated = true,
                    mergedBundle = merged,
                    statusMessage = "Live update from ${remoteBundle.lastEditedBy.ifBlank { "collaborator" }}"
                )
            } else if (local.isDirty) {
                val folderId = driveClient.ensureSyncFolder(token, mode)
                val pushedBundle = localBundle.copy(lastEditedBy = account.email.orEmpty())
                driveClient.uploadOrUpdateJson(
                    token = token,
                    folderId = folderId,
                    fileName = "${GoogleDriveClient.NOTE_PREFIX}${local.id}${GoogleDriveClient.NOTE_SUFFIX}",
                    jsonContent = repository.json.encodeToString(pushedBundle),
                    existingFileId = fileId,
                    mode = mode
                )
                repository.markNoteSynced(local.id, fileId)
                LiveMergeOutcome(updated = false, statusMessage = "Live synced ✓")
            } else {
                LiveMergeOutcome(updated = false, statusMessage = "Live • up to date")
            }
        }.getOrElse { err ->
            LiveMergeOutcome(false, statusMessage = err.localizedMessage ?: "Live sync error")
        }
    }

    companion object {
        /**
         * Pure CRDT-style union merge for collaborative notes (unit-testable on JVM!):
         * - Strokes: union by `id` (both collaborators' drawings are preserved simultaneously!)
         * - Checklist: union by `id` (newer state wins when ID collides)
         * - Tags & Collaborators: distinct union
         * - Body text / Title: newest edit wins unless remote is empty
         */
        fun mergeBundles(
            local: RemoteNoteBundle,
            remote: RemoteNoteBundle,
            localDeviceId: String,
            currentEmail: String
        ): RemoteNoteBundle {
            val mergedStrokes = LinkedHashMap<String, DrawingStroke>()
            local.strokes.forEach { mergedStrokes[it.id] = it }
            remote.strokes.forEach { mergedStrokes[it.id] = it }

            val mergedChecklist = LinkedHashMap<String, ChecklistItem>()
            if (remote.updatedAt >= local.updatedAt) {
                local.checklist.forEach { mergedChecklist[it.id] = it }
                remote.checklist.forEach { mergedChecklist[it.id] = it }
            } else {
                remote.checklist.forEach { mergedChecklist[it.id] = it }
                local.checklist.forEach { mergedChecklist[it.id] = it }
            }

            val remoteNewer = remote.updatedAt > local.updatedAt
            val mergedTitle = when {
                remoteNewer && remote.title.isNotBlank() -> remote.title
                local.title.isNotBlank() -> local.title
                else -> remote.title
            }
            val mergedBody = when {
                remoteNewer && remote.bodyText.isNotBlank() -> remote.bodyText
                local.bodyText.isNotBlank() -> local.bodyText
                else -> remote.bodyText
            }
            val mergedTags = (local.tagNames + remote.tagNames).distinct()
            val mergedCollabs = (local.collaborators + remote.collaborators).map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct()
            val maxPage = maxOf(
                local.pageCount,
                remote.pageCount,
                (mergedStrokes.values.maxOfOrNull { it.pageIndex } ?: 0) + 1
            )

            return local.copy(
                title = mergedTitle,
                bodyText = mergedBody,
                checklist = mergedChecklist.values.toList(),
                tagNames = mergedTags,
                strokes = mergedStrokes.values.toList(),
                pageCount = maxPage,
                updatedAt = maxOf(local.updatedAt, remote.updatedAt),
                syncVersion = maxOf(local.syncVersion, remote.syncVersion) + 1,
                deviceId = localDeviceId,
                collaborators = mergedCollabs,
                isSharedLive = local.isSharedLive || remote.isSharedLive || mergedCollabs.isNotEmpty(),
                lastEditedBy = if (remoteNewer) remote.lastEditedBy else currentEmail.ifBlank { local.lastEditedBy }
            )
        }
    }
}
