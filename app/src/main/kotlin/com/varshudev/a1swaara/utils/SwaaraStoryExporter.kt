package com.varshudev.a1swaara.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import androidx.core.content.FileProvider
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.service.PlayerService
import com.varshudev.a1swaara.wrapped.SwaaraWrappedSummary
import com.varshudev.a1swaara.wrapped.WrappedIndianMemeTemplate
import com.varshudev.a1swaara.wrapped.WrappedMemeCardStyle
import com.varshudev.a1swaara.wrapped.WrappedMemeMood
import com.varshudev.a1swaara.wrapped.WrappedPosterEdition
import app.a1swaara.providers.lrclib.LrcParser
import app.a1swaara.providers.lrclib.toLrcFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.nio.ByteBuffer

enum class StoryArtDirection(val id: String, val chipLabel: String, val accentInt: Int) {
    CELLULOID("noir", "01 · CELLULOID", 0xFFDFA75D.toInt()),
    PAPER_SLEEVE("press", "02 · PAPER SLEEVE", 0xFFB63E32.toInt()),
    SIDE_B("tape", "03 · SIDE B", 0xFFD3B64F.toInt())
}

data class SyncedLyricLine(
    val timeMs: Long,
    val text: String
)

object SwaaraStoryExporter {
    private const val TAG = "SwaaraStoryExporter"
    const val WEB_SHARE_BASE = "https://youtube.com/watch?v="
    private const val INSTAGRAM_PACKAGE = "com.instagram.android"
    private const val ACTION_INSTAGRAM_STORY = "com.instagram.share.ADD_TO_STORY"

    fun isInstagramInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(INSTAGRAM_PACKAGE, 0)
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** Loads artwork bitmap asynchronously from URL, content URI, or cache with software config */
    suspend fun loadArtworkBitmap(context: Context, artworkUrl: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (artworkUrl.isNullOrBlank()) return@withContext null
        try {
            val imageLoader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(artworkUrl)
                .allowHardware(false)
                .build()
            val result = imageLoader.execute(request)
            if (result is SuccessResult) {
                val bmp = result.image.toBitmap()
                return@withContext ensureSoftwareBitmap(bmp)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Coil failed to load artwork, trying fallback", e)
        }

        if (artworkUrl.startsWith("content://") || artworkUrl.startsWith("file://")) {
            try {
                context.contentResolver.openInputStream(android.net.Uri.parse(artworkUrl))?.use { input ->
                    val bmp = BitmapFactory.decodeStream(input)
                    if (bmp != null) return@withContext ensureSoftwareBitmap(bmp)
                }
            } catch (e: Exception) {
                Log.e(TAG, "ContentResolver failed to load image URI", e)
            }
            return@withContext null
        }

        try {
            val url = URL(artworkUrl)
            val connection = url.openConnection().apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            connection.getInputStream().use { input ->
                val bmp = BitmapFactory.decodeStream(input)
                if (bmp != null) return@withContext ensureSoftwareBitmap(bmp)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Direct stream failed to load artwork", e)
        }
        null
    }

    private fun ensureSoftwareBitmap(bitmap: Bitmap): Bitmap {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }
    }

    /** Creates a rounded corner bitmap safely with software canvas */
    private fun getRoundedCornerBitmap(rawBitmap: Bitmap, cornerRadius: Float): Bitmap {
        val bitmap = ensureSoftwareBitmap(rawBitmap)
        val output = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = Rect(0, 0, bitmap.width, bitmap.height)
        val rectF = RectF(rect)

        canvas.drawRoundRect(rectF, cornerRadius, cornerRadius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(bitmap, rect, rect, paint)
        return output
    }

    fun parseSyncedLyrics(rawSynced: String?): List<SyncedLyricLine> {
        if (rawSynced.isNullOrBlank()) return emptyList()
        val lrc = runCatching { LrcParser.parse(rawSynced)?.toLrcFile() }.getOrNull() ?: return emptyList()
        return lrc.lines
            .entries
            .sortedBy { it.key }
            .mapNotNull { (ms, text) ->
                val clean = text.trim()
                if (clean.isEmpty()) null else SyncedLyricLine(ms, clean)
            }
    }

    fun resolveLyricAtTime(lines: List<SyncedLyricLine>, timeMs: Long): SyncedLyricLine? {
        if (lines.isEmpty()) return null
        var best: SyncedLyricLine? = null
        for (line in lines) {
            if (line.timeMs <= timeMs) best = line else break
        }
        return best ?: lines.firstOrNull()
    }

    fun extractDominantGlowColor(rawBitmap: Bitmap?): Int {
        if (rawBitmap == null || rawBitmap.isRecycled) return 0xFFB7692F.toInt()
        val sample = Bitmap.createScaledBitmap(ensureSoftwareBitmap(rawBitmap), 24, 24, true)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        for (y in 0 until sample.height step 2) {
            for (x in 0 until sample.width step 2) {
                val p = sample.getPixel(x, y)
                if (Color.alpha(p) < 100) continue
                val r = Color.red(p)
                val g = Color.green(p)
                val b = Color.blue(p)
                if (maxOf(r, g, b) > 246 && minOf(r, g, b) > 228) continue
                rSum += r
                gSum += g
                bSum += b
                count++
            }
        }
        if (sample !== rawBitmap) sample.recycle()
        return if (count > 0L) {
            Color.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
        } else {
            0xFFB7692F.toInt()
        }
    }

    private fun formatSecLabel(seconds: Int): String {
        val m = seconds / 60
        val s = seconds % 60
        return String.format("%d:%02d", m, s)
    }

    private suspend fun renderEditorialStoryBackdrop(
        context: Context,
        canvas: Canvas,
        width: Int,
        height: Int,
        title: String,
        artist: String,
        artworkUrl: String?,
        artDirection: StoryArtDirection,
        dspLabel: String,
        snippetStartSec: Float,
        durationSeconds: Int
    ) {
        val rawArtwork = loadArtworkBitmap(context, artworkUrl)
        val glowColor = extractDominantGlowColor(rawArtwork)
        val w = width.toFloat()
        val h = height.toFloat()

        when (artDirection) {
            StoryArtDirection.CELLULOID -> {
                // Warm ink-black background + artwork-sampled glow wash
                canvas.drawColor(0xFF171610.toInt())
                if (rawArtwork != null) {
                    val cropSize = minOf(rawArtwork.width, rawArtwork.height)
                    val srcRect = Rect(
                        (rawArtwork.width - cropSize) / 2,
                        (rawArtwork.height - cropSize) / 2,
                        (rawArtwork.width + cropSize) / 2,
                        (rawArtwork.height + cropSize) / 2
                    )
                    // Full-bleed cover with quiet saturation & top-to-bottom dark gradient scrim
                    val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.86f) })
                    }
                    canvas.drawBitmap(rawArtwork, srcRect, RectF(0f, 0f, w, h * 0.78f), photoPaint)
                }

                // Tucked vinyl disc peeking on upper-right edge
                val vinylCx = w * 1.02f
                val vinylCy = h * 0.31f
                val vinylRadius = w * 0.28f
                val vinylPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1A1813.toInt() }
                canvas.drawCircle(vinylCx, vinylCy, vinylRadius, vinylPaint)
                val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                    color = 0x33FFFFFF.toInt()
                }
                canvas.drawCircle(vinylCx, vinylCy, vinylRadius * 0.72f, groovePaint)
                val hubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDFA75D.toInt() }
                canvas.drawCircle(vinylCx, vinylCy, vinylRadius * 0.32f, hubPaint)

                // Dark scrim + dominant artwork radial glow
                val scrimPaint = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, h,
                        intArrayOf(0x18110F0C.toInt(), 0x45110F0C.toInt(), 0xCC110F0C.toInt(), 0xFF110F0C.toInt()),
                        floatArrayOf(0f, 0.35f, 0.68f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, scrimPaint)

                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.85f, h * 0.14f, w * 0.7f,
                        Color.argb(95, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, glowPaint)

                // Top-left brand + timestamp
                val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xE6F4EEDF.toInt()
                    textSize = 20f
                    typeface = Typeface.MONOSPACE
                    isFakeBoldText = true
                }
                canvas.drawText("A1 SWAARA", 44f, 68f, monoPaint)
                monoPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("${formatSecLabel(snippetStartSec.toInt())} · ${durationSeconds}S", w - 44f, 68f, monoPaint)

                // Small vibe/artist badge + bold Serif Title
                val pillText = (if (dspLabel.isNotBlank()) "${artist.uppercase()} · ${dspLabel.uppercase()}" else artist.uppercase()).take(32)
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFF4EFE2.toInt()
                    textSize = 18f
                    typeface = Typeface.MONOSPACE
                    isFakeBoldText = true
                }
                val pillW = pillPaint.measureText(pillText) + 32f
                val pillRect = RectF(44f, h * 0.44f, (44f + pillW).coerceAtMost(w - 44f), h * 0.44f + 40f)
                canvas.drawRoundRect(pillRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x4514120E.toInt() })
                canvas.drawRoundRect(pillRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 1.5f; color = 0x77FFFFFF.toInt()
                })
                canvas.drawText(pillText, 60f, h * 0.44f + 26f, pillPaint)

                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFF4EFE2.toInt()
                    textSize = 68f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                }
                val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, width - 88)
                    .setMaxLines(2)
                    .build()
                canvas.save()
                canvas.translate(44f, h * 0.495f)
                titleLayout.draw(canvas)
                canvas.restore()
            }

            StoryArtDirection.PAPER_SLEEVE -> {
                // Warm archival cream paper
                canvas.drawColor(0xFFF0E5D0.toInt())
                if (rawArtwork != null) {
                    val cropSize = minOf(rawArtwork.width, rawArtwork.height)
                    val srcRect = Rect(
                        (rawArtwork.width - cropSize) / 2,
                        (rawArtwork.height - cropSize) / 2,
                        (rawArtwork.width + cropSize) / 2,
                        (rawArtwork.height + cropSize) / 2
                    )
                    val sepiaPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.76f) })
                    }
                    canvas.drawBitmap(rawArtwork, srcRect, RectF(0f, 0f, w, h * 0.54f), sepiaPaint)
                }
                val fadePaint = Paint().apply {
                    shader = LinearGradient(
                        0f, h * 0.38f, 0f, h * 0.55f,
                        Color.TRANSPARENT,
                        0xFFF0E5D0.toInt(),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, h * 0.38f, w, h * 0.56f, fadePaint)

                val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF241D18.toInt()
                    textSize = 20f
                    typeface = Typeface.MONOSPACE
                    isFakeBoldText = true
                }
                canvas.drawText("A1 SWAARA · PRESS EDITION", 44f, 68f, inkPaint)

                val vermilionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFB63E32.toInt()
                    textSize = 19f
                    typeface = Typeface.MONOSPACE
                    isFakeBoldText = true
                }
                val tag = if (dspLabel.isNotBlank()) "${artist.uppercase()} · ${dspLabel.uppercase()}" else artist.uppercase()
                canvas.drawText(tag.take(36), 44f, h * 0.595f, vermilionPaint)

                val italicTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF241D18.toInt()
                    textSize = 64f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                }
                val layout = StaticLayout.Builder.obtain(title, 0, title.length, italicTitle, width - 88)
                    .setMaxLines(2)
                    .build()
                canvas.save()
                canvas.translate(44f, h * 0.625f)
                layout.draw(canvas)
                canvas.restore()
            }

            StoryArtDirection.SIDE_B -> {
                // Olive hardware + brass label
                canvas.drawColor(0xFF20271E.toInt())
                if (rawArtwork != null) {
                    val cropSize = minOf(rawArtwork.width, rawArtwork.height)
                    val srcRect = Rect(
                        (rawArtwork.width - cropSize) / 2,
                        (rawArtwork.height - cropSize) / 2,
                        (rawArtwork.width + cropSize) / 2,
                        (rawArtwork.height + cropSize) / 2
                    )
                    val artPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 215 }
                    canvas.drawBitmap(rawArtwork, srcRect, RectF(0f, 0f, w, h), artPaint)
                }
                val oliveScrim = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, h,
                        intArrayOf(0x331A1E15.toInt(), 0x551A1E15.toInt(), 0xE6191E16.toInt()),
                        floatArrayOf(0f, 0.42f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, oliveScrim)

                // Skewed cassette sticker badge
                canvas.save()
                canvas.rotate(-4f, 150f, h * 0.34f)
                canvas.drawRect(44f, h * 0.31f, 286f, h * 0.35f, Paint().apply { color = 0xFFD3B64F.toInt() })
                val stickerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF202218.toInt()
                    textSize = 20f
                    typeface = Typeface.MONOSPACE
                    isFakeBoldText = true
                }
                canvas.drawText("SIDE A · ${durationSeconds}S", 58f, h * 0.337f, stickerText)
                canvas.restore()

                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFF1EAD8.toInt()
                    textSize = 64f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                }
                val layout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, width - 88)
                    .setMaxLines(2)
                    .build()
                canvas.save()
                canvas.translate(44f, h * 0.46f)
                layout.draw(canvas)
                canvas.restore()

                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFD3B64F.toInt()
                    textSize = 20f
                    typeface = Typeface.MONOSPACE
                    isFakeBoldText = true
                }
                val tapeMeta = if (dspLabel.isNotBlank()) "${artist.uppercase()} · $dspLabel" else artist.uppercase()
                canvas.drawText(tapeMeta.take(36), 44f, h * 0.61f, subPaint)
            }
        }
        rawArtwork?.recycle()
    }

    private fun drawDynamicStoryOverlay(
        canvas: Canvas,
        width: Int,
        height: Int,
        artDirection: StoryArtDirection,
        lyricText: String?,
        lyricMeta: String,
        progressFrac: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val isPaper = artDirection == StoryArtDirection.PAPER_SLEEVE
        val primaryInk = if (isPaper) 0xFF241D18.toInt() else 0xFFF5EFDF.toInt()
        val metaInk = if (isPaper) 0xFFB63E32.toInt() else 0xFFDFA75D.toInt()

        if (!lyricText.isNullOrBlank()) {
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = metaInk
                textSize = 18f
                typeface = Typeface.MONOSPACE
                isFakeBoldText = true
            }
            canvas.drawText(lyricMeta, 44f, h * 0.72f, metaPaint)

            val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryInk
                textSize = 40f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                if (!isPaper) setShadowLayer(12f, 0f, 3f, 0x99000000.toInt())
            }
            val layout = StaticLayout.Builder.obtain(lyricText, 0, lyricText.length, lyricPaint, width - 88)
                .setMaxLines(3)
                .build()
            canvas.save()
            canvas.translate(44f, h * 0.74f)
            layout.draw(canvas)
            canvas.restore()
        }

        // Minimal bottom hairline progress
        val barTop = h - 46f
        canvas.drawRoundRect(
            RectF(40f, barTop, w - 40f, barTop + 5f),
            3f,
            3f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isPaper) 0x30241D18.toInt() else 0x45FFFFFF.toInt()
            }
        )
        canvas.drawRoundRect(
            RectF(40f, barTop, 40f + (w - 80f) * progressFrac.coerceIn(0f, 1f), barTop + 5f),
            3f,
            3f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = artDirection.accentInt }
        )
    }

    /** Generates the 720x1280 Story Card bitmap using any of the 3 editorial directions */
    suspend fun createStoryCardBitmap(
        context: Context,
        title: String,
        artist: String,
        artworkUrl: String?,
        frameIndex: Int = 0,
        artDirection: StoryArtDirection = StoryArtDirection.CELLULOID,
        dspLabel: String = "",
        lyricLine: String? = null
    ): Bitmap = withContext(Dispatchers.IO) {
        val width = 720
        val height = 1280
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        renderEditorialStoryBackdrop(
            context = context,
            canvas = canvas,
            width = width,
            height = height,
            title = title,
            artist = artist,
            artworkUrl = artworkUrl,
            artDirection = artDirection,
            dspLabel = dspLabel,
            snippetStartSec = 0f,
            durationSeconds = 15
        )
        drawDynamicStoryOverlay(
            canvas = canvas,
            width = width,
            height = height,
            artDirection = artDirection,
            lyricText = lyricLine,
            lyricMeta = "A1 SWAARA · LIVE HOOK",
            progressFrac = 0.65f
        )
        bitmap
    }

    /**
     * Converts ARGB pixel array to YUV420SemiPlanar (NV12) for universal hardware AVC encoders.
     * NV12: Y plane followed by interleaved U and V bytes.
     */
    private fun encodeYUV420SP(yuv420sp: ByteArray, argb: IntArray, width: Int, height: Int) {
        val frameSize = width * height
        var yIndex = 0
        var uvIndex = frameSize
        var aIndex = 0
        for (j in 0 until height) {
            for (i in 0 until width) {
                val rgb = argb[aIndex++]
                val r = (rgb shr 16) and 0xff
                val g = (rgb shr 8) and 0xff
                val b = rgb and 0xff

                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128

                yuv420sp[yIndex++] = (if (y < 0) 0 else if (y > 255) 255 else y).toByte()
                if (j % 2 == 0 && i % 2 == 0) {
                    // NV12 format: U first, then V
                    yuv420sp[uvIndex++] = (if (u < 0) 0 else if (u > 255) 255 else u).toByte()
                    yuv420sp[uvIndex++] = (if (v < 0) 0 else if (v > 255) 255 else v).toByte()
                }
            }
        }
    }

    private class TrackIndices(
        var videoTrackIndex: Int = -1,
        var audioTrackIndex: Int = -1,
        var audioFormat: MediaFormat? = null,
        var muxerStarted: Boolean = false
    )

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        trackIndices: TrackIndices,
        endOfStream: Boolean
    ) {
        val timeoutUs = if (endOfStream) 10000L else 2000L
        while (true) {
            val outputBufferIndex = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
            if (outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (!trackIndices.muxerStarted) {
                    trackIndices.videoTrackIndex = muxer.addTrack(encoder.outputFormat)
                    val aFormat = trackIndices.audioFormat
                    if (aFormat != null && trackIndices.audioTrackIndex < 0) {
                        try {
                            trackIndices.audioTrackIndex = muxer.addTrack(aFormat)
                        } catch (e: Throwable) {
                            Log.w(TAG, "Audio track could not be added to muxer: ${e.message}")
                        }
                    }
                    muxer.start()
                    trackIndices.muxerStarted = true
                }
            } else if (outputBufferIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream) break
            } else if (outputBufferIndex >= 0) {
                val outputBuffer = encoder.getOutputBuffer(outputBufferIndex)
                if (outputBuffer != null && bufferInfo.size > 0 && trackIndices.muxerStarted) {
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        muxer.writeSampleData(trackIndices.videoTrackIndex, outputBuffer, bufferInfo)
                    }
                }
                encoder.releaseOutputBuffer(outputBufferIndex, false)
                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    break
                }
            }
        }
    }

    /** Encodes any 720x1280 backdrop bitmap + animated spectrum bars + optional cached AAC audio into an MP4 Reel. */
    private suspend fun encodeBitmapToMp4Reel(
        context: Context,
        baseBitmap: Bitmap,
        filePrefix: String,
        durationSeconds: Int = 7,
        snippetStartSec: Float = 0f,
        videoId: String? = null,
        eqColorInt: Int = 0xFF20CFFF.toInt(),
        eqCenterYFraction: Float = 0.83f,
        eqAmplitudeScale: Float = 1.0f,
        artDirection: StoryArtDirection? = null,
        lyricLines: List<SyncedLyricLine> = emptyList(),
        onProgress: (Int) -> Unit = {}
    ): File? = withContext(Dispatchers.IO) {
        val width = 720
        val height = 1280
        val fps = 15
        val totalFrames = (durationSeconds * fps).coerceAtLeast(30)
        val bitRate = 2_200_000
        val cachePath = File(context.cacheDir, "stories").apply { mkdirs() }
        val outputFile = File(cachePath, "${filePrefix}_${System.currentTimeMillis()}.mp4")

        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var extractor: MediaExtractor? = null
        var scaledBase: Bitmap? = null
        var frameBitmap: Bitmap? = null
        val trackIndices = TrackIndices()
        val bufferInfo = MediaCodec.BufferInfo()

        try {
            onProgress(10)
            scaledBase = if (baseBitmap.width == width && baseBitmap.height == height) {
                ensureSoftwareBitmap(baseBitmap)
            } else {
                Bitmap.createScaledBitmap(ensureSoftwareBitmap(baseBitmap), width, height, true)
            }

            if (!videoId.isNullOrBlank()) {
                try {
                    val cache = PlayerService.sharedCache(context)
                    val spans = cache.getCachedSpans(videoId)
                    val audioFile = spans.firstOrNull { it.file != null && it.file!!.exists() }?.file
                    if (audioFile != null) {
                        val testExtractor = MediaExtractor().apply {
                            setDataSource(audioFile.absolutePath)
                        }
                        for (i in 0 until testExtractor.trackCount) {
                            val format = testExtractor.getTrackFormat(i)
                            val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                            if (mime.startsWith("audio/") && (mime.contains("mp4a") || mime.contains("aac"))) {
                                trackIndices.audioFormat = format
                                testExtractor.selectTrack(i)
                                extractor = testExtractor
                                break
                            }
                        }
                        if (extractor == null) {
                            testExtractor.release()
                        }
                    }
                } catch (e: Throwable) {
                    Log.w(TAG, "Audio discovery exception: ${e.message}")
                    try { extractor?.release() } catch (_: Throwable) {}
                    extractor = null
                }
            }

            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar)
                setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val frameCanvas = Canvas(frameBitmap)

            val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeCap = Paint.Cap.ROUND
                strokeWidth = 9f
                color = eqColorInt
            }
            val barCount = 11
            val startX = width / 2f - ((barCount - 1) * 26f) / 2f
            val baseHeights = floatArrayOf(22f, 48f, 34f, 70f, 44f, 84f, 46f, 64f, 30f, 52f, 22f)
            val eqCenterY = height * eqCenterYFraction

            val argbPixels = IntArray(width * height)
            val yuvBytes = ByteArray(width * height * 3 / 2)

            val startMs = (snippetStartSec * 1000f).toLong()
            for (frame in 0 until totalFrames) {
                frameCanvas.drawBitmap(scaledBase, 0f, 0f, null)

                if (artDirection != null) {
                    val elapsedMs = (frame * 1000L / fps)
                    val curSongMs = startMs + elapsedMs
                    val curLyric = resolveLyricAtTime(lyricLines, curSongMs)
                    val curSec = (curSongMs / 1000L).toInt()
                    drawDynamicStoryOverlay(
                        canvas = frameCanvas,
                        width = width,
                        height = height,
                        artDirection = artDirection,
                        lyricText = curLyric?.text,
                        lyricMeta = "SYNCED LYRIC · ${formatSecLabel(curSec)}",
                        progressFrac = frame.toFloat() / totalFrames.coerceAtLeast(1)
                    )
                } else {
                    for (idx in 0 until barCount) {
                        val phase = (frame * 0.25f + idx * 0.5f)
                        val scale = (0.35f + 0.65f * kotlin.math.abs(kotlin.math.sin(phase.toDouble()))).toFloat()
                        val barH = baseHeights[idx] * scale * eqAmplitudeScale
                        val x = startX + (idx * 26f)
                        frameCanvas.drawLine(x, eqCenterY - barH / 2f, x, eqCenterY + barH / 2f, eqPaint)
                    }
                }

                frameBitmap.getPixels(argbPixels, 0, width, 0, 0, width, height)
                encodeYUV420SP(yuvBytes, argbPixels, width, height)

                val isLastFrame = (frame == totalFrames - 1)
                val pts = frame * 1_000_000L / fps

                var queued = false
                var retryCount = 0
                while (!queued && retryCount < 50) {
                    val inputBufferIndex = encoder.dequeueInputBuffer(5000)
                    if (inputBufferIndex >= 0) {
                        val inputBuffer = encoder.getInputBuffer(inputBufferIndex)
                        inputBuffer?.clear()
                        inputBuffer?.put(yuvBytes)
                        val flags = if (isLastFrame) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                        encoder.queueInputBuffer(inputBufferIndex, 0, yuvBytes.size, pts, flags)
                        queued = true
                    } else {
                        drainEncoder(encoder, muxer, bufferInfo, trackIndices, false)
                        retryCount++
                    }
                }

                drainEncoder(encoder, muxer, bufferInfo, trackIndices, false)

                if (frame % (fps / 2).coerceAtLeast(1) == 0 || isLastFrame) {
                    val percent = 15 + ((frame.toFloat() / totalFrames) * 75).toInt()
                    onProgress(percent.coerceAtMost(90))
                }
            }

            drainEncoder(encoder, muxer, bufferInfo, trackIndices, true)

            if (extractor != null && trackIndices.audioTrackIndex >= 0 && trackIndices.muxerStarted) {
                onProgress(92)
                try {
                    val startUs = (snippetStartSec * 1_000_000L).toLong()
                    val endUs = ((snippetStartSec + durationSeconds) * 1_000_000L).toLong()
                    extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    val audioBuffer = ByteBuffer.allocate(64 * 1024)
                    val audioBufferInfo = MediaCodec.BufferInfo()
                    var baseAudioPts = -1L

                    while (true) {
                        val sampleSize = extractor.readSampleData(audioBuffer, 0)
                        if (sampleSize < 0) break
                        val sampleTime = extractor.sampleTime
                        if (sampleTime > endUs) break
                        if (sampleTime >= startUs) {
                            if (baseAudioPts < 0) baseAudioPts = sampleTime
                            audioBufferInfo.offset = 0
                            audioBufferInfo.size = sampleSize
                            audioBufferInfo.presentationTimeUs = (sampleTime - baseAudioPts).coerceAtLeast(0L)
                            audioBufferInfo.flags = extractor.sampleFlags
                            muxer.writeSampleData(trackIndices.audioTrackIndex, audioBuffer, audioBufferInfo)
                        }
                        if (!extractor.advance()) break
                    }
                } catch (e: Throwable) {
                    Log.w(TAG, "Audio sample muxing exception: ${e.message}", e)
                }
            }

            onProgress(100)
            return@withContext outputFile
        } catch (e: Throwable) {
            Log.e(TAG, "MediaCodec video generation failed", e)
            return@withContext null
        } finally {
            try {
                if (trackIndices.muxerStarted && muxer != null) {
                    muxer.stop()
                }
            } catch (e: Throwable) {
                Log.w(TAG, "MediaMuxer stop failed: ${e.message}")
            }
            try { muxer?.release() } catch (_: Throwable) {}
            try { encoder?.stop() } catch (_: Throwable) {}
            try { encoder?.release() } catch (_: Throwable) {}
            try { extractor?.release() } catch (_: Throwable) {}
            try {
                if (scaledBase != null && scaledBase !== baseBitmap && !scaledBase.isRecycled) {
                    scaledBase.recycle()
                }
            } catch (_: Throwable) {}
            try { frameBitmap?.recycle() } catch (_: Throwable) {}
        }
    }

    /**
     * Generates a real native MP4 Story Video with 100% crash-proof byte-buffer YUV codec,
     * preloaded artwork, and optional audio track muxing.
     */
    suspend fun generateStoryVideo(
        context: Context,
        title: String,
        artist: String,
        artworkUrl: String?,
        durationSeconds: Int = 15,
        snippetStartSec: Float = 0f,
        videoId: String? = null,
        artDirection: StoryArtDirection = StoryArtDirection.CELLULOID,
        dspLabel: String = "",
        lyricLines: List<SyncedLyricLine> = emptyList(),
        onProgress: (Int) -> Unit = {}
    ): File? = withContext(Dispatchers.IO) {
        val width = 720
        val height = 1280
        var baseBitmap: Bitmap? = null
        try {
            onProgress(5)
            baseBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val baseCanvas = Canvas(baseBitmap)
            renderEditorialStoryBackdrop(
                context = context,
                canvas = baseCanvas,
                width = width,
                height = height,
                title = title,
                artist = artist,
                artworkUrl = artworkUrl,
                artDirection = artDirection,
                dspLabel = dspLabel,
                snippetStartSec = snippetStartSec,
                durationSeconds = durationSeconds
            )

            return@withContext encodeBitmapToMp4Reel(
                context = context,
                baseBitmap = baseBitmap,
                filePrefix = "swaara_story",
                durationSeconds = durationSeconds,
                snippetStartSec = snippetStartSec,
                videoId = videoId,
                eqColorInt = artDirection.accentInt,
                eqCenterYFraction = 0.83f,
                eqAmplitudeScale = 1.0f,
                artDirection = artDirection,
                lyricLines = lyricLines,
                onProgress = onProgress
            )
        } finally {
            try { baseBitmap?.recycle() } catch (_: Throwable) {}
        }
    }

    fun buildSongShareUrl(videoId: String?, title: String = "", artist: String = "", artworkUrl: String? = null): String {
        if (videoId.isNullOrBlank()) return "https://github.com/VarshuDev/A1Swaara_apk"
        return "$WEB_SHARE_BASE$videoId"
    }


    /** Shares Image Story directly via Intent */
    suspend fun shareImageStory(
        context: Context,
        title: String,
        artist: String,
        artworkUrl: String?,
        videoId: String? = null,
        artDirection: StoryArtDirection = StoryArtDirection.CELLULOID,
        dspLabel: String = "",
        lyricLine: String? = null
    ) = withContext(Dispatchers.IO) {
        try {
            val bitmap = createStoryCardBitmap(
                context = context,
                title = title,
                artist = artist,
                artworkUrl = artworkUrl,
                artDirection = artDirection,
                dspLabel = dspLabel,
                lyricLine = lyricLine
            )
            val cachePath = File(context.cacheDir, "stories").apply { mkdirs() }
            val file = File(cachePath, "story_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            val shareUrl = buildSongShareUrl(videoId, title, artist, artworkUrl)

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "Listening to \"$title\" by $artist on A1 Swaara\n$shareUrl")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Share Story Card to...").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to share story image", e)
            withContext(Dispatchers.Main) {
                context.toast("Failed to share story: ${e.localizedMessage}")
            }
        }
    }

    /** Saves Image Story card directly to device gallery with crash-proof fallback */
    suspend fun saveImageToGallery(
        context: Context,
        title: String,
        artist: String,
        artworkUrl: String?,
        artDirection: StoryArtDirection = StoryArtDirection.CELLULOID,
        dspLabel: String = "",
        lyricLine: String? = null
    ) = withContext(Dispatchers.IO) {
        try {
            val bitmap = createStoryCardBitmap(
                context = context,
                title = title,
                artist = artist,
                artworkUrl = artworkUrl,
                artDirection = artDirection,
                dspLabel = dspLabel,
                lyricLine = lyricLine
            )
            val cleanName = title.replace(Regex("[^a-zA-Z0-9]"), "_")
            val filename = "A1_Swaara_${cleanName}_${System.currentTimeMillis()}.png"
            var saved = false

            try {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/A1_Swaara")
                    }
                }
                val imageUri = context.contentResolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    contentValues
                )
                if (imageUri != null) {
                    context.contentResolver.openOutputStream(imageUri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        saved = true
                    }
                }
            } catch (e: Throwable) {
                Log.w(TAG, "MediaStore insert failed, using fallback storage", e)
            }

            if (!saved) {
                val fallbackDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "A1_Swaara").apply { mkdirs() }
                val targetFile = File(fallbackDir, filename)
                FileOutputStream(targetFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    saved = true
                }
                MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), arrayOf("image/png"), null)
            }

            withContext(Dispatchers.Main) {
                context.toast("Story Card saved to Gallery")
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to save image to gallery", e)
            withContext(Dispatchers.Main) {
                context.toast("Failed to save image: ${e.localizedMessage}")
            }
        }
    }

    /** Shares Video Story */
    suspend fun shareVideoStory(
        context: Context,
        title: String,
        artist: String,
        artworkUrl: String?,
        durationSeconds: Int = 15,
        snippetStartSec: Float = 0f,
        videoId: String? = null,
        artDirection: StoryArtDirection = StoryArtDirection.CELLULOID,
        dspLabel: String = "",
        lyricLines: List<SyncedLyricLine> = emptyList(),
        onProgress: (Int) -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        try {
            val videoFile = generateStoryVideo(
                context = context,
                title = title,
                artist = artist,
                artworkUrl = artworkUrl,
                durationSeconds = durationSeconds,
                snippetStartSec = snippetStartSec,
                videoId = videoId,
                artDirection = artDirection,
                dspLabel = dspLabel,
                lyricLines = lyricLines,
                onProgress = onProgress
            )
            if (videoFile != null && videoFile.exists()) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", videoFile)
                val shareUrl = buildSongShareUrl(videoId, title, artist, artworkUrl)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "video/mp4"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, "Now Playing: $title — $artist\n$shareUrl")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Share Music Story Video to...").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                withContext(Dispatchers.Main) {
                    context.startActivity(chooser)
                }
            } else {
                shareImageStory(context, title, artist, artworkUrl, videoId)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Error in shareVideoStory", e)
            shareImageStory(context, title, artist, artworkUrl, videoId)
        }
    }

    /** Saves Video Story directly to Gallery Movies with crash-proof fallback */
    suspend fun saveVideoToGallery(
        context: Context,
        title: String,
        artist: String,
        artworkUrl: String?,
        durationSeconds: Int = 15,
        snippetStartSec: Float = 0f,
        videoId: String? = null,
        artDirection: StoryArtDirection = StoryArtDirection.CELLULOID,
        dspLabel: String = "",
        lyricLines: List<SyncedLyricLine> = emptyList(),
        onProgress: (Int) -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        try {
            val videoFile = generateStoryVideo(
                context = context,
                title = title,
                artist = artist,
                artworkUrl = artworkUrl,
                durationSeconds = durationSeconds,
                snippetStartSec = snippetStartSec,
                videoId = videoId,
                artDirection = artDirection,
                dspLabel = dspLabel,
                lyricLines = lyricLines,
                onProgress = onProgress
            )
            if (videoFile != null && videoFile.exists()) {
                val cleanName = title.replace(Regex("[^a-zA-Z0-9]"), "_")
                val filename = "A1_Swaara_${cleanName}_${System.currentTimeMillis()}.mp4"
                var saved = false

                try {
                    val contentValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/A1_Swaara")
                        }
                    }
                    val videoUri = context.contentResolver.insert(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        contentValues
                    )
                    if (videoUri != null) {
                        context.contentResolver.openOutputStream(videoUri)?.use { out ->
                            videoFile.inputStream().use { input ->
                                input.copyTo(out)
                                saved = true
                            }
                        }
                    }
                } catch (e: Throwable) {
                    Log.w(TAG, "MediaStore video insert failed, using fallback storage", e)
                }

                if (!saved) {
                    val fallbackDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "A1_Swaara").apply { mkdirs() }
                    val targetFile = File(fallbackDir, filename)
                    FileOutputStream(targetFile).use { out ->
                        videoFile.inputStream().use { input ->
                            input.copyTo(out)
                            saved = true
                        }
                    }
                    MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), arrayOf("video/mp4"), null)
                }

                withContext(Dispatchers.Main) {
                    context.toast("Story Video saved to Gallery")
                }
            } else {
                withContext(Dispatchers.Main) {
                    context.toast("Exported high-res Story Card instead")
                }
                saveImageToGallery(context, title, artist, artworkUrl)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Error in saveVideoToGallery", e)
            saveImageToGallery(context, title, artist, artworkUrl)
        }
    }

    /** Generates a clean 1080x1920 Swaara Wrap summary poster PNG with real artist & song artwork. */
    suspend fun createWrappedPosterBitmap(
        context: Context,
        summary: SwaaraWrappedSummary,
        edition: WrappedPosterEdition
    ): Bitmap = withContext(Dispatchers.IO) {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Edition Gradient Backdrop
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(edition.bgTopHex.toInt(), edition.bgBottomHex.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Sculpted Wave Ribbons matching the live Canvas UI
        val w1Alpha = if (edition.isLightSurface) 0x42 else 0x6B
        val w2Alpha = if (edition.isLightSurface) 0x24 else 0x48
        val wave1Color = (w1Alpha shl 24) or (edition.wave1Hex.toInt() and 0x00FFFFFF)
        val wave2Color = (w2Alpha shl 24) or (edition.wave2Hex.toInt() and 0x00FFFFFF)

        fun buildRibbonPath(yCenter: Float, amp: Float, freq: Float, phase: Float): Path {
            val p = Path()
            var x = -40f
            var first = true
            while (x <= width + 40f) {
                val y = yCenter +
                    (kotlin.math.sin((x * freq * (366f / width) + phase).toDouble()) * amp).toFloat() +
                    (kotlin.math.cos((x * freq * 0.5f * (366f / width) - phase * 0.7f).toDouble()) * (amp * 0.42f)).toFloat()
                if (first) {
                    p.moveTo(x, y)
                    first = false
                } else {
                    p.lineTo(x, y)
                }
                x += 30f
            }
            return p
        }

        val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 175f
            color = wave1Color
        }
        canvas.drawPath(buildRibbonPath(height * 0.13f, 88f, 0.012f, 0.6f), ribbonPaint)

        val fillPath = Path().apply {
            moveTo(-40f, height + 40f)
            var x = -40f
            while (x <= width + 40f) {
                val y = height * 0.80f + (kotlin.math.sin((x * 0.014f * (366f / width) + 1.1f).toDouble()) * 85f).toFloat()
                lineTo(x, y)
                x += 30f
            }
            lineTo(width + 40f, height + 40f)
            close()
        }
        canvas.drawPath(fillPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = wave2Color })

        ribbonPaint.strokeWidth = 85f
        canvas.drawPath(buildRibbonPath(height * 0.90f, 65f, 0.016f, -0.5f), ribbonPaint)

        // 3. Elevated Centered Frosted Collector Sheet
        val sheetMargin = 74f
        val sheetTop = 180f
        val sheetBottom = height - 180f
        val sheetRect = RectF(sheetMargin, sheetTop, width - sheetMargin, sheetBottom)
        val sheetBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, sheetTop, 0f, sheetBottom,
                intArrayOf(
                    if (edition.isLightSurface) 0x78FFFFFF.toInt() else 0x28FFFFFF.toInt(),
                    if (edition.isLightSurface) 0x48FFFFFF.toInt() else 0x14FFFFFF.toInt()
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(sheetRect, 76f, 76f, sheetBg)
        val sheetBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            color = if (edition.isLightSurface) 0x30000000 else 0x38FFFFFF
        }
        canvas.drawRoundRect(sheetRect, 76f, 76f, sheetBorder)

        val centerX = width / 2f
        val textHexColor = edition.textHex.toInt()
        val subHexColor = edition.subTextHex.toInt()
        val chipBgColor = edition.chipBgHex.toInt()
        val chipTextColor = edition.chipTextHex.toInt()

        // 4. Centered Collector Pill Badge
        val brandText = "A1 SWAARA · ${summary.year} WRAP"
        val brandPillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = chipTextColor
            textSize = 27f
            letterSpacing = 0.08f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val brandPillW = brandPillTextPaint.measureText(brandText) + 74f
        val brandPillRect = RectF(
            centerX - brandPillW / 2f,
            sheetTop + 56f,
            centerX + brandPillW / 2f,
            sheetTop + 114f
        )
        canvas.drawRoundRect(
            brandPillRect,
            99f,
            99f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = chipBgColor }
        )
        canvas.drawText(brandText, centerX, brandPillRect.centerY() + 9f, brandPillTextPaint)

        // 5. Centered Overlapping Dual Covers + #1 Badge + Title
        val artCenterY = sheetTop + 286f
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                centerX,
                artCenterY,
                220f,
                intArrayOf((0x55 shl 24) or (edition.wave1Hex.toInt() and 0x00FFFFFF), 0x00000000),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(centerX, artCenterY, 220f, haloPaint)

        val artSize = 236f
        val topArtist = summary.topArtists.firstOrNull()
        val topSong = summary.topSongs.firstOrNull()
        val artistBmp = loadArtworkBitmap(context, topArtist?.thumbnailUrl)
        val songBmp = loadArtworkBitmap(context, topSong?.thumbnailUrl)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7f
            color = chipBgColor
        }

        fun drawRotatedCoverBox(
            bmp: Bitmap?,
            cx: Float,
            cy: Float,
            angleDeg: Float,
            labelFallback: String
        ) {
            val half = artSize / 2f
            val dst = RectF(cx - half, cy - half, cx + half, cy + half)
            canvas.save()
            canvas.rotate(angleDeg, cx, cy)
            if (bmp != null) {
                val rounded = getRoundedCornerBitmap(bmp, 48f)
                canvas.drawBitmap(rounded, Rect(0, 0, rounded.width, rounded.height), dst, Paint(Paint.FILTER_BITMAP_FLAG))
                if (rounded != bmp) rounded.recycle()
                bmp.recycle()
            } else {
                canvas.drawRoundRect(dst, 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = chipBgColor })
                val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = chipTextColor
                    textSize = 84f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(labelFallback.take(2).uppercase(), dst.centerX(), dst.centerY() + 28f, monoPaint)
            }
            canvas.drawRoundRect(dst, 48f, 48f, borderPaint)
            canvas.restore()
        }

        drawRotatedCoverBox(artistBmp, centerX - 96f, artCenterY - 8f, -5f, topArtist?.name ?: "A1")
        drawRotatedCoverBox(songBmp, centerX + 96f, artCenterY + 10f, 5f, topSong?.title ?: "SW")

        val replayPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = chipTextColor
            textSize = 22f
            letterSpacing = 0.06f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val replayText = "#1 REPLAY"
        val replayW = replayPillPaint.measureText(replayText) + 46f
        val replayRect = RectF(centerX - replayW / 2f, artCenterY + 102f, centerX + replayW / 2f, artCenterY + 148f)
        canvas.drawRoundRect(replayRect, 99f, 99f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = chipBgColor })
        canvas.drawRoundRect(
            replayRect,
            99f,
            99f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4f
                color = edition.bgTopHex.toInt()
            }
        )
        canvas.drawText(replayText, centerX, replayRect.centerY() + 8f, replayPillPaint)

        fun ellipsize(text: String, maxChars: Int): String {
            return if (text.length > maxChars) text.take(maxChars - 1).trimEnd() + "…" else text
        }

        val titleBigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textHexColor
            textSize = 72f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val wrapHeading = if (summary.isCommunityFallback) "Global ${summary.year}" else summary.timeframe.label
        canvas.drawText(ellipsize(wrapHeading, 20), centerX, artCenterY + 236f, titleBigPaint)

        val subtitleParts = listOfNotNull(
            topArtist?.name?.takeIf { it.isNotBlank() },
            topSong?.title?.takeIf { it.isNotBlank() }
        ).joinToString("  •  ").ifBlank { summary.persona.title }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subHexColor
            textSize = 31f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(ellipsize(subtitleParts, 38), centerX, artCenterY + 292f, subtitlePaint)

        // 6. Symmetrical Frosted Top Artists & Top Songs Panels
        val innerLeft = sheetMargin + 44f
        val innerRight = width - sheetMargin - 44f
        val panelTop = artCenterY + 344f
        val panelBottom = panelTop + 530f
        val colGap = 28f
        val colWidth = (innerRight - innerLeft - colGap) / 2f
        val leftPanel = RectF(innerLeft, panelTop, innerLeft + colWidth, panelBottom)
        val rightPanel = RectF(innerLeft + colWidth + colGap, panelTop, innerRight, panelBottom)

        val subCardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (edition.isLightSurface) 0x48FFFFFF.toInt() else 0x16FFFFFF.toInt()
        }
        val subCardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = (0x28 shl 24) or (subHexColor and 0x00FFFFFF)
        }
        canvas.drawRoundRect(leftPanel, 44f, 44f, subCardBg)
        canvas.drawRoundRect(leftPanel, 44f, 44f, subCardBorder)
        canvas.drawRoundRect(rightPanel, 44f, 44f, subCardBg)
        canvas.drawRoundRect(rightPanel, 44f, 44f, subCardBorder)

        val panelHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subHexColor
            textSize = 27f
            letterSpacing = 0.08f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("TOP ARTISTS", leftPanel.centerX(), panelTop + 56f, panelHeaderPaint)
        canvas.drawText("TOP SONGS", rightPanel.centerX(), panelTop + 56f, panelHeaderPaint)

        fun drawRankColumn(panel: RectF, entries: List<String>) {
            val padX = 28f
            entries.take(5).forEachIndexed { i, label ->
                val rowCy = panelTop + 122f + i * 82f
                val badgeCx = panel.left + padX + 24f
                val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (i == 0) chipBgColor else (0x24 shl 24) or (subHexColor and 0x00FFFFFF)
                }
                canvas.drawCircle(badgeCx, rowCy, 22f, badgeBg)

                val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (i == 0) chipTextColor else textHexColor
                    textSize = 24f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("${i + 1}", badgeCx, rowCy + 8f, rankPaint)

                val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textHexColor
                    textSize = 31f
                    typeface = Typeface.DEFAULT_BOLD
                }
                canvas.drawText(ellipsize(label, 14), badgeCx + 38f, rowCy + 10f, itemPaint)
            }
        }

        drawRankColumn(leftPanel, summary.topArtists.map { it.name })
        drawRankColumn(rightPanel, summary.topSongs.map { it.title })

        // 7. Divider + Centered 3-Stat Triad Footer inside Card
        val dividerY = panelBottom + 46f
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 3f
            color = (0x3A shl 24) or (subHexColor and 0x00FFFFFF)
        }
        canvas.drawLine(innerLeft + 24f, dividerY, innerRight - 24f, dividerY, divPaint)

        val cellW = (innerRight - innerLeft) / 3f
        val vSepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2.5f
            color = (0x34 shl 24) or (subHexColor and 0x00FFFFFF)
        }
        val triadTopY = dividerY + 46f
        val triadBottomY = triadTopY + 126f
        canvas.drawLine(innerLeft + cellW, triadTopY + 16f, innerLeft + cellW, triadBottomY - 12f, vSepPaint)
        canvas.drawLine(innerLeft + cellW * 2f, triadTopY + 16f, innerLeft + cellW * 2f, triadBottomY - 12f, vSepPaint)

        val statValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textHexColor
            textSize = 60f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val statCapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subHexColor
            textSize = 24f
            letterSpacing = 0.06f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }

        val col1X = innerLeft + cellW * 0.5f
        val minsFormatted = java.text.NumberFormat.getIntegerInstance().format(summary.totalMinutes)
        canvas.drawText(minsFormatted, col1X, triadTopY + 72f, statValuePaint)
        canvas.drawText("MINUTES", col1X, triadTopY + 114f, statCapPaint)

        val col2X = innerLeft + cellW * 1.5f
        val midValue = if (summary.streakDays > 0) "${summary.streakDays}d" else "${summary.uniqueSongsCount}"
        val midLabel = if (summary.streakDays > 0) "STREAK" else "TRACKS"
        canvas.drawText(midValue, col2X, triadTopY + 72f, statValuePaint)
        canvas.drawText(midLabel, col2X, triadTopY + 114f, statCapPaint)

        val col3X = innerLeft + cellW * 2.5f
        val auraPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textHexColor
            textSize = 33f
            typeface = Typeface.DEFAULT_BOLD
        }
        val auraLayout = StaticLayout.Builder
            .obtain(summary.persona.title, 0, summary.persona.title.length, auraPaint, (cellW - 24f).toInt().coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(col3X - auraLayout.width / 2f, triadTopY + 16f + ((64f - auraLayout.height).coerceAtLeast(0f) / 2f))
        auraLayout.draw(canvas)
        canvas.restore()
        canvas.drawText("AUDIO AURA", col3X, triadTopY + 114f, statCapPaint)

        val innerMark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subHexColor
            alpha = 185
            textSize = 24f
            letterSpacing = 0.08f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("swaara.devs.li", centerX, sheetBottom - 40f, innerMark)

        // 8. Outer Footer Mark
        val outerFooter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textHexColor
            alpha = 210
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("swaara.devs.li  •  A1 Swaara Wrap", centerX, height - 96f, outerFooter)

        bitmap
    }

    private fun buildWrapShareText(summary: SwaaraWrappedSummary): String {
        val label = if (summary.isCommunityFallback) "A1 Swaara Global Wrap" else "My ${summary.year} A1 Swaara Wrap"
        return "$label — ${summary.totalMinutes} minutes listened • ${summary.persona.title}\nhttps://swaara.devs.li"
    }

    /** Wraps any captured Wrap slide bitmap into a clean 1080x1920 9:16 card with branding footer. */
    private fun renderWrapSlideBitmap(
        capturedSlide: Bitmap,
        summary: SwaaraWrappedSummary,
        edition: WrappedPosterEdition
    ): Bitmap {
        val width = 1080
        val height = 1920
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(edition.bgTopHex.toInt(), edition.bgBottomHex.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val srcW = capturedSlide.width.toFloat().coerceAtLeast(1f)
        val srcH = capturedSlide.height.toFloat().coerceAtLeast(1f)
        val availH = height - 140f
        val scale = minOf(width.toFloat() / srcW, availH / srcH)
        val drawW = srcW * scale
        val drawH = srcH * scale
        val left = (width - drawW) / 2f
        val top = ((availH - drawH) / 2f).coerceAtLeast(24f)
        val dst = RectF(left, top, left + drawW, top + drawH)

        val rounded = getRoundedCornerBitmap(ensureSoftwareBitmap(capturedSlide), 52f)
        canvas.drawBitmap(rounded, Rect(0, 0, rounded.width, rounded.height), dst, Paint(Paint.FILTER_BITMAP_FLAG))
        if (rounded !== capturedSlide) rounded.recycle()

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (edition.isLightSurface) 0xFF111114.toInt() else 0xFFFFFFFF.toInt()
            alpha = 215
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val wrapBadge = if (summary.isCommunityFallback) "GLOBAL WRAP ${summary.year}" else "MY ${summary.year} WRAP"
        canvas.drawText("$wrapBadge  •  A1 SWAARA  •  swaara.devs.li", width / 2f, height - 62f, footerPaint)
        return out
    }

    private suspend fun dispatchWrapMediaToInstagram(
        context: Context,
        file: File,
        mimeType: String,
        summary: SwaaraWrappedSummary,
        edition: WrappedPosterEdition
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val topHex = String.format("#%06X", 0xFFFFFF and edition.bgTopHex.toInt())
        val bottomHex = String.format("#%06X", 0xFFFFFF and edition.bgBottomHex.toInt())

        val storyIntent = Intent(ACTION_INSTAGRAM_STORY).apply {
            setPackage(INSTAGRAM_PACKAGE)
            setDataAndType(uri, mimeType)
            clipData = android.content.ClipData.newRawUri("Swaara Wrap", uri)
            putExtra("source_application", context.packageName)
            putExtra("content_url", "https://swaara.devs.li")
            putExtra("top_background_color", topHex)
            putExtra("bottom_background_color", bottomHex)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.grantUriPermission(INSTAGRAM_PACKAGE, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val pm = context.packageManager
        if (storyIntent.resolveActivity(pm) != null) {
            withContext(Dispatchers.Main) {
                context.startActivity(storyIntent)
            }
            return
        }

        if (isInstagramInstalled(context)) {
            val directInstagram = Intent(Intent.ACTION_SEND).apply {
                setPackage(INSTAGRAM_PACKAGE)
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, buildWrapShareText(summary))
                clipData = android.content.ClipData.newRawUri("Swaara Wrap", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (directInstagram.resolveActivity(pm) != null) {
                withContext(Dispatchers.Main) {
                    context.startActivity(directInstagram)
                }
                return
            }
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, buildWrapShareText(summary))
            clipData = android.content.ClipData.newRawUri("Swaara Wrap", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Swaara Wrap to...").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        withContext(Dispatchers.Main) {
            context.toast("Instagram not found — opening share sheet")
            context.startActivity(chooser)
        }
    }

    private suspend fun shareWrapBitmapToInstagram(
        context: Context,
        bitmap: Bitmap,
        summary: SwaaraWrappedSummary,
        edition: WrappedPosterEdition
    ) {
        val cachePath = File(context.cacheDir, "stories").apply { mkdirs() }
        val file = File(cachePath, "swaara_wrap_ig_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        dispatchWrapMediaToInstagram(context, file, "image/png", summary, edition)
    }

    /** Shares the 1080x1920 Swaara Wrap Poster as an animated 7s MP4 Reel with audio snippet (falls back to PNG). */
    suspend fun shareWrappedReelToInstagram(
        context: Context,
        summary: SwaaraWrappedSummary,
        edition: WrappedPosterEdition,
        preferredAudioVideoId: String? = null
    ) = withContext(Dispatchers.IO) {
        var posterBmp: Bitmap? = null
        try {
            posterBmp = createWrappedPosterBitmap(context, summary, edition)
            val audioId = preferredAudioVideoId ?: summary.topSongs.firstOrNull()?.songId
            val reelFile = encodeBitmapToMp4Reel(
                context = context,
                baseBitmap = posterBmp,
                filePrefix = "swaara_wrap_reel",
                durationSeconds = 7,
                videoId = audioId,
                eqColorInt = edition.chipBgHex.toInt(),
                eqCenterYFraction = 0.91f,
                eqAmplitudeScale = 0.55f
            )
            if (reelFile != null && reelFile.exists()) {
                posterBmp.recycle()
                posterBmp = null
                dispatchWrapMediaToInstagram(context, reelFile, "video/mp4", summary, edition)
                return@withContext
            }
            // Fallback to PNG if encoder unavailable on OEM device
            shareWrapBitmapToInstagram(context, posterBmp, summary, edition)
            posterBmp = null
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to share Wrap video reel", e)
            withContext(Dispatchers.Main) {
                context.toast("Failed to export Wrap reel: ${e.localizedMessage}")
            }
        } finally {
            try {
                if (posterBmp != null && !posterBmp.isRecycled) posterBmp.recycle()
            } catch (_: Throwable) {}
        }
    }

    /** Shares the 1080x1920 Swaara Wrap Poster directly to Instagram Stories (with safe fallback). */
    suspend fun shareWrappedToInstagramStory(
        context: Context,
        summary: SwaaraWrappedSummary,
        edition: WrappedPosterEdition
    ) = withContext(Dispatchers.IO) {
        try {
            val bitmap = createWrappedPosterBitmap(context, summary, edition)
            shareWrapBitmapToInstagram(context, bitmap, summary, edition)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to share Wrap poster to Instagram", e)
            withContext(Dispatchers.Main) {
                context.toast("Failed to open Instagram Story: ${e.localizedMessage}")
            }
        }
    }

    /** Shares any captured live Wrap slide directly to Instagram Stories. */
    suspend fun shareWrappedSlideToInstagram(
        context: Context,
        capturedSlide: Bitmap,
        summary: SwaaraWrappedSummary,
        edition: WrappedPosterEdition
    ) = withContext(Dispatchers.IO) {
        try {
            val formatted = renderWrapSlideBitmap(capturedSlide, summary, edition)
            if (!capturedSlide.isRecycled) capturedSlide.recycle()
            shareWrapBitmapToInstagram(context, formatted, summary, edition)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to share Wrap slide to Instagram", e)
            withContext(Dispatchers.Main) {
                context.toast("Failed to share slide to Instagram: ${e.localizedMessage}")
            }
        }
    }

    /** Resolves bundled Indian meme template drawable IDs by resource name. */
    fun resolveMemeDrawableRes(drawableName: String): Int = when (drawableName) {
        "meme_panchayat_bezzati" -> R.drawable.meme_panchayat_bezzati
        "meme_3idiots_kehna" -> R.drawable.meme_3idiots_kehna
        "meme_mirzapur_munna" -> R.drawable.meme_mirzapur_munna
        "meme_tmkoc_soch" -> R.drawable.meme_tmkoc_soch
        "meme_herapheri_daro" -> R.drawable.meme_herapheri_daro
        "meme_panchayat_binod" -> R.drawable.meme_panchayat_binod
        "meme_welcome_control" -> R.drawable.meme_welcome_control
        "meme_phirherapheri_paisa" -> R.drawable.meme_phirherapheri_paisa
        "meme_3idiots_abba" -> R.drawable.meme_3idiots_abba
        "meme_masaan_dukh" -> R.drawable.meme_masaan_dukh
        "meme_adhm_chalta" -> R.drawable.meme_adhm_chalta
        "meme_dil_se_bura" -> R.drawable.meme_dil_se_bura
        else -> R.drawable.meme_panchayat_bezzati
    }

    /** Generates a 1080x1920 Desi Meme Wrap poster PNG (supports bundled templates, custom photo URIs & track covers). */
    suspend fun createIndianMemeCardBitmap(
        context: Context,
        template: WrappedIndianMemeTemplate,
        topCaption: String,
        bottomCaption: String,
        summary: SwaaraWrappedSummary,
        cardStyle: WrappedMemeCardStyle = WrappedMemeCardStyle.WRAPPED_CLASH,
        customImageModel: String? = null,
        originLabelOverride: String? = null
    ): Bitmap = withContext(Dispatchers.IO) {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val (bgTop, bgBot, accentHex, glowHex) = when (template.mood) {
            WrappedMemeMood.ROAST -> listOf(0xFF2B0718.toInt(), 0xFF0A0812.toInt(), 0xFFFF3B6B.toInt(), 0xFF6B1E48.toInt())
            WrappedMemeMood.FUNNY -> listOf(0xFF200B3D.toInt(), 0xFF0A0B14.toInt(), 0xFFFFD60A.toInt(), 0xFF5D267D.toInt())
            WrappedMemeMood.SAD -> listOf(0xFF081635.toInt(), 0xFF080A14.toInt(), 0xFF6AA6FF.toInt(), 0xFF2B4380.toInt())
            WrappedMemeMood.ALL -> listOf(0xFF200B3D.toInt(), 0xFF0A0B14.toInt(), 0xFFD6FF38.toInt(), 0xFF3E4C1E.toInt())
        }
        val (moodBadge, moodStamp) = when (template.mood) {
            WrappedMemeMood.ROAST -> "BAWAAL ROAST" to "NO MERCY"
            WrappedMemeMood.FUNNY -> "COMEDY CLUB" to "ZERO CHILL"
            WrappedMemeMood.SAD -> "2 AM FEELS" to "IN FEELS"
            WrappedMemeMood.ALL -> "DESI MEME" to "WRAP"
        }

        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(bgTop, bgBot),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.5f,
                height * 0.45f,
                width * 0.72f,
                intArrayOf((0x68 shl 24) or (glowHex and 0x00FFFFFF), 0x00000000),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(width * 0.5f, height * 0.45f, width * 0.72f, glowPaint)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        val moodTag = if (template.mood == WrappedMemeMood.ALL) "DESI MEME WRAP" else "${template.mood.label.uppercase()} WRAP"
        canvas.drawText("A1 SWAARA  •  $moodTag ${summary.year}", width / 2f, 200f, headerPaint)

        val cardLeft = 72f
        val cardRight = width - 72f
        val cardW = cardRight - cardLeft
        val textPad = 44f
        val availTextW = (cardW - textPad * 2).toInt().coerceAtLeast(100)

        val isCinema = cardStyle == WrappedMemeCardStyle.CINEMA_DARK
        val topPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isCinema) 0xFFFFFFFF.toInt() else 0xFF121118.toInt()
            textSize = 42f
            typeface = Typeface.DEFAULT_BOLD
        }
        val topText = topCaption.trim().ifBlank { template.topCaption }
        @Suppress("DEPRECATION")
        val topLayout = StaticLayout.Builder.obtain(topText, 0, topText.length, topPaint, availTextW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(6f, 1.0f)
            .build()

        val rawMemeBmp = if (!customImageModel.isNullOrBlank()) {
            loadArtworkBitmap(context, customImageModel)
                ?: BitmapFactory.decodeResource(context.resources, resolveMemeDrawableRes(template.drawableName))
        } else {
            BitmapFactory.decodeResource(context.resources, resolveMemeDrawableRes(template.drawableName))
        }
        val effectiveOrigin = originLabelOverride?.takeIf { it.isNotBlank() } ?: template.originShow
        val memeW = rawMemeBmp?.width?.toFloat()?.coerceAtLeast(1f) ?: 720f
        val memeH = rawMemeBmp?.height?.toFloat()?.coerceAtLeast(1f) ?: 405f
        val boxW = cardW - 44f
        val maxBoxH = 740f
        val fitScale = minOf(boxW / memeW, maxBoxH / memeH)
        val drawImgW = memeW * fitScale
        val drawImgH = memeH * fitScale
        val boxH = drawImgH.coerceIn(440f, maxBoxH)

        val statText = "${summary.streakDays}d Streak • ${summary.peakHourLabel}"
        val timeframeSuffix = if (summary.isCommunityFallback) "Global ${summary.year}" else summary.timeframe.label
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (cardStyle) {
                WrappedMemeCardStyle.WRAPPED_CLASH -> 0xFFD6FF38.toInt()
                WrappedMemeCardStyle.VIRAL_POST -> 0xFF14131A.toInt()
                WrappedMemeCardStyle.CINEMA_DARK -> 0xFFFFFFFF.toInt()
            }
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }

        val botPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isCinema) 0xFFFFE59E.toInt() else 0xFF1F1D28.toInt()
            textSize = 31f
            typeface = Typeface.DEFAULT_BOLD
        }
        val botText = bottomCaption.trim().ifBlank { template.bottomCaption }
        @Suppress("DEPRECATION")
        val botLayout = StaticLayout.Builder.obtain(botText, 0, botText.length, botPaint, availTextW - 32)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(2)
            .build()

        val topBarH = when (cardStyle) {
            WrappedMemeCardStyle.WRAPPED_CLASH -> 82f
            WrappedMemeCardStyle.VIRAL_POST -> 124f
            WrappedMemeCardStyle.CINEMA_DARK -> 92f
        }
        val footerPanelH = botLayout.height + 92f
        val cardHeight = topBarH + 30f + topLayout.height + 28f + boxH + 26f + footerPanelH + 32f
        val cardTop = ((height - cardHeight) / 2f).coerceIn(220f, 480f)
        val cardRect = RectF(cardLeft, cardTop, cardRight, cardTop + cardHeight)

        val cardBgColor = when (cardStyle) {
            WrappedMemeCardStyle.WRAPPED_CLASH -> 0xFFFCFCFE.toInt()
            WrappedMemeCardStyle.VIRAL_POST -> 0xFFFFFDF8.toInt()
            WrappedMemeCardStyle.CINEMA_DARK -> 0xFF151022.toInt()
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBgColor })
        canvas.drawRoundRect(
            cardRect,
            48f,
            48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = if (cardStyle == WrappedMemeCardStyle.WRAPPED_CLASH) 5f else 3f
                color = if (cardStyle == WrappedMemeCardStyle.VIRAL_POST) 0x2A000000 else accentHex
            }
        )

        var yCursor = cardTop
        when (cardStyle) {
            WrappedMemeCardStyle.WRAPPED_CLASH -> {
                val clipPath = Path().apply {
                    addRoundRect(RectF(cardLeft, cardTop, cardRight, cardTop + topBarH), floatArrayOf(48f, 48f, 48f, 48f, 0f, 0f, 0f, 0f), Path.Direction.CW)
                }
                canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawRect(cardLeft, cardTop, cardRight, cardTop + topBarH, Paint().apply { color = accentHex })
                canvas.restore()

                val barInk = if (template.mood == WrappedMemeMood.ROAST) 0xFFFFFFFF.toInt() else 0xFF111114.toInt()
                val headerBannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = barInk
                    textSize = 27f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(
                    "$moodBadge  •  ${template.title.uppercase()}  •  $moodStamp",
                    width / 2f,
                    cardTop + 51f,
                    headerBannerPaint
                )
                yCursor += topBarH + 30f
            }
            WrappedMemeCardStyle.VIRAL_POST -> {
                val avCx = cardLeft + textPad + 34f
                val avCy = cardTop + 62f
                val avPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(avCx - 34f, avCy - 34f, avCx + 34f, avCy + 34f, intArrayOf(0xFFF58529.toInt(), 0xFFDD2A7B.toInt(), 0xFF8134AF.toInt()), null, Shader.TileMode.CLAMP)
                }
                canvas.drawCircle(avCx, avCy, 34f, avPaint)
                canvas.drawText("A1", avCx, avCy + 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFFFFFFF.toInt()
                    textSize = 27f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                })
                canvas.drawText("Swaara Wrap ✓", cardLeft + textPad + 86f, cardTop + 56f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF111116.toInt()
                    textSize = 30f
                    typeface = Typeface.DEFAULT_BOLD
                })
                canvas.drawText("$effectiveOrigin  •  ${summary.totalMinutes} mins", cardLeft + textPad + 86f, cardTop + 92f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF5D5D6E.toInt()
                    textSize = 24f
                    typeface = Typeface.DEFAULT_BOLD
                })
                canvas.drawText(moodStamp, cardRight - textPad, cardTop + 68f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF111116.toInt()
                    textSize = 24f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.RIGHT
                })
                yCursor += topBarH + 20f
            }
            WrappedMemeCardStyle.CINEMA_DARK -> {
                val tagText = "$moodBadge  •  $effectiveOrigin"
                val cinemaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (template.mood == WrappedMemeMood.ROAST) 0xFFFFFFFF.toInt() else 0xFF111114.toInt()
                    textSize = 25f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
                val tagW = (cinemaPaint.measureText(tagText) + 64f).coerceAtMost(cardW - 80f)
                val tagRect = RectF(width / 2f - tagW / 2f, cardTop + 26f, width / 2f + tagW / 2f, cardTop + 76f)
                canvas.drawRoundRect(tagRect, 99f, 99f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })
                canvas.drawText(tagText, width / 2f, tagRect.centerY() + 9f, cinemaPaint)
                yCursor += topBarH + 24f
            }
        }

        canvas.save()
        canvas.translate(cardLeft + textPad, yCursor)
        topLayout.draw(canvas)
        canvas.restore()
        yCursor += topLayout.height + 28f

        // Ambient scene-filled media container (removes solid black pillarboxes while preserving uncropped subtitles)
        val boxLeft = cardLeft + 22f
        val boxRect = RectF(boxLeft, yCursor, boxLeft + boxW, yCursor + boxH)
        canvas.drawRoundRect(boxRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF12101A.toInt() })
        if (rawMemeBmp != null) {
            val boxClip = Path().apply { addRoundRect(boxRect, 28f, 28f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(boxClip)

            val coverScale = maxOf(boxW / memeW, boxH / memeH)
            val bgW = memeW * coverScale
            val bgH = memeH * coverScale
            val bgDst = RectF(
                boxRect.centerX() - bgW / 2f,
                boxRect.centerY() - bgH / 2f,
                boxRect.centerX() + bgW / 2f,
                boxRect.centerY() + bgH / 2f
            )
            val ambientPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 105 }
            canvas.drawBitmap(rawMemeBmp, Rect(0, 0, rawMemeBmp.width, rawMemeBmp.height), bgDst, ambientPaint)
            canvas.drawRect(boxRect, Paint().apply { color = 0x520A0810 })

            val imgLeft = boxRect.centerX() - drawImgW / 2f
            val imgTop = boxRect.centerY() - drawImgH / 2f
            val imgDst = RectF(imgLeft, imgTop, imgLeft + drawImgW, imgTop + drawImgH)
            val roundedMeme = getRoundedCornerBitmap(rawMemeBmp, 20f)
            canvas.drawBitmap(roundedMeme, Rect(0, 0, roundedMeme.width, roundedMeme.height), imgDst, Paint(Paint.FILTER_BITMAP_FLAG))
            if (roundedMeme !== rawMemeBmp) roundedMeme.recycle()
            rawMemeBmp.recycle()
            canvas.restore()
        }
        yCursor += boxH + 26f

        val footerBoxRect = RectF(cardLeft + 28f, yCursor, cardRight - 28f, yCursor + footerPanelH)
        canvas.drawRoundRect(
            footerBoxRect,
            24f,
            24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isCinema) 0x1CFFFFFF else (0x1C shl 24) or (accentHex and 0x00FFFFFF)
            }
        )

        canvas.save()
        canvas.translate(cardLeft + textPad + 16f, yCursor + 18f)
        botLayout.draw(canvas)
        canvas.restore()

        val pillCy = yCursor + 18f + botLayout.height + 38f
        val pillLabel = "$statText  •  $timeframeSuffix"
        val pillW = pillTextPaint.measureText(pillLabel) + 52f
        val pillRect = RectF(width / 2f - pillW / 2f, pillCy - 23f, width / 2f + pillW / 2f, pillCy + 23f)
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (cardStyle) {
                WrappedMemeCardStyle.WRAPPED_CLASH -> 0xFF111116.toInt()
                WrappedMemeCardStyle.VIRAL_POST -> (0x28 shl 24) or (accentHex and 0x00FFFFFF)
                WrappedMemeCardStyle.CINEMA_DARK -> (0x2E shl 24) or (accentHex and 0x00FFFFFF)
            }
        }
        canvas.drawRoundRect(pillRect, 99f, 99f, pillBgPaint)
        canvas.drawText(pillLabel, width / 2f, pillCy + 8f, pillTextPaint)

        val originPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            textSize = 27f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val originLabel = if (!originLabelOverride.isNullOrBlank()) effectiveOrigin else "${template.title} (${template.originShow})"
        canvas.drawText(originLabel, width / 2f, cardRect.bottom + 72f, originPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFDADAE6.toInt()
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val topSongTitle = summary.topSongs.firstOrNull()?.title?.take(24) ?: "A1 Swaara"
        canvas.drawText("#1 $topSongTitle  •  ${summary.totalMinutes} mins  •  swaara.devs.li", width / 2f, height - 96f, footerPaint)

        bitmap
    }

    private suspend fun shareWrapBitmapViaChooser(
        context: Context,
        bitmap: Bitmap,
        summary: SwaaraWrappedSummary,
        filePrefix: String,
        chooserTitle: String
    ) {
        val cachePath = File(context.cacheDir, "stories").apply { mkdirs() }
        val file = File(cachePath, "${filePrefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, buildWrapShareText(summary))
            clipData = android.content.ClipData.newRawUri("Swaara Wrap", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        withContext(Dispatchers.Main) {
            context.startActivity(chooser)
        }
    }

    private suspend fun saveWrapBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        filename: String,
        toastSuccess: String
    ) {
        var saved = false
        try {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/A1_Swaara")
                }
            }
            val imageUri = context.contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            )
            if (imageUri != null) {
                context.contentResolver.openOutputStream(imageUri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    saved = true
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "MediaStore Wrap insert failed, using fallback", e)
        }

        if (!saved) {
            val fallbackDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "A1_Swaara"
            ).apply { mkdirs() }
            val targetFile = File(fallbackDir, filename)
            FileOutputStream(targetFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), arrayOf("image/png"), null)
        }
        bitmap.recycle()

        withContext(Dispatchers.Main) {
            context.toast(toastSuccess)
        }
    }

    suspend fun shareIndianMemeToInstagram(
        context: Context,
        template: WrappedIndianMemeTemplate,
        topCaption: String,
        bottomCaption: String,
        summary: SwaaraWrappedSummary,
        edition: WrappedPosterEdition,
        cardStyle: WrappedMemeCardStyle = WrappedMemeCardStyle.WRAPPED_CLASH,
        customImageModel: String? = null,
        originLabelOverride: String? = null
    ) = withContext(Dispatchers.IO) {
        try {
            val bitmap = createIndianMemeCardBitmap(
                context = context,
                template = template,
                topCaption = topCaption,
                bottomCaption = bottomCaption,
                summary = summary,
                cardStyle = cardStyle,
                customImageModel = customImageModel,
                originLabelOverride = originLabelOverride
            )
            shareWrapBitmapToInstagram(context, bitmap, summary, edition)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to share Indian meme to Instagram", e)
            withContext(Dispatchers.Main) {
                context.toast("Failed to share meme to Instagram: ${e.localizedMessage}")
            }
        }
    }

    /** Shares any Desi Meme Card as a 7s MP4 Video Reel with cached audio snippet to Instagram Stories/Reels. */
    suspend fun shareIndianMemeReelToInstagram(
        context: Context,
        template: WrappedIndianMemeTemplate,
        topCaption: String,
        bottomCaption: String,
        summary: SwaaraWrappedSummary,
        edition: WrappedPosterEdition,
        cardStyle: WrappedMemeCardStyle = WrappedMemeCardStyle.WRAPPED_CLASH,
        customImageModel: String? = null,
        originLabelOverride: String? = null,
        preferredAudioVideoId: String? = null
    ) = withContext(Dispatchers.IO) {
        var cardBmp: Bitmap? = null
        try {
            cardBmp = createIndianMemeCardBitmap(
                context = context,
                template = template,
                topCaption = topCaption,
                bottomCaption = bottomCaption,
                summary = summary,
                cardStyle = cardStyle,
                customImageModel = customImageModel,
                originLabelOverride = originLabelOverride
            )
            val eqTint = when (template.mood) {
                WrappedMemeMood.ROAST -> 0xFFFF3B6B.toInt()
                WrappedMemeMood.FUNNY -> 0xFFFFD60A.toInt()
                WrappedMemeMood.SAD -> 0xFF74A4FF.toInt()
                WrappedMemeMood.ALL -> 0xFFD6FF38.toInt()
            }
            val audioId = preferredAudioVideoId ?: summary.topSongs.firstOrNull()?.songId
            val reelFile = encodeBitmapToMp4Reel(
                context = context,
                baseBitmap = cardBmp,
                filePrefix = "swaara_meme_reel",
                durationSeconds = 7,
                videoId = audioId,
                eqColorInt = eqTint,
                eqCenterYFraction = 0.905f,
                eqAmplitudeScale = 0.55f
            )
            if (reelFile != null && reelFile.exists()) {
                cardBmp.recycle()
                cardBmp = null
                dispatchWrapMediaToInstagram(context, reelFile, "video/mp4", summary, edition)
                return@withContext
            }
            shareWrapBitmapToInstagram(context, cardBmp, summary, edition)
            cardBmp = null
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to share meme reel", e)
            withContext(Dispatchers.Main) {
                context.toast("Failed to export meme reel: ${e.localizedMessage}")
            }
        } finally {
            try {
                if (cardBmp != null && !cardBmp.isRecycled) cardBmp.recycle()
            } catch (_: Throwable) {}
        }
    }

    suspend fun shareIndianMemeChooser(
        context: Context,
        template: WrappedIndianMemeTemplate,
        topCaption: String,
        bottomCaption: String,
        summary: SwaaraWrappedSummary,
        cardStyle: WrappedMemeCardStyle = WrappedMemeCardStyle.WRAPPED_CLASH,
        customImageModel: String? = null,
        originLabelOverride: String? = null
    ) = withContext(Dispatchers.IO) {
        try {
            val bitmap = createIndianMemeCardBitmap(
                context = context,
                template = template,
                topCaption = topCaption,
                bottomCaption = bottomCaption,
                summary = summary,
                cardStyle = cardStyle,
                customImageModel = customImageModel,
                originLabelOverride = originLabelOverride
            )
            shareWrapBitmapViaChooser(context, bitmap, summary, "swaara_meme", "Share Desi Wrap Meme to...")
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to share meme", e)
            withContext(Dispatchers.Main) {
                context.toast("Failed to share meme: ${e.localizedMessage}")
            }
        }
    }

    suspend fun saveIndianMemeToGallery(
        context: Context,
        template: WrappedIndianMemeTemplate,
        topCaption: String,
        bottomCaption: String,
        summary: SwaaraWrappedSummary,
        cardStyle: WrappedMemeCardStyle = WrappedMemeCardStyle.WRAPPED_CLASH,
        customImageModel: String? = null,
        originLabelOverride: String? = null
    ) = withContext(Dispatchers.IO) {
        try {
            val bitmap = createIndianMemeCardBitmap(
                context = context,
                template = template,
                topCaption = topCaption,
                bottomCaption = bottomCaption,
                summary = summary,
                cardStyle = cardStyle,
                customImageModel = customImageModel,
                originLabelOverride = originLabelOverride
            )
            saveWrapBitmapToGallery(
                context = context,
                bitmap = bitmap,
                filename = "A1_Swaara_Meme_${template.id}_${System.currentTimeMillis()}.png",
                toastSuccess = "Meme Wrap saved to Gallery"
            )
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to save meme", e)
            withContext(Dispatchers.Main) {
                context.toast("Failed to save meme: ${e.localizedMessage}")
            }
        }
    }

    suspend fun shareWrappedPoster(
        context: Context,
        summary: SwaaraWrappedSummary,
        edition: WrappedPosterEdition
    ) = withContext(Dispatchers.IO) {
        try {
            val bitmap = createWrappedPosterBitmap(context, summary, edition)
            shareWrapBitmapViaChooser(context, bitmap, summary, "swaara_wrap", "Share Swaara Wrap Card...")
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to share Wrap poster", e)
            withContext(Dispatchers.Main) {
                context.toast("Failed to share Wrap card: ${e.localizedMessage}")
            }
        }
    }

    suspend fun saveWrappedPosterToGallery(
        context: Context,
        summary: SwaaraWrappedSummary,
        edition: WrappedPosterEdition
    ) = withContext(Dispatchers.IO) {
        try {
            val bitmap = createWrappedPosterBitmap(context, summary, edition)
            saveWrapBitmapToGallery(
                context = context,
                bitmap = bitmap,
                filename = "A1_Swaara_Wrap_${summary.year}_${System.currentTimeMillis()}.png",
                toastSuccess = "Swaara Wrap Card saved to Gallery"
            )
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to save Wrap poster", e)
            withContext(Dispatchers.Main) {
                context.toast("Failed to save Wrap card: ${e.localizedMessage}")
            }
        }
    }
}
