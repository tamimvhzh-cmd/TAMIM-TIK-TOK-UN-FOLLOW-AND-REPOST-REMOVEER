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
                    val speedDisplay = if (config.autoActionDelayMs < 1000) {
                        val perSec = (1000f / config.autoActionDelayMs.coerceAtLeast(120)).toInt().coerceAtLeast(1)
                        "~$perSec/সেকেন্ড (${config.autoActionDelayMs}ms)"
                    } else {
                        val perMin = (60000f / config.autoActionDelayMs).toInt().coerceAtLeast(1)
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

    var normalLimit by remember(config.normalDailyLimit) { mutableFloatStateOf(config.normalDailyLimit.toFloat()) }
    var ramadanLimit by remember(config.ramadanDailyLimit) { mutableFloatStateOf(config.ramadanDailyLimit.toFloat()) }
    var ramadanOn by remember(config.ramadanModeEnabled) { mutableStateOf(config.ramadanModeEnabled) }
    var repostLimit by remember(config.repostDailyLimit) { mutableFloatStateOf(config.repostDailyLimit.toFloat()) }
    var maxPerHour by remember(config.maxPerHour) { mutableFloatStateOf(config.maxPerHour.toFloat()) }
    var delaySec by remember(config.actionDelaySeconds) { mutableFloatStateOf(config.actionDelaySeconds.toFloat()) }
    var autoDelaySec by remember(config.autoActionDelayMs) { mutableFloatStateOf(config.autoActionDelayMs / 1000f) }
    var queueEnabled by remember(config.queueEnabled) { mutableStateOf(config.queueEnabled) }
    var notice by remember(config.noticeBn) { mutableStateOf(config.noticeBn) }
    var newPin by remember { mutableStateOf("") }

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
                    Text("আজ ফলো: ${counters.effectiveFollowToday} • রিপোস্ট: ${counters.effectiveRepostToday}", style = MaterialTheme.typography.bodySmall, color = GlowingSkyCyan)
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
                            Text(if (ramadanOn) "সক্রিয় (${ramadanLimit.roundToInt()}/দিন)" else "বন্ধ (সাধারণ ${normalLimit.roundToInt()}/দিন)", style = MaterialTheme.typography.bodySmall, color = MistBlue)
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
                Text("লিমিট কন্ট্রোল", style = MaterialTheme.typography.titleMedium, color = FrostWhite, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                LimitSlider("সাধারণ দিনের ফলো লিমিট", "${normalLimit.roundToInt()} / দিন", normalLimit, 50f..5000f, GlowingSkyCyan) { normalLimit = it }
                LimitSlider("রোজার দিনের ফলো লিমিট", "${ramadanLimit.roundToInt()} / দিন", ramadanLimit, 1f..1000f, RamadanGold) { ramadanLimit = it }
                LimitSlider("রিপোস্ট দৈনিক লিমিট", "${repostLimit.roundToInt()} / দিন", repostLimit, 10f..5000f, PearlPinkGlint) { repostLimit = it }
                LimitSlider("ঘণ্টাপ্রতি সর্বোচ্চ ক্যাপ", "${maxPerHour.roundToInt()} / ঘণ্টা", maxPerHour, 10f..10000f, CosmicPeriwinkle) { maxPerHour = it }
                val autoRateLabel = if (autoDelaySec < 1f) {
                    val perSec = (1f / autoDelaySec.coerceAtLeast(0.12f)).roundToInt().coerceAtLeast(1)
                    "${(autoDelaySec * 1000f).roundToInt()}ms (~$perSec/সেকেন্ড)"
                } else {
                    val perMin = (60f / autoDelaySec).roundToInt().coerceAtLeast(1)
                    "${"%.1f".format(autoDelaySec)}s (~$perMin/মি.)"
                }
                LimitSlider("অটো-ক্লিয়ার বিরতি (গতি)", autoRateLabel, autoDelaySec, 0.15f..10f, SafeEmerald) { autoDelaySec = it }
                LimitSlider("ম্যানুয়াল কিউ ডিলে", "${delaySec.roundToInt()}s", delaySec, 2f..60f, AuroraViolet) { delaySec = it }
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
                            normalDailyLimit = normalLimit.roundToInt(),
                            ramadanDailyLimit = ramadanLimit.roundToInt(),
                            ramadanModeEnabled = ramadanOn,
                            repostDailyLimit = repostLimit.roundToInt(),
                            maxPerHour = maxPerHour.roundToInt(),
                            actionDelaySeconds = delaySec.roundToInt(),
                            autoActionDelayMs = (autoDelaySec * 1000f).roundToInt().coerceIn(120, 60000),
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
private fun LimitSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MistBlue)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = NavyOutline)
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
