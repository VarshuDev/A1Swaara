package com.varshudev.a1swaara.updater

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * High-performance, zero-dependency binary delta patch engine for A1 Swaara.
 *
 * Emulates Google Play Store's differential patching mechanism:
 * 1. Reads the currently installed base APK directly from [Context.getApplicationInfo().sourceDir].
 * 2. Applies a compact binary delta patch (~1 MB to 2.5 MB) downloaded from GitHub/Firebase.
 * 3. Reconstructs the target APK in app cache with 100% bit-exact fidelity.
 * 4. Verifies cryptographic SHA-256 integrity before signaling ready to install.
 */
object SwaaraDeltaPatcher {

    private const val TAG = "SwaaraDeltaPatcher"
    private const val MAGIC = "SWAARADIFF1\n"
    private const val OP_EOF: Byte = 0x00
    private const val OP_COPY: Byte = 0x01
    private const val OP_INSERT: Byte = 0x02
    private const val OP_DIFF: Byte = 0x03

    /**
     * Applies a delta patch to an [oldApk] file and writes the reconstructed APK to [outputApk].
     *
     * @param oldApk The base APK file (typically File(context.applicationInfo.sourceDir))
     * @param patchFile The downloaded delta patch file
     * @param outputApk Target file to write the reconstructed APK
     * @param expectedSha256 Expected SHA-256 hex string of the reconstructed APK
     * @param onProgress Optional progress callback (0..100)
     * @return Result containing reconstructed File on success, or Failure with reason
     */
    suspend fun applyPatch(
        oldApk: File,
        patchFile: File,
        outputApk: File,
        expectedSha256: String,
        onProgress: ((Int) -> Unit)? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(oldApk.exists() && oldApk.canRead()) {
                "Source APK does not exist or cannot be read: ${oldApk.absolutePath}"
            }
            require(patchFile.exists() && patchFile.canRead()) {
                "Patch file does not exist or cannot be read: ${patchFile.absolutePath}"
            }

            if (outputApk.exists()) {
                outputApk.delete()
            }
            outputApk.parentFile?.mkdirs()

            Log.i(TAG, "Starting delta patch: old=${oldApk.length()} bytes, patch=${patchFile.length()} bytes")

            val startTime = System.currentTimeMillis()

            FileInputStream(patchFile).use { fis ->
                BufferedInputStream(fis).use { bis ->
                    // 1. Read and verify magic header
                    val magicBytes = ByteArray(MAGIC.length)
                    var readTotal = 0
                    while (readTotal < magicBytes.size) {
                        val r = bis.read(magicBytes, readTotal, magicBytes.size - readTotal)
                        if (r == -1) break
                        readTotal += r
                    }

                    val magicStr = String(magicBytes, Charsets.US_ASCII)
                    require(magicStr == MAGIC) {
                        "Invalid patch magic. Expected $MAGIC, got $magicStr"
                    }

                    // 2. Read uncompressed header metadata
                    val headerDis = DataInputStream(bis)
                    val newSize = headerDis.readLong()
                    val targetSha256Header = headerDis.readUTF()

                    Log.i(TAG, "Patch header: newSize=$newSize bytes, targetSha256=$targetSha256Header")

                    // 3. Decompress instruction stream via GZIPInputStream
                    GZIPInputStream(bis).use { gzipStream ->
                        DataInputStream(BufferedInputStream(gzipStream)).use { dis ->
                            RandomAccessFile(oldApk, "r").use { oldRaf ->
                                FileOutputStream(outputApk).use { fos ->
                                    BufferedOutputStream(fos, 64 * 1024).use { out ->
                                        val digest = MessageDigest.getInstance("SHA-256")
                                        val buffer = ByteArray(64 * 1024)
                                        val diffBuffer = ByteArray(64 * 1024)
                                        var writtenBytes = 0L
                                        var lastProgress = -1

                                        while (true) {
                                            val op = dis.readByte()
                                            if (op == OP_EOF) {
                                                break
                                            }

                                            when (op) {
                                                OP_COPY -> {
                                                    // Copy verbatim chunk from old APK
                                                    val offset = dis.readLong()
                                                    val length = dis.readInt()
                                                    require(offset >= 0L && length >= 0) {
                                                        "Corrupt OP_COPY bounds: offset=$offset, length=$length"
                                                    }
                                                    oldRaf.seek(offset)
                                                    var remaining = length
                                                    while (remaining > 0) {
                                                        val toRead = minOf(remaining, buffer.size)
                                                        oldRaf.readFully(buffer, 0, toRead)
                                                        out.write(buffer, 0, toRead)
                                                        digest.update(buffer, 0, toRead)
                                                        writtenBytes += toRead
                                                        remaining -= toRead
                                                    }
                                                }

                                                OP_INSERT -> {
                                                    // Insert literal bytes from patch
                                                    val length = dis.readInt()
                                                    require(length >= 0) {
                                                        "Corrupt OP_INSERT length: $length"
                                                    }
                                                    var remaining = length
                                                    while (remaining > 0) {
                                                        val toRead = minOf(remaining, buffer.size)
                                                        dis.readFully(buffer, 0, toRead)
                                                        out.write(buffer, 0, toRead)
                                                        digest.update(buffer, 0, toRead)
                                                        writtenBytes += toRead
                                                        remaining -= toRead
                                                    }
                                                }

                                                OP_DIFF -> {
                                                    // Byte-by-byte delta: (old + diff) mod 256
                                                    val offset = dis.readLong()
                                                    val length = dis.readInt()
                                                    require(offset >= 0L && length >= 0) {
                                                        "Corrupt OP_DIFF bounds: offset=$offset, length=$length"
                                                    }
                                                    oldRaf.seek(offset)
                                                    var remaining = length
                                                    while (remaining > 0) {
                                                        val toRead = minOf(remaining, buffer.size)
                                                        oldRaf.readFully(buffer, 0, toRead)
                                                        dis.readFully(diffBuffer, 0, toRead)
                                                        for (i in 0 until toRead) {
                                                            buffer[i] = ((buffer[i].toInt() + diffBuffer[i].toInt()) and 0xFF).toByte()
                                                        }
                                                        out.write(buffer, 0, toRead)
                                                        digest.update(buffer, 0, toRead)
                                                        writtenBytes += toRead
                                                        remaining -= toRead
                                                    }
                                                }

                                                else -> {
                                                    error("Unknown delta opcode: $op at offset $writtenBytes")
                                                }
                                            }

                                            if (newSize > 0) {
                                                val progress = ((writtenBytes * 100) / newSize).toInt()
                                                if (progress != lastProgress) {
                                                    lastProgress = progress
                                                    onProgress?.invoke(progress)
                                                }
                                            }
                                        }

                                        out.flush()

                                        // Verify size
                                        require(writtenBytes == newSize) {
                                            "Reconstructed APK size mismatch: expected $newSize, got $writtenBytes"
                                        }

                                        // Verify SHA-256
                                        val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                                        val expectedClean = expectedSha256.trim().lowercase()
                                        val targetClean = targetSha256Header.trim().lowercase()

                                        if (expectedClean.isNotBlank() && !actualSha256.equals(expectedClean, ignoreCase = true)) {
                                            throw SecurityException("SHA-256 mismatch against expected hash! Expected: $expectedClean, Actual: $actualSha256")
                                        }
                                        if (targetClean.isNotBlank() && !actualSha256.equals(targetClean, ignoreCase = true)) {
                                            throw SecurityException("SHA-256 mismatch against patch header! Expected: $targetClean, Actual: $actualSha256")
                                        }

                                        val duration = System.currentTimeMillis() - startTime
                                        Log.i(TAG, "Delta patch successfully applied in ${duration}ms! Reconstructed size: $writtenBytes bytes, SHA256=$actualSha256")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            outputApk
        }.onFailure { e ->
            Log.e(TAG, "Delta patching failed", e)
            if (outputApk.exists()) {
                outputApk.delete()
            }
        }
    }

    /**
     * Computes the SHA-256 checksum of a file in hex format.
     */
    fun calculateSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(64 * 1024)
            var bytesRead: Int
            while (fis.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
