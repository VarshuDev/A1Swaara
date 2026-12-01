package com.varshudev.a1swaara.ui.screens.onboarding

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.varshudev.a1swaara.preferences.DataPreferences
import com.varshudev.a1swaara.ui.screens.SwaaraAppShell
import com.varshudev.a1swaara.updater.SwaaraForceUpdateDialog
import com.varshudev.a1swaara.updater.SwaaraUpdateManager
import com.varshudev.a1swaara.work.SwaaraOtaWorker

enum class SwaaraNavDestination {
    Splash,
    FeatureTour,
    Onboarding,
    MainShell
}

@Composable
fun SwaaraRootNavHost() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var destination by remember {
        val prefs = context.getSharedPreferences("swaara_prefs", android.content.Context.MODE_PRIVATE)
        val tourCompleted = prefs.getBoolean("tour_completed", false)
        val onboardingCompleted = prefs.getBoolean("onboarding_completed", false)
        mutableStateOf(
            if (tourCompleted && onboardingCompleted) SwaaraNavDestination.MainShell
            else SwaaraNavDestination.Splash
        )
    }

    val latestRelease by SwaaraUpdateManager.latestRelease.collectAsStateWithLifecycle()
    val updateInfo by SwaaraUpdateManager.updateInfo.collectAsStateWithLifecycle()
    val isUpdateAvailable by SwaaraUpdateManager.isUpdateAvailable.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        // Automatically check for OTA updates on startup.
        // When Background Auto-Updates are enabled (and not a mandatory forced lock), suppress modal/notif
        // and silently trigger the background delta worker instead—zero interruption like Play Store.
        val silentMode = DataPreferences.autoUpdateEnabled
        val update = SwaaraUpdateManager.checkForUpdates(
            context = context,
            forceCheck = false,
            suppressNotification = silentMode
        )
        if (update != null && silentMode && !update.forceUpdate) {
            SwaaraOtaWorker.triggerImmediate(context)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(targetState = destination, label = "swaaraNav") { dest ->
            when (dest) {
                SwaaraNavDestination.Splash -> {
                    SwaaraSplashScreen(
                        onSplashFinished = {
                            val prefs = context.getSharedPreferences("swaara_prefs", android.content.Context.MODE_PRIVATE)
                            val tourCompleted = prefs.getBoolean("tour_completed", false)
                            val onboardingCompleted = prefs.getBoolean("onboarding_completed", false)
                            destination = when {
                                !tourCompleted -> SwaaraNavDestination.FeatureTour
                                !onboardingCompleted -> SwaaraNavDestination.Onboarding
                                else -> SwaaraNavDestination.MainShell
                            }
                        }
                    )
                }
                SwaaraNavDestination.FeatureTour -> {
                    SwaaraFeatureTourScreen(
                        onTourCompleted = {
                            val prefs = context.getSharedPreferences("swaara_prefs", android.content.Context.MODE_PRIVATE)
                            val onboardingCompleted = prefs.getBoolean("onboarding_completed", false)
                            destination = if (!onboardingCompleted) SwaaraNavDestination.Onboarding else SwaaraNavDestination.MainShell
                        }
                    )
                }
                SwaaraNavDestination.Onboarding -> {
                    SwaaraOnboardingScreen(
                        onOnboardingFinished = {
                            destination = SwaaraNavDestination.MainShell
                        }
                    )
                }
                SwaaraNavDestination.MainShell -> {
                    SwaaraAppShell()
                }
            }
        }

        // OTA Update Modal Overlay (shown only when auto-update is off or update is forced)
        val shouldShowUpdateModal = showDialog &&
            isUpdateAvailable &&
            (updateInfo != null || latestRelease != null) &&
            (!DataPreferences.autoUpdateEnabled || updateInfo?.forceUpdate == true)

        if (shouldShowUpdateModal) {
            SwaaraForceUpdateDialog(
                release = latestRelease,
                updateInfo = updateInfo,
                onDismiss = {
                    showDialog = false
                    // Only enforce online lockout when a manifest explicitly requires a forced update
                    SwaaraUpdateManager.setMandatoryLock(updateInfo?.forceUpdate == true)
                }
            )
        }
    }
}
