package com.tcprivatelimited.hitlerai.firebase

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.firebase.auth.FirebaseAuth
import com.tcprivatelimited.hitlerai.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UploadedChatAttachment(val id: String, val fileName: String, val downloadUrl: String, val contentType: String, val size: Long, val category: String)

private const val MAX_CHAT_ATTACHMENT_BYTES = 1_000_000_000L
private data class AttachmentType(val mime: String, val category: String)
private val attachmentTypes = mapOf(
    "png" to AttachmentType("image/png", "image"), "jpg" to AttachmentType("image/jpeg", "image"),
    "jpeg" to AttachmentType("image/jpeg", "image"), "webp" to AttachmentType("image/webp", "image"),
    "gif" to AttachmentType("image/gif", "image"), "mp4" to AttachmentType("video/mp4", "video"),
    "mov" to AttachmentType("video/quicktime", "video"), "webm" to AttachmentType("video/webm", "video"),
    "pdf" to AttachmentType("application/pdf", "document"),
    "docx" to AttachmentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "document"),
    "txt" to AttachmentType("text/plain", "document"), "csv" to AttachmentType("text/csv", "document"),
    "js" to AttachmentType("text/javascript", "code"), "ts" to AttachmentType("text/typescript", "code"),
    "py" to AttachmentType("text/x-python", "code"), "java" to AttachmentType("text/x-java-source", "code"),
    "zip" to AttachmentType("application/zip", "archive"), "tar" to AttachmentType("application/x-tar", "archive"),
    "gz" to AttachmentType("application/gzip", "archive"), "mp3" to AttachmentType("audio/mpeg", "audio"),
    "wav" to AttachmentType("audio/wav", "audio"), "m4a" to AttachmentType("audio/mp4", "audio")
)

private fun apiBase(): String = BuildConfig.HELIX_API_BASE_URL.trimEnd('/')
private fun connection(url: String, method: String, token: String?, contentType: String? = null): HttpURLConnection {
    return (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 20_000
        readTimeout = 120_000
        doInput = true
        token?.let { setRequestProperty("Authorization", "Bearer $it") }
        contentType?.let { setRequestProperty("Content-Type", it) }
    }
}
private fun responseText(connection: HttpURLConnection): String {
    val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
    return stream?.bufferedReader()?.use { it.readText() }.orEmpty()
}
private fun postJson(url: String, token: String, json: JSONObject): JSONObject {
    val connection = connection(url, "POST", token, "application/json")
    connection.doOutput = true
    connection.outputStream.use { it.write(json.toString().toByteArray(Charsets.UTF_8)) }
    val response = responseText(connection)
    if (connection.responseCode !in 200..299) throw IllegalStateException(JSONObject(response).optString("error", "HELIX attachment request failed."))
    connection.disconnect()
    return JSONObject(response)
}

suspend fun uploadChatAttachment(context: Context, userId: String, uri: Uri): UploadedChatAttachment = withContext(Dispatchers.IO) {
    require(userId.isNotBlank()) { "Sign in before uploading an attachment." }
    val user = FirebaseAuth.getInstance().currentUser ?: throw IllegalStateException("Sign in before uploading an attachment.")
    require(user.uid == userId) { "The active account does not own this upload." }
    val token = user.getIdToken(false).await().token ?: throw IllegalStateException("Could not authenticate the attachment upload.")
    var originalName = "attachment"
    var size = -1L
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIndex >= 0) originalName = cursor.getString(nameIndex) ?: originalName
            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
        }
    }
    if (size < 0) size = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
    require(size > 0L && size <= MAX_CHAT_ATTACHMENT_BYTES) { "HELIX supports files up to 1 GB (1,000,000,000 bytes) each." }
    val extension = originalName.substringAfterLast('.', "").lowercase()
    val type = attachmentTypes[extension] ?: throw IllegalArgumentException("This file type is not supported by HELIX Universal Attachments.")

    val initiated = postJson("${apiBase()}/api/attachments/initiate", token,
        JSONObject().put("fileName", originalName).put("contentType", type.mime).put("size", size))
    val id = initiated.getString("id")
    val storage = initiated.getString("storage")
    val uploadUrl = initiated.getString("uploadUrl")
    val uploadType = if (storage == "gridfs") "application/octet-stream" else initiated.optJSONObject("headers")?.optString("Content-Type", type.mime) ?: type.mime
    val upload = connection(if (uploadUrl.startsWith("http")) uploadUrl else apiBase() + uploadUrl,
        "PUT", if (storage == "gridfs") token else null, uploadType)
    upload.doOutput = true
    upload.doInput = true
    upload.setFixedLengthStreamingMode(size)
    context.contentResolver.openInputStream(uri)?.use { input ->
        upload.outputStream.use { output -> input.copyTo(output, 64 * 1024) }
    } ?: throw IllegalStateException("Could not open the selected file.")
    val uploadResponse = responseText(upload)
    if (upload.responseCode !in 200..299) throw IllegalStateException("Attachment upload failed: $uploadResponse")
    upload.disconnect()

    if (storage == "b2") postJson("${apiBase()}/api/attachments/$id/complete", token, JSONObject())
    UploadedChatAttachment(id, originalName, "${apiBase()}/api/attachments/$id/download", type.mime, size, type.category)
}
