package com.tcprivatelimited.hitlerai.data.repository

import android.content.Context
import com.tcprivatelimited.hitlerai.data.local.CouncilSessionDao
import com.tcprivatelimited.hitlerai.data.local.CouncilSessionEntity
import com.tcprivatelimited.hitlerai.data.local.WorkspaceLocalDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class CouncilHistoryRepository(private val daoProvider: () -> CouncilSessionDao) {

    constructor(dao: CouncilSessionDao) : this({ dao })

    constructor(context: Context) : this({
        WorkspaceLocalDatabase.getInstance(context.applicationContext).councilSessionDao()
    })

    private val dao: CouncilSessionDao by lazy(daoProvider)

    fun observeSessions(userId: String, query: String): Flow<List<CouncilSessionEntity>> = flow {
        val localDao = dao
        val trimmed = query.trim()
        val source = if (trimmed.isEmpty()) {
            localDao.observeSessionsForUser(userId)
        } else {
            localDao.searchSessionsForUser(userId, trimmed)
        }
        emitAll(source)
    }.flowOn(Dispatchers.IO)

    suspend fun saveSession(
        userId: String,
        prompt: String,
        turns: Map<String, String>,
        synthesis: String
    ): CouncilSessionEntity = withContext(Dispatchers.IO) {
        val entity = CouncilSessionEntity(
            userId = userId,
            prompt = prompt.trim(),
            edithResponse = turns["Edith"].orEmpty(),
            visionResponse = turns["Vision"].orEmpty(),
            ultronResponse = turns["Ultron"].orEmpty(),
            fridayResponse = turns["Friday"].orEmpty(),
            jarvisResponse = turns["Jarvis"].orEmpty(),
            agentXResponse = turns["AgentX"].orEmpty(),
            synthesis = synthesis,
            createdAtMillis = System.currentTimeMillis()
        )
        val generatedId = dao.insertSession(entity)
        entity.copy(id = generatedId)
    }

    suspend fun deleteSession(sessionId: Long, userId: String) = withContext(Dispatchers.IO) {
        dao.deleteSessionById(sessionId, userId)
    }
}
