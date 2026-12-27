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
    val actionItems: List<String> = emptyList(),
    val modelUsed: String = ""
)

sealed class GeminiResult {
    data class Success(val data: MeetingTranscriptionResult) : GeminiResult()
    data class Error(val message: String, val isMissingKey: Boolean = false) : GeminiResult()
}

/**
 * Lightweight HTTPS-only client for Google Gemini audio transcription & meeting summarization.
 * Fixes MIME type mapping (official `audio/m4a`, `audio/webm`, `audio/mp3`, `audio/wav`, etc.),
 * handles inline Base64 (<= 14 MB) and Files API resumable upload (> 14 MB),
 * and retries automatically with fallback Gemini models on HTTP 404 model-not-found errors.
 */
class GeminiClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .readTimeout(240, TimeUnit.SECONDS)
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
                "Gemini API Key is missing. Tap the Gemini ✦ icon or open Settings to add it.",
                isMissingKey = true
            )
        }
        if (!audioFile.exists() || audioFile.length() == 0L) {
            return@withContext GeminiResult.Error("Audio file not found or empty")
        }

        val mimeType = normalizeAudioMimeType(audioFile.name)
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
                .toString()

            val candidateModels = buildModelFallbackList(model)
            var lastError = "Gemini request failed"

            for (candidateModel in candidateModels) {
                val url = "$BASE_URL/v1beta/models/$candidateModel:generateContent"
                val req = Request.Builder()
                    .url(url)
                    .header("x-goog-api-key", cleanKey)
                    .post(requestBodyJson.toRequestBody(JSON_MEDIA))
                    .build()

                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val text = extractCandidateText(raw)
                        if (text.isBlank()) {
                            return@withContext GeminiResult.Error(
                                "Gemini returned an empty transcript. Make sure the recording contains clear speech."
                            )
                        }
                        val parsed = parseResponse(text, includeSummary).copy(modelUsed = candidateModel)
                        return@withContext GeminiResult.Success(parsed)
                    } else {
                        lastError = extractApiError(resp.code, raw)
                        // Only retry fallback models on 404 (model unavailable / deprecated)
                        if (resp.code != 404) {
                            return@withContext GeminiResult.Error(lastError)
                        }
                    }
                }
            }
            GeminiResult.Error(lastError)
        } catch (e: Exception) {
            GeminiResult.Error(e.localizedMessage ?: "Gemini network error")
        } finally {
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
                ).toString()

                var lastErr = "Connection failed"
                for (candidateModel in buildModelFallbackList(model)) {
                    val req = Request.Builder()
                        .url("$BASE_URL/v1beta/models/$candidateModel:generateContent")
                        .header("x-goog-api-key", cleanKey)
                        .post(payload.toRequestBody(JSON_MEDIA))
                        .build()
                    http.newCall(req).execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) {
                            return@runCatching "$candidateModel: " + extractCandidateText(raw).ifBlank { "OK" }
                        }
                        lastErr = extractApiError(resp.code, raw)
                        if (resp.code != 404) throw IOException(lastErr)
                    }
                }
                throw IOException(lastErr)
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
            val fileObj = jsonParser.parseToJsonElement(raw).jsonObject["file"]?.jsonObject
                ?: throw IOException("Invalid Files API response")
            UploadedFile(
                name = fileObj["name"]?.jsonPrimitive?.contentOrNull
                    ?: throw IOException("Missing file name in upload response"),
                uri = fileObj["uri"]?.jsonPrimitive?.contentOrNull
                    ?: throw IOException("Missing file URI in upload response")
            )
        }
    }

    private suspend fun waitUntilFileActive(apiKey: String, fileName: String) {
        repeat(25) {
            val req = Request.Builder()
                .url("$BASE_URL/v1beta/$fileName")
                .header("x-goog-api-key", apiKey)
                .get()
                .build()
            val state = http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return
                val raw = resp.body?.string().orEmpty()
                runCatching {
                    jsonParser.parseToJsonElement(raw).jsonObject["state"]?.jsonPrimitive?.contentOrNull
                }.getOrNull() ?: "ACTIVE"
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
        private const val MAX_INLINE_BYTES = 14L * 1024L * 1024L
        private val JSON_MEDIA = "application/json; charset=UTF-8".toMediaType()
        private val jsonParser = Json { ignoreUnknownKeys = true }

        /**
         * Official Gemini API audio MIME types (stripped of codec parameters like `;codecs=opus`).
         */
        fun normalizeAudioMimeType(fileNameOrMime: String): String {
            val clean = fileNameOrMime.substringBefore(";").trim().lowercase()
            return when {
                clean.startsWith("audio/") -> when (clean) {
                    "audio/x-m4a", "audio/mp4a-latm" -> "audio/m4a"
                    "audio/x-wav" -> "audio/wav"
                    "audio/x-aac" -> "audio/aac"
                    "audio/mp3", "audio/mpeg" -> "audio/mp3"
                    else -> clean
                }
                clean.endsWith(".m4a") -> "audio/m4a"
                clean.endsWith(".mp4") -> "audio/mp4"
                clean.endsWith(".mp3") -> "audio/mp3"
                clean.endsWith(".wav") -> "audio/wav"
                clean.endsWith(".ogg") -> "audio/ogg"
                clean.endsWith(".opus") -> "audio/opus"
                clean.endsWith(".aac") -> "audio/aac"
                clean.endsWith(".flac") -> "audio/flac"
                clean.endsWith(".webm") -> "audio/webm"
                else -> "audio/m4a"
            }
        }

        fun buildModelFallbackList(preferred: String): List<String> {
            return listOf(
                preferred.trim().ifBlank { "gemini-2.5-flash" },
                "gemini-2.5-flash",
                "gemini-2.0-flash"
            ).distinct()
        }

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
