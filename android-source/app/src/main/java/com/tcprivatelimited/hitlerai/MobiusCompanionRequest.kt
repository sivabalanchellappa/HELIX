package com.tcprivatelimited.hitlerai

import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MobiusCompanionRequest(val id: String, val action: String)

object MobiusCompanionRequestBus {
    private val _pending = MutableStateFlow<MobiusCompanionRequest?>(null)
    val pending: StateFlow<MobiusCompanionRequest?> = _pending.asStateFlow()

    private val allowedActions = setOf("home", "back", "recents", "notifications", "quick_settings", "lock_screen", "scroll_up", "scroll_down")

    fun accept(uri: Uri?) {
        if (uri?.scheme != "helix" || uri.host != "mobius" || uri.path != "/action") return
        val action = uri.getQueryParameter("action") ?: return
        val id = uri.getQueryParameter("requestId") ?: return
        if (action !in allowedActions || id.length !in 8..80) return
        _pending.value = MobiusCompanionRequest(id, action)
    }

    fun clear(id: String) {
        if (_pending.value?.id == id) _pending.value = null
    }
}
