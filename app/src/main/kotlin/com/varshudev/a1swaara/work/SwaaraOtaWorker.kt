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
                .build()

            val request = OneTimeWorkRequestBuilder<SwaaraOtaWorker>()
                .setConstraints(constraints)
                .build()

            workManager.enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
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

            val ok = SwaaraUpdateManager.autoDownloadAndStage(
                context = applicationContext,
                update = update,
                isSilentSession = true
            )
            return@withContext if (ok) Result.success() else Result.retry()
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
