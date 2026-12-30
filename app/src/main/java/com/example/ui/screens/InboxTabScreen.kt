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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SettingsAccessibility
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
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
import com.example.ui.theme.InboxSkyBlue
import com.example.ui.theme.MistBlue
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.UnicornBrushes
import com.example.ui.theme.WarningCoral

@Composable
fun InboxTabScreen(
    account: ConnectedTikTokAccount,
    config: LocalAdminConfig,
    counters: DailyCounters,
    protectedNames: List<String>,
    autoClearState: AutoClearUiState,
    isConnecting: Boolean,
    onConnectUsername: (String) -> Unit,
    onRequestEnableAssistant: () -> Unit,
    onStartAutoInboxDelete: () -> Unit,
    onOpenExternalTikTok: () -> Unit,
    onAddProtectedName: (String) -> Unit,
    onRemoveProtectedName: (String) -> Unit
) {
    if (!account.connected) {
        InboxConnectCard(
            isConnecting = isConnecting,
            onConnectUsername = onConnectUsername,
            onOpenExternalTikTok = onOpenExternalTikTok
        )
        return
    }

    var nameInput by remember { mutableStateOf("") }
    val usedToday = counters.effectiveInboxDeleteToday
    val limitToday = config.inboxDeleteDailyLimit
    val progress = if (limitToday > 0) (usedToday.toFloat() / limitToday.toFloat()).coerceIn(0f, 1f) else 0f
    val enabled = autoClearState.serviceEnabled

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header mini bar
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
                            .border(1.5.dp, InboxSkyBlue.copy(alpha = 0.75f), CircleShape)
                    )
                    Column {
                        Text(
                            text = "ইনবক্স ডিলিট",
                            style = MaterialTheme.typography.headlineSmall,
                            color = FrostWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = account.username.ifBlank { "@tiktok_user" },
                            style = MaterialTheme.typography.bodySmall,
                            color = InboxSkyBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onOpenExternalTikTok) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open TikTok", tint = InboxSkyBlue)
                }
            }
        }

        // Auto-Inbox Assistant Card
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
                                imageVector = if (enabled) Icons.Rounded.DeleteSweep else Icons.Rounded.SettingsAccessibility,
                                contentDescription = null,
                                tint = if (enabled) SafeEmerald else InboxSkyBlue,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "অটো ইনবক্স চ্যাট ডিলিট",
                                style = MaterialTheme.typography.titleMedium,
                                color = FrostWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (enabled) SafeEmerald.copy(alpha = 0.16f) else InboxSkyBlue.copy(alpha = 0.16f),
                            border = BorderStroke(
                                1.dp,
                                if (enabled) SafeEmerald.copy(alpha = 0.55f) else InboxSkyBlue.copy(alpha = 0.55f)
                            )
                        ) {
                            Text(
                                text = if (enabled) "পিন সুরক্ষিত" else "অনুমতি দরকার",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (enabled) SafeEmerald else InboxSkyBlue,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "TikTok-এর Inbox লিস্টে গিয়ে ফ্লোটিং Start চাপুন — পিন করা চ্যাট ও সিস্টেম নোটিফিকেশন বাদ রেখে বাকি চ্যাটগুলো অটো লং-প্রেস → Delete করে মুছে দেবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistBlue
                    )

                    if (autoClearState.sessionRemoved > 0 && autoClearState.activeMode == AutoClearMode.INBOX_DELETE) {
                        Text(
                            text = "সর্বশেষ সেশন: ${autoClearState.sessionRemoved} টি ডিলিট • ${autoClearState.statusTextBn}",
                            style = MaterialTheme.typography.labelSmall,
                            color = InboxSkyBlue,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IridescentActionButton(
                        text = if (enabled) "TikTok খুলে ইনবক্স ডিলিট শুরু করুন" else "অটো-ক্লিয়ার অ্যাসিস্ট্যান্ট চালু করুন",
                        icon = if (enabled) Icons.Rounded.Bolt else Icons.Rounded.SettingsAccessibility,
                        onClick = if (enabled) onStartAutoInboxDelete else onRequestEnableAssistant,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "auto_inbox_start_btn"
                    )
                }
            }
        }

        // Hero Daily Delete Counter Card
        item {
            MidnightUnicornCard(highlighted = true) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = InboxSkyBlue.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, InboxSkyBlue.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.PushPin, contentDescription = null, tint = InboxSkyBlue, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "পিন + সিস্টেম বাদ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InboxSkyBlue,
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
                                text = "সুরক্ষিত: ${protectedNames.size} টি",
                                style = MaterialTheme.typography.labelSmall,
                                color = SafeEmerald,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "$usedToday",
                        style = MaterialTheme.typography.displayLarge,
                        color = FrostWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "আজকে ডিলিট হয়েছে / দৈনিক লিমিট $limitToday",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistBlue
                    )
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = InboxSkyBlue,
                        trackColor = NavyOutline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }

        // Custom Protected Names / Whitelist Card
        item {
            MidnightUnicornCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = InboxSkyBlue, modifier = Modifier.size(20.dp))
                        Text(
                            text = "সুরক্ষিত তালিকা (ডিলিট হবে না)",
                            style = MaterialTheme.typography.titleSmall,
                            color = FrostWhite,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "পিন করা চ্যাট ও সিস্টেম নোটিফিকেশন ছাড়াও যেসব নাম বা ইউজারনেম এখানে যোগ করবেন, সেগুলো কখনো ডিলিট হবে না।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistBlue
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { if (it.length <= 60) nameInput = it },
                            label = { Text("নাম বা @username") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = InboxSkyBlue,
                                unfocusedBorderColor = NavyOutline,
                                focusedTextColor = FrostWhite,
                                unfocusedTextColor = FrostWhite,
                                focusedLabelColor = InboxSkyBlue
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("inbox_protect_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                if (nameInput.trim().isNotBlank()) {
                                    onAddProtectedName(nameInput)
                                    nameInput = ""
                                }
                            },
                            enabled = nameInput.trim().isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = InboxSkyBlue.copy(alpha = 0.22f),
                                contentColor = InboxSkyBlue
                            ),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("inbox_protect_add_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add protected name", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("যোগ", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (protectedNames.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianBlack.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, NavyOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "এখনো আলাদা কোনো নাম যোগ করা হয়নি। শুধু পিন করা ও সিস্টেম চ্যাট বাদ থাকবে।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistBlue,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        if (protectedNames.isNotEmpty()) {
            items(protectedNames, key = { it.lowercase() }) { protectedName ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DeepAbyssNavy.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, InboxSkyBlue.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = InboxSkyBlue, modifier = Modifier.size(18.dp))
                            Text(
                                text = protectedName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = FrostWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onRemoveProtectedName(protectedName) },
                            modifier = Modifier.testTag("inbox_protect_remove_${protectedName.lowercase().replace(" ", "_")}")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove $protectedName", tint = WarningCoral)
                        }
                    }
                }
            }
        }

        // 3-step guide
        item {
            MidnightUnicornCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "যেভাবে কাজ করবে",
                        style = MaterialTheme.typography.titleSmall,
                        color = FrostWhite,
                        fontWeight = FontWeight.Bold
                    )
                    InboxGuideStepRow("১", "TikTok-এ Inbox ট্যাবে যান (যাতে চ্যাট লিস্ট দেখা যায়)।")
                    InboxGuideStepRow("২", "নীল ফ্লোটিং পিলের Start চাপুন — প্রতিটি চ্যাট লং-প্রেস করে পিন (Unpin) চেক করবে।")
                    InboxGuideStepRow("৩", "পিন করা না হলে Delete → কনফার্ম Delete চেপে মুছবে এবং সব শেষ হলে নিজে থেকেই বন্ধ হবে।")
                }
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }
}

@Composable
private fun InboxGuideStepRow(number: String, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = CircleShape,
            color = InboxSkyBlue.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, InboxSkyBlue.copy(alpha = 0.45f)),
            modifier = Modifier.size(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(number, style = MaterialTheme.typography.labelSmall, color = InboxSkyBlue, fontWeight = FontWeight.Bold)
            }
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = MistBlue, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun InboxConnectCard(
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
                                listOf(InboxSkyBlue.copy(alpha = 0.28f), ObsidianBlack)
                            )
                        )
                        .border(1.5.dp, InboxSkyBlue.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MarkChatRead,
                        contentDescription = "ইনবক্স ডিলিট",
                        tint = InboxSkyBlue,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(
                    text = "ইনবক্স ডিলিট",
                    style = MaterialTheme.typography.headlineMedium,
                    color = FrostWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "অ্যাকাউন্ট কানেক্ট করুন",
                    style = MaterialTheme.typography.titleMedium,
                    color = InboxSkyBlue,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "আপনার TikTok @username লিখুন — কানেক্ট হলে পিন করা ও সিস্টেম চ্যাট বাদ রেখে ইনবক্স পরিষ্কার করতে পারবেন।",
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
                        Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = InboxSkyBlue)
                    },
                    singleLine = true,
                    enabled = !isConnecting,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = InboxSkyBlue,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite,
                        focusedLabelColor = InboxSkyBlue
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inbox_username_input")
                )
                IridescentActionButton(
                    text = if (isConnecting) "কানেক্ট হচ্ছে..." else "কানেক্ট করুন",
                    icon = if (isConnecting) null else Icons.Rounded.Link,
                    enabled = !isConnecting && handleInput.trim().removePrefix("@").isNotBlank(),
                    onClick = { onConnectUsername(handleInput) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "inbox_connect_button"
                )
                if (isConnecting) {
                    CircularProgressIndicator(
                        color = InboxSkyBlue,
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
