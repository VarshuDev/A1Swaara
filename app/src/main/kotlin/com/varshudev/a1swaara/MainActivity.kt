package com.varshudev.a1swaara

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.MediaStore
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.varshudev.a1swaara.bugreport.SwaaraBugReportSheet
import com.varshudev.a1swaara.bugreport.SwaaraShakeDetector
import com.varshudev.a1swaara.preferences.AppearancePreferences
import com.varshudev.a1swaara.preferences.DataPreferences
import com.varshudev.a1swaara.service.PlayerService
import com.varshudev.a1swaara.service.downloadState
import com.varshudev.a1swaara.ui.components.BottomSheetMenu
import com.varshudev.a1swaara.ui.components.rememberBottomSheetState
import com.varshudev.a1swaara.ui.components.themed.LinearProgressIndicator
import com.varshudev.a1swaara.ui.screens.albumRoute
import com.varshudev.a1swaara.ui.screens.artistRoute
import com.varshudev.a1swaara.ui.screens.onboarding.SwaaraRootNavHost
import com.varshudev.a1swaara.ui.screens.player.Thumbnail
import com.varshudev.a1swaara.ui.screens.playlistRoute
import com.varshudev.a1swaara.ui.screens.searchResultRoute
import com.varshudev.a1swaara.ui.screens.settingsRoute
import com.varshudev.a1swaara.utils.DisposableListener
import com.varshudev.a1swaara.utils.KeyedCrossfade
import com.varshudev.a1swaara.utils.LocalMonetCompat
import com.varshudev.a1swaara.utils.LocalPlaybackActions
import com.varshudev.a1swaara.utils.collectProvidedBitmapAsState
import com.varshudev.a1swaara.utils.forcePlay
import com.varshudev.a1swaara.utils.intent
import com.varshudev.a1swaara.utils.invokeOnReady
import com.varshudev.a1swaara.utils.isInPip
import com.varshudev.a1swaara.utils.maybeEnterPip
import com.varshudev.a1swaara.utils.maybeExitPip
import com.varshudev.a1swaara.utils.rememberPlaybackActions
import com.varshudev.a1swaara.utils.setDefaultPalette
import com.varshudev.a1swaara.utils.shouldBePlaying
import com.varshudev.a1swaara.utils.toast
import app.a1swaara.compose.persist.LocalPersistMap
import app.a1swaara.core.ui.Dimensions
import app.a1swaara.core.ui.LocalAppearance
import app.a1swaara.core.ui.SystemBarAppearance
import app.a1swaara.core.ui.appearance
import app.a1swaara.core.ui.rippleConfiguration
import app.a1swaara.core.ui.shimmerTheme
import app.a1swaara.core.ui.utils.activityIntentBundle
import app.a1swaara.core.ui.utils.songBundle
import com.kieronquinn.monetcompat.core.MonetActivityAccessException
import com.kieronquinn.monetcompat.core.MonetCompat
import com.kieronquinn.monetcompat.interfaces.MonetColorsChangedListener
import com.valentinilk.shimmer.LocalShimmerTheme
import dev.kdrag0n.monet.theme.ColorScheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "MainActivity"
private val coroutineScope = CoroutineScope(Dispatchers.IO)

class MainViewModel : ViewModel() {
    var binder: PlayerService.Binder? by mutableStateOf(null)

    suspend fun awaitBinder(): PlayerService.Binder =
        binder ?: PlayerService.activeBinder.value ?: PlayerService.activeBinder.filterNotNull().first()
}

class MainActivity : ComponentActivity(), MonetColorsChangedListener {
    private val vm: MainViewModel by viewModels()
    private val appContainer get() = applicationContext.appContainer
    private var shakeDetector: SwaaraShakeDetector? = null
    private var isBugReportSheetOpen by mutableStateOf(false)
    private var isServiceBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service is PlayerService.Binder) {
                vm.binder = service
                PlayerService.activeBinder.value = service
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            vm.binder = null
            PlayerService.activeBinder.value = null
            isServiceBound = false
            runCatching { unbindService(this) }
            runCatching {
                isServiceBound = bindService(intent<PlayerService>(), this, Context.BIND_AUTO_CREATE)
            }
        }
    }

    private var _monet: MonetCompat? by mutableStateOf(null)
    private val monet get() = _monet ?: throw MonetActivityAccessException()

    override fun onResume() {
        super.onResume()
        shakeDetector?.start()
    }

    override fun onPause() {
        shakeDetector?.stop()
        super.onPause()
    }

    override fun onStart() {
        super.onStart()
        if (vm.binder?.isAlive != true) {
            vm.binder = null
            PlayerService.activeBinder.value = null
        }
        try {
            startService(intent<PlayerService>())
        } catch (_: Exception) {}
        if (!isServiceBound) {
            isServiceBound = runCatching {
                bindService(intent<PlayerService>(), serviceConnection, Context.BIND_AUTO_CREATE)
            }.getOrDefault(false)
        }

        lifecycleScope.launch(Dispatchers.IO) {
            com.varshudev.a1swaara.notifications.SwaaraNotificationStore.initialize(this@MainActivity)
            com.varshudev.a1swaara.cloud.SwaaraPushNotificationEngine.checkAndPostNotifications(this@MainActivity)
            com.varshudev.a1swaara.cloud.SwaaraTimeCapsuleEngine.initialize(this@MainActivity)
            com.varshudev.a1swaara.cloud.SwaaraTimeCapsuleEngine.evaluateUnlocks(this@MainActivity)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        MonetCompat.setup(this)
        _monet = MonetCompat.getInstance()
        monet.setDefaultPalette()
        monet.addMonetColorsChangedListener(
            listener = this,
            notifySelf = false
        )
        monet.updateMonetColors()
        monet.invokeOnReady {
            setContent()
        }

        intent?.let { handleIntent(it) }
        addOnNewIntentListener(::handleIntent)
        shakeDetector = SwaaraShakeDetector(
            context = this,
            canTrigger = {
                !isBugReportSheetOpen && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            }
        ) {
            runOnUiThread {
                if (!isBugReportSheetOpen && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    isBugReportSheetOpen = true
                }
            }
        }

        // Request runtime notification permission on Android 13+ (API 33+) so system tray notifications are permitted
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }

        lifecycleScope.launch(Dispatchers.IO) {
            com.varshudev.a1swaara.notifications.SwaaraNotificationStore.initialize(this@MainActivity)
            com.varshudev.a1swaara.cloud.SwaaraPushNotificationEngine.checkAndPostNotifications(this@MainActivity)
            com.varshudev.a1swaara.cloud.SwaaraTimeCapsuleEngine.initialize(this@MainActivity)
            com.varshudev.a1swaara.cloud.SwaaraTimeCapsuleEngine.evaluateUnlocks(this@MainActivity)
        }

        // Auto-Sync Library Observer: Schedules debounced cloud backup when favorites change
        lifecycleScope.launch(Dispatchers.IO) {
            var isInitial = true
            Database.favorites().collect {
                if (isInitial) {
                    isInitial = false
                } else {
                    com.varshudev.a1swaara.cloud.SwaaraCloudSync.scheduleAutoBackup(this@MainActivity)
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001 && grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            lifecycleScope.launch(Dispatchers.IO) {
                com.varshudev.a1swaara.cloud.SwaaraPushNotificationEngine.checkAndPostNotifications(this@MainActivity)
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun AppWrapper(
        modifier: Modifier = Modifier,
        content: @Composable BoxWithConstraintsScope.() -> Unit
    ) = with(AppearancePreferences) {
        val sampleBitmap = vm.binder.collectProvidedBitmapAsState()
        val appearance = appearance(
            source = colorSource,
            mode = colorMode,
            darkness = darkness,
            fontFamily = fontFamily,
            materialAccentColor = Color(monet.getAccentColor(this@MainActivity)),
            sampleBitmap = sampleBitmap,
            applyFontPadding = applyFontPadding,
            thumbnailRoundness = thumbnailRoundness.dp
        )

        SystemBarAppearance(palette = appearance.colorPalette)

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(appearance.colorPalette.background0)
        ) {
            val playbackActions = rememberPlaybackActions(vm.binder)
            CompositionLocalProvider(
                LocalAppearance provides appearance,
                LocalPlayerServiceBinder provides vm.binder,
                LocalPlaybackActions provides playbackActions,
                LocalAppContainer provides appContainer,
                LocalCredentialManager provides appContainer.credentialManager,
                LocalIndication provides ripple(),
                LocalRippleConfiguration provides rippleConfiguration(appearance = appearance),
                LocalShimmerTheme provides shimmerTheme(),
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalPersistMap provides appContainer.application.persistMap,
                LocalMonetCompat provides monet
            ) {
                content()
            }
        }
    }

    @Suppress("CyclomaticComplexMethod")
    @OptIn(ExperimentalLayoutApi::class)
    fun setContent() = setContent {
        AppWrapper {
            val density = LocalDensity.current
            val windowsInsets = WindowInsets.systemBars
            val bottomDp = with(density) { windowsInsets.getBottom(density).toDp() }

            val imeVisible = WindowInsets.isImeVisible
            val imeBottomDp = with(density) { WindowInsets.ime.getBottom(density).toDp() }
            val animatedBottomDp by animateDpAsState(
                targetValue = if (imeVisible) 0.dp else bottomDp,
                label = ""
            )

            val playerAwareWindowInsets = remember(
                animatedBottomDp,
                imeVisible,
                imeBottomDp
            ) {
                val bottom =
                    if (imeVisible) imeBottomDp.coerceAtLeast(animatedBottomDp)
                    else animatedBottomDp

                windowsInsets
                    .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                    .add(WindowInsets(bottom = bottom))
            }

            val pip = isInPip(
                onChange = { }
            )

            KeyedCrossfade(state = pip) { currentPip ->
                if (currentPip) Thumbnail(
                    isShowingLyrics = true,
                    onShowLyrics = { },
                    isShowingStatsForNerds = false,
                    onShowStatsForNerds = { },
                    onOpenDialog = { },
                    likedAt = null,
                    setLikedAt = { },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds,
                    shouldShowSynchronizedLyrics = true,
                    setShouldShowSynchronizedLyrics = { },
                    showLyricsControls = false
                ) else CompositionLocalProvider(
                    LocalPlayerAwareWindowInsets provides playerAwareWindowInsets
                ) {
                    val isDownloading by downloadState.collectAsStateWithLifecycle()

                    Box(modifier = Modifier.fillMaxSize()) {
                        SwaaraRootNavHost()
                    }

                    AnimatedVisibility(
                        visible = isDownloading,
                        modifier = Modifier.padding(playerAwareWindowInsets.asPaddingValues())
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                                .align(Alignment.TopCenter)
                        )
                    }

                    BottomSheetMenu(
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            val shakeToReportEnabled = DataPreferences.isShakeToReportEnabled
            LaunchedEffect(shakeToReportEnabled) {
                if (shakeToReportEnabled && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    shakeDetector?.start()
                } else if (!shakeToReportEnabled) {
                    shakeDetector?.stop()
                }
            }

            if (isBugReportSheetOpen) {
                SwaaraBugReportSheet(
                    onDismiss = { isBugReportSheetOpen = false },
                    binder = vm.binder
                )
            }

            vm.binder?.player.DisposableListener {
                object : Player.Listener {
                    override fun onMediaItemTransition(
                        mediaItem: MediaItem?,
                        reason: Int
                    ) {
                        if (mediaItem == null) maybeExitPip()
                    }
                }
            }
        }
    }

    @Suppress("CyclomaticComplexMethod")
    private fun handleIntent(intent: Intent) = lifecycleScope.launch(Dispatchers.IO) {
        val extras = intent.extras?.activityIntentBundle

        if (intent.getBooleanExtra("open_activity_center", false) || intent.getBooleanExtra("from_push_notification", false)) {
            com.varshudev.a1swaara.notifications.SwaaraNotificationStore.requestOpenActivityCenter()
        }

        val directPlayQuery = intent.getStringExtra("play_query")
        if (!directPlayQuery.isNullOrBlank()) {
            vm.awaitBinder().playFromSearch(directPlayQuery)
        }

        when (intent.action) {
            Intent.ACTION_SEARCH -> {
                val query = extras?.query ?: return@launch
                extras.query = null

                searchResultRoute.ensureGlobal(query)
            }

            Intent.ACTION_APPLICATION_PREFERENCES -> settingsRoute.ensureGlobal()

            Intent.ACTION_VIEW, Intent.ACTION_SEND -> {
                val uri = intent.data
                    ?: runCatching { extras?.text?.toUri() }.getOrNull()
                    ?: return@launch

                intent.data = null
                extras?.text = null

                handleUrl(uri, vm.awaitBinder())
            }

            MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH -> {
                val query = when (extras?.mediaFocus) {
                    null, "vnd.android.cursor.item/*" -> extras?.query ?: extras?.text
                    MediaStore.Audio.Genres.ENTRY_CONTENT_TYPE -> extras.genre
                    MediaStore.Audio.Artists.ENTRY_CONTENT_TYPE -> extras.artist
                    MediaStore.Audio.Albums.ENTRY_CONTENT_TYPE -> extras.album
                    "vnd.android.cursor.item/audio" -> listOfNotNull(
                        extras.album,
                        extras.artist,
                        extras.genre,
                        extras.title
                    ).joinToString(separator = " ")

                    @Suppress("deprecation")
                    MediaStore.Audio.Playlists.ENTRY_CONTENT_TYPE
                    -> extras.playlist

                    else -> null
                }

                if (!query.isNullOrBlank()) vm.awaitBinder().playFromSearch(query)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        monet.removeMonetColorsChangedListener(this)
        _monet = null

        removeOnNewIntentListener(::handleIntent)
    }

    override fun onStop() {
        if (isServiceBound) {
            runCatching { unbindService(serviceConnection) }
            isServiceBound = false
        }
        super.onStop()
    }

    override fun onMonetColorsChanged(
        monet: MonetCompat,
        monetColors: ColorScheme,
        isInitialChange: Boolean
    ) {
        if (!isInitialChange) recreate()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()

        if (AppearancePreferences.autoPip && vm.binder?.player?.shouldBePlaying == true) maybeEnterPip()
    }
}

context(context: Context)
@Suppress("CyclomaticComplexMethod")
fun handleUrl(
    uri: Uri,
    binder: PlayerService.Binder?
) {
    val path = uri.pathSegments.firstOrNull()
    Log.d(TAG, "Opening url: $uri ($path)")

    coroutineScope.launch {
        if (path == "auth-callback" || uri.host == "auth-callback") {
            val ok = com.varshudev.a1swaara.cloud.SwaaraGoogleAuthManager.handleOAuthCallback(context, uri)
            withContext(Dispatchers.Main) {
                if (ok) {
                    context.toast("Signed in with Google successfully!")
                } else {
                    context.toast("Sign in failed. Please try again.")
                }
            }
            return@launch
        }

        when (path) {
            "search" -> uri.getQueryParameter("q")?.let { query ->
                searchResultRoute.ensureGlobal(query)
            }

            "playlist" -> uri.getQueryParameter("list")?.let { playlistId ->
                val browseId = "VL$playlistId"

                if (playlistId.startsWith("OLAK5uy_")) context.appContainer.deepLinkRepository
                    .resolveAlbumBrowseIdFromPlaylist(browseId)
                    ?.let { albumRoute.ensureGlobal(it) } ?: withContext(Dispatchers.Main) {
                    context.toast(context.getString(R.string.error_url, uri))
                }
                else playlistRoute.ensureGlobal(
                    p0 = browseId,
                    p1 = uri.getQueryParameter("params"),
                    p2 = null,
                    p3 = playlistId.startsWith("RDCLAK5uy_")
                )
            }

            "channel", "c" -> uri.lastPathSegment?.let { channelId ->
                artistRoute.ensureGlobal(channelId)
            }

            "capsule" -> {
                val capCode = uri.getQueryParameter("code")
                    ?: uri.lastPathSegment?.takeIf { it != "capsule" }
                if (!capCode.isNullOrBlank()) {
                    val res = com.varshudev.a1swaara.cloud.SwaaraTimeCapsuleEngine.redeemCapsuleCode(context, capCode)
                    withContext(Dispatchers.Main) {
                        when (res) {
                            is com.varshudev.a1swaara.cloud.CapsuleRedeemResult.AddedLocked ->
                                context.toast("Time Capsule ${res.capsule.code} saved • ${res.statusLabel}")
                            is com.varshudev.a1swaara.cloud.CapsuleRedeemResult.UnlockedNow ->
                                context.toast("Time Capsule ${res.capsule.code} unlocked!")
                            is com.varshudev.a1swaara.cloud.CapsuleRedeemResult.NotFound ->
                                context.toast("Capsule ${res.code} not found")
                        }
                    }
                }
            }

            else -> when {
                uri.host == "capsule" -> {
                    val capCode = uri.getQueryParameter("code") ?: uri.pathSegments.firstOrNull()
                    if (!capCode.isNullOrBlank()) {
                        val res = com.varshudev.a1swaara.cloud.SwaaraTimeCapsuleEngine.redeemCapsuleCode(context, capCode)
                        withContext(Dispatchers.Main) {
                            when (res) {
                                is com.varshudev.a1swaara.cloud.CapsuleRedeemResult.AddedLocked ->
                                    context.toast("Time Capsule ${res.capsule.code} saved • ${res.statusLabel}")
                                is com.varshudev.a1swaara.cloud.CapsuleRedeemResult.UnlockedNow ->
                                    context.toast("Time Capsule ${res.capsule.code} unlocked!")
                                is com.varshudev.a1swaara.cloud.CapsuleRedeemResult.NotFound ->
                                    context.toast("Capsule ${res.code} not found")
                            }
                        }
                    }
                    null
                }
                path == "watch" -> uri.getQueryParameter("v")
                path == "song" -> uri.getQueryParameter("id") ?: uri.lastPathSegment?.takeIf { it != "song" }
                path == "s" || path == "track" -> uri.lastPathSegment?.takeIf { it != path }
                uri.host == "song" || uri.host == "watch" || uri.host == "s" || uri.host == "track" -> uri.getQueryParameter("id") ?: uri.getQueryParameter("v") ?: uri.lastPathSegment
                uri.host == "youtu.be" -> path
                else -> {
                    withContext(Dispatchers.Main) {
                        context.toast(context.getString(R.string.error_url, uri))
                    }
                    null
                }
            }?.let { videoId ->
                context.appContainer.deepLinkRepository.resolveSongMediaItem(videoId)?.let { mediaItem ->
                    withContext(Dispatchers.Main) {
                        binder?.player?.forcePlay(mediaItem)
                    }
                }
            }
        }
    }
}
