package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RepeatOn
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppConfig
import com.example.data.RepostItem
import com.example.data.RepostQueueState
import com.example.data.RepostStatus
import com.example.data.UserProfile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.IridescentActionButton
import com.example.ui.components.MidnightUnicornCard
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CosmicPeriwinkle
import com.example.ui.theme.DeepAbyssNavy
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.GlowingSkyCyan
import com.example.ui.theme.MistBlue
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.PearlPinkGlint
import com.example.ui.theme.RamadanGold
import com.example.ui.theme.RoyalSlateBlue
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.WarningCoral

private enum class RepostFilter(val label: String) {
    ALL("সবগুলো"),
    QUEUED("ক্লিয়ার কিউ"),
    PROTECTED("সুরক্ষিত"),
    REMOVED("রিমুভড")
}

@Composable
fun RepostRemoverScreen(
    config: AppConfig,
    profile: UserProfile?,
    reposts: List<RepostItem>,
    queueState: RepostQueueState,
    onBack: () -> Unit,
    onStartQueue: () -> Unit,
    onPauseResume: () -> Unit,
    onCancelQueue: () -> Unit,
    onConfirmOutcome: (RepostStatus) -> Unit,
    onOpenInTikTok: (RepostItem) -> Unit,
    onToggleWhitelist: (RepostItem) -> Unit,
    onRequeue: (RepostItem) -> Unit,
    onDelete: (RepostItem) -> Unit,
    onImportRawText: (String) -> Unit,
    onAddManualUrl: (String, String) -> Unit,
    onGoToTikTokScan: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var activeFilter by remember { mutableStateOf(RepostFilter.ALL) }
    var showAddDialog by remember { mutableStateOf(false) }

    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            } catch (_: Exception) {
                null
            }
            if (!content.isNullOrBlank()) {
                onImportRawText(content)
            }
        }
    }

    val filtered = remember(reposts, activeFilter) {
        reposts.filter { item ->
            when (activeFilter) {
                RepostFilter.ALL -> true
                RepostFilter.QUEUED -> !item.whitelisted && item.parsedStatus == RepostStatus.QUEUED
                RepostFilter.PROTECTED -> item.whitelisted
                RepostFilter.REMOVED -> item.parsedStatus == RepostStatus.REMOVED
            }
        }
    }

    val queuedCount = reposts.count { !it.whitelisted && it.parsedStatus == RepostStatus.QUEUED }
    val removedToday = profile?.effectiveTodayRepostCount ?: 0
    val dailyLimit = config.safeRepostDailyLimit
    val remainingToday = (dailyLimit - removedToday).coerceAtLeast(0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with Back Arrow
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("repost_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Home",
                        tint = FrostWhite
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reposts Remover",
                        style = MaterialTheme.typography.headlineSmall,
                        color = FrostWhite
                    )
                    Text(
                        text = "আজ রিমুভ: $removedToday / $dailyLimit • বাকি: $remainingToday",
                        style = MaterialTheme.typography.bodySmall,
                        color = AuroraViolet
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = AuroraViolet.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, PearlPinkGlint.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.RepeatOn,
                            contentDescription = null,
                            tint = PearlPinkGlint,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$queuedCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = FrostWhite,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Import & Manual Add Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        documentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, AuroraViolet.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AuroraViolet),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_reposts_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("JSON/TXT ইমপোর্ট", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_repost_url_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("লিংক যোগ")
                }
            }
        }

        // Queue Runner Card or Start Button
        item {
            AnimatedVisibility(visible = queueState.running || queueState.limitReached || queueState.processedInSession > 0) {
                RepostQueueBanner(
                    state = queueState,
                    onPauseResume = onPauseResume,
                    onCancel = onCancelQueue,
                    onOpenVideo = { queueState.currentTarget?.let(onOpenInTikTok) },
                    onMarkRemoved = { onConfirmOutcome(RepostStatus.REMOVED) },
                    onSkip = { onConfirmOutcome(RepostStatus.SKIPPED) }
                )
            }
            if (!queueState.running) {
                Spacer(Modifier.height(4.dp))
                IridescentActionButton(
                    text = if (remainingToday <= 0) {
                        "আজকের রিপোস্ট লিমিট পূর্ণ (০ বাকি)"
                    } else {
                        "সব রিপোস্ট ক্লিয়ার শুরু করুন ($queuedCount)"
                    },
                    icon = Icons.Rounded.RepeatOn,
                    enabled = queuedCount > 0 && remainingToday > 0 && config.queueEnabled && profile?.suspended != true,
                    onClick = onStartQueue,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "start_repost_queue_button"
                )
            }
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RepostFilter.entries.forEach { filter ->
                    val selected = activeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AuroraViolet.copy(alpha = 0.28f),
                            selectedLabelColor = FrostWhite,
                            containerColor = DeepAbyssNavy,
                            labelColor = MistBlue
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = NavyOutline,
                            selectedBorderColor = PearlPinkGlint.copy(alpha = 0.7f)
                        )
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    title = if (reposts.isEmpty()) "কোনো Repost ডেটা নেই" else "এই ফিল্টারে কোনো ভিডিও নেই",
                    subtitle = if (reposts.isEmpty()) {
                        "TikTok WebView-তে আপনার Profile → Reposts ট্যাব খুলে 'Scan Reposts' চাপুন অথবা JSON/TXT লিংক ইমপোর্ট করুন।"
                    } else {
                        "অন্য ফিল্টার বাছাই করুন।"
                    },
                    icon = Icons.Rounded.RepeatOn,
                    actionLabel = if (reposts.isEmpty()) "TikTok Reposts স্ক্যান করুন" else null,
                    onAction = if (reposts.isEmpty()) onGoToTikTokScan else null
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                RepostItemCard(
                    item = item,
                    onToggleWhitelist = { onToggleWhitelist(item) },
                    onOpenVideo = { onOpenInTikTok(item) },
                    onRequeue = { onRequeue(item) },
                    onDelete = { onDelete(item) }
                )
            }
        }
        item { Spacer(Modifier.height(14.dp)) }
    }

    if (showAddDialog) {
        AddRepostUrlDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { url, caption ->
                onAddManualUrl(url, caption)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun RepostQueueBanner(
    state: RepostQueueState,
    onPauseResume: () -> Unit,
    onCancel: () -> Unit,
    onOpenVideo: () -> Unit,
    onMarkRemoved: () -> Unit,
    onSkip: () -> Unit
) {
    val progress = if (state.totalInSession > 0) {
        state.processedInSession.toFloat() / state.totalInSession.toFloat()
    } else 0f

    MidnightUnicornCard(highlighted = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (state.limitReached) "রিপোস্ট দৈনিক লিমিট পূর্ণ" else "Repost Clear Queue",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (state.limitReached) RamadanGold else PearlPinkGlint
                )
                Text(
                    text = state.statusMessageBn,
                    style = MaterialTheme.typography.bodySmall,
                    color = FrostWhite
                )
            }
            if (state.running) {
                Surface(
                    shape = CircleShape,
                    color = AuroraViolet.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, PearlPinkGlint.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = if (state.countdownSeconds > 0) "${state.countdownSeconds}s" else "READY",
                        style = MaterialTheme.typography.labelSmall,
                        color = FrostWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
        if (state.totalInSession > 0) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = PearlPinkGlint,
                trackColor = NavyOutline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "ক্লিয়ার হয়েছে: ${state.processedInSession} / ${state.totalInSession}",
                style = MaterialTheme.typography.labelSmall,
                color = MistBlue
            )
        }
        if (state.running && state.currentTarget != null) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenVideo,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GlowingSkyCyan.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GlowingSkyCyan),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ভিডিও খুলুন", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onMarkRemoved,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SafeEmerald.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SafeEmerald),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Removed", maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onPauseResume) {
                    Icon(
                        if (state.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = CosmicPeriwinkle
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (state.paused) "রিজিউম" else "পজ", color = CosmicPeriwinkle)
                }
                TextButton(onClick = onSkip) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = MistBlue)
                    Spacer(Modifier.width(4.dp))
                    Text("স্কিপ", color = MistBlue)
                }
                TextButton(onClick = onCancel) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = WarningCoral)
                    Spacer(Modifier.width(4.dp))
                    Text("বন্ধ করুন", color = WarningCoral)
                }
            }
        }
    }
}

@Composable
private fun RepostItemCard(
    item: RepostItem,
    onToggleWhitelist: () -> Unit,
    onOpenVideo: () -> Unit,
    onRequeue: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = when {
        item.whitelisted -> RamadanGold
        item.parsedStatus == RepostStatus.REMOVED -> SafeEmerald
        item.parsedStatus == RepostStatus.SKIPPED -> MistBlue
        else -> AuroraViolet
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = RoyalSlateBlue.copy(alpha = 0.68f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.RepeatOn, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.shortLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = FrostWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.whitelisted) "সুরক্ষিত (Keep)" else item.parsedStatus.labelBn,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            IconButton(onClick = onToggleWhitelist) {
                Icon(
                    imageVector = if (item.whitelisted) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "Protect repost",
                    tint = if (item.whitelisted) RamadanGold else MistBlue
                )
            }
            if (item.parsedStatus == RepostStatus.QUEUED) {
                IconButton(onClick = onOpenVideo) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open video in TikTok", tint = GlowingSkyCyan)
                }
            } else {
                IconButton(onClick = onRequeue) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Re-queue repost", tint = CosmicPeriwinkle)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete repost", tint = MistBlue.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun AddRepostUrlDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var url by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepAbyssNavy,
        title = { Text("Repost ভিডিও লিংক যোগ করুন", color = FrostWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("TikTok Video URL") },
                    placeholder = { Text("https://www.tiktok.com/@user/video/...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PearlPinkGlint,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 120) caption = it },
                    label = { Text("ছোট নোট / ক্যাপশন (ঐচ্ছিক)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AuroraViolet,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (url.isNotBlank()) onConfirm(url, caption) }) {
                Text("যোগ করুন", color = PearlPinkGlint, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল", color = MistBlue) }
        }
    )
}
