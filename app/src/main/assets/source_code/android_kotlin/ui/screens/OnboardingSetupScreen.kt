package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PublicOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ADMIN_PIN_LENGTH
import com.example.ui.components.NumericPinPad
import com.example.ui.components.PinDotsIndicator
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.DeepVaultNavy
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SovereignGold

@Composable
fun OnboardingSetupScreen(
    onSetupComplete: (
        masterPin: String,
        separateAppPin: String,
        includeCoreBanks: Boolean,
        enableWebBlocker: Boolean,
        paydayScheduleText: String,
        hourlyPayRateCents: Long
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var includeCoreBanks by remember { mutableStateOf(true) }
    var enableWebBlocker by remember { mutableStateOf(true) }
    var paydayScheduleInput by remember { mutableStateOf("") }
    var hourlyRateInput by remember { mutableStateOf("25.00") }
    var paydayInputError by remember { mutableStateOf<String?>(null) }
    var masterPin by remember { mutableStateOf("") }
    var separateAppPin by remember { mutableStateOf("") }
    var confirmSeparatePin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianVoid, DeepVaultNavy)
                )
            )
            .systemBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_vault_banner),
                    contentDescription = "VaultLock Security Vault",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.2f),
                                    ObsidianVoid.copy(alpha = 0.92f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = EmeraldShield,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "STEP ${step + 1} OF 4",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldShield
                        )
                    }
                    Text(
                        text = when (step) {
                            0 -> "24-Hour Payday & Bank Lock"
                            1 -> "Set Vault Master PIN"
                            2 -> "Set Separate In-App PIN"
                            else -> "Confirm & Seal 24-Hour Vault"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                }
            }

            when (step) {
                0 -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = SovereignGold
                                )
                                Text(
                                    text = "Configure 24-Hour Payday Lock",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Text(
                                text = "VaultLock blocks 20,000 banks, online banking, prepaid banks (Chime, Netspend, Green Dot, GO2bank, Bluebird), Yahoo Mail, and Google AI Studio, while keeping 20,000 AI resume websites (ChatGPT) open, prevents uninstalling itself, and keeps auto-locking every 24 hours tied to your hourly pay and payday.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = SovereignGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "When Do You Get Paid on Payday?",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = SovereignGold
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("Friday 12:00 AM", "Bi-Weekly Fri", "1st & 15th").forEach { preset ->
                                            OutlinedButton(
                                                onClick = {
                                                    paydayScheduleInput = preset
                                                    paydayInputError = null
                                                },
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (paydayScheduleInput == preset) EmeraldShield else MaterialTheme.colorScheme.outline
                                                )
                                            ) {
                                                Text(
                                                    text = preset,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = paydayScheduleInput,
                                        onValueChange = {
                                            paydayScheduleInput = it
                                            paydayInputError = null
                                        },
                                        label = { Text("Payday day & time (e.g. Friday 5:00 AM)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("onboarding_payday_schedule_input")
                                    )
                                    OutlinedTextField(
                                        value = hourlyRateInput,
                                        onValueChange = {
                                            hourlyRateInput = it
                                            paydayInputError = null
                                        },
                                        label = { Text("Hourly pay rate ($/hr)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("onboarding_hourly_rate_input")
                                    )
                                    if (paydayInputError != null) {
                                        Text(
                                            text = paydayInputError.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CrimsonLock
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = includeCoreBanks,
                                        onCheckedChange = { includeCoreBanks = it },
                                        colors = CheckboxDefaults.colors(checkedColor = EmeraldShield)
                                    )
                                    Column(modifier = Modifier.padding(start = 6.dp)) {
                                        Text(
                                            text = "Block Banks, Prepaid, Yahoo Mail & AI Builder Apps",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "Blocks Chime, Netspend, Green Dot, GO2bank, Bluebird, Chase, BofA, Yahoo Mail & Play Store AI apps (ChatGPT, Claude, Replit, Cursor, Lovable, Bolt, Gemini).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = enableWebBlocker,
                                        onCheckedChange = { enableWebBlocker = it },
                                        colors = CheckboxDefaults.colors(checkedColor = EmeraldShield)
                                    )
                                    Column(modifier = Modifier.padding(start = 6.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PublicOff,
                                                contentDescription = null,
                                                tint = EmeraldShield,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Block Banking, AI Studio & AI Builder Websites",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                        }
                                        Text(
                                            text = "Filters online banking portals, Google AI Studio (aistudio.google.com) & AI builder websites (v0.dev, bolt.new, replit.com, lovable.dev, chatgpt.com, claude.ai) via Zero-Slowdown DNS-Only VPN (/32), 127.0.0.1 hosts & Link Guard.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val parsedRate = hourlyRateInput.trim().toDoubleOrNull()
                                    if (paydayScheduleInput.trim().isEmpty()) {
                                        paydayInputError = "Please enter or pick when you get paid on payday."
                                        return@Button
                                    }
                                    if (parsedRate == null || parsedRate <= 0.0) {
                                        paydayInputError = "Enter a valid hourly pay rate greater than 0."
                                        return@Button
                                    }
                                    paydayInputError = null
                                    pinError = null
                                    step = 1
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("onboarding_next_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldShield,
                                    contentColor = ObsidianVoid
                                ),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(
                                    text = "Continue to Vault Master PIN",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null
                                )
                            }
                        }
                    }
                }

                1 -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { step = 0 }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back"
                                    )
                                }
                                Text(
                                    text = "Set 6-Digit Vault Master PIN",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Text(
                                text = "This Vault Master PIN seals your 24-hour payday commitment ($${hourlyRateInput.ifBlank { "25.00" }}/hr • ${paydayScheduleInput.ifBlank { "Payday" }}) and keeps it auto-locked every 24 hours. You will next set a DIFFERENT Separate In-App PIN.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            PinDotsIndicator(
                                pinLength = ADMIN_PIN_LENGTH,
                                filledCount = masterPin.length
                            )
                            NumericPinPad(
                                onDigit = { digit ->
                                    if (masterPin.length < ADMIN_PIN_LENGTH) {
                                        val next = masterPin + digit
                                        masterPin = next
                                        if (next.length == ADMIN_PIN_LENGTH) {
                                            separateAppPin = ""
                                            pinError = null
                                            step = 2
                                        }
                                    }
                                },
                                onBackspace = {
                                    if (masterPin.isNotEmpty()) masterPin = masterPin.dropLast(1)
                                },
                                onClear = { masterPin = "" }
                            )
                        }
                    }
                }

                2 -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = {
                                    masterPin = ""
                                    separateAppPin = ""
                                    pinError = null
                                    step = 1
                                }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back"
                                    )
                                }
                                Text(
                                    text = "Set Separate In-App PIN",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Text(
                                text = "Choose a DIFFERENT 6-digit Separate In-App PIN used inside VaultLock controls. It cannot be the same as your Vault Master PIN.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            PinDotsIndicator(
                                pinLength = ADMIN_PIN_LENGTH,
                                filledCount = separateAppPin.length,
                                isError = pinError != null
                            )
                            if (pinError != null) {
                                Text(
                                    text = pinError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonLock,
                                    textAlign = TextAlign.Center
                                )
                            }
                            NumericPinPad(
                                onDigit = { digit ->
                                    pinError = null
                                    if (separateAppPin.length < ADMIN_PIN_LENGTH) {
                                        val next = separateAppPin + digit
                                        separateAppPin = next
                                        if (next.length == ADMIN_PIN_LENGTH) {
                                            if (next == masterPin) {
                                                pinError = "Must be different from your Vault Master PIN."
                                                separateAppPin = ""
                                            } else {
                                                confirmSeparatePin = ""
                                                step = 3
                                            }
                                        }
                                    }
                                },
                                onBackspace = {
                                    if (separateAppPin.isNotEmpty()) {
                                        separateAppPin = separateAppPin.dropLast(1)
                                    }
                                },
                                onClear = { separateAppPin = "" }
                            )
                        }
                    }
                }

                else -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = {
                                    separateAppPin = ""
                                    confirmSeparatePin = ""
                                    pinError = null
                                    step = 2
                                }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back"
                                    )
                                }
                                Text(
                                    text = "Confirm Separate In-App PIN",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Text(
                                text = "Re-enter your Separate In-App PIN to seal your 24-hour payday lock (${paydayScheduleInput.ifBlank { "Every Friday" }}). Blocked banking apps and uninstalling VaultLock itself stay locked every 24 hours, while installing apps on your phone remains allowed.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            PinDotsIndicator(
                                pinLength = ADMIN_PIN_LENGTH,
                                filledCount = confirmSeparatePin.length,
                                isError = pinError != null
                            )
                            if (pinError != null) {
                                Text(
                                    text = pinError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonLock
                                )
                            }
                            NumericPinPad(
                                onDigit = { digit ->
                                    pinError = null
                                    if (confirmSeparatePin.length < ADMIN_PIN_LENGTH) {
                                        val next = confirmSeparatePin + digit
                                        confirmSeparatePin = next
                                        if (next.length == ADMIN_PIN_LENGTH) {
                                            if (next == separateAppPin && next != masterPin) {
                                                val rateCents = ((hourlyRateInput.trim().toDoubleOrNull() ?: 25.0) * 100.0)
                                                    .toLong()
                                                    .coerceAtLeast(100L)
                                                onSetupComplete(
                                                    masterPin,
                                                    separateAppPin,
                                                    includeCoreBanks,
                                                    enableWebBlocker,
                                                    paydayScheduleInput.trim().ifBlank { "Every Friday / 24-Hour Payday" },
                                                    rateCents
                                                )
                                            } else {
                                                pinError = "Separate PIN did not match. Try again."
                                                confirmSeparatePin = ""
                                            }
                                        }
                                    }
                                },
                                onBackspace = {
                                    if (confirmSeparatePin.isNotEmpty()) {
                                        confirmSeparatePin = confirmSeparatePin.dropLast(1)
                                    }
                                },
                                onClear = { confirmSeparatePin = "" }
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = EmeraldShield,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Dual PBKDF2 PINs • Sealed Every 24 Hours",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EmeraldShield.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldShield,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Uses real Android Usage Access, WindowManager Overlay Shield, Link Guard, Play Store Third-Party Browser Support, and Device Admin self-uninstall lock — zero simulation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
