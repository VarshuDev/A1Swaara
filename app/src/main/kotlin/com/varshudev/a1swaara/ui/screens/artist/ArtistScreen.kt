package com.varshudev.a1swaara.ui.screens.artist

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.a1swaara.compose.persist.PersistMapCleanup
import app.a1swaara.compose.persist.persist
import app.a1swaara.compose.routing.RouteHandler
import app.a1swaara.core.ui.Dimensions
import app.a1swaara.providers.youtubemusic.innertube.YoutubeMusicInnertube
import com.valentinilk.shimmer.shimmer
import com.varshudev.a1swaara.LocalAppContainer
import com.varshudev.a1swaara.LocalPlayerAwareWindowInsets
import com.varshudev.a1swaara.LocalPlayerServiceBinder
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.models.Artist
import com.varshudev.a1swaara.preferences.UIStatePreferences
import com.varshudev.a1swaara.ui.components.LocalMenuState
import com.varshudev.a1swaara.ui.components.SwaaraAmbientBackground
import com.varshudev.a1swaara.ui.components.SwaaraColors
import com.varshudev.a1swaara.ui.components.themed.HeaderPlaceholder
import com.varshudev.a1swaara.ui.components.themed.NonQueuedMediaItemMenu
import com.varshudev.a1swaara.ui.components.themed.RetryMessage
import com.varshudev.a1swaara.ui.components.themed.adaptiveThumbnailContent
import com.varshudev.a1swaara.ui.components.themed.swaaraGlassTrackSurface
import com.varshudev.a1swaara.ui.items.AlbumItem
import com.varshudev.a1swaara.ui.items.AlbumItemPlaceholder
import com.varshudev.a1swaara.ui.items.SongItem
import com.varshudev.a1swaara.ui.items.SongItemPlaceholder
import com.varshudev.a1swaara.ui.items.VideoItem
import com.varshudev.a1swaara.ui.items.VideoItemPlaceholder
import com.varshudev.a1swaara.ui.modifiers.songSwipeActions
import com.varshudev.a1swaara.ui.screens.GlobalRoutes
import com.varshudev.a1swaara.ui.screens.Route
import com.varshudev.a1swaara.ui.screens.albumRoute
import com.varshudev.a1swaara.ui.screens.leaderboardRoute
import com.varshudev.a1swaara.ui.screens.searchresult.ItemsPage
import com.varshudev.a1swaara.ui.state.LoadState
import com.varshudev.a1swaara.ui.state.contentOrNull
import com.varshudev.a1swaara.ui.viewmodels.ArtistViewModel
import com.varshudev.a1swaara.utils.asMediaItem
import com.varshudev.a1swaara.utils.forcePlay

private data class ArtistTabItem(
    val index: Int,
    val labelRes: Int,
    val iconRes: Int
)

@OptIn(ExperimentalFoundationApi::class)
@Route
@Composable
fun ArtistScreen(browseId: String) {
    val viewModel: ArtistViewModel = viewModel(
        key = "artist:$browseId",
        factory = ArtistViewModel.factory(
            browseId = browseId,
            repository = LocalAppContainer.current.artistRepository
        )
    )
    val binder = LocalPlayerServiceBinder.current
    val menuState = LocalMenuState.current
    val context = LocalContext.current

    val saveableStateHolder = rememberSaveableStateHolder()

    PersistMapCleanup(prefix = "artist/$browseId/")

    var persistedArtist by persist<Artist?>("artist/$browseId/artist")
    var artistPage by persist<YoutubeMusicInnertube.ArtistPage?>("artist/$browseId/artistPage")

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val stateArtist = uiState.contentOrNull()?.artist
    val artist = stateArtist ?: persistedArtist
    val statePage = uiState.contentOrNull()?.page
    val displayedPage = statePage ?: artistPage

    LaunchedEffect(browseId) {
        viewModel.loadArtist(cachedPage = artistPage)
    }
    LaunchedEffect(uiState) {
        if (uiState is LoadState.Content) {
            artistPage = (uiState as LoadState.Content).value.page
            stateArtist?.let { persistedArtist = it }
        }
    }

    val artistTabs = remember {
        listOf(
            ArtistTabItem(0, R.string.overview, R.drawable.sparkles),
            ArtistTabItem(1, R.string.songs, R.drawable.musical_notes),
            ArtistTabItem(2, R.string.albums, R.drawable.disc),
            ArtistTabItem(3, R.string.singles, R.drawable.disc),
            ArtistTabItem(4, R.string.videos, R.drawable.film),
            ArtistTabItem(5, R.string.library, R.drawable.library)
        )
    }

    RouteHandler {
        GlobalRoutes()

        Content {
            val artworkUrl = displayedPage?.thumbnail?.url ?: artist?.thumbnailUrl
            val thumbnailContent = adaptiveThumbnailContent(
                isLoading = uiState is LoadState.Loading && displayedPage == null,
                url = artworkUrl,
                shape = CircleShape
            )

            // Compact section strip passed to sub-tabs (Songs, Albums, Singles, Videos, Library)
            val subTabHeaderContent: @Composable (textButton: (@Composable () -> Unit)?) -> Unit = { textButton ->
                val currentTab = artistTabs.firstOrNull { it.index == UIStatePreferences.artistScreenTabIndex }
                if (uiState is LoadState.Loading && artist == null) {
                    HeaderPlaceholder(modifier = Modifier.shimmer())
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTab?.let { stringResource(it.labelRes).uppercase() } ?: "DISCOGRAPHY",
                                color = SwaaraColors.Cyan,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = artist?.name ?: stringResource(R.string.unknown),
                                color = SwaaraColors.PrimaryText,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (textButton != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            textButton()
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SwaaraColors.Obsidian)
            ) {
                // Live Ambient Backdrop matching Now Playing stage aesthetic
                SwaaraAmbientBackground(
                    artworkUri = artworkUrl,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF07070B).copy(alpha = 0.56f),
                                    Color(0xFF07070B).copy(alpha = 0.88f),
                                    SwaaraColors.Obsidian
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    // 1. Sleek Floating Top Action Chrome
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                    .clickable(onClick = pop)
                                    .semantics { contentDescription = "Back" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.chevron_back),
                                    contentDescription = null,
                                    tint = SwaaraColors.PrimaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            if (UIStatePreferences.artistScreenTabIndex != 0) {
                                Text(
                                    text = artist?.name ?: stringResource(R.string.unknown),
                                    color = SwaaraColors.PrimaryText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isBookmarked = artist?.bookmarkedAt != null
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isBookmarked) SwaaraColors.Magenta.copy(alpha = 0.22f)
                                        else Color.White.copy(alpha = 0.08f)
                                    )
                                    .border(
                                        1.dp,
                                        if (isBookmarked) SwaaraColors.Magenta.copy(alpha = 0.50f)
                                        else Color.White.copy(alpha = 0.14f),
                                        CircleShape
                                    )
                                    .clickable { viewModel.toggleBookmark(artist) }
                                    .semantics { contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark artist" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(
                                        id = if (isBookmarked) R.drawable.bookmark else R.drawable.bookmark_outline
                                    ),
                                    contentDescription = null,
                                    tint = if (isBookmarked) SwaaraColors.Magenta else SwaaraColors.PrimaryText,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                    .clickable {
                                        artist?.name?.let { name -> leaderboardRoute(name) }
                                    }
                                    .semantics { contentDescription = "Artist listener leaderboard" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.person),
                                    contentDescription = null,
                                    tint = SwaaraColors.Cyan,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                    .clickable {
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "https://music.youtube.com/channel/$browseId"
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, null))
                                    }
                                    .semantics { contentDescription = "Share artist" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.share_social),
                                    contentDescription = null,
                                    tint = SwaaraColors.PrimaryText,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    // 2. Horizontal Frosted Pill Tab Rail (100% width for content below)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        artistTabs.forEach { tabItem ->
                            val isSelected = UIStatePreferences.artistScreenTabIndex == tabItem.index
                            val bg by animateColorAsState(
                                targetValue = if (isSelected) SwaaraColors.Magenta.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.055f),
                                animationSpec = tween(220),
                                label = "artist_tab_bg_${tabItem.index}"
                            )
                            val borderColor by animateColorAsState(
                                targetValue = if (isSelected) SwaaraColors.Magenta.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f),
                                animationSpec = tween(220),
                                label = "artist_tab_border_${tabItem.index}"
                            )

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(bg)
                                    .border(1.dp, borderColor, RoundedCornerShape(999.dp))
                                    .clickable { UIStatePreferences.artistScreenTabIndex = tabItem.index }
                                    .padding(horizontal = 13.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = tabItem.iconRes),
                                    contentDescription = null,
                                    tint = if (isSelected) SwaaraColors.Magenta else SwaaraColors.SecondaryText,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(tabItem.labelRes),
                                    color = if (isSelected) Color.White else SwaaraColors.SecondaryText,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 3. Active Tab Content
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val currentTabIndex = UIStatePreferences.artistScreenTabIndex
                        saveableStateHolder.SaveableStateProvider(key = currentTabIndex) {
                            if (uiState is LoadState.Error && displayedPage == null && currentTabIndex != 4 && currentTabIndex != 5) {
                                RetryMessage(
                                    onRetry = { viewModel.loadArtist(force = true) },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .wrapContentSize()
                                )
                            } else {
                                AnimatedContent(
                                    targetState = currentTabIndex,
                                    label = "artist_tab_content"
                                ) { tabIdx ->
                                    when (tabIdx) {
                                        0 -> ArtistOverview(
                                            artist = artist,
                                            youtubeArtistPage = displayedPage,
                                            thumbnailContent = thumbnailContent,
                                            isLoading = uiState is LoadState.Loading && artist == null,
                                            onAlbumClick = { albumRoute(it) },
                                            onViewAllSongsClick = { UIStatePreferences.artistScreenTabIndex = 1 },
                                            onViewAllAlbumsClick = { UIStatePreferences.artistScreenTabIndex = 2 },
                                            onViewAllSinglesClick = { UIStatePreferences.artistScreenTabIndex = 3 },
                                            onLeaderboardClick = {
                                                artist?.name?.let { name -> leaderboardRoute(name) }
                                            }
                                        )

                                        1 -> ItemsPage(
                                            tag = "artist/$browseId/songs",
                                            header = subTabHeaderContent,
                                            provider = displayedPage?.let {
                                                { continuation -> viewModel.songsPage(displayedPage, continuation) }
                                            },
                                            itemContent = { song ->
                                                SongItem(
                                                    song = song,
                                                    thumbnailSize = Dimensions.thumbnails.song,
                                                    modifier = Modifier
                                                        .padding(horizontal = 12.dp, vertical = 3.dp)
                                                        .songSwipeActions(
                                                            key = "artist/$browseId/songs",
                                                            mediaItem = song.asMediaItem
                                                        )
                                                        .swaaraGlassTrackSurface()
                                                        .combinedClickable(
                                                            onLongClick = {
                                                                menuState.display {
                                                                    NonQueuedMediaItemMenu(
                                                                        onDismiss = menuState::hide,
                                                                        mediaItem = song.asMediaItem
                                                                    )
                                                                }
                                                            },
                                                            onClick = {
                                                                binder?.stopRadio()
                                                                binder?.player?.forcePlay(song.asMediaItem)
                                                                binder?.setupRadio(song.info?.endpoint)
                                                            }
                                                        )
                                                )
                                            },
                                            itemPlaceholderContent = {
                                                SongItemPlaceholder(thumbnailSize = Dimensions.thumbnails.song)
                                            }
                                        )

                                        2 -> ItemsPage(
                                            tag = "artist/$browseId/albums",
                                            header = subTabHeaderContent,
                                            emptyItemsText = stringResource(R.string.artist_has_no_albums),
                                            provider = displayedPage?.let {
                                                { continuation -> viewModel.albumsPage(displayedPage, continuation) }
                                            },
                                            itemContent = { album ->
                                                AlbumItem(
                                                    album = album,
                                                    thumbnailSize = Dimensions.thumbnails.album,
                                                    modifier = Modifier
                                                        .padding(horizontal = 12.dp, vertical = 3.dp)
                                                        .swaaraGlassTrackSurface()
                                                        .clickable(onClick = { albumRoute(album.key) })
                                                )
                                            },
                                            itemPlaceholderContent = {
                                                AlbumItemPlaceholder(thumbnailSize = Dimensions.thumbnails.album)
                                            }
                                        )

                                        3 -> ItemsPage(
                                            tag = "artist/$browseId/singles",
                                            header = subTabHeaderContent,
                                            emptyItemsText = stringResource(R.string.artist_has_no_singles),
                                            provider = displayedPage?.let {
                                                { continuation -> viewModel.singlesPage(displayedPage, continuation) }
                                            },
                                            itemContent = { album ->
                                                AlbumItem(
                                                    album = album,
                                                    thumbnailSize = Dimensions.thumbnails.album,
                                                    modifier = Modifier
                                                        .padding(horizontal = 12.dp, vertical = 3.dp)
                                                        .swaaraGlassTrackSurface()
                                                        .clickable(onClick = { albumRoute(album.key) })
                                                )
                                            },
                                            itemPlaceholderContent = {
                                                AlbumItemPlaceholder(thumbnailSize = Dimensions.thumbnails.album)
                                            }
                                        )

                                        4 -> ItemsPage(
                                            tag = "artist/$browseId/videos/v3",
                                            header = subTabHeaderContent,
                                            provider = displayedPage?.let {
                                                { continuation -> viewModel.videosPage(displayedPage, continuation) }
                                            },
                                            itemContent = { video ->
                                                VideoItem(
                                                    video = video,
                                                    thumbnailWidth = Dimensions.thumbnails.videoWidth,
                                                    thumbnailHeight = Dimensions.thumbnails.videoHeight,
                                                    modifier = Modifier
                                                        .padding(horizontal = 12.dp, vertical = 3.dp)
                                                        .swaaraGlassTrackSurface()
                                                        .combinedClickable(
                                                            onLongClick = {
                                                                menuState.display {
                                                                    NonQueuedMediaItemMenu(
                                                                        onDismiss = menuState::hide,
                                                                        mediaItem = video.asMediaItem
                                                                    )
                                                                }
                                                            },
                                                            onClick = {
                                                                binder?.stopRadio()
                                                                binder?.player?.forcePlay(video.asMediaItem)
                                                                binder?.setupRadio(video.info?.endpoint)
                                                            }
                                                        )
                                                )
                                            },
                                            itemPlaceholderContent = {
                                                VideoItemPlaceholder(
                                                    thumbnailWidth = Dimensions.thumbnails.videoWidth,
                                                    thumbnailHeight = Dimensions.thumbnails.videoHeight
                                                )
                                            }
                                        )

                                        5 -> ArtistLocalSongs(
                                            browseId = browseId,
                                            headerContent = subTabHeaderContent,
                                            thumbnailContent = thumbnailContent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
