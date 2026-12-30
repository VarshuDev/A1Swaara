package com.varshudev.a1swaara.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.media.AudioManager
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.core.content.getSystemService
import androidx.media3.common.MediaItem
import com.varshudev.a1swaara.MainActivity
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.preferences.PlayerPreferences
import kotlin.math.roundToInt

/**
 * Coordinates updates and interaction intents across all 4 A1 Swaara home-screen widgets
 * modeled on the Figma Media Player Widget Row 1 set:
 * Cover (2x2 BG Cover), Mini (2x2 Red), Compact (4x2 Medium), and Studio (4x3 Large).
 */
object SwaaraWidgetManager {
    const val WIDGET_ACTION_PREFIX = "com.varshudev.a1swaara.widget."
    const val ACTION_PLAY_PAUSE = "${WIDGET_ACTION_PREFIX}PLAY_PAUSE"
    const val ACTION_NEXT = "${WIDGET_ACTION_PREFIX}NEXT"
    const val ACTION_PREV = "${WIDGET_ACTION_PREFIX}PREV"
    const val ACTION_LIKE = "${WIDGET_ACTION_PREFIX}LIKE"
    const val ACTION_SHUFFLE = "${WIDGET_ACTION_PREFIX}SHUFFLE"
    const val ACTION_REPEAT = "${WIDGET_ACTION_PREFIX}REPEAT"
    const val ACTION_VOL_DOWN = "${WIDGET_ACTION_PREFIX}VOL_DOWN"
    const val ACTION_VOL_UP = "${WIDGET_ACTION_PREFIX}VOL_UP"

    private const val PROGRESS_MAX = 1000
    private const val ART_CACHE_MAX_PX = 256
    private const val SMALL_ART_CACHE_MAX_PX = 128

    var lastTitle: String = "A1 Swaara"
    var lastArtist: String = "Studio Audio"
    var lastIsPlaying: Boolean = false
    var lastIsLiked: Boolean = false
    var lastArtwork: Bitmap? = null
    var lastPositionMs: Long = 0L
    var lastDurationMs: Long = 0L

    private var cachedSourceArtwork: Bitmap? = null
    private var cachedCompactArt: Bitmap? = null
    private var cachedStudioArt: Bitmap? = null
    private var cachedBlurredBg: Bitmap? = null

    private val providerClasses = listOf(
        SwaaraStudioWidgetProvider::class.java,
        SwaaraCompactWidgetProvider::class.java,
        SwaaraCoverWidgetProvider::class.java,
        SwaaraSmallRedWidgetProvider::class.java
    )

    fun hasActiveWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return providerClasses.any { provider ->
            manager.getAppWidgetIds(ComponentName(context, provider))?.isNotEmpty() == true
        }
    }

    fun refreshWidgetsFromState(context: Context) {
        updateAllPinnedWidgets(context)
    }

    fun updateWidgets(
        context: Context,
        mediaItem: MediaItem?,
        isPlaying: Boolean,
        isLiked: Boolean,
        artwork: Bitmap?,
        positionMs: Long = lastPositionMs,
        durationMs: Long = lastDurationMs
    ) {
        val title = mediaItem?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() } ?: "A1 Swaara"
        val artist = mediaItem?.mediaMetadata?.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Studio Audio"

        lastTitle = title
        lastArtist = artist
        lastIsPlaying = isPlaying
        lastIsLiked = isLiked
        lastArtwork = artwork
        lastPositionMs = positionMs.coerceAtLeast(0L)
        lastDurationMs = durationMs.coerceAtLeast(0L)

        refreshArtworkCache(context, artwork)
        updateAllPinnedWidgets(context)
    }

    private fun updateAllPinnedWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val progress = computeProgress(lastPositionMs, lastDurationMs)
        val elapsedText = formatElapsedTime(lastPositionMs)
        val remainingText = formatRemainingTime(lastPositionMs, lastDurationMs)

        updateProviderWidgets(context, manager, SwaaraStudioWidgetProvider::class.java) {
            buildStudioRemoteViews(context, progress, elapsedText, remainingText)
        }
        updateProviderWidgets(context, manager, SwaaraCompactWidgetProvider::class.java) {
            buildCompactRemoteViews(context, progress, elapsedText, remainingText)
        }
        updateProviderWidgets(context, manager, SwaaraCoverWidgetProvider::class.java) {
            buildCoverRemoteViews(context, progress)
        }
        updateProviderWidgets(context, manager, SwaaraSmallRedWidgetProvider::class.java) {
            buildSmallRedRemoteViews(context, progress)
        }
    }

    private inline fun updateProviderWidgets(
        context: Context,
        manager: AppWidgetManager,
        providerClass: Class<*>,
        buildViews: () -> RemoteViews
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, providerClass))
        if (ids == null || ids.isEmpty()) return
        val views = buildViews()
        for (widgetId in ids) {
            manager.updateAppWidget(widgetId, views)
        }
    }

    private fun refreshArtworkCache(context: Context, artwork: Bitmap?) {
        if (artwork == null) {
            cachedSourceArtwork = null
            cachedCompactArt = null
            cachedStudioArt = null
            cachedBlurredBg = null
            return
        }
        if (artwork === cachedSourceArtwork && cachedStudioArt != null) return

        cachedSourceArtwork = artwork
        cachedCompactArt = createRoundedBitmap(context, artwork, 8f, SMALL_ART_CACHE_MAX_PX)
        cachedStudioArt = createRoundedBitmap(context, artwork, 12f, ART_CACHE_MAX_PX)
        cachedBlurredBg = createBlurredRoundedBitmap(context, artwork, 21f)
    }

    private fun buildCoverRemoteViews(context: Context, progress: Int): RemoteViews {
        val views = buildSmallSharedRemoteViews(
            context = context,
            layoutResId = R.layout.swaara_widget_cover,
            infoContainerId = R.id.widget_cover_info_container,
            titleViewId = R.id.widget_cover_title,
            artistViewId = R.id.widget_cover_artist,
            prevViewId = R.id.widget_cover_prev,
            playPauseViewId = R.id.widget_cover_play_pause,
            nextViewId = R.id.widget_cover_next,
            progressViewId = R.id.widget_cover_progress,
            progress = progress,
            requestOffset = 300
        )

        val blurred = cachedBlurredBg
        if (blurred != null) {
            views.setImageViewBitmap(R.id.widget_cover_bg, blurred)
        } else {
            views.setImageViewBitmap(R.id.widget_cover_bg, null)
        }
        return views
    }

    private fun buildSmallRedRemoteViews(context: Context, progress: Int): RemoteViews =
        buildSmallSharedRemoteViews(
            context = context,
            layoutResId = R.layout.swaara_widget_small_red,
            infoContainerId = R.id.widget_small_red_info_container,
            titleViewId = R.id.widget_small_red_title,
            artistViewId = R.id.widget_small_red_artist,
            prevViewId = R.id.widget_small_red_prev,
            playPauseViewId = R.id.widget_small_red_play_pause,
            nextViewId = R.id.widget_small_red_next,
            progressViewId = R.id.widget_small_red_progress,
            progress = progress,
            requestOffset = 400
        )

    private fun buildSmallSharedRemoteViews(
        context: Context,
        @LayoutRes layoutResId: Int,
        infoContainerId: Int,
        titleViewId: Int,
        artistViewId: Int,
        prevViewId: Int,
        playPauseViewId: Int,
        nextViewId: Int,
        progressViewId: Int,
        progress: Int,
        requestOffset: Int
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutResId)
        views.setTextViewText(titleViewId, lastTitle)
        views.setTextViewText(artistViewId, lastArtist)
        views.setImageViewResource(
            playPauseViewId,
            if (lastIsPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        )
        views.setProgressBar(progressViewId, PROGRESS_MAX, progress, false)

        val launchIntent = createOpenAppPendingIntent(context, requestOffset)
        views.setOnClickPendingIntent(infoContainerId, launchIntent)
        views.setOnClickPendingIntent(playPauseViewId, getBroadcastPendingIntent(context, ACTION_PLAY_PAUSE, requestOffset + 1))
        views.setOnClickPendingIntent(prevViewId, getBroadcastPendingIntent(context, ACTION_PREV, requestOffset + 2))
        views.setOnClickPendingIntent(nextViewId, getBroadcastPendingIntent(context, ACTION_NEXT, requestOffset + 3))
        return views
    }

    private fun buildCompactRemoteViews(
        context: Context,
        progress: Int,
        elapsedText: String,
        remainingText: String
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.swaara_widget_compact)
        views.setTextViewText(R.id.widget_compact_title, lastTitle)
        views.setTextViewText(R.id.widget_compact_artist, lastArtist)
        views.setTextViewText(R.id.widget_compact_elapsed, elapsedText)
        views.setTextViewText(R.id.widget_compact_remaining, remainingText)
        views.setProgressBar(R.id.widget_compact_progress, PROGRESS_MAX, progress, false)
        views.setImageViewResource(
            R.id.widget_compact_play_pause,
            if (lastIsPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        )
        views.setImageViewResource(
            R.id.widget_compact_wave,
            if (lastIsPlaying) R.drawable.ic_widget_wave_active else R.drawable.ic_widget_wave
        )

        val rounded = cachedCompactArt
        if (rounded != null) {
            views.setImageViewBitmap(R.id.widget_compact_art, rounded)
        } else {
            views.setImageViewResource(R.id.widget_compact_art, R.drawable.app_icon)
        }

        val openAppIntent = createOpenAppPendingIntent(context, 1)
        views.setOnClickPendingIntent(R.id.widget_compact_art, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_compact_info_container, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_compact_output, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_compact_queue, openAppIntent)

        views.setOnClickPendingIntent(R.id.widget_compact_play_pause, getBroadcastPendingIntent(context, ACTION_PLAY_PAUSE, 201))
        views.setOnClickPendingIntent(R.id.widget_compact_prev, getBroadcastPendingIntent(context, ACTION_PREV, 202))
        views.setOnClickPendingIntent(R.id.widget_compact_next, getBroadcastPendingIntent(context, ACTION_NEXT, 203))
        return views
    }

    private fun buildStudioRemoteViews(
        context: Context,
        progress: Int,
        elapsedText: String,
        remainingText: String
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.swaara_widget_studio)
        views.setTextViewText(R.id.widget_studio_title, lastTitle)
        views.setTextViewText(R.id.widget_studio_artist, lastArtist)
        views.setTextViewText(R.id.widget_studio_elapsed, elapsedText)
        views.setTextViewText(R.id.widget_studio_remaining, remainingText)
        views.setProgressBar(R.id.widget_studio_progress, PROGRESS_MAX, progress, false)
        views.setProgressBar(R.id.widget_studio_volume_bar, 100, getMusicVolumePercent(context), false)

        views.setImageViewResource(
            R.id.widget_studio_play_pause,
            if (lastIsPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        )
        views.setImageViewResource(
            R.id.widget_studio_like,
            if (lastIsLiked) R.drawable.ic_widget_star_filled else R.drawable.ic_widget_star_outline
        )
        views.setImageViewResource(
            R.id.widget_studio_repeat,
            if (PlayerPreferences.trackLoopEnabled) R.drawable.ic_widget_repeat_one else R.drawable.ic_widget_repeat
        )
        views.setInt(
            R.id.widget_studio_repeat,
            "setImageAlpha",
            if (PlayerPreferences.trackLoopEnabled || PlayerPreferences.queueLoopEnabled) 255 else 155
        )
        views.setImageViewResource(
            R.id.widget_studio_wave,
            if (lastIsPlaying) R.drawable.ic_widget_wave_active else R.drawable.ic_widget_wave
        )

        val rounded = cachedStudioArt
        if (rounded != null) {
            views.setImageViewBitmap(R.id.widget_studio_art, rounded)
        } else {
            views.setImageViewResource(R.id.widget_studio_art, R.drawable.app_icon)
        }

        val openAppIntent = createOpenAppPendingIntent(context, 0)
        views.setOnClickPendingIntent(R.id.widget_studio_art, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_studio_info_container, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_studio_more, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_studio_output, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_studio_queue, openAppIntent)

        views.setOnClickPendingIntent(R.id.widget_studio_play_pause, getBroadcastPendingIntent(context, ACTION_PLAY_PAUSE, 101))
        views.setOnClickPendingIntent(R.id.widget_studio_prev, getBroadcastPendingIntent(context, ACTION_PREV, 102))
        views.setOnClickPendingIntent(R.id.widget_studio_next, getBroadcastPendingIntent(context, ACTION_NEXT, 103))
        views.setOnClickPendingIntent(R.id.widget_studio_like, getBroadcastPendingIntent(context, ACTION_LIKE, 104))
        views.setOnClickPendingIntent(R.id.widget_studio_shuffle, getBroadcastPendingIntent(context, ACTION_SHUFFLE, 105))
        views.setOnClickPendingIntent(R.id.widget_studio_repeat, getBroadcastPendingIntent(context, ACTION_REPEAT, 106))
        views.setOnClickPendingIntent(R.id.widget_studio_vol_down, getBroadcastPendingIntent(context, ACTION_VOL_DOWN, 107))
        views.setOnClickPendingIntent(R.id.widget_studio_vol_up, getBroadcastPendingIntent(context, ACTION_VOL_UP, 108))
        return views
    }

    fun handleWidgetAction(context: Context, action: String) {
        when (action) {
            ACTION_PLAY_PAUSE -> {
                val broadcastAction = if (lastIsPlaying) "com.varshudev.a1swaara.pause" else "com.varshudev.a1swaara.play"
                context.sendBroadcast(Intent(broadcastAction).setPackage(context.packageName))
            }
            ACTION_NEXT -> context.sendBroadcast(Intent("com.varshudev.a1swaara.next").setPackage(context.packageName))
            ACTION_PREV -> context.sendBroadcast(Intent("com.varshudev.a1swaara.previous").setPackage(context.packageName))
            ACTION_LIKE -> context.sendBroadcast(Intent("com.varshudev.a1swaara.like").setPackage(context.packageName))
            ACTION_SHUFFLE -> context.sendBroadcast(Intent("com.varshudev.a1swaara.shuffle").setPackage(context.packageName))
            ACTION_REPEAT -> {
                cycleRepeatMode()
                refreshWidgetsFromState(context)
            }
            ACTION_VOL_DOWN -> adjustMusicVolume(context, AudioManager.ADJUST_LOWER)
            ACTION_VOL_UP -> adjustMusicVolume(context, AudioManager.ADJUST_RAISE)
        }
    }

    private fun cycleRepeatMode() {
        when {
            PlayerPreferences.trackLoopEnabled -> {
                PlayerPreferences.trackLoopEnabled = false
                PlayerPreferences.queueLoopEnabled = false
            }
            PlayerPreferences.queueLoopEnabled -> {
                PlayerPreferences.queueLoopEnabled = false
                PlayerPreferences.trackLoopEnabled = true
            }
            else -> {
                PlayerPreferences.queueLoopEnabled = true
                PlayerPreferences.trackLoopEnabled = false
            }
        }
    }

    private fun adjustMusicVolume(context: Context, direction: Int) {
        runCatching {
            val audioManager = context.getSystemService<AudioManager>() ?: return
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0)
            refreshWidgetsFromState(context)
        }
    }

    private fun getMusicVolumePercent(context: Context): Int {
        val audioManager = context.getSystemService<AudioManager>() ?: return 50
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        return ((current * 100f) / max).roundToInt().coerceIn(0, 100)
    }

    private fun createOpenAppPendingIntent(context: Context, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun getBroadcastPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, SwaaraStudioWidgetProvider::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createRoundedBitmap(
        context: Context,
        src: Bitmap,
        radiusDp: Float,
        maxDimensionPx: Int
    ): Bitmap? {
        if (src.width <= 0 || src.height <= 0) return null
        val targetSize = maxDimensionPx.coerceAtMost(maxOf(src.width, src.height)).coerceAtLeast(48)
        val scaled = if (src.width != targetSize || src.height != targetSize) {
            Bitmap.createScaledBitmap(src, targetSize, targetSize, true)
        } else {
            src
        }
        val radiusPx = if (radiusDp >= 20f) {
            targetSize * (radiusDp / 158f)
        } else {
            radiusDp * context.resources.displayMetrics.density * (targetSize / 120f).coerceIn(0.8f, 1.5f)
        }
        val output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = Rect(0, 0, targetSize, targetSize)
        canvas.drawRoundRect(RectF(rect), radiusPx, radiusPx, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(scaled, rect, rect, paint)
        return output
    }

    private fun createBlurredRoundedBitmap(context: Context, src: Bitmap, radiusDp: Float): Bitmap? {
        if (src.width <= 0 || src.height <= 0) return null
        val smallSize = 72
        val downscaled = Bitmap.createScaledBitmap(src, smallSize, smallSize, true)
        val pixels = IntArray(smallSize * smallSize)
        downscaled.getPixels(pixels, 0, smallSize, 0, 0, smallSize, smallSize)
        fastBoxBlur(pixels, smallSize, smallSize, radius = 5, passes = 2)
        val blurredSmall = Bitmap.createBitmap(smallSize, smallSize, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, smallSize, 0, 0, smallSize, smallSize)
        }
        return createRoundedBitmap(context, blurredSmall, radiusDp, ART_CACHE_MAX_PX)
    }

    private fun fastBoxBlur(pixels: IntArray, width: Int, height: Int, radius: Int, passes: Int) {
        val temp = IntArray(pixels.size)
        val window = radius * 2 + 1
        repeat(passes) {
            // Horizontal pass
            for (y in 0 until height) {
                val rowOffset = y * width
                for (x in 0 until width) {
                    var r = 0
                    var g = 0
                    var b = 0
                    for (dx in -radius..radius) {
                        val sx = (x + dx).coerceIn(0, width - 1)
                        val c = pixels[rowOffset + sx]
                        r += (c shr 16) and 0xFF
                        g += (c shr 8) and 0xFF
                        b += c and 0xFF
                    }
                    temp[rowOffset + x] = (0xFF shl 24) or ((r / window) shl 16) or ((g / window) shl 8) or (b / window)
                }
            }
            // Vertical pass
            for (x in 0 until width) {
                for (y in 0 until height) {
                    var r = 0
                    var g = 0
                    var b = 0
                    for (dy in -radius..radius) {
                        val sy = (y + dy).coerceIn(0, height - 1)
                        val c = temp[sy * width + x]
                        r += (c shr 16) and 0xFF
                        g += (c shr 8) and 0xFF
                        b += c and 0xFF
                    }
                    pixels[y * width + x] = (0xFF shl 24) or ((r / window) shl 16) or ((g / window) shl 8) or (b / window)
                }
            }
        }
    }

    internal fun computeProgress(positionMs: Long, durationMs: Long): Int {
        if (durationMs <= 0L) return 0
        return ((positionMs.coerceIn(0L, durationMs) * PROGRESS_MAX) / durationMs).toInt().coerceIn(0, PROGRESS_MAX)
    }

    internal fun formatElapsedTime(positionMs: Long): String {
        val totalSeconds = (positionMs / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "$minutes:${seconds.toString().padStart(2, '0')}"
    }

    internal fun formatRemainingTime(positionMs: Long, durationMs: Long): String {
        if (durationMs <= 0L) return "-0:00"
        val remainingSeconds = ((durationMs - positionMs).coerceAtLeast(0L)) / 1000L
        val minutes = remainingSeconds / 60L
        val seconds = remainingSeconds % 60L
        return "-$minutes:${seconds.toString().padStart(2, '0')}"
    }
}
