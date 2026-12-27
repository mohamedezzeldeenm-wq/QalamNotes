package com.qalamnotes.app

import com.qalamnotes.app.data.model.MeetingLanguageHint
import com.qalamnotes.app.engine.GeminiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiClientTest {

    @Test
    fun extractsCandidateText() {
        val raw = """
            {
              "candidates": [
                { "content": { "parts": [ { "text": "أهلاً بكم في الاجتماع" } ] } }
              ]
            }
        """.trimIndent()
        assertEquals("أهلاً بكم في الاجتماع", GeminiClient.extractCandidateText(raw))
    }

    @Test
    fun parsesStructuredSummaryAndActions() {
        val json = """
            ```json
            {
              "transcript": "Speaker 1: Let's ship v1.2 today.",
              "summary": "• Launch v1.2",
              "action_items": ["Upload APK", "Update README"]
            }
            ```
        """.trimIndent()
        val parsed = GeminiClient.parseResponse(json, expectJson = true)
        assertTrue(parsed.transcript.contains("v1.2"))
        assertEquals("• Launch v1.2", parsed.summary)
        assertEquals(2, parsed.actionItems.size)
        assertEquals("Upload APK", parsed.actionItems[0])
    }

    @Test
    fun buildsArabicPrompt() {
        val prompt = GeminiClient.buildPrompt(MeetingLanguageHint.ARABIC, includeSummary = false)
        assertTrue(prompt.contains("Arabic"))
    }
}
