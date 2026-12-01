package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun GamesAndGeminiHubScreen(
    onOpenExternalBrowser: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Reflex Game, 1 = Memory Grid

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianVoid, DeepVaultNavy, Color(0xFF0F1E29))
                )
            )
            .systemBarsPadding()
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Focus Games & Safe Hub",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Interactive focus games & external browser (ChatGPT + 20k AI resume sites open)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA0AEC0)
                    )
                }
                OutlinedButton(
                    onClick = onOpenExternalBrowser,
                    border = BorderStroke(1.dp, EmeraldShield),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("hub_open_external_browser_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = EmeraldShield,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Browser",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldShield,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TabButton(
                    modifier = Modifier.weight(1f),
                    title = "Reflex Trainer",
                    icon = Icons.Filled.SportsEsports,
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 }
                )
                TabButton(
                    modifier = Modifier.weight(1f),
                    title = "Memory Grid",
                    icon = Icons.Filled.GridView,
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (selectedTab == 0) {
                    CoolGamesSection()
                } else {
                    MemorySequenceGameSection()
                }
            }
        }
    }
}

@Composable
private fun TabButton(
    modifier: Modifier = Modifier,
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(50.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) SovereignGold.copy(alpha = 0.25f) else Color(0xFF1E293B),
        border = BorderStroke(1.dp, if (selected) SovereignGold else Color(0xFF334155))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) SovereignGold else Color(0xFF94A3B8),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else Color(0xFF94A3B8)
            )
        }
    }
}

@Composable
private fun CoolGamesSection() {
    var gameScore by remember { mutableIntStateOf(0) }
    var reactionState by remember { mutableStateOf("Tap 'Start' to test focus reflex") }
    var isWaiting by remember { mutableStateOf(false) }
    var startTime by remember { mutableLongStateOf(0L) }
    var bestReactionMs by remember { mutableLongStateOf(0L) }
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = SovereignGold
                        )
                        Text(
                            text = "Reflex & Focus Trainer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = reactionState,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFCBD5E1),
                        textAlign = TextAlign.Center
                    )
                    if (bestReactionMs > 0L) {
                        Text(
                            text = "Best Reaction: ${bestReactionMs}ms",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldShield,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = {
                            if (!isWaiting) {
                                isWaiting = true
                                reactionState = "Wait for green light..."
                                scope.launch {
                                    delay(Random.nextLong(1000L, 2500L))
                                    startTime = System.currentTimeMillis()
                                    reactionState = "TAP NOW!"
                                }
                            } else if (startTime > 0L) {
                                val elapsed = System.currentTimeMillis() - startTime
                                if (bestReactionMs == 0L || elapsed < bestReactionMs) {
                                    bestReactionMs = elapsed
                                }
                                reactionState = "Great! Reflex: ${elapsed}ms. Tap to play again."
                                isWaiting = false
                                startTime = 0L
                                gameScore += 10
                            } else {
                                reactionState = "Too early! Wait for green."
                                isWaiting = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (reactionState == "TAP NOW!") EmeraldShield else SovereignGold
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = if (!isWaiting) "Start Reflex Test" else if (startTime > 0L) "TAP NOW!" else "Get Ready...",
                            fontWeight = FontWeight.Bold,
                            color = DeepVaultNavy
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Session Focus Score",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Points earned from focus drills: $gameScore pts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SovereignGold
                    )
                }
            }
        }
    }
}

@Composable
private fun MemorySequenceGameSection() {
    var level by remember { mutableIntStateOf(1) }
    var sequence by remember { mutableStateOf(listOf<Int>()) }
    var highlightedTile by remember { mutableIntStateOf(-1) }
    var userStep by remember { mutableIntStateOf(0) }
    var isPlayingSequence by remember { mutableStateOf(false) }
    var isUserTurn by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Tap 'Start Round' and repeat the glowing sequence.") }
    val scope = rememberCoroutineScope()

    fun startRound(targetLevel: Int) {
        isPlayingSequence = true
        isUserTurn = false
        userStep = 0
        val nextSeq = List(targetLevel + 2) { Random.nextInt(0, 4) }
        sequence = nextSeq
        statusText = "Watch the sequence (Level $targetLevel)..."
        scope.launch {
            delay(400L)
            for (tile in nextSeq) {
                highlightedTile = tile
                delay(420L)
                highlightedTile = -1
                delay(200L)
            }
            isPlayingSequence = false
            isUserTurn = true
            statusText = "Your turn! Tap ${nextSeq.size} tiles in order."
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = SovereignGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Memory Pattern Grid • Level $level",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE2E8F0),
                        textAlign = TextAlign.Center
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (row in 0..1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                for (col in 0..1) {
                                    val idx = row * 2 + col
                                    val isLit = highlightedTile == idx
                                    val tileColor = when (idx) {
                                        0 -> EmeraldShield
                                        1 -> SovereignGold
                                        2 -> Color(0xFF38BDF8)
                                        else -> Color(0xFFA78BFA)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isLit) tileColor else tileColor.copy(alpha = 0.22f),
                                        border = BorderStroke(2.dp, tileColor),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(84.dp)
                                            .clickable(enabled = isUserTurn && !isPlayingSequence) {
                                                if (sequence.getOrNull(userStep) == idx) {
                                                    val nextStep = userStep + 1
                                                    if (nextStep >= sequence.size) {
                                                        isUserTurn = false
                                                        val nextLevel = level + 1
                                                        level = nextLevel
                                                        statusText = "Correct! Advancing to Level $nextLevel."
                                                    } else {
                                                        userStep = nextStep
                                                    }
                                                } else {
                                                    isUserTurn = false
                                                    level = 1
                                                    statusText = "Wrong tile! Reset to Level 1. Try again."
                                                }
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isLit) ObsidianVoid else Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { if (!isPlayingSequence) startRound(level) },
                        enabled = !isPlayingSequence,
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(
                            text = if (isPlayingSequence) "Watch Pattern..." else "Start Level $level",
                            fontWeight = FontWeight.Bold,
                            color = DeepVaultNavy
                        )
                    }
                }
            }
        }
    }
}
