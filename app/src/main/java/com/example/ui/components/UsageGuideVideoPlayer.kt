package com.example.ui.components

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SovereignGold
import kotlinx.coroutines.delay

data class UsageGuideStep(
    val chipLabel: String,
    val startMillis: Int,
    val drawableRes: Int,
    val title: String,
    val howToUse: String
)

val vaultLockUsageSteps: List<UsageGuideStep> = listOf(
    UsageGuideStep(
        chipLabel = "0:00 Setup",
        startMillis = 0,
        drawableRes = R.drawable.img_guide_setup_shield,
        title = "1. Setup & 12-Hourly Sealed Shield (Mon 9:00 PM)",
        howToUse = "How to use: Set two DIFFERENT 6-digit PINs (Vault Master PIN + Separate In-App PIN), then grant Usage Access, Overlay Shield, Device Admin, and Default Link Guard on the Vault tab. Lock cycles auto-renew every 12 hours anchored to Monday 9:00 PM."
    ),
    UsageGuideStep(
        chipLabel = "0:05 CalABLE 3M",
        startMillis = 5_000,
        drawableRes = R.drawable.img_guide_calable_six_month,
        title = "2. CalABLE & Gov Savings (3-Month Unit)",
        howToUse = "How to use: CalABLE, MyCalABLE, ABLE state portals, and TreasuryDirect are blocked automatically across apps and browsers on a recurring 3-month cycle (auto-renews every 3 months)."
    ),
    UsageGuideStep(
        chipLabel = "0:10 DNS & AI",
        startMillis = 10_000,
        drawableRes = R.drawable.img_guide_internet_explorer,
        title = "3. Zero-Slowdown DNS VPN & AI Blocker",
        howToUse = "How to use: Activate Banking DNS VPN (/32) in Vault or Banks tab. Banking, prepaid card, and Google AI Studio / AI builder domains resolve to 127.0.0.1 while Wi-Fi and mobile data stay at full speed."
    ),
    UsageGuideStep(
        chipLabel = "0:15 Uninstall Seal",
        startMillis = 15_000,
        drawableRes = R.drawable.img_guide_habit_learning,
        title = "4. Self-Uninstall Seal & Open Popups",
        howToUse = "How to use: VaultLock blocks uninstalling itself or disabling Device Admin during your lock cycle, while Play Store installs, uninstalling any other app, and Android system popup windows remain completely open."
    ),
    UsageGuideStep(
        chipLabel = "0:20 APK & IPA",
        startMillis = 20_000,
        drawableRes = R.drawable.img_guide_apk_code_diagnostics,
        title = "5. All-Files APK & IPA Code, Diagnostics & iOS Install",
        howToUse = "How to use: In Security Center tap 'Inspect All Code Files in APK' to inspect Kotlin, Swift, tests, docs & SHA-256 digests, or export live JSON diagnostics. On iOS, sideload VaultLock.ipa via AltStore, Sideloadly, TrollStore, or Xcode and trust Developer Mode in Settings."
    )
)

@Composable
fun UsageGuideVideoPlayerSection(
    modifier: Modifier = Modifier,
    showFullPictureCards: Boolean = true
) {
    var showFullscreenVideo by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        VideoWalkthroughPlayerCard(
            onOpenFullscreen = { showFullscreenVideo = true }
        )

        if (showFullPictureCards) {
            vaultLockUsageSteps.forEach { step ->
                UsageGuidePictureCard(step = step)
            }
        }
    }

    if (showFullscreenVideo) {
        UsageGuideFullModalDialog(
            onDismiss = { showFullscreenVideo = false }
        )
    }
}

@Composable
fun VideoWalkthroughPlayerCard(
    onOpenFullscreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val videoUri = remember(context) {
        Uri.parse("android.resource://${context.packageName}/${R.raw.vaultlock_usage_guide}")
    }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isPrepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(25_000) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    val activeChapterIndex = remember(currentPositionMs) {
        val idx = vaultLockUsageSteps.indexOfLast { currentPositionMs >= it.startMillis }
        if (idx >= 0) idx else 0
    }

    LaunchedEffect(isPlaying, isPrepared) {
        while (isPlaying && isPrepared) {
            val view = videoViewRef
            if (view != null) {
                currentPositionMs = view.currentPosition.coerceIn(0, durationMs)
                if (!view.isPlaying && currentPositionMs >= durationMs - 250) {
                    isPlaying = false
                }
            }
            delay(250L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianVoid,
        border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("usage_guide_video_player_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VideoLibrary,
                        contentDescription = null,
                        tint = EmeraldShield,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "How-To Video Walkthrough (0:25)",
                        style = MaterialTheme.typography.titleSmall,
                        color = EmeraldShield
                    )
                }
                if (onOpenFullscreen != null) {
                    IconButton(
                        onClick = {
                            runCatching {
                                videoViewRef?.pause()
                                isPlaying = false
                            }
                            onOpenFullscreen()
                        },
                        modifier = Modifier.testTag("usage_guide_video_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = "Fullscreen video guide",
                            tint = SovereignGold
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(videoUri)
                            setOnPreparedListener { mp ->
                                isPrepared = true
                                durationMs = mp.duration.takeIf { it > 0 } ?: 25_000
                                seekTo(100)
                            }
                            setOnCompletionListener {
                                isPlaying = false
                                currentPositionMs = durationMs
                            }
                            setOnErrorListener { _, _, _ ->
                                playbackError = "Tap Replay or review the illustrated guide cards below."
                                isPlaying = false
                                true
                            }
                            videoViewRef = this
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("usage_guide_video_surface")
                )

                if (!isPlaying) {
                    Surface(
                        shape = CircleShape,
                        color = EmeraldShield.copy(alpha = 0.92f),
                        modifier = Modifier.size(56.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val view = videoViewRef
                                if (view != null) {
                                    if (currentPositionMs >= durationMs - 300) {
                                        view.seekTo(0)
                                        currentPositionMs = 0
                                    }
                                    view.start()
                                    isPlaying = true
                                    playbackError = null
                                }
                            },
                            modifier = Modifier.testTag("usage_guide_video_center_play")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Play video walkthrough",
                                tint = ObsidianVoid,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
            }

            if (playbackError != null) {
                Text(
                    text = playbackError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = CrimsonLock
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        val view = videoViewRef ?: return@IconButton
                        if (isPlaying) {
                            view.pause()
                            isPlaying = false
                        } else {
                            if (currentPositionMs >= durationMs - 300) {
                                view.seekTo(0)
                                currentPositionMs = 0
                            }
                            view.start()
                            isPlaying = true
                        }
                    },
                    modifier = Modifier.testTag("usage_guide_video_play_pause")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause video" else "Play video",
                        tint = EmeraldShield
                    )
                }

                IconButton(
                    onClick = {
                        val view = videoViewRef ?: return@IconButton
                        view.seekTo(0)
                        currentPositionMs = 0
                        view.start()
                        isPlaying = true
                        playbackError = null
                    },
                    modifier = Modifier.testTag("usage_guide_video_replay")
                ) {
                    Icon(
                        imageVector = Icons.Default.Replay,
                        contentDescription = "Replay video from start",
                        tint = SovereignGold
                    )
                }

                Slider(
                    value = currentPositionMs.toFloat(),
                    onValueChange = { target ->
                        val ms = target.toInt().coerceIn(0, durationMs)
                        currentPositionMs = ms
                        videoViewRef?.seekTo(ms)
                    },
                    valueRange = 0f..durationMs.coerceAtLeast(1_000).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = EmeraldShield,
                        activeTrackColor = EmeraldShield
                    ),
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = "${formatSeconds(currentPositionMs)}/${formatSeconds(durationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(vaultLockUsageSteps) { index, chapter ->
                    FilterChip(
                        selected = activeChapterIndex == index,
                        onClick = {
                            val view = videoViewRef
                            currentPositionMs = chapter.startMillis
                            view?.seekTo(chapter.startMillis)
                            view?.start()
                            isPlaying = true
                        },
                        label = { Text(chapter.chipLabel) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldShield.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldShield
                        )
                    )
                }
            }

            val currentStep = vaultLockUsageSteps[activeChapterIndex]
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = currentStep.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = SovereignGold
                    )
                    Text(
                        text = currentStep.howToUse,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun UsageGuidePictureCard(
    step: UsageGuideStep,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Image(
            painter = painterResource(id = step.drawableRes),
            contentDescription = step.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
        )
        Text(
            text = step.title,
            style = MaterialTheme.typography.titleSmall,
            color = SovereignGold
        )
        Text(
            text = step.howToUse,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun UsageGuideFullModalDialog(
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .testTag("usage_guide_modal_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MenuBook,
                            contentDescription = null,
                            tint = SovereignGold
                        )
                        Column {
                            Text(
                                text = "VaultLock Video & Picture Guidelines",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Step-by-step video walkthrough & illustrated how-to guide",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("usage_guide_modal_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close guidelines",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    VideoWalkthroughPlayerCard(onOpenFullscreen = null)
                    vaultLockUsageSteps.forEach { step ->
                        UsageGuidePictureCard(step = step)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

private fun formatSeconds(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "%d:%02d".format(mins, secs)
}
