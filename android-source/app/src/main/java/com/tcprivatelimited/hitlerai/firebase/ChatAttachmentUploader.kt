package com.tcprivatelimited.hitlerai.firebase

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class UploadedChatAttachment(val id: String, val fileName: String, val downloadUrl: String, val contentType: String, val size: Long, val category: String)

private const val MAX_CHAT_ATTACHMENT_BYTES = 1_073_741_824L
private const val HELIX_FIRESTORE_DATABASE = "ai-studio-android-hitlerai-d5ec51c2-7788-41d2-b4d7-7d248c648e62"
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

private fun safeObjectName(originalName: String): String {
    val extension = originalName.substringAfterLast('.', "").lowercase()
    val base = originalName.substringBeforeLast('.', originalName).replace(Regex("[^A-Za-z0-9_-]+"), "-").trim('-').take(100).ifBlank { "attachment" }
    return if (extension.isBlank()) base else "$base.${extension.take(10)}"
}

suspend fun uploadChatAttachment(context: Context, userId: String, uri: Uri): UploadedChatAttachment {
    require(userId.isNotBlank()) { "Sign in before uploading an attachment." }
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
    require(size > 0L) { "The selected file is empty or its size cannot be determined." }
    require(size <= MAX_CHAT_ATTACHMENT_BYTES) { "HELIX supports files up to 1 GB each." }
    val extension = originalName.substringAfterLast('.', "").lowercase()
    val type = attachmentTypes[extension] ?: throw IllegalArgumentException("This file type is not supported by HELIX Universal Attachments.")
    val resolverMime = context.contentResolver.getType(uri)
    val contentType = if (resolverMime.isNullOrBlank() || resolverMime == "application/octet-stream") type.mime else resolverMime
    require(contentType == type.mime) { "The selected file type does not match its extension." }
    val attachmentId = UUID.randomUUID().toString()
    val objectPath = "media/$userId/$attachmentId/${safeObjectName(originalName)}"
    val objectRef = FirebaseStorage.getInstance().reference.child(objectPath)
    val metadata = StorageMetadata.Builder().setContentType(contentType)
        .setCustomMetadata("ownerUid", userId).setCustomMetadata("attachmentId", attachmentId)
        .setCustomMetadata("category", type.category).build()
    objectRef.putFile(uri, metadata).await()
    try {
        val downloadUrl = objectRef.downloadUrl.await().toString()
        val firestore = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), HELIX_FIRESTORE_DATABASE)
        firestore.collection("users").document(userId).collection("attachments").document(attachmentId)
            .set(mapOf("userId" to userId, "fileName" to originalName.take(180), "storagePath" to objectPath,
                "contentType" to contentType, "size" to size, "category" to type.category,
                "createdAt" to FieldValue.serverTimestamp())).await()
        return UploadedChatAttachment(attachmentId, originalName, downloadUrl, contentType, size, type.category)
    } catch (error: Exception) {
        runCatching { objectRef.delete().await() }
        throw error
    }
}