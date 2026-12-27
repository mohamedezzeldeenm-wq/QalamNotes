package com.qalamnotes.app.core.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

class FileManager(private val context: Context) {

    val mediaDir: File = File(context.filesDir, "media").apply { mkdirs() }
    val pdfDir: File = File(context.filesDir, "pdfs").apply { mkdirs() }
    val exportsDir: File = File(context.filesDir, "exports").apply { mkdirs() }
    val backupsDir: File = File(context.filesDir, "backups").apply { mkdirs() }

    fun copyUriToMedia(uri: Uri, extension: String = "jpg"): File? {
        return runCatching {
            val file = File(mediaDir, "img_${UUID.randomUUID()}.$extension")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            file
        }.getOrNull()
    }

    fun copyUriToPdf(uri: Uri): File? {
        return runCatching {
            val file = File(pdfDir, "pdf_${UUID.randomUUID()}.pdf")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            file
        }.getOrNull()
    }

    fun createAudioFile(): File = File(mediaDir, "rec_${System.currentTimeMillis()}.m4a")

    fun createExportPdfFile(title: String): File {
        val safeName = safeBaseName(title)
        return File(exportsDir, "${safeName}_${System.currentTimeMillis()}.pdf")
    }

    fun createExportQnoteFile(title: String): File {
        val safeName = safeBaseName(title)
        return File(exportsDir, "${safeName}.qnote")
    }

    fun createExportDocxFile(title: String): File {
        val safeName = safeBaseName(title)
        return File(exportsDir, "${safeName}_${System.currentTimeMillis()}.docx")
    }

    fun copyUriToPptx(uri: Uri): File? {
        return runCatching {
            val file = File(pdfDir, "pptx_${UUID.randomUUID()}.pptx")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            file
        }.getOrNull()
    }

    private fun safeBaseName(title: String): String =
        title.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF_-]"), "_")
            .take(40)
            .ifBlank { "QalamNote" }

    fun createBackupZipFile(): File =
        File(backupsDir, "QalamNotes_Backup_${System.currentTimeMillis()}.zip")

    fun shareFile(file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun shareText(title: String, body: String, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun getUriForFile(file: File): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
}
