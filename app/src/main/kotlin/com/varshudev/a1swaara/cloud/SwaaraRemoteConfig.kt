package com.varshudev.a1swaara.cloud

import android.content.Context
import android.util.Log
import androidx.compose.ui.graphics.Color
import com.grack.nanojson.JsonArray
import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonParser
import com.varshudev.a1swaara.preferences.DataPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class SwaaraAnnouncement(
    val id: String,
    val title: String,
    val message: String,
    val actionUrl: String? = null,
    val isDismissible: Boolean = true
)

data class SwaaraFestiveVibe(
    val id: String,
    val enabled: Boolean = true,
    val festivalName: String = "",
    val title: String = "",
    val message: String = "",
    val bannerImageUrl: String? = null,
    val accentColorHex: String = "#FFD700",
    val secondaryColorHex: String = "#FF2DAA",
    val actionText: String = "Celebrate Now",
    val actionUrl: String? = null,
    val badgeText: String = "FESTIVE SPECIAL",
    val isDismissible: Boolean = true
)

data class SwaaraRemotePromoCard(
    val id: String,
    val badge: String = "FEATURED DROP",
    val title: String,
    val subtitle: String = "",
    val ctaText: String = "Explore",
    val artworkUrl: String? = null,
    val accentColorHex: String = "#FF2DAA",
    val actionType: String = "search", // "search" | "song" | "url" | "wrapped" | "jam" | "leaderboard"
    val actionValue: String = "",
    val actionArtist: String? = null
)

data class SwaaraRemoteMixConfig(
    val id: String,
    val title: String,
    val description: String,
    val query: String,
    val primaryColorHex: String = "#4A148C",
    val secondaryColorHex: String = "#FF2DAA"
)

data class SwaaraFrontendUiConfig(
    val patchVersion: Int = 0,
    val homeBadgeText: String? = null,
    val greetingTemplate: String? = null,
    val accentPrimaryHex: String? = null,
    val accentSecondaryHex: String? = null,
    val showSpotlightCarousel: Boolean = true,
    val showHolidayCard: Boolean = true,
    val forceShowWrapBanner: Boolean = false,
    val showLiveJamChip: Boolean = true,
    val showLeaderboardChip: Boolean = true,
    val showWrapChip: Boolean = true,
    val promoCard: SwaaraRemotePromoCard? = null,
    val sectionOrder: List<String> = DEFAULT_HOME_SECTION_ORDER,
    val customMixes: List<SwaaraRemoteMixConfig> = emptyList()
) {
    companion object {
        val DEFAULT_HOME_SECTION_ORDER = listOf(
            "jump_back_in",
            "curated_mixes",
            "trending",
            "community_pulse",
            "top_artists",
            "viral_hits",
            "top_charts"
        )
    }
}

data class RemoteConfigState(
    val pipedInstances: List<String> = listOf("https://pipedapi.ducks.party"),
    val streamProxyMode: String = "direct",
    val announcement: SwaaraAnnouncement? = null,
    val festiveVibe: SwaaraFestiveVibe? = null,
    val minRequiredVersion: String = "1.0.0",
    val recommendedBitrate: String = "160kbps (Opus 251)",
    val frontendUi: SwaaraFrontendUiConfig = SwaaraFrontendUiConfig()
)

/**
 * Manages cloud-driven remote configuration, dynamic streaming proxies, broadcast announcements,
 * festive vibes, and zero-permission background frontend UI (SDUI) patches.
 */
object SwaaraRemoteConfig {
    private const val TAG = "SwaaraRemoteConfig"
    private const val PREFS_NAME = "a1swaara_remote_config_prefs"
    private const val KEY_DISMISSED_ANNOUNCEMENT_ID = "dismissed_announcement_id"
    private const val KEY_DISMISSED_FESTIVE_ID = "dismissed_festive_id"
    private const val KEY_CACHED_UI_JSON = "cached_frontend_ui_json"

    const val MAIN_UI_CONFIG_URL = "https://raw.githubusercontent.com/VarshuDev/A1Swaara_apk/main/ui_config.json"
    const val BETA_UI_CONFIG_URL = "https://raw.githubusercontent.com/VarshuDev/A1Swaara_apk/beta/ui_config.json"

    private val _configState = MutableStateFlow(RemoteConfigState())
    val configState: StateFlow<RemoteConfigState> = _configState.asStateFlow()

    /**
     * Hydrates cached frontend UI patch immediately from SharedPreferences so cold launches
     * reflect previously synced UI updates without network flicker.
     */
    fun hydrateCachedUi(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedJson = prefs.getString(KEY_CACHED_UI_JSON, null)
        if (!cachedJson.isNullOrBlank()) {
            val parsed = parseFrontendUiConfig(cachedJson)
            _configState.value = _configState.value.copy(frontendUi = parsed)
        }
    }

    suspend fun fetchAndApply(context: Context): RemoteConfigState = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        hydrateCachedUi(context)

        try {
            var instances = _configState.value.pipedInstances
            var streamMode = _configState.value.streamProxyMode
            var minVer = _configState.value.minRequiredVersion
            var bitrate = _configState.value.recommendedBitrate
            var announcement: SwaaraAnnouncement? = null
            var resolvedFrontendUi = _configState.value.frontendUi

            // 1. Background fetch zero-permission frontend UI patch manifest (local OTA -> GitHub raw beta/main)
            val fetchedUiJson = fetchFrontendUiJsonRaw()
            if (!fetchedUiJson.isNullOrBlank()) {
                val parsedUi = runCatching { parseFrontendUiConfig(fetchedUiJson) }.getOrNull()
                if (parsedUi != null) {
                    resolvedFrontendUi = parsedUi
                    prefs.edit().putString(KEY_CACHED_UI_JSON, fetchedUiJson).apply()
                    Log.i(TAG, "Applied background frontend UI patch v${parsedUi.patchVersion}")
                }
            }

            // 2. Fetch Firestore remote_config/app
            val doc = runCatching { SwaaraCloudConfig.getDocument("remote_config/app") }.getOrNull()
            if (doc != null) {
                @Suppress("UNCHECKED_CAST")
                instances = (doc["activePipedInstances"] as? List<String>)?.filter { it.isNotBlank() }
                    ?: listOf("https://pipedapi.ducks.party")
                streamMode = doc["streamProxyMode"] as? String ?: "direct"
                minVer = doc["minRequiredVersion"] as? String ?: "1.0.0"
                bitrate = doc["recommendedBitrate"] as? String ?: "160kbps (Opus 251)"

                val annEnabled = doc["announcementEnabled"] as? Boolean ?: false
                val annId = doc["announcementId"] as? String ?: ""
                val annTitle = doc["announcementTitle"] as? String ?: ""
                val annMsg = doc["announcementMessage"] as? String ?: ""
                val annUrl = doc["announcementActionUrl"] as? String

                val dismissedId = prefs.getString(KEY_DISMISSED_ANNOUNCEMENT_ID, "")
                announcement = if (annEnabled && annId.isNotBlank() && annId != dismissedId) {
                    SwaaraAnnouncement(
                        id = annId,
                        title = annTitle,
                        message = annMsg,
                        actionUrl = annUrl
                    )
                } else null

                // Optional Firestore inline UI JSON override if present and higher version
                val firestoreUiJson = doc["frontendUiJson"] as? String
                if (!firestoreUiJson.isNullOrBlank()) {
                    val fsUi = runCatching { parseFrontendUiConfig(firestoreUiJson) }.getOrNull()
                    if (fsUi != null && fsUi.patchVersion >= resolvedFrontendUi.patchVersion) {
                        resolvedFrontendUi = fsUi
                        prefs.edit().putString(KEY_CACHED_UI_JSON, firestoreUiJson).apply()
                    }
                }
            }

            // 3. Check festive broadcast document (notifications/festive_broadcast)
            var festiveVibe: SwaaraFestiveVibe? = null
            try {
                val festiveDoc = SwaaraCloudConfig.getDocument("notifications/festive_broadcast")
                if (festiveDoc != null) {
                    val festiveEnabled = festiveDoc["enabled"] as? Boolean ?: false
                    val festiveId = festiveDoc["id"] as? String ?: ""
                    val dismissedFestiveId = prefs.getString(KEY_DISMISSED_FESTIVE_ID, "")

                    if (festiveEnabled && festiveId.isNotBlank() && festiveId != dismissedFestiveId) {
                        festiveVibe = SwaaraFestiveVibe(
                            id = festiveId,
                            enabled = true,
                            festivalName = festiveDoc["festivalName"] as? String ?: "Festive Special",
                            title = festiveDoc["title"] as? String ?: "Festive Celebration",
                            message = festiveDoc["message"] as? String ?: "Experience festival melodies in studio-grade acoustics",
                            bannerImageUrl = (festiveDoc["bannerImageUrl"] as? String)?.takeIf { it.isNotBlank() },
                            accentColorHex = (festiveDoc["accentColorHex"] as? String)?.takeIf { it.isNotBlank() } ?: "#FFD700",
                            secondaryColorHex = (festiveDoc["secondaryColorHex"] as? String)?.takeIf { it.isNotBlank() } ?: "#FF2DAA",
                            actionText = (festiveDoc["actionText"] as? String)?.takeIf { it.isNotBlank() } ?: "Celebrate Now",
                            actionUrl = (festiveDoc["actionUrl"] as? String)?.takeIf { it.isNotBlank() },
                            badgeText = (festiveDoc["badgeText"] as? String)?.takeIf { it.isNotBlank() } ?: "FESTIVE SPECIAL",
                            isDismissible = festiveDoc["isDismissible"] as? Boolean ?: true
                        )
                        Log.i(TAG, "Loaded active festive broadcast: [${festiveVibe.id}] ${festiveVibe.title}")
                    }
                }
            } catch (fe: Exception) {
                Log.w(TAG, "Could not load festive broadcast document", fe)
            }

            val newState = RemoteConfigState(
                pipedInstances = instances,
                streamProxyMode = streamMode,
                announcement = announcement,
                festiveVibe = festiveVibe,
                minRequiredVersion = minVer,
                recommendedBitrate = bitrate,
                frontendUi = resolvedFrontendUi
            )
            _configState.value = newState
            return@withContext newState
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching remote config", e)
        }
        _configState.value
    }

    private fun fetchFrontendUiJsonRaw(): String? {
        val candidates = buildList {
            val localRaw = runCatching { DataPreferences.localOtaServerUrl.trim() }.getOrNull().orEmpty()
            if (localRaw.isNotBlank()) {
                val base = if (localRaw.startsWith("http://") || localRaw.startsWith("https://")) localRaw else "http://$localRaw"
                val normalized = base.trimEnd('/')
                add(if (normalized.endsWith(".json")) normalized.substringBeforeLast("/") + "/ui_config.json" else "$normalized/ui_config.json")
            }
            val isBeta = runCatching { DataPreferences.otaBetaChannel }.getOrDefault(false)
            if (isBeta) {
                add("$BETA_UI_CONFIG_URL?t=${System.currentTimeMillis()}")
            }
            add("$MAIN_UI_CONFIG_URL?t=${System.currentTimeMillis()}")
        }

        for (candidate in candidates) {
            val text = runCatching {
                val conn = (URL(candidate).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3500
                    readTimeout = 4500
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "A1Swaara-SDUI")
                    setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                }
                if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    null
                }
            }.getOrNull()

            if (!text.isNullOrBlank()) {
                return text
            }
        }
        return null
    }

    fun dismissAnnouncement(context: Context, id: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_DISMISSED_ANNOUNCEMENT_ID, id).apply()
        _configState.value = _configState.value.copy(announcement = null)
    }

    fun dismissFestiveVibe(context: Context, id: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_DISMISSED_FESTIVE_ID, id).apply()
        _configState.value = _configState.value.copy(festiveVibe = null)
    }

    fun parseFrontendUiConfig(jsonText: String): SwaaraFrontendUiConfig {
        val root: JsonObject = runCatching { JsonParser.`object`().from(jsonText) }.getOrNull()
            ?: return SwaaraFrontendUiConfig()

        val promoObj: JsonObject? = root.getObject("promoCard")
        val promo = if (promoObj != null && promoObj.getBoolean("enabled", true)) {
            val title = promoObj.getString("title", "").trim()
            if (title.isNotBlank()) {
                SwaaraRemotePromoCard(
                    id = promoObj.getString("id", "promo_1").ifBlank { "promo_1" },
                    badge = promoObj.getString("badge", "FEATURED DROP").ifBlank { "FEATURED DROP" },
                    title = title,
                    subtitle = promoObj.getString("subtitle", ""),
                    ctaText = promoObj.getString("ctaText", "Explore").ifBlank { "Explore" },
                    artworkUrl = promoObj.getString("artworkUrl", "").takeIf { it.isNotBlank() },
                    accentColorHex = promoObj.getString("accentColorHex", "#FF2DAA").ifBlank { "#FF2DAA" },
                    actionType = promoObj.getString("actionType", "search").ifBlank { "search" },
                    actionValue = promoObj.getString("actionValue", ""),
                    actionArtist = promoObj.getString("actionArtist", "").takeIf { it.isNotBlank() }
                )
            } else null
        } else null

        val orderArray: JsonArray? = root.getArray("sectionOrder")
        val parsedOrder = if (orderArray != null && orderArray.size > 0) {
            buildList {
                for (i in 0 until orderArray.size) {
                    val key = orderArray.getString(i, "").trim()
                    if (key.isNotBlank() && key !in this) add(key)
                }
            }.ifEmpty { SwaaraFrontendUiConfig.DEFAULT_HOME_SECTION_ORDER }
        } else {
            SwaaraFrontendUiConfig.DEFAULT_HOME_SECTION_ORDER
        }

        val mixesArray: JsonArray? = root.getArray("customMixes")
        val parsedMixes = if (mixesArray != null) {
            buildList {
                for (i in 0 until mixesArray.size) {
                    val item = mixesArray.getObject(i) ?: continue
                    val title = item.getString("title", "").trim()
                    val query = item.getString("query", "").trim()
                    if (title.isNotBlank() && query.isNotBlank()) {
                        add(
                            SwaaraRemoteMixConfig(
                                id = item.getString("id", "remote_mix_$i").ifBlank { "remote_mix_$i" },
                                title = title,
                                description = item.getString("description", ""),
                                query = query,
                                primaryColorHex = item.getString("primaryColorHex", "#4A148C").ifBlank { "#4A148C" },
                                secondaryColorHex = item.getString("secondaryColorHex", "#FF2DAA").ifBlank { "#FF2DAA" }
                            )
                        )
                    }
                }
            }
        } else {
            emptyList()
        }

        return SwaaraFrontendUiConfig(
            patchVersion = root.getInt("patchVersion", 0),
            homeBadgeText = root.getString("homeBadgeText", "").trim().takeIf { it.isNotBlank() },
            greetingTemplate = root.getString("greetingTemplate", "").trim().takeIf { it.isNotBlank() },
            accentPrimaryHex = root.getString("accentPrimaryHex", "").trim().takeIf { it.isNotBlank() },
            accentSecondaryHex = root.getString("accentSecondaryHex", "").trim().takeIf { it.isNotBlank() },
            showSpotlightCarousel = root.getBoolean("showSpotlightCarousel", true),
            showHolidayCard = root.getBoolean("showHolidayCard", true),
            forceShowWrapBanner = root.getBoolean("forceShowWrapBanner", false),
            showLiveJamChip = root.getBoolean("showLiveJamChip", true),
            showLeaderboardChip = root.getBoolean("showLeaderboardChip", true),
            showWrapChip = root.getBoolean("showWrapChip", true),
            promoCard = promo,
            sectionOrder = parsedOrder,
            customMixes = parsedMixes
        )
    }

    fun parseHexColorOrDefault(hex: String?, fallback: Color): Color {
        val clean = hex?.trim()?.removePrefix("#").orEmpty()
        if (clean.length != 6 && clean.length != 8) return fallback
        val parsed = clean.toLongOrNull(16) ?: return fallback
        return if (clean.length == 6) {
            Color((0xFF000000L or parsed).toInt())
        } else {
            Color(parsed.toInt())
        }
    }
}
