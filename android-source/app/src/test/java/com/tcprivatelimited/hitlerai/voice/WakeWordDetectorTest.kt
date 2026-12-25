package com.tcprivatelimited.hitlerai.voice

import com.tcprivatelimited.hitlerai.data.model.MobilePluginId
import com.tcprivatelimited.hitlerai.data.model.WorkspaceCatalog
import com.tcprivatelimited.hitlerai.plugins.DeviceControlAction
import com.tcprivatelimited.hitlerai.plugins.MobilePluginController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordDetectorTest {
    @Test
    fun allEightWakeWordsResolveToTheirExpectedRoutes() {
        val expected = linkedMapOf(
            "AgentX" to "AgentX",
            "Mobius" to "Mobius",
            "Helix" to "Head",
            "Ultron" to "Ultron",
            "Vision" to "Vision",
            "Jarvis" to "Jarvis",
            "Friday" to "Friday",
            "Edith" to "Edith"
        )

        assertEquals(expected.keys.toList(), WakeWordDetector.SUPPORTED_TRIGGERS)
        expected.forEach { (wakeWord, expectedAgent) ->
            val match = WakeWordDetector.detect(wakeWord)
            assertNotNull("Expected wake word to match: $wakeWord", match)
            assertEquals(expectedAgent, match!!.agentName)
            assertEquals(wakeWord == "Helix", match.isCouncil)
        }
    }

    @Test
    fun mobiusSupportsSpeechAliasesAndInlineCommands() {
        val alias = WakeWordDetector.detect("Moebius")
        assertNotNull(alias)
        assertEquals("Mobius", alias!!.agentName)

        val inline = WakeWordDetector.detect("Hey Mobius swipe up")
        assertNotNull(inline)
        assertEquals("Mobius", inline!!.agentName)
        assertEquals("swipe up", inline.inlineCommand)
    }

    @Test
    fun agentXAndMobiusHaveDedicatedVoiceProfiles() {
        assertTrue(WorkspaceCatalog.voiceAgentKeys.contains("AgentX"))
        assertTrue(WorkspaceCatalog.voiceAgentKeys.contains("Mobius"))
        assertEquals("breeze", WorkspaceCatalog.defaultVoicePresetIdForAgent("AgentX"))
        assertEquals("vale", WorkspaceCatalog.defaultVoicePresetIdForAgent("Mobius"))
    }

    @Test
    fun mobiusDeviceCommandsAreRecognizedByTheMobilePluginRouter() {
        val enabledPlugins = MobilePluginId.entries.map { it.id }.toSet()
        val cases = mapOf(
            "go home" to DeviceControlAction.MOBIUS_HOME,
            "go back" to DeviceControlAction.MOBIUS_BACK,
            "show recent apps" to DeviceControlAction.MOBIUS_RECENTS,
            "open notifications" to DeviceControlAction.MOBIUS_NOTIFICATIONS,
            "quick settings" to DeviceControlAction.MOBIUS_QUICK_SETTINGS,
            "scroll up" to DeviceControlAction.MOBIUS_SCROLL_UP,
            "scroll down" to DeviceControlAction.MOBIUS_SCROLL_DOWN,
            "tap center" to DeviceControlAction.MOBIUS_TAP_CENTER,
            "swipe up" to DeviceControlAction.MOBIUS_SWIPE_UP,
            "swipe down" to DeviceControlAction.MOBIUS_SWIPE_DOWN,
            "swipe left" to DeviceControlAction.MOBIUS_SWIPE_LEFT,
            "swipe right" to DeviceControlAction.MOBIUS_SWIPE_RIGHT
        )

        cases.forEach { (spokenCommand, expectedAction) ->
            val parsed = MobilePluginController.parseCommand(spokenCommand, enabledPlugins)
            assertNotNull("Expected Mobius command to parse: $spokenCommand", parsed)
            assertEquals(expectedAction, parsed!!.deviceAction)
        }
        assertTrue(WakeWordDetector.SUPPORTED_TRIGGERS.contains("Mobius"))
    }
}
