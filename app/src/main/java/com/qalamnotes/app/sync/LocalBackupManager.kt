package com.qalamnotes.app.sync

import android.content.Context
import android.net.Uri
import com.qalamnotes.app.core.storage.FileManager
import com.qalamnotes.app.core.storage.PreferencesManager
import com.qalamnotes.app.data.model.BackupManifest
import com.qalamnotes.app.data.repository.NotesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class LocalBackupManager(
    private val context: Context,
    private val repository: NotesRepository,
    private val fileManager: FileManager,
    private val prefs: PreferencesManager
) {
    /**
     * Create a complete portable ZIP archive containing all notes, ink strokes, folders, tags,
     * images, voice recordings, and attached PDFs.
     */
    suspend fun exportBackupZip(): File = withContext(Dispatchers.IO) {
        val outZip = fileManager.createBackupZipFile()
        val folders = repository.getAllFolders().map { repository.exportFolderBundle(it) }
        val notes = repository.getAllNotes().map { repository.exportNoteBundle(it) }
        val manifest = BackupManifest(
            version = 1,
            exportedAt = System.currentTimeMillis(),
            deviceId = prefs.deviceId,
            folders = folders,
            notes = notes
        )
        val manifestJson = repository.json.encodeToString(manifest)

        ZipOutputStream(FileOutputStream(outZip)).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(manifestJson.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            fileManager.mediaDir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    zos.putNextEntry(ZipEntry("media/${file.name}"))
                    FileInputStream(file).use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }

            fileManager.pdfDir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    zos.putNextEntry(ZipEntry("pdfs/${file.name}"))
                    FileInputStream(file).use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
        repository.logSync("BACKUP", "SUCCESS", "ZIP exported (${notes.size} notes)", notes.size)
        outZip
    }

    /**
     * Restore notes, folders, ink strokes, and media files from a QalamNotes ZIP backup URI.
     */
    suspend fun importBackupZip(uri: Uri): Int = withContext(Dispatchers.IO) {
        var manifestText: String? = null
        val mediaCanonical = fileManager.mediaDir.canonicalPath + File.separator
        val pdfCanonical = fileManager.pdfDir.canonicalPath + File.separator
        val maxEntryBytes = 80L * 1024L * 1024L // 80 MB safety cap per entry
        var entryCount = 0

        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > 2_000) {
                        throw SecurityException("Backup archive has too many entries")
                    }
                    val name = entry.name
                    when {
                        name == "manifest.json" -> {
                            val bytes = readCappedBytes(zis, 25L * 1024L * 1024L)
                            manifestText = bytes.toString(Charsets.UTF_8)
                        }
                        name.startsWith("media/") && !entry.isDirectory -> {
                            val fileName = File(name).name
                            if (fileName.isNotBlank() && !fileName.contains("..")) {
                                val dest = File(fileManager.mediaDir, fileName)
                                if (!dest.canonicalPath.startsWith(mediaCanonical)) {
                                    throw SecurityException("Unsafe media path in backup: $name")
                                }
                                FileOutputStream(dest).use { out -> copyCapped(zis, out, maxEntryBytes) }
                            }
                        }
                        name.startsWith("pdfs/") && !entry.isDirectory -> {
                            val fileName = File(name).name
                            if (fileName.isNotBlank() && !fileName.contains("..")) {
                                val dest = File(fileManager.pdfDir, fileName)
                                if (!dest.canonicalPath.startsWith(pdfCanonical)) {
                                    throw SecurityException("Unsafe PDF path in backup: $name")
                                }
                                FileOutputStream(dest).use { out -> copyCapped(zis, out, maxEntryBytes) }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: throw IllegalStateException("Cannot open backup file")

        val jsonStr = manifestText ?: throw IllegalStateException("Invalid backup ZIP (missing manifest.json)")
        val manifest = repository.json.decodeFromString<BackupManifest>(jsonStr)

        manifest.folders.forEach { repository.importFolderBundle(it) }
        var restored = 0
        manifest.notes.forEach { bundle ->
            // Rebind local media paths safely after restore
            val fixedImages = bundle.imageAttachments.map { img ->
                img.copy(filePath = File(fileManager.mediaDir, File(img.filePath).name).absolutePath)
            }
            val fixedAudio = bundle.audioAttachments.map { aud ->
                aud.copy(filePath = File(fileManager.mediaDir, File(aud.filePath).name).absolutePath)
            }
            val imported = repository.importNoteBundle(
                bundle.copy(imageAttachments = fixedImages, audioAttachments = fixedAudio)
            )
            val pdfName = bundle.pdfFileName
            if (!pdfName.isNullOrBlank()) {
                val pdfFile = File(fileManager.pdfDir, pdfName)
                if (pdfFile.exists()) {
                    repository.saveNote(imported.copy(pdfPath = pdfFile.absolutePath))
                }
            }
            restored++
        }
        repository.logSync("RESTORE", "SUCCESS", "Restored $restored notes from ZIP", restored)
        restored
    }

    private fun readCappedBytes(input: ZipInputStream, maxBytes: Long): ByteArray {
        val baos = java.io.ByteArrayOutputStream()
        copyCapped(input, baos, maxBytes)
        return baos.toByteArray()
    }

    private fun copyCapped(input: ZipInputStream, output: java.io.OutputStream, maxBytes: Long) {
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw SecurityException("Backup entry exceeds safety size limit")
            }
            output.write(buffer, 0, read)
        }
    }
}
