package com.varshudev.a1swaara.ui.screens.profile

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.varshudev.a1swaara.Database
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.cloud.SwaaraAccountSyncEngine
import com.varshudev.a1swaara.cloud.SwaaraCloudAuth
import com.varshudev.a1swaara.cloud.SwaaraCloudConfig
import com.varshudev.a1swaara.cloud.SwaaraGoogleAuthManager
import com.varshudev.a1swaara.cloud.SwaaraSupabaseClient
import com.varshudev.a1swaara.cloud.SwaaraTopListenerManager
import com.varshudev.a1swaara.cloud.SyncStatus
import com.varshudev.a1swaara.ui.components.SwaaraColors
import com.varshudev.a1swaara.ui.screens.LocalOpenFeatureTour
import com.varshudev.a1swaara.ui.screens.profile.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

private val SurfaceCard = Color(0xFF14141C)
private val SurfaceTonal = Color(0xFF1C1C26)
private val InkHighContrast = Color(0xFFF5F5F7)
private val InkOnLight = Color(0xFF0A0A0F)
private val HairlineDivider = Color.White.copy(alpha = 0.06f)

@Composable
fun SwaaraProfileScreen(
    onDismiss: () -> Unit,
    onNavigateToLeaderboard: () -> Unit,
    onNavigateToWrapped: () -> Unit = {},
    onNavigateToReviews: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val openFeatureTour = LocalOpenFeatureTour.current
    val auth = remember { SwaaraCloudAuth.getInstance(context) }
    val isSignedInFlowVal by auth.isSignedInFlow.collectAsState()

    var isSignedIn by remember { mutableStateOf(auth.isSignedIn) }
    var displayName by remember { mutableStateOf(auth.displayName) }
    var userEmail by remember { mutableStateOf(auth.userEmail) }
    var avatarUrl by remember { mutableStateOf(auth.avatarUrl) }

    val initialLocalStats = remember { SwaaraTopListenerManager.getLocalUserStats(context) }
    var totalHours by remember { mutableDoubleStateOf(initialLocalStats.totalHours) }
    var totalTracks by remember { mutableLongStateOf(initialLocalStats.totalTracks) }
    var streakDays by remember { mutableIntStateOf(initialLocalStats.streakDays) }

    val syncStatus by SwaaraAccountSyncEngine.syncStatus.collectAsState()
    val favorites by Database.favorites().collectAsState(initial = emptyList())
    val eventsCount by Database.eventsCount().collectAsState(initial = 0)

    var showEditNameDialog by remember { mutableStateOf(false) }
    var editNameInput by remember { mutableStateOf("") }
    var isSavingName by remember { mutableStateOf(false) }
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }

    fun refreshStats() {
        val local = SwaaraTopListenerManager.getLocalUserStats(context)
        totalHours = local.totalHours
        totalTracks = local.totalTracks
        streakDays = local.streakDays

        coroutineScope.launch(Dispatchers.IO) {
            val stats = SwaaraTopListenerManager.getUserStats(context)
            withContext(Dispatchers.Main) {
                totalHours = stats.totalHours
                totalTracks = stats.totalTracks
                streakDays = stats.streakDays
            }
        }
    }

    LaunchedEffect(Unit) { refreshStats() }

    LaunchedEffect(eventsCount) {
        if (eventsCount > 0) refreshStats()
    }

    LaunchedEffect(isSignedInFlowVal) {
        isSignedIn = isSignedInFlowVal
        displayName = auth.displayName
        userEmail = auth.userEmail
        avatarUrl = auth.avatarUrl
        refreshStats()
    }

    if (showEditNameDialog) {
        ProfileEditNameDialog(
            nameInput = editNameInput,
            isSaving = isSavingName,
            onNameChange = { editNameInput = it },
            onDismiss = { showEditNameDialog = false },
            onSave = {
                val newName = editNameInput.trim()
                if (newName.isNotBlank()) {
                    isSavingName = true
                    auth.displayName = newName
                    displayName = newName

                    coroutineScope.launch(Dispatchers.IO) {
                        if (auth.isSignedIn) {
                            if (auth.authProvider != "firebase" && SwaaraSupabaseClient.isReachable()) {
                                val payload = JSONObject().apply {
                                    put("display_name", newName)
                                }
                                SwaaraSupabaseClient.patch(
                                    "profiles",
                                    payload.toString(),
                                    "id=eq.${auth.userId}",
                                    auth.accessToken
                                )
                            }
                            val existingAccount = SwaaraCloudConfig.getDocument("user_accounts/${auth.userId}").orEmpty().toMutableMap()
                            existingAccount["userId"] = auth.userId
                            existingAccount["displayName"] = newName
                            existingAccount["updatedAt"] = System.currentTimeMillis()
                            SwaaraCloudConfig.setDocument("user_accounts/${auth.userId}", existingAccount)
                        }
                        val existingStats = SwaaraCloudConfig.getDocument("user_stats/${auth.userId}").orEmpty().toMutableMap()
                        if (existingStats.isNotEmpty()) {
                            existingStats["displayName"] = newName
                            SwaaraCloudConfig.setDocument("user_stats/${auth.userId}", existingStats)
                        }
                        withContext(Dispatchers.Main) {
                            isSavingName = false
                            showEditNameDialog = false
                            Toast.makeText(context, "Handle updated to $newName", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        )
    }

    if (showSignOutConfirmDialog) {
        ProfileSignOutDialog(
            onDismiss = { showSignOutConfirmDialog = false },
            onConfirm = {
                showSignOutConfirmDialog = false
                SwaaraGoogleAuthManager.signOut(context)
                isSignedIn = false
                displayName = auth.displayName
                userEmail = null
                avatarUrl = null
                Toast.makeText(context, "Signed out from Google", Toast.LENGTH_SHORT).show()
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SwaaraColors.Obsidian)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 128.dp)
        ) {
            item {
                ProfileHeader(
                    onBack = onDismiss,
                    onRefresh = {
                        refreshStats()
                        Toast.makeText(context, "Telemetry refreshed", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                ProfileIdentityHero(
                    displayName = displayName,
                    subtitle = if (isSignedIn) (userEmail ?: "Google Connected") else "Local device session",
                    avatarUrl = avatarUrl,
                    isSignedIn = isSignedIn,
                    onEditName = {
                        editNameInput = displayName
                        showEditNameDialog = true
                    },
                    onSignIn = {
                        coroutineScope.launch {
                            SwaaraGoogleAuthManager.launchGoogleSignIn(context)
                        }
                    },
                    onSignOut = { showSignOutConfirmDialog = true }
                )
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
                val formattedHours = remember(totalHours) {
                    String.format(Locale.US, "%.1f", totalHours)
                }
                ProfileStatsBento(
                    hoursText = "$formattedHours hrs",
                    tracksText = totalTracks.toString(),
                    streakText = "$streakDays days",
                    favoritesText = favorites.size.toString()
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                ProfileWrappedBanner(onClick = onNavigateToWrapped)
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                ProfileCloudSyncGroup(
                    syncStatus = syncStatus,
                    autoBackupEnabled = auth.isAutoSyncEnabled,
                    onSyncNow = { SwaaraAccountSyncEngine.triggerSync(context) },
                    onAutoBackupChanged = { auth.isAutoSyncEnabled = it }
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                ProfileExploreGroup(
                    onLeaderboardClick = onNavigateToLeaderboard,
                    onReviewsClick = onNavigateToReviews,
                    onFeatureTourClick = openFeatureTour
                )
            }
        }
    }
}

@Composable
private fun ProfileHeader(
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack)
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
            text = "Profile",
            color = SwaaraColors.PrimaryText,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onRefresh)
                .semantics { contentDescription = "Refresh telemetry" },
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
}

@Composable
private fun ProfileIdentityHero(
    displayName: String,
    subtitle: String,
    avatarUrl: String?,
    isSignedIn: Boolean,
    onEditName: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceTonal),
                contentAlignment = Alignment.Center
            ) {
                if (!avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.person),
                        contentDescription = null,
                        tint = SwaaraColors.SecondaryText,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = displayName,
                        color = SwaaraColors.PrimaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onEditName)
                            .semantics { contentDescription = "Edit display name" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.pencil),
                            contentDescription = null,
                            tint = SwaaraColors.SecondaryText,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = subtitle,
                    color = SwaaraColors.SecondaryText,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isSignedIn) SwaaraColors.Emerald else SwaaraColors.TertiaryText)
                    )
                    Text(
                        text = if (isSignedIn) "Cloud backup connected" else "Local profile",
                        color = if (isSignedIn) SwaaraColors.Emerald else SwaaraColors.SecondaryText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (isSignedIn) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceTonal)
                    .clickable(onClick = onSignOut)
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Text(
                    text = "Sign out",
                    color = SwaaraColors.SecondaryText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(InkHighContrast)
                    .clickable(onClick = onSignIn),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.person),
                    contentDescription = null,
                    tint = InkOnLight,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sign in with Google",
                    color = InkOnLight,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ProfileStatsBento(
    hoursText: String,
    tracksText: String,
    streakText: String,
    favoritesText: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceCard)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProfileStatCell(
            value = hoursText,
            label = "Hours",
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(28.dp)
                .background(HairlineDivider)
        )
        ProfileStatCell(
            value = tracksText,
            label = "Tracks",
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(28.dp)
                .background(HairlineDivider)
        )
        ProfileStatCell(
            value = streakText,
            label = "Streak",
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(28.dp)
                .background(HairlineDivider)
        )
        ProfileStatCell(
            value = favoritesText,
            label = "Favorites",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ProfileStatCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = InkHighContrast,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = SwaaraColors.SecondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ProfileWrappedBanner(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Swaara 2026 Wrap",
                color = InkHighContrast,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "View your year in listening",
                color = SwaaraColors.SecondaryText,
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(SwaaraColors.Magenta)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Open",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ProfileCloudSyncGroup(
    syncStatus: SyncStatus,
    autoBackupEnabled: Boolean,
    onSyncNow: () -> Unit,
    onAutoBackupChanged: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCard)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Cloud Sync",
                    color = SwaaraColors.PrimaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when (syncStatus) {
                        is SyncStatus.Syncing -> "Synchronizing library..."
                        is SyncStatus.Success -> "All playlists & favorites synced"
                        is SyncStatus.Error -> "Sync failed. Tap Sync Now to retry."
                        else -> "Cloud backup ready"
                    },
                    color = when (syncStatus) {
                        is SyncStatus.Error -> SwaaraColors.Error
                        is SyncStatus.Syncing -> SwaaraColors.Cyan
                        else -> SwaaraColors.SecondaryText
                    },
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SurfaceTonal)
                    .clickable(enabled = syncStatus !is SyncStatus.Syncing, onClick = onSyncNow)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                if (syncStatus is SyncStatus.Syncing) {
                    CircularProgressIndicator(
                        color = SwaaraColors.Cyan,
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Sync Now",
                        color = InkHighContrast,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(HairlineDivider)
        )
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-Backup",
                    color = SwaaraColors.PrimaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Sync whenever you favorite a song",
                    color = SwaaraColors.SecondaryText,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = autoBackupEnabled,
                onCheckedChange = onAutoBackupChanged,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = InkOnLight,
                    checkedTrackColor = InkHighContrast,
                    uncheckedThumbColor = SwaaraColors.SecondaryText,
                    uncheckedTrackColor = SurfaceTonal,
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
    }
}

@Composable
private fun ProfileExploreGroup(
    onLeaderboardClick: () -> Unit,
    onReviewsClick: () -> Unit,
    onFeatureTourClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCard)
    ) {
        ProfileGroupedRow(
            iconRes = R.drawable.star,
            iconTint = SwaaraColors.Gold,
            title = "Top Listener Leaderboard",
            subtitle = "Global fan rankings & streaming crowns",
            onClick = onLeaderboardClick
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(1.dp)
                .background(HairlineDivider)
        )
        ProfileGroupedRow(
            iconRes = R.drawable.star,
            iconTint = SwaaraColors.Emerald,
            title = "Verified Reviews",
            subtitle = "Ratings & feedback on OpenReviews",
            onClick = onReviewsClick
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(1.dp)
                .background(HairlineDivider)
        )
        ProfileGroupedRow(
            iconRes = R.drawable.sparkles,
            iconTint = SwaaraColors.Magenta,
            title = "Feature Tour",
            subtitle = "3D Stage, Studio Visualizer, Live Jam & Story Studio",
            onClick = onFeatureTourClick
        )
    }
}

@Composable
private fun ProfileGroupedRow(
    iconRes: Int,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceTonal),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(modifier = Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = SwaaraColors.PrimaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = SwaaraColors.SecondaryText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Icon(
            painter = painterResource(id = R.drawable.chevron_forward),
            contentDescription = null,
            tint = SwaaraColors.SecondaryText,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun ProfileEditNameDialog(
    nameInput: String,
    isSaving: Boolean,
    onNameChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF181822))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Edit Display Name",
                color = SwaaraColors.PrimaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Shown across Live Jams and Top Listener Leaderboards",
                color = SwaaraColors.SecondaryText,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF232330))
                    .padding(14.dp)
            ) {
                BasicTextField(
                    value = nameInput,
                    onValueChange = onNameChange,
                    textStyle = TextStyle(color = SwaaraColors.PrimaryText, fontSize = 14.sp),
                    cursorBrush = SolidColor(InkHighContrast),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceTonal)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "Cancel", color = SwaaraColors.SecondaryText, fontSize = 13.sp)
                }

                Box(
                    modifier = Modifier
                        .weight(1.3f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(InkHighContrast)
                        .clickable(enabled = nameInput.isNotBlank() && !isSaving, onClick = onSave),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = InkOnLight,
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Save",
                            color = InkOnLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSignOutDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF181822))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Disconnect Account",
                color = SwaaraColors.PrimaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Signing out reverts to a local guest profile. Your backed-up playlists and stats remain safely saved in the cloud.",
                color = SwaaraColors.SecondaryText,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceTonal)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "Cancel", color = SwaaraColors.SecondaryText, fontSize = 13.sp)
                }

                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SwaaraColors.Error)
                        .clickable(onClick = onConfirm),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Sign Out",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
