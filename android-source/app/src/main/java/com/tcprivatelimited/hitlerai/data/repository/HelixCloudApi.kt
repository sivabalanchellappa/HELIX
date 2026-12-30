package com.tcprivatelimited.hitlerai.data.repository

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.tcprivatelimited.hitlerai.BuildConfig
import com.tcprivatelimited.hitlerai.data.model.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Authenticated client for the same HELIX API used by the web workspace.
 * Firebase ID tokens are sent per request; provider secrets stay on the server.
 */
internal object HelixCloudApi {
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 120_000

    suspend fun chat(
        history: List<ChatMessage>,
        prompt: String,
        agent: String,
        mode: String = "balanced"
    ): String = withContext(Dispatchers.IO) {
        val user = Firebase.auth.currentUser
            ?: throw IllegalStateException("Sign in to HELIX before sending a message.")
        val token = user.getIdToken(false).await().token
            ?: throw IllegalStateException("HELIX could not refresh your sign-in session.")

        val messages = JSONArray()
        history.takeLast(12).forEach { message ->
            messages.put(
                JSONObject()
                    .put("role", if (message.role == "assistant") "assistant" else "user")
                    .put("content", message.content.take(8_000))
            )
        }

        val payload = JSONObject()
            .put("messages", messages)
            .put("agent", agent.ifBlank { "Head" })
            .put("mode", mode)
            .put("prompt", prompt)

        val endpoint = BuildConfig.HELIX_API_BASE_URL.trimEnd('/') + "/api/chat"
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Authorization", "Bearer $token")
        }

        try {
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(payload.toString()) }
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()

            val response = try {
                JSONObject(body)
            } catch (_: Exception) {
                throw IllegalStateException("HELIX cloud returned an invalid response (HTTP $status).")
            }

            if (status !in 200..299) {
                throw IllegalStateException(
                    response.optString("error").ifBlank { "HELIX cloud request failed (HTTP $status)." }
                )
            }

            response.optString("answer").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("HELIX cloud returned an empty answer.")
        } finally {
            connection.disconnect()
        }
    }
}
