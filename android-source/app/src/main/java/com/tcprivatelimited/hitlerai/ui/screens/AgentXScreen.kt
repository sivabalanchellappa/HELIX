package com.tcprivatelimited.hitlerai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.tcprivatelimited.hitlerai.R
import com.tcprivatelimited.hitlerai.data.repository.AgentXRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val agentXStages = listOf("Researcher", "Analyst", "Developer", "Documentation")

@Composable
fun AgentXScreen(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { AgentXRepository() }
    val firestore = remember(context) {
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    }

    var objective by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("deep") }
    var taskId by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf<JSONObject?>(null) }
    var outputs by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var statuses by remember { mutableStateOf(mapOf("Planner" to "queued", "Researcher" to "queued", "Analyst" to "queued", "Developer" to "queued", "Documentation" to "queued", "Supervisor" to "queued")) }
    var workflowStatus by remember { mutableStateOf("idle") }
    var approved by remember { mutableStateOf(false) }
    var activeAgent by remember { mutableStateOf("") }
    var review by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pauseAfterStage by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var restored by remember { mutableStateOf(false) }
    var createdAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var completedAt by remember { mutableStateOf<Long?>(null) }

    fun mapOfJson(value: JSONObject): Map<String, Any?> {
        val result = linkedMapOf<String, Any?>()
        val keys = value.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val item = value.opt(key)
            result[key] = when (item) {
                is JSONObject -> mapOfJson(item)
                is JSONArray -> (0 until item.length()).map { index ->
                    val child = item.opt(index)
                    if (child is JSONObject) mapOfJson(child) else child
                }
                JSONObject.NULL -> null
                else -> item
            }
        }
        return result
    }

    fun tasksFromPlan(source: JSONObject): List<Map<String, Any?>> {
        val tasks = source.optJSONArray("tasks") ?: JSONArray()
        return (0 until tasks.length()).map { index ->
            val item = tasks.optJSONObject(index) ?: JSONObject()
            mapOfJson(item)
        }
    }

    suspend fun persist(
        status: String = workflowStatus,
        savedOutputs: Map<String, String> = outputs,
        savedStatuses: Map<String, String> = statuses,
        savedReview: JSONObject? = review,
        savedCompletedAt: Long? = completedAt
    ) {
        val currentPlan = plan ?: return
        if (taskId.isBlank() || currentUserId.isBlank()) return
        val now = System.currentTimeMillis()
        val payload = hashMapOf<String, Any?>(
            "userId" to currentUserId,
            "title" to currentPlan.optString("title", objective.take(120)),
            "objective" to objective.take(4000),
            "mode" to mode,
            "status" to status,
            "plan" to mapOfJson(currentPlan),
            "outputs" to savedOutputs,
            "agentStatuses" to savedStatuses,
            "approved" to approved,
            "activeAgent" to activeAgent.take(40),
            "review" to savedReview?.let { mapOfJson(it) },
            "error" to error.take(1000),
            "createdAt" to createdAt,
            "updatedAt" to now,
            "completedAt" to savedCompletedAt
        )
        firestore.collection("users").document(currentUserId)
            .collection("agentTasks").document(taskId)
            .set(payload).await()
    }

    LaunchedEffect(currentUserId) {
        if (currentUserId.isBlank()) return@LaunchedEffect
        try {
            val latest = firestore.collection("users").document(currentUserId)
                .collection("agentTasks")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(1)
                .get().await().documents.firstOrNull() ?: return@LaunchedEffect

            taskId = latest.id
            objective = latest.getString("objective").orEmpty()
            mode = latest.getString("mode") ?: "deep"
            workflowStatus = latest.getString("status") ?: "paused"
            approved = latest.getBoolean("approved") ?: false
            activeAgent = latest.getString("activeAgent").orEmpty()
            createdAt = latest.getLong("createdAt") ?: System.currentTimeMillis()
            completedAt = latest.getLong("completedAt")
            outputs = (latest.get("outputs") as? Map<*, *>)?.mapNotNull { (key, value) ->
                if (key is String && value is String) key to value else null
            }?.toMap() ?: emptyMap()
            statuses = (latest.get("agentStatuses") as? Map<*, *>)?.mapNotNull { (key, value) ->
                if (key is String && value is String) key to value else null
            }?.toMap() ?: statuses
            val savedPlan = latest.get("plan")
            plan = if (savedPlan is Map<*, *>) {
                JSONObject(savedPlan)
            } else {
                val taskRows = savedPlan as? List<*> ?: emptyList<Any>()
                val taskArray = JSONArray()
                taskRows.forEach { row -> if (row is Map<*, *>) taskArray.put(JSONObject(row)) }
                JSONObject()
                    .put("title", latest.getString("title").orEmpty())
                    .put("objective", objective)
                    .put("tasks", taskArray)
            }
            val savedReview = latest.get("review") as? Map<*, *>
            if (savedReview != null) review = JSONObject(savedReview)
            restored = true
        } catch (exception: Exception) {
            error = "Could not restore AGENTX history: " + (exception.message ?: "Firestore unavailable.")
        }
    }

    fun startPlanning() {
        if (objective.isBlank() || busy) return
        scope.launch {
            busy = true
            error = ""
            try {
                val response = repository.createPlan(objective.trim(), mode)
                val generatedPlan = response.optJSONObject("plan")
                    ?: throw IllegalStateException("Planner returned an empty plan.")
                plan = generatedPlan
                taskId = UUID.randomUUID().toString()
                createdAt = System.currentTimeMillis()
                completedAt = null
                outputs = emptyMap()
                review = null
                approved = false
                activeAgent = "Planner"
                workflowStatus = "awaiting_approval"
                statuses = mapOf("Planner" to "complete", "Researcher" to "queued", "Analyst" to "queued", "Developer" to "queued", "Documentation" to "queued", "Supervisor" to "queued")
                persist()
            } catch (exception: Exception) {
                error = exception.message ?: "AGENTX could not create a plan."
            } finally {
                busy = false
            }
        }
    }

    fun executeWorkflow() {
        if (!approved || plan == null || busy) return
        scope.launch {
            busy = true
            pauseAfterStage = false
            error = ""
            var currentOutputs = outputs
            var currentStatuses = statuses
            try {
                workflowStatus = "running"
                persist(status = "running", savedOutputs = currentOutputs, savedStatuses = currentStatuses)
                val taskArray = plan?.optJSONArray("tasks") ?: JSONArray()
                for (agent in agentXStages) {
                    if (currentOutputs.containsKey(agent)) continue
                    val task = (0 until taskArray.length())
                        .mapNotNull { taskArray.optJSONObject(it) }
                        .firstOrNull { it.optString("agent") == agent } ?: JSONObject()
                    activeAgent = agent
                    currentStatuses = currentStatuses + (agent to "running")
                    statuses = currentStatuses
                    persist(status = "running", savedOutputs = currentOutputs, savedStatuses = currentStatuses)

                    val result = repository.executeAgent(
                        agent = agent,
                        objective = objective,
                        task = task,
                        plan = plan ?: JSONObject(),
                        priorOutputs = currentOutputs,
                        mode = mode
                    )
                    currentOutputs = currentOutputs + (agent to result)
                    currentStatuses = currentStatuses + (agent to "complete")
                    outputs = currentOutputs
                    statuses = currentStatuses
                    persist(status = "running", savedOutputs = currentOutputs, savedStatuses = currentStatuses)

                    if (pauseAfterStage) {
                        workflowStatus = "paused"
                        persist(status = "paused", savedOutputs = currentOutputs, savedStatuses = currentStatuses)
                        return@launch
                    }
                }

                activeAgent = "Supervisor"
                currentStatuses = currentStatuses + ("Supervisor" to "running")
                statuses = currentStatuses
                persist(status = "running", savedOutputs = currentOutputs, savedStatuses = currentStatuses)
                val supervisor = repository.review(objective, plan ?: JSONObject(), currentOutputs, mode)
                review = supervisor
                val decision = supervisor.optString("decision", "revise")
                workflowStatus = if (decision == "approved" && supervisor.optInt("score") >= 80) "completed" else "review_required"
                currentStatuses = currentStatuses + ("Supervisor" to if (workflowStatus == "completed") "complete" else "needs_revision")
                statuses = currentStatuses
                completedAt = if (workflowStatus == "completed") System.currentTimeMillis() else null
                persist(status = workflowStatus, savedOutputs = currentOutputs, savedStatuses = currentStatuses, savedReview = supervisor, savedCompletedAt = completedAt)
            } catch (exception: Exception) {
                error = exception.message ?: "An AGENTX agent could not finish."
                workflowStatus = "paused"
                persist(status = "paused", savedOutputs = currentOutputs, savedStatuses = currentStatuses)
            } finally {
                busy = false
            }
        }
    }

    val stageTasks = plan?.optJSONArray("tasks") ?: JSONArray()
    val statusAccent = when (workflowStatus) {
        "completed" -> Color(0xFF78D9B0)
        "review_required" -> Color(0xFFFFC27C)
        "running" -> Color(0xFF8DD7F4)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("HITLER AI  /  AUTONOMOUS WORKFLOWS", color = MaterialTheme.colorScheme.primary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Text("AGENTX", color = MaterialTheme.colorScheme.onBackground, fontSize = 31.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
                Text("Collaborative planning. Specialist execution. Supervisor-verified delivery.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 18.sp)
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("NEW MISSION", color = MaterialTheme.colorScheme.primary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    OutlinedTextField(
                        value = objective,
                        onValueChange = { objective = it.take(4000) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 6,
                        label = { Text("Task objective") },
                        placeholder = { Text("Describe the outcome you want the AI team to deliver…") }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("DEPTH", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        listOf("fast", "balanced", "deep").forEach { option ->
                            TextButton(onClick = { mode = option }) {
                                Text(option.uppercase(), color = if (mode == option) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
                            }
                        }
                    }
                    Button(
                        onClick = ::startPlanning,
                        enabled = objective.isNotBlank() && !busy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF87DCD5), contentColor = Color(0xFF101B26))
                    ) {
                        if (busy && plan == null) CircularProgressIndicator(modifier = Modifier.width(16.dp).height(16.dp), strokeWidth = 2.dp, color = Color(0xFF101B26))
                        else Text("Generate execution plan", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (restored) Text("Restored your latest saved AGENTX workflow from Firestore.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
            if (plan != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("PLANNER / HEAD", color = MaterialTheme.colorScheme.primary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                                Text(plan?.optString("title").orEmpty(), color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(workflowStatus.replace('_', ' ').uppercase(), color = statusAccent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(objective, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 17.sp)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Text("SPECIALIST EXECUTION", color = MaterialTheme.colorScheme.primary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        (0 until stageTasks.length()).forEach { index ->
                            val item = stageTasks.optJSONObject(index) ?: JSONObject()
                            val agent = item.optString("agent")
                            val title = item.optString("title", agent)
                            val detail = item.optString("description")
                            val done = outputs[agent] != null
                            Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(agent, color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text(statuses[agent] ?: "queued", color = if (done) Color(0xFF78D9B0) else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 8.sp)
                                }
                                Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                if (detail.isNotBlank()) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f), fontSize = 9.sp, lineHeight = 14.sp)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (!approved) {
                                Button(
                                    onClick = {
                                        approved = true
                                        workflowStatus = "running"
                                        scope.launch {
                                            try { persist(status = "running"); executeWorkflow() }
                                            catch (exception: Exception) { error = exception.message ?: "Could not save approval." }
                                        }
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF87DCD5), contentColor = Color(0xFF101B26))
                                ) { Text("Approve & execute", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                            } else if (workflowStatus != "completed" && workflowStatus != "review_required") {
                                Button(onClick = ::executeWorkflow, enabled = !busy, modifier = Modifier.weight(1f)) {
                                    Text(if (workflowStatus == "paused") "Resume workflow" else "Run workflow", fontSize = 10.sp)
                                }
                            }
                            if (busy) {
                                TextButton(onClick = { pauseAfterStage = true }) { Text("Pause", fontSize = 10.sp) }
                            }
                        }
                    }
                }

                outputs.forEach { (agent, content) ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(agent.uppercase(), color = MaterialTheme.colorScheme.primary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                            Text(content, color = MaterialTheme.colorScheme.onSurface, fontSize = 10.sp, lineHeight = 16.sp)
                        }
                    }
                }

                review?.let { supervisor ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("SUPERVISOR REVIEW", color = MaterialTheme.colorScheme.primary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                            Text(supervisor.optInt("score").toString() + " / 100", color = statusAccent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Text(supervisor.optString("summary"), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 17.sp)
                            val issues = supervisor.optJSONArray("issues") ?: JSONArray()
                            (0 until issues.length()).forEach { index -> Text("• " + issues.optString(index), color = MaterialTheme.colorScheme.error, fontSize = 10.sp) }
                        }
                    }
                }
            }

            if (error.isNotBlank()) {
                Text(error, color = MaterialTheme.colorScheme.error, fontSize = 10.sp, lineHeight = 16.sp)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                "Human-supervised: AGENTX produces plans and content. It does not browse live websites, run code, access a desktop, send messages, spend money or deploy services.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 9.sp,
                lineHeight = 15.sp
            )
        }
    }
}
