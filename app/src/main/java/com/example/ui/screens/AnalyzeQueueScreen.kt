package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import com.example.data.FollowingCategory
import com.example.data.FollowingItem
import com.example.data.FollowingStatus
import com.example.data.QueueRunnerState
import com.example.data.UserProfile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.IridescentActionButton
import com.example.ui.components.MidnightUnicornCard
import com.example.ui.components.QuotaModeBadge
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CosmicPeriwinkle
import com.example.ui.theme.DeepAbyssNavy
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.GlowingSkyCyan
import com.example.ui.theme.MistBlue
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.RamadanGold
import com.example.ui.theme.RoyalSlateBlue
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.WarningCoral

private enum class FollowingFilter(val label: String) {
    ALL("সবগুলো"),
    QUEUED("কিউ"),
    WHITELIST("সুরক্ষিত"),
    UNFOLLOWED("আনফলোড")
}

@Composable
fun AnalyzeQueueScreen(
    config: AppConfig,
    profile: UserProfile?,
    following: List<FollowingItem>,
    queueState: QueueRunnerState,
    onStartQueue: () -> Unit,
    onPauseResume: () -> Unit,
    onCancelQueue: () -> Unit,
    onConfirmOutcome: (FollowingStatus) -> Unit,
    onOpenInTikTok: (FollowingItem) -> Unit,
    onToggleWhitelist: (FollowingItem) -> Unit,
    onRequeue: (FollowingItem) -> Unit,
    onDeleteItem: (FollowingItem) -> Unit,
    onImportRawText: (String) -> Unit,
    onAddManualHandle: (String, FollowingCategory) -> Unit,
    onGoToTikTokLogin: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(FollowingFilter.ALL) }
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

    val filtered = remember(following, searchQuery, activeFilter) {
        following.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.username.contains(searchQuery, ignoreCase = true) ||
                item.displayName.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (activeFilter) {
                FollowingFilter.ALL -> true
                FollowingFilter.QUEUED -> !item.whitelisted && item.parsedStatus == FollowingStatus.QUEUED
                FollowingFilter.WHITELIST -> item.whitelisted
                FollowingFilter.UNFOLLOWED -> item.parsedStatus == FollowingStatus.UNFOLLOWED
            }
            matchesQuery && matchesFilter
        }
    }

    val queuedCount = following.count { !it.whitelisted && it.parsedStatus == FollowingStatus.QUEUED }
    val whitelistCount = following.count { it.whitelisted }
    val unfollowedCount = following.count { it.parsedStatus == FollowingStatus.UNFOLLOWED }
    val remainingToday = profile?.remainingToday(config) ?: config.activeBaseDailyLimit

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Analyze & Queue",
                        style = MaterialTheme.typography.headlineMedium,
                        color = FrostWhite
                    )
                    Text(
                        text = "কিউ: $queuedCount • সুরক্ষিত: $whitelistCount • আনফলোড: $unfollowedCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistBlue
                    )
                }
                QuotaModeBadge(mode = config.activeMode, queueEnabled = config.queueEnabled)
            }
        }

        // Action Bar: Import JSON/TXT & Manual Add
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
                    border = BorderStroke(1.dp, ElectricSapphire.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GlowingSkyCyan),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_following_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("JSON/TXT ইমপোর্ট", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CosmicPeriwinkle.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_handle_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("যোগ করুন")
                }
            }
        }

        // Guided Queue Runner Card
        item {
            AnimatedVisibility(visible = queueState.running || queueState.limitReached || queueState.processedInSession > 0) {
                QueueRunnerBanner(
                    state = queueState,
                    onPauseResume = onPauseResume,
                    onCancel = onCancelQueue,
                    onOpenTarget = { queueState.currentTarget?.let(onOpenInTikTok) },
                    onMarkUnfollowed = { onConfirmOutcome(FollowingStatus.UNFOLLOWED) },
                    onSkip = { onConfirmOutcome(FollowingStatus.SKIPPED) }
                )
            }
            if (!queueState.running) {
                Spacer(Modifier.height(4.dp))
                IridescentActionButton(
                    text = if (remainingToday <= 0) {
                        "আজকের লিমিট পূর্ণ (০ বাকি)"
                    } else {
                        "এক ক্লিকে আনফলো কিউ চালান ($queuedCount)"
                    },
                    icon = Icons.Rounded.Bolt,
                    enabled = queuedCount > 0 && remainingToday > 0 && config.queueEnabled && profile?.suspended != true,
                    onClick = onStartQueue,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "start_queue_button"
                )
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("@username খুঁজুন...", color = MistBlue.copy(alpha = 0.7f)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = GlowingSkyCyan) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = MistBlue)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GlowingSkyCyan,
                    unfocusedBorderColor = NavyOutline,
                    focusedContainerColor = DeepAbyssNavy,
                    unfocusedContainerColor = DeepAbyssNavy,
                    focusedTextColor = FrostWhite,
                    unfocusedTextColor = FrostWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("following_search_input")
            )
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FollowingFilter.entries.forEach { filter ->
                    val selected = activeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricSapphire.copy(alpha = 0.30f),
                            selectedLabelColor = GlowingSkyCyan,
                            containerColor = DeepAbyssNavy,
                            labelColor = MistBlue
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = NavyOutline,
                            selectedBorderColor = GlowingSkyCyan.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    title = if (following.isEmpty()) "কোনো Following ডেটা নেই" else "কোনো ফলাফল পাওয়া যায়নি",
                    subtitle = if (following.isEmpty()) {
                        "TikTok লগইন ট্যাব থেকে স্ক্যান করুন অথবা আপনার TikTok Following JSON/TXT ফাইল ইমপোর্ট করুন।"
                    } else {
                        "সার্চ বা ফিল্টার পরিবর্তন করে আবার চেষ্টা করুন।"
                    },
                    actionLabel = if (following.isEmpty()) "TikTok কানেক্ট করুন" else null,
                    onAction = if (following.isEmpty()) onGoToTikTokLogin else null
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                FollowingItemCard(
                    item = item,
                    onToggleWhitelist = { onToggleWhitelist(item) },
                    onOpenTikTok = { onOpenInTikTok(item) },
                    onRequeue = { onRequeue(item) },
                    onDelete = { onDeleteItem(item) }
                )
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    if (showAddDialog) {
        AddManualHandleDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { handle, cat ->
                onAddManualHandle(handle, cat)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun QueueRunnerBanner(
    state: QueueRunnerState,
    onPauseResume: () -> Unit,
    onCancel: () -> Unit,
    onOpenTarget: () -> Unit,
    onMarkUnfollowed: () -> Unit,
    onSkip: () -> Unit
) {
    val progress = if (state.totalInSession > 0) {
        state.processedInSession.toFloat() / state.totalInSession.toFloat()
    } else 0f

    MidnightUnicornCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (state.limitReached) "সেফটি লিমিট পূর্ণ" else "Smart Unfollow Queue",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (state.limitReached) RamadanGold else GlowingSkyCyan
                )
                Text(
                    text = state.statusMessageBn.ifBlank { state.statusMessageEn },
                    style = MaterialTheme.typography.bodySmall,
                    color = FrostWhite
                )
            }
            if (state.running) {
                Surface(
                    shape = CircleShape,
                    color = ElectricSapphire.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, GlowingSkyCyan.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = if (state.countdownSeconds > 0) "${state.countdownSeconds}s" else "READY",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlowingSkyCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (state.totalInSession > 0) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = GlowingSkyCyan,
                trackColor = NavyOutline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "সম্পন্ন: ${state.processedInSession} / ${state.totalInSession}",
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
                    onClick = onOpenTarget,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GlowingSkyCyan.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GlowingSkyCyan),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("queue_open_tiktok_button")
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("TikTok খুলুন", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onMarkUnfollowed,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SafeEmerald.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SafeEmerald),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("queue_confirm_unfollowed")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Done", maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onPauseResume,
                    modifier = Modifier.testTag("queue_pause_resume_button")
                ) {
                    Icon(
                        if (state.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = CosmicPeriwinkle
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (state.paused) "রিজিউম" else "পজ", color = CosmicPeriwinkle)
                }
                TextButton(onClick = onSkip, modifier = Modifier.testTag("queue_skip_button")) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = MistBlue)
                    Spacer(Modifier.width(4.dp))
                    Text("স্কিপ", color = MistBlue)
                }
                TextButton(onClick = onCancel, modifier = Modifier.testTag("queue_cancel_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = WarningCoral)
                    Spacer(Modifier.width(4.dp))
                    Text("বন্ধ করুন", color = WarningCoral)
                }
            }
        }
    }
}

@Composable
private fun FollowingItemCard(
    item: FollowingItem,
    onToggleWhitelist: () -> Unit,
    onOpenTikTok: () -> Unit,
    onRequeue: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when {
        item.whitelisted -> AuroraViolet
        item.parsedStatus == FollowingStatus.UNFOLLOWED -> SafeEmerald
        item.parsedStatus == FollowingStatus.SKIPPED -> RamadanGold
        else -> GlowingSkyCyan
    }
    val statusText = if (item.whitelisted) "সুরক্ষিত" else item.parsedStatus.labelBn

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = RoyalSlateBlue.copy(alpha = 0.68f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("following_item_card")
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
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.username.removePrefix("@").take(1).uppercase().ifEmpty { "T" },
                    style = MaterialTheme.typography.titleMedium,
                    color = statusColor,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.username,
                    style = MaterialTheme.typography.titleSmall,
                    color = FrostWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.parsedCategory.labelBn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MistBlue
                    )
                    Text(
                        text = "• $statusText",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }
            }
            IconButton(
                onClick = onToggleWhitelist,
                modifier = Modifier.testTag("whitelist_toggle_button")
            ) {
                Icon(
                    imageVector = if (item.whitelisted) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "Whitelist toggle",
                    tint = if (item.whitelisted) RamadanGold else MistBlue
                )
            }
            if (item.parsedStatus == FollowingStatus.QUEUED) {
                IconButton(
                    onClick = onOpenTikTok,
                    modifier = Modifier.testTag("open_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInBrowser,
                        contentDescription = "Open in TikTok",
                        tint = GlowingSkyCyan
                    )
                }
            } else {
                IconButton(onClick = onRequeue) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Re-queue",
                        tint = CosmicPeriwinkle
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove item",
                    tint = MistBlue.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun AddManualHandleDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, FollowingCategory) -> Unit
) {
    var handle by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(FollowingCategory.NON_MUTUAL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepAbyssNavy,
        title = { Text("TikTok হ্যান্ডেল যোগ করুন", color = FrostWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("@username") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GlowingSkyCyan,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite,
                        focusedLabelColor = GlowingSkyCyan,
                        unfocusedLabelColor = MistBlue
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_handle_input")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        FollowingCategory.NON_MUTUAL,
                        FollowingCategory.CREATOR,
                        FollowingCategory.INACTIVE
                    ).forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.labelBn) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (handle.isNotBlank()) onConfirm(handle, selectedCategory) },
                modifier = Modifier.testTag("confirm_add_handle")
            ) {
                Text("যোগ করুন", color = GlowingSkyCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল", color = MistBlue) }
        }
    )
}
