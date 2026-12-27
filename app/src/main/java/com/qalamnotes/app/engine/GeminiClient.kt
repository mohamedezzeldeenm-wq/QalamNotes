package com.qalamnotes.app.engine

import android.util.Base64
import com.qalamnotes.app.data.model.MeetingLanguageHint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class MeetingTranscriptionResult(
    val transcript: String,
    val summary: String = "",
    val actionItems: List<String> = emptyList()
)

sealed class GeminiResult {
    data class Success(val data: MeetingTranscriptionResult) : GeminiResult()
    data class Error(val message: String, val isMissingKey: Boolean = false) : GeminiResult()
}

/**
 * Lightweight HTTPS-only client for Google Gemini audio transcription & meeting summarization.
 * Supports Arabic, English, and mixed Arabic/English speech.
 * Automatically switches between inline Base64 (<= 14 MB) and Gemini Files API resumable upload (> 14 MB).
 */
class GeminiClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    suspend fun transcribeMeeting(
        apiKey: String,
        model: String,
        audioFile: File,
        languageHint: MeetingLanguageHint,
        includeSummary: Boolean
    ): GeminiResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext GeminiResult.Error(
                "Gemini API Key is missing. Add it in Settings → Google Gemini AI.",
                isMissingKey = true
            )
        }
        if (!audioFile.exists() || audioFile.length() == 0L) {
            return@withContext GeminiResult.Error("Audio file not found or empty")
        }

        val mimeType = when (audioFile.extension.lowercase()) {
            "mp3" -> "audio/mp3"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "aac" -> "audio/aac"
            else -> "audio/mp4"
        }

        var uploadedFileName: String? = null
        try {
            val audioPart = if (audioFile.length() <= MAX_INLINE_BYTES) {
                val base64 = Base64.encodeToString(audioFile.readBytes(), Base64.NO_WRAP)
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", mimeType)
                        .put("data", base64)
                )
            } else {
                val uploaded = uploadViaFilesApi(cleanKey, audioFile, mimeType)
                uploadedFileName = uploaded.name
                waitUntilFileActive(cleanKey, uploaded.name)
                JSONObject().put(
                    "file_data",
                    JSONObject()
                        .put("mime_type", mimeType)
                        .put("file_uri", uploaded.uri)
                )
            }

            val prompt = buildPrompt(languageHint, includeSummary)
            val requestBodyJson = JSONObject()
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray()
                                .put(JSONObject().put("text", prompt))
                                .put(audioPart)
                        )
                    )
                )
                .put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", 0.15)
                        if (includeSummary) {
                            put("responseMimeType", "application/json")
                        }
                    }
                )

            val url = "$BASE_URL/v1beta/models/$model:generateContent"
            val req = Request.Builder()
                .url(url)
                .header("x-goog-api-key", cleanKey)
                .post(requestBodyJson.toString().toRequestBody(JSON_MEDIA))
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext GeminiResult.Error(extractApiError(resp.code, raw))
                }
                val text = extractCandidateText(raw)
                if (text.isBlank()) {
                    return@withContext GeminiResult.Error("Gemini returned an empty transcript")
                }
                val parsed = parseResponse(text, includeSummary)
                GeminiResult.Success(parsed)
            }
        } catch (e: Exception) {
            GeminiResult.Error(e.localizedMessage ?: "Gemini request failed")
        } finally {
            // Delete remote temporary audio file right after transcription for user privacy
            uploadedFileName?.let { name ->
                runCatching { deleteRemoteFile(cleanKey, name) }
            }
        }
    }

    suspend fun testApiKey(apiKey: String, model: String): Result<String> =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("API Key is empty"))
            }
            runCatching {
                val payload = JSONObject().put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", "Reply with OK only."))
                        )
                    )
                )
                val req = Request.Builder()
                    .url("$BASE_URL/v1beta/models/$model:generateContent")
                    .header("x-goog-api-key", cleanKey)
                    .post(payload.toString().toRequestBody(JSON_MEDIA))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IOException(extractApiError(resp.code, raw))
                    }
                    extractCandidateText(raw).ifBlank { "OK" }
                }
            }
        }

    private data class UploadedFile(val name: String, val uri: String)

    private fun uploadViaFilesApi(apiKey: String, file: File, mimeType: String): UploadedFile {
        val numBytes = file.length()
        val initMeta = JSONObject().put(
            "file",
            JSONObject().put("display_name", file.name)
        )
        val initReq = Request.Builder()
            .url("$BASE_URL/upload/v1beta/files")
            .header("x-goog-api-key", apiKey)
            .header("X-Goog-Upload-Protocol", "resumable")
            .header("X-Goog-Upload-Command", "start")
            .header("X-Goog-Upload-Header-Content-Length", numBytes.toString())
            .header("X-Goog-Upload-Header-Content-Type", mimeType)
            .post(initMeta.toString().toRequestBody(JSON_MEDIA))
            .build()

        val uploadUrl = http.newCall(initReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("Files API init failed: HTTP ${resp.code}")
            }
            resp.header("X-Goog-Upload-URL")
                ?: throw IOException("Missing X-Goog-Upload-URL header")
        }

        val uploadReq = Request.Builder()
            .url(uploadUrl)
            .header("X-Goog-Upload-Offset", "0")
            .header("X-Goog-Upload-Command", "upload, finalize")
            .post(file.asRequestBody(mimeType.toMediaType()))
            .build()

        return http.newCall(uploadReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("Files API upload failed: HTTP ${resp.code} $raw")
            }
            val fileObj = JSONObject(raw).getJSONObject("file")
            UploadedFile(
                name = fileObj.getString("name"),
                uri = fileObj.getString("uri")
            )
        }
    }

    private suspend fun waitUntilFileActive(apiKey: String, fileName: String) {
        repeat(20) {
            val req = Request.Builder()
                .url("$BASE_URL/v1beta/$fileName")
                .header("x-goog-api-key", apiKey)
                .get()
                .build()
            val state = http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return
                JSONObject(resp.body?.string().orEmpty()).optString("state", "ACTIVE")
            }
            if (state == "ACTIVE") return
            if (state == "FAILED") throw IOException("Gemini audio processing failed")
            delay(1500)
        }
    }

    private fun deleteRemoteFile(apiKey: String, fileName: String) {
        val req = Request.Builder()
            .url("$BASE_URL/v1beta/$fileName")
            .header("x-goog-api-key", apiKey)
            .delete()
            .build()
        http.newCall(req).execute().close()
    }

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com"
        private const val MAX_INLINE_BYTES = 14L * 1024L * 1024L // 14 MB safe inline limit
        private val JSON_MEDIA = "application/json; charset=UTF-8".toMediaType()

        fun buildPrompt(hint: MeetingLanguageHint, includeSummary: Boolean): String {
            val langInstruction = when (hint) {
                MeetingLanguageHint.ARABIC ->
                    "The audio is primarily in Arabic (Egyptian or Modern Standard Arabic, possibly with some English terms). Transcribe accurately in Arabic script while keeping English technical words as spoken."
                MeetingLanguageHint.ENGLISH ->
                    "The audio is primarily in English. Transcribe accurately in English."
                MeetingLanguageHint.AUTO ->
                    "Automatically detect the spoken language (Arabic, English, or mixed Arabic-English). Preserve the exact language spoken in each phrase."
            }

            return if (includeSummary) {
                """
                You are an expert meeting transcriber and note-taker.
                $langInstruction
                Label different speakers if distinguishable (e.g., Speaker 1 / المتحدث 1).
                Return ONLY valid JSON with this exact schema:
                {
                  "transcript": "full verbatim transcript with paragraph breaks",
                  "summary": "concise bullet-point meeting summary in the dominant language of the audio",
                  "action_items": ["short concrete task 1", "short concrete task 2"]
                }
                Do not invent content that was not spoken.
                """.trimIndent()
            } else {
                """
                You are an expert audio transcriber.
                $langInstruction
                Output a clean, accurate, verbatim transcript with natural punctuation and paragraph breaks. Label speakers if distinguishable (e.g., Speaker 1 / المتحدث 1). Output ONLY the transcript text with no extra commentary.
                """.trimIndent()
            }
        }

        private val jsonParser = Json { ignoreUnknownKeys = true }

        fun extractCandidateText(rawResponseJson: String): String {
            return runCatching {
                val root = jsonParser.parseToJsonElement(rawResponseJson).jsonObject
                val candidates = root["candidates"]?.jsonArray ?: return ""
                if (candidates.isEmpty()) return ""
                val parts = candidates[0].jsonObject["content"]?.jsonObject?.get("parts")?.jsonArray
                    ?: return ""
                parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                    .filter { it.isNotBlank() }
                    .joinToString("\n")
                    .trim()
            }.getOrDefault("")
        }

        fun parseResponse(text: String, expectJson: Boolean): MeetingTranscriptionResult {
            if (!expectJson) {
                return MeetingTranscriptionResult(transcript = text.trim())
            }
            val cleaned = text.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            return runCatching {
                val obj = jsonParser.parseToJsonElement(cleaned).jsonObject
                val transcript = obj["transcript"]?.jsonPrimitive?.contentOrNull?.trim()
                    .takeUnless { it.isNullOrBlank() } ?: text.trim()
                val summary = obj["summary"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val actions = (obj["action_items"] as? JsonArray)
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                MeetingTranscriptionResult(transcript, summary, actions)
            }.getOrElse {
                MeetingTranscriptionResult(transcript = text.trim())
            }
        }

        fun extractApiError(code: Int, raw: String): String {
            val msg = runCatching {
                (jsonParser.parseToJsonElement(raw) as? JsonObject)
                    ?.get("error")?.jsonObject
                    ?.get("message")?.jsonPrimitive?.contentOrNull
            }.getOrNull().orEmpty()
            return if (msg.isNotBlank()) "Gemini API HTTP $code: $msg" else "Gemini API HTTP $code"
        }
    }
}
