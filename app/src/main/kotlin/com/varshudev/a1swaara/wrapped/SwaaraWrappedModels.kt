package com.varshudev.a1swaara.wrapped

import androidx.compose.runtime.Immutable

/** Time/audience modes available in Swaara Wrap. */
enum class WrappedTimeframe(val label: String) {
    CURRENT_YEAR("2026 Wrap"),
    COMMUNITY_GLOBAL("Swaara Global"),
    ALL_TIME("All-Time")
}

/** Switchable editorial color editions for Slide 7 & exported PNG Share Cards. */
enum class WrappedPosterEdition(
    val title: String,
    val bgTopHex: Long,
    val bgBottomHex: Long,
    val wave1Hex: Long,
    val wave2Hex: Long,
    val textHex: Long,
    val subTextHex: Long,
    val chipBgHex: Long,
    val chipTextHex: Long,
    val isLightSurface: Boolean
) {
    ELECTRIC_WAVE(
        title = "Electric Wave",
        bgTopHex = 0xFFD6FF38,
        bgBottomHex = 0xFFA5FF4F,
        wave1Hex = 0xFF8B35FF,
        wave2Hex = 0xFF111114,
        textHex = 0xFF111114,
        subTextHex = 0xFF2F380C,
        chipBgHex = 0xFF111114,
        chipTextHex = 0xFFD6FF38,
        isLightSurface = true
    ),
    COBALT_PRISM(
        title = "Cobalt Prism",
        bgTopHex = 0xFF182BFF,
        bgBottomHex = 0xFF4B1EFF,
        wave1Hex = 0xFFFF4D79,
        wave2Hex = 0xFFD6FF38,
        textHex = 0xFFFFFFFF,
        subTextHex = 0xFFD4DCFF,
        chipBgHex = 0xFFFF4D79,
        chipTextHex = 0xFFFFFFFF,
        isLightSurface = false
    ),
    SILK_CREAM(
        title = "Silk Cream",
        bgTopHex = 0xFFFFF4E6,
        bgBottomHex = 0xFFFFE5CB,
        wave1Hex = 0xFFFF5A26,
        wave2Hex = 0xFF1F3BFF,
        textHex = 0xFF121216,
        subTextHex = 0xFF5E554B,
        chipBgHex = 0xFF121216,
        chipTextHex = 0xFFFFF4E6,
        isLightSurface = true
    ),
    NEON_AURORA(
        title = "Neon Aurora",
        bgTopHex = 0xFF0B0B12,
        bgBottomHex = 0xFF190B26,
        wave1Hex = 0xFFFF2DAA,
        wave2Hex = 0xFF20CFFF,
        textHex = 0xFFFFFFFF,
        subTextHex = 0xFFB8B8CE,
        chipBgHex = 0xFFFF2DAA,
        chipTextHex = 0xFFFFFFFF,
        isLightSurface = false
    )
}

/** Room projection joining SongArtistMap and Artist for fast Wrap aggregation. */
data class SongArtistJoined(
    val songId: String,
    val artistId: String,
    val artistName: String?,
    val artistThumbnailUrl: String?
)

@Immutable
data class WrappedSongStat(
    val songId: String,
    val title: String,
    val artistName: String,
    val playTimeMs: Long,
    val playCount: Int,
    val thumbnailUrl: String?
)

@Immutable
data class WrappedArtistStat(
    val artistId: String,
    val name: String,
    val playTimeMs: Long,
    val playCount: Int,
    val thumbnailUrl: String?
)

@Immutable
data class WrappedPersona(
    val title: String,
    val tagline: String,
    val footerNote: String
)

@Immutable
data class WrappedRoastReceipt(
    val badge: String,
    val title: String,
    val roast: String
)

@Immutable
data class WrappedRoastReport(
    val stampLabel: String,
    val headline: String,
    val verdict: String,
    val obsessionScorePct: Int,
    val funnyComparison: String,
    val receipts: List<WrappedRoastReceipt>,
    val altRoasts: List<String>
)

enum class WrappedMemeMood(val label: String) {
    ALL("All"),
    ROAST("Roast"),
    FUNNY("Funny"),
    SAD("Sad")
}

enum class WrappedMemeCardStyle(val label: String) {
    WRAPPED_CLASH("Wrapped"),
    VIRAL_POST("Post"),
    CINEMA_DARK("Cinema")
}

enum class WrappedMemeSourceMode {
    TEMPLATE,
    CURRENT_COVER,
    CUSTOM_PHOTO
}

@Immutable
data class WrappedFunnyAward(
    val tag: String,
    val awardTitle: String,
    val subtitle: String
)

@Immutable
data class WrappedFunnyReport(
    val badgeLabel: String,
    val headline: String,
    val punchline: String,
    val awards: List<WrappedFunnyAward>,
    val altPunchlines: List<String>
)

@Immutable
data class WrappedSadReport(
    val badgeLabel: String,
    val headline: String,
    val confession: String,
    val sadMeterPct: Int,
    val lateNightWindow: String,
    val comfortTrackTitle: String,
    val comfortArtistName: String,
    val comfortTrackArtUrl: String?,
    val altConfessions: List<String>
)

@Immutable
data class WrappedIndianMemeTemplate(
    val id: String,
    val title: String,
    val originShow: String,
    val mood: WrappedMemeMood,
    val drawableName: String,
    val topCaption: String,
    val bottomCaption: String,
    val altCaptions: List<Pair<String, String>>
)

@Immutable
data class SwaaraWrappedSummary(
    val timeframe: WrappedTimeframe,
    val year: Int,
    val isCommunityFallback: Boolean,
    val hasPersonalHistory: Boolean,
    val listenerName: String,
    val listenerAvatarUrl: String?,
    val totalMinutes: Long,
    val totalHours: Int,
    val uniqueSongsCount: Int,
    val totalPlaysCount: Long,
    val streakDays: Int,
    val peakHour24: Int,
    val peakHourLabel: String,
    val topArtists: List<WrappedArtistStat>,
    val topSongs: List<WrappedSongStat>,
    val topArtistFanBadge: String,
    val hiResOrMaxPercentage: Int,
    val persona: WrappedPersona,
    val roastReport: WrappedRoastReport,
    val funnyReport: WrappedFunnyReport = WrappedFunnyReport("", "", "", emptyList(), emptyList()),
    val sadReport: WrappedSadReport = WrappedSadReport("", "", "", 50, "", "", "", null, emptyList()),
    val memeTemplates: List<WrappedIndianMemeTemplate> = emptyList()
)
