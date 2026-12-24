package com.tcprivatelimited.hitlerai.data.repository

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.tcprivatelimited.hitlerai.data.model.AgentApiConfig
import com.tcprivatelimited.hitlerai.data.model.AgentApiProvider
import com.tcprivatelimited.hitlerai.data.model.AiCapabilityProfile
import com.tcprivatelimited.hitlerai.data.model.AiIntelligenceTier
import com.tcprivatelimited.hitlerai.data.model.AiSpecialist
import com.tcprivatelimited.hitlerai.data.model.ChatMessage
import com.tcprivatelimited.hitlerai.data.model.WorkspaceCatalog
import com.tcprivatelimited.hitlerai.data.model.WorkspaceProject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

private const val AI_TAG = "AiRepository"
private const val LIGHT_SPEED_MODEL = "gemini-3.5-flash-lite"

data class CouncilProgress(
    val prompt: String,
    val activeSpecialist: String?,
    val turns: Map<String, String>,
    val synthesis: String,
    val isComplete: Boolean
)

class AiRepository {

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    /**
     * Pre-warms Firebase AI client and default ultra-fast model on a background thread
     * so the very first prompt starts streaming immediately without cold-start setup overhead.
     */
    fun warmUp(
        intelligenceTier: AiIntelligenceTier = AiIntelligenceTier.ASI,
        capabilityProfile: AiCapabilityProfile = AiCapabilityProfile.AUTO
    ) {
        try {
            val defaultSystem = buildCompactSystemPrompt(
                specialist = null,
                activeProject = null,
                intelligenceTier = intelligenceTier,
                effectiveProfile = capabilityProfile
            )
            cachedFirebaseModel(
                systemPrompt = defaultSystem,
                modelName = LIGHT_SPEED_MODEL,
                maxTokens = 1024
            )
        } catch (_: Exception) {
            // Safe ignore if Firebase isn't ready yet; model initializes lazily on first request.
        }
    }

    private fun buildCompactSystemPrompt(
        specialist: AiSpecialist?,
        activeProject: WorkspaceProject?,
        intelligenceTier: AiIntelligenceTier,
        effectiveProfile: AiCapabilityProfile
    ): String {
        val identity = if (specialist != null) {
            "You are ${specialist.name} (${specialist.role}) in HELIX by TC Private Limited."
        } else {
            "You are HELIX by TC Private Limited, Boss's ultra-fast personal assistant."
        }

        val styleRule = when (effectiveProfile) {
            AiCapabilityProfile.DEEP_REASONING_CODE ->
                "Prioritize clean, runnable code and sharp reasoning. Answer immediately with zero filler."
            AiCapabilityProfile.WORKSPACE_SUITE ->
                "Format clearly for Gmail, Docs, and productivity. Answer immediately with zero filler."
            else ->
                "Answer Boss directly, accurately, and concisely with zero preamble or filler."
        }

        val depthHint = when (intelligenceTier) {
            AiIntelligenceTier.ANI -> "Keep responses ultra-brief and instant."
            AiIntelligenceTier.AGI -> "Be structured, crisp, and actionable."
            AiIntelligenceTier.ASI -> "Give high-signal expert insight directly without rambling."
        }

        val projectHint = activeProject?.let { project ->
            val parts = buildList {
                add("Project: ${project.title}")
                if (project.instructions.isNotBlank()) add(project.instructions.take(180))
            }
            " " + parts.joinToString(". ")
        }.orEmpty()

        return "$identity $styleRule $depthHint$projectHint"
    }

    private fun cachedFirebaseModel(
        systemPrompt: String,
        modelName: String = LIGHT_SPEED_MODEL,
        maxTokens: Int = 1024
    ): GenerativeModel {
        val key = "$modelName|$maxTokens|${systemPrompt.hashCode()}"
        return modelCache.getOrPut(key) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    maxOutputTokens = maxTokens
                },
                systemInstruction = content { text(systemPrompt) }
            )
        }
    }

    private fun headModelForTier(
        effectiveProfile: AiCapabilityProfile,
        modelName: String = LIGHT_SPEED_MODEL
    ): GenerativeModel {
        val headPrompt = "You are Helix, Head of the AI Council (Ultron, Vision, Jarvis, Friday, Edith, AgentX) in HELIX. " +
            "Synthesize the specialists into one crisp, direct action plan for Boss with zero fluff. " +
            when (effectiveProfile) {
                AiCapabilityProfile.DEEP_REASONING_CODE -> "Focus on exact architecture and code steps."
                AiCapabilityProfile.WORKSPACE_SUITE -> "Make it ready for Docs/Gmail."
                else -> "Highlight key next steps clearly."
            }
        return cachedFirebaseModel(
            systemPrompt = headPrompt,
            modelName = modelName,
            maxTokens = 600
        )
    }

    fun streamChatReply(
        history: List<ChatMessage>,
        userPrompt: String,
        activeSpecialist: AiSpecialist?,
        agentApiConfig: AgentApiConfig? = null,
        activeProject: WorkspaceProject? = null,
        intelligenceTier: AiIntelligenceTier = AiIntelligenceTier.ASI,
        capabilityProfile: AiCapabilityProfile = AiCapabilityProfile.AUTO
    ): Flow<String> = flow {
        val effectiveProfile = AiCapabilityProfile.resolveForPrompt(capabilityProfile, userPrompt)
        val systemPrompt = buildCompactSystemPrompt(
            specialist = activeSpecialist,
            activeProject = activeProject,
            intelligenceTier = intelligenceTier,
            effectiveProfile = effectiveProfile
        )

        if (agentApiConfig != null && agentApiConfig.isUsingCustomKey) {
            try {
                val reply = withTimeout(45_000L) {
                    callExternalProvider(
                        config = agentApiConfig,
                        systemPrompt = systemPrompt,
                        history = history.takeLast(6),
                        userPrompt = userPrompt
                    )
                }
                emit(reply)
                return@flow
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_TAG, "Custom channel timed out for ${agentApiConfig.agentName}", e)
                throw IllegalStateException("${agentApiConfig.agentName} timed out.", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_TAG, "Custom channel failed for ${agentApiConfig.agentName}", e)
                throw e
            }
        }

        // Ultra-fast gemini-3.5-flash-lite by default for instant sub-second TTFT streaming
        val model = cachedFirebaseModel(
            systemPrompt = systemPrompt,
            modelName = LIGHT_SPEED_MODEL,
            maxTokens = 1024
        )
        val recentHistory = history.takeLast(6).map { msg ->
            content(role = if (msg.role == "assistant") "model" else "user") {
                text(msg.content.take(700))
            }
        }
        val accumulated = StringBuilder()

        try {
            withTimeout(45_000L) {
                val stream = if (recentHistory.isEmpty()) {
                    model.generateContentStream(userPrompt)
                } else {
                    model.startChat(history = recentHistory).sendMessageStream(userPrompt)
                }
                stream.collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("HELIX returned an empty response. Please try again.")
            }
        } catch (e: TimeoutCancellationException) {
            if (accumulated.isNotBlank()) {
                emit(accumulated.toString())
            } else {
                Log.e(AI_TAG, "Chat streaming timed out", e)
                throw IllegalStateException("Response timed out. Please try again.", e)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Chat streaming failed", e)
            throw e
        }
    }.flowOn(Dispatchers.IO)

    suspend fun runCouncilSession(
        prompt: String,
        agentApiConfigs: Map<String, AgentApiConfig> = emptyMap(),
        activeProject: WorkspaceProject? = null,
        intelligenceTier: AiIntelligenceTier = AiIntelligenceTier.ASI,
        capabilityProfile: AiCapabilityProfile = AiCapabilityProfile.AUTO,
        onProgress: (CouncilProgress) -> Unit
    ): CouncilProgress = withContext(Dispatchers.IO) {
        val effectiveProfile = AiCapabilityProfile.resolveForPrompt(capabilityProfile, prompt)
        val liveTurns = mutableMapOf<String, String>()
        val finishedAgents = mutableSetOf<String>()
        val progressMutex = Mutex()

        fun orderedTurnsSnapshot(): Map<String, String> = linkedMapOf<String, String>().apply {
            WorkspaceCatalog.councilOrder.forEach { spec ->
                liveTurns[spec.name]?.takeIf { it.isNotBlank() }?.let { put(spec.name, it) }
            }
        }

        try {
            onProgress(
                CouncilProgress(
                    prompt = prompt,
                    activeSpecialist = WorkspaceCatalog.councilOrder.first().name,
                    turns = emptyMap(),
                    synthesis = "",
                    isComplete = false
                )
            )

            // Stream all six specialists concurrently on ultra-fast gemini-3.5-flash-lite so tokens
            // appear almost immediately across Vision, Ultron, Jarvis, Friday, and Edith!
            var firstFailure: Throwable? = null
            coroutineScope {
                val jobs = WorkspaceCatalog.councilOrder.map { specialist ->
                    async(Dispatchers.IO) {
                        val systemPrompt = buildCompactSystemPrompt(
                            specialist = specialist,
                            activeProject = activeProject,
                            intelligenceTier = intelligenceTier,
                            effectiveProfile = effectiveProfile
                        ) + " Reply in 2-3 punchy bullet points (under 65 words)."
                        val turnPrompt = "Boss asks: $prompt"
                        val customConfig = agentApiConfigs[specialist.name]
                        val agentBuffer = StringBuilder()

                        try {
                            withTimeout(30_000L) {
                                if (customConfig != null && customConfig.isUsingCustomKey) {
                                    val text = try {
                                        callExternalProvider(
                                            config = customConfig,
                                            systemPrompt = systemPrompt,
                                            history = emptyList(),
                                            userPrompt = turnPrompt
                                        )
                                    } catch (customErr: Exception) {
                                        if (customErr is CancellationException) throw customErr
                                        Log.w(
                                            AI_TAG,
                                            "Custom API for ${specialist.name} failed; falling back to ultra-fast AI."
                                        )
                                        cachedFirebaseModel(
                                            systemPrompt = systemPrompt,
                                            modelName = LIGHT_SPEED_MODEL,
                                            maxTokens = 180
                                        ).generateContent(turnPrompt).text?.trim().orEmpty()
                                    }
                                    agentBuffer.append(text)
                                } else {
                                    cachedFirebaseModel(
                                        systemPrompt = systemPrompt,
                                        modelName = LIGHT_SPEED_MODEL,
                                        maxTokens = 180
                                    ).generateContentStream(turnPrompt).collect { chunk ->
                                        val piece = chunk.text.orEmpty()
                                        if (piece.isNotEmpty()) {
                                            agentBuffer.append(piece)
                                            progressMutex.withLock {
                                                liveTurns[specialist.name] = agentBuffer.toString()
                                                val nextPending = WorkspaceCatalog.councilOrder
                                                    .firstOrNull { it.name !in finishedAgents }
                                                    ?.name ?: "Head"
                                                onProgress(
                                                    CouncilProgress(
                                                        prompt = prompt,
                                                        activeSpecialist = nextPending,
                                                        turns = orderedTurnsSnapshot(),
                                                        synthesis = "",
                                                        isComplete = false
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } catch (e: CancellationException) {
                            if (e is TimeoutCancellationException) {
                                Log.w(AI_TAG, "Council turn timed out for ${specialist.name}", e)
                                progressMutex.withLock {
                                    if (firstFailure == null) firstFailure = e
                                }
                            } else {
                                throw e
                            }
                        } catch (e: Exception) {
                            Log.w(AI_TAG, "Council turn failed for ${specialist.name}", e)
                            progressMutex.withLock {
                                if (firstFailure == null) firstFailure = e
                            }
                        }

                        progressMutex.withLock {
                            val finalText = agentBuffer.toString().trim()
                            if (finalText.isNotBlank()) {
                                liveTurns[specialist.name] = finalText
                            }
                            finishedAgents.add(specialist.name)
                            val nextPending = WorkspaceCatalog.councilOrder
                                .firstOrNull { it.name !in finishedAgents }
                                ?.name ?: "Head"
                            onProgress(
                                CouncilProgress(
                                    prompt = prompt,
                                    activeSpecialist = nextPending,
                                    turns = orderedTurnsSnapshot(),
                                    synthesis = "",
                                    isComplete = false
                                )
                            )
                        }
                    }
                }
                jobs.awaitAll()
            }

            val orderedTurns = orderedTurnsSnapshot()
            if (orderedTurns.isEmpty()) {
                val err = firstFailure
                if (err is TimeoutCancellationException) {
                    Log.e(AI_TAG, "Council generation timed out", err)
                    throw IllegalStateException("AI Council timed out. Please check your connection and retry.", err)
                }
                throw (err ?: IllegalStateException("AI Council did not receive any specialist responses."))
            }

            onProgress(
                CouncilProgress(
                    prompt = prompt,
                    activeSpecialist = "Head",
                    turns = orderedTurns,
                    synthesis = "",
                    isComplete = false
                )
            )

            val synthesisPrompt = buildString {
                append("Boss asked: $prompt\n\n")
                orderedTurns.forEach { (agent, reply) ->
                    append("$agent: $reply\n")
                }
                append("\nAs Helix, produce exactly five distinct, prioritized suggestions, then state consensus, disagreements, risks and the first recommended action.")
            }

            // Stream Head's synthesis live on ultra-fast gemini-3.5-flash-lite for near-instant finish
            val synthesisBuffer = StringBuilder()
            try {
                withTimeout(35_000L) {
                    headModelForTier(effectiveProfile, LIGHT_SPEED_MODEL)
                        .generateContentStream(synthesisPrompt)
                        .collect { chunk ->
                            val piece = chunk.text.orEmpty()
                            if (piece.isNotEmpty()) {
                                synthesisBuffer.append(piece)
                                onProgress(
                                    CouncilProgress(
                                        prompt = prompt,
                                        activeSpecialist = "Head",
                                        turns = orderedTurns,
                                        synthesis = synthesisBuffer.toString(),
                                        isComplete = false
                                    )
                                )
                            }
                        }
                }
            } catch (e: TimeoutCancellationException) {
                Log.w(AI_TAG, "Head synthesis hit timeout; keeping partial synthesis if available", e)
            }

            val synthesisText = synthesisBuffer.toString().trim().ifBlank {
                "Council synthesis was empty."
            }

            val finalProgress = CouncilProgress(
                prompt = prompt,
                activeSpecialist = null,
                turns = orderedTurns,
                synthesis = synthesisText,
                isComplete = true
            )
            onProgress(finalProgress)
            finalProgress
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Council generation timed out", e)
            throw IllegalStateException("AI Council timed out. Please retry.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Council generation failed", e)
            throw e
        }
    }

    private suspend fun callExternalProvider(
        config: AgentApiConfig,
        systemPrompt: String,
        history: List<ChatMessage>,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        when (config.provider) {
            AgentApiProvider.GEMINI_API -> callGeminiRestApi(config, systemPrompt, history, userPrompt)
            AgentApiProvider.OPENAI_COMPATIBLE -> callOpenAiCompatibleApi(config, systemPrompt, history, userPrompt)
            AgentApiProvider.ANTHROPIC_CLAUDE -> callAnthropicClaudeApi(config, systemPrompt, history, userPrompt)
            AgentApiProvider.FIREBASE_AI_LOGIC -> throw IllegalStateException("Not an external channel.")
        }
    }

    private fun callGeminiRestApi(
        config: AgentApiConfig,
        systemPrompt: String,
        history: List<ChatMessage>,
        userPrompt: String
    ): String {
        val model = config.modelName.takeIf { it.isNotBlank() && it != "standard-fast" } ?: LIGHT_SPEED_MODEL
        val base = config.customBaseUrl.ifBlank { "https://generativelanguage.googleapis.com" }.trimEnd('/')
        val endpoint = "$base/v1beta/models/$model:generateContent?key=${config.apiKey.trim()}"

        val contents = JSONArray()
        history.forEach { msg ->
            contents.put(
                JSONObject().apply {
                    put("role", if (msg.role == "assistant") "model" else "user")
                    put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
                }
            )
        }
        contents.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
            }
        )

        val body = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            put("contents", contents)
        }

        val rawResponse = postJson(endpoint, body.toString(), emptyMap())
        val json = JSONObject(rawResponse)
        val candidates = json.optJSONArray("candidates")
        val text = candidates?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.optJSONObject(0)
            ?.optString("text")
            ?.trim()
            .orEmpty()
        return text.ifBlank { throw IllegalStateException("Empty response from ${config.agentName}'s custom channel.") }
    }

    private fun callOpenAiCompatibleApi(
        config: AgentApiConfig,
        systemPrompt: String,
        history: List<ChatMessage>,
        userPrompt: String
    ): String {
        val endpoint = config.customBaseUrl.ifBlank { "https://api.openai.com/v1/chat/completions" }
        val model = config.modelName.takeIf { it.isNotBlank() && it != "standard-pro" } ?: "gpt-4o-mini"

        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            history.forEach { msg ->
                put(
                    JSONObject()
                        .put("role", if (msg.role == "assistant") "assistant" else "user")
                        .put("content", msg.content)
                )
            }
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val body = JSONObject().apply {
            put("model", model)
            put("messages", messages)
        }

        val rawResponse = postJson(
            urlStr = endpoint,
            bodyJson = body.toString(),
            headers = mapOf("Authorization" to "Bearer ${config.apiKey.trim()}")
        )
        val json = JSONObject(rawResponse)
        val text = json.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            ?.trim()
            .orEmpty()
        return text.ifBlank { throw IllegalStateException("Empty response from ${config.agentName}'s custom channel.") }
    }

    private fun callAnthropicClaudeApi(
        config: AgentApiConfig,
        systemPrompt: String,
        history: List<ChatMessage>,
        userPrompt: String
    ): String {
        val endpoint = config.customBaseUrl.ifBlank { "https://api.anthropic.com/v1/messages" }
        val model = config.modelName.takeIf { it.isNotBlank() && it != "standard-reasoning" } ?: "claude-3-5-sonnet-latest"

        val messages = JSONArray().apply {
            history.forEach { msg ->
                put(
                    JSONObject()
                        .put("role", if (msg.role == "assistant") "assistant" else "user")
                        .put("content", msg.content)
                )
            }
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val body = JSONObject().apply {
            put("model", model)
            put("max_tokens", 1024)
            put("system", systemPrompt)
            put("messages", messages)
        }

        val rawResponse = postJson(
            urlStr = endpoint,
            bodyJson = body.toString(),
            headers = mapOf(
                "x-api-key" to config.apiKey.trim(),
                "anthropic-version" to "2023-06-01"
            )
        )
        val json = JSONObject(rawResponse)
        val contentArr = json.optJSONArray("content")
        val text = buildString {
            if (contentArr != null) {
                for (i in 0 until contentArr.length()) {
                    val block = contentArr.optJSONObject(i)
                    if (block?.optString("type") == "text") {
                        append(block.optString("text"))
                    }
                }
            }
        }.trim()
        return text.ifBlank { throw IllegalStateException("Empty response from ${config.agentName}'s custom channel.") }
    }

    private fun postJson(
        urlStr: String,
        bodyJson: String,
        headers: Map<String, String>
    ): String {
        val connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 40_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(bodyJson)
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.use {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText()
            }.orEmpty()

            if (code !in 200..299) {
                throw IllegalStateException("Neural channel error (HTTP $code): ${responseText.take(240)}")
            }
            return responseText
        } finally {
            connection.disconnect()
        }
    }
}
