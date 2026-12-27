package com.qalamnotes.app.sync

import com.qalamnotes.app.core.storage.PreferencesManager
import com.qalamnotes.app.data.model.ConflictStrategy
import com.qalamnotes.app.data.model.RemoteFolderBundle
import com.qalamnotes.app.data.model.RemoteNoteBundle
import com.qalamnotes.app.data.repository.NotesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.util.UUID

data class SyncResult(
    val success: Boolean,
    val pushed: Int = 0,
    val pulled: Int = 0,
    val conflictsResolved: Int = 0,
    val message: String = ""
)

class SyncEngine(
    private val driveClient: GoogleDriveClient,
    private val repository: NotesRepository,
    private val prefs: PreferencesManager
) {
    private val mutex = Mutex()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _statusText = MutableStateFlow("")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    suspend fun syncNow(): SyncResult = withContext(Dispatchers.IO) {
        if (!mutex.tryLock()) {
            return@withContext SyncResult(false, message = "Sync already in progress")
        }
        try {
            val account = driveClient.getSignedInAccount()
                ?: return@withContext SyncResult(
                    success = false,
                    message = "Google account not connected"
                ).also {
                    repository.logSync("FULL", "WARNING", it.message)
                }

            _isSyncing.value = true
            _statusText.value = "Connecting to Google Drive..."
            prefs.setConnectedEmail(account.email)

            val mode = prefs.driveStorageMode.value
            val token = driveClient.getAccessToken(account, mode)
            val folderId = driveClient.ensureSyncFolder(token, mode)
            prefs.setDriveFolderId(folderId)

            val remoteFiles = driveClient.listFilesInFolder(token, folderId, mode)
            val remoteByName = remoteFiles.associateBy { it.name }

            var pulled = 0
            var pushed = 0
            var conflicts = 0

            // 1. Sync folders index
            _statusText.value = "Syncing folders..."
            val remoteFoldersMeta = remoteByName[GoogleDriveClient.FOLDERS_FILE]
            if (remoteFoldersMeta != null) {
                val jsonText = driveClient.downloadTextFile(token, remoteFoldersMeta.id)
                val remoteFolders = runCatching {
                    repository.json.decodeFromString<List<RemoteFolderBundle>>(jsonText)
                }.getOrDefault(emptyList())
                remoteFolders.forEach { repository.importFolderBundle(it) }
            }
            val mergedFolders = repository.getAllFolders().map { repository.exportFolderBundle(it) }
            driveClient.uploadOrUpdateJson(
                token = token,
                folderId = folderId,
                fileName = GoogleDriveClient.FOLDERS_FILE,
                jsonContent = repository.json.encodeToString(mergedFolders),
                existingFileId = remoteFoldersMeta?.id,
                mode = mode
            )

            // 2. Pull remote notes (own folder + sharedWithMe live notes!) & resolve conflicts
            _statusText.value = "Pulling notes from Drive..."
            val localNotesById = repository.getAllNotes().associateBy { it.id }.toMutableMap()
            val sharedWithMe = runCatching { driveClient.listSharedWithMeNotes(token) }.getOrDefault(emptyList())
            val noteFiles = (remoteFiles + sharedWithMe)
                .distinctBy { it.id }
                .filter {
                    it.name.startsWith(GoogleDriveClient.NOTE_PREFIX) &&
                        it.name.endsWith(GoogleDriveClient.NOTE_SUFFIX)
                }
            val strategy = prefs.conflictStrategy.value

            for (fileMeta in noteFiles) {
                val remoteJson = driveClient.downloadTextFile(token, fileMeta.id)
                val remoteBundle = runCatching {
                    repository.json.decodeFromString<RemoteNoteBundle>(remoteJson)
                }.getOrNull() ?: continue

                val localNote = localNotesById[remoteBundle.id]
                when {
                    localNote == null -> {
                        val imported = repository.importNoteBundle(remoteBundle, driveFileId = fileMeta.id)
                        localNotesById[imported.id] = imported
                        pulled++
                    }

                    !localNote.isDirty && remoteBundle.updatedAt > localNote.updatedAt -> {
                        val imported = repository.importNoteBundle(remoteBundle, driveFileId = fileMeta.id)
                        localNotesById[imported.id] = imported
                        pulled++
                    }

                    localNote.isDirty && remoteBundle.updatedAt != localNote.updatedAt &&
                        remoteBundle.deviceId != prefs.deviceId -> {
                        // True conflict! Resolve per user's strategy
                        conflicts++
                        when (strategy) {
                            ConflictStrategy.NEWEST_WINS -> {
                                if (remoteBundle.updatedAt > localNote.updatedAt) {
                                    val imported = repository.importNoteBundle(remoteBundle, driveFileId = fileMeta.id)
                                    localNotesById[imported.id] = imported
                                    pulled++
                                }
                            }
                            ConflictStrategy.REMOTE_WINS -> {
                                val imported = repository.importNoteBundle(remoteBundle, driveFileId = fileMeta.id)
                                localNotesById[imported.id] = imported
                                pulled++
                            }
                            ConflictStrategy.LOCAL_WINS -> {
                                // Keep local dirty so push step overwrites remote
                            }
                            ConflictStrategy.KEEP_BOTH -> {
                                // Save remote as a sibling copy so nothing is ever lost
                                val copyId = UUID.randomUUID().toString()
                                repository.importNoteBundle(
                                    bundle = remoteBundle,
                                    driveFileId = null,
                                    overrideId = copyId,
                                    titleSuffix = " (Drive Copy)"
                                )
                                pulled++
                            }
                        }
                    }
                }
            }

            // 3. Push dirty local notes to Drive
            _statusText.value = "Uploading local changes..."
            val dirtyNotes = repository.getDirtyNotes()
            for (note in dirtyNotes) {
                val bundle = repository.exportNoteBundle(note)
                val fileName = "${GoogleDriveClient.NOTE_PREFIX}${note.id}${GoogleDriveClient.NOTE_SUFFIX}"
                val existingRemoteId = note.driveFileId ?: remoteByName[fileName]?.id
                val uploadedId = driveClient.uploadOrUpdateJson(
                    token = token,
                    folderId = folderId,
                    fileName = fileName,
                    jsonContent = repository.json.encodeToString(bundle),
                    existingFileId = existingRemoteId,
                    mode = mode
                )
                repository.markNoteSynced(note.id, uploadedId)
                pushed++
            }

            val now = System.currentTimeMillis()
            prefs.setLastSyncTimestamp(now)
            val summary = "Synced OK • ↑$pushed ↓$pulled" + if (conflicts > 0) " • Conflicts:$conflicts" else ""
            repository.logSync("FULL", "SUCCESS", summary, pushed + pulled)
            _statusText.value = summary
            SyncResult(true, pushed, pulled, conflicts, summary)
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Sync error"
            repository.logSync("FULL", "ERROR", msg)
            _statusText.value = msg
            SyncResult(false, message = msg)
        } finally {
            _isSyncing.value = false
            mutex.unlock()
        }
    }
}
