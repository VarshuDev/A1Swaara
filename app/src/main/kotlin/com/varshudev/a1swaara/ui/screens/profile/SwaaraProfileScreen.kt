package com.varshudev.a1swaara.ui.screens.profile

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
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
import com.varshudev.a1swaara.ui.screens.wrapped.SwaaraWrappedSheenOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

@Composable
fun SwaaraProfileScreen(
    onDismiss: () -> Unit,
    onNavigateToLeaderboard: () -> Unit,
    onNavigateToWrapped: () -> Unit = {},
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

    LaunchedEffect(Unit) {
        refreshStats()
    }

    LaunchedEffect(eventsCount) {
        if (eventsCount > 0) {
            refreshStats()
        }
    }

    LaunchedEffect(isSignedInFlowVal) {
        isSignedIn = isSignedInFlowVal
        displayName = auth.displayName
        userEmail = auth.userEmail
        avatarUrl = auth.avatarUrl
        refreshStats()
    }

    // Edit Name Dialog
    if (showEditNameDialog) {
        Dialog(
            onDismissRequest = { showEditNameDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SwaaraColors.DeepSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                    .padding(22.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        BasicTextField(
                            value = editNameInput,
                            onValueChange = { editNameInput = it },
                            textStyle = TextStyle(color = SwaaraColors.PrimaryText, fontSize = 14.sp),
                            cursorBrush = SolidColor(SwaaraColors.Magenta),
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
                                .background(Color.White.copy(alpha = 0.07f))
                                .clickable { showEditNameDialog = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "Cancel", color = SwaaraColors.SecondaryText, fontSize = 13.sp)
                        }

                        Box(
                            modifier = Modifier
                                .weight(1.3f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.horizontalGradient(listOf(SwaaraColors.Magenta, SwaaraColors.Violet))
                                )
                                .clickable(enabled = editNameInput.isNotBlank() && !isSavingName) {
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
                                                    SwaaraSupabaseClient.patch("profiles", payload.toString(), "id=eq.${auth.userId}", auth.accessToken)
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
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSavingName) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text(text = "Save", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Sign Out Confirmation Dialog
    if (showSignOutConfirmDialog) {
        Dialog(
            onDismissRequest = { showSignOutConfirmDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SwaaraColors.DeepSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                    .padding(22.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
                                .background(Color.White.copy(alpha = 0.07f))
                                .clickable { showSignOutConfirmDialog = false },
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
                                .clickable {
                                    showSignOutConfirmDialog = false
                                    SwaaraGoogleAuthManager.signOut(context)
                                    isSignedIn = false
                                    displayName = auth.displayName
                                    userEmail = null
                                    avatarUrl = null
                                    Toast.makeText(context, "Signed out from Google", Toast.LENGTH_SHORT).show()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "Sign Out", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SwaaraColors.Obsidian)
    ) {
        // Subtle Ambient Listener Spotlight
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SwaaraColors.Magenta.copy(alpha = 0.16f),
                        SwaaraColors.Violet.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.22f, size.height * 0.14f),
                    radius = size.width * 0.8f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SwaaraColors.Cyan.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.45f),
                    radius = size.width * 0.65f
                )
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 128.dp)
        ) {
            // 1. Frosted Top Navigation Chrome
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                            .clickable(onClick = onDismiss)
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

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Listener Profile",
                            color = SwaaraColors.PrimaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isSignedIn) "CLOUD PASS · VERIFIED" else "LOCAL GUEST PASS",
                            color = if (isSignedIn) SwaaraColors.Cyan else SwaaraColors.SecondaryText,
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                            .clickable {
                                refreshStats()
                                Toast.makeText(context, "Telemetry refreshed", Toast.LENGTH_SHORT).show()
                            }
                            .semantics { contentDescription = "Refresh telemetry" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.sync),
                            contentDescription = null,
                            tint = SwaaraColors.Cyan,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            // 2. Listener Pass Hero Card
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.08f),
                                    SwaaraColors.DeepSurface.copy(alpha = 0.94f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    SwaaraColors.Magenta.copy(alpha = 0.42f),
                                    Color.White.copy(alpha = 0.08f)
                                )
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Avatar with luminous ring
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .border(
                                2.dp,
                                Brush.linearGradient(listOf(SwaaraColors.Magenta, SwaaraColors.Cyan)),
                                CircleShape
                            )
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(SwaaraColors.ElevatedSurface),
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
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Handle + Edit Action
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = displayName,
                            color = SwaaraColors.PrimaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .clickable {
                                    editNameInput = displayName
                                    showEditNameDialog = true
                                }
                                .semantics { contentDescription = "Edit display name" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.pencil),
                                contentDescription = null,
                                tint = SwaaraColors.SecondaryText,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = if (isSignedIn) (userEmail ?: "Google Connected") else "Local device session",
                        color = SwaaraColors.SecondaryText,
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Status Pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (isSignedIn) SwaaraColors.Cyan.copy(alpha = 0.14f)
                                else Color.White.copy(alpha = 0.06f)
                            )
                            .border(
                                1.dp,
                                if (isSignedIn) SwaaraColors.Cyan.copy(alpha = 0.35f)
                                else Color.White.copy(alpha = 0.10f),
                                RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isSignedIn) SwaaraColors.Emerald else SwaaraColors.SecondaryText)
                        )
                        Text(
                            text = if (isSignedIn) "Cloud Vault Synced" else "Guest Mode",
                            color = if (isSignedIn) SwaaraColors.Cyan else SwaaraColors.SecondaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (isSignedIn) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(SwaaraColors.Error.copy(alpha = 0.12f))
                                .border(1.dp, SwaaraColors.Error.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
                                .clickable { showSignOutConfirmDialog = true }
                                .padding(horizontal = 18.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = "Disconnect Google Account",
                                color = SwaaraColors.Error,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .clickable {
                                    coroutineScope.launch {
                                        SwaaraGoogleAuthManager.launchGoogleSignIn(context)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(id = R.drawable.person),
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Sign in with Google",
                                    color = Color.Black,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 3. Telemetry Bento Grid (2x2 Frosted Tiles)
            item {
                Spacer(modifier = Modifier.height(16.dp))
                val formattedHours = remember(totalHours) {
                    String.format(Locale.US, "%.1f", totalHours)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileStatTile(
                            label = "STREAM TIME",
                            value = "$formattedHours hrs",
                            accent = SwaaraColors.Cyan,
                            iconRes = R.drawable.time,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            label = "TRACKS PLAYED",
                            value = "$totalTracks",
                            accent = SwaaraColors.Magenta,
                            iconRes = R.drawable.musical_notes,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileStatTile(
                            label = "DAILY STREAK",
                            value = "$streakDays days",
                            accent = SwaaraColors.Gold,
                            iconRes = R.drawable.trending_up,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            label = "FAVORITES VAULT",
                            value = "${favorites.size} tracks",
                            accent = SwaaraColors.Violet,
                            iconRes = R.drawable.heart,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Supabase Cloud Sync Module
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cloud Sync Vault",
                                color = SwaaraColors.PrimaryText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when (syncStatus) {
                                    is SyncStatus.Syncing -> "Synchronizing library with Supabase..."
                                    is SyncStatus.Success -> "All playlists & favorites synced"
                                    is SyncStatus.Error -> "Sync failed. Tap Sync Now to retry."
                                    else -> "Cloud backup ready"
                                },
                                color = when (syncStatus) {
                                    is SyncStatus.Error -> SwaaraColors.Error
                                    is SyncStatus.Syncing -> SwaaraColors.Cyan
                                    else -> SwaaraColors.SecondaryText
                                },
                                fontSize = 11.5.sp
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(SwaaraColors.Cyan.copy(alpha = 0.16f))
                                .border(1.dp, SwaaraColors.Cyan.copy(alpha = 0.42f), RoundedCornerShape(999.dp))
                                .clickable(enabled = syncStatus !is SyncStatus.Syncing) {
                                    SwaaraAccountSyncEngine.triggerSync(context)
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            if (syncStatus is SyncStatus.Syncing) {
                                CircularProgressIndicator(color = SwaaraColors.Cyan, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Text(text = "Sync Now", color = SwaaraColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Background Auto-Backup",
                                color = SwaaraColors.PrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Sync automatically whenever you favorite a song",
                                color = SwaaraColors.SecondaryText,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = auth.isAutoSyncEnabled,
                            onCheckedChange = { auth.isAutoSyncEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = SwaaraColors.Magenta
                            )
                        )
                    }
                }
            }

            // 5. Swaara 2026 Wrap Signature Card
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFFD6FF38), Color(0xFF7BFF7E), Color(0xFF2CE69B))
                            )
                        )
                        .clickable { onNavigateToWrapped() }
                ) {
                    SwaaraWrappedSheenOverlay(modifier = Modifier.matchParentSize())
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 17.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "2026 RECAP",
                                color = Color(0xFF1A2814),
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Swaara 2026 Wrap",
                                color = Color(0xFF0C0E10),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "Personal & community sound recap",
                                color = Color(0xFF1F2E1A),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF0C0E10))
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Play",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 6. Leaderboard & Feature Tour Action Cards
            item {
                Spacer(modifier = Modifier.height(12.dp))
                ProfileActionRowCard(
                    iconRes = R.drawable.star,
                    iconTint = SwaaraColors.Gold,
                    title = "Top Listener Leaderboard",
                    subtitle = "Global fan rankings & artist streaming crowns",
                    actionLabel = "View",
                    actionColor = SwaaraColors.Gold,
                    onClick = onNavigateToLeaderboard
                )
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
                ProfileActionRowCard(
                    iconRes = R.drawable.sparkles,
                    iconTint = SwaaraColors.Magenta,
                    title = "Interactive Feature Tour",
                    subtitle = "Explore 3D Stage, Studio Visualizer, Live Jam & Story Studio",
                    actionLabel = "Launch",
                    actionColor = SwaaraColors.Magenta,
                    onClick = openFeatureTour
                )
            }
        }
    }
}

@Composable
private fun ProfileStatTile(
    label: String,
    value: String,
    accent: Color,
    iconRes: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, accent.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = SwaaraColors.SecondaryText,
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Text(
            text = value,
            color = accent,
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileActionRowCard(
    iconRes: Int,
    iconTint: Color,
    title: String,
    subtitle: String,
    actionLabel: String,
    actionColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconTint.copy(alpha = 0.16f))
                    .border(1.dp, iconTint.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(13.dp))
            Column {
                Text(
                    text = title,
                    color = SwaaraColors.PrimaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = SwaaraColors.SecondaryText,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(actionColor.copy(alpha = 0.14f))
                .padding(horizontal = 11.dp, vertical = 5.dp)
        ) {
            Text(
                text = actionLabel,
                color = actionColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
