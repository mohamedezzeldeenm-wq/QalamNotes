package com.qalamnotes.app

import android.app.Application
import com.qalamnotes.app.core.security.LockManager
import com.qalamnotes.app.core.storage.FileManager
import com.qalamnotes.app.core.storage.OpenTabsManager
import com.qalamnotes.app.core.storage.PreferencesManager
import com.qalamnotes.app.data.local.AppDatabase
import com.qalamnotes.app.data.repository.NotesRepository
import com.qalamnotes.app.engine.AudioEngine
import com.qalamnotes.app.engine.GeminiClient
import com.qalamnotes.app.sync.GoogleDriveClient
import com.qalamnotes.app.sync.LiveCollabEngine
import com.qalamnotes.app.sync.LocalBackupManager
import com.qalamnotes.app.sync.SyncEngine
import com.qalamnotes.app.sync.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class QalamNotesApp : Application() {

    lateinit var prefs: PreferencesManager
        private set
    lateinit var fileManager: FileManager
        private set
    lateinit var database: AppDatabase
        private set
    lateinit var repository: NotesRepository
        private set
    lateinit var lockManager: LockManager
        private set
    lateinit var driveClient: GoogleDriveClient
        private set
    lateinit var syncEngine: SyncEngine
        private set
    lateinit var liveCollabEngine: LiveCollabEngine
        private set
    lateinit var backupManager: LocalBackupManager
        private set
    lateinit var audioEngine: AudioEngine
        private set
    lateinit var geminiClient: GeminiClient
        private set
    lateinit var openTabsManager: OpenTabsManager
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        prefs = PreferencesManager(this)
        fileManager = FileManager(this)
        database = AppDatabase.getInstance(this)
        repository = NotesRepository(database, prefs)
        lockManager = LockManager(prefs)
        driveClient = GoogleDriveClient(this)
        syncEngine = SyncEngine(driveClient, repository, prefs)
        liveCollabEngine = LiveCollabEngine(driveClient, repository, prefs)
        backupManager = LocalBackupManager(this, repository, fileManager, prefs)
        audioEngine = AudioEngine(this)
        geminiClient = GeminiClient()
        openTabsManager = OpenTabsManager()

        appScope.launch {
            repository.seedInitialDataIfNeeded()
            repository.purgeExpiredTrashIfEnabled()
        }

        SyncWorker.schedule(
            context = this,
            enabled = prefs.autoSync.value,
            wifiOnly = prefs.wifiOnly.value,
            batteryNotLow = prefs.batterySaverSync.value,
            chargingOnly = prefs.chargingOnlySync.value
        )
    }
}
