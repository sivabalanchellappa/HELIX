package com.tcprivatelimited.hitlerai

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.tcprivatelimited.hitlerai.firebase.configureAppCheck
import com.tcprivatelimited.hitlerai.ui.WorkspaceShell
import com.tcprivatelimited.hitlerai.ui.screens.AuthScreen
import com.tcprivatelimited.hitlerai.ui.theme.HelixTheme
import com.tcprivatelimited.hitlerai.voice.WakeTriggerEvent
import com.tcprivatelimited.hitlerai.voice.WakeWordEventBus
import com.tcprivatelimited.hitlerai.voice.WakeWordForegroundService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        handleWakeLaunchIntent(intent)

        enableEdgeToEdge()

        setContent {
            AppRoot()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWakeLaunchIntent(intent)
    }

    private fun handleWakeLaunchIntent(intent: Intent?) {
        if (intent?.action != WakeWordForegroundService.ACTION_WAKE_TRIGGER_LAUNCH) return
        val agentName = intent.getStringExtra(WakeWordForegroundService.EXTRA_WAKE_AGENT) ?: return
        val isCouncil = intent.getBooleanExtra(WakeWordForegroundService.EXTRA_WAKE_IS_COUNCIL, false)
        val command = intent.getStringExtra(WakeWordForegroundService.EXTRA_WAKE_COMMAND)
        val eventId = intent.getLongExtra(WakeWordForegroundService.EXTRA_WAKE_EVENT_ID, System.nanoTime())
        WakeWordEventBus.emitTrigger(
            WakeTriggerEvent(
                id = eventId,
                agentName = agentName,
                isCouncil = isCouncil,
                command = command,
                alreadyGreeted = true
            )
        )
        // Clear action so configuration changes don't replay the same trigger
        intent.action = null
    }
}

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    if (currentUser == null) {
        HelixTheme(backgroundPreset = com.tcprivatelimited.hitlerai.ui.theme.WorkspaceBackgroundPreset.MIDNIGHT_NEBULA) {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            WorkspaceShell(
                currentUserId = uid,
                onSignedOut = {
                    currentUser = null
                }
            )
        }
    }
}
