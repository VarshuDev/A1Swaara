package com.varshudev.a1swaara.ui.screens.podcast

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.varshudev.a1swaara.LocalPlayerServiceBinder
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.podcast.SwaaraPodcastEpisode
import com.varshudev.a1swaara.podcast.SwaaraPodcastFeedClient
import com.varshudev.a1swaara.ui.components.SwaaraColors
import com.varshudev.a1swaara.ui.components.SwaaraCyan
import com.varshudev.a1swaara.ui.components.SwaaraDeepSurface
import com.varshudev.a1swaara.ui.components.SwaaraPrimaryText
import com.varshudev.a1swaara.ui.components.SwaaraSecondaryText
import com.varshudev.a1swaara.ui.components.SwaaraViolet
import com.varshudev.a1swaara.ui.screens.LocalOpenNowPlaying
import com.varshudev.a1swaara.utils.playTrackWithService
import kotlin.math.sin

@Composable
fun SwaaraPodcastEnvironment(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val binder = LocalPlayerServiceBinder.current
    val openNowPlaying = LocalOpenNowPlaying.current

    val genres = remember { SwaaraPodcastFeedClient.GENRES }
    var selectedGenreIndex by remember { mutableIntStateOf(0) }
    val currentGenre = genres[selectedGenreIndex]

    var podcastEpisodes by remember { mutableStateOf<List<SwaaraPodcastEpisode>>(emptyList()) }
    var isLoadingFeed by remember { mutableStateOf(true) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(currentGenre, reloadNonce) {
        isLoadingFeed = true
        val episodes = SwaaraPodcastFeedClient.fetchPodcasts(currentGenre.query)
        podcastEpisodes = episodes
        isLoadingFeed = false
    }

    fun playEpisode(ep: SwaaraPodcastEpisode) {
        playTrackWithService(
            context = context,
            binder = binder,
            videoId = ep.id,
            title = ep.title,
            artist = ep.author,
            thumbnailUrl = ep.thumbnailUrl,
            durationText = ep.durationText,
            isPodcast = true,
            onStarted = { openNowPlaying() }
        )
    }

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        // 1. Broadcast Hero Card backed by Live Lead Episode when available
        SwaaraAnimatedSoundwaveHero(
            featuredEpisode = podcastEpisodes.firstOrNull(),
            genreTitle = currentGenre.title,
            onExplore = {
                podcastEpisodes.firstOrNull()?.let(::playEpisode)
            }
        )
        Spacer(modifier = Modifier.height(14.dp))

        // 2. Category Filter Rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            genres.forEachIndexed { index, genre ->
                val isSelected = selectedGenreIndex == index
                val chipBg by animateColorAsState(
                    targetValue = if (isSelected) SwaaraCyan.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.055f),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "genre_chip_bg"
                )
                val chipBorder by animateColorAsState(
                    targetValue = if (isSelected) SwaaraCyan.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "genre_chip_border"
                )
                val chipTextColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else SwaaraSecondaryText,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "genre_chip_text"
                )

                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val chipScale by animateFloatAsState(
                    targetValue = if (isPressed) 0.94f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                    label = "genre_scale"
                )

                Box(
                    modifier = Modifier
                        .scale(chipScale)
                        .clip(RoundedCornerShape(999.dp))
                        .background(chipBg)
                        .border(1.dp, chipBorder, RoundedCornerShape(999.dp))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) { selectedGenreIndex = index }
                        .padding(horizontal = 15.dp, vertical = 9.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isSelected) {
                            SwaaraSpeechWaveBars(color = SwaaraCyan)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = genre.title,
                            color = chipTextColor,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        // 3. Featured Creator Spotlight Strip
        SwaaraRajShamaniSpotlightBanner(
            onPlayLatest = {
                val latestEp = podcastEpisodes.firstOrNull {
                    it.author.contains("Raj Shamani", ignoreCase = true)
                } ?: podcastEpisodes.firstOrNull()
                latestEp?.let(::playEpisode)
            },
            onViewShow = {
                val rajIndex = genres.indexOfFirst { it.id == "raj_shamani" }
                if (rajIndex >= 0) selectedGenreIndex = rajIndex
            }
        )
        Spacer(modifier = Modifier.height(22.dp))

        if (isLoadingFeed && podcastEpisodes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(210.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = SwaaraCyan,
                        modifier = Modifier.size(34.dp),
                        strokeWidth = 2.8.dp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Calibrating ${currentGenre.title} feeds...",
                        color = SwaaraSecondaryText,
                        fontSize = 12.5.sp
                    )
                }
            }
        } else if (podcastEpisodes.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.045f))
                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(20.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Unable to load ${currentGenre.title} shows",
                    color = SwaaraPrimaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Check your connection or try another category above.",
                    color = SwaaraSecondaryText,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SwaaraCyan.copy(alpha = 0.18f))
                        .border(1.dp, SwaaraCyan.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                        .clickable { reloadNonce++ }
                        .padding(horizontal = 18.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = "Retry Feed",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            // 4. Featured Masterclasses Horizontal Shelf
            if (podcastEpisodes.size > 3) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Featured Masterclasses",
                                color = SwaaraPrimaryText,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Curated full-length episodes in ${currentGenre.title}",
                                color = SwaaraSecondaryText,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(podcastEpisodes.take(6)) { episode ->
                            SwaaraFeaturedPodcastCard(
                                episode = episode,
                                onClick = { playEpisode(episode) }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // 5. Authentic Podcast Episodes Feed
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Episodes & Talk Shows",
                            color = SwaaraPrimaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Audio-only stream · toggle Video anytime in player",
                            color = SwaaraSecondaryText,
                            fontSize = 11.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SwaaraCyan.copy(alpha = 0.14f))
                            .border(1.dp, SwaaraCyan.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "AUDIO HQ",
                            color = SwaaraCyan,
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            podcastEpisodes.forEach { episode ->
                SwaaraPodcastEpisodeRow(
                    episode = episode,
                    onPlay = { playEpisode(episode) }
                )
            }
        }
    }
}

@Composable
fun SwaaraAnimatedSoundwaveHero(
    onExplore: () -> Unit,
    modifier: Modifier = Modifier,
    featuredEpisode: SwaaraPodcastEpisode? = null,
    genreTitle: String = "Podcasts"
) {
    val infiniteTransition = rememberInfiniteTransition(label = "hero_anim")

    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val heroScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "hero_scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .scale(heroScale)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color(0xFF0E101C)
                    )
                )
            )
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(SwaaraCyan.copy(alpha = 0.42f), Color.White.copy(alpha = 0.08f))
                ),
                RoundedCornerShape(24.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onExplore
            )
    ) {
        if (!featuredEpisode?.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = featuredEpisode?.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                alpha = 0.22f
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF07070B).copy(alpha = 0.52f),
                                Color(0xFF090B12).copy(alpha = 0.92f)
                            )
                        )
                    )
            )
        }

        Canvas(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(24.dp))
        ) {
            val width = size.width
            val height = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SwaaraCyan.copy(alpha = 0.16f * auraPulse), SwaaraViolet.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(width * 0.78f, height * 0.28f),
                    radius = width * 0.6f
                )
            )

            val path1 = Path()
            val path2 = Path()
            val step = 12f
            val midY1 = height * 0.74f
            val midY2 = height * 0.85f

            path1.moveTo(0f, midY1)
            path2.moveTo(0f, midY2)

            var x = 0f
            while (x <= width) {
                val y1 = midY1 + sin((x / width * 3 * Math.PI) + phase).toFloat() * 14f
                val y2 = midY2 + sin((x / width * 4 * Math.PI) - phase).toFloat() * 10f
                path1.lineTo(x, y1)
                path2.lineTo(x, y2)
                x += step
            }

            drawPath(
                path = path1,
                color = SwaaraCyan.copy(alpha = 0.32f),
                style = Stroke(width = 2.4f, cap = StrokeCap.Round)
            )
            drawPath(
                path = path2,
                color = SwaaraViolet.copy(alpha = 0.26f),
                style = Stroke(width = 2f, cap = StrokeCap.Round)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Brush.horizontalGradient(listOf(SwaaraCyan, SwaaraViolet)))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (featuredEpisode != null) "TOP IN ${genreTitle.uppercase()}" else "PODCAST STUDIO",
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF07070B),
                        letterSpacing = 0.8.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    SwaaraSpeechWaveBars(color = SwaaraCyan)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = featuredEpisode?.durationText?.takeIf { it.isNotBlank() } ?: "VERIFIED FEED",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = SwaaraCyan
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = featuredEpisode?.title ?: "Voice of Swaara",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 25.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = featuredEpisode?.author ?: "Indian & Global Masterclasses, Interviews & Real Stories",
                color = SwaaraCyan.copy(alpha = 0.92f),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(13.dp))
                        .background(Brush.horizontalGradient(listOf(SwaaraCyan, SwaaraViolet)))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.play),
                            contentDescription = "Play",
                            tint = Color(0xFF07070B),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (featuredEpisode != null) "PLAY EPISODE" else "START STREAMING",
                            color = Color(0xFF07070B),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp
                        )
                    }
                }

                Text(
                    text = "Audio · Optional video",
                    color = SwaaraSecondaryText,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
fun SwaaraFeaturedPodcastCard(
    episode: SwaaraPodcastEpisode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "featured_scale"
    )

    Column(
        modifier = modifier
            .width(224.dp)
            .scale(cardScale)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SwaaraDeepSurface)
        ) {
            AsyncImage(
                model = episode.thumbnailUrl,
                contentDescription = episode.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(SwaaraCyan),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.play),
                    contentDescription = null,
                    tint = Color(0xFF07070B),
                    modifier = Modifier.size(11.dp)
                )
            }

            if (episode.durationText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = episode.durationText,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = episode.title,
            color = SwaaraPrimaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 17.sp
        )

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = episode.author,
            color = SwaaraCyan.copy(alpha = 0.85f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SwaaraPodcastEpisodeRow(
    episode: SwaaraPodcastEpisode,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val rowScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "row_scale"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp)
            .scale(rowScale)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.048f))
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onPlay
            )
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(76.dp, 54.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SwaaraDeepSurface)
        ) {
            AsyncImage(
                model = episode.thumbnailUrl,
                contentDescription = episode.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )

            if (episode.durationText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.82f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = episode.durationText,
                        color = Color.White,
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = episode.title,
                color = SwaaraPrimaryText,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 17.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = episode.author,
                    color = SwaaraCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!episode.viewCountText.isNullOrBlank()) {
                    Text(
                        text = " · ${episode.viewCountText}",
                        color = SwaaraSecondaryText,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, SwaaraCyan.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.play),
                contentDescription = "Play",
                tint = SwaaraCyan,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
fun SwaaraSpeechWaveBars(
    color: Color = SwaaraCyan,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "speech_bars")

    val h1 by infiniteTransition.animateFloat(
        initialValue = 4f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h1"
    )
    val h2 by infiniteTransition.animateFloat(
        initialValue = 12f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h2"
    )
    val h3 by infiniteTransition.animateFloat(
        initialValue = 6f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h3"
    )

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(h1.dp)
                .clip(CircleShape)
                .background(color)
        )
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(h2.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.85f))
        )
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(h3.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.7f))
        )
    }
}

@Composable
fun SwaaraRajShamaniSpotlightBanner(
    onPlayLatest: () -> Unit,
    onViewShow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "spotlight_scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .scale(scale)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SwaaraColors.Magenta.copy(alpha = 0.16f))
                            .border(1.dp, SwaaraColors.Magenta.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "CREATOR SPOTLIGHT",
                            color = SwaaraColors.Magenta,
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "INDIA #1 SHOW",
                        color = SwaaraSecondaryText,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                SwaaraSpeechWaveBars(color = SwaaraCyan)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Figuring Out with Raj Shamani",
                color = Color.White,
                fontSize = 17.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Unfiltered conversations on business, startups, psychology & growth.",
                color = SwaaraSecondaryText,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(SwaaraCyan, SwaaraViolet)))
                        .clickable(onClick = onPlayLatest),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.play),
                            contentDescription = "Play",
                            tint = Color(0xFF07070B),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Play Latest",
                            color = Color(0xFF07070B),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onViewShow),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "View All Episodes",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
