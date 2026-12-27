package com.qalamnotes.app.engine

import android.content.Context
import android.net.Uri
import com.qalamnotes.app.data.model.AudioAttachment
import com.qalamnotes.app.data.model.ChecklistItem
import com.qalamnotes.app.data.model.ImageAttachment
import com.qalamnotes.app.data.model.RemoteNoteBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exports & imports QalamNotes in multiple shareable formats:
 * - `.qnote` (full-fidelity portable QalamNotes bundle for Android/Windows/MacBook)
 * - `.docx`  (real OOXML Microsoft Word document with Arabic RTL, checklists, transcripts & images)
 * - Plain Text / Markdown (for sharing with Samsung Notes, Apple Notes, Google Keep, WhatsApp, etc.)
 */
object NoteExporter {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    suspend fun exportAsQnote(
        outputFile: File,
        bundle: RemoteNoteBundle
    ): File = withContext(Dispatchers.IO) {
        outputFile.writeText(json.encodeToString(bundle), Charsets.UTF_8)
        outputFile
    }

    suspend fun readQnoteFromUri(context: Context, uri: Uri): RemoteNoteBundle? =
        withContext(Dispatchers.IO) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                } ?: return@withContext null
                json.decodeFromString<RemoteNoteBundle>(text)
            }.getOrNull()
        }

    fun formatAsShareText(
        title: String,
        bodyText: String,
        checklist: List<ChecklistItem>,
        audioAttachments: List<AudioAttachment>
    ): String = buildString {
        if (title.isNotBlank()) {
            appendLine(title)
            appendLine("—".repeat(minOf(24, title.length.coerceAtLeast(6))))
        }
        if (bodyText.isNotBlank()) {
            appendLine(bodyText)
            appendLine()
        }
        if (checklist.isNotEmpty()) {
            checklist.forEach { item ->
                append(if (item.isChecked) "☑ " else "☐ ")
                appendLine(item.text)
            }
            appendLine()
        }
        audioAttachments.forEach { rec ->
            if (rec.summary.isNotBlank()) {
                appendLine("[${rec.title} — Summary]")
                appendLine(rec.summary)
                appendLine()
            }
            if (rec.transcript.isNotBlank()) {
                appendLine("[${rec.title} — Transcript]")
                appendLine(rec.transcript)
                appendLine()
            }
        }
    }.trim()

    /**
     * Generates a genuine OOXML Word (.docx) document supporting Arabic RTL, headings,
     * checklists, meeting summaries/transcripts, and embedded JPEG/PNG images.
     */
    suspend fun exportAsDocx(
        outputFile: File,
        title: String,
        bodyText: String,
        checklist: List<ChecklistItem>,
        audioAttachments: List<AudioAttachment>,
        images: List<ImageAttachment>
    ): File = withContext(Dispatchers.IO) {
        val validImages = images.mapIndexedNotNull { idx, img ->
            val f = File(img.filePath)
            if (!f.exists() || f.length() == 0L) null
            else {
                val ext = f.extension.lowercase().let { if (it == "png") "png" else "jpeg" }
                Triple("rIdImg${idx + 1}", "image${idx + 1}.$ext", f)
            }
        }

        val documentXml = buildDocxDocumentXml(
            title = title,
            bodyText = bodyText,
            checklist = checklist,
            audioAttachments = audioAttachments,
            imageRIds = validImages.map { it.first }
        )

        val relsXml = buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            appendLine("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            appendLine("""  <Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
            validImages.forEach { (rId, name, _) ->
                appendLine("""  <Relationship Id="$rId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/$name"/>""")
            }
            appendLine("""</Relationships>""")
        }

        val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="jpeg" ContentType="image/jpeg"/>
  <Default Extension="jpg" ContentType="image/jpeg"/>
  <Default Extension="png" ContentType="image/png"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""

        val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
    <w:name w:val="Normal"/>
    <w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:cs="Arial"/><w:sz w:val="22"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading1">
    <w:name w:val="heading 1"/>
    <w:pPr><w:spacing w:before="120" w:after="160"/></w:pPr>
    <w:rPr><w:b/><w:color w:val="1E3A8A"/><w:sz w:val="40"/><w:szCs w:val="40"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading2">
    <w:name w:val="heading 2"/>
    <w:pPr><w:spacing w:before="200" w:after="80"/></w:pPr>
    <w:rPr><w:b/><w:color w:val="2563EB"/><w:sz w:val="28"/><w:szCs w:val="28"/></w:rPr>
  </w:style>
</w:styles>"""

        ZipOutputStream(FileOutputStream(outputFile)).use { zos ->
            fun putText(entryName: String, content: String) {
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            putText("[Content_Types].xml", contentTypesXml)
            putText("_rels/.rels", rootRelsXml)
            putText("word/document.xml", documentXml)
            putText("word/styles.xml", stylesXml)
            putText("word/_rels/document.xml.rels", relsXml)
            validImages.forEach { (_, name, file) ->
                zos.putNextEntry(ZipEntry("word/media/$name"))
                FileInputStream(file).use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
        outputFile
    }

    /**
     * Exposed for pure JVM unit testing of generated OOXML document markup.
     */
    fun buildDocxDocumentXml(
        title: String,
        bodyText: String,
        checklist: List<ChecklistItem>,
        audioAttachments: List<AudioAttachment>,
        imageRIds: List<String> = emptyList()
    ): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        appendLine("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">""")
        appendLine("  <w:body>")

        if (title.isNotBlank()) {
            appendLine(wordParagraph(title, styleId = "Heading1"))
        }

        if (bodyText.isNotBlank()) {
            bodyText.lines().forEach { line ->
                appendLine(wordParagraph(line))
            }
        }

        if (checklist.isNotEmpty()) {
            appendLine(wordParagraph("Checklist", styleId = "Heading2"))
            checklist.forEach { item ->
                val prefix = if (item.isChecked) "☑ " else "☐ "
                appendLine(wordParagraph(prefix + item.text))
            }
        }

        audioAttachments.forEach { rec ->
            if (rec.summary.isNotBlank()) {
                appendLine(wordParagraph("${rec.title} — Summary", styleId = "Heading2"))
                rec.summary.lines().forEach { appendLine(wordParagraph(it)) }
            }
            if (rec.transcript.isNotBlank()) {
                appendLine(wordParagraph("${rec.title} — Transcript", styleId = "Heading2"))
                rec.transcript.lines().forEach { appendLine(wordParagraph(it)) }
            }
        }

        imageRIds.forEachIndexed { idx, rId ->
            appendLine(wordImageParagraph(rId, idx + 1))
        }

        appendLine("""    <w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1080" w:right="1080" w:bottom="1080" w:left="1080"/></w:sectPr>""")
        appendLine("  </w:body>")
        appendLine("</w:document>")
    }

    private fun wordParagraph(text: String, styleId: String? = null): String {
        val isRtl = containsArabic(text)
        val escaped = xmlEscape(text)
        val pPr = buildString {
            append("<w:pPr>")
            if (styleId != null) append("""<w:pStyle w:val="$styleId"/>""")
            if (isRtl) append("<w:bidi/>")
            append("</w:pPr>")
        }
        val rPr = if (isRtl) "<w:rPr><w:rtl/></w:rPr>" else ""
        return """    <w:p>$pPr<w:r>$rPr<w:t xml:space="preserve">$escaped</w:t></w:r></w:p>"""
    }

    private fun wordImageParagraph(rId: String, id: Int): String = """    <w:p><w:r><w:drawing>
      <wp:inline distT="0" distB="0" distL="0" distR="0">
        <wp:extent cx="4572000" cy="3048000"/>
        <wp:docPr id="$id" name="Image $id"/>
        <a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">
          <pic:pic>
            <pic:nvPicPr><pic:cNvPr id="$id" name="Image $id"/><pic:cNvPicPr/></pic:nvPicPr>
            <pic:blipFill><a:blip r:embed="$rId"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>
            <pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="4572000" cy="3048000"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr>
          </pic:pic>
        </a:graphicData></a:graphic>
      </wp:inline>
    </w:drawing></w:r></w:p>"""

    fun containsArabic(text: String): Boolean =
        text.any { ch -> ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' || ch in '\u08A0'..'\u08FF' }

    fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
