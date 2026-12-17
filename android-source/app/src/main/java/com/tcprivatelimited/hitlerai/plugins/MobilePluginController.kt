package com.tcprivatelimited.hitlerai.plugins

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.tcprivatelimited.hitlerai.accessibility.SkydiveAccessibilityService
import com.tcprivatelimited.hitlerai.data.model.MobilePluginId
import java.net.URLEncoder
import java.util.Locale

enum class DeviceControlAction {
    DIAL_PHONE,
    SEND_SMS,
    SEND_WHATSAPP,
    SEND_EMAIL,
    SET_ALARM,
    SET_TIMER,
    NAVIGATE_MAPS,
    FLASHLIGHT_ON,
    FLASHLIGHT_OFF,
    VOLUME_UP,
    VOLUME_DOWN,
    VOLUME_MUTE,
    VOLUME_UNMUTE,
    OPEN_WIFI_SETTINGS,
    OPEN_BLUETOOTH_SETTINGS,
    OPEN_DISPLAY_SETTINGS,
    OPEN_SOUND_SETTINGS,
    OPEN_BATTERY_SETTINGS,
    OPEN_DEVICE_SETTINGS,
    OPEN_CALCULATOR,
    OPEN_CALENDAR,
    OPEN_CLOCK,
    SKYDIVE_HOME,
    SKYDIVE_BACK,
    SKYDIVE_RECENTS,
    SKYDIVE_NOTIFICATIONS,
    SKYDIVE_QUICK_SETTINGS,
    SKYDIVE_SCROLL_UP,
    SKYDIVE_SCROLL_DOWN,
    SKYDIVE_TAP_CENTER,
    SKYDIVE_SWIPE_UP,
    SKYDIVE_SWIPE_DOWN,
    SKYDIVE_SWIPE_LEFT,
    SKYDIVE_SWIPE_RIGHT
}

data class MobilePluginCommand(
    val plugin: MobilePluginId? = null,
    val deviceAction: DeviceControlAction? = null,
    val query: String? = null,
    val secondaryText: String? = null,
    val intArg1: Int = 0,
    val intArg2: Int = 0,
    val recordVideo: Boolean = false,
    val pickVideoForCapCut: Boolean = false,
    val openInAdBlocker: Boolean = false,
    val shouldAlsoAskAi: Boolean = false
)

data class PluginExecutionResult(
    val launched: Boolean,
    val statusMessage: String,
    val spokenConfirmation: String
)

object MobilePluginController {

    /**
     * Parses natural voice or text commands targeting mobile apps, phone calls, alarms, timers,
     * messages, maps, system settings, flashlight, volume, coding/design tools, music, or Ad Blocker.
     */
    fun parseCommand(rawText: String, enabledPluginIds: Set<String>): MobilePluginCommand? {
        val text = rawText.trim()
        if (text.isBlank()) return null
        val lower = text.lowercase(Locale.US)

        // 1. Device & Software Control Commands (Hey Google / Astra style)
        parseDeviceControlCommand(text, lower)?.let { return it }

        // 2. Ad Blocker Shield Hub & OTT / Social web apps inside Shield
        if (enabledPluginIds.contains(MobilePluginId.AD_BLOCKER.id)) {
            val shieldDirectRoutes = listOf(
                listOf("netflix") to "https://www.netflix.com",
                listOf("amazon prime", "prime video") to "https://www.primevideo.com",
                listOf("disney plus", "disney+", "disneyplus") to "https://www.disneyplus.com",
                listOf("zee5", "zee 5") to "https://www.zee5.com",
                listOf("sun nxt", "sun next", "sunnxt") to "https://www.sunnxt.com",
                listOf("mx player", "mxplayer") to "https://www.mxplayer.in",
                listOf("jiohotstar", "hotstar") to "https://www.hotstar.com",
                listOf("sonyliv", "sony liv") to "https://www.sonyliv.com",
                listOf("whatsapp", "whats app") to "https://web.whatsapp.com",
                listOf("instagram", "insta") to "https://www.instagram.com",
                listOf("snapchat", "snap chat") to "https://web.snapchat.com",
                listOf("telegram") to "https://web.telegram.org"
            )
            for ((keywords, url) in shieldDirectRoutes) {
                if (keywords.any { lower.contains(it) }) {
                    return MobilePluginCommand(
                        plugin = MobilePluginId.AD_BLOCKER,
                        query = url,
                        openInAdBlocker = true
                    )
                }
            }
            if (lower.contains("ad blocker") || lower.contains("adblocker") ||
                lower.contains("block ads") || lower.contains("ad free") ||
                lower.contains("ad-free") || lower.contains("private browser") ||
                lower.contains("shield hub")
            ) {
                val query = extractTargetAfter(
                    text,
                    listOf("browse ad-free", "browse ad free", "ad blocker for", "open ad blocker", "ad blocker", "adblocker", "block ads on", "block ads", "shield hub")
                )
                return MobilePluginCommand(
                    plugin = MobilePluginId.AD_BLOCKER,
                    query = query.ifBlank { null },
                    openInAdBlocker = true
                )
            }
        }

        // 3. Camera (photo or video capture)
        if (enabledPluginIds.contains(MobilePluginId.CAMERA.id) &&
            (lower.contains("open camera") || lower.contains("take a photo") ||
                lower.contains("take photo") || lower.contains("take picture") ||
                lower.contains("selfie") || lower.contains("record video") ||
                lower.contains("shoot video") || lower.contains("start camera"))
        ) {
            val isVideo = lower.contains("record") || lower.contains("video") || lower.contains("shoot")
            return MobilePluginCommand(plugin = MobilePluginId.CAMERA, recordVideo = isVideo)
        }

        // 4. CapCut Video Editor
        if (enabledPluginIds.contains(MobilePluginId.CAPCUT.id) &&
            (lower.contains("capcut") || lower.contains("cap cut") ||
                (lower.contains("edit") && lower.contains("video")))
        ) {
            val wantsClipPicker = lower.contains("pick") || lower.contains("select") ||
                lower.contains("choose") || lower.contains("import") ||
                (lower.contains("edit") && lower.contains("video") && !lower.contains("plan") && !lower.contains("script"))
            val wantsAiPlan = lower.contains("plan") || lower.contains("script") ||
                lower.contains("ideas") || lower.contains("storyboard") || lower.contains("help me edit")
            return MobilePluginCommand(
                plugin = MobilePluginId.CAPCUT,
                pickVideoForCapCut = wantsClipPicker && !wantsAiPlan,
                shouldAlsoAskAi = wantsAiPlan
            )
        }

        // 5. GitHub
        if (enabledPluginIds.contains(MobilePluginId.GITHUB.id) &&
            (lower.contains("github") || lower.contains("git hub"))
        ) {
            val query = extractTargetAfter(
                text,
                listOf("search github for", "search git hub for", "open github", "open git hub", "github", "git hub")
            )
            return MobilePluginCommand(plugin = MobilePluginId.GITHUB, query = query.ifBlank { null })
        }

        // 6. Vercel
        if (enabledPluginIds.contains(MobilePluginId.VERCEL.id) &&
            (lower.contains("vercel") || lower.contains("versel"))
        ) {
            return MobilePluginCommand(plugin = MobilePluginId.VERCEL)
        }

        // 6b. Gmail & Mail
        if (enabledPluginIds.contains(MobilePluginId.GMAIL.id) &&
            (lower.contains("open gmail") || lower.contains("check gmail") ||
                lower == "gmail" || lower.contains("launch gmail"))
        ) {
            return MobilePluginCommand(plugin = MobilePluginId.GMAIL)
        }

        // 6c. Docs, Sheets & Drive
        if (enabledPluginIds.contains(MobilePluginId.DOCS.id) &&
            (lower.contains("open docs") || lower.contains("google docs") ||
                lower.contains("new doc") || lower.contains("create doc") ||
                lower.contains("open sheets") || lower.contains("google sheets") ||
                lower.contains("open drive") || lower.contains("google drive"))
        ) {
            val subTarget = when {
                lower.contains("sheet") -> "sheets"
                lower.contains("drive") -> "drive"
                else -> "docs"
            }
            return MobilePluginCommand(plugin = MobilePluginId.DOCS, query = subTarget)
        }

        // 7. Canva
        if (enabledPluginIds.contains(MobilePluginId.CANVA.id) &&
            lower.contains("canva")
        ) {
            val query = extractTargetAfter(
                text,
                listOf("design in canva", "search canva for", "open canva", "canva")
            )
            return MobilePluginCommand(plugin = MobilePluginId.CANVA, query = query.ifBlank { null })
        }

        // 8. Figma
        if (enabledPluginIds.contains(MobilePluginId.FIGMA.id) &&
            lower.contains("figma")
        ) {
            return MobilePluginCommand(plugin = MobilePluginId.FIGMA)
        }

        // 9. Spotify
        if (enabledPluginIds.contains(MobilePluginId.SPOTIFY.id) &&
            lower.contains("spotify")
        ) {
            val query = extractMediaQuery(text, listOf("on spotify", "in spotify", "spotify"))
            return MobilePluginCommand(plugin = MobilePluginId.SPOTIFY, query = query.ifBlank { null })
        }

        // 10. YouTube Music (check before YouTube!)
        if (enabledPluginIds.contains(MobilePluginId.YOUTUBE_MUSIC.id) &&
            (lower.contains("youtube music") || lower.contains("yt music"))
        ) {
            val query = extractMediaQuery(text, listOf("on youtube music", "in youtube music", "youtube music", "on yt music", "yt music"))
            return MobilePluginCommand(plugin = MobilePluginId.YOUTUBE_MUSIC, query = query.ifBlank { null })
        }

        // 11. YouTube (handles "open youtube play some sad song", "play sad song on youtube", etc.)
        if (enabledPluginIds.contains(MobilePluginId.YOUTUBE.id) &&
            (lower.contains("youtube") || lower.contains("you tube"))
        ) {
            val query = extractMediaQuery(text, listOf("on youtube", "in youtube", "youtube", "on you tube", "you tube"))
            return MobilePluginCommand(plugin = MobilePluginId.YOUTUBE, query = query.ifBlank { null })
        }

        // 12. Direct natural "play <song / music / video>" command without naming an app -> defaults to YouTube or Spotify
        val directPlayMatch = Regex("^(?:please\\s+)?play\\s+(?:some\\s+|a\\s+|the\\s+)?(.+)", RegexOption.IGNORE_CASE).find(text)
        if (directPlayMatch != null) {
            val songQuery = directPlayMatch.groupValues[1]
                .replace(Regex("\\b(?:for me|please|right now|now)\\b", RegexOption.IGNORE_CASE), "")
                .trim(' ', ',', '.', '!')
            if (songQuery.isNotBlank() && songQuery.length <= 80) {
                val targetPlugin = when {
                    enabledPluginIds.contains(MobilePluginId.YOUTUBE.id) -> MobilePluginId.YOUTUBE
                    enabledPluginIds.contains(MobilePluginId.YOUTUBE_MUSIC.id) -> MobilePluginId.YOUTUBE_MUSIC
                    enabledPluginIds.contains(MobilePluginId.SPOTIFY.id) -> MobilePluginId.SPOTIFY
                    else -> null
                }
                if (targetPlugin != null) {
                    return MobilePluginCommand(plugin = targetPlugin, query = songQuery)
                }
            }
        }

        // 13. Chrome / Direct Website
        if (enabledPluginIds.contains(MobilePluginId.CHROME.id) &&
            (lower.contains("open chrome") || lower.contains("launch chrome") ||
                lower.startsWith("browse ") || lower.startsWith("open website "))
        ) {
            val target = extractTargetAfter(
                text,
                listOf("open chrome and search", "open chrome", "launch chrome", "open website", "browse")
            )
            return MobilePluginCommand(
                plugin = MobilePluginId.CHROME,
                query = target.ifBlank { null },
                openInAdBlocker = enabledPluginIds.contains(MobilePluginId.AD_BLOCKER.id)
            )
        }

        // 14. Web Search
        if (enabledPluginIds.contains(MobilePluginId.GOOGLE_SEARCH.id) &&
            (lower.startsWith("search web for ") || lower.startsWith("search for ") ||
                lower.startsWith("search ") && lower.contains(" online"))
        ) {
            val query = extractTargetAfter(
                text,
                listOf("search web for", "search for", "search")
            )
            return MobilePluginCommand(
                plugin = MobilePluginId.GOOGLE_SEARCH,
                query = query.ifBlank { null },
                openInAdBlocker = enabledPluginIds.contains(MobilePluginId.AD_BLOCKER.id)
            )
        }

        return null
    }

    private fun parseDeviceControlCommand(text: String, lower: String): MobilePluginCommand? {
        // Skydive global navigation. Requires the user-enabled accessibility service.
        when {
            lower in setOf("go home", "home screen", "show home screen") -> return MobilePluginCommand(deviceAction = DeviceControlAction.SKYDIVE_HOME)
            lower in setOf("go back", "press back", "back") -> return MobilePluginCommand(deviceAction = DeviceControlAction.SKYDIVE_BACK)
            lower.contains("recent apps") || lower == "show recents" -> return MobilePluginCommand(deviceAction = DeviceControlAction.SKYDIVE_RECENTS)
            lower.contains("open notifications") || lower == "show notifications" -> return MobilePluginCommand(deviceAction = DeviceControlAction.SKYDIVE_NOTIFICATIONS)
            lower.contains("quick settings") || lower == "show control center" -> return MobilePluginCommand(deviceAction = DeviceControlAction.SKYDIVE_QUICK_SETTINGS)
            lower == "scroll up" || lower == "page up" -> return MobilePluginCommand(deviceAction = DeviceControlAction.SKYDIVE_SCROLL_UP)
            lower == "scroll down" || lower == "page down" -> return MobilePluginCommand(deviceAction = DeviceControlAction.SKYDIVE_SCROLL_DOWN)
            lower in setOf("tap center", "tap screen center", "click center") -> return MobilePluginCommand(deviceAction = DeviceControlAction.SKYDIVE_TAP_CENTER)
            lower == "swipe up" -> return MobilePluginCommand(deviceAction = DeviceControlAction.SKYDIVE_SWIPE_UP)
            lower == "swipe down" -> return MobilePluginCommand(deviceAction = DeviceControlAction.SKYDIVE_SWIPE_DOWN)
            lower == "swipe left" -> return MobilePluginCommand(deviceAction = DeviceControlAction.SKYDIVE_SWIPE_LEFT)
            lower == "swipe right" -> return MobilePluginCommand(deviceAction = DeviceControlAction.SKYDIVE_SWIPE_RIGHT)
        }
        // Phone Call / Dialer (zero-permission ACTION_DIAL)
        if (lower.startsWith("call ") || lower.startsWith("dial ") ||
            lower.contains("make a phone call") || lower.contains("make phone call") ||
            lower.contains("make a call") || lower.contains("phone call to") ||
            lower == "open dialer" || lower == "open phone"
        ) {
            val target = text
                .replace(
                    Regex(
                        "^(?:please\\s+)?(?:make\\s+(?:a\\s+)?phone\\s+call\\s+(?:to\\s+)?|make\\s+(?:a\\s+)?call\\s+(?:to\\s+)?|phone\\s+call\\s+(?:to\\s+)?|call\\s+|dial\\s+|open\\s+dialer|open\\s+phone)",
                        RegexOption.IGNORE_CASE
                    ),
                    ""
                )
                .trim(' ', ',', '.', '!')
            return MobilePluginCommand(
                deviceAction = DeviceControlAction.DIAL_PHONE,
                query = target.ifBlank { null }
            )
        }

        // WhatsApp direct message with phone number & text
        if ((lower.contains("send whatsapp") || lower.startsWith("whatsapp message")) &&
            (lower.contains(" to ") || Regex("\\d{7,}").containsMatchIn(lower))
        ) {
            val afterTo = extractTargetAfter(text, listOf("whatsapp message to", "send whatsapp to", "whatsapp to"))
            val parts = afterTo.split(Regex("\\b(?:saying|message|text|that)\\b", RegexOption.IGNORE_CASE), limit = 2)
            val target = parts.getOrNull(0)?.trim().orEmpty()
            val body = parts.getOrNull(1)?.trim().orEmpty()
            return MobilePluginCommand(
                deviceAction = DeviceControlAction.SEND_WHATSAPP,
                query = target.ifBlank { null },
                secondaryText = body.ifBlank { null }
            )
        }

        // SMS / Text Message
        if (lower.startsWith("send message") || lower.startsWith("send sms") ||
            lower.startsWith("send a message") || lower.startsWith("send text") ||
            lower.startsWith("text ")
        ) {
            val after = extractTargetAfter(
                text,
                listOf("send a message to", "send message to", "send sms to", "send text to", "text")
            )
            val parts = after.split(Regex("\\b(?:saying|that|message)\\b", RegexOption.IGNORE_CASE), limit = 2)
            val target = parts.getOrNull(0)?.trim().orEmpty()
            val body = parts.getOrNull(1)?.trim().orEmpty()
            return MobilePluginCommand(
                deviceAction = DeviceControlAction.SEND_SMS,
                query = target.ifBlank { null },
                secondaryText = body.ifBlank { null }
            )
        }

        // Email
        if (lower.startsWith("send email") || lower.startsWith("send an email") ||
            lower.startsWith("send mail") || lower.startsWith("compose email") ||
            lower == "open email" || lower == "open mail"
        ) {
            val after = extractTargetAfter(
                text,
                listOf("send an email to", "send email to", "send mail to", "compose email to")
            )
            return MobilePluginCommand(
                deviceAction = DeviceControlAction.SEND_EMAIL,
                query = after.ifBlank { null }
            )
        }

        // Set Alarm ("set alarm for 7:30 am", "wake me up at 6 am")
        if (lower.contains("set alarm") || lower.contains("set an alarm") || lower.contains("wake me up at")) {
            val timeMatch = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?", RegexOption.IGNORE_CASE)
                .find(lower)
            if (timeMatch != null) {
                var hour = timeMatch.groupValues[1].toIntOrNull() ?: 7
                val minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
                val meridiem = timeMatch.groupValues[3].replace(".", "").lowercase(Locale.US)
                if (meridiem == "pm" && hour in 1..11) hour += 12
                if (meridiem == "am" && hour == 12) hour = 0
                return MobilePluginCommand(
                    deviceAction = DeviceControlAction.SET_ALARM,
                    intArg1 = hour.coerceIn(0, 23),
                    intArg2 = minute.coerceIn(0, 59),
                    query = "Hitler AI Alarm"
                )
            }
            return MobilePluginCommand(deviceAction = DeviceControlAction.OPEN_CLOCK)
        }

        // Set Timer ("set timer for 5 minutes", "start a 30 second timer")
        if (lower.contains("timer")) {
            val durMatch = Regex("(\\d+)\\s*(hour|hours|hr|hrs|minute|minutes|min|mins|second|seconds|sec|secs)", RegexOption.IGNORE_CASE)
                .find(lower)
            if (durMatch != null) {
                val amount = durMatch.groupValues[1].toIntOrNull() ?: 1
                val unit = durMatch.groupValues[2].lowercase(Locale.US)
                val totalSeconds = when {
                    unit.startsWith("h") -> amount * 3600
                    unit.startsWith("m") -> amount * 60
                    else -> amount
                }
                return MobilePluginCommand(
                    deviceAction = DeviceControlAction.SET_TIMER,
                    intArg1 = totalSeconds.coerceAtLeast(1),
                    query = "$amount $unit timer"
                )
            }
        }

        // Maps / Navigation
        if (lower.startsWith("navigate to ") || lower.startsWith("directions to ") ||
            lower.startsWith("open maps") || lower.startsWith("show map of ") ||
            lower.contains("directions to ")
        ) {
            val place = extractTargetAfter(
                text,
                listOf("navigate to", "directions to", "show map of", "open maps for", "open maps")
            )
            return MobilePluginCommand(
                deviceAction = DeviceControlAction.NAVIGATE_MAPS,
                query = place.ifBlank { null }
            )
        }

        // Flashlight / Torch
        if (lower.contains("flashlight") || lower.contains("torch")) {
            val turnOff = lower.contains("off") || lower.contains("disable") || lower.contains("stop") || lower.contains("close")
            return MobilePluginCommand(
                deviceAction = if (turnOff) DeviceControlAction.FLASHLIGHT_OFF else DeviceControlAction.FLASHLIGHT_ON
            )
        }

        // Volume Control
        if (lower.contains("volume") || lower == "louder" || lower == "quieter" || lower == "mute" || lower == "unmute") {
            return when {
                lower.contains("unmute") -> MobilePluginCommand(deviceAction = DeviceControlAction.VOLUME_UNMUTE)
                lower.contains("mute") || lower.contains("silent") -> MobilePluginCommand(deviceAction = DeviceControlAction.VOLUME_MUTE)
                lower.contains("down") || lower.contains("decrease") || lower.contains("lower") || lower == "quieter" ->
                    MobilePluginCommand(deviceAction = DeviceControlAction.VOLUME_DOWN)
                else -> MobilePluginCommand(deviceAction = DeviceControlAction.VOLUME_UP)
            }
        }

        // System Settings Shortcuts
        if (lower.contains("wifi") || lower.contains("wi-fi")) {
            if (lower.contains("open") || lower.contains("turn") || lower.contains("settings") || lower.contains("connect")) {
                return MobilePluginCommand(deviceAction = DeviceControlAction.OPEN_WIFI_SETTINGS)
            }
        }
        if (lower.contains("bluetooth")) {
            if (lower.contains("open") || lower.contains("turn") || lower.contains("settings") || lower.contains("pair")) {
                return MobilePluginCommand(deviceAction = DeviceControlAction.OPEN_BLUETOOTH_SETTINGS)
            }
        }
        if (lower.contains("brightness") || lower.contains("display settings")) {
            return MobilePluginCommand(deviceAction = DeviceControlAction.OPEN_DISPLAY_SETTINGS)
        }
        if (lower.contains("sound settings") || lower.contains("audio settings")) {
            return MobilePluginCommand(deviceAction = DeviceControlAction.OPEN_SOUND_SETTINGS)
        }
        if (lower.contains("battery settings") || lower.contains("battery saver")) {
            return MobilePluginCommand(deviceAction = DeviceControlAction.OPEN_BATTERY_SETTINGS)
        }
        if (lower.contains("open device settings") || lower.contains("open phone settings") || lower == "open settings") {
            return MobilePluginCommand(deviceAction = DeviceControlAction.OPEN_DEVICE_SETTINGS)
        }

        // Utility Apps
        if (lower.contains("open calculator") || lower == "calculator") {
            return MobilePluginCommand(deviceAction = DeviceControlAction.OPEN_CALCULATOR)
        }
        if (lower.contains("open calendar") || lower == "calendar") {
            return MobilePluginCommand(deviceAction = DeviceControlAction.OPEN_CALENDAR)
        }
        if (lower.contains("open clock") || lower.contains("show alarms") || lower.contains("open alarm")) {
            return MobilePluginCommand(deviceAction = DeviceControlAction.OPEN_CLOCK)
        }

        return null
    }

    fun executeCommand(context: Context, command: MobilePluginCommand): PluginExecutionResult {
        command.deviceAction?.let { action ->
            return executeDeviceAction(context, action, command)
        }
        val plugin = command.plugin ?: return PluginExecutionResult(
            launched = false,
            statusMessage = "Unknown command.",
            spokenConfirmation = "I couldn't recognize that command, Boss."
        )
        return launchPlugin(
            context = context,
            plugin = plugin,
            query = command.query,
            recordVideo = command.recordVideo
        )
    }

    private fun executeDeviceAction(
        context: Context,
        action: DeviceControlAction,
        cmd: MobilePluginCommand
    ): PluginExecutionResult {
        return when (action) {
            DeviceControlAction.DIAL_PHONE -> launchDialer(context, cmd.query)
            DeviceControlAction.SEND_SMS -> launchSms(context, cmd.query, cmd.secondaryText)
            DeviceControlAction.SEND_WHATSAPP -> launchWhatsAppMessage(context, cmd.query, cmd.secondaryText)
            DeviceControlAction.SEND_EMAIL -> launchEmail(context, cmd.query)
            DeviceControlAction.SET_ALARM -> launchSetAlarm(context, cmd.intArg1, cmd.intArg2, cmd.query)
            DeviceControlAction.SET_TIMER -> launchSetTimer(context, cmd.intArg1, cmd.query)
            DeviceControlAction.NAVIGATE_MAPS -> launchMaps(context, cmd.query)
            DeviceControlAction.FLASHLIGHT_ON -> toggleFlashlight(context, true)
            DeviceControlAction.FLASHLIGHT_OFF -> toggleFlashlight(context, false)
            DeviceControlAction.VOLUME_UP -> adjustVolume(context, AudioManager.ADJUST_RAISE, "Turning volume up, Boss.")
            DeviceControlAction.VOLUME_DOWN -> adjustVolume(context, AudioManager.ADJUST_LOWER, "Lowering volume, Boss.")
            DeviceControlAction.VOLUME_MUTE -> adjustVolume(context, AudioManager.ADJUST_MUTE, "Muting media volume, Boss.")
            DeviceControlAction.VOLUME_UNMUTE -> adjustVolume(context, AudioManager.ADJUST_UNMUTE, "Unmuting media volume, Boss.")
            DeviceControlAction.OPEN_WIFI_SETTINGS -> launchSystemAction(context, Settings.ACTION_WIFI_SETTINGS, "Wi-Fi settings")
            DeviceControlAction.OPEN_BLUETOOTH_SETTINGS -> launchSystemAction(context, Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth settings")
            DeviceControlAction.OPEN_DISPLAY_SETTINGS -> launchSystemAction(context, Settings.ACTION_DISPLAY_SETTINGS, "Display settings")
            DeviceControlAction.OPEN_SOUND_SETTINGS -> launchSystemAction(context, Settings.ACTION_SOUND_SETTINGS, "Sound settings")
            DeviceControlAction.OPEN_BATTERY_SETTINGS -> launchSystemAction(context, Settings.ACTION_BATTERY_SAVER_SETTINGS, "Battery settings", Settings.ACTION_SETTINGS)
            DeviceControlAction.OPEN_DEVICE_SETTINGS -> launchSystemAction(context, Settings.ACTION_SETTINGS, "Device settings")
            DeviceControlAction.OPEN_CALCULATOR -> launchCategoryApp(context, Intent.CATEGORY_APP_CALCULATOR, "Calculator")
            DeviceControlAction.OPEN_CALENDAR -> launchCategoryApp(context, Intent.CATEGORY_APP_CALENDAR, "Calendar")
            DeviceControlAction.OPEN_CLOCK -> launchSystemAction(context, AlarmClock.ACTION_SHOW_ALARMS, "Clock")
            DeviceControlAction.SKYDIVE_HOME -> runSkydiveAction("home", "Going to your home screen.")
            DeviceControlAction.SKYDIVE_BACK -> runSkydiveAction("back", "Going back.")
            DeviceControlAction.SKYDIVE_RECENTS -> runSkydiveAction("recents", "Showing recent apps.")
            DeviceControlAction.SKYDIVE_NOTIFICATIONS -> runSkydiveAction("notifications", "Opening notifications.")
            DeviceControlAction.SKYDIVE_QUICK_SETTINGS -> runSkydiveAction("quick_settings", "Opening quick settings.")
            DeviceControlAction.SKYDIVE_SCROLL_UP -> runSkydiveAction("scroll_up", "Scrolling up.")
            DeviceControlAction.SKYDIVE_SCROLL_DOWN -> runSkydiveAction("scroll_down", "Scrolling down.")
            DeviceControlAction.SKYDIVE_TAP_CENTER -> runSkydiveAction("tap_center", "Tapping the center of the screen.")
            DeviceControlAction.SKYDIVE_SWIPE_UP -> runSkydiveAction("swipe_up", "Swiping up.")
            DeviceControlAction.SKYDIVE_SWIPE_DOWN -> runSkydiveAction("swipe_down", "Swiping down.")
            DeviceControlAction.SKYDIVE_SWIPE_LEFT -> runSkydiveAction("swipe_left", "Swiping left.")
            DeviceControlAction.SKYDIVE_SWIPE_RIGHT -> runSkydiveAction("swipe_right", "Swiping right.")
        }
    }

    private fun runSkydiveAction(action: String, confirmation: String): PluginExecutionResult {
        val ok = SkydiveAccessibilityService.execute(action)
        return if (ok) PluginExecutionResult(true, confirmation, confirmation)
        else PluginExecutionResult(false, "Enable HITLER AI Skydive in Android Settings → Accessibility first.", "Please enable Skydive device control in Android Accessibility settings first, Boss.")
    }

    private fun launchDialer(context: Context, target: String?): PluginExecutionResult {
        val raw = target?.trim().orEmpty()
        val digits = raw.filter { it.isDigit() || it == '+' }
        val uri = if (digits.length >= 3) Uri.parse("tel:$digits") else Uri.parse("tel:")
        val intent = Intent(Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (digits.length >= 3) {
                PluginExecutionResult(
                    launched = true,
                    statusMessage = "Dialer ready for $digits.",
                    spokenConfirmation = "Opening the phone dialer for $digits, Boss."
                )
            } else if (raw.isNotEmpty()) {
                PluginExecutionResult(
                    launched = true,
                    statusMessage = "Opened dialer to call $raw.",
                    spokenConfirmation = "Opening your phone dialer to call $raw, Boss."
                )
            } else {
                PluginExecutionResult(
                    launched = true,
                    statusMessage = "Opened Phone Dialer.",
                    spokenConfirmation = "Opening the phone dialer, Boss."
                )
            }
        } catch (_: Exception) {
            PluginExecutionResult(
                launched = false,
                statusMessage = "Phone dialer is not available on this device.",
                spokenConfirmation = "I couldn't open the phone dialer on this device, Boss."
            )
        }
    }

    private fun launchSms(context: Context, recipient: String?, body: String?): PluginExecutionResult {
        val digits = recipient?.filter { it.isDigit() || it == '+' }.orEmpty()
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
            if (!body.isNullOrBlank()) {
                putExtra("sms_body", body)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            PluginExecutionResult(
                launched = true,
                statusMessage = "Opened Messages.",
                spokenConfirmation = "Opening your messaging app, Boss."
            )
        } catch (_: Exception) {
            PluginExecutionResult(
                launched = false,
                statusMessage = "No messaging app found.",
                spokenConfirmation = "I couldn't find a messaging app on this device, Boss."
            )
        }
    }

    private fun launchWhatsAppMessage(context: Context, recipient: String?, body: String?): PluginExecutionResult {
        val digits = recipient?.filter { it.isDigit() }.orEmpty()
        val encodedBody = URLEncoder.encode(body.orEmpty(), "UTF-8")
        val url = if (digits.length >= 7) {
            "https://wa.me/$digits?text=$encodedBody"
        } else {
            "https://wa.me/?text=$encodedBody"
        }
        return openWebUrl(context, url, "WhatsApp")
    }

    private fun launchEmail(context: Context, recipient: String?): PluginExecutionResult {
        val email = recipient?.trim().orEmpty()
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            PluginExecutionResult(
                launched = true,
                statusMessage = "Opened Email composer.",
                spokenConfirmation = "Opening your email app, Boss."
            )
        } catch (_: Exception) {
            PluginExecutionResult(
                launched = false,
                statusMessage = "No email app found.",
                spokenConfirmation = "I couldn't find an email app on this device, Boss."
            )
        }
    }

    private fun launchSetAlarm(context: Context, hour: Int, minute: Int, label: String?): PluginExecutionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label ?: "Hitler AI Alarm")
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val formattedTime = String.format(Locale.US, "%02d:%02d", hour, minute)
        return try {
            context.startActivity(intent)
            PluginExecutionResult(
                launched = true,
                statusMessage = "Alarm set for $formattedTime.",
                spokenConfirmation = "Setting an alarm for $formattedTime, Boss."
            )
        } catch (_: Exception) {
            PluginExecutionResult(
                launched = false,
                statusMessage = "No Clock app available to set alarm.",
                spokenConfirmation = "I couldn't open the clock app to set that alarm, Boss."
            )
        }
    }

    private fun launchSetTimer(context: Context, seconds: Int, label: String?): PluginExecutionResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label ?: "Hitler AI Timer")
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            PluginExecutionResult(
                launched = true,
                statusMessage = "Timer started (${label ?: "$seconds s"}).",
                spokenConfirmation = "Starting your timer now, Boss."
            )
        } catch (_: Exception) {
            PluginExecutionResult(
                launched = false,
                statusMessage = "No Clock app available to start timer.",
                spokenConfirmation = "I couldn't open the clock app to start that timer, Boss."
            )
        }
    }

    private fun launchMaps(context: Context, place: String?): PluginExecutionResult {
        val q = place?.trim().orEmpty()
        val uri = if (q.isNotEmpty()) {
            Uri.parse("geo:0,0?q=${URLEncoder.encode(q, "UTF-8")}")
        } else {
            Uri.parse("geo:0,0")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            val destLabel = if (q.isNotEmpty()) q else "Maps"
            PluginExecutionResult(
                launched = true,
                statusMessage = "Opened navigation for $destLabel.",
                spokenConfirmation = "Opening navigation to $destLabel, Boss."
            )
        } catch (_: Exception) {
            val webUrl = if (q.isNotEmpty()) {
                "https://maps.google.com/?q=${URLEncoder.encode(q, "UTF-8")}"
            } else {
                "https://maps.google.com"
            }
            openWebUrl(context, webUrl, "Maps")
        }
    }

    private fun toggleFlashlight(context: Context, enable: Boolean): PluginExecutionResult {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            val cameraId = cameraManager?.cameraIdList?.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraManager != null && cameraId != null) {
                cameraManager.setTorchMode(cameraId, enable)
                val stateWord = if (enable) "on" else "off"
                PluginExecutionResult(
                    launched = true,
                    statusMessage = "Flashlight turned $stateWord.",
                    spokenConfirmation = "Flashlight turned $stateWord, Boss."
                )
            } else {
                PluginExecutionResult(
                    launched = false,
                    statusMessage = "No flashlight hardware found on this device.",
                    spokenConfirmation = "This device doesn't have a flashlight available, Boss."
                )
            }
        } catch (_: Exception) {
            PluginExecutionResult(
                launched = false,
                statusMessage = "Could not toggle flashlight right now.",
                spokenConfirmation = "I couldn't switch the flashlight right now, Boss."
            )
        }
    }

    private fun adjustVolume(context: Context, direction: Int, spoken: String): PluginExecutionResult {
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            audioManager?.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI
            )
            PluginExecutionResult(
                launched = true,
                statusMessage = spoken.removeSuffix(", Boss.") + ".",
                spokenConfirmation = spoken
            )
        } catch (_: Exception) {
            PluginExecutionResult(
                launched = false,
                statusMessage = "Could not adjust volume.",
                spokenConfirmation = "I couldn't change the volume right now, Boss."
            )
        }
    }

    private fun launchSystemAction(
        context: Context,
        action: String,
        label: String,
        fallbackAction: String? = null
    ): PluginExecutionResult {
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return try {
            context.startActivity(intent)
            PluginExecutionResult(
                launched = true,
                statusMessage = "Opened $label.",
                spokenConfirmation = "Opening $label for you, Boss."
            )
        } catch (_: Exception) {
            if (fallbackAction != null) {
                launchSystemAction(context, fallbackAction, label, null)
            } else {
                PluginExecutionResult(
                    launched = false,
                    statusMessage = "Could not open $label.",
                    spokenConfirmation = "I couldn't open $label on this device, Boss."
                )
            }
        }
    }

    private fun launchCategoryApp(context: Context, category: String, label: String): PluginExecutionResult {
        val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            PluginExecutionResult(
                launched = true,
                statusMessage = "Opened $label.",
                spokenConfirmation = "Opening $label, Boss."
            )
        } catch (_: Exception) {
            PluginExecutionResult(
                launched = false,
                statusMessage = "$label app not found.",
                spokenConfirmation = "I couldn't find the $label app on this phone, Boss."
            )
        }
    }

    fun launchPlugin(
        context: Context,
        plugin: MobilePluginId,
        query: String? = null,
        recordVideo: Boolean = false
    ): PluginExecutionResult {
        return when (plugin) {
            MobilePluginId.CAMERA -> launchCamera(context, recordVideo)
            MobilePluginId.CHROME -> launchChrome(context, query)
            MobilePluginId.GOOGLE_SEARCH -> launchWebSearch(context, query)
            MobilePluginId.GITHUB -> launchGitHub(context, query)
            MobilePluginId.VERCEL -> openWebUrl(context, "https://vercel.com/dashboard", "Vercel")
            MobilePluginId.GMAIL -> launchAppOrWeb(context, plugin)
            MobilePluginId.DOCS -> launchWorkspaceDocApp(context, query)
            MobilePluginId.CANVA -> launchAppOrWeb(context, plugin, query?.let {
                "https://www.canva.com/search?q=${URLEncoder.encode(it, "UTF-8")}"
            })
            MobilePluginId.FIGMA -> launchAppOrWeb(context, plugin)
            MobilePluginId.SPOTIFY -> launchSpotify(context, query)
            MobilePluginId.YOUTUBE_MUSIC -> launchYouTubeMusic(context, query)
            MobilePluginId.YOUTUBE -> launchYouTube(context, query)
            MobilePluginId.CAPCUT -> launchAppOrWeb(context, plugin)
            MobilePluginId.AD_BLOCKER -> PluginExecutionResult(
                launched = true,
                statusMessage = "Opened Ad Blocker Shield Browser.",
                spokenConfirmation = "Opening your ad-free browser, Boss."
            )
        }
    }

    private fun launchWorkspaceDocApp(context: Context, subTarget: String?): PluginExecutionResult {
        val (pkg, url, label) = when (subTarget?.lowercase(Locale.US)) {
            "sheets" -> Triple("com.google.android.apps.docs.editors.sheets", "https://sheets.google.com", "Sheets")
            "drive" -> Triple("com.google.android.apps.docs", "https://drive.google.com", "Drive")
            else -> Triple("com.google.android.apps.docs.editors.docs", "https://docs.google.com", "Docs")
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
        if (launchIntent != null) {
            return try {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                PluginExecutionResult(
                    launched = true,
                    statusMessage = "Opened $label.",
                    spokenConfirmation = "Opening $label for you, Boss."
                )
            } catch (_: Exception) {
                openWebUrl(context, url, label)
            }
        }
        return openWebUrl(context, url, label)
    }

    fun launchCamera(context: Context, recordVideo: Boolean): PluginExecutionResult {
        val action = if (recordVideo) MediaStore.ACTION_VIDEO_CAPTURE else MediaStore.ACTION_IMAGE_CAPTURE
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            val modeLabel = if (recordVideo) "video camera" else "camera"
            PluginExecutionResult(
                launched = true,
                statusMessage = "Opened $modeLabel.",
                spokenConfirmation = "Opening $modeLabel for you, Boss."
            )
        } catch (_: ActivityNotFoundException) {
            PluginExecutionResult(
                launched = false,
                statusMessage = "No camera app was found on this device.",
                spokenConfirmation = "I couldn't find a camera app on this device, Boss."
            )
        }
    }

    fun shareVideoToCapCut(context: Context, videoUri: Uri): PluginExecutionResult {
        val capCutPackage = MobilePluginId.CAPCUT.packageName
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/*"
            putExtra(Intent.EXTRA_STREAM, videoUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!capCutPackage.isNullOrBlank()) {
                setPackage(capCutPackage)
            }
        }
        return try {
            context.startActivity(sendIntent)
            PluginExecutionResult(
                launched = true,
                statusMessage = "Sent video clip to CapCut.",
                spokenConfirmation = "Opening your video in CapCut, Boss."
            )
        } catch (_: ActivityNotFoundException) {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "video/*"
                    putExtra(Intent.EXTRA_STREAM, videoUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
                "Open video in editor"
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(chooser)
                PluginExecutionResult(
                    launched = true,
                    statusMessage = "CapCut not installed — choose a video editor.",
                    spokenConfirmation = "CapCut isn't installed yet, so I opened your video editors, Boss."
                )
            } catch (_: Exception) {
                PluginExecutionResult(
                    launched = false,
                    statusMessage = "Could not share video to an editor.",
                    spokenConfirmation = "I couldn't open a video editor on this device, Boss."
                )
            }
        }
    }

    private fun launchGitHub(context: Context, query: String?): PluginExecutionResult {
        if (!query.isNullOrBlank()) {
            val encoded = URLEncoder.encode(query, "UTF-8")
            return openWebUrl(context, "https://github.com/search?q=$encoded", "GitHub search for $query")
        }
        return launchAppOrWeb(context, MobilePluginId.GITHUB)
    }

    private fun launchSpotify(context: Context, query: String?): PluginExecutionResult {
        val q = query?.trim().orEmpty()
        if (q.isNotEmpty()) {
            // Try direct media play-from-search intent first (auto-plays on Spotify!)
            val playIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                setPackage(MobilePluginId.SPOTIFY.packageName)
                putExtra(SearchManager.QUERY, q)
                putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(playIntent)
                return PluginExecutionResult(
                    launched = true,
                    statusMessage = "Playing \"$q\" on Spotify.",
                    spokenConfirmation = "Playing $q on Spotify, Boss."
                )
            } catch (_: Exception) {
                // Fall back to Spotify search URI
            }

            val encoded = URLEncoder.encode(q, "UTF-8")
            val appUri = Uri.parse("spotify:search:$encoded")
            val appIntent = Intent(Intent.ACTION_VIEW, appUri).apply {
                setPackage(MobilePluginId.SPOTIFY.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(appIntent)
                PluginExecutionResult(
                    launched = true,
                    statusMessage = "Searching Spotify for \"$q\".",
                    spokenConfirmation = "Playing $q on Spotify, Boss."
                )
            } catch (_: ActivityNotFoundException) {
                openWebUrl(context, "https://open.spotify.com/search/$encoded", "Spotify")
            }
        }
        return launchAppOrWeb(context, MobilePluginId.SPOTIFY)
    }

    private fun launchYouTubeMusic(context: Context, query: String?): PluginExecutionResult {
        val q = query?.trim().orEmpty()
        if (q.isNotEmpty()) {
            val playIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                setPackage(MobilePluginId.YOUTUBE_MUSIC.packageName)
                putExtra(SearchManager.QUERY, q)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(playIntent)
                return PluginExecutionResult(
                    launched = true,
                    statusMessage = "Playing \"$q\" on YouTube Music.",
                    spokenConfirmation = "Playing $q on YouTube Music, Boss."
                )
            } catch (_: Exception) {
                // Fall back to search URL
            }

            val encoded = URLEncoder.encode(q, "UTF-8")
            val url = "https://music.youtube.com/search?q=$encoded"
            val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setPackage(MobilePluginId.YOUTUBE_MUSIC.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(appIntent)
                PluginExecutionResult(
                    launched = true,
                    statusMessage = "Searching YouTube Music for \"$q\".",
                    spokenConfirmation = "Playing $q on YouTube Music, Boss."
                )
            } catch (_: ActivityNotFoundException) {
                openWebUrl(context, url, "YouTube Music")
            }
        }
        return launchAppOrWeb(context, MobilePluginId.YOUTUBE_MUSIC)
    }

    private fun launchYouTube(context: Context, query: String?): PluginExecutionResult {
        val q = query?.trim().orEmpty()
        if (q.isNotEmpty()) {
            // Try YouTube's direct search/play action inside the installed app
            val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
                setPackage(MobilePluginId.YOUTUBE.packageName)
                putExtra(SearchManager.QUERY, q)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(searchIntent)
                return PluginExecutionResult(
                    launched = true,
                    statusMessage = "Playing \"$q\" on YouTube.",
                    spokenConfirmation = "Opening YouTube and playing $q, Boss."
                )
            } catch (_: Exception) {
                // Fall back to results URL
            }

            val encoded = URLEncoder.encode(q, "UTF-8")
            val url = "https://www.youtube.com/results?search_query=$encoded"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setPackage(MobilePluginId.YOUTUBE.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(intent)
                PluginExecutionResult(
                    launched = true,
                    statusMessage = "Opening YouTube for \"$q\".",
                    spokenConfirmation = "Opening YouTube and playing $q, Boss."
                )
            } catch (_: ActivityNotFoundException) {
                openWebUrl(context, url, "YouTube")
            }
        }
        return launchAppOrWeb(context, MobilePluginId.YOUTUBE)
    }

    private fun launchChrome(context: Context, target: String?): PluginExecutionResult {
        val url = when {
            target.isNullOrBlank() -> null
            target.startsWith("http://", ignoreCase = true) || target.startsWith("https://", ignoreCase = true) -> target
            target.contains(".") && !target.contains(" ") -> "https://$target"
            else -> "https://duckduckgo.com/?q=${URLEncoder.encode(target, "UTF-8")}"
        }

        if (url != null) {
            val chromeIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setPackage(MobilePluginId.CHROME.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(chromeIntent)
                PluginExecutionResult(
                    launched = true,
                    statusMessage = "Opened in Chrome.",
                    spokenConfirmation = "Opening Chrome for you, Boss."
                )
            } catch (_: ActivityNotFoundException) {
                openWebUrl(context, url, "Chrome")
            }
        }
        return launchAppOrWeb(context, MobilePluginId.CHROME)
    }

    private fun launchWebSearch(context: Context, query: String?): PluginExecutionResult {
        val q = query?.trim().orEmpty()
        if (q.isNotEmpty()) {
            val url = "https://duckduckgo.com/?q=${URLEncoder.encode(q, "UTF-8")}"
            return openWebUrl(context, url, "Web search")
        }
        return launchAppOrWeb(context, MobilePluginId.GOOGLE_SEARCH)
    }

    private fun launchAppOrWeb(
        context: Context,
        plugin: MobilePluginId,
        overrideWebUrl: String? = null
    ): PluginExecutionResult {
        if (overrideWebUrl != null) {
            return openWebUrl(context, overrideWebUrl, plugin.title)
        }
        val pkg = plugin.packageName
        if (!pkg.isNullOrBlank()) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(launchIntent)
                    return PluginExecutionResult(
                        launched = true,
                        statusMessage = "Opened ${plugin.title}.",
                        spokenConfirmation = "Opening ${plugin.title} for you, Boss."
                    )
                } catch (_: Exception) {
                    // Fall through to web URL
                }
            }
        }
        val fallback = plugin.fallbackUrl
        return if (!fallback.isNullOrBlank()) {
            openWebUrl(context, fallback, plugin.title)
        } else {
            PluginExecutionResult(
                launched = false,
                statusMessage = "${plugin.title} is not installed on this device.",
                spokenConfirmation = "${plugin.title} isn't installed on this phone, Boss."
            )
        }
    }

    private fun openWebUrl(context: Context, url: String, label: String): PluginExecutionResult {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            PluginExecutionResult(
                launched = true,
                statusMessage = "Opened $label.",
                spokenConfirmation = "Opening $label for you, Boss."
            )
        } catch (_: Exception) {
            PluginExecutionResult(
                launched = false,
                statusMessage = "Could not open $label.",
                spokenConfirmation = "I couldn't open $label right now, Boss."
            )
        }
    }

    private fun extractTargetAfter(text: String, prefixes: List<String>): String {
        val lower = text.lowercase(Locale.US)
        for (prefix in prefixes) {
            val idx = lower.indexOf(prefix)
            if (idx >= 0) {
                return text.substring(idx + prefix.length).trim(' ', ':', ',', '"')
            }
        }
        return ""
    }

    fun isAppInstalled(context: Context, plugin: MobilePluginId): Boolean {
        if (plugin == MobilePluginId.CAMERA || plugin == MobilePluginId.AD_BLOCKER) return true
        val pkg = plugin.packageName ?: return false
        return try {
            context.packageManager.getLaunchIntentForPackage(pkg) != null
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Extracts clean media queries even from compound spoken commands such as
     * "open youtube and play some sad song for me" -> "sad song".
     */
    private fun extractMediaQuery(text: String, appMarkers: List<String>): String {
        var cleaned = text.trim()
        appMarkers.forEach { marker ->
            cleaned = cleaned.replace(Regex("\\b${Regex.escape(marker)}\\b", RegexOption.IGNORE_CASE), " ")
        }
        // Strip leading compound command verbs repeatedly ("open and play some ...", "please launch & search for ...")
        var previous: String
        do {
            previous = cleaned
            cleaned = cleaned
                .replace(
                    Regex(
                        "^\\s*(?:please|can you|could you|open|launch|go to|start|and|then|play|search(?:\\s+for)?|watch|listen(?:\\s+to)?|find|put on|some|me|a)\\b\\s*",
                        RegexOption.IGNORE_CASE
                    ),
                    ""
                )
                .trimStart(' ', ',', '.', ':', '&', '-')
        } while (cleaned != previous)

        cleaned = cleaned
            .replace(Regex("\\b(?:for me|please|right now|on it)\\b\\s*$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim(' ', ',', '.', ':', '"')

        return cleaned
    }
}
