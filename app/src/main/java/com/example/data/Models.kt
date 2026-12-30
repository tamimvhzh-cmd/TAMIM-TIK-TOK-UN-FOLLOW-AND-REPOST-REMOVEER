package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole { USER, ADMIN }

enum class FollowingCategory(val labelBn: String, val labelEn: String) {
    NON_MUTUAL("নন-মিউচুয়াল", "Non-Mutual"),
    MUTUAL("মিউচুয়াল", "Mutual"),
    CREATOR("ক্রিয়েটর", "Creator"),
    INACTIVE("ইনঅ্যাক্টিভ", "Inactive"),
    GENERAL("সাধারণ", "General")
}

enum class FollowingStatus(val labelBn: String, val labelEn: String) {
    QUEUED("কিউতে আছে", "Queued"),
    UNFOLLOWED("আনফলো হয়েছে", "Unfollowed"),
    SKIPPED("বাদ দেওয়া", "Skipped")
}

enum class RepostStatus(val labelBn: String, val labelEn: String) {
    QUEUED("ক্লিয়ার কিউতে", "Queued"),
    REMOVED("রিপোস্ট রিমুভড", "Removed"),
    SKIPPED("বাদ দেওয়া", "Skipped")
}

enum class ItemSource { WEBVIEW, IMPORT }

enum class LogActionType(val labelBn: String) {
    UNFOLLOW("আনফলো"),
    SKIP("স্কিপ"),
    SYNC("সিংক"),
    IMPORT("ইমপোর্ট"),
    PAUSE("পজ"),
    REPOST_REMOVE("রিপোস্ট রিমুভ"),
    REPOST_SYNC("রিপোস্ট সিংক"),
    VIDEO_PRIVATE("ভিডিও প্রাইভেট"),
    INBOX_DELETE("ইনবক্স ডিলিট")
}

enum class LogResultStatus { SUCCESS, SKIPPED, PAUSED, LIMIT_REACHED }

enum class QuotaMode(val labelBn: String, val labelEn: String) {
    NORMAL("সাধারণ দিন", "Normal Day"),
    RAMADAN("রমজান মোড", "Ramadan Mode")
}

@Keep
@IgnoreExtraProperties
data class AppConfig(
    val normalDailyLimit: Long = 50L,
    val ramadanDailyLimit: Long = 20L,
    val ramadanModeEnabled: Boolean = false,
    val repostDailyLimit: Long = 30L,
    val maxPerHour: Long = 12L,
    val actionDelaySeconds: Long = 10L,
    val queueEnabled: Boolean = true,
    val announcementBn: String = "নিরাপদ দৈনিক লিমিট মেনে ধীরে ধীরে ফলো ও রিপোস্ট ক্লিয়ার করুন।",
    val announcementEn: String = "Stay within safe daily limits for follow and repost cleanup.",
    val updatedBy: String = "system",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val activeMode: QuotaMode
        get() = if (ramadanModeEnabled) QuotaMode.RAMADAN else QuotaMode.NORMAL

    val activeBaseDailyLimit: Int
        get() = (if (ramadanModeEnabled) ramadanDailyLimit else normalDailyLimit).toInt().coerceAtLeast(1)

    val safeRepostDailyLimit: Int
        get() = repostDailyLimit.toInt().coerceIn(1, 500)
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = UserRole.USER.name,
    val tiktokHandle: String = "",
    val tiktokTotalFollowing: Long = 0L,
    val tiktokTotalReposts: Long = 0L,
    val todayDateKey: String = currentDateKey(),
    val todayUnfollowedCount: Long = 0L,
    val todayRepostRemovedCount: Long = 0L,
    val hourWindowKey: String = currentHourWindowKey(),
    val hourWindowCount: Long = 0L,
    val bonusQuota: Long = 0L,
    val suspended: Boolean = false,
    @ServerTimestamp val lastSyncedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val userRole: UserRole
        get() = enumValues<UserRole>().firstOrNull { it.name == role } ?: UserRole.USER

    val effectiveTodayCount: Int
        get() = if (todayDateKey == currentDateKey()) todayUnfollowedCount.toInt() else 0

    val effectiveTodayRepostCount: Int
        get() = if (todayDateKey == currentDateKey()) todayRepostRemovedCount.toInt() else 0

    val effectiveHourCount: Int
        get() = if (hourWindowKey == currentHourWindowKey()) hourWindowCount.toInt() else 0

    fun effectiveDailyLimit(config: AppConfig): Int =
        config.activeBaseDailyLimit + bonusQuota.toInt().coerceAtLeast(0)

    fun remainingToday(config: AppConfig): Int =
        (effectiveDailyLimit(config) - effectiveTodayCount).coerceAtLeast(0)

    fun remainingRepostsToday(config: AppConfig): Int =
        (config.safeRepostDailyLimit - effectiveTodayRepostCount).coerceAtLeast(0)

    fun remainingThisHour(config: AppConfig): Int =
        (config.maxPerHour.toInt() - effectiveHourCount).coerceAtLeast(0)
}

@Keep
@IgnoreExtraProperties
data class FollowingItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val category: String = FollowingCategory.GENERAL.name,
    val whitelisted: Boolean = false,
    val status: String = FollowingStatus.QUEUED.name,
    val source: String = ItemSource.WEBVIEW.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: FollowingCategory
        get() = enumValues<FollowingCategory>().firstOrNull { it.name == category } ?: FollowingCategory.GENERAL

    val parsedStatus: FollowingStatus
        get() = enumValues<FollowingStatus>().firstOrNull { it.name == status } ?: FollowingStatus.QUEUED

    val parsedSource: ItemSource
        get() = enumValues<ItemSource>().firstOrNull { it.name == source } ?: ItemSource.WEBVIEW
}

@Keep
@IgnoreExtraProperties
data class RepostItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoKey: String = "",
    val videoUrl: String = "",
    val creatorHandle: String = "",
    val caption: String = "",
    val whitelisted: Boolean = false,
    val status: String = RepostStatus.QUEUED.name,
    val source: String = ItemSource.WEBVIEW.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: RepostStatus
        get() = enumValues<RepostStatus>().firstOrNull { it.name == status } ?: RepostStatus.QUEUED

    val shortLabel: String
        get() = when {
            caption.isNotBlank() -> caption.take(40)
            creatorHandle.isNotBlank() -> "$creatorHandle • ${videoKey.takeLast(6)}"
            else -> "TikTok Video ${videoKey.takeLast(6)}"
        }
}

@Keep
@IgnoreExtraProperties
data class UnfollowLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actionType: String = LogActionType.UNFOLLOW.name,
    val targetUsername: String = "",
    val resultStatus: String = LogResultStatus.SUCCESS.name,
    val modeUsed: String = QuotaMode.NORMAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedAction: LogActionType
        get() = enumValues<LogActionType>().firstOrNull { it.name == actionType } ?: LogActionType.UNFOLLOW

    val parsedResult: LogResultStatus
        get() = enumValues<LogResultStatus>().firstOrNull { it.name == resultStatus } ?: LogResultStatus.SUCCESS

    val parsedMode: QuotaMode
        get() = enumValues<QuotaMode>().firstOrNull { it.name == modeUsed } ?: QuotaMode.NORMAL
}

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val changeSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class ParsedTikTokEntry(
    val username: String,
    val displayName: String = "",
    val category: FollowingCategory = FollowingCategory.GENERAL
)

data class ParsedRepostEntry(
    val videoUrl: String,
    val creatorHandle: String = "",
    val caption: String = ""
)

data class QueueRunnerState(
    val running: Boolean = false,
    val paused: Boolean = false,
    val currentTarget: FollowingItem? = null,
    val countdownSeconds: Int = 0,
    val processedInSession: Int = 0,
    val totalInSession: Int = 0,
    val statusMessageBn: String = "",
    val statusMessageEn: String = "",
    val limitReached: Boolean = false
)

data class RepostQueueState(
    val running: Boolean = false,
    val paused: Boolean = false,
    val currentTarget: RepostItem? = null,
    val countdownSeconds: Int = 0,
    val processedInSession: Int = 0,
    val totalInSession: Int = 0,
    val statusMessageBn: String = "",
    val limitReached: Boolean = false
)

data class AdminDraftConfig(
    val normalDailyLimit: Int = 50,
    val ramadanDailyLimit: Int = 20,
    val ramadanModeEnabled: Boolean = false,
    val repostDailyLimit: Int = 30,
    val maxPerHour: Int = 12,
    val actionDelaySeconds: Int = 10,
    val queueEnabled: Boolean = true,
    val announcementBn: String = "",
    val announcementEn: String = ""
)

fun currentDateKey(now: Date = Date()): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)

fun currentHourWindowKey(now: Date = Date()): String =
    SimpleDateFormat("yyyy-MM-dd-HH", Locale.US).format(now)

fun formatShortTimestamp(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "Just now"
    return SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(date)
}

fun sanitizeDocId(raw: String): String {
    val cleaned = raw.lowercase(Locale.US)
        .replace(Regex("[^a-z0-9_\\-]"), "_")
        .trim('_')
        .ifEmpty { "item" }
    return cleaned.take(64)
}

fun extractVideoKey(url: String): String {
    val match = Regex("/video/(\\d+)").find(url)
    if (match != null) return "vid_${match.groupValues[1]}"
    return "vid_${sanitizeDocId(url.takeLast(24))}"
}

fun isDesignatedAdminEmail(email: String?, isVerified: Boolean): Boolean =
    isVerified && email.equals("tamimvhzh@gmail.com", ignoreCase = true)
