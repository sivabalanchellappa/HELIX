package com.tcprivatelimited.hitlerai.firebase

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import com.tcprivatelimited.hitlerai.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val UPDATE_TAG = "AppVersionCheck"

data class AppUpdateInfo(
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val latestVersionCode: Int = BuildConfig.VERSION_CODE,
    val latestVersionName: String = BuildConfig.VERSION_NAME,
    val minSupportedVersionCode: Int = BuildConfig.VERSION_CODE,
    val isUpdateAvailable: Boolean = false,
    val isMandatory: Boolean = false,
    val title: String = "Update available",
    val releaseNotes: String = "A newer version of HELIX is ready with performance and AI improvements.",
    val channelLabel: String = "Google Play Store",
    val storeUrl: String = defaultPlayStoreUrl(),
    val otherChannelsUrl: String = "",
    val lastCheckedMillis: Long = 0L
)

private fun defaultPlayStoreUrl(): String =
    "https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}"

/**
 * Checks Firebase Remote Config off the main thread to determine whether a newer version of
 * HELIX is live on Google Play or other configured distribution channels.
 */
class AppVersionCheckManager {

    private val remoteConfig by lazy { Firebase.remoteConfig }

    suspend fun checkForUpdate(forceRefresh: Boolean = false): Result<AppUpdateInfo> =
        withContext(Dispatchers.IO) {
            try {
                val fetchIntervalSeconds = when {
                    forceRefresh -> 0L
                    BuildConfig.DEBUG -> 60L
                    else -> 3600L
                }
                val configSettings = remoteConfigSettings {
                    minimumFetchIntervalInSeconds = fetchIntervalSeconds
                    fetchTimeoutInSeconds = 15L
                }
                remoteConfig.setConfigSettingsAsync(configSettings).await()

                val defaults: Map<String, Any> = mapOf(
                    KEY_LATEST_VERSION_CODE to BuildConfig.VERSION_CODE.toLong(),
                    KEY_LATEST_VERSION_NAME to BuildConfig.VERSION_NAME,
                    KEY_MIN_SUPPORTED_VERSION_CODE to BuildConfig.VERSION_CODE.toLong(),
                    KEY_FORCE_UPDATE to false,
                    KEY_UPDATE_TITLE to "New HELIX update available",
                    KEY_UPDATE_RELEASE_NOTES to "Upgrade for faster AI streaming, voice refinements, and workspace improvements.",
                    KEY_PLAY_STORE_URL to defaultPlayStoreUrl(),
                    KEY_CHANNEL_LABEL to "Google Play Store",
                    KEY_OTHER_CHANNELS_URL to ""
                )
                remoteConfig.setDefaultsAsync(defaults).await()

                try {
                    remoteConfig.fetchAndActivate().await()
                } catch (fetchErr: Exception) {
                    if (fetchErr is CancellationException) throw fetchErr
                    // Keep cached/default values gracefully when offline
                    Log.w(UPDATE_TAG, "Remote Config fetch skipped/offline; using cached values: ${fetchErr.localizedMessage}")
                }

                val currentCode = BuildConfig.VERSION_CODE
                val currentName = BuildConfig.VERSION_NAME
                val latestCode = remoteConfig.getLong(KEY_LATEST_VERSION_CODE).toInt()
                    .coerceAtLeast(currentCode)
                val latestName = remoteConfig.getString(KEY_LATEST_VERSION_NAME)
                    .trim()
                    .ifBlank { currentName }
                val minSupportedCode = remoteConfig.getLong(KEY_MIN_SUPPORTED_VERSION_CODE).toInt()
                val forceFlag = remoteConfig.getBoolean(KEY_FORCE_UPDATE)

                val updateAvailable = latestCode > currentCode ||
                    compareSemVer(latestName, currentName) > 0
                val mandatory = updateAvailable && (forceFlag || currentCode < minSupportedCode)

                val rawStoreUrl = remoteConfig.getString(KEY_PLAY_STORE_URL).trim()
                val safeStoreUrl = rawStoreUrl.takeIf { isSafeExternalUrl(it) } ?: defaultPlayStoreUrl()
                val rawOtherUrl = remoteConfig.getString(KEY_OTHER_CHANNELS_URL).trim()
                val safeOtherUrl = rawOtherUrl.takeIf { isSafeExternalUrl(it) }.orEmpty()

                val info = AppUpdateInfo(
                    currentVersionCode = currentCode,
                    currentVersionName = currentName,
                    latestVersionCode = latestCode,
                    latestVersionName = latestName,
                    minSupportedVersionCode = minSupportedCode,
                    isUpdateAvailable = updateAvailable,
                    isMandatory = mandatory,
                    title = remoteConfig.getString(KEY_UPDATE_TITLE)
                        .trim()
                        .ifBlank { "New HELIX update available" },
                    releaseNotes = remoteConfig.getString(KEY_UPDATE_RELEASE_NOTES)
                        .trim()
                        .ifBlank { "Upgrade for the latest AI speed, voice, and workspace updates." },
                    channelLabel = remoteConfig.getString(KEY_CHANNEL_LABEL)
                        .trim()
                        .ifBlank { "Google Play Store" },
                    storeUrl = safeStoreUrl,
                    otherChannelsUrl = safeOtherUrl,
                    lastCheckedMillis = System.currentTimeMillis()
                )
                Result.success(info)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(UPDATE_TAG, "Version check failed", e)
                Result.failure(e)
            }
        }

    companion object {
        const val KEY_LATEST_VERSION_CODE = "latest_version_code"
        const val KEY_LATEST_VERSION_NAME = "latest_version_name"
        const val KEY_MIN_SUPPORTED_VERSION_CODE = "min_supported_version_code"
        const val KEY_FORCE_UPDATE = "force_update"
        const val KEY_UPDATE_TITLE = "update_title"
        const val KEY_UPDATE_RELEASE_NOTES = "update_release_notes"
        const val KEY_PLAY_STORE_URL = "play_store_url"
        const val KEY_CHANNEL_LABEL = "distribution_channel_label"
        const val KEY_OTHER_CHANNELS_URL = "other_channels_url"

        internal fun compareSemVer(a: String, b: String): Int {
            val partsA = a.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
            val partsB = b.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(partsA.size, partsB.size)
            for (i in 0 until maxLen) {
                val va = partsA.getOrElse(i) { 0 }
                val vb = partsB.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }

        private fun isSafeExternalUrl(url: String): Boolean {
            if (url.isBlank()) return false
            val parsed = try {
                Uri.parse(url)
            } catch (_: Exception) {
                return false
            }
            val scheme = parsed.scheme?.lowercase()
            return scheme == "https" || scheme == "market"
        }

        fun openDistributionUrl(context: Context, url: String): Boolean {
            if (!isSafeExternalUrl(url)) return false
            return try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            } catch (e: Exception) {
                Log.w(UPDATE_TAG, "Unable to open update URL: $url", e)
                false
            }
        }
    }
}
