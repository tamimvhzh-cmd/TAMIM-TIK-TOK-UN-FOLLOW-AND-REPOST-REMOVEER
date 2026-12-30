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
import androidx.compose.material.icons.rounded.Brightness3
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RepeatOn
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LogActionType
import com.example.data.QuotaMode
import com.example.data.UnfollowLog
import com.example.data.formatShortTimestamp
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricPillTile
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CosmicPeriwinkle
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.GlowingSkyCyan
import com.example.ui.theme.InboxSkyBlue
import com.example.ui.theme.MistBlue
import com.example.ui.theme.PearlPinkGlint
import com.example.ui.theme.RamadanGold
import com.example.ui.theme.RoyalSlateBlue
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.WarningCoral

@Composable
fun HistoryScreen(
    logs: List<UnfollowLog>
) {
    val unfollowTotal = logs.count { it.parsedAction == LogActionType.UNFOLLOW }
    val repostRemovedTotal = logs.count { it.parsedAction == LogActionType.REPOST_REMOVE }
    val ramadanActions = logs.count {
        it.parsedMode == QuotaMode.RAMADAN &&
            (it.parsedAction == LogActionType.UNFOLLOW || it.parsedAction == LogActionType.REPOST_REMOVE)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    text = "History & Logs",
                    style = MaterialTheme.typography.headlineMedium,
                    color = FrostWhite
                )
                Text(
                    text = "আপনার আনফলো, রিপোস্ট রিমুভ ও সিংক কার্যক্রম (Cloud Timeline)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricPillTile(
                        label = "মোট আনফলো",
                        value = "$unfollowTotal",
                        accent = SafeEmerald,
                        icon = Icons.Rounded.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillTile(
                        label = "রিপোস্ট রিমুভ",
                        value = "$repostRemovedTotal",
                        accent = PearlPinkGlint,
                        icon = Icons.Rounded.RepeatOn,
                        modifier = Modifier.weight(1f)
                    )
                }
                MetricPillTile(
                    label = "রমজান মোডে সম্পন্ন অ্যাকশন",
                    value = "$ramadanActions",
                    accent = RamadanGold,
                    icon = Icons.Rounded.Brightness3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (logs.isEmpty()) {
            item {
                EmptyStatePanel(
                    title = "এখনো কোনো ইতিহাস নেই",
                    subtitle = "TikTok ফলোয়িং/রিপোস্ট সিংক বা কিউ চালালে সব রেকর্ড এখানে রিয়েল-টাইমে দেখা যাবে।",
                    icon = Icons.Rounded.History
                )
            }
        } else {
            items(logs, key = { it.id }) { log ->
                val (icon, accent) = when (log.parsedAction) {
                    LogActionType.UNFOLLOW -> Icons.Rounded.CheckCircle to SafeEmerald
                    LogActionType.SKIP -> Icons.Rounded.SkipNext to RamadanGold
                    LogActionType.SYNC -> Icons.Rounded.Sync to GlowingSkyCyan
                    LogActionType.IMPORT -> Icons.Rounded.UploadFile to CosmicPeriwinkle
                    LogActionType.PAUSE -> Icons.Rounded.History to WarningCoral
                    LogActionType.REPOST_REMOVE -> Icons.Rounded.RepeatOn to PearlPinkGlint
                    LogActionType.REPOST_SYNC -> Icons.Rounded.RepeatOn to AuroraViolet
                    LogActionType.VIDEO_PRIVATE -> Icons.Rounded.Lock to RamadanGold
                    LogActionType.INBOX_DELETE -> Icons.Rounded.DeleteSweep to InboxSkyBlue
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = RoyalSlateBlue.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = log.parsedAction.labelBn, tint = accent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.targetUsername,
                                style = MaterialTheme.typography.titleSmall,
                                color = FrostWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${log.parsedAction.labelBn} • ${formatShortTimestamp(log.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistBlue
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (log.parsedMode == QuotaMode.RAMADAN) {
                                RamadanGold.copy(alpha = 0.16f)
                            } else {
                                ElectricSapphire.copy(alpha = 0.18f)
                            }
                        ) {
                            Text(
                                text = if (log.parsedMode == QuotaMode.RAMADAN) "RAMADAN" else "NORMAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (log.parsedMode == QuotaMode.RAMADAN) RamadanGold else GlowingSkyCyan,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(14.dp)) }
    }
}
