package com.varshudev.a1swaara.ui.screens.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.varshudev.a1swaara.BuildConfig
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.preferences.DataPreferences
import com.varshudev.a1swaara.service.ServiceNotifications
import com.varshudev.a1swaara.ui.components.themed.CircularProgressIndicator
import com.varshudev.a1swaara.ui.components.themed.DefaultDialog
import com.varshudev.a1swaara.ui.components.themed.SecondaryTextButton
import com.varshudev.a1swaara.ui.components.themed.TextFieldDialog
import com.varshudev.a1swaara.ui.screens.Route
import com.varshudev.a1swaara.utils.bold
import com.varshudev.a1swaara.utils.center
import com.varshudev.a1swaara.utils.hasPermission
import com.varshudev.a1swaara.utils.pendingIntent
import com.varshudev.a1swaara.utils.semiBold
import com.varshudev.a1swaara.utils.toast
import app.a1swaara.core.data.utils.Version
import app.a1swaara.core.data.utils.version
import app.a1swaara.core.ui.LocalAppearance
import app.a1swaara.core.ui.utils.isAtLeastAndroid13
import app.a1swaara.core.ui.utils.isCompositionLaunched
import app.a1swaara.providers.github.GitHub
import app.a1swaara.providers.github.models.Release
import app.a1swaara.providers.github.requests.releases
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.toJavaDuration

import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.varshudev.a1swaara.updater.SwaaraForceUpdateDialog
import com.varshudev.a1swaara.updater.SwaaraPackageInstaller
import com.varshudev.a1swaara.updater.SwaaraUpdateManager
import com.varshudev.a1swaara.work.SwaaraOtaWorker
import kotlinx.coroutines.launch

private val VERSION_NAME = BuildConfig.VERSION_NAME.substringBeforeLast("-")
private const val REPO_OWNER = "VarshuDev"
private const val REPO_NAME = "A1Swaara_apk"

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private val permission = Manifest.permission.POST_NOTIFICATIONS

class VersionCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    companion object {
        private const val WORK_TAG = "version_check_worker"

        fun upsert(context: Context, period: Duration?) = runCatching {
            val workManager = WorkManager.getInstance(context)

            if (period == null) {
                workManager.cancelAllWorkByTag(WORK_TAG)
                return@runCatching
            }

            val request = PeriodicWorkRequestBuilder<VersionCheckWorker>(period.toJavaDuration())
                .addTag(WORK_TAG)
                .setConstraints(
                    Constraints(
                        requiredNetworkType = NetworkType.CONNECTED,
                        requiresBatteryNotLow = true
                    )
                )
                .build()

            workManager.enqueueUniquePeriodicWork(
                /* uniqueWorkName = */ WORK_TAG,
                /* existingPeriodicWorkPolicy = */ ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                /* periodicWork = */ request
            )

            Unit
        }.also { it.exceptionOrNull()?.printStackTrace() }
    }

    override suspend fun doWork(): Result = with(applicationContext) {
        if (isAtLeastAndroid13 && !hasPermission(permission)) return Result.retry()

        val update = SwaaraUpdateManager.checkForUpdates(
            context = applicationContext,
            forceCheck = false,
            suppressNotification = DataPreferences.autoUpdateEnabled
        )

        if (update != null && DataPreferences.autoUpdateEnabled && !update.forceUpdate) {
            SwaaraOtaWorker.triggerImmediate(applicationContext)
        }
        return if (update != null) Result.success() else Result.retry()
    }
}

private suspend fun Version.getNewerVersion(
    repoOwner: String = REPO_OWNER,
    repoName: String = REPO_NAME,
    contentType: String = "application/vnd.android.package-archive"
) = GitHub.releases(
    owner = repoOwner,
    repo = repoName
)?.mapCatching { releases ->
    releases
        .sortedByDescending { it.publishedAt }
        .firstOrNull { release ->
            !release.draft &&
                    !release.preRelease &&
                    release.tag.version > this &&
                    release.assets.any {
                        it.contentType == contentType && it.state == Release.Asset.State.Uploaded
                    }
        }
}

@Route
@Composable
fun About() = SettingsCategoryScreen(
    title = stringResource(R.string.about),
    description = "v$VERSION_NAME • Official Production Release"
) {
    val (_, typography) = LocalAppearance.current
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    var hasPermission by remember(isCompositionLaunched()) {
        mutableStateOf(
            if (isAtLeastAndroid13) context.applicationContext.hasPermission(permission)
            else true
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { hasPermission = it }
    )

    var devTapCount by remember { mutableStateOf(0) }
    var betaUnlocked by remember { mutableStateOf(DataPreferences.otaBetaUnlocked) }

    SettingsGroup(title = "Developer") {
        SettingsEntry(
            title = "Build Signature",
            text = "v$VERSION_NAME (Code ${BuildConfig.VERSION_CODE}) • ${if (DataPreferences.otaBetaChannel) "Beta Track" else "Stable Track"}",
            onClick = {
                if (!betaUnlocked) {
                    devTapCount += 1
                    val left = 5 - devTapCount
                    if (left <= 0) {
                        betaUnlocked = true
                        DataPreferences.otaBetaUnlocked = true
                        context.toast("Developer Beta OTA Channel unlocked!")
                    } else if (devTapCount >= 2) {
                        context.toast("$left more tap${if (left == 1) "" else "s"} for Beta OTA")
                    }
                } else {
                    context.toast("Developer Beta OTA options are visible below")
                }
            }
        )
        SettingsEntry(
            title = "Developer & Creator",
            text = "VarshuDev (@varshudev)",
            onClick = {
                uriHandler.openUri("https://github.com/varshudev")
            }
        )

        SettingsEntry(
            title = "GitHub Profile",
            text = "https://github.com/varshudev",
            onClick = {
                uriHandler.openUri("https://github.com/varshudev")
            }
        )

        SettingsEntry(
            title = "App Repository & APK Releases",
            text = "github.com/VarshuDev/A1Swaara_apk",
            onClick = {
                uriHandler.openUri("https://github.com/VarshuDev/A1Swaara_apk")
            }
        )
    }

    SettingsGroup(title = "Support & Feedback") {
        var isShakeReportingEnabled by remember { mutableStateOf(DataPreferences.isShakeToReportEnabled) }
        SwitchSettingsEntry(
            title = "Shake Phone to Report",
            text = "Shake your phone twice rapidly anywhere in the app to open the bug reporter",
            isChecked = isShakeReportingEnabled,
            onCheckedChange = {
                isShakeReportingEnabled = it
                DataPreferences.isShakeToReportEnabled = it
            }
        )
        SettingsEntry(
            title = "Report an Issue",
            text = "Report bugs or playback problems directly to developer",
            onClick = {
                uriHandler.openUri("https://github.com/VarshuDev/A1Swaara_apk/issues/new")
            }
        )

        SettingsEntry(
            title = "Suggest a Feature",
            text = "Share ideas or feature requests for upcoming releases",
            onClick = {
                uriHandler.openUri("https://github.com/VarshuDev/A1Swaara_apk/issues/new")
            }
        )
    }

    val coroutineScope = rememberCoroutineScope()
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var otaDialogOpen by rememberSaveable { mutableStateOf(false) }
    val updateInfo by SwaaraUpdateManager.updateInfo.collectAsStateWithLifecycle()
    val latestRelease by SwaaraUpdateManager.latestRelease.collectAsStateWithLifecycle()

    SettingsGroup(title = stringResource(R.string.version)) {
        SettingsEntry(
            title = stringResource(R.string.check_new_version),
            text = if (isCheckingUpdates) "Checking for OTA updates..." else stringResource(R.string.current_version, VERSION_NAME),
            onClick = {
                if (isAtLeastAndroid13 && !hasPermission) {
                    launcher.launch(permission)
                }
                coroutineScope.launch {
                    isCheckingUpdates = true
                    val update = SwaaraUpdateManager.checkForUpdates(
                        context = context,
                        forceCheck = true,
                        showToastIfUpToDate = true
                    )
                    isCheckingUpdates = false
                    if (update != null) {
                        otaDialogOpen = true
                    }
                }
            }
        )

        EnumValueSelectorSettingsEntry(
            title = stringResource(R.string.version_check),
            selectedValue = DataPreferences.versionCheckPeriod,
            onValueSelect = onSelect@{
                DataPreferences.versionCheckPeriod = it
                if (isAtLeastAndroid13 && it.period != null && !hasPermission)
                    launcher.launch(permission)

                VersionCheckWorker.upsert(context.applicationContext, it.period)
            },
            valueText = { it.displayName() }
        )
    }

    SettingsGroup(title = "Background Auto-Update (OTA)") {
        var autoUpdateEnabled by remember { mutableStateOf(DataPreferences.autoUpdateEnabled) }
        SwitchSettingsEntry(
            title = "Background Auto-Updates (Delta)",
            text = "Automatically download compact delta patches & update in background",
            isChecked = autoUpdateEnabled,
            onCheckedChange = {
                autoUpdateEnabled = it
                DataPreferences.autoUpdateEnabled = it
                SwaaraOtaWorker.upsert(context.applicationContext, updateExisting = true)
            }
        )

        var otaWifiOnly by remember { mutableStateOf(DataPreferences.otaWifiOnly) }
        SwitchSettingsEntry(
            title = "Auto-Update on Wi-Fi Only",
            text = "Only download background updates when connected to unmetered Wi-Fi",
            isChecked = otaWifiOnly,
            isEnabled = autoUpdateEnabled,
            onCheckedChange = {
                otaWifiOnly = it
                DataPreferences.otaWifiOnly = it
                SwaaraOtaWorker.upsert(context.applicationContext, updateExisting = true)
            }
        )

        var canInstallSilently by remember(isCompositionLaunched()) {
            mutableStateOf(SwaaraPackageInstaller.canRequestPackageInstalls(context))
        }
        val installPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult(),
            onResult = {
                canInstallSilently = SwaaraPackageInstaller.canRequestPackageInstalls(context)
            }
        )
        SettingsEntry(
            title = "Silent Auto-Update Permission",
            text = if (canInstallSilently) {
                "Enabled • Updates apply silently without prompts on Android 12+"
            } else {
                "Tap to allow A1 Swaara to install background updates silently"
            },
            onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    )
                    installPermissionLauncher.launch(intent)
                }
            }
        )

        var betaChannelEnabled by remember { mutableStateOf(DataPreferences.otaBetaChannel) }
        if (betaUnlocked || betaChannelEnabled) {
            SwitchSettingsEntry(
                title = "Developer Beta / Canary OTA",
                text = "Receive private pre-release updates from the beta branch before public rollout",
                isChecked = betaChannelEnabled,
                onCheckedChange = {
                    betaChannelEnabled = it
                    DataPreferences.otaBetaChannel = it
                    if (it && autoUpdateEnabled) {
                        SwaaraOtaWorker.triggerImmediate(context.applicationContext)
                    }
                }
            )
        }

        var localServerUrl by remember { mutableStateOf(DataPreferences.localOtaServerUrl) }
        var showLocalServerDialog by remember { mutableStateOf(false) }

        if (showLocalServerDialog) {
            TextFieldDialog(
                hintText = "http://192.168.1.X:8787 or 127.0.0.1:8787 (blank to disable)",
                initialTextInput = localServerUrl,
                onDismiss = { showLocalServerDialog = false },
                onAccept = { url ->
                    val cleaned = url.trim()
                    localServerUrl = cleaned
                    DataPreferences.localOtaServerUrl = cleaned
                    showLocalServerDialog = false
                    context.toast(if (cleaned.isNotBlank()) "Local OTA server set to $cleaned" else "Local OTA server disabled")
                    if (cleaned.isNotBlank()) {
                        coroutineScope.launch {
                            val upd = SwaaraUpdateManager.checkForUpdates(context, forceCheck = true, showToastIfUpToDate = true)
                            if (upd != null) {
                                SwaaraUpdateManager.autoDownloadAndStage(context, upd, isSilentSession = true)
                            }
                        }
                    }
                }
            )
        }

        SettingsEntry(
            title = "Local / LAN Patch Server",
            text = if (localServerUrl.isNotBlank()) {
                "Active: $localServerUrl (checked first before GitHub)"
            } else {
                "Host updates & delta patches from your PC (LAN IP or USB 127.0.0.1:8787)"
            },
            onClick = { showLocalServerDialog = true }
        )

        SettingsEntry(
            title = "Toggle USB Local Server (127.0.0.1:8787)",
            text = if (localServerUrl == "http://127.0.0.1:8787") {
                "Enabled for adb reverse tcp:8787 tcp:8787 • Tap to clear"
            } else {
                "1-tap preset for USB debugging with local_ota_server.py --usb"
            },
            onClick = {
                val next = if (localServerUrl == "http://127.0.0.1:8787") "" else "http://127.0.0.1:8787"
                localServerUrl = next
                DataPreferences.localOtaServerUrl = next
                context.toast(if (next.isNotBlank()) "USB Local OTA enabled (127.0.0.1:8787)" else "USB Local OTA cleared")
            }
        )

        SettingsEntry(
            title = "Check & Auto-Download Update Now",
            text = "Immediately check Local Server / Beta / GitHub and auto-download patch",
            onClick = {
                coroutineScope.launch {
                    isCheckingUpdates = true
                    val update = SwaaraUpdateManager.checkForUpdates(
                        context = context,
                        forceCheck = true,
                        showToastIfUpToDate = true,
                        suppressNotification = true
                    )
                    isCheckingUpdates = false
                    if (update != null) {
                        context.toast("Downloading v${update.version} automatically...")
                        SwaaraUpdateManager.autoDownloadAndStage(context, update, isSilentSession = true)
                    }
                }
            }
        )
    }

    if (otaDialogOpen && (updateInfo != null || latestRelease != null)) {
        SwaaraForceUpdateDialog(
            release = latestRelease,
            updateInfo = updateInfo,
            onDismiss = { otaDialogOpen = false }
        )
    }
}
