package com.varshudev.a1swaara.ui.screens.reviews

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.reviews.OpenReviewsClient
import com.varshudev.a1swaara.reviews.OpenReviewsItem
import com.varshudev.a1swaara.reviews.OpenReviewsSummary
import com.varshudev.a1swaara.ui.components.SwaaraColors
import com.varshudev.a1swaara.utils.toast
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.util.Locale

private const val PAGE_SIZE = 10
private const val EXTRA_CUSTOM_TABS_SESSION = "android.support.customtabs.extra.SESSION"
private const val EXTRA_CUSTOM_TABS_TOOLBAR_COLOR = "android.support.customtabs.extra.TOOLBAR_COLOR"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SwaaraOpenReviewsScreen(
    onDismiss: () -> Unit,
    slug: String = OpenReviewsClient.DEFAULT_SLUG,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var summary by remember { mutableStateOf<OpenReviewsSummary?>(null) }
    val reviews = remember { mutableStateListOf<OpenReviewsItem>() }
    var totalReviews by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun loadInitial() {
        scope.launch {
            isLoading = true
            errorMessage = null
            val summaryDeferred = async { OpenReviewsClient.fetchSummary(slug) }
            val reviewsDeferred = async { OpenReviewsClient.fetchReviews(slug, limit = PAGE_SIZE, offset = 0) }

            val summaryResult = summaryDeferred.await()
            val reviewsResult = reviewsDeferred.await()

            summaryResult.onSuccess { summary = it }
            reviewsResult.onSuccess { page ->
                reviews.clear()
                reviews.addAll(page.reviews)
                totalReviews = page.total
            }

            if (summaryResult.isFailure && reviewsResult.isFailure) {
                errorMessage = "Unable to load reviews right now. Check your connection and retry."
            }
            isLoading = false
        }
    }

    fun loadMore() {
        if (isLoadingMore || reviews.size >= totalReviews) return
        scope.launch {
            isLoadingMore = true
            OpenReviewsClient.fetchReviews(slug, limit = PAGE_SIZE, offset = reviews.size)
                .onSuccess { page ->
                    val existingIds = reviews.map { it.id }.toSet()
                    reviews.addAll(page.reviews.filter { it.id !in existingIds })
                    totalReviews = page.total
                }
                .onFailure {
                    context.toast("Failed to load more reviews")
                }
            isLoadingMore = false
        }
    }

    LaunchedEffect(slug) {
        loadInitial()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SwaaraColors.Obsidian)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.chevron_back),
                    contentDescription = null,
                    tint = SwaaraColors.PrimaryText,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = "Verified Reviews",
                color = SwaaraColors.PrimaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isLoading, onClick = { loadInitial() })
                    .semantics { contentDescription = "Refresh reviews" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.sync),
                    contentDescription = null,
                    tint = SwaaraColors.SecondaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                RatingSummaryCard(
                    summary = summary,
                    isLoading = isLoading,
                    onWriteReview = {
                        openInAppBrowser(context, OpenReviewsClient.reviewPageUrl(slug))
                    }
                )
            }

            if (isLoading && summary == null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = SwaaraColors.Magenta,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            } else if (errorMessage != null && reviews.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SwaaraColors.DeepSurface)
                            .border(0.6.dp, SwaaraColors.SubtleBorder, RoundedCornerShape(12.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = SwaaraColors.SecondaryText,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(SwaaraColors.ElevatedSurface)
                                .clickable { loadInitial() }
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = "Retry",
                                color = SwaaraColors.PrimaryText,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else if (reviews.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SwaaraColors.DeepSurface)
                            .border(0.6.dp, SwaaraColors.SubtleBorder, RoundedCornerShape(12.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No verified reviews yet",
                            color = SwaaraColors.PrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Be the first listener to leave a verified review for A1Swaara on OpenReviews.",
                            color = SwaaraColors.SecondaryText,
                            fontSize = 12.5.sp
                        )
                    }
                }
            } else {
                item {
                    Text(
                        text = "Community Reviews ($totalReviews)",
                        color = SwaaraColors.PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                items(reviews, key = { it.id.ifBlank { "${it.authorName}_${it.createdAt}" } }) { review ->
                    ReviewItemCard(review = review)
                }

                if (reviews.size < totalReviews) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SwaaraColors.DeepSurface)
                                .border(0.6.dp, SwaaraColors.SubtleBorder, RoundedCornerShape(10.dp))
                                .clickable(enabled = !isLoadingMore, onClick = { loadMore() })
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLoadingMore) {
                                CircularProgressIndicator(
                                    color = SwaaraColors.PrimaryText,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text(
                                    text = "Load more reviews",
                                    color = SwaaraColors.PrimaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RatingSummaryCard(
    summary: OpenReviewsSummary?,
    isLoading: Boolean,
    onWriteReview: () -> Unit
) {
    val stats = summary?.stats
    val hasReviews = (stats?.totalReviews ?: 0) > 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SwaaraColors.DeepSurface)
            .border(0.6.dp, SwaaraColors.SubtleBorder, RoundedCornerShape(12.dp))
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "OPENREVIEWS · VERIFIED",
                    color = SwaaraColors.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = if (hasReviews) String.format(Locale.US, "%.2f", stats!!.averageRating) else "—",
                        color = SwaaraColors.PrimaryText,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "/ 5.0",
                        color = SwaaraColors.SecondaryText,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                StarRow(rating = (stats?.averageRating ?: 0.0).toInt(), sizeDp = 15)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isLoading && stats == null) {
                        "Loading…"
                    } else {
                        "${stats?.totalReviews ?: 0} reviews · ${stats?.recommendPercent ?: 0}% recommend"
                    },
                    color = SwaaraColors.SecondaryText,
                    fontSize = 11.5.sp
                )
            }
        }

        if (!stats?.topTags.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                stats.topTags.forEach { tag ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SwaaraColors.ElevatedSurface)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = tag,
                            color = SwaaraColors.PrimaryText.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SwaaraColors.PrimaryText)
                .clickable(onClick = onWriteReview),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Write a Verified Review",
                color = SwaaraColors.Obsidian,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewItemCard(review: OpenReviewsItem) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SwaaraColors.DeepSurface)
            .border(0.6.dp, SwaaraColors.SubtleBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(SwaaraColors.ElevatedSurface),
                contentAlignment = Alignment.Center
            ) {
                if (!review.authorAvatar.isNullOrBlank()) {
                    AsyncImage(
                        model = review.authorAvatar,
                        contentDescription = review.authorName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Text(
                        text = review.authorName.firstOrNull()?.uppercase() ?: "?",
                        color = SwaaraColors.PrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = review.authorName,
                    color = SwaaraColors.PrimaryText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val metaLine = buildString {
                    if (!review.authorUsername.isNullOrBlank()) append("@${review.authorUsername}")
                    val datePart = review.createdAt.take(10).takeIf { it.length == 10 }
                    if (datePart != null) {
                        if (isNotEmpty()) append(" · ")
                        append(datePart)
                    }
                }
                if (metaLine.isNotEmpty()) {
                    Text(
                        text = metaLine,
                        color = SwaaraColors.SecondaryText,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            StarRow(rating = review.rating, sizeDp = 12)
        }

        if (review.comment.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = review.comment,
                color = SwaaraColors.PrimaryText.copy(alpha = 0.92f),
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }

        if (review.tags.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                review.tags.forEach { tag ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SwaaraColors.ElevatedSurface)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = tag,
                            color = SwaaraColors.SecondaryText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StarRow(rating: Int, sizeDp: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 1..5) {
            Icon(
                painter = painterResource(id = R.drawable.star),
                contentDescription = null,
                tint = if (i <= rating) SwaaraColors.Gold else Color.White.copy(alpha = 0.16f),
                modifier = Modifier.size(sizeDp.dp)
            )
        }
    }
}

internal fun openInAppBrowser(context: Context, url: String) {
    val uri = url.toUri()
    val customTabIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        putExtras(
            Bundle().apply {
                putBinder(EXTRA_CUSTOM_TABS_SESSION, null)
                putInt(EXTRA_CUSTOM_TABS_TOOLBAR_COLOR, 0xFF07070B.toInt())
            }
        )
    }
    runCatching {
        context.startActivity(customTabIntent)
    }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.onFailure {
            context.toast(context.getString(R.string.no_browser_installed))
        }
    }
}
