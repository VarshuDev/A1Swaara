package com.varshudev.a1swaara.updater

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.varshudev.a1swaara.BuildConfig
import com.varshudev.a1swaara.cloud.SwaaraCloudConfig
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.service.ServiceNotifications
import com.varshudev.a1swaara.utils.toast
import app.a1swaara.providers.github.GitHub
import app.a1swaara.providers.github.models.Release
import app.a1swaara.providers.github.requests.releases
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private val SwaaraDeepSurface = Color(0xFF111119)
private val SwaaraElevatedSurface = Color(0xFF191924)
private val SwaaraMagenta = Color(0xFFFF2DAA)
private val SwaaraViolet = Color(0xFF8B35FF)
private val SwaaraCyan = Color(0xFF20CFFF)
private val SwaaraPrimaryText = Color(0xFFF1F1F5)
private val SwaaraSecondaryText = Color(0xFF8E8EA0)

data class SwaaraDeltaPatchInfo(
    val fromVersionCode: Int,
    val fromVersion: String = "",
    val patchUrl: String,
    val patchSha256: String = "",
    val patchSizeBytes: Long = 0L,
    val patchSizeLabel: String = ""
)

data class SwaaraUpdateInfo(
    val version: String,
    val versionCode: Int = 1,
    val title: String = "A1 Swaara Update",
    val changelog: String = "",
    val downloadUrl: String = "",
    val githubReleaseUrl: String = "",
    val forceUpdate: Boolean = false,
    val sha256: String = "",
    val sizeBytes: Long = 0L,
    val sizeLabel: String = "",
    val patches: List<SwaaraDeltaPatchInfo> = emptyList()
)

sealed class UpdateDownloadState {
    object Idle : UpdateDownloadState()
    data class Downloading(val percent: Int, val bytesDownloaded: Long, val totalBytes: Long, val isDelta: Boolean = false) : UpdateDownloadState()
    data class Patching(val percent: Int) : UpdateDownloadState()
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState()
    data class Error(val message: String) : UpdateDownloadState()
}

object SwaaraUpdateManager {
    const val REPO_OWNER = "VarshuDev"
    const val REPO_NAME = "A1Swaara_apk"
    const val DEV_USERNAME = "varshudev"
    const val DEV_GITHUB_URL = "https://github.com/varshudev"
    const val REPO_URL = "https://github.com/VarshuDev/A1Swaara_apk"
    const val RELEASES_URL = "https://github.com/VarshuDev/A1Swaara_apk/releases/latest"
    const val VERSION_JSON_URL = "https://raw.githubusercontent.com/VarshuDev/A1Swaara_apk/main/version.json"
    const val BETA_VERSION_JSON_URL = "https://raw.githubusercontent.com/VarshuDev/A1Swaara_apk/beta/version.json"
    const val SUPABASE_VERSION_URL = "https://raw.githubusercontent.com/VarshuDev/A1Swaara_apk/main/version.json"
    const val DEFAULT_DOWNLOAD_URL = "https://github.com/VarshuDev/A1Swaara_apk/raw/main/A1_Swaara_v1.0.2.apk"

    private const val TAG = "SwaaraUpdateManager"

    private val _latestRelease = MutableStateFlow<Release?>(null)
    val latestRelease = _latestRelease.asStateFlow()

    private val _updateInfo = MutableStateFlow<SwaaraUpdateInfo?>(null)
    val updateInfo = _updateInfo.asStateFlow()

    private val _isUpdateAvailable = MutableStateFlow(false)
    val isUpdateAvailable = _isUpdateAvailable.asStateFlow()

    private val _downloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val downloadState = _downloadState.asStateFlow()

    private val _isMandatoryLockActive = MutableStateFlow(false)
    val isMandatoryLockActive = _isMandatoryLockActive.asStateFlow()

    private val autoDownloadInFlight = AtomicBoolean(false)

    private fun resolveManifestUrl(rawServerUrl: String): String {
        val trimmed = rawServerUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return if (withScheme.endsWith(".json", ignoreCase = true)) {
            withScheme
        } else {
            "$withScheme/version.json"
        }
    }

    private fun resolveRelativeAssetUrl(manifestBaseUrl: String, assetUrl: String): String {
        val clean = assetUrl.trim()
        if (clean.isBlank() || clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
            return clean
        }
        val baseDir = manifestBaseUrl.substringBefore("?").substringBeforeLast("/")
        return "$baseDir/${clean.removePrefix("/")}"
    }

    private fun parsePatchesJson(jsonArray: JSONArray?, manifestUrl: String = ""): List<SwaaraDeltaPatchInfo> {
        if (jsonArray == null) return emptyList()
        val list = mutableListOf<SwaaraDeltaPatchInfo>()
        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.optJSONObject(i) ?: continue
            val fromCode = obj.optInt("fromVersionCode", 0)
            val rawPatchUrl = obj.optString("patchUrl", "")
            val patchUrl = if (manifestUrl.isNotBlank()) resolveRelativeAssetUrl(manifestUrl, rawPatchUrl) else rawPatchUrl
            if (fromCode > 0 && patchUrl.isNotBlank()) {
                list += SwaaraDeltaPatchInfo(
                    fromVersionCode = fromCode,
                    fromVersion = obj.optString("fromVersion", ""),
                    patchUrl = patchUrl,
                    patchSha256 = obj.optString("patchSha256", ""),
                    patchSizeBytes = obj.optLong("patchSizeBytes", 0L),
                    patchSizeLabel = obj.optString("patchSizeLabel", "")
                )
            }
        }
        return list
    }

    private fun fetchManifestUpdateInfo(
        manifestUrl: String,
        currentVersion: String,
        currentVersionCode: Int,
        timeoutMs: Int = 5000,
        userAgent: String = "A1Swaara-Android"
    ): SwaaraUpdateInfo? {
        val sep = if ('?' in manifestUrl) "&" else "?"
        val url = URL("${manifestUrl}${sep}t=${System.currentTimeMillis()}")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            requestMethod = "GET"
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
            setRequestProperty("Pragma", "no-cache")
        }
        if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
        val jsonText = connection.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(jsonText)
        val rawVersion = json.optString("version", "").trim().removePrefix("v")
        if (rawVersion.isBlank()) return null

        val remoteVersionCode = json.optInt("versionCode", 1)
        val isSameVersion = rawVersion.equals(currentVersion, ignoreCase = true)
        val isNewer = if (isSameVersion && (remoteVersionCode <= 0 || remoteVersionCode == currentVersionCode)) {
            false
        } else if (remoteVersionCode > 0 && currentVersionCode > 0) {
            remoteVersionCode > currentVersionCode
        } else {
            isRemoteVersionNewer(currentVersion, rawVersion)
        }
        if (!isNewer) return null

        val rawDl = json.optString("downloadUrl", DEFAULT_DOWNLOAD_URL)
        return SwaaraUpdateInfo(
            version = rawVersion,
            versionCode = if (remoteVersionCode > 0) remoteVersionCode else currentVersionCode + 1,
            title = json.optString("title", "A1 Swaara v$rawVersion"),
            changelog = json.optString("changelog", ""),
            downloadUrl = resolveRelativeAssetUrl(manifestUrl, rawDl),
            githubReleaseUrl = json.optString("githubReleaseUrl", RELEASES_URL),
            forceUpdate = json.optBoolean("forceUpdate", false),
            sha256 = json.optString("sha256", ""),
            sizeBytes = json.optLong("sizeBytes", 0L),
            sizeLabel = json.optString("sizeLabel", ""),
            patches = parsePatchesJson(json.optJSONArray("patches"), manifestUrl)
        )
    }

    /**
     * Primary OTA check function.
     * Implements a 4-Tier Decentralized OTA checking architecture:
     * Tier 1: Sovereign Firebase Firestore (app_config/update) - unthrottled, independent of GitHub.
     * Tier 2: Supabase Storage public JSON manifest.
     * Tier 3: GitHub Raw version.json fallback.
     * Tier 4: GitHub Releases API fallback.
     *
     * Sends high-priority system status-bar notification, and updates reactive state flows.
     */
    suspend fun checkForUpdates(
        context: Context,
        forceCheck: Boolean = false,
        showToastIfUpToDate: Boolean = false,
        suppressNotification: Boolean = false
    ): SwaaraUpdateInfo? = withContext(Dispatchers.IO) {
        val currentVersion = BuildConfig.VERSION_NAME.trim().removePrefix("v").substringBeforeLast("-")
        val currentVersionCode = BuildConfig.VERSION_CODE
        var detectedUpdate: SwaaraUpdateInfo? = null
        val isBetaChannel = com.varshudev.a1swaara.preferences.DataPreferences.otaBetaChannel
        val localServerRaw = com.varshudev.a1swaara.preferences.DataPreferences.localOtaServerUrl
        val localManifestUrl = resolveManifestUrl(localServerRaw)

        // 0. Tier 0: Local / Custom Dev Patch Server (LAN HTTP or USB adb-reverse tunnel)
        if (localManifestUrl.isNotBlank()) {
            try {
                detectedUpdate = fetchManifestUpdateInfo(
                    manifestUrl = localManifestUrl,
                    currentVersion = currentVersion,
                    currentVersionCode = currentVersionCode,
                    timeoutMs = 2500,
                    userAgent = "A1Swaara-LocalOTA"
                )
                if (detectedUpdate != null) {
                    Log.i(TAG, "Tier 0 (Local Server $localManifestUrl) update discovered: v${detectedUpdate.version} (code ${detectedUpdate.versionCode})")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Tier 0 local OTA server ($localManifestUrl) unreachable, falling back: ${e.message}")
            }
        }

        if (detectedUpdate == null && isBetaChannel) {
            try {
                val url = URL("$BETA_VERSION_JSON_URL?t=${System.currentTimeMillis()}")
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 6000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "A1Swaara-Android-Beta")
                    setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                    setRequestProperty("Pragma", "no-cache")
                }

                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val jsonText = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(jsonText)
                    val rawVersion = json.optString("version", "").trim().removePrefix("v")

                    if (rawVersion.isNotBlank()) {
                        val remoteVersionCode = json.optInt("versionCode", 1)
                        val isSameVersion = rawVersion.equals(currentVersion, ignoreCase = true)
                        val isNewer = if (isSameVersion) {
                            false
                        } else if (remoteVersionCode > 0 && currentVersionCode > 0) {
                            remoteVersionCode > currentVersionCode
                        } else {
                            isRemoteVersionNewer(currentVersion, rawVersion)
                        }

                        if (isNewer) {
                            detectedUpdate = SwaaraUpdateInfo(
                                version = rawVersion,
                                versionCode = remoteVersionCode,
                                title = json.optString("title", "A1 Swaara v$rawVersion (Beta)"),
                                changelog = json.optString("changelog", ""),
                                downloadUrl = json.optString("downloadUrl", DEFAULT_DOWNLOAD_URL),
                                githubReleaseUrl = json.optString("githubReleaseUrl", RELEASES_URL),
                                forceUpdate = json.optBoolean("forceUpdate", false),
                                sha256 = json.optString("sha256", ""),
                                sizeBytes = json.optLong("sizeBytes", 0L),
                                sizeLabel = json.optString("sizeLabel", ""),
                                patches = parsePatchesJson(json.optJSONArray("patches"))
                            )
                            Log.i(TAG, "Beta Channel update discovered: v$rawVersion (code $remoteVersionCode)")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Beta channel update check failed: ${e.message}")
            }
            // Still fall back to Firestore/GitHub even if Beta is on but Beta raw JSON wasn't checked/newer
        }
        if (detectedUpdate == null) {
        // 1. Tier 1: Check Firebase Firestore app_config/update (Sovereign primary OTA)
        try {
            val firestoreData = SwaaraCloudConfig.getDocument("app_config/update")
            if (firestoreData != null) {
                val rawVersion = firestoreData["version"]?.toString()?.trim()?.removePrefix("v") ?: ""
                val remoteVersionCode = (firestoreData["versionCode"] as? Number)?.toInt()
                    ?: (firestoreData["versionCode"]?.toString()?.toIntOrNull() ?: 0)

                if (rawVersion.isNotBlank()) {
                    val isSameVersion = rawVersion.equals(currentVersion, ignoreCase = true)
                    val isNewer = if (isSameVersion) {
                        false
                    } else if (remoteVersionCode > 0 && currentVersionCode > 0) {
                        remoteVersionCode > currentVersionCode
                    } else {
                        isRemoteVersionNewer(currentVersion, rawVersion)
                    }

                    if (isNewer) {
                        @Suppress("UNCHECKED_CAST")
                        val rawPatches = firestoreData["patches"] as? List<Map<String, Any>>
                        val patches = rawPatches?.mapNotNull { map ->
                            val fromCode = (map["fromVersionCode"] as? Number)?.toInt() ?: 0
                            val patchUrl = map["patchUrl"]?.toString() ?: ""
                            if (fromCode > 0 && patchUrl.isNotBlank()) {
                                SwaaraDeltaPatchInfo(
                                    fromVersionCode = fromCode,
                                    fromVersion = map["fromVersion"]?.toString() ?: "",
                                    patchUrl = patchUrl,
                                    patchSha256 = map["patchSha256"]?.toString() ?: "",
                                    patchSizeBytes = (map["patchSizeBytes"] as? Number)?.toLong() ?: 0L,
                                    patchSizeLabel = map["patchSizeLabel"]?.toString() ?: ""
                                )
                            } else null
                        } ?: emptyList()

                        detectedUpdate = SwaaraUpdateInfo(
                            version = rawVersion,
                            versionCode = if (remoteVersionCode > 0) remoteVersionCode else currentVersionCode + 1,
                            title = firestoreData["title"]?.toString() ?: "A1 Swaara v$rawVersion",
                            changelog = firestoreData["changelog"]?.toString() ?: "",
                            downloadUrl = firestoreData["downloadUrl"]?.toString()?.takeIf { it.isNotBlank() } ?: DEFAULT_DOWNLOAD_URL,
                            githubReleaseUrl = firestoreData["releaseUrl"]?.toString() ?: RELEASES_URL,
                            forceUpdate = (firestoreData["forceUpdate"] as? Boolean) ?: false,
                            sha256 = firestoreData["sha256"]?.toString() ?: "",
                            sizeBytes = (firestoreData["sizeBytes"] as? Number)?.toLong() ?: 0L,
                            sizeLabel = firestoreData["sizeLabel"]?.toString() ?: "",
                            patches = patches
                        )
                        Log.i(TAG, "Tier 1 (Firebase Firestore) update discovered: v$rawVersion (code $remoteVersionCode)")
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Tier 1 (Firestore) update check failed: ${e.message}")
        }

        // 2. Tier 2: Check Supabase Storage version.json
        if (detectedUpdate == null) {
            try {
                val url = URL("$SUPABASE_VERSION_URL?t=${System.currentTimeMillis()}")
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 6000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "A1Swaara-Android")
                    setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                }

                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val jsonText = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(jsonText)
                    val rawVersion = json.optString("version", "").trim().removePrefix("v")
                    val remoteVersionCode = json.optInt("versionCode", 0)

                    if (rawVersion.isNotBlank()) {
                        val isSameVersion = rawVersion.equals(currentVersion, ignoreCase = true)
                        val isNewer = if (isSameVersion) {
                            false
                        } else if (remoteVersionCode > 0 && currentVersionCode > 0) {
                            remoteVersionCode > currentVersionCode
                        } else {
                            isRemoteVersionNewer(currentVersion, rawVersion)
                        }

                        if (isNewer) {
                            detectedUpdate = SwaaraUpdateInfo(
                                version = rawVersion,
                                versionCode = if (remoteVersionCode > 0) remoteVersionCode else currentVersionCode + 1,
                                title = json.optString("title", "A1 Swaara v$rawVersion"),
                                changelog = json.optString("changelog", ""),
                                downloadUrl = json.optString("downloadUrl", DEFAULT_DOWNLOAD_URL),
                                githubReleaseUrl = json.optString("githubReleaseUrl", RELEASES_URL),
                                forceUpdate = json.optBoolean("forceUpdate", false),
                                sha256 = json.optString("sha256", ""),
                                sizeBytes = json.optLong("sizeBytes", 0L),
                                sizeLabel = json.optString("sizeLabel", ""),
                                patches = parsePatchesJson(json.optJSONArray("patches"))
                            )
                            Log.i(TAG, "Tier 2 (Supabase) update discovered: v$rawVersion")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Tier 2 (Supabase) update check failed: ${e.message}")
            }
        }

        // 3. Tier 3: Check raw version.json (Fast, reliable, with cache-busting timestamp)
        if (detectedUpdate == null) {
            try {
                val url = URL("$VERSION_JSON_URL?t=${System.currentTimeMillis()}")
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "A1Swaara-Android")
                    setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                    setRequestProperty("Pragma", "no-cache")
                }

                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val jsonText = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(jsonText)
                    val rawVersion = json.optString("version", "").trim().removePrefix("v")

                    if (rawVersion.isNotBlank()) {
                        val remoteVersionCode = json.optInt("versionCode", 1)
                        val info = SwaaraUpdateInfo(
                            version = rawVersion,
                            versionCode = remoteVersionCode,
                            title = json.optString("title", "A1 Swaara v$rawVersion"),
                            changelog = json.optString("changelog", ""),
                            downloadUrl = json.optString("downloadUrl", DEFAULT_DOWNLOAD_URL),
                            githubReleaseUrl = json.optString("githubReleaseUrl", RELEASES_URL),
                            forceUpdate = json.optBoolean("forceUpdate", false),
                            sha256 = json.optString("sha256", ""),
                            sizeBytes = json.optLong("sizeBytes", 0L),
                            sizeLabel = json.optString("sizeLabel", ""),
                            patches = parsePatchesJson(json.optJSONArray("patches"))
                        )

                        val isSameVersion = rawVersion.equals(currentVersion, ignoreCase = true)
                        val isNewer = if (isSameVersion) {
                            false
                        } else if (remoteVersionCode > 0 && currentVersionCode > 0) {
                            remoteVersionCode > currentVersionCode
                        } else {
                            isRemoteVersionNewer(currentVersion, rawVersion)
                        }

                        if (isNewer) {
                            detectedUpdate = info
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Tier 3 (GitHub raw) update check failed: ${e.message}")
            }
        }

        // 4. Tier 4: Fallback: Check GitHub Releases API
        if (detectedUpdate == null) {
            try {
                val releasesResult = GitHub.releases(owner = REPO_OWNER, repo = REPO_NAME)
                val releases = releasesResult?.getOrNull()
                val latest = releases?.filter { !it.draft }?.maxByOrNull { it.publishedAt?.time ?: it.createdAt.time }

                if (latest != null) {
                    _latestRelease.value = latest
                    val remoteVersion = latest.tag.trim().removePrefix("v")
                    val isSameVersion = remoteVersion.equals(currentVersion, ignoreCase = true)
                    val isNewer = !isSameVersion && isRemoteVersionNewer(currentVersion, remoteVersion)

                    if (isNewer) {
                        val apkAsset = latest.assets.firstOrNull {
                            it.name.endsWith(".apk", ignoreCase = true) || it.contentType.contains("android")
                        }
                        detectedUpdate = SwaaraUpdateInfo(
                            version = remoteVersion,
                            versionCode = currentVersionCode + 1,
                            title = latest.name ?: "A1 Swaara $remoteVersion",
                            changelog = latest.markdown ?: "",
                            downloadUrl = apkAsset?.downloadUrl?.toString() ?: DEFAULT_DOWNLOAD_URL,
                            githubReleaseUrl = latest.frontendUrl.toString(),
                            forceUpdate = false
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Tier 4 (GitHub releases) check failed: ${e.message}")
            }
        }
        }

        // 3. Process Result & Post OTA Notification
        if (detectedUpdate != null) {
            _updateInfo.value = detectedUpdate
            _isUpdateAvailable.value = true

            Log.i(TAG, "OTA Update Found: v${detectedUpdate.version} (Current: $currentVersion)")
            if (!suppressNotification) {
                postOtaNotification(context, detectedUpdate)
            }
            return@withContext detectedUpdate
        } else {
            _isUpdateAvailable.value = false
            _isMandatoryLockActive.value = false
            _updateInfo.value = null
            Log.i(TAG, "A1 Swaara is up to date (v$currentVersion)")
            if (showToastIfUpToDate) {
                withContext(Dispatchers.Main) {
                    context.toast("A1 Swaara is already on the latest version (v$currentVersion)")
                }
            }
            return@withContext null
        }
    }

    fun setMandatoryLock(active: Boolean) {
        _isMandatoryLockActive.value = active
    }

    fun resetDownloadState() {
        _downloadState.value = UpdateDownloadState.Idle
    }

    /**
     * Automatically downloads a matching Track A delta patch (or falls back to full APK),
     * verifies SHA-256 integrity, and commits a PackageInstaller session.
     */
    suspend fun autoDownloadAndStage(
        context: Context,
        update: SwaaraUpdateInfo,
        isSilentSession: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        val currentState = _downloadState.value
        if (currentState is UpdateDownloadState.ReadyToInstall && currentState.apkFile.exists()) {
            return@withContext true
        }
        if (!autoDownloadInFlight.compareAndSet(false, true)) {
            return@withContext false
        }
        try {
            val matchingPatch = update.patches.firstOrNull { it.fromVersionCode == BuildConfig.VERSION_CODE }
            if (matchingPatch != null) {
                downloadAndApplyDeltaUpdateInternal(
                    context = context,
                    update = update,
                    patch = matchingPatch,
                    isSilentSession = isSilentSession,
                    fallbackToFullApkOnFailure = true
                )
            } else {
                downloadAndInstallUpdateInternal(
                    context = context,
                    update = update,
                    isSilentSession = isSilentSession
                )
            }
            _downloadState.value is UpdateDownloadState.ReadyToInstall
        } finally {
            autoDownloadInFlight.set(false)
        }
    }

    suspend fun downloadAndApplyDeltaUpdate(
        context: Context,
        update: SwaaraUpdateInfo,
        patch: SwaaraDeltaPatchInfo
    ) = downloadAndApplyDeltaUpdateInternal(
        context = context,
        update = update,
        patch = patch,
        isSilentSession = false,
        fallbackToFullApkOnFailure = true
    )

    private suspend fun downloadAndApplyDeltaUpdateInternal(
        context: Context,
        update: SwaaraUpdateInfo,
        patch: SwaaraDeltaPatchInfo,
        isSilentSession: Boolean,
        fallbackToFullApkOnFailure: Boolean
    ) = withContext(Dispatchers.IO) {
        try {
            _downloadState.value = UpdateDownloadState.Downloading(0, 0, patch.patchSizeBytes, isDelta = true)

            val updateDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val patchFile = File(updateDir, "patch_${patch.fromVersionCode}_to_${update.versionCode}.tmp")
            val targetApk = File(updateDir, "A1_Swaara_v${update.version}.apk")

            if (patchFile.exists()) patchFile.delete()
            if (targetApk.exists()) targetApk.delete()

            val client = OkHttpClient.Builder()
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build()

            val request = Request.Builder()
                .url(patch.patchUrl)
                .header("User-Agent", "A1Swaara-Android")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP error ${response.code}: ${response.message}")
                }
                val body = response.body
                val totalLength = if (patch.patchSizeBytes > 0) patch.patchSizeBytes else body.contentLength()

                body.byteStream().use { inputStream ->
                    FileOutputStream(patchFile).use { outputStream ->
                        val buffer = ByteArray(32 * 1024)
                        var bytesRead: Int
                        var downloaded = 0L
                        var lastReportedPercent = -1

                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            outputStream.write(buffer, 0, bytesRead)
                            downloaded += bytesRead
                            val percent = if (totalLength > 0) ((downloaded * 100) / totalLength).toInt() else 0
                            if (percent != lastReportedPercent) {
                                lastReportedPercent = percent
                                _downloadState.value = UpdateDownloadState.Downloading(percent, downloaded, totalLength, isDelta = true)
                            }
                        }
                        outputStream.flush()
                    }
                }
            }

            _downloadState.value = UpdateDownloadState.Patching(0)
            val patchResult = SwaaraDeltaPatcher.applyPatch(
                oldApk = File(context.applicationInfo.sourceDir),
                patchFile = patchFile,
                outputApk = targetApk,
                expectedSha256 = update.sha256,
                onProgress = { percent ->
                    _downloadState.value = UpdateDownloadState.Patching(percent)
                }
            )

            patchFile.delete()

            val reconstructedApk = patchResult.getOrThrow()
            _downloadState.value = UpdateDownloadState.ReadyToInstall(reconstructedApk)

            withContext(Dispatchers.Main) {
                val sessionRes = SwaaraPackageInstaller.installViaSession(context, reconstructedApk, isSilent = isSilentSession)
                if (sessionRes.isFailure && !isSilentSession) {
                    installApk(context, reconstructedApk)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Delta update failed (fallback=$fallbackToFullApkOnFailure)", e)
            if (fallbackToFullApkOnFailure && update.downloadUrl.isNotBlank()) {
                downloadAndInstallUpdateInternal(context, update, isSilentSession = isSilentSession)
            } else {
                _downloadState.value = UpdateDownloadState.Error("Delta failed: ${e.message}. You can download the full APK.")
            }
        }
    }

    /**
     * Downloads the APK directly inside the app using OkHttp with streaming progress,
     * saving it to app-specific storage and prompting the Android package installer.
     */
    suspend fun downloadAndInstallUpdate(context: Context, update: SwaaraUpdateInfo) =
        downloadAndInstallUpdateInternal(context, update, isSilentSession = false)

    private suspend fun downloadAndInstallUpdateInternal(
        context: Context,
        update: SwaaraUpdateInfo,
        isSilentSession: Boolean
    ) = withContext(Dispatchers.IO) {
        val targetUrl = update.downloadUrl.takeIf { it.isNotBlank() }
            ?: DEFAULT_DOWNLOAD_URL

        try {
            _downloadState.value = UpdateDownloadState.Downloading(0, 0, update.sizeBytes)

            val updateDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val apkFile = File(updateDir, "A1_Swaara_v${update.version}.apk")
            if (apkFile.exists()) {
                apkFile.delete()
            }

            val client = OkHttpClient.Builder()
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build()

            val request = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", "A1Swaara-Android")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP error ${response.code}: ${response.message}")
                }
                val body = response.body
                val totalLength = if (body.contentLength() > 0) body.contentLength() else update.sizeBytes

                body.byteStream().use { inputStream ->
                    FileOutputStream(apkFile).use { outputStream ->
                        val buffer = ByteArray(32 * 1024)
                        var bytesRead: Int
                        var downloaded = 0L
                        var lastReportedPercent = -1

                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            outputStream.write(buffer, 0, bytesRead)
                            downloaded += bytesRead
                            val percent = if (totalLength > 0) ((downloaded * 100) / totalLength).toInt() else 0
                            if (percent != lastReportedPercent) {
                                lastReportedPercent = percent
                                _downloadState.value = UpdateDownloadState.Downloading(percent, downloaded, totalLength)
                            }
                        }
                        outputStream.flush()
                    }
                }
            }

            val expectedSha = update.sha256.trim()
            if (expectedSha.isNotBlank()) {
                val actualSha = SwaaraDeltaPatcher.calculateSha256(apkFile)
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    apkFile.delete()
                    throw IOException("SHA-256 mismatch for downloaded APK")
                }
            }

            _downloadState.value = UpdateDownloadState.ReadyToInstall(apkFile)
            withContext(Dispatchers.Main) {
                val sessionRes = SwaaraPackageInstaller.installViaSession(context, apkFile, isSilent = isSilentSession)
                if (sessionRes.isFailure && !isSilentSession) {
                    installApk(context, apkFile)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "In-app download failed", e)
            _downloadState.value = UpdateDownloadState.Error(e.message ?: "Failed to download update inside app")
        }
    }

    /**
     * Prompts the Android OS package installer to install the downloaded APK
     */
    fun installApk(context: Context, apkFile: File) {
        SwaaraPackageInstaller.installViaSystemPrompt(context, apkFile)
    }

    /** Posts an Android System Status Bar Notification with sound, vibration, and direct action */
    fun postOtaNotification(context: Context, update: SwaaraUpdateInfo) {
        try {
            val targetUrl = update.downloadUrl.ifBlank { RELEASES_URL }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            )

            ServiceNotifications.version.sendNotification(context) {
                setSmallIcon(R.drawable.download)
                setContentTitle("A1 Swaara Update: v${update.version}")
                setContentText("New version ${update.version} is available. Tap to update.")
                setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle("A1 Swaara v${update.version} Available")
                        .setSummaryText("Compulsory Update")
                        .bigText("${update.title}\n\nUpdate required to stream online songs.\n${update.changelog}")
                )
                setContentIntent(pendingIntent)
                setAutoCancel(true)
                setPriority(NotificationCompat.PRIORITY_HIGH)
                setDefaults(NotificationCompat.DEFAULT_ALL)
                addAction(R.drawable.download, "Download Update", pendingIntent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send OTA notification", e)
        }
    }

    fun isRemoteVersionNewer(current: String, remote: String): Boolean {
        try {
            val cleanCurrent = current.trim().removePrefix("v").substringBeforeLast("-")
            val cleanRemote = remote.trim().removePrefix("v").substringBeforeLast("-")
            if (cleanCurrent.equals(cleanRemote, ignoreCase = true)) return false

            val currentParts = cleanCurrent.split(".").mapNotNull { it.toIntOrNull() }
            val remoteParts = cleanRemote.split(".").mapNotNull { it.toIntOrNull() }

            val maxLen = maxOf(currentParts.size, remoteParts.size)
            for (i in 0 until maxLen) {
                val c = currentParts.getOrElse(i) { 0 }
                val r = remoteParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
        } catch (e: Exception) {
            return false
        }
        return false
    }

    fun openDownloadPage(context: Context, downloadUrl: String? = null) {
        val targetUrl = downloadUrl?.takeIf { it.isNotBlank() } ?: RELEASES_URL
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Could not open update URL: $targetUrl", e)
        }
    }
}

/** Floating In-App OTA Notification Banner for Top of Screen */
@Composable
fun SwaaraOtaBanner(
    updateInfo: SwaaraUpdateInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .shadow(12.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black, spotColor = SwaaraCyan)
            .clip(RoundedCornerShape(16.dp))
            .background(SwaaraElevatedSurface)
            .border(
                1.5.dp,
                Brush.horizontalGradient(listOf(SwaaraMagenta, SwaaraViolet, SwaaraCyan)),
                RoundedCornerShape(16.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(SwaaraMagenta.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.download),
                        contentDescription = null,
                        tint = SwaaraMagenta,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Column {
                    Text(
                        text = "Update Available: v${updateInfo.version}",
                        color = SwaaraPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap to download inside app",
                        color = SwaaraCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Icon(
                painter = painterResource(id = R.drawable.chevron_forward),
                contentDescription = null,
                tint = SwaaraSecondaryText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** Comprehensive In-App OTA Update Modal Dialog */
@Composable
fun SwaaraForceUpdateDialog(
    release: Release? = null,
    updateInfo: SwaaraUpdateInfo? = null,
    onDismiss: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val downloadState by SwaaraUpdateManager.downloadState.collectAsStateWithLifecycle()

    val targetVersion = updateInfo?.version ?: release?.tag?.removePrefix("v") ?: "Latest"
    val targetTitle = updateInfo?.title ?: release?.name ?: "A1 Swaara v$targetVersion"
    val targetChangelog = updateInfo?.changelog ?: release?.markdown ?: ""
    val targetDownloadUrl = updateInfo?.downloadUrl
        ?: release?.assets?.firstOrNull { it.name.endsWith(".apk") }?.downloadUrl?.toString()
        ?: "https://github.com/VarshuDev/A1Swaara_apk/raw/main/A1_Swaara_v$targetVersion.apk"

    val resolvedUpdateInfo = updateInfo ?: SwaaraUpdateInfo(
        version = targetVersion,
        title = targetTitle,
        changelog = targetChangelog,
        downloadUrl = targetDownloadUrl,
        forceUpdate = true
    )

    Dialog(
        onDismissRequest = {
            SwaaraUpdateManager.setMandatoryLock(true)
            onDismiss?.invoke()
        },
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 30.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = Color.Black,
                    spotColor = SwaaraMagenta
                )
                .clip(RoundedCornerShape(24.dp))
                .background(SwaaraDeepSurface)
                .border(
                    1.5.dp,
                    Brush.linearGradient(listOf(SwaaraMagenta, SwaaraViolet, SwaaraCyan)),
                    RoundedCornerShape(24.dp)
                )
                .padding(22.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // App Logo
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SwaaraElevatedSurface)
                        .border(1.dp, SwaaraMagenta.copy(alpha = 0.6f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = R.mipmap.ic_launcher_round,
                        contentDescription = "A1 Swaara",
                        modifier = Modifier.size(50.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // OTA Mandatory Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(SwaaraMagenta.copy(alpha = 0.20f))
                        .border(1.dp, SwaaraMagenta.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "MANDATORY UPDATE REQUIRED",
                        color = SwaaraMagenta,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = targetTitle,
                    color = SwaaraPrimaryText,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "To stream online songs, search music, or browse live charts, you must update A1 Swaara to v$targetVersion. If not updated, only offline downloaded songs remain playable.",
                    color = SwaaraSecondaryText,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Developer Credentials Card
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(SwaaraElevatedSurface)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                        .clickable {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SwaaraUpdateManager.DEV_GITHUB_URL)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.person),
                        contentDescription = "Developer",
                        tint = SwaaraCyan,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Developed by VarshuDev (@varshudev)",
                        color = SwaaraPrimaryText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Changelog Box
                if (targetChangelog.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 120.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SwaaraElevatedSurface)
                            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = targetChangelog,
                            color = SwaaraPrimaryText.copy(alpha = 0.9f),
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Check if a Track A delta patch is available for current version
                val matchingDelta = resolvedUpdateInfo.patches.firstOrNull { it.fromVersionCode == BuildConfig.VERSION_CODE }

                // DOWNLOAD & INSTALL AREA
                when (val state = downloadState) {
                    is UpdateDownloadState.Idle -> {
                        if (matchingDelta != null) {
                            // Primary: Fast Delta Update (Track A)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .shadow(
                                        elevation = 14.dp,
                                        shape = RoundedCornerShape(24.dp),
                                        ambientColor = Color.Black,
                                        spotColor = SwaaraCyan.copy(alpha = 0.5f)
                                    )
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Brush.horizontalGradient(listOf(SwaaraCyan, SwaaraViolet)))
                                    .clickable {
                                        coroutineScope.launch {
                                            SwaaraUpdateManager.downloadAndApplyDeltaUpdate(context, resolvedUpdateInfo, matchingDelta)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.download),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Fast Delta Update (${matchingDelta.patchSizeLabel.ifBlank { "1.5 MB" }})",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Secondary: Full APK Download (Track B)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(21.dp))
                                    .background(SwaaraElevatedSurface)
                                    .border(1.dp, SwaaraMagenta.copy(alpha = 0.6f), RoundedCornerShape(21.dp))
                                    .clickable {
                                        coroutineScope.launch {
                                            SwaaraUpdateManager.downloadAndInstallUpdate(context, resolvedUpdateInfo)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Download Full APK (${resolvedUpdateInfo.sizeLabel.ifBlank { "13 MB" }})",
                                    color = SwaaraPrimaryText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            // Standard In-App Download Button (Full APK)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .shadow(
                                        elevation = 14.dp,
                                        shape = RoundedCornerShape(24.dp),
                                        ambientColor = Color.Black,
                                        spotColor = SwaaraMagenta.copy(alpha = 0.5f)
                                    )
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Brush.horizontalGradient(listOf(SwaaraMagenta, SwaaraViolet)))
                                    .clickable {
                                        coroutineScope.launch {
                                            SwaaraUpdateManager.downloadAndInstallUpdate(context, resolvedUpdateInfo)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.download),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Update Now (${resolvedUpdateInfo.sizeLabel.ifBlank { "Download Inside App" }})",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Offline Only Button
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(21.dp))
                                .background(SwaaraElevatedSurface)
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(21.dp))
                            .clickable {
                                SwaaraUpdateManager.setMandatoryLock(true)
                                onDismiss?.invoke()
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Play Offline Downloads Only",
                                color = SwaaraSecondaryText,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    is UpdateDownloadState.Downloading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SwaaraElevatedSurface)
                                .border(1.dp, SwaaraCyan.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (state.isDelta) "Downloading fast delta update..." else "Downloading update inside app...",
                                    color = SwaaraPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${state.percent}%",
                                    color = SwaaraCyan,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            LinearProgressIndicator(
                                progress = { state.percent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = SwaaraCyan,
                                trackColor = Color.White.copy(alpha = 0.08f)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            val downloadedMb = String.format("%.1f", state.bytesDownloaded / (1024.0 * 1024.0))
                            val totalMb = if (state.totalBytes > 0) String.format("%.1f", state.totalBytes / (1024.0 * 1024.0)) else "--"
                            Text(
                                text = "$downloadedMb MB / $totalMb MB • Installing automatically when done",
                                color = SwaaraSecondaryText,
                                fontSize = 11.sp
                            )
                        }
                    }

                    is UpdateDownloadState.Patching -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SwaaraElevatedSurface)
                                .border(1.dp, SwaaraCyan.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Reconstructing update on device...",
                                    color = SwaaraPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${state.percent}%",
                                    color = SwaaraCyan,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            LinearProgressIndicator(
                                progress = { state.percent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = SwaaraCyan,
                                trackColor = Color.White.copy(alpha = 0.08f)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "Applying byte diffs & verifying SHA-256...",
                                color = SwaaraSecondaryText,
                                fontSize = 11.sp
                            )
                        }
                    }

                    is UpdateDownloadState.ReadyToInstall -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .shadow(
                                    elevation = 14.dp,
                                    shape = RoundedCornerShape(24.dp),
                                    ambientColor = Color.Black,
                                    spotColor = SwaaraCyan
                                )
                                .clip(RoundedCornerShape(24.dp))
                                .background(Brush.horizontalGradient(listOf(SwaaraCyan, SwaaraViolet)))
                                .clickable {
                                    coroutineScope.launch {
                                        val sessionRes = SwaaraPackageInstaller.installViaSession(context, state.apkFile, isSilent = false)
                                        if (sessionRes.isFailure) {
                                            SwaaraUpdateManager.installApk(context, state.apkFile)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Install Update Now",
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    is UpdateDownloadState.Error -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Download failed: ${state.message}",
                                color = SwaaraMagenta,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(21.dp))
                                        .background(SwaaraElevatedSurface)
                                        .border(1.dp, SwaaraCyan.copy(alpha = 0.5f), RoundedCornerShape(21.dp))
                                        .clickable {
                                            coroutineScope.launch {
                                                SwaaraUpdateManager.downloadAndInstallUpdate(context, resolvedUpdateInfo)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Retry Inside App",
                                        color = SwaaraCyan,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(21.dp))
                                        .background(SwaaraElevatedSurface)
                                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(21.dp))
                                        .clickable {
                                            SwaaraUpdateManager.openDownloadPage(context, targetDownloadUrl)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Browser Fallback",
                                        color = SwaaraSecondaryText,
                                        fontSize = 12.5.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // GitHub Source Link
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SwaaraUpdateManager.REPO_URL)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.globe),
                        contentDescription = null,
                        tint = SwaaraCyan,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "VarshuDev / A1Swaara_apk on GitHub",
                        color = SwaaraCyan,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
