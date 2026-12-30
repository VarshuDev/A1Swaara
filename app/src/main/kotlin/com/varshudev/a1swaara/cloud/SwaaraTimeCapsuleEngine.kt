package com.varshudev.a1swaara.cloud

import android.content.Context
import android.util.Log
import com.varshudev.a1swaara.Database
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

enum class CapsuleUnlockType {
    DATE_TIME,
    PLAY_COUNT,
    STREAK_DAYS
}

data class SwaaraTimeCapsule(
    val code: String,
    val songId: String,
    val songTitle: String,
    val artistName: String,
    val artworkUrl: String?,
    val senderName: String,
    val recipientName: String,
    val secretNote: String,
    val unlockType: CapsuleUnlockType,
    val unlockTargetValue: Long,
    val createdAtMs: Long,
    val openedAtMs: Long? = null,
    val isOpened: Boolean = false
)

sealed class CapsuleRedeemResult {
    data class AddedLocked(val capsule: SwaaraTimeCapsule, val statusLabel: String) : CapsuleRedeemResult()
    data class UnlockedNow(val capsule: SwaaraTimeCapsule) : CapsuleRedeemResult()
    data class NotFound(val code: String) : CapsuleRedeemResult()
}

/**
 * Secret Song Time Capsule Engine.
 * Locks a track + secret message behind a Future Date/Time, Track Play-Count Milestone,
 * or Listening Streak threshold, with local persistence + optional Firestore sync (`time_capsules/{code}`).
 */
object SwaaraTimeCapsuleEngine {
    private const val TAG = "SwaaraTimeCapsule"
    private const val PREFS_NAME = "swaara_time_capsules"
    private const val KEY_CAPSULES_JSON = "capsules_json_v1"
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private val _capsules = MutableStateFlow<List<SwaaraTimeCapsule>>(emptyList())
    val capsules: StateFlow<List<SwaaraTimeCapsule>> = _capsules.asStateFlow()

    private val _pendingUnlockReveal = MutableStateFlow<SwaaraTimeCapsule?>(null)
    val pendingUnlockReveal: StateFlow<SwaaraTimeCapsule?> = _pendingUnlockReveal.asStateFlow()
    private val prefsLock = Any()

    fun initialize(context: Context) {
        val loaded = synchronized(prefsLock) { loadFromPrefs(context) }
        _capsules.value = loaded
    }

    fun generateCode(): String {
        val suffix = buildString(4) {
            repeat(4) { append(CODE_ALPHABET[Random.nextInt(CODE_ALPHABET.length)]) }
        }
        return "CAP$suffix"
    }

    fun extractCodeFromInput(raw: String): String {
        val trimmed = raw.trim().substringBefore('#')
        val queryCode = Regex("[?&]code=([^&]+)", RegexOption.IGNORE_CASE)
            .find(trimmed)
            ?.groupValues
            ?.getOrNull(1)
        val candidate = queryCode ?: trimmed.substringBefore('?').trimEnd('/').substringAfterLast('/')
        return candidate.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
    }

    fun isUnlockSatisfied(
        capsule: SwaaraTimeCapsule,
        nowMs: Long,
        songPlays: Long,
        streakDays: Int
    ): Boolean {
        if (capsule.isOpened) return true
        return when (capsule.unlockType) {
            CapsuleUnlockType.DATE_TIME -> nowMs >= capsule.unlockTargetValue
            CapsuleUnlockType.PLAY_COUNT -> songPlays >= capsule.unlockTargetValue.coerceAtLeast(1L)
            CapsuleUnlockType.STREAK_DAYS -> streakDays >= capsule.unlockTargetValue.coerceAtLeast(1L)
        }
    }

    fun redactedViewNote(
        capsule: SwaaraTimeCapsule,
        nowMs: Long,
        songPlays: Long,
        streakDays: Int
    ): String {
        return if (isUnlockSatisfied(capsule, nowMs, songPlays, streakDays)) {
            capsule.secretNote
        } else {
            formatUnlockStatus(capsule, nowMs, songPlays, streakDays)
        }
    }

    fun formatUnlockStatus(
        capsule: SwaaraTimeCapsule,
        nowMs: Long,
        songPlays: Long,
        streakDays: Int
    ): String {
        if (capsule.isOpened || isUnlockSatisfied(capsule, nowMs, songPlays, streakDays)) {
            return "Ready to reveal"
        }
        return when (capsule.unlockType) {
            CapsuleUnlockType.DATE_TIME -> {
                val remaining = (capsule.unlockTargetValue - nowMs).coerceAtLeast(0L)
                val totalMin = remaining / 60_000L
                val days = totalMin / (24L * 60L)
                val hours = (totalMin % (24L * 60L)) / 60L
                val mins = totalMin % 60L
                val countdown = when {
                    days > 0 -> "${days}d ${hours}h left"
                    hours > 0 -> "${hours}h ${mins}m left"
                    totalMin >= 1 -> "${totalMin}m left"
                    else -> "${(remaining / 1000L).coerceAtLeast(1L)}s left"
                }
                val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
                "Locked until ${fmt.format(Date(capsule.unlockTargetValue))} ($countdown)"
            }
            CapsuleUnlockType.PLAY_COUNT -> {
                val target = capsule.unlockTargetValue.coerceAtLeast(1L)
                "Locked • Play ${songPlays.coerceAtMost(target)}/$target times to open"
            }
            CapsuleUnlockType.STREAK_DAYS -> {
                val target = capsule.unlockTargetValue.coerceAtLeast(1L)
                "Locked • ${streakDays.toLong().coerceAtMost(target)}/$target day streak needed"
            }
        }
    }

    suspend fun createAndSealCapsule(
        context: Context,
        songId: String,
        songTitle: String,
        artistName: String,
        artworkUrl: String?,
        senderName: String,
        recipientName: String,
        secretNote: String,
        unlockType: CapsuleUnlockType,
        unlockTargetValue: Long
    ): SwaaraTimeCapsule = withContext(Dispatchers.IO) {
        val code = generateCode()
        val capsule = SwaaraTimeCapsule(
            code = code,
            songId = songId,
            songTitle = songTitle,
            artistName = artistName,
            artworkUrl = artworkUrl,
            senderName = senderName.ifBlank { "A1 Swaara Listener" },
            recipientName = recipientName.ifBlank { "Friend" },
            secretNote = secretNote.trim().ifBlank { "Saved this song in time just for you." },
            unlockType = unlockType,
            unlockTargetValue = unlockTargetValue,
            createdAtMs = System.currentTimeMillis(),
            isOpened = false
        )

        upsertLocalCapsule(context, capsule)

        runCatching {
            SwaaraCloudConfig.setDocument(
                documentPath = "time_capsules/$code",
                data = toFirestoreMap(capsule)
            )
        }.onFailure {
            Log.w(TAG, "Cloud capsule sync failed (kept locally): ${it.message}")
        }

        capsule
    }

    suspend fun redeemCapsuleCode(
        context: Context,
        rawInput: String
    ): CapsuleRedeemResult = withContext(Dispatchers.IO) {
        val code = extractCodeFromInput(rawInput)
        if (code.length < 4) return@withContext CapsuleRedeemResult.NotFound(rawInput)

        val localHit = loadFromPrefs(context).firstOrNull { it.code.equals(code, ignoreCase = true) }
        val capsule = localHit ?: runCatching {
            val fields = SwaaraCloudConfig.getDocument("time_capsules/$code")
            fromFirestoreMap(code, fields)
        }.getOrNull()

        if (capsule == null) {
            return@withContext CapsuleRedeemResult.NotFound(code)
        }

        upsertLocalCapsule(context, capsule)

        val stats = runCatching { SwaaraTopListenerManager.getLocalUserStats(context) }.getOrNull()
        val streakDays = stats?.streakDays ?: 1
        val songPlays = runCatching { Database.songPlayCount(capsule.songId).toLong() }.getOrDefault(0L)
        val nowMs = System.currentTimeMillis()

        if (isUnlockSatisfied(capsule, nowMs, songPlays, streakDays)) {
            _pendingUnlockReveal.value = capsule
            CapsuleRedeemResult.UnlockedNow(capsule)
        } else {
            val label = formatUnlockStatus(capsule, nowMs, songPlays, streakDays)
            CapsuleRedeemResult.AddedLocked(capsule, label)
        }
    }

    suspend fun evaluateUnlocks(
        context: Context,
        triggerRevealDialog: Boolean = true
    ): List<SwaaraTimeCapsule> = withContext(Dispatchers.IO) {
        val list = loadFromPrefs(context)
        _capsules.value = list
        if (list.isEmpty()) return@withContext emptyList()

        val nowMs = System.currentTimeMillis()
        val streakDays = runCatching { SwaaraTopListenerManager.getLocalUserStats(context).streakDays }.getOrDefault(1)
        val newlyUnlocked = mutableListOf<SwaaraTimeCapsule>()

        for (capsule in list) {
            if (!capsule.isOpened) {
                val plays = if (capsule.unlockType == CapsuleUnlockType.PLAY_COUNT) {
                    runCatching { Database.songPlayCount(capsule.songId).toLong() }.getOrDefault(0L)
                } else 0L
                if (isUnlockSatisfied(capsule, nowMs, plays, streakDays)) {
                    newlyUnlocked += capsule
                }
            }
        }

        if (triggerRevealDialog && newlyUnlocked.isNotEmpty() && _pendingUnlockReveal.value == null) {
            _pendingUnlockReveal.value = newlyUnlocked.first()
        }
        newlyUnlocked
    }

    fun openRevealDialog(capsule: SwaaraTimeCapsule) {
        _pendingUnlockReveal.value = capsule
    }

    fun dismissRevealDialog() {
        _pendingUnlockReveal.value = null
    }

    fun markOpened(context: Context, code: String) {
        val current = synchronized(prefsLock) {
            loadFromPrefs(context).map { cap ->
                if (cap.code == code) cap.copy(isOpened = true, openedAtMs = cap.openedAtMs ?: System.currentTimeMillis())
                else cap
            }.also { saveToPrefs(context, it) }
        }
        _capsules.value = current
        if (_pendingUnlockReveal.value?.code == code) {
            _pendingUnlockReveal.value = null
        }
    }

    fun deleteCapsule(context: Context, code: String) {
        val current = synchronized(prefsLock) {
            loadFromPrefs(context).filterNot { it.code == code }
                .also { saveToPrefs(context, it) }
        }
        _capsules.value = current
    }

    suspend fun querySongPlayCount(songId: String): Long = withContext(Dispatchers.IO) {
        runCatching { Database.songPlayCount(songId).toLong() }.getOrDefault(0L)
    }

    fun buildShareUrl(code: String): String = "https://a1swaara.vercel.app/capsule/$code"

    fun toFirestoreMap(c: SwaaraTimeCapsule): Map<String, Any?> = mapOf(
        "code" to c.code,
        "songId" to c.songId,
        "songTitle" to c.songTitle,
        "artistName" to c.artistName,
        "artworkUrl" to (c.artworkUrl ?: ""),
        "senderName" to c.senderName,
        "recipientName" to c.recipientName,
        "secretNote" to c.secretNote,
        "unlockType" to c.unlockType.name,
        "unlockTargetValue" to c.unlockTargetValue,
        "createdAtMs" to c.createdAtMs,
        "isOpened" to c.isOpened
    )

    fun fromFirestoreMap(code: String, raw: Map<String, Any?>?): SwaaraTimeCapsule? {
        if (raw.isNullOrEmpty()) return null
        val songId = (raw["songId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val songTitle = (raw["songTitle"] as? String)?.takeIf { it.isNotBlank() } ?: "Unknown Track"
        val artistName = (raw["artistName"] as? String).orEmpty()
        val artworkUrl = (raw["artworkUrl"] as? String)?.takeIf { it.isNotBlank() }
        val senderName = (raw["senderName"] as? String).orEmpty().ifBlank { "Friend" }
        val recipientName = (raw["recipientName"] as? String).orEmpty().ifBlank { "You" }
        val secretNote = (raw["secretNote"] as? String).orEmpty()
        val unlockType = runCatching {
            CapsuleUnlockType.valueOf((raw["unlockType"] as? String) ?: "DATE_TIME")
        }.getOrDefault(CapsuleUnlockType.DATE_TIME)
        val unlockTarget = (raw["unlockTargetValue"] as? Number)?.toLong() ?: System.currentTimeMillis()
        val created = (raw["createdAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
        val isOpened = (raw["isOpened"] as? Boolean) ?: false
        return SwaaraTimeCapsule(
            code = code,
            songId = songId,
            songTitle = songTitle,
            artistName = artistName,
            artworkUrl = artworkUrl,
            senderName = senderName,
            recipientName = recipientName,
            secretNote = secretNote,
            unlockType = unlockType,
            unlockTargetValue = unlockTarget,
            createdAtMs = created,
            isOpened = isOpened
        )
    }

    private fun upsertLocalCapsule(context: Context, capsule: SwaaraTimeCapsule) {
        val current = synchronized(prefsLock) {
            val list = loadFromPrefs(context).toMutableList()
            val idx = list.indexOfFirst { it.code.equals(capsule.code, ignoreCase = true) }
            if (idx >= 0) list[idx] = capsule else list.add(0, capsule)
            saveToPrefs(context, list)
            list
        }
        _capsules.value = current
    }

    private fun loadFromPrefs(context: Context): List<SwaaraTimeCapsule> {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_CAPSULES_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(fromJson(obj))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveToPrefs(context: Context, list: List<SwaaraTimeCapsule>) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CAPSULES_JSON, arr.toString())
            .apply()
    }

    fun toJson(c: SwaaraTimeCapsule): JSONObject = JSONObject().apply {
        put("code", c.code)
        put("songId", c.songId)
        put("songTitle", c.songTitle)
        put("artistName", c.artistName)
        put("artworkUrl", c.artworkUrl ?: JSONObject.NULL)
        put("senderName", c.senderName)
        put("recipientName", c.recipientName)
        put("secretNote", c.secretNote)
        put("unlockType", c.unlockType.name)
        put("unlockTargetValue", c.unlockTargetValue)
        put("createdAtMs", c.createdAtMs)
        put("openedAtMs", c.openedAtMs ?: JSONObject.NULL)
        put("isOpened", c.isOpened)
    }

    fun fromJson(obj: JSONObject): SwaaraTimeCapsule = SwaaraTimeCapsule(
        code = obj.optString("code"),
        songId = obj.optString("songId"),
        songTitle = obj.optString("songTitle"),
        artistName = obj.optString("artistName"),
        artworkUrl = obj.optString("artworkUrl").takeIf { it.isNotBlank() && it != "null" },
        senderName = obj.optString("senderName", "You"),
        recipientName = obj.optString("recipientName", "Friend"),
        secretNote = obj.optString("secretNote"),
        unlockType = runCatching {
            CapsuleUnlockType.valueOf(obj.optString("unlockType", "DATE_TIME"))
        }.getOrDefault(CapsuleUnlockType.DATE_TIME),
        unlockTargetValue = obj.optLong("unlockTargetValue", 0L),
        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
        openedAtMs = if (obj.isNull("openedAtMs")) null else obj.optLong("openedAtMs"),
        isOpened = obj.optBoolean("isOpened", false)
    )
}
