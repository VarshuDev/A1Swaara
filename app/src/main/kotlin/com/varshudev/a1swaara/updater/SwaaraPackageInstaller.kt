package com.varshudev.a1swaara.updater

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

/**
 * Modern Android PackageInstaller session orchestrator for A1 Swaara.
 *
 * Implements Google Play Store-style background self-updating:
 * - On Android 12+ (API 31+): Uses USER_ACTION_NOT_REQUIRED to install silently in the background
 *   without popping up the system package installer dialog, provided "Install unknown apps" is enabled.
 * - On Android 14+ (API 34+): Configures package source attributes.
 * - On Android 6-11 (API 23-30): Gracefully initiates the session and returns STATUS_PENDING_USER_ACTION
 *   or falls back to FileProvider Intent.ACTION_VIEW prompt.
 */
object SwaaraPackageInstaller {

    private const val TAG = "SwaaraPackageInstaller"
    const val ACTION_INSTALL_STATUS = "com.varshudev.a1swaara.action.INSTALL_STATUS"

    private val _pendingConfirmIntent = MutableStateFlow<Intent?>(null)
    val pendingConfirmIntent = _pendingConfirmIntent.asStateFlow()

    fun setPendingConfirmIntent(intent: Intent?) {
        _pendingConfirmIntent.value = intent
    }

    fun consumePendingConfirmIntent(): Intent? {
        val current = _pendingConfirmIntent.value
        _pendingConfirmIntent.value = null
        return current
    }

    /**
     * Checks if the app can install packages (i.e. user allowed "Install unknown apps" in Settings).
     */
    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    /**
     * Installs the specified [apkFile] using Android's PackageInstaller session API.
     *
     * @param context Application context
     * @param apkFile Target APK file to install
     * @param isSilent Whether to request silent background installation (USER_ACTION_NOT_REQUIRED)
     * @return Result indicating whether the install session was committed successfully
     */
    suspend fun installViaSession(
        context: Context,
        apkFile: File,
        isSilent: Boolean = true
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(apkFile.exists() && apkFile.canRead()) {
                "APK file not accessible: ${apkFile.absolutePath}"
            }

            val packageInstaller = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(apkFile.length())

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isSilent) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    setPackageSource(PackageInstaller.PACKAGE_SOURCE_OTHER)
                }
            }

            val sessionId = packageInstaller.createSession(params)
            val session = packageInstaller.openSession(sessionId)

            session.use { activeSession ->
                activeSession.openWrite("swaara_ota_${System.currentTimeMillis()}", 0, apkFile.length()).use { outStream ->
                    FileInputStream(apkFile).use { inStream ->
                        val buffer = ByteArray(64 * 1024)
                        var bytesRead: Int
                        while (inStream.read(buffer).also { bytesRead = it } != -1) {
                            outStream.write(buffer, 0, bytesRead)
                        }
                        outStream.flush()
                        activeSession.fsync(outStream)
                    }
                }

                val intent = Intent(context, SwaaraInstallStatusReceiver::class.java).apply {
                    action = ACTION_INSTALL_STATUS
                    putExtra("apk_path", apkFile.absolutePath)
                }

                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_MUTABLE
                    } else {
                        0
                    }
                )

                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    intent,
                    flags
                )

                Log.i(TAG, "Committing PackageInstaller session $sessionId for ${apkFile.name} (silent=$isSilent)")
                activeSession.commit(pendingIntent.intentSender)
            }

            sessionId
        }.onFailure { e ->
            Log.e(TAG, "Failed to commit PackageInstaller session", e)
        }
    }

    /**
     * Fallback installer launching standard Android Intent.ACTION_VIEW prompt.
     */
    fun installViaSystemPrompt(context: Context, apkFile: File) {
        try {
            val fileUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(fileUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch system install intent", e)
        }
    }

    /**
     * Helper to open the system Settings screen allowing the user to grant "Install unknown apps".
     */
    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val intent = Intent(
                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to open manage unknown apps settings", e)
            }
        }
    }
}
