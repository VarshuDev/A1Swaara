package com.varshudev.a1swaara.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.cloud.CapsuleRedeemResult
import com.varshudev.a1swaara.cloud.CapsuleUnlockType
import com.varshudev.a1swaara.cloud.SwaaraTimeCapsule
import com.varshudev.a1swaara.cloud.SwaaraTimeCapsuleEngine
import com.varshudev.a1swaara.cloud.SwaaraTopListenerManager
import com.varshudev.a1swaara.utils.thumbnail
import com.varshudev.a1swaara.utils.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private val CapsuleGold = Color(0xFFFFC857)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwaaraCreateTimeCapsuleSheet(
    songId: String,
    title: String,
    artist: String,
    artworkUrl: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var unlockType by remember { mutableStateOf(CapsuleUnlockType.DATE_TIME) }
    var dateOffsetIndex by remember { mutableIntStateOf(1) } // 0=1m test, 1=24h, 2=7d, 3=30d, 4=365d
    var playTarget by remember { mutableLongStateOf(5L) }
    var streakTarget by remember { mutableLongStateOf(7L) }

    val savedName = remember {
        context.getSharedPreferences("swaara_prefs", Context.MODE_PRIVATE)
            .getString("user_name", "")
            .orEmpty()
    }
    var senderName by remember { mutableStateOf(savedName.ifBlank { "A1 Swaara Listener" }) }
    var recipientName by remember { mutableStateOf("") }
    var secretNote by remember { mutableStateOf("") }

    var isSealing by remember { mutableStateOf(false) }
    var sealedCapsule by remember { mutableStateOf<SwaaraTimeCapsule?>(null) }

    val dateOptions = remember {
        listOf(
            "1 Min (Test)" to 60_000L,
            "Tomorrow" to 86_400_000L,
            "Next Week" to 7L * 86_400_000L,
            "1 Month" to 30L * 86_400_000L,
            "1 Year" to 365L * 86_400_000L
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SwaaraDeepSurface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 12.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Secret Time Capsule",
                        color = SwaaraPrimaryText,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "Lock this song & note until a future moment",
                        color = SwaaraSecondaryText,
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(CapsuleGold.copy(alpha = 0.16f))
                        .border(1.dp, CapsuleGold.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "SEALED VAULT",
                        color = CapsuleGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            // Track preview
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SwaaraElevatedSurface)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AsyncImage(
                    model = artworkUrl?.thumbnail(300) ?: R.drawable.app_icon,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = SwaaraPrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artist,
                        color = SwaaraSecondaryText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (sealedCapsule == null) {
                // Unlock Condition Tabs
                Text(
                    text = "Unlock Rule",
                    color = SwaaraSecondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        CapsuleUnlockType.DATE_TIME to "Date / Timer",
                        CapsuleUnlockType.PLAY_COUNT to "Play Count",
                        CapsuleUnlockType.STREAK_DAYS to "Streak Days"
                    ).forEach { (type, label) ->
                        val selected = unlockType == type
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) SwaaraMagenta else SwaaraElevatedSurface)
                                .border(
                                    1.dp,
                                    if (selected) SwaaraMagenta else SwaaraBorderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { unlockType = type }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else SwaaraSecondaryText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Rule Options
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (unlockType) {
                        CapsuleUnlockType.DATE_TIME -> {
                            dateOptions.forEachIndexed { idx, (lbl, _) ->
                                val active = dateOffsetIndex == idx
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) CapsuleGold else SwaaraElevatedSurface)
                                        .clickable { dateOffsetIndex = idx }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = lbl,
                                        color = if (active) Color(0xFF14110A) else SwaaraPrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        CapsuleUnlockType.PLAY_COUNT -> {
                            listOf(3L, 5L, 10L, 25L).forEach { count ->
                                val active = playTarget == count
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) SwaaraCyan else SwaaraElevatedSurface)
                                        .clickable { playTarget = count }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "$count Plays",
                                        color = if (active) Color.Black else SwaaraPrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        CapsuleUnlockType.STREAK_DAYS -> {
                            listOf(3L, 7L, 14L, 30L).forEach { days ->
                                val active = streakTarget == days
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) SwaaraViolet else SwaaraElevatedSurface)
                                        .clickable { streakTarget = days }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "${days}-Day Streak",
                                        color = if (active) Color.White else SwaaraPrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Sender / Recipient
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = senderName,
                        onValueChange = { senderName = it },
                        label = { Text("From") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = SwaaraPrimaryText,
                            unfocusedTextColor = SwaaraPrimaryText,
                            focusedBorderColor = SwaaraCyan,
                            unfocusedBorderColor = SwaaraBorderSubtle
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = recipientName,
                        onValueChange = { recipientName = it },
                        label = { Text("For (e.g. Future Me)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = SwaaraPrimaryText,
                            unfocusedTextColor = SwaaraPrimaryText,
                            focusedBorderColor = SwaaraMagenta,
                            unfocusedBorderColor = SwaaraBorderSubtle
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Secret Note
                OutlinedTextField(
                    value = secretNote,
                    onValueChange = { secretNote = it },
                    label = { Text("Hidden Message (stays locked until opened)") },
                    placeholder = { Text("Write why this song matters right now...", color = SwaaraSecondaryText) },
                    minLines = 3,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = SwaaraPrimaryText,
                        unfocusedTextColor = SwaaraPrimaryText,
                        focusedBorderColor = CapsuleGold,
                        unfocusedBorderColor = SwaaraBorderSubtle
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        if (isSealing) return@Button
                        isSealing = true
                        scope.launch {
                            val targetVal = when (unlockType) {
                                CapsuleUnlockType.DATE_TIME ->
                                    System.currentTimeMillis() + dateOptions[dateOffsetIndex].second
                                CapsuleUnlockType.PLAY_COUNT -> playTarget
                                CapsuleUnlockType.STREAK_DAYS -> streakTarget
                            }
                            sealedCapsule = SwaaraTimeCapsuleEngine.createAndSealCapsule(
                                context = context,
                                songId = songId,
                                songTitle = title,
                                artistName = artist,
                                artworkUrl = artworkUrl,
                                senderName = senderName,
                                recipientName = recipientName.ifBlank { "Future Me" },
                                secretNote = secretNote,
                                unlockType = unlockType,
                                unlockTargetValue = targetVal
                            )
                            isSealing = false
                        }
                    },
                    enabled = !isSealing,
                    colors = ButtonDefaults.buttonColors(containerColor = SwaaraMagenta),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = if (isSealing) "Sealing Capsule..." else "Seal Time Capsule",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            } else {
                val cap = sealedCapsule!!
                val shareUrl = SwaaraTimeCapsuleEngine.buildShareUrl(cap.code)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SwaaraElevatedSurface)
                        .border(1.dp, CapsuleGold.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "CAPSULE SEALED",
                        color = CapsuleGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = cap.code,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "Share this code or link so someone can unlock \"${cap.songTitle}\" when the rule hits.",
                        color = SwaaraSecondaryText,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Capsule Code", cap.code))
                                context.toast("Copied ${cap.code}")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SwaaraDeepSurface),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Copy Code", color = SwaaraCyan, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "I locked \"${cap.songTitle}\" for ${cap.recipientName} inside an A1 Swaara Time Capsule!\nCode: ${cap.code}\n$shareUrl"
                                    )
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Time Capsule"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SwaaraMagenta),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Share Link", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwaaraTimeCapsuleVaultSheet(
    onPlaySong: (SwaaraTimeCapsule) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val capsules by SwaaraTimeCapsuleEngine.capsules.collectAsState()
    var redeemInput by remember { mutableStateOf("") }
    var isRedeeming by remember { mutableStateOf(false) }

    val streakDays = remember { SwaaraTopListenerManager.getLocalUserStats(context).streakDays }
    var playCounts by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }

    LaunchedEffect(Unit) {
        SwaaraTimeCapsuleEngine.initialize(context)
        SwaaraTimeCapsuleEngine.evaluateUnlocks(context, triggerRevealDialog = false)
    }

    LaunchedEffect(capsules) {
        val map = mutableMapOf<String, Long>()
        for (c in capsules) {
            if (c.unlockType == CapsuleUnlockType.PLAY_COUNT && !map.containsKey(c.songId)) {
                map[c.songId] = SwaaraTimeCapsuleEngine.querySongPlayCount(c.songId)
            }
        }
        playCounts = map
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SwaaraDeepSurface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Time Capsule Vault",
                color = SwaaraPrimaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "Songs sealed for later. Notes stay hidden until the date, play count, or streak unlocks.",
                color = SwaaraSecondaryText,
                fontSize = 12.sp
            )

            // Redeem Code Input
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = redeemInput,
                    onValueChange = { redeemInput = it },
                    placeholder = { Text("Enter CAPxxxx or link", color = SwaaraSecondaryText) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = SwaaraPrimaryText,
                        unfocusedTextColor = SwaaraPrimaryText,
                        focusedBorderColor = SwaaraCyan,
                        unfocusedBorderColor = SwaaraBorderSubtle
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (redeemInput.isBlank() || isRedeeming) return@Button
                        isRedeeming = true
                        scope.launch {
                            val res = SwaaraTimeCapsuleEngine.redeemCapsuleCode(context, redeemInput)
                            isRedeeming = false
                            when (res) {
                                is CapsuleRedeemResult.AddedLocked -> {
                                    redeemInput = ""
                                    context.toast("Added ${res.capsule.code}: ${res.statusLabel}")
                                }
                                is CapsuleRedeemResult.UnlockedNow -> {
                                    redeemInput = ""
                                    onDismiss()
                                }
                                is CapsuleRedeemResult.NotFound ->
                                    context.toast("Capsule ${res.code} not found")
                            }
                        }
                    },
                    enabled = !isRedeeming,
                    colors = ButtonDefaults.buttonColors(containerColor = SwaaraCyan),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Redeem", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            if (capsules.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SwaaraElevatedSurface)
                        .padding(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No capsules yet.\nOpen any song's Share sheet to lock a Secret Time Capsule!",
                        color = SwaaraSecondaryText,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val nowMs = System.currentTimeMillis()
                capsules.forEach { cap ->
                    val plays = playCounts[cap.songId] ?: 0L
                    val unlocked = SwaaraTimeCapsuleEngine.isUnlockSatisfied(cap, nowMs, plays, streakDays)
                    val statusLabel = SwaaraTimeCapsuleEngine.formatUnlockStatus(cap, nowMs, plays, streakDays)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SwaaraElevatedSurface)
                            .border(
                                1.dp,
                                if (unlocked) CapsuleGold.copy(alpha = 0.6f) else SwaaraBorderSubtle,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable(enabled = unlocked) {
                                onDismiss()
                                SwaaraTimeCapsuleEngine.openRevealDialog(cap)
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = cap.artworkUrl?.thumbnail(300) ?: R.drawable.app_icon,
                            contentDescription = cap.songTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (unlocked) "UNLOCKED" else cap.code,
                                    color = if (unlocked) CapsuleGold else SwaaraCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = "From ${cap.senderName}",
                                    color = SwaaraSecondaryText,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = cap.songTitle,
                                color = SwaaraPrimaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (unlocked) "Tap to reveal note & play" else statusLabel,
                                color = if (unlocked) Color(0xFF22E58B) else SwaaraSecondaryText,
                                fontSize = 11.5.sp,
                                maxLines = 2
                            )
                        }
                        if (unlocked) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CapsuleGold)
                                    .clickable {
                                        SwaaraTimeCapsuleEngine.markOpened(context, cap.code)
                                        onDismiss()
                                        onPlaySong(cap)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Play", color = Color.Black, fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable {
                                        scope.launch(Dispatchers.Main) {
                                            SwaaraTimeCapsuleEngine.deleteCapsule(context, cap.code)
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text("Remove", color = SwaaraSecondaryText, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SwaaraTimeCapsuleRevealDialog(
    capsule: SwaaraTimeCapsule,
    onPlayCapsule: (SwaaraTimeCapsule) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val pulseTransition = rememberInfiniteTransition(label = "capsulePulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Dialog(
        onDismissRequest = {
            SwaaraTimeCapsuleEngine.markOpened(context, capsule.code)
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(visible = true, enter = fadeIn() + scaleIn()) {
            Box(
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF1F1629), Color(0xFF0E0E16))
                        )
                    )
                    .border(1.5.dp, CapsuleGold.copy(alpha = 0.7f), RoundedCornerShape(28.dp))
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "TIME CAPSULE UNLOCKED • ${capsule.code}",
                        color = CapsuleGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp
                    )
                    AsyncImage(
                        model = capsule.artworkUrl?.thumbnail(500) ?: R.drawable.app_icon,
                        contentDescription = capsule.songTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(118.dp)
                            .scale(pulse)
                            .clip(RoundedCornerShape(22.dp))
                            .border(2.dp, Color.White.copy(alpha = 0.75f), RoundedCornerShape(22.dp))
                    )
                    Text(
                        text = capsule.songTitle,
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${capsule.artistName} • From ${capsule.senderName}",
                        color = SwaaraSecondaryText,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "\"${capsule.secretNote}\"",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                SwaaraTimeCapsuleEngine.markOpened(context, capsule.code)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Later", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                SwaaraTimeCapsuleEngine.markOpened(context, capsule.code)
                                onPlayCapsule(capsule)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CapsuleGold),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Text("Play Song", color = Color.Black, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}
