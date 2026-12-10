package com.varshudev.a1swaara.ui.screens.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.varshudev.a1swaara.LocalPlayerServiceBinder
import com.varshudev.a1swaara.cloud.SwaaraTimeCapsuleEngine
import com.varshudev.a1swaara.preferences.DataPreferences
import com.varshudev.a1swaara.ui.components.SwaaraTimeCapsuleRevealDialog
import com.varshudev.a1swaara.ui.screens.SwaaraAppShell
import com.varshudev.a1swaara.utils.playTrackWithService
import com.varshudev.a1swaara.updater.SwaaraForceUpdateDialog
import com.varshudev.a1swaara.updater.SwaaraPackageInstaller
import com.varshudev.a1swaara.updater.SwaaraUpdateManager
import com.varshudev.a1swaara.updater.UpdateDownloadState
import kotlinx.coroutines.launch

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
        val tourV2Seen = prefs.getBoolean("tour_v2_seen", false)
        val onboardingCompleted = prefs.getBoolean("onboarding_completed", false)
        mutableStateOf(
            if (tourCompleted && tourV2Seen && onboardingCompleted) SwaaraNavDestination.MainShell
            else SwaaraNavDestination.Splash
        )
    }

    val latestRelease by SwaaraUpdateManager.latestRelease.collectAsStateWithLifecycle()
    val updateInfo by SwaaraUpdateManager.updateInfo.collectAsStateWithLifecycle()
    val isUpdateAvailable by SwaaraUpdateManager.isUpdateAvailable.collectAsStateWithLifecycle()
    val downloadState by SwaaraUpdateManager.downloadState.collectAsStateWithLifecycle()
    val pendingConfirmIntent by SwaaraPackageInstaller.pendingConfirmIntent.collectAsStateWithLifecycle()
    val pendingCapsuleReveal by SwaaraTimeCapsuleEngine.pendingUnlockReveal.collectAsStateWithLifecycle()
    val binder = LocalPlayerServiceBinder.current
    val coroutineScope = rememberCoroutineScope()
    var showDialog by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        // Automatically check for OTA updates on startup and download immediately in-app when enabled.
        val silentMode = DataPreferences.autoUpdateEnabled
        val update = SwaaraUpdateManager.checkForUpdates(
            context = context,
            forceCheck = false,
            suppressNotification = silentMode
        )
        if (update != null && silentMode && !update.forceUpdate) {
            SwaaraUpdateManager.autoDownloadAndStage(context, update, isSilentSession = true)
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
                            val tourV2Seen = prefs.getBoolean("tour_v2_seen", false)
                            val onboardingCompleted = prefs.getBoolean("onboarding_completed", false)
                            destination = when {
                                !tourCompleted || !tourV2Seen -> SwaaraNavDestination.FeatureTour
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

        // Secret Time Capsule Unlock Celebration Modal
        val activeCapsule = pendingCapsuleReveal
        if (activeCapsule != null && destination == SwaaraNavDestination.MainShell && !shouldShowUpdateModal) {
            SwaaraTimeCapsuleRevealDialog(
                capsule = activeCapsule,
                onPlayCapsule = { cap ->
                    playTrackWithService(
                        context = context,
                        binder = binder,
                        videoId = cap.songId,
                        title = cap.songTitle,
                        artist = cap.artistName,
                        thumbnailUrl = cap.artworkUrl,
                        durationText = null
                    )
                },
                onDismiss = { SwaaraTimeCapsuleEngine.dismissRevealDialog() }
            )
        }

        // Sleek floating auto-OTA status / 1-tap install banner when background download/patch is active
        val statusText: String? = when (val st = downloadState) {
            is UpdateDownloadState.Downloading ->
                if (st.isDelta) "Auto-updating (Delta) • ${st.percent}%" else "Auto-downloading update • ${st.percent}%"
            is UpdateDownloadState.Patching -> "Applying delta patch • ${st.percent}%"
            is UpdateDownloadState.ReadyToInstall -> "Update v${updateInfo?.version ?: "Ready"} downloaded • Tap to install"
            else -> if (pendingConfirmIntent != null) "Update ready • Tap to confirm install" else null
        }
        val showPill = statusText != null && !shouldShowUpdateModal && destination == SwaaraNavDestination.MainShell
        AnimatedVisibility(
            visible = showPill,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp, start = 16.dp, end = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xEE14141C))
                    .border(1.dp, Color(0x6620CFFF), RoundedCornerShape(16.dp))
                    .clickable(
                        enabled = downloadState is UpdateDownloadState.ReadyToInstall || pendingConfirmIntent != null
                    ) {
                        val confirm = SwaaraPackageInstaller.consumePendingConfirmIntent()
                        if (confirm != null) {
                            runCatching { context.startActivity(confirm) }
                        } else if (downloadState is UpdateDownloadState.ReadyToInstall) {
                            val file = (downloadState as UpdateDownloadState.ReadyToInstall).apkFile
                            coroutineScope.launch {
                                val res = SwaaraPackageInstaller.installViaSession(context, file, isSilent = false)
                                if (res.isFailure) {
                                    SwaaraUpdateManager.installApk(context, file)
                                }
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (downloadState is UpdateDownloadState.Downloading || downloadState is UpdateDownloadState.Patching) {
                    CircularProgressIndicator(
                        color = Color(0xFF20CFFF),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = statusText.orEmpty(),
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
