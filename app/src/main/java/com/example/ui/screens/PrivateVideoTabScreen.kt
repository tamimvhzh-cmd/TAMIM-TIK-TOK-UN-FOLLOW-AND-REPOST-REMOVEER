package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsAccessibility
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ConnectedTikTokAccount
import com.example.data.DailyCounters
import com.example.data.LocalAdminConfig
import com.example.service.AutoClearMode
import com.example.service.AutoClearUiState
import com.example.ui.components.IridescentActionButton
import com.example.ui.components.MidnightUnicornCard
import com.example.ui.theme.DeepAbyssNavy
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MistBlue
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RamadanGold
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.UnicornBrushes

@Composable
fun PrivateVideoTabScreen(
    account: ConnectedTikTokAccount,
    config: LocalAdminConfig,
    counters: DailyCounters,
    autoClearState: AutoClearUiState,
    isConnecting: Boolean,
    onConnectUsername: (String) -> Unit,
    onRequestEnableAssistant: () -> Unit,
    onStartAutoPrivate: () -> Unit,
    onOpenExternalTikTok: () -> Unit,
    onSyncProfile: () -> Unit,
    onEditManualCount: (String, Int) -> Unit
) {
    if (!account.connected) {
        PrivateConnectCard(
            isConnecting = isConnecting,
            onConnectUsername = onConnectUsername,
            onOpenExternalTikTok = onOpenExternalTikTok
        )
        return
    }

    var showEditCountDialog by remember { mutableStateOf(false) }

    val totalVideos = account.totalPublicVideos
    val usedToday = counters.effectivePrivateVideoToday
    val limitToday = config.privateVideoDailyLimit
    val progress = if (limitToday > 0) (usedToday.toFloat() / limitToday.toFloat()).coerceIn(0f, 1f) else 0f
    val enabled = autoClearState.serviceEnabled

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top connected bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    AsyncImage(
                        model = account.avatarUrl.ifBlank { R.drawable.ic_tamim_logo },
                        contentDescription = "TikTok profile avatar",
                        placeholder = painterResource(R.drawable.ic_tamim_logo),
                        error = painterResource(R.drawable.ic_tamim_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, RamadanGold.copy(alpha = 0.75f), CircleShape)
                    )
                    Column {
                        Text(
                            text = "ভিডিও প্রাইভেট",
                            style = MaterialTheme.typography.headlineSmall,
                            color = FrostWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = account.username.ifBlank { "@tiktok_user" },
                            style = MaterialTheme.typography.bodySmall,
                            color = RamadanGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row {
                    IconButton(onClick = { showEditCountDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit video count", tint = MistBlue)
                    }
                    IconButton(onClick = onSyncProfile) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Sync from TikTok", tint = RamadanGold)
                    }
                }
            }
        }

        // Auto-Private Assistant Card
        item {
            MidnightUnicornCard(highlighted = enabled) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (enabled) Icons.Rounded.Lock else Icons.Rounded.SettingsAccessibility,
                                contentDescription = null,
                                tint = if (enabled) SafeEmerald else RamadanGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "অটো ভিডিও প্রাইভেট",
                                style = MaterialTheme.typography.titleMedium,
                                color = FrostWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (enabled) SafeEmerald.copy(alpha = 0.16f) else RamadanGold.copy(alpha = 0.16f),
                            border = BorderStroke(
                                1.dp,
                                if (enabled) SafeEmerald.copy(alpha = 0.55f) else RamadanGold.copy(alpha = 0.55f)
                            )
                        ) {
                            Text(
                                text = if (enabled) "চালু • 25/ব্যাচ" else "অনুমতি দরকার",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (enabled) SafeEmerald else RamadanGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "TikTok প্রোফাইলের ভিডিও গ্রিড বা Public posts স্ক্রিন খুলে ফ্লোটিং Start চাপুন — প্রতি ব্যাচে ২৫টি করে সিলেক্ট করে Make private করে দেবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistBlue
                    )

                    if (autoClearState.sessionRemoved > 0 && autoClearState.activeMode == AutoClearMode.PRIVATE_VIDEO) {
                        Text(
                            text = "সর্বশেষ সেশন: ${autoClearState.sessionRemoved} টি প্রাইভেট • ${autoClearState.statusTextBn}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RamadanGold,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IridescentActionButton(
                        text = if (enabled) "TikTok খুলে অটো প্রাইভেট চালু করুন" else "অটো-ক্লিয়ার অ্যাসিস্ট্যান্ট চালু করুন",
                        icon = if (enabled) Icons.Rounded.Bolt else Icons.Rounded.SettingsAccessibility,
                        onClick = if (enabled) onStartAutoPrivate else onRequestEnableAssistant,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "auto_private_start_btn"
                    )
                }
            }
        }

        // Big Total Public Videos Hero Counter Card
        item {
            MidnightUnicornCard(highlighted = true) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = RamadanGold.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, RamadanGold.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = RamadanGold, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "দৈনিক: $usedToday / $limitToday",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RamadanGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = SafeEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, SafeEmerald.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "প্রতি ব্যাচ: 25টি",
                                style = MaterialTheme.typography.labelSmall,
                                color = SafeEmerald,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "$totalVideos",
                        style = MaterialTheme.typography.displayLarge,
                        color = FrostWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "মোট পাবলিক ভিডিও",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistBlue
                    )
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = RamadanGold,
                        trackColor = NavyOutline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }

        // Clear 3-step instructions card
        item {
            MidnightUnicornCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "যেভাবে কাজ করবে",
                        style = MaterialTheme.typography.titleSmall,
                        color = FrostWhite,
                        fontWeight = FontWeight.Bold
                    )
                    GuideStepRow("১", "TikTok-এ আপনার নিজের প্রোফাইলের ভিডিও গ্রিডে যান (অথবা Public posts স্ক্রিন খুলুন)।")
                    GuideStepRow("২", "হলুদ ফ্লোটিং পিলের Start বাটন চাপুন — নিজেই Select multiple চালু করে ২৫টি করে সিলেক্ট করবে।")
                    GuideStepRow("৩", "প্রতিটি ব্যাচে Make private চেপে শেষ হলে নিজে থেকেই স্ক্রল করে পরের ব্যাচে যাবে ও সব শেষ হলে বন্ধ হবে।")
                }
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }

    if (showEditCountDialog) {
        var handle by remember { mutableStateOf(account.username) }
        var countText by remember { mutableStateOf(account.totalPublicVideos.toString()) }
        AlertDialog(
            onDismissRequest = { showEditCountDialog = false },
            containerColor = DeepAbyssNavy,
            title = { Text("মোট পাবলিক ভিডিও আপডেট", color = FrostWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = handle,
                        onValueChange = { handle = it },
                        label = { Text("TikTok Username") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RamadanGold,
                            unfocusedBorderColor = NavyOutline,
                            focusedTextColor = FrostWhite,
                            unfocusedTextColor = FrostWhite
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = countText,
                        onValueChange = { s -> countText = s.filter { it.isDigit() } },
                        label = { Text("মোট পাবলিক ভিডিও সংখ্যা") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RamadanGold,
                            unfocusedBorderColor = NavyOutline,
                            focusedTextColor = FrostWhite,
                            unfocusedTextColor = FrostWhite
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEditManualCount(handle, countText.toIntOrNull() ?: 0)
                        showEditCountDialog = false
                    }
                ) {
                    Text("সেভ", color = RamadanGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditCountDialog = false }) {
                    Text("বাতিল", color = MistBlue)
                }
            }
        )
    }
}

@Composable
private fun GuideStepRow(number: String, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = CircleShape,
            color = RamadanGold.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, RamadanGold.copy(alpha = 0.45f)),
            modifier = Modifier.size(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(number, style = MaterialTheme.typography.labelSmall, color = RamadanGold, fontWeight = FontWeight.Bold)
            }
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = MistBlue, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PrivateConnectCard(
    isConnecting: Boolean,
    onConnectUsername: (String) -> Unit,
    onOpenExternalTikTok: () -> Unit
) {
    var handleInput by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = DeepAbyssNavy.copy(alpha = 0.96f),
            border = BorderStroke(1.2.dp, UnicornBrushes.iridescentBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(RamadanGold.copy(alpha = 0.28f), ObsidianBlack)
                            )
                        )
                        .border(1.5.dp, RamadanGold.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "ভিডিও প্রাইভেট",
                        tint = RamadanGold,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(
                    text = "ভিডিও প্রাইভেট",
                    style = MaterialTheme.typography.headlineMedium,
                    color = FrostWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "অ্যাকাউন্ট কানেক্ট করুন",
                    style = MaterialTheme.typography.titleMedium,
                    color = RamadanGold,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "আপনার TikTok @username লিখুন — সাথে সাথেই মোট পাবলিক ভিডিও সংখ্যা ও প্রোফাইল কানেক্ট হয়ে যাবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue,
                    textAlign = TextAlign.Center
                )
                OutlinedTextField(
                    value = handleInput,
                    onValueChange = { handleInput = it },
                    label = { Text("TikTok @username") },
                    placeholder = { Text("@yourname") },
                    leadingIcon = {
                        Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = RamadanGold)
                    },
                    singleLine = true,
                    enabled = !isConnecting,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RamadanGold,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite,
                        focusedLabelColor = RamadanGold
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("private_username_input")
                )
                IridescentActionButton(
                    text = if (isConnecting) "কানেক্ট হচ্ছে..." else "কানেক্ট করুন",
                    icon = if (isConnecting) null else Icons.Rounded.Link,
                    enabled = !isConnecting && handleInput.trim().removePrefix("@").isNotBlank(),
                    onClick = { onConnectUsername(handleInput) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "private_connect_button"
                )
                if (isConnecting) {
                    CircularProgressIndicator(
                        color = RamadanGold,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                }
                TextButton(onClick = onOpenExternalTikTok) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, tint = MistBlue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("TikTok অ্যাপ খুলুন", color = MistBlue)
                }
            }
        }
    }
}
