package com.qalamnotes.app

import com.qalamnotes.app.data.model.AudioAttachment
import com.qalamnotes.app.data.model.ChecklistItem
import com.qalamnotes.app.data.model.DrawingStroke
import com.qalamnotes.app.data.model.RemoteNoteBundle
import com.qalamnotes.app.data.model.StrokePoint
import com.qalamnotes.app.engine.GeminiClient
import com.qalamnotes.app.engine.NoteExporter
import com.qalamnotes.app.engine.PptxConverter
import com.qalamnotes.app.sync.LiveCollabEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportAndCollabTest {

    @Test
    fun normalizesGeminiAudioMimeTypes() {
        assertEquals("audio/m4a", GeminiClient.normalizeAudioMimeType("meeting.m4a"))
        assertEquals("audio/webm", GeminiClient.normalizeAudioMimeType("audio/webm;codecs=opus"))
        assertEquals("audio/m4a", GeminiClient.normalizeAudioMimeType("audio/x-m4a"))
        assertEquals("audio/mp3", GeminiClient.normalizeAudioMimeType("call.mp3"))
        assertEquals("audio/wav", GeminiClient.normalizeAudioMimeType("clip.wav"))
    }

    @Test
    fun buildsFallbackModelListWithoutDuplicates() {
        val list = GeminiClient.buildModelFallbackList("gemini-2.5-flash")
        assertEquals(listOf("gemini-2.5-flash", "gemini-2.0-flash"), list)
    }

    @Test
    fun generatesValidDocxXmlWithArabicRtlAndChecklist() {
        val xml = NoteExporter.buildDocxDocumentXml(
            title = "محضر الاجتماع & Notes",
            bodyText = "تم الاتفاق على الإطلاق اليوم",
            checklist = listOf(ChecklistItem("c1", "رفع النسخة", isChecked = true)),
            audioAttachments = listOf(AudioAttachment("a1", "/x.m4a", "Meeting 1", summary = "ملخص سريع", transcript = "مرحباً بكم"))
        )
        assertTrue(xml.contains("<w:bidi/>"))
        assertTrue(xml.contains("<w:rtl/>"))
        assertTrue(xml.contains("&amp;"))
        assertTrue(xml.contains("☑ رفع النسخة"))
        assertTrue(xml.contains("ملخص سريع"))
    }

    @Test
    fun extractsPptxSlideParagraphsAndImageTargets() {
        val slideXml = """
            <p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
              <a:p><a:r><a:t>عنوان الشريحة</a:t></a:r></a:p>
              <a:p><a:r><a:t>Point 1 &amp; 2</a:t></a:r></a:p>
            </p:sld>
        """.trimIndent()
        val relsXml = """
            <Relationships>
              <Relationship Id="rId2" Target="../media/image1.png"/>
              <Relationship Id="rId3" Target="../media/photo.jpeg"/>
            </Relationships>
        """.trimIndent()
        val paras = PptxConverter.extractParagraphsFromXml(slideXml)
        assertEquals(listOf("عنوان الشريحة", "Point 1 & 2"), paras)
        assertEquals(listOf("image1.png", "photo.jpeg"), PptxConverter.extractImageTargetsFromRels(relsXml))
    }

    @Test
    fun mergesConcurrentCollaboratorStrokesAndChecklistWithoutLoss() {
        val local = RemoteNoteBundle(
            id = "n1",
            title = "Shared",
            bodyText = "Draft A",
            checklist = listOf(ChecklistItem("t1", "Task 1")),
            strokes = listOf(DrawingStroke("s_local", pageIndex = 0, points = listOf(StrokePoint(1f, 2f)))),
            createdAt = 100L,
            updatedAt = 200L,
            deviceId = "devA",
            collaborators = listOf("alice@gmail.com")
        )
        val remote = RemoteNoteBundle(
            id = "n1",
            title = "Shared",
            bodyText = "Draft B",
            checklist = listOf(ChecklistItem("t2", "Task 2")),
            strokes = listOf(DrawingStroke("s_remote", pageIndex = 1, points = listOf(StrokePoint(3f, 4f)))),
            createdAt = 100L,
            updatedAt = 300L,
            deviceId = "devB",
            collaborators = listOf("bob@gmail.com"),
            lastEditedBy = "bob@gmail.com"
        )
        val merged = LiveCollabEngine.mergeBundles(local, remote, "devA", "alice@gmail.com")
        assertEquals(2, merged.strokes.size)
        assertEquals(2, merged.checklist.size)
        assertEquals(2, merged.collaborators.size)
        assertEquals(2, merged.pageCount) // auto-expanded for remote pageIndex 1!
        assertEquals("Draft B", merged.bodyText)
        assertTrue(merged.isSharedLive)
    }
}
