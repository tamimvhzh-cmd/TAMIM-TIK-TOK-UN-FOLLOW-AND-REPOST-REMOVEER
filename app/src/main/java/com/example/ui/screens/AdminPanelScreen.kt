package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Brightness3
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdminAuditLog
import com.example.data.AdminDraftConfig
import com.example.data.AppConfig
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.formatShortTimestamp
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
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PearlPinkGlint
import com.example.ui.theme.RamadanGold
import com.example.ui.theme.RoyalSlateBlue
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.WarningCoral
import com.example.ui.theme.WarningCoralContainer
import kotlin.math.roundToInt

private enum class AdminTab(val label: String) {
    CONTROLS("লিমিট ও কন্ট্রোল"),
    USERS("ইউজার কোটা"),
    AUDIT("অডিট লগ")
}

@Composable
fun AdminPanelScreen(
    isAdmin: Boolean,
    config: AppConfig,
    adminUsersState: UiState<List<UserProfile>>,
    adminAuditState: UiState<List<AdminAuditLog>>,
    isSaving: Boolean,
    onEnsureAdminDataLoaded: () -> Unit,
    onSaveConfig: (AdminDraftConfig) -> Unit,
    onUpdateUser: (UserProfile, bonusQuota: Int, suspended: Boolean, resetToday: Boolean) -> Unit
) {
    LaunchedEffect(isAdmin) {
        if (isAdmin) onEnsureAdminDataLoaded()
    }

    if (!isAdmin) {
        ReadOnlySafetyPolicyScreen(config = config)
        return
    }

    var selectedTab by remember { mutableStateOf(AdminTab.CONTROLS) }

    var normalLimit by remember(config.normalDailyLimit) { mutableFloatStateOf(config.normalDailyLimit.toFloat()) }
    var ramadanLimit by remember(config.ramadanDailyLimit) { mutableFloatStateOf(config.ramadanDailyLimit.toFloat()) }
    var ramadanModeEnabled by remember(config.ramadanModeEnabled) { mutableStateOf(config.ramadanModeEnabled) }
    var repostLimit by remember(config.repostDailyLimit) { mutableFloatStateOf(config.repostDailyLimit.toFloat()) }
    var maxPerHour by remember(config.maxPerHour) { mutableFloatStateOf(config.maxPerHour.toFloat()) }
    var actionDelay by remember(config.actionDelaySeconds) { mutableFloatStateOf(config.actionDelaySeconds.toFloat()) }
    var queueEnabled by remember(config.queueEnabled) { mutableStateOf(config.queueEnabled) }
    var announcementBn by remember(config.announcementBn) { mutableStateOf(config.announcementBn) }
    var announcementEn by remember(config.announcementEn) { mutableStateOf(config.announcementEn) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = GlowingSkyCyan,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "Admin Command Panel",
                            style = MaterialTheme.typography.headlineSmall,
                            color = FrostWhite
                        )
                    }
                    Text(
                        text = "রিয়েল-টাইম ক্লাউড কন্ট্রোল • সর্বশেষ আপডেট: ${formatShortTimestamp(config.updatedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistBlue
                    )
                }
                QuotaModeBadge(mode = config.activeMode, queueEnabled = config.queueEnabled)
            }
        }

        // Section Switcher Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    FilterChip(
                        selected = selected,
                        onClick = { selectedTab = tab },
                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        when (selectedTab) {
            AdminTab.CONTROLS -> {
                // Ramadan / Special Day Mode Highlight Card
                item {
                    MidnightUnicornCard(highlighted = ramadanModeEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(RamadanGold.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Brightness3, contentDescription = null, tint = RamadanGold)
                                }
                                Column {
                                    Text(
                                        text = "রমজান / স্পেশাল ডে মোড",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (ramadanModeEnabled) RamadanGold else FrostWhite
                                    )
                                    Text(
                                        text = if (ramadanModeEnabled) {
                                            "সক্রিয়: দৈনিক ${ramadanLimit.roundToInt()} টি সীমা প্রযোজ্য"
                                        } else {
                                            "বন্ধ: সাধারণ দিনের (${normalLimit.roundToInt()}/দিন) সীমা চলছে"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MistBlue
                                    )
                                }
                            }
                            Switch(
                                checked = ramadanModeEnabled,
                                onCheckedChange = { ramadanModeEnabled = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBlack,
                                    checkedTrackColor = RamadanGold
                                ),
                                modifier = Modifier.testTag("admin_ramadan_switch")
                            )
                        }
                    }
                }

                // Limits Sliders
                item {
                    MidnightUnicornCard {
                        Text(
                            text = "দৈনিক ও ঘণ্টাপ্রতি আনফলো লিমিট",
                            style = MaterialTheme.typography.titleMedium,
                            color = FrostWhite
                        )
                        Spacer(Modifier.height(12.dp))
                        AdminSliderRow(
                            label = "সাধারণ দিনের লিমিট (Normal Day)",
                            valueText = "${normalLimit.roundToInt()} / দিন",
                            value = normalLimit,
                            valueRange = 5f..300f,
                            accent = GlowingSkyCyan,
                            onValueChange = { normalLimit = it }
                        )
                        Spacer(Modifier.height(12.dp))
                        AdminSliderRow(
                            label = "রমজান / রোজার দিনের লিমিট (Ramadan)",
                            valueText = "${ramadanLimit.roundToInt()} / দিন",
                            value = ramadanLimit,
                            valueRange = 1f..200f,
                            accent = RamadanGold,
                            onValueChange = { ramadanLimit = it }
                        )
                        Spacer(Modifier.height(12.dp))
                        AdminSliderRow(
                            label = "রিপোস্ট দৈনিক লিমিট (Repost Daily Limit)",
                            valueText = "${repostLimit.roundToInt()} / দিন",
                            value = repostLimit,
                            valueRange = 1f..300f,
                            accent = PearlPinkGlint,
                            onValueChange = { repostLimit = it }
                        )
                        Text(
                            text = "রিপোস্ট লিমিট আলাদা সাধারণ দৈনিক সীমা হিসেবে প্রযোজ্য হবে (রমজান মোডের সাথে যুক্ত নয়)।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MistBlue
                        )
                        Spacer(Modifier.height(12.dp))
                        AdminSliderRow(
                            label = "ঘণ্টাপ্রতি সর্বোচ্চ ক্যাপ (Hourly Cap)",
                            valueText = "${maxPerHour.roundToInt()} / ঘণ্টা",
                            value = maxPerHour,
                            valueRange = 1f..60f,
                            accent = CosmicPeriwinkle,
                            onValueChange = { maxPerHour = it }
                        )
                        Spacer(Modifier.height(12.dp))
                        AdminSliderRow(
                            label = "প্রতিটি অ্যাকশনের কুলডাউন ডিলে",
                            valueText = "${actionDelay.roundToInt()} সেকেন্ড",
                            value = actionDelay,
                            valueRange = 3f..60f,
                            accent = AuroraViolet,
                            onValueChange = { actionDelay = it }
                        )
                    }
                }

                // Emergency Kill-Switch & Announcement
                item {
                    MidnightUnicornCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.PowerSettingsNew,
                                    contentDescription = null,
                                    tint = if (queueEnabled) SafeEmerald else WarningCoral
                                )
                                Column {
                                    Text(
                                        text = "গ্লোবাল আনফলো কিউ সিস্টেম",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = FrostWhite
                                    )
                                    Text(
                                        text = if (queueEnabled) "সব ইউজারের জন্য চালু আছে" else "জরুরিভাবে বন্ধ করা হয়েছে",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (queueEnabled) SafeEmerald else WarningCoral
                                    )
                                }
                            }
                            Switch(
                                checked = queueEnabled,
                                onCheckedChange = { queueEnabled = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBlack,
                                    checkedTrackColor = SafeEmerald,
                                    uncheckedTrackColor = WarningCoralContainer,
                                    uncheckedThumbColor = WarningCoral
                                ),
                                modifier = Modifier.testTag("admin_kill_switch")
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(
                            value = announcementBn,
                            onValueChange = { if (it.length <= 300) announcementBn = it },
                            label = { Text("বাংলা নোটিশ (Home ব্যানার)") },
                            minLines = 2,
                            maxLines = 3,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GlowingSkyCyan,
                                unfocusedBorderColor = NavyOutline,
                                focusedTextColor = FrostWhite,
                                unfocusedTextColor = FrostWhite
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = announcementEn,
                            onValueChange = { if (it.length <= 300) announcementEn = it },
                            label = { Text("English Notice (Fallback)") },
                            minLines = 1,
                            maxLines = 2,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GlowingSkyCyan,
                                unfocusedBorderColor = NavyOutline,
                                focusedTextColor = FrostWhite,
                                unfocusedTextColor = FrostWhite
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    IridescentActionButton(
                        text = if (isSaving) "ক্লাউডে সেভ হচ্ছে..." else "সব সেটিংস লাইভ সেভ করুন",
                        icon = Icons.Rounded.Save,
                        enabled = !isSaving,
                        onClick = {
                            onSaveConfig(
                                AdminDraftConfig(
                                    normalDailyLimit = normalLimit.roundToInt(),
                                    ramadanDailyLimit = ramadanLimit.roundToInt(),
                                    ramadanModeEnabled = ramadanModeEnabled,
                                    repostDailyLimit = repostLimit.roundToInt(),
                                    maxPerHour = maxPerHour.roundToInt(),
                                    actionDelaySeconds = actionDelay.roundToInt(),
                                    queueEnabled = queueEnabled,
                                    announcementBn = announcementBn,
                                    announcementEn = announcementEn
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "admin_save_config_button"
                    )
                }
            }

            AdminTab.USERS -> {
                when (adminUsersState) {
                    is UiState.Loading -> item {
                        EmptyStatePanel(
                            title = "ইউজার তালিকা লোড হচ্ছে...",
                            subtitle = "ক্লাউড ডাটাবেস থেকে তথ্য আনা হচ্ছে।"
                        )
                    }
                    is UiState.Error -> item {
                        EmptyStatePanel(
                            title = "ইউজার তালিকা লোড ব্যর্থ",
                            subtitle = adminUsersState.message
                        )
                    }
                    is UiState.Success -> {
                        if (adminUsersState.data.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    title = "কোনো ইউজার নেই",
                                    subtitle = "নতুন ইউজার Google দিয়ে সাইন-ইন করলেই এখানে দেখাবে।"
                                )
                            }
                        } else {
                            items(adminUsersState.data, key = { it.userId }) { user ->
                                AdminUserRowCard(
                                    user = user,
                                    config = config,
                                    onAdjustBonus = { delta ->
                                        onUpdateUser(user, (user.bonusQuota.toInt() + delta).coerceIn(0, 200), user.suspended, false)
                                    },
                                    onResetToday = {
                                        onUpdateUser(user, user.bonusQuota.toInt(), user.suspended, true)
                                    },
                                    onToggleSuspend = {
                                        onUpdateUser(user, user.bonusQuota.toInt(), !user.suspended, false)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            AdminTab.AUDIT -> {
                when (adminAuditState) {
                    is UiState.Loading -> item {
                        EmptyStatePanel(title = "অডিট লগ লোড হচ্ছে...", subtitle = "অপেক্ষা করুন।")
                    }
                    is UiState.Error -> item {
                        EmptyStatePanel(title = "অডিট লগ ব্যর্থ", subtitle = adminAuditState.message)
                    }
                    is UiState.Success -> {
                        if (adminAuditState.data.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    title = "কোনো অডিট লগ নেই",
                                    subtitle = "অ্যাডমিন সেটিংস পরিবর্তন করলে এখানে স্বয়ংক্রিয় রেকর্ড তৈরি হবে।",
                                    icon = Icons.Rounded.History
                                )
                            }
                        } else {
                            items(adminAuditState.data, key = { it.id }) { log ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = RoyalSlateBlue.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, NavyOutline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = log.changeSummary,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = FrostWhite
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${log.actorEmail} • ${formatShortTimestamp(log.createdAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MistBlue
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }
}

@Composable
private fun AdminSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MistBlue)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = NavyOutline
            )
        )
    }
}

@Composable
private fun AdminUserRowCard(
    user: UserProfile,
    config: AppConfig,
    onAdjustBonus: (Int) -> Unit,
    onResetToday: () -> Unit,
    onToggleSuspend: () -> Unit
) {
    MidnightUnicornCard(highlighted = user.suspended) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = user.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = FrostWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (user.role == "ADMIN") {
                        Icon(
                            Icons.Rounded.VerifiedUser,
                            contentDescription = "Admin",
                            tint = GlowingSkyCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = "${user.email} • ${user.tiktokHandle.ifBlank { "No TikTok" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = CircleShape,
                color = if (user.suspended) WarningCoralContainer else SafeEmerald.copy(alpha = 0.16f)
            ) {
                Text(
                    text = if (user.suspended) "SUSPENDED" else "ACTIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (user.suspended) WarningCoral else SafeEmerald,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "আনফলো: ${user.effectiveTodayCount}/${user.effectiveDailyLimit(config)}  •  রিপোস্ট: ${user.effectiveTodayRepostCount}/${config.safeRepostDailyLimit}  •  বোনাস: +${user.bonusQuota}",
            style = MaterialTheme.typography.labelSmall,
            color = GlowingSkyCyan
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onAdjustBonus(-5) },
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(DeepAbyssNavy)
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease bonus", tint = MistBlue)
            }
            Text("+/-5", style = MaterialTheme.typography.labelSmall, color = MistBlue)
            IconButton(
                onClick = { onAdjustBonus(5) },
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(DeepAbyssNavy)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase bonus", tint = GlowingSkyCyan)
            }
            Spacer(Modifier.weight(1f))
            OutlinedButton(
                onClick = onResetToday,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NavyOutline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset")
            }
            IconButton(
                onClick = onToggleSuspend,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (user.suspended) SafeEmerald.copy(alpha = 0.16f) else WarningCoralContainer)
            ) {
                Icon(
                    Icons.Rounded.Block,
                    contentDescription = if (user.suspended) "Restore user" else "Suspend user",
                    tint = if (user.suspended) SafeEmerald else WarningCoral
                )
            }
        }
    }
}

@Composable
private fun ReadOnlySafetyPolicyScreen(config: AppConfig) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            MidnightUnicornCard(highlighted = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = GlowingSkyCyan)
                    Column {
                        Text(
                            text = "সক্রিয় সেফটি নীতিমালা (Admin Policy)",
                            style = MaterialTheme.typography.titleLarge,
                            color = FrostWhite
                        )
                        Text(
                            text = "শুধুমাত্র অনুমোদিত অ্যাডমিন এই লিমিটগুলো পরিবর্তন করতে পারবেন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistBlue
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                QuotaModeBadge(mode = config.activeMode, queueEnabled = config.queueEnabled)
                Spacer(Modifier.height(14.dp))
                PolicyValueRow("সাধারণ দিনের লিমিট (Normal)", "${config.normalDailyLimit} / দিন", GlowingSkyCyan)
                PolicyValueRow("রমজান / স্পেশাল দিনের লিমিট", "${config.ramadanDailyLimit} / দিন", RamadanGold)
                PolicyValueRow("রিপোস্ট দৈনিক লিমিট", "${config.safeRepostDailyLimit} / দিন", PearlPinkGlint)
                PolicyValueRow("ঘণ্টাপ্রতি সর্বোচ্চ ক্যাপ", "${config.maxPerHour} / ঘণ্টা", CosmicPeriwinkle)
                PolicyValueRow("কুলডাউন ডিলে (Anti-Spam)", "${config.actionDelaySeconds} সেকেন্ড", AuroraViolet)
                PolicyValueRow(
                    "সিস্টেম স্ট্যাটাস",
                    if (config.queueEnabled) "সক্রিয় (Active)" else "সাময়িকভাবে বন্ধ",
                    if (config.queueEnabled) SafeEmerald else WarningCoral
                )
            }
        }
        item {
            MidnightUnicornCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = SafeEmerald)
                    Text("নিরাপত্তা গ্যারান্টি", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = config.announcementBn.ifBlank { config.announcementEn },
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue
                )
            }
        }
    }
}

@Composable
private fun PolicyValueRow(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MistBlue)
        Text(text = value, style = MaterialTheme.typography.labelLarge, color = accent, fontWeight = FontWeight.Bold)
    }
}
