package com.qalamnotes.app.sync

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.qalamnotes.app.data.model.DriveStorageMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DriveFileMeta(
    val id: String,
    val name: String,
    val mimeType: String,
    val modifiedTimeIso: String,
    val modifiedTimeMs: Long
)

class GoogleDriveClient(private val context: Context) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val scopeDriveFile = "https://www.googleapis.com/auth/drive.file"
    private val scopeAppData = "https://www.googleapis.com/auth/drive.appdata"

    fun buildSignInClient(mode: DriveStorageMode): GoogleSignInClient {
        val primaryScope = if (mode == DriveStorageMode.APP_DATA_FOLDER) scopeAppData else scopeDriveFile
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(primaryScope))
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    fun getSignedInAccount(): GoogleSignInAccount? =
        GoogleSignIn.getLastSignedInAccount(context)

    fun getSignInIntent(mode: DriveStorageMode): Intent =
        buildSignInClient(mode).signInIntent

    suspend fun getAccessToken(account: GoogleSignInAccount, mode: DriveStorageMode): String =
        withContext(Dispatchers.IO) {
            val scope = if (mode == DriveStorageMode.APP_DATA_FOLDER) {
                "oauth2:$scopeAppData"
            } else {
                "oauth2:$scopeDriveFile"
            }
            val androidAccount: Account = account.account
                ?: throw IOException("Google account object missing")
            GoogleAuthUtil.getToken(context, androidAccount, scope)
        }

    suspend fun ensureSyncFolder(token: String, mode: DriveStorageMode): String =
        withContext(Dispatchers.IO) {
            if (mode == DriveStorageMode.APP_DATA_FOLDER) {
                return@withContext "appDataFolder"
            }
            val query = URLEncoder.encode(
                "name = '$SYNC_FOLDER_NAME' and mimeType = 'application/vnd.google-apps.folder' and trashed = false",
                "UTF-8"
            )
            val listReq = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?q=$query&fields=files(id,name)&spaces=drive")
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(listReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("Drive folder lookup failed: HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                val files = JSONObject(body).optJSONArray("files") ?: JSONArray()
                if (files.length() > 0) {
                    return@withContext files.getJSONObject(0).getString("id")
                }
            }

            // Create folder
            val meta = JSONObject().apply {
                put("name", SYNC_FOLDER_NAME)
                put("mimeType", "application/vnd.google-apps.folder")
            }
            val createReq = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files")
                .header("Authorization", "Bearer $token")
                .post(meta.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()
            http.newCall(createReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("Drive folder creation failed: HTTP ${resp.code}")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                json.getString("id")
            }
        }

    suspend fun listFilesInFolder(
        token: String,
        folderId: String,
        mode: DriveStorageMode
    ): List<DriveFileMeta> = withContext(Dispatchers.IO) {
        val spaces = if (mode == DriveStorageMode.APP_DATA_FOLDER) "appDataFolder" else "drive"
        val q = if (mode == DriveStorageMode.APP_DATA_FOLDER) {
            "trashed = false"
        } else {
            "'$folderId' in parents and trashed = false"
        }
        val encodedQ = URLEncoder.encode(q, "UTF-8")
        val url = "https://www.googleapis.com/drive/v3/files?q=$encodedQ&spaces=$spaces" +
            "&pageSize=1000&fields=files(id,name,mimeType,modifiedTime)"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("Drive list failed: HTTP ${resp.code}")
            }
            val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val iso = o.optString("modifiedTime", "")
                    add(
                        DriveFileMeta(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            mimeType = o.optString("mimeType", ""),
                            modifiedTimeIso = iso,
                            modifiedTimeMs = parseIsoTime(iso)
                        )
                    )
                }
            }
        }
    }

    suspend fun downloadTextFile(token: String, fileId: String): String =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("Drive download failed: HTTP ${resp.code}")
                }
                resp.body?.string().orEmpty()
            }
        }

    suspend fun uploadOrUpdateJson(
        token: String,
        folderId: String,
        fileName: String,
        jsonContent: String,
        existingFileId: String?,
        mode: DriveStorageMode
    ): String = withContext(Dispatchers.IO) {
        val metaJson = JSONObject().apply {
            put("name", fileName)
            put("mimeType", "application/json")
            if (existingFileId == null) {
                val parents = JSONArray()
                if (mode == DriveStorageMode.APP_DATA_FOLDER) {
                    parents.put("appDataFolder")
                } else {
                    parents.put(folderId)
                }
                put("parents", parents)
            }
        }

        val multipart = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metaJson.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .addPart(jsonContent.toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .build()

        val reqBuilder = if (existingFileId != null) {
            Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files/$existingFileId?uploadType=multipart&fields=id")
                .patch(multipart)
        } else {
            Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id")
                .post(multipart)
        }
        val req = reqBuilder
            .header("Authorization", "Bearer $token")
            .build()

        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("Drive upload failed: HTTP ${resp.code} ${resp.body?.string()}")
            }
            JSONObject(resp.body?.string().orEmpty()).getString("id")
        }
    }

    suspend fun deleteFile(token: String, fileId: String): Boolean =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId")
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            http.newCall(req).execute().use { resp ->
                resp.isSuccessful || resp.code == 404
            }
        }

    /**
     * Grants live writer access on a synced `.qnote` / `note_*.json` file to another user's Google account.
     */
    suspend fun shareFileWithEmail(
        token: String,
        fileId: String,
        email: String,
        role: String = "writer"
    ): Boolean = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("type", "user")
            put("role", role)
            put("emailAddress", email.trim())
        }
        val req = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId/permissions?sendNotificationEmail=true")
            .header("Authorization", "Bearer $token")
            .post(body.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .build()
        http.newCall(req).execute().use { resp ->
            resp.isSuccessful
        }
    }

    /**
     * Finds shared QalamNotes files shared WITH the current user by collaborators.
     */
    suspend fun listSharedWithMeNotes(token: String): List<DriveFileMeta> =
        withContext(Dispatchers.IO) {
            val q = URLEncoder.encode(
                "sharedWithMe = true and name contains 'note_' and name contains '.json' and trashed = false",
                "UTF-8"
            )
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?q=$q&pageSize=100&fields=files(id,name,mimeType,modifiedTime)")
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val iso = o.optString("modifiedTime", "")
                        add(
                            DriveFileMeta(
                                id = o.getString("id"),
                                name = o.getString("name"),
                                mimeType = o.optString("mimeType", ""),
                                modifiedTimeIso = iso,
                                modifiedTimeMs = parseIsoTime(iso)
                            )
                        )
                    }
                }
            }
        }

    private fun parseIsoTime(iso: String): Long {
        if (iso.isBlank()) return 0L
        return runCatching {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
            sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
            sdf.parse(iso)?.time ?: 0L
        }.recoverCatching {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
            sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
            sdf.parse(iso)?.time ?: 0L
        }.getOrDefault(0L)
    }

    companion object {
        const val SYNC_FOLDER_NAME = "QalamNotes_Sync"
        const val FOLDERS_FILE = "folders_index.json"
        const val NOTE_PREFIX = "note_"
        const val NOTE_SUFFIX = ".json"
    }
}
