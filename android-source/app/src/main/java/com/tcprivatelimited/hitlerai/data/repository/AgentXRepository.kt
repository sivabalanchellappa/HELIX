package com.tcprivatelimited.hitlerai.data.repository

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Authenticated client for the AGENTX endpoints hosted with the HITLER AI web workspace.
 * The base hostname is deliberately the existing production domain; do not point this
 * companion at a second or temporary deployment.
 */
class AgentXRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        private const val API_BASE_URL = "https://hitler-ai.vercel.app"
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 90_000
    }

    private suspend fun post(path: String, payload: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val token = auth.currentUser?.getIdToken(false)?.await()?.token
            ?: throw IllegalStateException("Sign in to HITLER AI before using AGENTX.")
        val connection = (URL(API_BASE_URL + path).openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.doOutput = true
            connection.setRequestProperty("Authorization", "Bearer " + token)
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")

            connection.outputStream.use { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
                output.flush()
            }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val response = if (responseText.isBlank()) JSONObject() else JSONObject(responseText)
            if (status !in 200..299) {
                throw IllegalStateException(
                    response.optString("error").ifBlank { "AGENTX API request failed (HTTP $status)." }
                )
            }
            response
        } finally {
            connection.disconnect()
        }
    }

    suspend fun createPlan(objective: String, mode: String): JSONObject =
        post("/api/agentx/plan", JSONObject().put("prompt", objective).put("mode", mode))

    suspend fun executeAgent(
        agent: String,
        objective: String,
        task: JSONObject,
        plan: JSONObject,
        priorOutputs: Map<String, String>,
        mode: String
    ): String {
        val payload = JSONObject()
            .put("agent", agent)
            .put("objective", objective)
            .put("task", task)
            .put("plan", plan)
            .put("priorOutputs", JSONObject(priorOutputs))
            .put("mode", mode)
            .put("approved", true)
        return post("/api/agentx/agent", payload).optString("output")
    }

    suspend fun review(
        objective: String,
        plan: JSONObject,
        outputs: Map<String, String>,
        mode: String
    ): JSONObject {
        val payload = JSONObject()
            .put("objective", objective)
            .put("plan", plan)
            .put("outputs", JSONObject(outputs))
            .put("mode", mode)
        return post("/api/agentx/review", payload).optJSONObject("review")
            ?: throw IllegalStateException("The Supervisor returned no review.")
    }
}
