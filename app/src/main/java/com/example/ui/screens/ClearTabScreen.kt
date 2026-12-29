package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RepeatOn
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.FollowingItem
import com.example.data.FollowingStatus
import com.example.data.LocalAdminConfig
import com.example.data.QueueRunnerState
import com.example.data.RepostItem
import com.example.data.RepostQueueState
import com.example.data.RepostStatus
import com.example.ui.components.IridescentActionButton
import com.example.ui.components.MidnightUnicornCard
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CosmicPeriwinkle
import com.example.ui.theme.DeepAbyssNavy
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.GlowingSkyCyan
import com.example.ui.theme.MistBlue
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PearlPinkGlint
import com.example.ui.theme.RamadanGold
import com.example.ui.theme.RoyalSlateBlue
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.UnicornBrushes
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.SettingsAccessibility
import com.example.service.AutoClearMode
import com.example.service.AutoClearUiState
import com.example.ui.theme.WarningCoral

@Composable
fun RepostClearTabScreen(
    account: ConnectedTikTokAccount,
    config: LocalAdminConfig,
    counters: DailyCounters,
    reposts: List<RepostItem>,
    queueState: RepostQueueState,
    autoClearState: AutoClearUiState,
    isConnecting: Boolean,
    onConnectUsername: (String) -> Unit,
    onRequestEnableAssistant: () -> Unit,
    onStartAutoClear: () -> Unit,
    onOpenExternalTikTok: () -> Unit,
    onSyncProfile: () -> Unit,
    onClearClick: () -> Unit,
    onPauseResume: () -> Unit,
    onCancelQueue: () -> Unit,
    onMarkRemoved: () -> Unit,
    onSkip: () -> Unit,
    onOpenVideo: (RepostItem) -> Unit,
    onToggleWhitelist: (RepostItem) -> Unit,
    onRequeue: (RepostItem) -> Unit,
    onDelete: (RepostItem) -> Unit,
    onImportRaw: (String) -> Unit,
    onAddManualUrl: (String) -> Unit,
    onEditManualCount: (String, Int) -> Unit
) {
    if (!account.connected) {
        ConnectAccountPromptCard(
            title = "রিপোস্ট ক্লিয়ার",
            subtitle = "আপনার TikTok @username লিখুন — সাথে সাথেই আপনার প্রোফাইল কানেক্ট হয়ে যাবে (কোনো সাদা স্ক্রিন ছাড়াই)।",
            icon = Icons.Rounded.RepeatOn,
            accent = PearlPinkGlint,
            isConnecting = isConnecting,
            inputTag = "repost_username_input",
            buttonTag = "repost_connect_button",
            onConnectUsername = onConnectUsername,
            onOpenExternalTikTok = onOpenExternalTikTok
        )
        return
    }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showEditCountDialog by remember { mutableStateOf(false) }
    var showEmptyHelpDialog by remember { mutableStateOf(false) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val txt = try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            } catch (_: Exception) { null }
            if (!txt.isNullOrBlank()) onImportRaw(txt)
        }
    }

    val totalCount = maxOf(account.totalReposts, reposts.size)
    val queuedCount = reposts.count { !it.whitelisted && it.parsedStatus == RepostStatus.QUEUED }
    val usedToday = counters.effectiveRepostToday
    val limitToday = config.repostDailyLimit

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ConnectedMiniBar(
                account = account,
                title = "রিপোস্ট ক্লিয়ার",
                accent = PearlPinkGlint,
                onSyncClick = onSyncProfile,
                onEditClick = { showEditCountDialog = true }
            )
        }

        // Real Auto-Clear Assistant Card (runs directly on the official TikTok app!)
        item {
            AutoClearAssistantCard(
                mode = AutoClearMode.REPOST,
                autoClearState = autoClearState,
                delayMs = config.autoActionDelayMs,
                accent = PearlPinkGlint,
                onEnableClick = onRequestEnableAssistant,
                onStartClick = onStartAutoClear
            )
        }

        // Big Total Reposts & Clear Button Card
        item {
            TotalCounterHeroCard(
                label = "মোট রিপোস্ট",
                totalCount = totalCount,
                queuedCount = queuedCount,
                usedToday = usedToday,
                dailyLimit = limitToday,
                badgeText = "দৈনিক লিমিট: $usedToday / $limitToday",
                accent = PearlPinkGlint,
                secondaryAccent = AuroraViolet,
                icon = Icons.Rounded.RepeatOn,
                clearButtonTag = "repost_clear_button",
                onClearClick = {
                    if (queuedCount > 0) onClearClick() else showEmptyHelpDialog = true
                },
                clearLabel = if (queuedCount > 0) "ক্লিয়ার ($queuedCount)" else "ম্যানুয়াল কিউ / ফাইল ইমপোর্ট"
            )
        }

        // Live Queue Runner
        if (queueState.running || queueState.limitReached || queueState.processedInSession > 0) {
            item {
                ActiveQueueCard(
                    title = if (queueState.limitReached) "আজকের রিপোস্ট লিমিট পূর্ণ" else "রিপোস্ট ক্লিয়ার চলছে",
                    statusText = queueState.statusMessageBn,
                    running = queueState.running,
                    paused = queueState.paused,
                    countdown = queueState.countdownSeconds,
                    processed = queueState.processedInSession,
                    total = queueState.totalInSession,
                    accent = PearlPinkGlint,
                    doneLabel = "Removed",
                    onOpen = { queueState.currentTarget?.let(onOpenVideo) },
                    onDone = onMarkRemoved,
                    onSkip = onSkip,
                    onPauseResume = onPauseResume,
                    onCancel = onCancelQueue
                )
            }
        }

        // Utility Row: Paste + Import JSON/TXT + Add + Open TikTok
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isNotBlank()) onImportRaw(pasted) else showAddDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, PearlPinkGlint.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PearlPinkGlint),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("পেস্ট", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { importer.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = "Import file", modifier = Modifier.size(18.dp))
                }
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add manually", modifier = Modifier.size(18.dp))
                }
                OutlinedButton(
                    onClick = onOpenExternalTikTok,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GlowingSkyCyan),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open TikTok", modifier = Modifier.size(18.dp))
                }
            }
        }

        if (reposts.isEmpty()) {
            item {
                MidnightUnicornCard {
                    Text(
                        text = "TikTok অ্যাপ থেকে রিপোস্ট ভিডিওর লিংক কপি করে 'পেস্ট' চাপুন, অথবা TikTok-এর ডাউনলোড করা JSON/TXT ফাইল ইমপোর্ট করুন। এরপর 'ক্লিয়ার' চাপলেই সরাসরি আসল TikTok অ্যাপে খুলে রিমুভ করতে পারবেন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistBlue,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            items(reposts, key = { it.id }) { item ->
                CompactQueueRow(
                    title = item.shortLabel,
                    subtitle = if (item.whitelisted) "সুরক্ষিত (Keep)" else item.parsedStatus.labelBn,
                    whitelisted = item.whitelisted,
                    isQueued = item.parsedStatus == RepostStatus.QUEUED,
                    accent = if (item.whitelisted) RamadanGold else if (item.parsedStatus == RepostStatus.REMOVED) SafeEmerald else PearlPinkGlint,
                    icon = Icons.Rounded.RepeatOn,
                    onToggleWhitelist = { onToggleWhitelist(item) },
                    onOpen = { onOpenVideo(item) },
                    onRequeue = { onRequeue(item) },
                    onDelete = { onDelete(item) }
                )
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }

    if (showAddDialog) {
        SingleInputDialog(
            title = "রিপোস্ট ভিডিও লিংক যোগ করুন",
            label = "TikTok Video URL",
            placeholder = "https://www.tiktok.com/@user/video/...",
            accent = PearlPinkGlint,
            onDismiss = { showAddDialog = false },
            onConfirm = {
                onAddManualUrl(it)
                showAddDialog = false
            }
        )
    }

    if (showEditCountDialog) {
        EditCountDialog(
            title = "মোট রিপোস্ট আপডেট",
            currentHandle = account.username,
            currentCount = account.totalReposts,
            countLabel = "মোট রিপোস্ট সংখ্যা",
            accent = PearlPinkGlint,
            onDismiss = { showEditCountDialog = false },
            onSave = { h, c ->
                onEditManualCount(h, c)
                showEditCountDialog = false
            }
        )
    }
    if (showEmptyHelpDialog) {
        EmptyQueueHelpDialog(
            title = "রিপোস্ট তালিকা যোগ করুন",
            accent = PearlPinkGlint,
            onDismiss = { showEmptyHelpDialog = false },
            onPaste = {
                showEmptyHelpDialog = false
                val pasted = clipboard.getText()?.text.orEmpty()
                if (pasted.isNotBlank()) onImportRaw(pasted) else showAddDialog = true
            },
            onImportFile = {
                showEmptyHelpDialog = false
                importer.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onAddManual = {
                showEmptyHelpDialog = false
                showAddDialog = true
            },
            onOpenTikTok = {
                showEmptyHelpDialog = false
                onOpenExternalTikTok()
            }
        )
    }
}

@Composable
fun FollowClearTabScreen(
    account: ConnectedTikTokAccount,
    config: LocalAdminConfig,
    counters: DailyCounters,
    following: List<FollowingItem>,
    queueState: QueueRunnerState,
    autoClearState: AutoClearUiState,
    isConnecting: Boolean,
    onConnectUsername: (String) -> Unit,
    onRequestEnableAssistant: () -> Unit,
    onStartAutoClear: () -> Unit,
    onOpenExternalTikTok: () -> Unit,
    onSyncProfile: () -> Unit,
    onClearClick: () -> Unit,
    onPauseResume: () -> Unit,
    onCancelQueue: () -> Unit,
    onMarkUnfollowed: () -> Unit,
    onSkip: () -> Unit,
    onOpenProfile: (FollowingItem) -> Unit,
    onToggleWhitelist: (FollowingItem) -> Unit,
    onRequeue: (FollowingItem) -> Unit,
    onDelete: (FollowingItem) -> Unit,
    onImportRaw: (String) -> Unit,
    onAddManualHandle: (String) -> Unit,
    onEditManualCount: (String, Int) -> Unit
) {
    if (!account.connected) {
        ConnectAccountPromptCard(
            title = "ফলো ক্লিয়ার",
            subtitle = "আপনার TikTok @username লিখুন — সাথে সাথেই আপনার প্রোফাইল ছবি ও মোট ফলো সংখ্যা কানেক্ট হয়ে যাবে।",
            icon = Icons.Rounded.PersonRemove,
            accent = GlowingSkyCyan,
            isConnecting = isConnecting,
            inputTag = "follow_username_input",
            buttonTag = "follow_connect_button",
            onConnectUsername = onConnectUsername,
            onOpenExternalTikTok = onOpenExternalTikTok
        )
        return
    }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showEditCountDialog by remember { mutableStateOf(false) }
    var showEmptyHelpDialog by remember { mutableStateOf(false) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val txt = try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            } catch (_: Exception) { null }
            if (!txt.isNullOrBlank()) onImportRaw(txt)
        }
    }

    val totalCount = maxOf(account.totalFollowing, following.size)
    val queuedCount = following.count { !it.whitelisted && it.parsedStatus == FollowingStatus.QUEUED }
    val usedToday = counters.effectiveFollowToday
    val limitToday = config.activeFollowDailyLimit

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ConnectedMiniBar(
                account = account,
                title = "ফলো ক্লিয়ার",
                accent = GlowingSkyCyan,
                onSyncClick = onSyncProfile,
                onEditClick = { showEditCountDialog = true }
            )
        }

        // Real Auto-Clear Assistant Card (runs directly on the official TikTok app!)
        item {
            AutoClearAssistantCard(
                mode = AutoClearMode.FOLLOW,
                autoClearState = autoClearState,
                delayMs = config.autoActionDelayMs,
                accent = GlowingSkyCyan,
                onEnableClick = onRequestEnableAssistant,
                onStartClick = onStartAutoClear
            )
        }

        // Big Total Following & Clear Button Card
        item {
            TotalCounterHeroCard(
                label = "মোট ফলোয়িং",
                totalCount = totalCount,
                queuedCount = queuedCount,
                usedToday = usedToday,
                dailyLimit = limitToday,
                badgeText = "${config.activeMode.labelBn}: $usedToday / $limitToday",
                accent = GlowingSkyCyan,
                secondaryAccent = ElectricSapphire,
                icon = Icons.Rounded.PersonRemove,
                clearButtonTag = "follow_clear_button",
                onClearClick = {
                    if (queuedCount > 0) onClearClick() else showEmptyHelpDialog = true
                },
                clearLabel = if (queuedCount > 0) "ক্লিয়ার ($queuedCount)" else "ম্যানুয়াল কিউ / ফাইল ইমপোর্ট"
            )
        }

        // Live Queue Runner
        if (queueState.running || queueState.limitReached || queueState.processedInSession > 0) {
            item {
                ActiveQueueCard(
                    title = if (queueState.limitReached) "আজকের ফলো লিমিট পূর্ণ" else "ফলো ক্লিয়ার চলছে",
                    statusText = queueState.statusMessageBn,
                    running = queueState.running,
                    paused = queueState.paused,
                    countdown = queueState.countdownSeconds,
                    processed = queueState.processedInSession,
                    total = queueState.totalInSession,
                    accent = GlowingSkyCyan,
                    doneLabel = "Unfollowed",
                    onOpen = { queueState.currentTarget?.let(onOpenProfile) },
                    onDone = onMarkUnfollowed,
                    onSkip = onSkip,
                    onPauseResume = onPauseResume,
                    onCancel = onCancelQueue
                )
            }
        }

        // Utility Row: Paste + Import + Add + Open TikTok
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isNotBlank()) onImportRaw(pasted) else showAddDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GlowingSkyCyan.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GlowingSkyCyan),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("পেস্ট", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { importer.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = "Import file", modifier = Modifier.size(18.dp))
                }
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add manually", modifier = Modifier.size(18.dp))
                }
                OutlinedButton(
                    onClick = onOpenExternalTikTok,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricSapphire),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open TikTok", modifier = Modifier.size(18.dp))
                }
            }
        }

        if (following.isEmpty()) {
            item {
                MidnightUnicornCard {
                    Text(
                        text = "TikTok-এর ডাউনলোড করা Following JSON/TXT ফাইল ইমপোর্ট করুন, অথবা @username কপি করে 'পেস্ট' চাপুন। এরপর 'ক্লিয়ার' চাপলেই সরাসরি আসল TikTok অ্যাপে প্রোফাইল খুলে আনফলো করতে পারবেন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistBlue,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            items(following, key = { it.id }) { item ->
                CompactQueueRow(
                    title = item.username,
                    subtitle = if (item.whitelisted) "সুরক্ষিত (Whitelist)" else item.parsedStatus.labelBn,
                    whitelisted = item.whitelisted,
                    isQueued = item.parsedStatus == FollowingStatus.QUEUED,
                    accent = if (item.whitelisted) RamadanGold else if (item.parsedStatus == FollowingStatus.UNFOLLOWED) SafeEmerald else GlowingSkyCyan,
                    icon = Icons.Rounded.PersonRemove,
                    onToggleWhitelist = { onToggleWhitelist(item) },
                    onOpen = { onOpenProfile(item) },
                    onRequeue = { onRequeue(item) },
                    onDelete = { onDelete(item) }
                )
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }

    if (showAddDialog) {
        SingleInputDialog(
            title = "ফলোয়িং @username যোগ করুন",
            label = "TikTok Username",
            placeholder = "@username",
            accent = GlowingSkyCyan,
            onDismiss = { showAddDialog = false },
            onConfirm = {
                onAddManualHandle(it)
                showAddDialog = false
            }
        )
    }

    if (showEditCountDialog) {
        EditCountDialog(
            title = "মোট ফলোয়িং আপডেট",
            currentHandle = account.username,
            currentCount = account.totalFollowing,
            countLabel = "মোট ফলোয়িং সংখ্যা",
            accent = GlowingSkyCyan,
            onDismiss = { showEditCountDialog = false },
            onSave = { h, c ->
                onEditManualCount(h, c)
                showEditCountDialog = false
            }
        )
    }
    if (showEmptyHelpDialog) {
        EmptyQueueHelpDialog(
            title = "ফলোয়িং তালিকা যোগ করুন",
            accent = GlowingSkyCyan,
            onDismiss = { showEmptyHelpDialog = false },
            onPaste = {
                showEmptyHelpDialog = false
                val pasted = clipboard.getText()?.text.orEmpty()
                if (pasted.isNotBlank()) onImportRaw(pasted) else showAddDialog = true
            },
            onImportFile = {
                showEmptyHelpDialog = false
                importer.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onAddManual = {
                showEmptyHelpDialog = false
                showAddDialog = true
            },
            onOpenTikTok = {
                showEmptyHelpDialog = false
                onOpenExternalTikTok()
            }
        )
    }
}

@Composable
private fun ConnectAccountPromptCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    isConnecting: Boolean,
    inputTag: String,
    buttonTag: String,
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
                                listOf(accent.copy(alpha = 0.28f), ObsidianBlack)
                            )
                        )
                        .border(1.5.dp, accent.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = FrostWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "অ্যাকাউন্ট কানেক্ট করুন",
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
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
                        Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = accent)
                    },
                    singleLine = true,
                    enabled = !isConnecting,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite,
                        focusedLabelColor = accent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(inputTag)
                )
                IridescentActionButton(
                    text = if (isConnecting) "কানেক্ট হচ্ছে..." else "কানেক্ট করুন",
                    icon = if (isConnecting) null else Icons.Rounded.Link,
                    enabled = !isConnecting && handleInput.trim().removePrefix("@").isNotBlank(),
                    onClick = { onConnectUsername(handleInput) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = buttonTag
                )
                if (isConnecting) {
                    CircularProgressIndicator(
                        color = accent,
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

@Composable
fun ConnectTikTokDialog(
    isConnecting: Boolean,
    accent: Color = GlowingSkyCyan,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isConnecting) onDismiss() },
        containerColor = DeepAbyssNavy,
        title = { Text("TikTok অ্যাকাউন্ট কানেক্ট করুন", color = FrostWhite, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "আপনার TikTok @username লিখুন — সাথে সাথেই প্রোফাইল ছবি, নাম ও মোট ফলো সংখ্যা সিংক হবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("TikTok @username") },
                    placeholder = { Text("@yourname") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("settings_connect_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isConnecting && value.trim().removePrefix("@").isNotBlank(),
                onClick = { onConfirm(value) }
            ) {
                Text(if (isConnecting) "হচ্ছে..." else "কানেক্ট করুন", color = accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল", color = MistBlue) }
        }
    )
}

@Composable
private fun EmptyQueueHelpDialog(
    title: String,
    accent: Color,
    onDismiss: () -> Unit,
    onPaste: () -> Unit,
    onImportFile: () -> Unit,
    onAddManual: () -> Unit,
    onOpenTikTok: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepAbyssNavy,
        title = { Text(title, color = FrostWhite, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "আগে ক্লিয়ার করার তালিকা যোগ করুন, তারপর এক এক করে আসল TikTok অ্যাপে খুলে ক্লিয়ার করতে পারবেন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue
                )
                OutlinedButton(
                    onClick = onPaste,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ক্লিপবোর্ড থেকে পেস্ট করুন")
                }
                OutlinedButton(
                    onClick = onImportFile,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("JSON / TXT ফাইল ইমপোর্ট")
                }
                OutlinedButton(
                    onClick = onAddManual,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ম্যানুয়ালি যোগ করুন")
                }
                OutlinedButton(
                    onClick = onOpenTikTok,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GlowingSkyCyan),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("TikTok অ্যাপ খুলুন")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("বন্ধ", color = MistBlue) }
        }
    )
}

@Composable
private fun ConnectedMiniBar(
    account: ConnectedTikTokAccount,
    title: String,
    accent: Color,
    onSyncClick: () -> Unit,
    onEditClick: () -> Unit
) {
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
                    .border(1.5.dp, accent.copy(alpha = 0.7f), CircleShape)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = FrostWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = account.username.ifBlank { "@tiktok_user" },
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row {
            IconButton(onClick = onEditClick) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit count", tint = MistBlue)
            }
            IconButton(onClick = onSyncClick) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Sync from TikTok", tint = accent)
            }
        }
    }
}

@Composable
private fun TotalCounterHeroCard(
    label: String,
    totalCount: Int,
    queuedCount: Int,
    usedToday: Int,
    dailyLimit: Int,
    badgeText: String,
    accent: Color,
    secondaryAccent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    clearButtonTag: String,
    clearLabel: String,
    onClearClick: () -> Unit
) {
    val progress = if (dailyLimit > 0) (usedToday.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f) else 0f
    MidnightUnicornCard(highlighted = true) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Text(badgeText, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "$totalCount",
                style = MaterialTheme.typography.displayLarge,
                color = FrostWhite,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "$label (কিউতে প্রস্তুত: $queuedCount)",
                style = MaterialTheme.typography.bodyMedium,
                color = MistBlue
            )
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = accent,
                trackColor = NavyOutline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
            )
            Spacer(Modifier.height(18.dp))
            if (queuedCount > 0) {
                IridescentActionButton(
                    text = clearLabel,
                    icon = icon,
                    onClick = onClearClick,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = clearButtonTag
                )
            } else {
                OutlinedButton(
                    onClick = onClearClick,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MistBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag(clearButtonTag)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(clearLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun ActiveQueueCard(
    title: String,
    statusText: String,
    running: Boolean,
    paused: Boolean,
    countdown: Int,
    processed: Int,
    total: Int,
    accent: Color,
    doneLabel: String,
    onOpen: () -> Unit,
    onDone: () -> Unit,
    onSkip: () -> Unit,
    onPauseResume: () -> Unit,
    onCancel: () -> Unit
) {
    MidnightUnicornCard(highlighted = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
                Text(statusText, style = MaterialTheme.typography.bodySmall, color = FrostWhite)
            }
            if (running) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = if (countdown > 0) "${countdown}s" else "READY",
                        style = MaterialTheme.typography.labelSmall,
                        color = FrostWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
        if (total > 0) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (processed.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                color = accent,
                trackColor = NavyOutline,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
            )
            Text(
                text = "সম্পন্ন: $processed / $total",
                style = MaterialTheme.typography.labelSmall,
                color = MistBlue,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (running) {
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpen,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("খুলুন", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onDone,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SafeEmerald.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SafeEmerald),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(doneLabel, maxLines = 1)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onPauseResume) {
                    Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null, tint = CosmicPeriwinkle)
                    Spacer(Modifier.width(4.dp))
                    Text(if (paused) "রিজিউম" else "পজ", color = CosmicPeriwinkle)
                }
                TextButton(onClick = onSkip) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = MistBlue)
                    Spacer(Modifier.width(4.dp))
                    Text("স্কিপ", color = MistBlue)
                }
                TextButton(onClick = onCancel) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = WarningCoral)
                    Spacer(Modifier.width(4.dp))
                    Text("বন্ধ", color = WarningCoral)
                }
            }
        }
    }
}

@Composable
private fun CompactQueueRow(
    title: String,
    subtitle: String,
    whitelisted: Boolean,
    isQueued: Boolean,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onToggleWhitelist: () -> Unit,
    onOpen: () -> Unit,
    onRequeue: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = RoyalSlateBlue.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = FrostWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = accent)
            }
            IconButton(onClick = onToggleWhitelist) {
                Icon(
                    if (whitelisted) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "Keep safe",
                    tint = if (whitelisted) RamadanGold else MistBlue
                )
            }
            if (isQueued) {
                IconButton(onClick = onOpen) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open in TikTok", tint = GlowingSkyCyan)
                }
            } else {
                IconButton(onClick = onRequeue) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Re-queue", tint = CosmicPeriwinkle)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MistBlue.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun SingleInputDialog(
    title: String,
    label: String,
    placeholder: String,
    accent: Color,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepAbyssNavy,
        title = { Text(title, color = FrostWhite) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                placeholder = { Text(placeholder) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = NavyOutline,
                    focusedTextColor = FrostWhite,
                    unfocusedTextColor = FrostWhite
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { if (value.isNotBlank()) onConfirm(value) }) {
                Text("যোগ করুন", color = accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল", color = MistBlue) }
        }
    )
}

@Composable
private fun EditCountDialog(
    title: String,
    currentHandle: String,
    currentCount: Int,
    countLabel: String,
    accent: Color,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit
) {
    var handle by remember { mutableStateOf(currentHandle) }
    var countText by remember { mutableStateOf(currentCount.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepAbyssNavy,
        title = { Text(title, color = FrostWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("TikTok Username") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = countText,
                    onValueChange = { s -> countText = s.filter { it.isDigit() } },
                    label = { Text(countLabel) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(handle, countText.toIntOrNull() ?: 0) }) {
                Text("সেভ", color = accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল", color = MistBlue) }
        }
    )
}

@Composable
private fun AutoClearAssistantCard(
    mode: AutoClearMode,
    autoClearState: AutoClearUiState,
    delayMs: Int,
    accent: Color,
    onEnableClick: () -> Unit,
    onStartClick: () -> Unit
) {
    val enabled = autoClearState.serviceEnabled
    val speedText = if (delayMs < 1000) {
        val perSec = kotlin.math.round(1000f / delayMs.coerceAtLeast(10)).toInt().coerceIn(1, 100)
        "~$perSec/সেকেন্ড"
    } else {
        val estPerMin = (60000f / delayMs).toInt().coerceAtLeast(1)
        "~$estPerMin/মিনিট"
    }
    val guideText = if (mode == AutoClearMode.FOLLOW) {
        "আসল TikTok অ্যাপে Following লিস্ট খুলে ফ্লোটিং Start বাটন চাপুন — এক এক করে অটোমেটিক আনফলো হবে।"
    } else {
        "আসল TikTok অ্যাপে Profile → Reposts → প্রথম ভিডিও খুলে ফ্লোটিং Start বাটন চাপুন — অটোমেটিক রিপোস্ট রিমুভ হবে।"
    }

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
                        imageVector = if (enabled) Icons.Rounded.Bolt else Icons.Rounded.SettingsAccessibility,
                        contentDescription = null,
                        tint = if (enabled) SafeEmerald else RamadanGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = if (mode == AutoClearMode.FOLLOW) "অটো ফলো ক্লিয়ার" else "অটো রিপোস্ট ক্লিয়ার",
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
                        text = if (enabled) "চালু • $speedText" else "অনুমতি দরকার",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (enabled) SafeEmerald else RamadanGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = guideText,
                style = MaterialTheme.typography.bodySmall,
                color = MistBlue
            )

            if (autoClearState.sessionRemoved > 0 && autoClearState.activeMode == mode) {
                Text(
                    text = "সর্বশেষ সেশন: ${autoClearState.sessionRemoved} টি সম্পন্ন • ${autoClearState.statusTextBn}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }

            IridescentActionButton(
                text = if (enabled) {
                    if (mode == AutoClearMode.FOLLOW) "TikTok খুলে অটো আনফলো চালু করুন" else "TikTok খুলে অটো রিপোস্ট ক্লিয়ার করুন"
                } else {
                    "অটো-ক্লিয়ার অ্যাসিস্ট্যান্ট চালু করুন"
                },
                icon = if (enabled) Icons.Rounded.Bolt else Icons.Rounded.SettingsAccessibility,
                onClick = if (enabled) onStartClick else onEnableClick,
                modifier = Modifier.fillMaxWidth(),
                testTag = if (mode == AutoClearMode.FOLLOW) "auto_follow_start_btn" else "auto_repost_start_btn"
            )
        }
    }
}

@Composable
fun AccessibilityDisclosureDialog(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAppInfo: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepAbyssNavy,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.SettingsAccessibility, contentDescription = null, tint = SafeEmerald)
                Text("Tamim TT Auto Clear চালু করুন", color = FrostWhite, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "শুধুমাত্র আপনার নির্দেশে (ফ্লোটিং Start বাটন চাপলে) আসল TikTok অ্যাপে Following / Requested এবং Share → Remove repost বাটনে ট্যাপ করতে Accessibility Service ব্যবহার করা হয়। কোনো পাসওয়ার্ড বা মেসেজ সংগ্রহ করে না।",
                    style = MaterialTheme.typography.bodySmall,
                    color = FrostWhite
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianBlack,
                    border = BorderStroke(1.dp, SafeEmerald.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "চালু করার সঠিক নিয়ম:",
                            style = MaterialTheme.typography.labelMedium,
                            color = SafeEmerald,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "১. নিচের 'সেটিংস খুলুন' চাপুন",
                            style = MaterialTheme.typography.labelSmall,
                            color = FrostWhite
                        )
                        Text(
                            text = "২. একদম নিচে More → Downloaded apps (বা Installed apps) এ ঢুকুন",
                            style = MaterialTheme.typography.labelSmall,
                            color = FrostWhite
                        )
                        Text(
                            text = "৩. 'Tamim TT Auto Clear' এ ঢুকে ON করুন",
                            style = MaterialTheme.typography.labelSmall,
                            color = FrostWhite
                        )
                        Text(
                            text = "('Accessibility button' বা সবুজ '...' মেনুতে ঢুকবেন না!)",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningCoral,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianBlack,
                    border = BorderStroke(1.dp, RamadanGold.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Android 13+ ফোনে যদি 'Restricted setting' দেখায়: নিচের বাটনে চেপে উপরে ⋮ (৩ ডট) → 'Allow restricted settings' অন করুন।",
                            style = MaterialTheme.typography.labelSmall,
                            color = RamadanGold
                        )
                        OutlinedButton(
                            onClick = onOpenAppInfo,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, RamadanGold.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RamadanGold),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("disclosure_open_app_info_btn")
                        ) {
                            Text("App Info খুলুন (Restricted settings)")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("disclosure_open_settings_btn")
            ) {
                Text("সেটিংস খুলুন", color = SafeEmerald, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল", color = MistBlue)
            }
        }
    )
}

