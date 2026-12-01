package com.varshudev.a1swaara.work

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.varshudev.a1swaara.BuildConfig
import com.varshudev.a1swaara.preferences.DataPreferences
import com.varshudev.a1swaara.updater.SwaaraDeltaPatcher
import com.varshudev.a1swaara.updater.SwaaraPackageInstaller
import com.varshudev.a1swaara.updater.SwaaraUpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Autonomous WorkManager worker for Google Play Store-style background OTA auto-updates.
 *
 * Runs periodically (e.g. daily, constrained to unmetered Wi-Fi and battery not low):
 * 1. Checks if auto-updates are enabled in [DataPreferences.autoUpdateEnabled].
 * 2. Fetches update info from Firestore or GitHub version.json.
 * 3. Track A (Fast Delta): If a delta patch matching current versionCode exists, downloads only
 *    the ~1.5 MB patch, reconstructs the target APK using [SwaaraDeltaPatcher], verifies SHA-256,
 *    and stages silent background installation via [SwaaraPackageInstaller].
 * 4. Fallback: If no delta patch is available, or if delta application fails, optionally downloads
 *    the full APK and stages installation.
 */
class SwaaraOtaWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        private const val TAG = "SwaaraOtaWorker"
        private const val WORK_NAME = "swaara_background_ota_worker"
        private const val IMMEDIATE_WORK_NAME = "swaara_background_ota_immediate"

        /**
         * Triggers a silent one-time background delta OTA update immediately when constraints are met.
         */
        fun triggerImmediate(context: Context) = runCatching {
            if (!DataPreferences.autoUpdateEnabled) return@runCatching
            val workManager = WorkManager.getInstance(context)

            val networkType = if (DataPreferences.otaWifiOnly) {
                NetworkType.UNMETERED
            } else {
                NetworkType.CONNECTED
            }

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(networkType)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = OneTimeWorkRequestBuilder<SwaaraOtaWorker>()
                .setConstraints(constraints)
                .build()

            workManager.enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                request
            )
            Log.i(TAG, "Triggered immediate silent background delta OTA worker")
        }.onFailure {
            Log.e(TAG, "Failed to enqueue immediate SwaaraOtaWorker", it)
        }

        /**
         * Enqueues or updates the periodic background OTA worker with user-configured constraints.
         */
        fun upsert(context: Context, updateExisting: Boolean = false) = runCatching {
            val workManager = WorkManager.getInstance(context)

            if (!DataPreferences.autoUpdateEnabled) {
                workManager.cancelUniqueWork(WORK_NAME)
                Log.i(TAG, "SwaaraOtaWorker cancelled (autoUpdateEnabled=false)")
                return@runCatching
            }

            val networkType = if (DataPreferences.otaWifiOnly) {
                NetworkType.UNMETERED
            } else {
                NetworkType.CONNECTED
            }

            val constraintsBuilder = Constraints.Builder()
                .setRequiredNetworkType(networkType)
                .setRequiresBatteryNotLow(true)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                constraintsBuilder.setRequiresDeviceIdle(false)
            }

            val request = PeriodicWorkRequestBuilder<SwaaraOtaWorker>(
                12,
                TimeUnit.HOURS
            ).setConstraints(constraintsBuilder.build()).build()

            workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                if (updateExisting) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
                request
            )
            Log.i(TAG, "SwaaraOtaWorker scheduled successfully (wifiOnly=${DataPreferences.otaWifiOnly})")
        }.onFailure {
            Log.e(TAG, "Failed to schedule SwaaraOtaWorker", it)
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!DataPreferences.autoUpdateEnabled) {
            Log.i(TAG, "Background auto-updates disabled by user setting; skipping")
            return@withContext Result.success()
        }

        try {
            Log.i(TAG, "Executing background OTA check...")
            val update = SwaaraUpdateManager.checkForUpdates(
                applicationContext,
                forceCheck = true,
                showToastIfUpToDate = false,
                suppressNotification = true
            )
            if (update == null) {
                Log.i(TAG, "No update available; app is current (v${BuildConfig.VERSION_NAME})")
                return@withContext Result.success()
            }

            val currentVersionCode = BuildConfig.VERSION_CODE
            val updateDir = File(applicationContext.cacheDir, "updates").apply { mkdirs() }
            val targetApk = File(updateDir, "A1_Swaara_v${update.version}.apk")

            // Check if delta patch is available for our current versionCode
            val matchingPatch = update.patches.firstOrNull { it.fromVersionCode == currentVersionCode }

            var stagingApkSuccess = false

            if (matchingPatch != null && matchingPatch.patchUrl.isNotBlank()) {
                Log.i(TAG, "Found Track A delta patch for v$currentVersionCode -> v${update.version} (${matchingPatch.patchSizeBytes} bytes)")
                val patchFile = File(updateDir, "patch_${currentVersionCode}_to_${update.versionCode}.tmp")

                val downloadOk = downloadFile(matchingPatch.patchUrl, patchFile)
                if (downloadOk) {
                    val patchResult = SwaaraDeltaPatcher.applyPatch(
                        oldApk = File(applicationContext.applicationInfo.sourceDir),
                        patchFile = patchFile,
                        outputApk = targetApk,
                        expectedSha256 = update.sha256
                    )

                    patchFile.delete() // Clean temp patch file

                    if (patchResult.isSuccess) {
                        Log.i(TAG, "Delta reconstruction succeeded! Proceeding to silent installation")
                        stagingApkSuccess = true
                    } else {
                        Log.w(TAG, "Delta patch application failed; falling back to full APK download: ${patchResult.exceptionOrNull()?.message}")
                    }
                }
            }

            // Fallback: If delta wasn't available or failed, and auto-download is permitted
            if (!stagingApkSuccess && update.downloadUrl.isNotBlank()) {
                Log.i(TAG, "Falling back to Track B full APK download from ${update.downloadUrl}")
                val downloadOk = downloadFile(update.downloadUrl, targetApk)
                if (downloadOk) {
                    val expectedSha = update.sha256.trim()
                    if (expectedSha.isNotBlank()) {
                        val actualSha = SwaaraDeltaPatcher.calculateSha256(targetApk)
                        if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                            Log.e(TAG, "Full APK SHA-256 verification failed (expected $expectedSha, got $actualSha)")
                            targetApk.delete()
                            return@withContext Result.retry()
                        }
                    }
                    stagingApkSuccess = true
                }
            }

            if (stagingApkSuccess && targetApk.exists()) {
                Log.i(TAG, "Committing background PackageInstaller session for ${targetApk.name}")
                SwaaraPackageInstaller.installViaSession(applicationContext, targetApk, isSilent = true)
            }

            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Background OTA worker error", e)
            Result.retry()
        }
    }

    private fun downloadFile(url: String, destination: File): Boolean {
        return try {
            if (destination.exists()) destination.delete()

            val client = OkHttpClient.Builder()
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "A1Swaara-Android-BackgroundOTA")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
                val body = response.body
                body.byteStream().use { input ->
                    FileOutputStream(destination).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                        output.flush()
                    }
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed downloading file from $url", e)
            if (destination.exists()) destination.delete()
            false
        }
    }
}
