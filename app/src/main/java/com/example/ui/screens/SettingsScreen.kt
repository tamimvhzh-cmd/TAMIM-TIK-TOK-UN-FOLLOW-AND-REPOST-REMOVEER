package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Brightness3
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ConnectedTikTokAccount
import com.example.data.DailyCounters
import com.example.data.LocalAdminConfig
import com.example.data.UnfollowLog
import com.example.ui.components.IridescentActionButton
import com.example.ui.components.MidnightUnicornCard
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CosmicPeriwinkle
import com.example.ui.theme.DeepAbyssNavy
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.GlowingSkyCyan
import com.example.ui.theme.InboxSkyBlue
import com.example.ui.theme.MistBlue
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PearlPinkGlint
import com.example.ui.theme.RamadanGold
import com.example.ui.theme.RoyalSlateBlue
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.WarningCoral
import com.example.ui.theme.WarningCoralContainer
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    account: ConnectedTikTokAccount,
    config: LocalAdminConfig,
    counters: DailyCounters,
    logs: List<UnfollowLog>,
    adminUnlocked: Boolean,
    isConnecting: Boolean,
    onConnectUsername: (String) -> Unit,
    onLogoutTikTok: () -> Unit,
    onTryUnlockAdmin: (String) -> Boolean,
    onLockAdmin: () -> Unit,
    onSaveConfig: (LocalAdminConfig) -> Unit,
    onResetCounters: () -> Unit,
    onChangeAdminPin: (String) -> Unit
) {
    var showPinDialog by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showConnectDialog by remember { mutableStateOf(false) }

    if (adminUnlocked) {
        LocalAdminPanelView(
            config = config,
            counters = counters,
            onBack = onLockAdmin,
            onSaveConfig = onSaveConfig,
            onResetCounters = onResetCounters,
            onChangeAdminPin = onChangeAdminPin
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header
            item {
                Text(
                    text = "সেটিং",
                    style = MaterialTheme.typography.headlineMedium,
                    color = FrostWhite,
                    fontWeight = FontWeight.Bold
                )
            }

            // TOP: Connected Account Profile Pic + Username
            item {
                MidnightUnicornCard(highlighted = account.connected) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AsyncImage(
                            model = if (account.connected && account.avatarUrl.isNotBlank()) {
                                account.avatarUrl
                            } else {
                                R.drawable.ic_tamim_logo
                            },
                            contentDescription = "Connected account profile picture",
                            placeholder = painterResource(R.drawable.ic_tamim_logo),
                            error = painterResource(R.drawable.ic_tamim_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(86.dp)
                                .clip(CircleShape)
                                .border(
                                    2.dp,
                                    if (account.connected) GlowingSkyCyan else NavyOutline,
                                    CircleShape
                                )
                        )
                        Text(
                            text = if (account.connected) {
                                account.username.ifBlank { "@tiktok_user" }
                            } else {
                                "কোনো অ্যাকাউন্ট কানেক্ট করা নেই"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = FrostWhite,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (account.connected && account.displayName.isNotBlank()) {
                            Text(
                                text = account.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MistBlue
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (account.connected) SafeEmerald.copy(alpha = 0.16f) else WarningCoralContainer,
                            border = BorderStroke(
                                1.dp,
                                if (account.connected) SafeEmerald.copy(alpha = 0.5f) else WarningCoral.copy(alpha = 0.5f)
                            )
                        ) {
                            Text(
                                text = if (account.connected) "TikTok কানেক্টেড" else "কানেক্ট নয়",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (account.connected) SafeEmerald else WarningCoral,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        if (!account.connected) {
                            Spacer(Modifier.height(4.dp))
                            IridescentActionButton(
                                text = "কানেক্ট করুন",
                                icon = Icons.Rounded.Link,
                                onClick = { showConnectDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "settings_connect_button"
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                MiniStat("মোট ফলো", "${account.totalFollowing}", GlowingSkyCyan)
                                MiniStat("মোট রিপোস্ট", "${account.totalReposts}", PearlPinkGlint)
                                MiniStat("মোট ভিডিও", "${account.totalPublicVideos}", RamadanGold)
                            }
                        }
                    }
                }
            }

            // Below Profile: Logout Button
            item {
                OutlinedButton(
                    onClick = { showLogoutConfirm = true },
                    enabled = account.connected,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (account.connected) WarningCoral.copy(alpha = 0.65f) else NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = WarningCoral,
                        disabledContentColor = MistBlue.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("লগ আউট", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            // Active Policy Summary
            item {
                MidnightUnicornCard {
                    Text(
                        text = "সক্রিয় লিমিট",
                        style = MaterialTheme.typography.titleSmall,
                        color = GlowingSkyCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    PolicyLine("ফলো (${config.activeMode.labelBn})", "${counters.effectiveFollowToday} / ${config.activeFollowDailyLimit}", GlowingSkyCyan)
                    PolicyLine("রিপোস্ট দৈনিক লিমিট", "${counters.effectiveRepostToday} / ${config.repostDailyLimit}", PearlPinkGlint)
                    PolicyLine("প্রাইভেট দৈনিক লিমিট", "${counters.effectivePrivateVideoToday} / ${config.privateVideoDailyLimit}", RamadanGold)
                    PolicyLine("ইনবক্স দৈনিক লিমিট", "${counters.effectiveInboxDeleteToday} / ${config.inboxDeleteDailyLimit}", InboxSkyBlue)
                    val speedDisplay = if (config.autoActionDelayMs < 1000) {
                        val perSec = (1000f / config.autoActionDelayMs.coerceAtLeast(10)).roundToInt().coerceIn(1, 100)
                        "~$perSec/সেকেন্ড (${config.autoActionDelayMs}ms)"
                    } else {
                        val perMin = (60000f / config.autoActionDelayMs).roundToInt().coerceAtLeast(1)
                        "~$perMin/মিনিট (${"%.1f".format(config.autoActionDelayMs / 1000f)}s)"
                    }
                    PolicyLine("অটো-ক্লিয়ার স্পিড", speedDisplay, AuroraViolet)
                }
            }

            // Small Recent History preview
            if (logs.isNotEmpty()) {
                item {
                    Text(
                        text = "সাম্প্রতিক ইতিহাস",
                        style = MaterialTheme.typography.titleSmall,
                        color = MistBlue
                    )
                }
                items(logs.take(5), key = { it.id }) { log ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RoyalSlateBlue.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, NavyOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = log.targetUsername,
                                style = MaterialTheme.typography.bodySmall,
                                color = FrostWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = log.parsedAction.labelBn,
                                style = MaterialTheme.typography.labelSmall,
                                color = GlowingSkyCyan
                            )
                        }
                    }
                }
            }
        }

        // VERY BOTTOM: Admin Button (Protected by Password!)
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { showPinDialog = true },
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.2.dp, AuroraViolet.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = DeepAbyssNavy.copy(alpha = 0.85f),
                contentColor = FrostWhite
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("settings_admin_button")
        ) {
            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = GlowingSkyCyan, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("অ্যাডমিন প্যানেল", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = AuroraViolet, modifier = Modifier.size(16.dp))
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = DeepAbyssNavy,
            title = { Text("লগ আউট করবেন?", color = FrostWhite) },
            text = { Text("আপনার TikTok সেশন ও লোকাল কিউ মুছে যাবে।", color = MistBlue) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        onLogoutTikTok()
                    }
                ) { Text("লগ আউট", color = WarningCoral, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("বাতিল", color = MistBlue) }
            }
        )
    }

    if (showPinDialog) {
        AdminPinDialog(
            onDismiss = { showPinDialog = false },
            onSubmit = { pin ->
                val ok = onTryUnlockAdmin(pin)
                if (ok) showPinDialog = false
                ok
            }
        )
    }

    if (showConnectDialog) {
        ConnectTikTokDialog(
            isConnecting = isConnecting,
            accent = GlowingSkyCyan,
            onDismiss = { showConnectDialog = false },
            onConfirm = { handle ->
                showConnectDialog = false
                onConnectUsername(handle)
            }
        )
    }
}

@Composable
private fun AdminPinDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Boolean
) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepAbyssNavy,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = GlowingSkyCyan)
                Text("অ্যাডমিন পাসওয়ার্ড", color = FrostWhite)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        pin = it.filter { ch -> ch.isDigit() }.take(12)
                        wrong = false
                    },
                    label = { Text("পাসওয়ার্ড দিন") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = wrong,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GlowingSkyCyan,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("admin_pin_input")
                )
                if (wrong) {
                    Text("ভুল পাসওয়ার্ড! আবার চেষ্টা করুন।", style = MaterialTheme.typography.labelSmall, color = WarningCoral)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val ok = onSubmit(pin)
                    if (!ok) wrong = true
                },
                modifier = Modifier.testTag("admin_pin_submit")
            ) {
                Text("প্রবেশ করুন", color = GlowingSkyCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল", color = MistBlue) }
        }
    )
}

@Composable
private fun LocalAdminPanelView(
    config: LocalAdminConfig,
    counters: DailyCounters,
    onBack: () -> Unit,
    onSaveConfig: (LocalAdminConfig) -> Unit,
    onResetCounters: () -> Unit,
    onChangeAdminPin: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var normalLimitText by remember(config.normalDailyLimit) { mutableStateOf(config.normalDailyLimit.toString()) }
    var ramadanLimitText by remember(config.ramadanDailyLimit) { mutableStateOf(config.ramadanDailyLimit.toString()) }
    var ramadanOn by remember(config.ramadanModeEnabled) { mutableStateOf(config.ramadanModeEnabled) }
    var repostLimitText by remember(config.repostDailyLimit) { mutableStateOf(config.repostDailyLimit.toString()) }
    var privateVideoLimitText by remember(config.privateVideoDailyLimit) { mutableStateOf(config.privateVideoDailyLimit.toString()) }
    var inboxDeleteLimitText by remember(config.inboxDeleteDailyLimit) { mutableStateOf(config.inboxDeleteDailyLimit.toString()) }
    var maxPerHourText by remember(config.maxPerHour) { mutableStateOf(config.maxPerHour.toString()) }
    var delaySecText by remember(config.actionDelaySeconds) { mutableStateOf(config.actionDelaySeconds.toString()) }
    var autoDelayMsText by remember(config.autoActionDelayMs) { mutableStateOf(config.autoActionDelayMs.toString()) }
    val initialCps = (1000f / config.autoActionDelayMs.coerceAtLeast(10)).roundToInt().coerceIn(1, 100)
    var clicksPerSecText by remember(config.autoActionDelayMs) { mutableStateOf(initialCps.toString()) }
    var queueEnabled by remember(config.queueEnabled) { mutableStateOf(config.queueEnabled) }
    var notice by remember(config.noticeBn) { mutableStateOf(config.noticeBn) }
    var newPin by remember { mutableStateOf("") }

    val parsedNormal = normalLimitText.toIntOrNull()?.coerceIn(1, 100000) ?: config.normalDailyLimit
    val parsedRamadan = ramadanLimitText.toIntOrNull()?.coerceIn(1, 100000) ?: config.ramadanDailyLimit
    val parsedRepost = repostLimitText.toIntOrNull()?.coerceIn(1, 100000) ?: config.repostDailyLimit
    val parsedPrivateVideo = privateVideoLimitText.toIntOrNull()?.coerceIn(1, 100000) ?: config.privateVideoDailyLimit
    val parsedInboxDelete = inboxDeleteLimitText.toIntOrNull()?.coerceIn(1, 100000) ?: config.inboxDeleteDailyLimit
    val parsedHourly = maxPerHourText.toIntOrNull()?.coerceIn(1, 100000) ?: config.maxPerHour
    val parsedDelaySec = delaySecText.toIntOrNull()?.coerceIn(1, 300) ?: config.actionDelaySeconds
    val parsedAutoMs = autoDelayMsText.toIntOrNull()?.coerceIn(10, 60000) ?: config.autoActionDelayMs

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = FrostWhite)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Admin Control Panel", style = MaterialTheme.typography.headlineSmall, color = FrostWhite, fontWeight = FontWeight.Bold)
                    Text("আজ ফলো: ${counters.effectiveFollowToday} • রিপোস্ট: ${counters.effectiveRepostToday} • প্রাইভেট: ${counters.effectivePrivateVideoToday} • ইনবক্স: ${counters.effectiveInboxDeleteToday}", style = MaterialTheme.typography.bodySmall, color = GlowingSkyCyan)
                }
            }
        }

        item {
            MidnightUnicornCard(highlighted = ramadanOn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Brightness3, contentDescription = null, tint = RamadanGold)
                        Column {
                            Text("রমজান / রোজার দিন মোড", style = MaterialTheme.typography.titleMedium, color = if (ramadanOn) RamadanGold else FrostWhite)
                            Text(if (ramadanOn) "সক্রিয় ($parsedRamadan/দিন)" else "বন্ধ (সাধারণ $parsedNormal/দিন)", style = MaterialTheme.typography.bodySmall, color = MistBlue)
                        }
                    }
                    Switch(
                        checked = ramadanOn,
                        onCheckedChange = { ramadanOn = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = RamadanGold)
                    )
                }
            }
        }

        item {
            MidnightUnicornCard {
                Text("কিবোর্ড দিয়ে স্পিড ও লিমিট কন্ট্রোল", style = MaterialTheme.typography.titleMedium, color = FrostWhite, fontWeight = FontWeight.Bold)
                Text("যেকোনো ঘরে সরাসরি সংখ্যা টাইপ করুন — ১ থেকে ১০০/সেকেন্ড বা ইচ্ছামতো লিমিট।", style = MaterialTheme.typography.labelSmall, color = MistBlue)
                Spacer(Modifier.height(10.dp))

                // Dual Keyboard Speed Control: Clicks/sec (1–100) <-> exact ms (10–60000)
                val speedRateBadge = if (parsedAutoMs < 1000) {
                    val cps = (1000f / parsedAutoMs.coerceAtLeast(10)).roundToInt().coerceIn(1, 100)
                    "~$cps / সেকেন্ড (${parsedAutoMs}ms)"
                } else {
                    val perMin = (60000f / parsedAutoMs).roundToInt().coerceAtLeast(1)
                    "~$perMin / মিনিট (${parsedAutoMs}ms)"
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("অটো আনফলো স্পিড", style = MaterialTheme.typography.titleSmall, color = SafeEmerald, fontWeight = FontWeight.Bold)
                    Text(speedRateBadge, style = MaterialTheme.typography.labelSmall, color = SafeEmerald, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KeyboardNumberField(
                        label = "সেকেন্ডে কয়টা (1-100)",
                        value = clicksPerSecText,
                        accent = SafeEmerald,
                        testTag = "admin_clicks_per_sec_input",
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(3)
                            clicksPerSecText = clean
                            val cps = clean.toIntOrNull()
                            if (cps != null && cps >= 1) {
                                val clamped = cps.coerceIn(1, 100)
                                val ms = (1000f / clamped).roundToInt().coerceIn(10, 60000)
                                autoDelayMsText = ms.toString()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    KeyboardNumberField(
                        label = "বিরতি ms (10-60000)",
                        value = autoDelayMsText,
                        accent = GlowingSkyCyan,
                        testTag = "admin_auto_delay_ms_input",
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(5)
                            autoDelayMsText = clean
                            val ms = clean.toIntOrNull()
                            if (ms != null && ms >= 10) {
                                val cps = (1000f / ms).roundToInt().coerceIn(1, 100)
                                clicksPerSecText = cps.toString()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 6, 20, 50, 100).forEach { preset ->
                        val active = parsedAutoMs in ((1000f / preset).roundToInt() - 4)..((1000f / preset).roundToInt() + 4)
                        OutlinedButton(
                            onClick = {
                                clicksPerSecText = preset.toString()
                                autoDelayMsText = (1000f / preset).roundToInt().coerceIn(10, 60000).toString()
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                            border = BorderStroke(1.dp, if (active) SafeEmerald else NavyOutline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (active) SafeEmerald.copy(alpha = 0.16f) else Color.Transparent,
                                contentColor = if (active) SafeEmerald else MistBlue
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_speed_preset_$preset")
                        ) {
                            Text("$preset/s", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Slider(
                    value = parsedAutoMs.coerceIn(10, 2000).toFloat(),
                    onValueChange = { f ->
                        val ms = f.roundToInt().coerceIn(10, 2000)
                        autoDelayMsText = ms.toString()
                        clicksPerSecText = (1000f / ms).roundToInt().coerceIn(1, 100).toString()
                    },
                    valueRange = 10f..2000f,
                    colors = SliderDefaults.colors(thumbColor = SafeEmerald, activeTrackColor = SafeEmerald, inactiveTrackColor = NavyOutline)
                )

                Spacer(Modifier.height(10.dp))
                KeyboardLimitRow("সাধারণ দিনের ফলো লিমিট", "$parsedNormal / দিন", normalLimitText, GlowingSkyCyan, "admin_normal_limit_input") {
                    normalLimitText = it.filter { c -> c.isDigit() }.take(6)
                }
                KeyboardLimitRow("রোজার দিনের ফলো লিমিট", "$parsedRamadan / দিন", ramadanLimitText, RamadanGold, "admin_ramadan_limit_input") {
                    ramadanLimitText = it.filter { c -> c.isDigit() }.take(6)
                }
                KeyboardLimitRow("রিপোস্ট দৈনিক লিমিট", "$parsedRepost / দিন", repostLimitText, PearlPinkGlint, "admin_repost_limit_input") {
                    repostLimitText = it.filter { c -> c.isDigit() }.take(6)
                }
                KeyboardLimitRow("ভিডিও প্রাইভেট দৈনিক লিমিট", "$parsedPrivateVideo / দিন", privateVideoLimitText, RamadanGold, "admin_private_video_limit_input") {
                    privateVideoLimitText = it.filter { c -> c.isDigit() }.take(6)
                }
                KeyboardLimitRow("ইনবক্স ডিলিট দৈনিক লিমিট", "$parsedInboxDelete / দিন", inboxDeleteLimitText, InboxSkyBlue, "admin_inbox_delete_limit_input") {
                    inboxDeleteLimitText = it.filter { c -> c.isDigit() }.take(6)
                }
                KeyboardLimitRow("ঘণ্টাপ্রতি সর্বোচ্চ ক্যাপ", "$parsedHourly / ঘণ্টা", maxPerHourText, CosmicPeriwinkle, "admin_hourly_limit_input") {
                    maxPerHourText = it.filter { c -> c.isDigit() }.take(6)
                }
                KeyboardLimitRow("ম্যানুয়াল কিউ ডিলে (সেকেন্ড)", "${parsedDelaySec}s", delaySecText, AuroraViolet, "admin_manual_delay_input") {
                    delaySecText = it.filter { c -> c.isDigit() }.take(3)
                }
            }
        }

        item {
            MidnightUnicornCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = if (queueEnabled) SafeEmerald else WarningCoral)
                        Text("ক্লিয়ার কিউ সিস্টেম", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                    }
                    Switch(
                        checked = queueEnabled,
                        onCheckedChange = { queueEnabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = SafeEmerald)
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = notice,
                    onValueChange = { if (it.length <= 200) notice = it },
                    label = { Text("নোটিশ") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GlowingSkyCyan, unfocusedBorderColor = NavyOutline, focusedTextColor = FrostWhite, unfocusedTextColor = FrostWhite),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onResetCounters,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("আজকের কাউন্টার রিসেট করুন")
                }
            }
        }

        item {
            IridescentActionButton(
                text = "সেটিংস সেভ করুন",
                icon = Icons.Rounded.Save,
                onClick = {
                    onSaveConfig(
                        LocalAdminConfig(
                            normalDailyLimit = parsedNormal,
                            ramadanDailyLimit = parsedRamadan,
                            ramadanModeEnabled = ramadanOn,
                            repostDailyLimit = parsedRepost,
                            privateVideoDailyLimit = parsedPrivateVideo,
                            inboxDeleteDailyLimit = parsedInboxDelete,
                            maxPerHour = parsedHourly,
                            actionDelaySeconds = parsedDelaySec,
                            autoActionDelayMs = parsedAutoMs,
                            queueEnabled = queueEnabled,
                            noticeBn = notice.trim()
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "local_admin_save_button"
            )
        }

        item {
            MidnightUnicornCard {
                Text("অ্যাডমিন পাসওয়ার্ড পরিবর্তন", style = MaterialTheme.typography.titleSmall, color = FrostWhite)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(12) },
                        label = { Text("নতুন পাসওয়ার্ড") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AuroraViolet, unfocusedBorderColor = NavyOutline, focusedTextColor = FrostWhite, unfocusedTextColor = FrostWhite),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            if (newPin.length >= 4) {
                                onChangeAdminPin(newPin)
                                newPin = ""
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AuroraViolet),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AuroraViolet),
                        modifier = Modifier.height(52.dp)
                    ) { Text("আপডেট") }
                }
            }
        }
        item { Spacer(Modifier.height(10.dp)) }
    }
}

@Composable
private fun KeyboardNumberField(
    label: String,
    value: String,
    accent: Color,
    testTag: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent,
            unfocusedBorderColor = NavyOutline,
            focusedLabelColor = accent,
            focusedTextColor = FrostWhite,
            unfocusedTextColor = FrostWhite
        ),
        modifier = modifier.testTag(testTag)
    )
}

@Composable
private fun KeyboardLimitRow(
    label: String,
    valueBadge: String,
    valueText: String,
    accent: Color,
    testTag: String,
    onChange: (String) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MistBlue)
            Text(valueBadge, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(
            value = valueText,
            onValueChange = onChange,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                unfocusedBorderColor = NavyOutline,
                focusedTextColor = FrostWhite,
                unfocusedTextColor = FrostWhite
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MistBlue)
    }
}

@Composable
private fun PolicyLine(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MistBlue)
        Text(value, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
    }
}
