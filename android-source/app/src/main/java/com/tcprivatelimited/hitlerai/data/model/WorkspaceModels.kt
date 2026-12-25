package com.tcprivatelimited.hitlerai.data.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val activeAgent: String? = null,
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val senderLabel: String = "YOU",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CouncilSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val edithResponse: String = "",
    val visionResponse: String = "",
    val ultronResponse: String = "",
    val fridayResponse: String = "",
    val jarvisResponse: String = "",
    val agentXResponse: String = "",
    val synthesis: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FeedPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val text: String = "",
    val likes: Long = 0L,
    val likedByMe: Boolean = false,
    val comments: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LibraryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "chat",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkspaceProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val instructions: String = "",
    val preferredAgent: String = "Council",
    val linkedPlugins: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class VoiceGender(val label: String) {
    MALE("Deep tone"),
    FEMALE("Warm tone")
}

enum class VoiceRegion(val displayName: String, val localeTag: String) {
    BRITISH_ENGLISH("British English", "en-GB"),
    HINDI("Hindi", "hi-IN"),
    INDIAN_ENGLISH("Indian English", "en-IN"),
    AMERICAN_ENGLISH("American English", "en-US"),
    AUSTRALIAN_ENGLISH("Australian English", "en-AU")
}

data class AiVoicePreset(
    val id: String,
    val name: String,
    val region: VoiceRegion,
    val gender: VoiceGender,
    val toneDescription: String,
    val basePitch: Float,
    val baseRate: Float,
    val slotIndex: Int
)

data class AgentVoiceSelection(
    val voiceId: String,
    val pitchOffset: Float = 0f,
    val rateOffset: Float = 0f
)

enum class VoiceStyleMode(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val pitchDelta: Float,
    val rateDelta: Float,
    val glowColor: Color
) {
    MELLOW(
        id = "mellow",
        displayName = "Mellow",
        subtitle = "Soft, calm & unhurried",
        pitchDelta = -0.06f,
        rateDelta = -0.05f,
        glowColor = Color(0xFF9F7AEA)
    ),
    GLASSY(
        id = "glassy",
        displayName = "Glassy",
        subtitle = "Warm studio clarity",
        pitchDelta = 0.03f,
        rateDelta = 0.0f,
        glowColor = Color(0xFFD08C60)
    ),
    ROUNDED(
        id = "rounded",
        displayName = "Rounded",
        subtitle = "Smooth & conversational",
        pitchDelta = -0.02f,
        rateDelta = -0.01f,
        glowColor = Color(0xFF38BDF8)
    ),
    CRISP(
        id = "crisp",
        displayName = "Crisp",
        subtitle = "Bright & articulate",
        pitchDelta = 0.08f,
        rateDelta = 0.05f,
        glowColor = Color(0xFF34D399)
    ),
    DEEP(
        id = "deep",
        displayName = "Deep",
        subtitle = "Rich commanding bass",
        pitchDelta = -0.14f,
        rateDelta = -0.04f,
        glowColor = Color(0xFFF472B6)
    );

    companion object {
        fun fromId(id: String?): VoiceStyleMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GLASSY
    }
}

enum class VoiceLanguageOption(
    val id: String,
    val displayName: String,
    val localeTag: String,
    val region: VoiceRegion
) {
    ENGLISH_INDIA("en_in", "English (India)", "en-IN", VoiceRegion.INDIAN_ENGLISH),
    HINDI("hi_in", "Hindi", "hi-IN", VoiceRegion.HINDI),
    ENGLISH_UK("en_gb", "English (UK)", "en-GB", VoiceRegion.BRITISH_ENGLISH),
    ENGLISH_US("en_us", "English (US)", "en-US", VoiceRegion.AMERICAN_ENGLISH),
    ENGLISH_AU("en_au", "English (Australia)", "en-AU", VoiceRegion.AUSTRALIAN_ENGLISH);

    companion object {
        fun fromId(id: String?): VoiceLanguageOption =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ENGLISH_INDIA
    }
}

enum class VoiceSpeedOption(
    val id: String,
    val displayName: String,
    val multiplier: Float
) {
    SLOW("slow", "Slow", 0.85f),
    NORMAL("normal", "Normal", 1.0f),
    BRISK("brisk", "Brisk", 1.15f),
    FAST("fast", "Fast", 1.30f);

    companion object {
        fun fromId(id: String?): VoiceSpeedOption =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NORMAL
    }
}

enum class DictationLanguageOption(
    val id: String,
    val displayName: String,
    val localeTag: String?
) {
    AUTO("auto", "Auto", null),
    ENGLISH_INDIA("en_in", "English (India)", "en-IN"),
    HINDI("hi_in", "Hindi", "hi-IN"),
    ENGLISH_US("en_us", "English (US)", "en-US"),
    ENGLISH_UK("en_gb", "English (UK)", "en-GB");

    companion object {
        fun fromId(id: String?): DictationLanguageOption =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

data class RemoteDesktopDevice(
    val id: String,
    val name: String,
    val deskAddress: String,
    val osLabel: String,
    val lastConnectedLabel: String = "Paired"
)

enum class AiIntelligenceTier(
    val id: String,
    val shortCode: String,
    val fullName: String,
    val levelLabel: String,
    val tagline: String,
    val definition: String,
    val capabilities: List<String>,
    val accentColor: Color,
    val systemDirective: String
) {
    ANI(
        id = "ani",
        shortCode = "Fast",
        fullName = "Focused Precision",
        levelLabel = "Level 1 · Rapid Execution",
        tagline = "Focused single-task precision & speed",
        definition = "Focuses on single or well-defined tasks with rapid, surgical execution.",
        capabilities = listOf(
            "Single-task precision",
            "Fast direct execution",
            "Focused tool & app control"
        ),
        accentColor = Color(0xFF38BDF8),
        systemDirective = "Operate in Focused Precision mode: stay laser-focused on the single well-defined task requested by Boss. Provide fast, concise, direct execution steps without unnecessary tangents."
    ),
    AGI(
        id = "agi",
        shortCode = "Balanced",
        fullName = "Cross-Domain Synthesis",
        levelLabel = "Level 2 · Adaptive Reasoning",
        tagline = "Cross-domain reasoning & adaptive skill transfer",
        definition = "Generalizes knowledge across engineering, design, research, and everyday workflows to connect insights cleanly.",
        capabilities = listOf(
            "Cross-domain transfer",
            "Adaptive problem solving",
            "Multi-discipline planning"
        ),
        accentColor = Color(0xFFA78BFA),
        systemDirective = "Operate in Cross-Domain Synthesis mode: generalize knowledge across engineering, science, design, strategy, and everyday workflows. Connect insights across domains, adapt creatively to novel problems, and produce cohesive end-to-end solutions for Boss."
    ),
    ASI(
        id = "asi",
        shortCode = "Deep",
        fullName = "Frontier Deep Reasoning",
        levelLabel = "Level 3 · Maximum Depth",
        tagline = "First-principles mastery & complex systems problem-solving",
        definition = "Applies rigorous first-principles systems analysis across science, architecture, strategy, and complex problem-solving.",
        capabilities = listOf(
            "First-principles depth",
            "Systems trade-off analysis",
            "Executive blueprint synthesis"
        ),
        accentColor = Color(0xFFF59E0B),
        systemDirective = "Operate in Frontier Deep Reasoning mode: decompose complex problems from first principles across science, technology, and strategy. Surface hidden assumptions, evaluate second- and third-order consequences, optimize trade-offs rigorously, and deliver a clear, elite executive blueprint for Boss while remaining factual and transparent."
    );

    companion object {
        fun fromId(id: String?): AiIntelligenceTier =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ASI
    }
}

enum class AiCapabilityProfile(
    val id: String,
    val shortCode: String,
    val title: String,
    val badgeLabel: String,
    val tagline: String,
    val description: String,
    val strengths: List<String>,
    val accentColor: Color,
    val systemDirective: String
) {
    AUTO(
        id = "auto",
        shortCode = "Smart Auto",
        title = "Smart Auto Router",
        badgeLabel = "SMART ROUTER",
        tagline = "Automatically selects the best engine for every request",
        description = "Inspects each prompt in real time—routing hard algorithms and engineering to Heavy Reasoning & Coding, writing/research/visual creation to All-Rounder Mastery, and Mail/Docs/Drive workflows to Workspace Suite.",
        strengths = listOf(
            "Adaptive routing",
            "Code + Research + Docs",
            "Zero manual switching"
        ),
        accentColor = Color(0xFFA78BFA),
        systemDirective = "Automatically adapt your execution style to the user's task: apply deep formal reasoning and production-grade engineering for coding/hard problems, rich versatility for writing/research/visual creative work, and crisp ready-to-paste productivity drafts for Mail, Docs, and daily workflows."
    ),
    DEEP_REASONING_CODE(
        id = "deep_reasoning_code",
        shortCode = "Code & Logic",
        title = "Heavy Reasoning & Coding",
        badgeLabel = "HARD PROBLEMS",
        tagline = "Hard problems, production coding & deep analysis",
        description = "Engineered for the toughest challenges: full-stack software architecture, complex debugging, algorithmic proofs, security audits, and rigorous multi-step deep analysis.",
        strengths = listOf(
            "Hard Problems",
            "Production Coding",
            "Deep Analysis",
            "Architecture Audits"
        ),
        accentColor = Color(0xFFF59E0B),
        systemDirective = "Active Capability Engine: HEAVY REASONING & CODING. Treat every prompt with maximum analytical rigor. For software and coding tasks, deliver complete, bug-free, production-ready code with edge-case handling, clean architecture, and complexity/trade-off reasoning. For hard analytical or math/science problems, decompose step by step, verify logic before concluding, and surface subtle failure modes."
    ),
    ALL_ROUNDER(
        id = "all_rounder",
        shortCode = "All-Rounder",
        title = "All-Rounder Mastery",
        badgeLabel = "VERSATILE",
        tagline = "Writing, deep research, coding agents & visual creation",
        description = "Balanced flagship versatility across polished long-form writing, structured deep research, autonomous multi-step coding agents, and creative visual/image concept generation.",
        strengths = listOf(
            "Polished Writing",
            "Deep Research",
            "Coding Agents",
            "Image & Visual Direction"
        ),
        accentColor = Color(0xFF10B981),
        systemDirective = "Active Capability Engine: ALL-ROUNDER MASTERY. Deliver versatile, high-polish results across writing, structured research, autonomous coding agent plans, and visual/image generation briefs. Match tone effortlessly, organize findings with clear headings and executive takeaways, and provide ready-to-use creative or agentic deliverables."
    ),
    WORKSPACE_SUITE(
        id = "workspace_suite",
        shortCode = "Mail & Docs",
        title = "Workspace Apps & Value",
        badgeLabel = "CONNECTED SUITE",
        tagline = "Tight integration with Gmail, Docs, Drive & instant daily value",
        description = "Built for tight integration with everyday productivity tools—Gmail, Docs, Sheets, Drive, Calendar, and YouTube—with fast, structured outputs ready to send or drop straight into your files.",
        strengths = listOf(
            "Gmail & Drafts",
            "Docs & Sheets",
            "Drive & Calendar",
            "Fast Daily Value"
        ),
        accentColor = Color(0xFF38BDF8),
        systemDirective = "Active Capability Engine: WORKSPACE APPS & INSTANT VALUE. Optimize for tight productivity integration with Gmail, Docs, Sheets, Drive, Calendar, and everyday tasks. Format emails with ready-to-send Subject + Body, documents with clean copy-ready headings and bullet points, and schedules/checklists with concrete dates, owners, and rapid next actions."
    );

    companion object {
        fun fromId(id: String?): AiCapabilityProfile =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO

        fun resolveForPrompt(selected: AiCapabilityProfile, prompt: String): AiCapabilityProfile {
            if (selected != AUTO) return selected
            val lower = prompt.lowercase()
            val codeAndHardLogicSignals = listOf(
                "code", "kotlin", "python", "java", "typescript", "javascript", "react", "sql",
                "debug", "bug", "error", "exception", "crash", "refactor", "algorithm", "architecture",
                "proof", "theorem", "equation", "calculus", "physics", "optimize", "complexity",
                "github", "vercel", "api", "backend", "database", "compile", "build", "regex", "system design"
            )
            val workspaceSignals = listOf(
                "gmail", "email", "mail", "doc", "docs", "document", "sheet", "sheets", "spreadsheet",
                "drive", "calendar", "meeting", "schedule", "agenda", "memo", "report", "letter",
                "resume", "cover letter", "reply to", "draft an email", "summarize notes"
            )
            return when {
                codeAndHardLogicSignals.any { lower.contains(it) } -> DEEP_REASONING_CODE
                workspaceSignals.any { lower.contains(it) } -> WORKSPACE_SUITE
                else -> ALL_ROUNDER
            }
        }
    }
}


data class AiSpecialist(
    val name: String,
    val role: String,
    val description: String,
    val letter: String,
    val accentColor: Color,
    val voiceGender: VoiceGender,
    val voicePitch: Float,
    val voiceRate: Float,
    val voiceSlotIndex: Int,
    val voiceDescription: String,
    val councilStyle: String,
    val promptPrefix: String
)

enum class AgentApiProvider(
    val id: String,
    val displayName: String,
    val channelSubtitle: String,
    val defaultModel: String,
    val defaultBaseUrl: String,
    val requiresApiKey: Boolean
) {
    FIREBASE_AI_LOGIC(
        id = "firebase_ai_logic",
        displayName = "HELIX Neural Core (Built-in)",
        channelSubtitle = "Default built-in intelligence engine",
        defaultModel = "hitler-neural-core",
        defaultBaseUrl = "",
        requiresApiKey = false
    ),
    GEMINI_API(
        id = "gemini_api",
        displayName = "Neural Channel A (Custom Token)",
        channelSubtitle = "Connect a custom language endpoint",
        defaultModel = "standard-fast",
        defaultBaseUrl = "",
        requiresApiKey = true
    ),
    OPENAI_COMPATIBLE(
        id = "openai_compatible",
        displayName = "Neural Channel B (Custom Endpoint)",
        channelSubtitle = "Connect any custom chat-completions endpoint",
        defaultModel = "standard-pro",
        defaultBaseUrl = "",
        requiresApiKey = true
    ),
    ANTHROPIC_CLAUDE(
        id = "anthropic_claude",
        displayName = "Neural Channel C (Custom Token)",
        channelSubtitle = "Connect an alternate reasoning endpoint",
        defaultModel = "standard-reasoning",
        defaultBaseUrl = "",
        requiresApiKey = true
    );

    companion object {
        fun fromId(id: String?): AgentApiProvider =
            entries.firstOrNull { it.id == id } ?: FIREBASE_AI_LOGIC
    }
}

data class AgentApiConfig(
    val agentName: String,
    val provider: AgentApiProvider = AgentApiProvider.FIREBASE_AI_LOGIC,
    val apiKey: String = "",
    val modelName: String = AgentApiProvider.FIREBASE_AI_LOGIC.defaultModel,
    val customBaseUrl: String = ""
) {
    val isUsingCustomKey: Boolean
        get() = provider.requiresApiKey && apiKey.isNotBlank()
}

enum class MobilePluginId(
    val id: String,
    val title: String,
    val category: String,
    val subtitle: String,
    val packageName: String?,
    val fallbackUrl: String?,
    val voiceHint: String,
    val accentColor: Color
) {
    AD_BLOCKER(
        id = "ad_blocker",
        title = "Ad Blocker Shield",
        category = "Privacy",
        subtitle = "Built-in ad-free & tracker-blocking web browser",
        packageName = null,
        fallbackUrl = "https://duckduckgo.com",
        voiceHint = "\"Open Ad Blocker\" or \"Browse ad-free\"",
        accentColor = Color(0xFF10B981)
    ),
    GITHUB(
        id = "github",
        title = "GitHub",
        category = "Coding",
        subtitle = "Open repositories, issues, PRs, and code reviews",
        packageName = "com.github.android",
        fallbackUrl = "https://github.com",
        voiceHint = "\"Open GitHub\" or \"Search GitHub compose\"",
        accentColor = Color(0xFFA78BFA)
    ),
    VERCEL(
        id = "vercel",
        title = "Vercel",
        category = "Coding",
        subtitle = "Manage deployments, preview builds, and domains",
        packageName = null,
        fallbackUrl = "https://vercel.com/dashboard",
        voiceHint = "\"Open Vercel\" or \"Check deployments\"",
        accentColor = Color(0xFFE2E8F0)
    ),
    GMAIL(
        id = "gmail",
        title = "Gmail & Mail",
        category = "Workspace",
        subtitle = "Open inbox, compose replies, and manage email drafts",
        packageName = "com.google.android.gm",
        fallbackUrl = "https://mail.google.com",
        voiceHint = "\"Open Gmail\" or \"Send email to ...\"",
        accentColor = Color(0xFFEA4335)
    ),
    DOCS(
        id = "docs",
        title = "Docs & Drive",
        category = "Workspace",
        subtitle = "Open Docs, Sheets, and Drive files for instant productivity",
        packageName = "com.google.android.apps.docs.editors.docs",
        fallbackUrl = "https://docs.google.com",
        voiceHint = "\"Open Docs\", \"Open Sheets\", or \"Open Drive\"",
        accentColor = Color(0xFF38BDF8)
    ),
    CANVA(
        id = "canva",
        title = "Canva",
        category = "Design",
        subtitle = "Design posters, thumbnails, reels, and decks",
        packageName = "com.canva.editor",
        fallbackUrl = "https://www.canva.com",
        voiceHint = "\"Open Canva\" or \"Design in Canva\"",
        accentColor = Color(0xFF06B6D4)
    ),
    FIGMA(
        id = "figma",
        title = "Figma",
        category = "Design",
        subtitle = "Review UI prototypes, wireframes, and design systems",
        packageName = "com.figma.mirror",
        fallbackUrl = "https://www.figma.com",
        voiceHint = "\"Open Figma\"",
        accentColor = Color(0xFFF43F5E)
    ),
    SPOTIFY(
        id = "spotify",
        title = "Spotify",
        category = "Music",
        subtitle = "Play songs, playlists, and podcasts hands-free",
        packageName = "com.spotify.music",
        fallbackUrl = "https://open.spotify.com",
        voiceHint = "\"Play chill beats on Spotify\"",
        accentColor = Color(0xFF22C55E)
    ),
    YOUTUBE_MUSIC(
        id = "youtube_music",
        title = "YouTube Music",
        category = "Music",
        subtitle = "Stream tracks, mixes, and music videos by voice",
        packageName = "com.google.android.apps.youtube.music",
        fallbackUrl = "https://music.youtube.com",
        voiceHint = "\"Play focus mix on YouTube Music\"",
        accentColor = Color(0xFFFF4D4F)
    ),
    YOUTUBE(
        id = "youtube",
        title = "YouTube",
        category = "Media",
        subtitle = "Open YouTube or search videos by voice",
        packageName = "com.google.android.youtube",
        fallbackUrl = "https://www.youtube.com",
        voiceHint = "\"Play coding tutorial on YouTube\"",
        accentColor = Color(0xFFEF4444)
    ),
    CAPCUT(
        id = "capcut",
        title = "CapCut Video Editor",
        category = "Video Studio",
        subtitle = "Pick a clip for CapCut + AI storyboard & cut assistant",
        packageName = "com.lemon.lvoverseas",
        fallbackUrl = "https://www.capcut.com",
        voiceHint = "\"Open CapCut\" or \"Edit video in CapCut\"",
        accentColor = Color(0xFFEC4899)
    ),
    CAMERA(
        id = "camera",
        title = "Camera",
        category = "Device",
        subtitle = "Snap photos or record videos on command",
        packageName = null,
        fallbackUrl = null,
        voiceHint = "\"Open camera\" or \"Record a video\"",
        accentColor = Color(0xFF60A5FA)
    ),
    CHROME(
        id = "chrome",
        title = "Chrome",
        category = "Browser",
        subtitle = "Launch Chrome or open any website hands-free",
        packageName = "com.android.chrome",
        fallbackUrl = "https://www.google.com",
        voiceHint = "\"Open Chrome\" or \"Browse tech news\"",
        accentColor = Color(0xFF34D399)
    ),
    GOOGLE_SEARCH(
        id = "google",
        title = "Web Search",
        category = "Search",
        subtitle = "Search the web instantly by voice or text",
        packageName = "com.google.android.googlequicksearchbox",
        fallbackUrl = "https://www.google.com",
        voiceHint = "\"Search latest UI design trends\"",
        accentColor = Color(0xFFFBBF24)
    );

    companion object {
        fun fromId(id: String): MobilePluginId? = entries.firstOrNull { it.id == id }
    }
}

data class QuickPromptItem(
    val title: String,
    val subtitle: String,
    val promptPrefix: String
)

data class WorkTemplateItem(
    val title: String,
    val subtitle: String,
    val promptPrefix: String
)

data class DiscoverTopicItem(
    val title: String,
    val subtitle: String,
    val promptPrefix: String
)

enum class PluginsTab(val title: String) {
    ALL("Plugins"),
    ENGINES("Capability Engines"),
    SHIELD("Global Shield"),
    REMOTE("Remote Desktop"),
    CONNECTORS("Connectors"),
    CHANNELS("AI Channels")
}

enum class WorkspaceDestination(val label: String, val routeTag: String) {
    CHAT("AI Workspace", "chat"),
    VOICE_ASSISTANT("Voice Assistant", "voice_assistant"),
    COUNCIL("AI Council", "council"),
    AGENTX("AGENTX", "agentx"),
    PROJECTS("Projects", "projects"),
    PLUGINS("Plugins", "plugins"),
    AGENTS("My AI Team", "agents"),
    STUDIO("Explore & Studio", "studio"),
    LIBRARY("Library", "library"),
    CUSTOMIZE("Customize", "customize"),
    PROFILE("Profile", "profile"),
    SETTINGS("Settings", "settings"),
    VOICE_PICKER("Voice and dictation", "voice_picker")
}

object WorkspaceCatalog {
    // Six-agent council order: Ultron, Vision, Jarvis, Friday, Edith, AgentX.
    val specialists: List<AiSpecialist> = listOf(
        AiSpecialist(
            name = "Ultron",
            role = "Defensive security & systems strategy",
            description = "Authorized security reviews, threat modelling, system hardening and optimization.",
            letter = "U",
            accentColor = Color(0xFFFF827C),
            voiceGender = VoiceGender.MALE,
            voicePitch = 0.74f,
            voiceRate = 0.98f,
            voiceSlotIndex = 0,
            voiceDescription = "Deep resonant male voice",
            councilStyle = "Direct, rigorous and constructive. Focus on authorized defensive cybersecurity, threat modelling, system hardening and performance. Never provide unauthorized intrusion or destructive attack steps. Treat quantum possibilities as speculative scenarios, not real quantum computation.",
            promptPrefix = "Act as Ultron, my defensive security and systems strategy specialist. Review only authorized systems and help me improve: "
        ),
        AiSpecialist(
            name = "Vision",
            role = "Leadership, foresight & design",
            description = "Leadership, advice, design direction, thoughtful suggestions and supportive collaboration.",
            letter = "V",
            accentColor = Color(0xFFE8BD61),
            voiceGender = VoiceGender.MALE,
            voicePitch = 0.88f,
            voiceRate = 0.94f,
            voiceSlotIndex = 1,
            voiceDescription = "Calm baritone male voice",
            councilStyle = "Thoughtful, warm and measured. Offer leadership, advice, design direction, creative options and supportive collaboration. Treat quantum possibilities as speculative scenario exploration, not actual quantum computation.",
            promptPrefix = "Act as Vision, my leadership, foresight and design advisor. Explore possibilities and practical recommendations for: "
        ),
        AiSpecialist(
            name = "Jarvis",
            role = "Coding, automation & security",
            description = "Coordinates connected AI tools, coding, firewall configuration and practical workflows.",
            letter = "J",
            accentColor = Color(0xFF61D7B8),
            voiceGender = VoiceGender.MALE,
            voicePitch = 0.97f,
            voiceRate = 1.00f,
            voiceSlotIndex = 2,
            voiceDescription = "Refined studio male voice",
            councilStyle = "Friendly, polished and calm. Coordinate connected AI tools, coding, automation, system security and firewall configuration. Treat quantum possibilities as speculative scenario exploration, not actual quantum computation.",
            promptPrefix = "Act as Jarvis, my coding, automation and security specialist. Create a verified, actionable plan for: "
        ),
        AiSpecialist(
            name = "Friday",
            role = "Travel, wellbeing & friendly support",
            description = "Travel planning, practical life advice, wellbeing and caring everyday conversation.",
            letter = "F",
            accentColor = Color(0xFFAD9BFF),
            voiceGender = VoiceGender.FEMALE,
            voicePitch = 1.14f,
            voiceRate = 1.03f,
            voiceSlotIndex = 0,
            voiceDescription = "Bright energetic female voice",
            councilStyle = "Warm, caring, practical and respectful. Help with travel guides, wellbeing, life advice and friendly conversation without pretending to be human. Treat quantum possibilities as speculative scenarios only.",
            promptPrefix = "Act as Friday, my friendly travel and life-advice specialist. Help me plan: "
        ),
        AiSpecialist(
            name = "Edith",
            role = "Gaming, UI/UX & creative technology",
            description = "Gaming and game design, UI/UX, testing, 3D concepts and animation.",
            letter = "E",
            accentColor = Color(0xFF65B9FF),
            voiceGender = VoiceGender.FEMALE,
            voicePitch = 1.05f,
            voiceRate = 0.96f,
            voiceSlotIndex = 1,
            voiceDescription = "Clear articulate female voice",
            councilStyle = "Creative, evidence-led and precise. Specialize in gaming, game design, UI/UX, software testing, 3D concepts, animation and quality assurance. Treat quantum possibilities as speculative scenarios only.",
            promptPrefix = "Act as Edith, my gaming, UI/UX, testing and 3D creative specialist. Design or evaluate: "
        ),
        AiSpecialist(
            name = "AgentX",
            role = "Device orchestration & workflows",
            description = "Friendly, permission-based mobile, PC and laptop workflows through Mobius and connected tools.",
            letter = "A",
            accentColor = Color(0xFFE7A3CF),
            voiceGender = VoiceGender.FEMALE,
            voicePitch = 1.18f,
            voiceRate = 1.00f,
            voiceSlotIndex = 2,
            voiceDescription = "Friendly expressive female voice",
            councilStyle = "Friendly, playful and precise. Plan permission-based mobile, PC and laptop workflows through Mobius and connected integrations. Ask for confirmation before consequential actions and never claim device control without an authorized connected tool. Treat quantum possibilities as speculative scenarios only.",
            promptPrefix = "Act as AgentX, my friendly device and workflow orchestration specialist. Plan a permission-based workflow for: "
        )
    )

    // Helix leads synthesis after six independent specialist perspectives.
    val councilOrder: List<AiSpecialist> = specialists

    val quickPrompts: List<QuickPromptItem> = listOf(
        QuickPromptItem(
            title = "Deep Code",
            subtitle = "Hard problems & architecture",
            promptPrefix = "Use Heavy Reasoning & Coding depth to solve, architect, and write clean production code with edge-case analysis for: "
        ),
        QuickPromptItem(
            title = "All-Rounder",
            subtitle = "Writing, research & visuals",
            promptPrefix = "Use All-Rounder Mastery to write, research thoroughly, or design a visual creative brief for: "
        ),
        QuickPromptItem(
            title = "Mail & Docs",
            subtitle = "Gmail drafts & Docs outlines",
            promptPrefix = "Create a crisp, ready-to-send Gmail draft or structured Docs outline with action items for: "
        ),
        QuickPromptItem(
            title = "Edit Video",
            subtitle = "CapCut storyboard & cuts",
            promptPrefix = "Act as my friendly video editor assistant for CapCut. Create a shot-by-shot edit plan, pacing, transitions, captions, and audio cues for: "
        )
    )

    val workTemplates: List<WorkTemplateItem> = listOf(
        WorkTemplateItem(
            title = "GitHub & Vercel Launch",
            subtitle = "Repo structure, CI checks, preview builds & launch plan.",
            promptPrefix = "Create a clean GitHub repository architecture and Vercel deployment checklist for: "
        ),
        WorkTemplateItem(
            title = "Canva & Figma Design Kit",
            subtitle = "Thumbnails, posters, UI layouts, colors & typography.",
            promptPrefix = "Design a complete Canva and Figma visual concept with layout hierarchy, color tokens, and typography for: "
        ),
        WorkTemplateItem(
            title = "CapCut Video Edit Plan",
            subtitle = "Scene cuts, B-roll, transitions, captions & music beats.",
            promptPrefix = "Create a complete CapCut video editing plan with timestamps, cuts, transitions, text overlays, color tone, and music cues for: "
        ),
        WorkTemplateItem(
            title = "YouTube Script & SEO",
            subtitle = "Hook, retention outline, title ideas, and description.",
            promptPrefix = "Write a high-retention YouTube video script with hook, chapters, title options, and SEO description for: "
        ),
        WorkTemplateItem(
            title = "Project planning",
            subtitle = "Organize work from idea to delivery.",
            promptPrefix = "Create a detailed project plan with scope, milestones, risks and owners for: "
        ),
        WorkTemplateItem(
            title = "Software planning",
            subtitle = "Define requirements and acceptance criteria.",
            promptPrefix = "Create a software requirements specification for: "
        )
    )

    val discoverTopics: List<DiscoverTopicItem> = listOf(
        DiscoverTopicItem(
            title = "Coding & Deployment",
            subtitle = "GitHub · Vercel · full-stack architecture · performance",
            promptPrefix = "Give me modern coding best practices, GitHub workflows, and Vercel deployment tips for: "
        ),
        DiscoverTopicItem(
            title = "Design & Brand Studio",
            subtitle = "Canva · Figma · visual identity · thumbnails",
            promptPrefix = "Help me brainstorm bold design concepts, Canva/Figma layouts, and brand direction for: "
        ),
        DiscoverTopicItem(
            title = "Video Creation & CapCut",
            subtitle = "Reels · shorts · transitions · storytelling",
            promptPrefix = "Give me trending short-form video editing workflows, hooks, and CapCut pacing techniques for: "
        ),
        DiscoverTopicItem(
            title = "Music & Focus Playlists",
            subtitle = "Spotify · YouTube Music · deep work · creative flow",
            promptPrefix = "Curate a mood-matched playlist theme and focus soundtrack ideas for Spotify and YouTube Music around: "
        )
    )

    val voicePresets: List<AiVoicePreset> = listOf(
        // British English
        AiVoicePreset("arbor", "Arbor", VoiceRegion.BRITISH_ENGLISH, VoiceGender.MALE, "Warm British baritone", 0.92f, 0.98f, 0),
        AiVoicePreset("vale", "Vale", VoiceRegion.BRITISH_ENGLISH, VoiceGender.FEMALE, "Refined British clarity", 1.06f, 0.99f, 0),
        AiVoicePreset("arthur", "Arthur", VoiceRegion.BRITISH_ENGLISH, VoiceGender.MALE, "Crisp studio cadence", 0.96f, 1.00f, 1),
        AiVoicePreset("clara", "Clara", VoiceRegion.BRITISH_ENGLISH, VoiceGender.FEMALE, "Clear editorial British", 1.12f, 0.97f, 1),
        // Hindi
        AiVoicePreset("leher", "Leher", VoiceRegion.HINDI, VoiceGender.FEMALE, "Expressive Hindi tone", 1.06f, 0.98f, 0),
        AiVoicePreset("neer", "Neer", VoiceRegion.HINDI, VoiceGender.MALE, "Calm deep Hindi tone", 0.88f, 0.96f, 0),
        AiVoicePreset("meera", "Meera", VoiceRegion.HINDI, VoiceGender.FEMALE, "Warm conversational Hindi", 1.12f, 1.00f, 0),
        AiVoicePreset("aarav", "Aarav", VoiceRegion.HINDI, VoiceGender.MALE, "Confident Hindi narrator", 0.94f, 1.01f, 0),
        // Indian English
        AiVoicePreset("vikram", "Vikram", VoiceRegion.INDIAN_ENGLISH, VoiceGender.MALE, "Articulate Indian baritone", 0.90f, 0.98f, 0),
        AiVoicePreset("kavya", "Kavya", VoiceRegion.INDIAN_ENGLISH, VoiceGender.FEMALE, "Friendly Indian English", 1.08f, 1.00f, 0),
        AiVoicePreset("rohan", "Rohan", VoiceRegion.INDIAN_ENGLISH, VoiceGender.MALE, "Energetic studio tone", 0.98f, 1.03f, 1),
        AiVoicePreset("ananya", "Ananya", VoiceRegion.INDIAN_ENGLISH, VoiceGender.FEMALE, "Smooth calm tone", 1.03f, 0.96f, 1),
        // American English
        AiVoicePreset("cove", "Cove", VoiceRegion.AMERICAN_ENGLISH, VoiceGender.MALE, "Composed resonant baritone", 0.86f, 0.96f, 0),
        AiVoicePreset("sol", "Sol", VoiceRegion.AMERICAN_ENGLISH, VoiceGender.FEMALE, "Savvy radiant tone", 1.08f, 1.02f, 0),
        AiVoicePreset("bubbie", "Bubbie", VoiceRegion.AMERICAN_ENGLISH, VoiceGender.FEMALE, "Playful upbeat tone", 1.18f, 1.05f, 1),
        AiVoicePreset("spruce", "Spruce", VoiceRegion.AMERICAN_ENGLISH, VoiceGender.MALE, "Deep steady strategist", 0.76f, 0.96f, 1),
        AiVoicePreset("breeze", "Breeze", VoiceRegion.AMERICAN_ENGLISH, VoiceGender.FEMALE, "Animated friendly tone", 1.13f, 1.03f, 2),
        AiVoicePreset("maple", "Maple", VoiceRegion.AMERICAN_ENGLISH, VoiceGender.FEMALE, "Warm candid tone", 1.04f, 0.98f, 3),
        AiVoicePreset("juniper", "Juniper", VoiceRegion.AMERICAN_ENGLISH, VoiceGender.FEMALE, "Bright open tone", 1.10f, 1.01f, 4),
        AiVoicePreset("ember", "Ember", VoiceRegion.AMERICAN_ENGLISH, VoiceGender.MALE, "Confident bold tone", 0.92f, 1.02f, 2),
        AiVoicePreset("atlas", "Atlas", VoiceRegion.AMERICAN_ENGLISH, VoiceGender.MALE, "Commanding low bass", 0.72f, 0.93f, 3),
        // Australian English
        AiVoicePreset("harbor", "Harbor", VoiceRegion.AUSTRALIAN_ENGLISH, VoiceGender.MALE, "Relaxed Australian tone", 0.92f, 0.99f, 0),
        AiVoicePreset("skye", "Skye", VoiceRegion.AUSTRALIAN_ENGLISH, VoiceGender.FEMALE, "Crisp Australian tone", 1.09f, 1.01f, 0)
    )

    val voiceAgentKeys: List<String> = listOf("Head", "Ultron", "Vision", "Jarvis", "Friday", "Edith", "AgentX", "Mobius")

    fun voicePresetById(id: String?): AiVoicePreset =
        voicePresets.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: voicePresets.first()

    fun defaultVoicePresetIdForAgent(agentName: String): String = when (agentName.lowercase()) {
        "vision" -> "cove"
        "ultron" -> "spruce"
        "jarvis" -> "arbor"
        "friday" -> "breeze"
        "edith" -> "vale"
        "agentx" -> "breeze"
        "mobius" -> "vale"
        else -> "atlas"
    }

    fun specialistByName(name: String?): AiSpecialist? =
        specialists.firstOrNull { it.name.equals(name, ignoreCase = true) }
}
