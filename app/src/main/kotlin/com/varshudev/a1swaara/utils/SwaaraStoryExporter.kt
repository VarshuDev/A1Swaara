package com.varshudev.a1swaara.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.nio.ByteBuffer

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

    /** Generates the 720x1280 Story Card bitmap */
    suspend fun createStoryCardBitmap(
        context: Context,
        title: String,
        artist: String,
        artworkUrl: String?,
        frameIndex: Int = 0
    ): Bitmap = withContext(Dispatchers.IO) {
        val width = 720
        val height = 1280
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Dark Gradient Canvas Backdrop
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(0xFF08080C.toInt(), 0xFF141422.toInt(), 0xFF050508.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Ambient Neon Magenta & Violet Glow Orbs
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x33FF2DAA.toInt()
        }
        canvas.drawCircle(width * 0.25f, height * 0.35f, 280f, glowPaint)
        glowPaint.color = 0x2E8B35FF.toInt()
        canvas.drawCircle(width * 0.75f, height * 0.58f, 300f, glowPaint)

        // 3. Top A1 SWAARA Branding Glass Capsule
        val badgeRect = RectF(width / 2f - 180f, 120f, width / 2f + 180f, 180f)
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99191924.toInt()
        }
        canvas.drawRoundRect(badgeRect, 30f, 30f, badgeBg)

        val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0x40FFFFFF.toInt()
        }
        canvas.drawRoundRect(badgeRect, 30f, 30f, badgeBorder)

        val brandTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("A1 SWAARA STUDIO", width / 2f, 158f, brandTextPaint)

        // 4. Central Album Artwork Card
        val cardSize = 500f
        val artLeft = (width - cardSize) / 2f
        val artTop = height * 0.22f
        val artRect = RectF(artLeft, artTop, artLeft + cardSize, artTop + cardSize)

        val artBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = 0x80FF2DAA.toInt()
        }
        canvas.drawRoundRect(artRect, 36f, 36f, artBorder)

        val rawArtworkBmp = loadArtworkBitmap(context, artworkUrl)
        if (rawArtworkBmp != null) {
            val roundedBmp = getRoundedCornerBitmap(rawArtworkBmp, 36f)
            val srcRect = Rect(0, 0, roundedBmp.width, roundedBmp.height)
            canvas.drawBitmap(roundedBmp, srcRect, artRect, Paint(Paint.FILTER_BITMAP_FLAG))
            if (roundedBmp != rawArtworkBmp) roundedBmp.recycle()
            rawArtworkBmp.recycle()
        } else {
            val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF191924.toInt()
            }
            canvas.drawRoundRect(artRect, 36f, 36f, cardBg)
            val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = 0x60FF2DAA.toInt()
            }
            val cx = width / 2f
            val cy = artTop + cardSize / 2f
            canvas.drawCircle(cx, cy, 120f, discPaint)
            canvas.drawCircle(cx, cy, 75f, discPaint)
            discPaint.style = Paint.Style.FILL
            discPaint.color = 0xFFFF2DAA.toInt()
            canvas.drawCircle(cx, cy, 22f, discPaint)
        }

        // 5. Track Title & Artist
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 40f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val safeTitle = if (title.length > 26) title.take(24) + "..." else title
        canvas.drawText(safeTitle, width / 2f, height * 0.70f, titlePaint)

        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFA0A0B5.toInt()
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        val safeArtist = if (artist.length > 32) artist.take(30) + "..." else artist
        canvas.drawText(safeArtist, width / 2f, height * 0.74f, artistPaint)

        // 6. Dynamic Equalizer Waveform Bars
        val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 10f
            color = 0xFF20CFFF.toInt()
        }
        val barCount = 11
        val startX = width / 2f - (barCount * 28f) / 2f
        val baseHeights = floatArrayOf(25f, 55f, 38f, 80f, 48f, 95f, 52f, 70f, 32f, 60f, 25f)

        for (idx in 0 until barCount) {
            val phase = (frameIndex * 0.25f + idx * 0.5f)
            val scale = (0.35f + 0.65f * kotlin.math.abs(kotlin.math.sin(phase.toDouble()))).toFloat()
            val barH = baseHeights[idx] * scale
            val x = startX + (idx * 28f)
            canvas.drawLine(x, height * 0.83f - barH / 2f, x, height * 0.83f + barH / 2f, eqPaint)
        }

        // 7. Bottom Stamp
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99FFFFFF.toInt()
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Listen in Ultra HQ (320 kbps) on A1 Swaara", width / 2f, height - 90f, footerPaint)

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

            for (frame in 0 until totalFrames) {
                frameCanvas.drawBitmap(scaledBase, 0f, 0f, null)

                for (idx in 0 until barCount) {
                    val phase = (frame * 0.25f + idx * 0.5f)
                    val scale = (0.35f + 0.65f * kotlin.math.abs(kotlin.math.sin(phase.toDouble()))).toFloat()
                    val barH = baseHeights[idx] * scale * eqAmplitudeScale
                    val x = startX + (idx * 26f)
                    frameCanvas.drawLine(x, eqCenterY - barH / 2f, x, eqCenterY + barH / 2f, eqPaint)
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
        onProgress: (Int) -> Unit = {}
    ): File? = withContext(Dispatchers.IO) {
        val width = 720
        val height = 1280
        var baseBitmap: Bitmap? = null
        try {
            onProgress(5)
            baseBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val baseCanvas = Canvas(baseBitmap)

            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(0xFF08080C.toInt(), 0xFF141422.toInt(), 0xFF050508.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            baseCanvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FF2DAA.toInt() }
            baseCanvas.drawCircle(width * 0.25f, height * 0.35f, 280f, glowPaint)
            glowPaint.color = 0x2E8B35FF.toInt()
            baseCanvas.drawCircle(width * 0.75f, height * 0.58f, 300f, glowPaint)

            val badgeRect = RectF(width / 2f - 180f, 120f, width / 2f + 180f, 180f)
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99191924.toInt() }
            baseCanvas.drawRoundRect(badgeRect, 30f, 30f, badgeBg)

            val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = 0x40FFFFFF.toInt()
            }
            baseCanvas.drawRoundRect(badgeRect, 30f, 30f, badgeBorder)

            val brandTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                textSize = 24f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            baseCanvas.drawText("A1 SWAARA STUDIO", width / 2f, 158f, brandTextPaint)

            val cardSize = 500f
            val artLeft = (width - cardSize) / 2f
            val artTop = height * 0.22f
            val artRect = RectF(artLeft, artTop, artLeft + cardSize, artTop + cardSize)

            val artBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4f
                color = 0x80FF2DAA.toInt()
            }
            baseCanvas.drawRoundRect(artRect, 36f, 36f, artBorder)

            val rawArtworkBmp = loadArtworkBitmap(context, artworkUrl)
            if (rawArtworkBmp != null) {
                val roundedBmp = getRoundedCornerBitmap(rawArtworkBmp, 36f)
                val srcRect = Rect(0, 0, roundedBmp.width, roundedBmp.height)
                baseCanvas.drawBitmap(roundedBmp, srcRect, artRect, Paint(Paint.FILTER_BITMAP_FLAG))
                if (roundedBmp != rawArtworkBmp) roundedBmp.recycle()
                rawArtworkBmp.recycle()
            } else {
                val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF191924.toInt() }
                baseCanvas.drawRoundRect(artRect, 36f, 36f, cardBg)
                androidx.appcompat.content.res.AppCompatResources.getDrawable(context, R.drawable.musical_notes)?.let { drawable ->
                    val iconSize = 120
                    val left = (width - iconSize) / 2
                    val top = (artTop + 220f).toInt()
                    drawable.setBounds(left, top, left + iconSize, top + iconSize)
                    drawable.setTint(0xFFFF2DAA.toInt())
                    drawable.draw(baseCanvas)
                }
            }

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                textSize = 40f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            val safeTitle = if (title.length > 26) title.take(24) + "..." else title
            baseCanvas.drawText(safeTitle, width / 2f, height * 0.70f, titlePaint)

            val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFA0A0B5.toInt()
                textSize = 26f
                textAlign = Paint.Align.CENTER
            }
            val safeArtist = if (artist.length > 32) artist.take(30) + "..." else artist
            baseCanvas.drawText(safeArtist, width / 2f, height * 0.74f, artistPaint)

            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x99FFFFFF.toInt()
                textSize = 22f
                textAlign = Paint.Align.CENTER
            }
            baseCanvas.drawText("Listen in Ultra HQ (320 kbps) on A1 Swaara", width / 2f, height - 90f, footerPaint)

            return@withContext encodeBitmapToMp4Reel(
                context = context,
                baseBitmap = baseBitmap,
                filePrefix = "swaara_story",
                durationSeconds = durationSeconds,
                snippetStartSec = snippetStartSec,
                videoId = videoId,
                eqColorInt = 0xFF20CFFF.toInt(),
                eqCenterYFraction = 0.83f,
                eqAmplitudeScale = 1.0f,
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
        videoId: String? = null
    ) = withContext(Dispatchers.IO) {
        try {
            val bitmap = createStoryCardBitmap(context, title, artist, artworkUrl)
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
        artworkUrl: String?
    ) = withContext(Dispatchers.IO) {
        try {
            val bitmap = createStoryCardBitmap(context, title, artist, artworkUrl)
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

        // 3. Elevated Frosted Summary Sheet
        val sheetMargin = 86f
        val sheetRect = RectF(sheetMargin, 240f, width - sheetMargin, height - 230f)
        val sheetBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (edition.isLightSurface) 0x58FFFFFF.toInt() else 0x1AFFFFFF.toInt()
        }
        canvas.drawRoundRect(sheetRect, 72f, 72f, sheetBg)
        val sheetBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = if (edition.isLightSurface) 0x26000000 else 0x2EFFFFFF
        }
        canvas.drawRoundRect(sheetRect, 72f, 72f, sheetBorder)

        // 4. Real Overlapping Artist & Song Cover Artworks + Header Title
        val innerLeft = sheetMargin + 68f
        val topY = 316f
        val artSize = 230f
        val artistUrl = summary.topArtists.firstOrNull()?.thumbnailUrl
        val songUrl = summary.topSongs.firstOrNull()?.thumbnailUrl
        val artistBmp = loadArtworkBitmap(context, artistUrl)
        val songBmp = loadArtworkBitmap(context, songUrl)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 8f
            color = edition.chipBgHex.toInt()
        }

        fun drawCoverBox(bmp: Bitmap?, left: Float, top: Float, labelFallback: String) {
            val dst = RectF(left, top, left + artSize, top + artSize)
            if (bmp != null) {
                val rounded = getRoundedCornerBitmap(bmp, 44f)
                canvas.drawBitmap(rounded, Rect(0, 0, rounded.width, rounded.height), dst, Paint(Paint.FILTER_BITMAP_FLAG))
                if (rounded != bmp) rounded.recycle()
                bmp.recycle()
            } else {
                canvas.drawRoundRect(dst, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = edition.chipBgHex.toInt() })
                val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = edition.chipTextHex.toInt()
                    textSize = 84f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(labelFallback.take(2).uppercase(), dst.centerX(), dst.centerY() + 28f, monoPaint)
            }
            canvas.drawRoundRect(dst, 44f, 44f, borderPaint)
        }

        drawCoverBox(artistBmp, innerLeft, topY, summary.topArtists.firstOrNull()?.name ?: "S1")
        drawCoverBox(songBmp, innerLeft + 165f, topY + 72f, summary.topSongs.firstOrNull()?.title ?: "SW")

        val brandSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = edition.subTextHex.toInt()
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.RIGHT
        }
        val titleBigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = edition.textHex.toInt()
            textSize = 62f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.RIGHT
        }
        val innerRight = width - sheetMargin - 68f
        canvas.drawText("A1 SWAARA", innerRight, topY + 46f, brandSubPaint)
        val wrapHeading = if (summary.isCommunityFallback) "Global ${summary.year}" else summary.timeframe.label
        canvas.drawText(wrapHeading, innerRight, topY + 122f, titleBigPaint)

        // 5. Top Artists & Top Songs Dual Editorial Columns
        val listStartY = topY + 420f
        val colGap = 40f
        val colWidth = (innerRight - innerLeft - colGap) / 2f
        val col2Left = innerLeft + colWidth + colGap

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = edition.subTextHex.toInt()
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = edition.textHex.toInt()
            textSize = 34f
            typeface = Typeface.DEFAULT_BOLD
        }

        canvas.drawText("TOP ARTISTS", innerLeft, listStartY, headerPaint)
        canvas.drawText("TOP SONGS", col2Left, listStartY, headerPaint)

        fun ellipsize(text: String, maxChars: Int = 17): String {
            return if (text.length > maxChars) text.take(maxChars - 1).trimEnd() + "…" else text
        }

        for (i in 0 until 5) {
            val y = listStartY + 68f + i * 74f
            summary.topArtists.getOrNull(i)?.let { ar ->
                canvas.drawText("${i + 1}  ${ellipsize(ar.name)}", innerLeft, y, rowPaint)
            }
            summary.topSongs.getOrNull(i)?.let { song ->
                canvas.drawText("${i + 1}  ${ellipsize(song.title)}", col2Left, y, rowPaint)
            }
        }

        // 6. Divider + Minutes Listened & Audio Persona Footer inside Card
        val dividerY = listStartY + 485f
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 3f
            color = (0x38 shl 24) or (edition.subTextHex.toInt() and 0x00FFFFFF)
        }
        canvas.drawLine(innerLeft, dividerY, innerRight, dividerY, divPaint)

        val statLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = edition.subTextHex.toInt()
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
        }
        val statBigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = edition.textHex.toInt()
            textSize = 96f
            typeface = Typeface.DEFAULT_BOLD
        }
        val minsFormatted = java.text.NumberFormat.getIntegerInstance().format(summary.totalMinutes)
        canvas.drawText("MINUTES LISTENED", innerLeft, dividerY + 66f, statLabelPaint)
        canvas.drawText(minsFormatted, innerLeft, dividerY + 168f, statBigPaint)

        val personaRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = edition.subTextHex.toInt()
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.RIGHT
        }
        val personaValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = edition.textHex.toInt()
            textSize = 42f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("AUDIO AURA", innerRight, dividerY + 102f, personaRightPaint)
        canvas.drawText(summary.persona.title, innerRight, dividerY + 162f, personaValPaint)

        // 7. Outer Footer Mark
        val outerFooter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = edition.textHex.toInt()
            alpha = 200
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("swaara.devs.li  •  A1 Swaara Wrap", width / 2f, height - 110f, outerFooter)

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

        val (bgTop, bgBot, accentHex) = when (template.mood) {
            WrappedMemeMood.ROAST -> Triple(0xFF210713.toInt(), 0xFF0A0810.toInt(), 0xFFFF3B6B.toInt())
            WrappedMemeMood.FUNNY -> Triple(0xFF200A3C.toInt(), 0xFF0B0816.toInt(), 0xFFFFD60A.toInt())
            WrappedMemeMood.SAD -> Triple(0xFF071026.toInt(), 0xFF130D24.toInt(), 0xFF74A4FF.toInt())
            WrappedMemeMood.ALL -> Triple(0xFF14101A.toInt(), 0xFF0B0B11.toInt(), 0xFFD6FF38.toInt())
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

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        val moodTag = if (template.mood == WrappedMemeMood.ALL) "DESI MEME WRAP" else "${template.mood.label.uppercase()} WRAP"
        canvas.drawText("A1 SWAARA  •  $moodTag ${summary.year}", width / 2f, 210f, headerPaint)

        val cardLeft = 72f
        val cardRight = width - 72f
        val cardW = cardRight - cardLeft
        val textPad = 44f
        val availTextW = (cardW - textPad * 2).toInt().coerceAtLeast(100)

        val isCinema = cardStyle == WrappedMemeCardStyle.CINEMA_DARK
        val topPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isCinema) 0xFFFFFFFF.toInt() else 0xFF111116.toInt()
            textSize = 42f
            typeface = Typeface.DEFAULT_BOLD
        }
        val topText = topCaption.trim().ifBlank { template.topCaption }
        @Suppress("DEPRECATION")
        val topLayout = StaticLayout.Builder.obtain(topText, 0, topText.length, topPaint, availTextW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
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
        val boxH = drawImgH.coerceIn(380f, maxBoxH)

        val statText = "${summary.streakDays}d • ${summary.peakHourLabel}"
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (cardStyle) {
                WrappedMemeCardStyle.WRAPPED_CLASH -> 0xFFD6FF38.toInt()
                WrappedMemeCardStyle.VIRAL_POST -> 0xFF6B6B7A.toInt()
                WrappedMemeCardStyle.CINEMA_DARK -> 0xB8FFFFFF.toInt()
            }
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.RIGHT
        }
        val statReserveW = pillTextPaint.measureText(statText) + 46f

        val botPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isCinema) 0xFFFFE59E.toInt() else 0xFF2D2D38.toInt()
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
        }
        val botText = bottomCaption.trim().ifBlank { template.bottomCaption }
        @Suppress("DEPRECATION")
        val botLayout = StaticLayout.Builder.obtain(botText, 0, botText.length, botPaint, (availTextW - statReserveW).toInt().coerceAtLeast(180))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()

        val topBarH = when (cardStyle) {
            WrappedMemeCardStyle.WRAPPED_CLASH -> 78f
            WrappedMemeCardStyle.VIRAL_POST -> 124f
            WrappedMemeCardStyle.CINEMA_DARK -> 92f
        }
        val cardHeight = topBarH + 28f + topLayout.height + 28f + boxH + 28f + botLayout.height + 52f
        val cardTop = ((height - cardHeight) / 2f).coerceIn(240f, 520f)
        val cardRect = RectF(cardLeft, cardTop, cardRight, cardTop + cardHeight)

        val cardBgColor = when (cardStyle) {
            WrappedMemeCardStyle.WRAPPED_CLASH -> 0xFFFCFCFE.toInt()
            WrappedMemeCardStyle.VIRAL_POST -> 0xFFFFFDF8.toInt()
            WrappedMemeCardStyle.CINEMA_DARK -> 0xFF121017.toInt()
        }
        canvas.drawRoundRect(cardRect, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBgColor })
        canvas.drawRoundRect(
            cardRect,
            44f,
            44f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = if (cardStyle == WrappedMemeCardStyle.WRAPPED_CLASH) 5f else 3f
                color = if (cardStyle == WrappedMemeCardStyle.VIRAL_POST) 0x24000000 else accentHex
            }
        )

        var yCursor = cardTop
        when (cardStyle) {
            WrappedMemeCardStyle.WRAPPED_CLASH -> {
                val clipPath = Path().apply {
                    addRoundRect(RectF(cardLeft, cardTop, cardRight, cardTop + topBarH), floatArrayOf(44f, 44f, 44f, 44f, 0f, 0f, 0f, 0f), Path.Direction.CW)
                }
                canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawRect(cardLeft, cardTop, cardRight, cardTop + topBarH, Paint().apply { color = accentHex })
                canvas.restore()

                val barInk = if (template.mood == WrappedMemeMood.ROAST) 0xFFFFFFFF.toInt() else 0xFF111114.toInt()
                val ribbonLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = barInk
                    textSize = 27f
                    typeface = Typeface.DEFAULT_BOLD
                }
                canvas.drawText("$moodBadge  •  ${template.title.uppercase()}", cardLeft + textPad, cardTop + 49f, ribbonLeft)

                val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = barInk
                    textSize = 25f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText(moodStamp, cardRight - textPad, cardTop + 49f, stampPaint)
                yCursor += topBarH + 28f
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
                    color = 0xFF6A6A7A.toInt()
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
                val tagRect = RectF(cardLeft + textPad, cardTop + 28f, cardLeft + textPad + 270f, cardTop + 76f)
                canvas.drawRoundRect(tagRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })
                canvas.drawText(moodBadge, tagRect.centerX(), tagRect.centerY() + 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF111114.toInt()
                    textSize = 24f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                })
                canvas.drawText(effectiveOrigin, cardRight - textPad, cardTop + 62f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xB8FFFFFF.toInt()
                    textSize = 26f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.RIGHT
                })
                yCursor += topBarH + 24f
            }
        }

        canvas.save()
        canvas.translate(cardLeft + textPad, yCursor)
        topLayout.draw(canvas)
        canvas.restore()
        yCursor += topLayout.height + 28f

        // Dark theater matte container preserving 100% uncropped aspect ratio of tall or wide memes
        val boxLeft = cardLeft + 22f
        val boxRect = RectF(boxLeft, yCursor, boxLeft + boxW, yCursor + boxH)
        canvas.drawRoundRect(boxRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0C0C11.toInt() })
        if (rawMemeBmp != null) {
            val imgLeft = boxRect.centerX() - drawImgW / 2f
            val imgTop = boxRect.centerY() - drawImgH / 2f
            val imgDst = RectF(imgLeft, imgTop, imgLeft + drawImgW, imgTop + drawImgH)
            val roundedMeme = getRoundedCornerBitmap(rawMemeBmp, 20f)
            canvas.drawBitmap(roundedMeme, Rect(0, 0, roundedMeme.width, roundedMeme.height), imgDst, Paint(Paint.FILTER_BITMAP_FLAG))
            if (roundedMeme !== rawMemeBmp) roundedMeme.recycle()
            rawMemeBmp.recycle()
        }
        yCursor += boxH + 28f

        canvas.save()
        canvas.translate(cardLeft + textPad, yCursor)
        botLayout.draw(canvas)
        canvas.restore()

        val footerPillPadX = if (cardStyle == WrappedMemeCardStyle.WRAPPED_CLASH) 18f else 0f
        if (cardStyle == WrappedMemeCardStyle.WRAPPED_CLASH) {
            val pillW = statText.let { pillTextPaint.measureText(it) } + footerPillPadX * 2f
            val pillRect = RectF(cardRight - textPad - pillW, yCursor - 4f, cardRight - textPad, yCursor + 36f)
            canvas.drawRoundRect(pillRect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111116.toInt() })
        }
        canvas.drawText(statText, cardRight - textPad - footerPillPadX, yCursor + 25f, pillTextPaint)

        val originPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            textSize = 27f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val originLabel = if (!originLabelOverride.isNullOrBlank()) effectiveOrigin else "${template.title} (${template.originShow})"
        canvas.drawText(originLabel, width / 2f, cardRect.bottom + 76f, originPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFDADAE6.toInt()
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val topSongTitle = summary.topSongs.firstOrNull()?.title?.take(24) ?: "A1 Swaara"
        canvas.drawText("#1 $topSongTitle  •  ${summary.totalMinutes} mins  •  swaara.devs.li", width / 2f, height - 110f, footerPaint)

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
