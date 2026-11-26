package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun GamesAndGeminiHubScreen(
    onNavigateHome: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Cool Games, 1 = Gemini Features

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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Cool Games & Gemini Hub",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Redirected diversion & background feature center",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA0AEC0)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SovereignGold.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, SovereignGold)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = SovereignGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Active",
                            style = MaterialTheme.typography.labelMedium,
                            color = SovereignGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Tab Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TabButton(
                    modifier = Modifier.weight(1f),
                    title = "Cool Games",
                    icon = Icons.Filled.SportsEsports,
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 }
                )
                TabButton(
                    modifier = Modifier.weight(1f),
                    title = "Gemini Features",
                    icon = Icons.Filled.Psychology,
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 }
                )
            }

            // Content Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (selectedTab == 0) {
                    CoolGamesSection()
                } else {
                    GeminiFeaturesSection()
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
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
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
                        modifier = Modifier.fillMaxWidth().height(52.dp)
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
                        text = "Brain Puzzle Grid",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Score earned from redirected focus activities: $gameScore pts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SovereignGold
                    )
                    Text(
                        text = "Playing casual logic games keeps your mind active and channels login attempts into productive focus.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA0AEC0)
                    )
                }
            }
        }
    }
}

@Composable
private fun GeminiFeaturesSection() {
    var generatedInsight by remember {
        mutableStateOf("Tap below to generate an instant Gemini AI focus insight, logic puzzle, or productivity challenge.")
    }
    var isLoading by remember { mutableStateOf(false) }

    val sampleGeminiInsights = listOf(
        "Gemini Focus Insight: 'Deep work is the superpower of the 21st century. Eliminating distractions for 90 minutes yields 4x more output than fragmented attention.'",
        "Gemini Logic Challenge: 'If you have 3 boxes: one with apples, one with oranges, and one with both, and all are labeled incorrectly, how many do you need to open to fix all labels? Answer: Just 1 from the mixed box!'",
        "Gemini Productivity Prompt: 'Reframe restricted moments as opportunities for skill building. Take 15 minutes to learn a new programming syntax or algorithm.'",
        "Gemini Algorithm Spotlight: 'Binary Search operates in O(log n) time complexity, dividing the search space in half with every iteration. Highly efficient for large datasets.'",
        "Gemini Health & Mindset Tip: 'Consistent micro-breaks every 50 minutes reduce cognitive fatigue and enhance long-term problem-solving stamina.'"
    )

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
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Psychology,
                            contentDescription = null,
                            tint = SovereignGold,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Gemini AI Knowledge & Focus Engine",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0F172A),
                        border = BorderStroke(1.dp, Color(0xFF334155))
                    ) {
                        Text(
                            text = generatedInsight,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE2E8F0),
                            modifier = Modifier.padding(16.dp)
                        )
                    }

                    Button(
                        onClick = {
                            isLoading = true
                            val nextInsight = sampleGeminiInsights.random()
                            generatedInsight = nextInsight
                            isLoading = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignGold),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = DeepVaultNavy
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Generate Fresh Gemini Insight",
                            fontWeight = FontWeight.Bold,
                            color = DeepVaultNavy
                        )
                    }
                }
            }
        }
    }
}
