package com.tcprivatelimited.hitlerai.voice

/**
 * Shared wake-word matcher for Helix's eight trigger names:
 * 'AgentX', 'Mobius', 'Helix' (Five-AI Council), 'Ultron', 'Vision', 'Jarvis', 'Friday', and 'Edith'.
 *
 * Includes high-recall phonetic aliases for common Android SpeechRecognizer transcriptions.
 */
data class WakeTriggerMatch(
    val agentName: String,
    val isCouncil: Boolean,
    val inlineCommand: String,
    val matchedAlias: String
)

object WakeWordDetector {

    val SUPPORTED_TRIGGERS: List<String> = listOf(
        "AgentX", "Mobius", "Helix", "Ultron", "Vision", "Jarvis", "Friday", "Edith"
    )

    private val COUNCIL_ALIASES: List<String> = listOf(
        "helix", "he lix", "hellix", "hitler", "hit lar", "hitlar", "hittler", "hetler", "hitla", "hedler", "hidler", "he licks",
        "hit ler", "hitler ai", "ai council", "five ai"
    )

    private val AGENT_ALIASES: List<Pair<String, List<String>>> = listOf(
        "AgentX" to listOf("agentx", "agent x", "agent ex", "a gent x"),
        "Mobius" to listOf("mobius", "moebius", "mobious", "mobeus", "mobis"),
        "Vision" to listOf("vision", "vishan", "vison", "vission", "vizion", "vijon"),
        "Ultron" to listOf("ultron", "altron", "ultran", "oltron", "ultro", "ultra on", "all tron"),
        "Jarvis" to listOf("jarvis", "jarviz", "jarves", "jarvish", "charvis", "javis", "jarviss", "garvis", "darvis"),
        "Friday" to listOf("friday", "fri day", "fryday", "fridays"),
        "Edith" to listOf("edith", "edis", "edeth", "idith", "edid", "e dith", "eddie", "hey edit", "ok edit")
    )

    /**
     * Scans speech-recognition hypotheses in ranked order and returns the first matched trigger
     * along with any inline command spoken after the trigger name.
     */
    fun detect(candidates: List<String>): WakeTriggerMatch? {
        for (raw in candidates) {
            val phrase = raw.trim()
            if (phrase.isEmpty()) continue

            for (alias in COUNCIL_ALIASES) {
                val regex = Regex("\\b${Regex.escape(alias)}\\b", RegexOption.IGNORE_CASE)
                if (regex.containsMatchIn(phrase)) {
                    val remainder = stripWakeWordAlias(phrase, alias)
                    return WakeTriggerMatch(
                        agentName = "Head",
                        isCouncil = true,
                        inlineCommand = remainder,
                        matchedAlias = alias
                    )
                }
            }

            for ((canonical, aliases) in AGENT_ALIASES) {
                for (alias in aliases) {
                    val regex = Regex("\\b${Regex.escape(alias)}\\b", RegexOption.IGNORE_CASE)
                    if (regex.containsMatchIn(phrase)) {
                        val remainder = stripWakeWordAlias(phrase, alias)
                        return WakeTriggerMatch(
                            agentName = canonical,
                            isCouncil = false,
                            inlineCommand = remainder,
                            matchedAlias = alias
                        )
                    }
                }
            }
        }
        return null
    }

    fun detect(singlePhrase: String): WakeTriggerMatch? = detect(listOf(singlePhrase))

    fun stripWakeWordAlias(phrase: String, alias: String): String {
        val pattern = Regex(
            "(?:\\b(?:hey|ok|okay|hi|hello|yo|dear|activate|call|wake\\s+up)\\s+)?\\b${Regex.escape(alias)}\\b",
            RegexOption.IGNORE_CASE
        )
        return phrase
            .replaceFirst(pattern, "")
            .trimStart(',', '.', '!', ':', '-', ' ')
            .trim()
    }
}
