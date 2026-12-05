package com.varshudev.a1swaara.updater

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.service.ServiceNotifications
import java.io.File

/**
 * BroadcastReceiver for handling Android PackageInstaller session results.
 *
 * Receives callbacks when silent self-installation succeeds, fails, or requires user confirmation.
 */
class SwaaraInstallStatusReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "SwaaraInstallReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != SwaaraPackageInstaller.ACTION_INSTALL_STATUS) {
            return
        }

        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "No status message"
        val apkPath = intent.getStringExtra("apk_path")

        Log.i(TAG, "PackageInstaller session status: $status ($message)")

        when (status) {
            PackageInstaller.STATUS_SUCCESS -> {
                Log.i(TAG, "A1 Swaara successfully updated in background!")
                // Clean up staged APK from cache
                if (!apkPath.isNullOrBlank()) {
                    runCatching {
                        val file = File(apkPath)
                        if (file.exists()) file.delete()
                    }
                }

                // Post subtle success notification
                ServiceNotifications.version.sendNotification(context) {
                    setSmallIcon(R.drawable.download)
                    setContentTitle("A1 Swaara Updated")
                    setContentText("A1 Swaara updated to the latest version in the background.")
                    setAutoCancel(true)
                    setPriority(NotificationCompat.PRIORITY_LOW)
                }
            }

            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                Log.i(TAG, "Package installation requires user confirmation")
                // On older Android or when permission wasn't pre-granted, launch the intent or post high-priority notif
                val confirmationIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }

                if (confirmationIntent != null) {
                    confirmationIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    SwaaraPackageInstaller.setPendingConfirmIntent(confirmationIntent)

                    val pendingIntent = PendingIntent.getActivity(
                        context,
                        2002,
                        confirmationIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or (
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
                        )
                    )

                    ServiceNotifications.version.sendNotification(context) {
                        setSmallIcon(R.drawable.download)
                        setContentTitle("A1 Swaara Update Ready")
                        setContentText("Tap to complete updating A1 Swaara.")
                        setContentIntent(pendingIntent)
                        setAutoCancel(true)
                        setPriority(NotificationCompat.PRIORITY_HIGH)
                        addAction(R.drawable.download, "Install Now", pendingIntent)
                    }
                }
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                Log.e(TAG, "Installation failed due to low storage")
            }

            PackageInstaller.STATUS_FAILURE_INVALID,
            PackageInstaller.STATUS_FAILURE_CONFLICT,
            PackageInstaller.STATUS_FAILURE -> {
                Log.e(TAG, "Installation failed: $status ($message)")
                // If silent installation failed, try falling back to system intent prompt if APK exists
                if (!apkPath.isNullOrBlank()) {
                    val apkFile = File(apkPath)
                    if (apkFile.exists()) {
                        Log.i(TAG, "Attempting fallback to standard system prompt for ${apkFile.name}")
                        SwaaraPackageInstaller.installViaSystemPrompt(context, apkFile)
                    }
                }
            }
        }
    }
}
