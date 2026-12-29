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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RepeatOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppConfig
import com.example.data.FollowingItem
import com.example.data.FollowingStatus
import com.example.data.RepostItem
import com.example.data.RepostStatus
import com.example.data.UserProfile
import com.example.ui.components.IridescentActionButton
import com.example.ui.components.MetricPillTile
import com.example.ui.components.MidnightUnicornCard
import com.example.ui.components.QuotaModeBadge
import com.example.ui.components.QuotaProgressRing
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
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.UnicornBrushes
import com.example.ui.theme.WarningCoral
import com.example.ui.theme.WarningCoralContainer

@Composable
fun HomeScreen(
    config: AppConfig,
    profile: UserProfile?,
    following: List<FollowingItem>,
    reposts: List<RepostItem>,
    isAdmin: Boolean,
    onConnectTikTok: () -> Unit,
    onOpenAnalyze: () -> Unit,
    onStartOneClickClean: () -> Unit,
    onOpenRepostRemover: () -> Unit,
    onScanReposts: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    val usedToday = profile?.effectiveTodayCount ?: 0
    val dailyLimit = profile?.effectiveDailyLimit(config) ?: config.activeBaseDailyLimit
    val queuedCount = following.count { !it.whitelisted && it.parsedStatus == FollowingStatus.QUEUED }
    val whitelistCount = following.count { it.whitelisted }
    val totalFollowing = maxOf(profile?.tiktokTotalFollowing?.toInt() ?: 0, following.size)
    val hourlyRemaining = profile?.remainingThisHour(config) ?: config.maxPerHour.toInt()
    val handle = profile?.tiktokHandle?.takeIf { it.isNotBlank() } ?: "সংযুক্ত নয় (Not Linked)"
    val totalReposts = maxOf(profile?.tiktokTotalReposts?.toInt() ?: 0, reposts.size)
    val repostQueuedCount = reposts.count { !it.whitelisted && it.parsedStatus == RepostStatus.QUEUED }
    val repostRemovedToday = profile?.effectiveTodayRepostCount ?: 0
    val repostDailyLimit = config.safeRepostDailyLimit

    val heroPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_unicorn_hero_1798564566337)
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Bar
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
                        Text(
                            text = "Tamim TT",
                            style = MaterialTheme.typography.headlineMedium,
                            color = FrostWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = CircleShape,
                            color = AuroraViolet.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, PearlPinkGlint.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "RMV",
                                style = MaterialTheme.typography.labelSmall,
                                color = PearlPinkGlint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (isAdmin) {
                            Surface(
                                shape = CircleShape,
                                color = ElectricSapphire.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, GlowingSkyCyan.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = "ADMIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlowingSkyCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = profile?.displayName?.takeIf { it.isNotBlank() }
                            ?: "Repost & Follow Remover Studio",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Sign out",
                        tint = MistBlue
                    )
                }
            }
        }

        // Midnight Unicorn Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.2.dp, UnicornBrushes.iridescentBorder, RoundedCornerShape(24.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_unicorn_hero_1798564566337,
                    contentDescription = "Cosmic midnight unicorn banner",
                    placeholder = heroPreview,
                    error = heroPreview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0f to ObsidianBlack.copy(alpha = 0.90f),
                                0.58f to DeepAbyssNavy.copy(alpha = 0.62f),
                                1f to Color.Transparent
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    QuotaModeBadge(
                        mode = config.activeMode,
                        queueEnabled = config.queueEnabled
                    )
                    Column {
                        Text(
                            text = "TikTok আইডি",
                            style = MaterialTheme.typography.bodySmall,
                            color = GlowingSkyCyan
                        )
                        Text(
                            text = handle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = FrostWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "মোট ফলোয়িং: $totalFollowing • কিউতে বাকি: $queuedCount",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistBlue
                        )
                    }
                }
            }
        }

        // Live Admin Announcement or Suspended Alert
        if (profile?.suspended == true || !config.queueEnabled || config.announcementBn.isNotBlank()) {
            item {
                val isAlert = profile?.suspended == true || !config.queueEnabled
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isAlert) WarningCoralContainer else DeepAbyssNavy,
                    border = BorderStroke(
                        1.dp,
                        if (isAlert) WarningCoral.copy(alpha = 0.55f) else CosmicPeriwinkle.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = "Announcement",
                            tint = if (isAlert) WarningCoral else GlowingSkyCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = when {
                                    profile?.suspended == true -> "অ্যাকাউন্ট স্থগিত করা হয়েছে (Suspended)"
                                    !config.queueEnabled -> "সিস্টেম মেইনটেন্যান্স — কিউ সাময়িকভাবে বন্ধ"
                                    else -> "অ্যাডমিন নোটিশ (Live Notice)"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isAlert) WarningCoral else GlowingSkyCyan
                            )
                            Text(
                                text = config.announcementBn.ifBlank { config.announcementEn },
                                style = MaterialTheme.typography.bodySmall,
                                color = FrostWhite.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }
        }

        // Daily Quota Progress Ring & One-Click CTA
        item {
            MidnightUnicornCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    QuotaProgressRing(
                        used = usedToday,
                        limit = dailyLimit,
                        mode = config.activeMode,
                        ringSize = 138.dp
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (config.ramadanModeEnabled) "রমজান স্পেশাল লিমিট" else "সাধারণ দিনের লিমিট",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (config.ramadanModeEnabled) RamadanGold else GlowingSkyCyan
                        )
                        Text(
                            text = "দৈনিক সর্বোচ্চ $dailyLimit টি • ঘণ্টায় ${config.maxPerHour} টি • ডিলে ${config.actionDelaySeconds}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistBlue
                        )
                        if ((profile?.bonusQuota ?: 0L) > 0L) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SafeEmerald.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, SafeEmerald.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "+${profile?.bonusQuota} বোনাস কোটা",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SafeEmerald,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "এই ঘণ্টায় বাকি: $hourlyRemaining",
                            style = MaterialTheme.typography.labelMedium,
                            color = FrostWhite
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                IridescentActionButton(
                    text = if (queuedCount > 0) "এক ক্লিকে আনফলো শুরু করুন ($queuedCount)" else "ফলোয়িং অ্যানালাইজ করুন",
                    icon = if (queuedCount > 0) Icons.Rounded.PlayArrow else Icons.Rounded.AutoAwesome,
                    enabled = profile?.suspended != true && (queuedCount == 0 || config.queueEnabled),
                    onClick = if (queuedCount > 0) onStartOneClickClean else onConnectTikTok,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "home_primary_cta"
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onConnectTikTok,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NavyOutline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("connect_tiktok_button")
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("TikTok লগইন", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = if (isAdmin) onOpenAdmin else onOpenAnalyze,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CosmicPeriwinkle.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GlowingSkyCyan),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("secondary_dashboard_button")
                    ) {
                        Icon(
                            if (isAdmin) Icons.Rounded.VerifiedUser else Icons.Rounded.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isAdmin) "Admin প্যানেল" else "কিউ দেখুন",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Dedicated Reposts Remover Panel
        item {
            MidnightUnicornCard(highlighted = repostQueuedCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(AuroraViolet.copy(alpha = 0.18f))
                                .border(1.dp, PearlPinkGlint.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RepeatOn,
                                contentDescription = "Reposts Remover",
                                tint = PearlPinkGlint,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Reposts Remover Panel",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = FrostWhite
                            )
                            Text(
                                text = "মোট রিপোস্ট: $totalReposts • কিউতে: $repostQueuedCount",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistBlue
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = PearlPinkGlint.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, PearlPinkGlint.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "$repostRemovedToday / $repostDailyLimit",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PearlPinkGlint,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "আজকের রিপোস্ট ক্লিয়ার লিমিট: $repostDailyLimit টি (সাধারণ দৈনিক সীমা)। ভিডিও স্ক্যান বা JSON ইমপোর্ট করে এক ক্লিকে কিউ চালান।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IridescentActionButton(
                        text = if (repostQueuedCount > 0) "রিপোস্ট ক্লিয়ার ($repostQueuedCount)" else "রিপোস্ট ক্লিয়ার করুন",
                        icon = Icons.Rounded.RepeatOn,
                        enabled = profile?.suspended != true,
                        onClick = onOpenRepostRemover,
                        modifier = Modifier.weight(1.35f),
                        testTag = "open_repost_remover_button"
                    )
                    OutlinedButton(
                        onClick = onScanReposts,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AuroraViolet.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PearlPinkGlint),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(52.dp)
                            .testTag("home_scan_reposts_button")
                    ) {
                        Text("স্ক্যান করুন", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 2x2 Summary Metrics
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricPillTile(
                        label = "মোট Following",
                        value = "$totalFollowing",
                        accent = GlowingSkyCyan,
                        icon = Icons.Rounded.Groups,
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillTile(
                        label = "আনফলো কিউ",
                        value = "$queuedCount",
                        accent = ElectricSapphire,
                        icon = Icons.Rounded.Bolt,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricPillTile(
                        label = "সুরক্ষিত Whitelist",
                        value = "$whitelistCount",
                        accent = AuroraViolet,
                        icon = Icons.Rounded.Star,
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillTile(
                        label = "কুলডাউন স্পিড",
                        value = "${config.actionDelaySeconds}s",
                        accent = if (config.ramadanModeEnabled) RamadanGold else SafeEmerald,
                        icon = Icons.Rounded.Schedule,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Safety Notice Card
        item {
            MidnightUnicornCard {
                Text(
                    text = "নিরাপদ আনফলো নির্দেশিকা",
                    style = MaterialTheme.typography.titleMedium,
                    color = FrostWhite
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "• TikTok সাধারণত ঘণ্টায় ১০–১৫টির বেশি দ্রুত আনফলো করলে অ্যাকশন ব্লক দেয়।\n• পছন্দের ক্রিয়েটরদের Star (Whitelist) করে সুরক্ষিত রাখুন।\n• সাধারণ দিন (${config.normalDailyLimit}/দিন) ও রমজান মোড (${config.ramadanDailyLimit}/দিন) অ্যাডমিন প্যানেল থেকে রিয়েল-টাইমে আপডেট হয়।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
