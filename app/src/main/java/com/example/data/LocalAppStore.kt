package com.example.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class ConnectedTikTokAccount(
    val connected: Boolean = false,
    val username: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val totalFollowing: Int = 0,
    val totalReposts: Int = 0,
    val totalPublicVideos: Int = 0,
    val lastSyncedAt: Long = 0L
)

data class LocalAdminConfig(
    val normalDailyLimit: Int = 5000,
    val ramadanDailyLimit: Int = 20,
    val ramadanModeEnabled: Boolean = false,
    val repostDailyLimit: Int = 500,
    val privateVideoDailyLimit: Int = 5000,
    val inboxDeleteDailyLimit: Int = 1000,
    val maxPerHour: Int = 5000,
    val actionDelaySeconds: Int = 10,
    val autoActionDelayMs: Int = 165,
    val queueEnabled: Boolean = true,
    val noticeBn: String = "নিরাপদ লিমিট মেনে ধীরে ধীরে ফলো ও রিপোস্ট ক্লিয়ার করুন।"
) {
    val activeMode: QuotaMode
        get() = if (ramadanModeEnabled) QuotaMode.RAMADAN else QuotaMode.NORMAL

    val activeFollowDailyLimit: Int
        get() = (if (ramadanModeEnabled) ramadanDailyLimit else normalDailyLimit).coerceAtLeast(1)
}

data class DailyCounters(
    val dateKey: String = currentDateKey(),
    val followRemovedToday: Int = 0,
    val repostRemovedToday: Int = 0,
    val privateVideoToday: Int = 0,
    val inboxDeleteToday: Int = 0,
    val hourWindowKey: String = currentHourWindowKey(),
    val hourCount: Int = 0
) {
    val effectiveFollowToday: Int
        get() = if (dateKey == currentDateKey()) followRemovedToday else 0

    val effectiveRepostToday: Int
        get() = if (dateKey == currentDateKey()) repostRemovedToday else 0

    val effectivePrivateVideoToday: Int
        get() = if (dateKey == currentDateKey()) privateVideoToday else 0

    val effectiveInboxDeleteToday: Int
        get() = if (dateKey == currentDateKey()) inboxDeleteToday else 0

    val effectiveHourCount: Int
        get() = if (hourWindowKey == currentHourWindowKey()) hourCount else 0

    fun remainingFollowToday(config: LocalAdminConfig): Int =
        (config.activeFollowDailyLimit - effectiveFollowToday).coerceAtLeast(0)

    fun remainingRepostToday(config: LocalAdminConfig): Int =
        (config.repostDailyLimit - effectiveRepostToday).coerceAtLeast(0)

    fun remainingPrivateVideoToday(config: LocalAdminConfig): Int =
        (config.privateVideoDailyLimit - effectivePrivateVideoToday).coerceAtLeast(0)

    fun remainingInboxDeleteToday(config: LocalAdminConfig): Int =
        (config.inboxDeleteDailyLimit - effectiveInboxDeleteToday).coerceAtLeast(0)

    fun remainingThisHour(config: LocalAdminConfig): Int =
        (config.maxPerHour - effectiveHourCount).coerceAtLeast(0)
}

class LocalAppStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        if (!prefs.contains(KEY_ADMIN_PIN_HASH)) {
            prefs.edit().putString(KEY_ADMIN_PIN_HASH, DEFAULT_ADMIN_PIN_HASH).apply()
        }
        if (prefs.getInt(KEY_CFG_VERSION, 1) < CURRENT_CFG_VERSION) {
            prefs.edit()
                .putInt(KEY_CFG_NORMAL, 5000)
                .putInt(KEY_CFG_HOURLY, 5000)
                .putInt(KEY_CFG_REPOST, 500)
                .putInt(KEY_CFG_AUTO_DELAY_MS, 165)
                .putInt(KEY_CFG_VERSION, CURRENT_CFG_VERSION)
                .apply()
        }
    }

    fun loadAccount(): ConnectedTikTokAccount = ConnectedTikTokAccount(
        connected = prefs.getBoolean(KEY_TT_CONNECTED, false),
        username = prefs.getString(KEY_TT_USERNAME, "").orEmpty(),
        displayName = prefs.getString(KEY_TT_DISPLAY_NAME, "").orEmpty(),
        avatarUrl = prefs.getString(KEY_TT_AVATAR, "").orEmpty(),
        totalFollowing = prefs.getInt(KEY_TT_TOTAL_FOLLOWING, 0).coerceAtLeast(0),
        totalReposts = prefs.getInt(KEY_TT_TOTAL_REPOSTS, 0).coerceAtLeast(0),
        totalPublicVideos = prefs.getInt(KEY_TT_TOTAL_VIDEOS, 0).coerceAtLeast(0),
        lastSyncedAt = prefs.getLong(KEY_TT_LAST_SYNC, 0L)
    )

    fun saveAccount(account: ConnectedTikTokAccount) {
        prefs.edit()
            .putBoolean(KEY_TT_CONNECTED, account.connected)
            .putString(KEY_TT_USERNAME, account.username.take(64))
            .putString(KEY_TT_DISPLAY_NAME, account.displayName.take(80))
            .putString(KEY_TT_AVATAR, account.avatarUrl.take(500))
            .putInt(KEY_TT_TOTAL_FOLLOWING, account.totalFollowing.coerceAtLeast(0))
            .putInt(KEY_TT_TOTAL_REPOSTS, account.totalReposts.coerceAtLeast(0))
            .putInt(KEY_TT_TOTAL_VIDEOS, account.totalPublicVideos.coerceAtLeast(0))
            .putLong(KEY_TT_LAST_SYNC, account.lastSyncedAt)
            .apply()
    }

    fun clearAccountAndData() {
        prefs.edit()
            .putBoolean(KEY_TT_CONNECTED, false)
            .putString(KEY_TT_USERNAME, "")
            .putString(KEY_TT_DISPLAY_NAME, "")
            .putString(KEY_TT_AVATAR, "")
            .putInt(KEY_TT_TOTAL_FOLLOWING, 0)
            .putInt(KEY_TT_TOTAL_REPOSTS, 0)
            .putInt(KEY_TT_TOTAL_VIDEOS, 0)
            .putLong(KEY_TT_LAST_SYNC, 0L)
            .remove(KEY_FOLLOWING_LIST)
            .remove(KEY_REPOST_LIST)
            .apply()
    }

    fun loadConfig(): LocalAdminConfig = LocalAdminConfig(
        normalDailyLimit = prefs.getInt(KEY_CFG_NORMAL, 5000).coerceIn(1, 100000),
        ramadanDailyLimit = prefs.getInt(KEY_CFG_RAMADAN, 20).coerceIn(1, 100000),
        ramadanModeEnabled = prefs.getBoolean(KEY_CFG_RAMADAN_ON, false),
        repostDailyLimit = prefs.getInt(KEY_CFG_REPOST, 500).coerceIn(1, 100000),
        privateVideoDailyLimit = prefs.getInt(KEY_CFG_PRIVATE_LIMIT, 5000).coerceIn(1, 100000),
        inboxDeleteDailyLimit = prefs.getInt(KEY_CFG_INBOX_LIMIT, 1000).coerceIn(1, 100000),
        maxPerHour = prefs.getInt(KEY_CFG_HOURLY, 5000).coerceIn(1, 100000),
        actionDelaySeconds = prefs.getInt(KEY_CFG_DELAY, 10).coerceIn(1, 300),
        autoActionDelayMs = prefs.getInt(KEY_CFG_AUTO_DELAY_MS, 165).coerceIn(10, 60000),
        queueEnabled = prefs.getBoolean(KEY_CFG_QUEUE_ON, true),
        noticeBn = prefs.getString(
            KEY_CFG_NOTICE,
            "নিরাপদ লিমিট মেনে ধীরে ধীরে ফলো ও রিপোস্ট ক্লিয়ার করুন।"
        ).orEmpty()
    )

    fun saveConfig(config: LocalAdminConfig) {
        prefs.edit()
            .putInt(KEY_CFG_NORMAL, config.normalDailyLimit.coerceIn(1, 100000))
            .putInt(KEY_CFG_RAMADAN, config.ramadanDailyLimit.coerceIn(1, 100000))
            .putBoolean(KEY_CFG_RAMADAN_ON, config.ramadanModeEnabled)
            .putInt(KEY_CFG_REPOST, config.repostDailyLimit.coerceIn(1, 100000))
            .putInt(KEY_CFG_PRIVATE_LIMIT, config.privateVideoDailyLimit.coerceIn(1, 100000))
            .putInt(KEY_CFG_INBOX_LIMIT, config.inboxDeleteDailyLimit.coerceIn(1, 100000))
            .putInt(KEY_CFG_HOURLY, config.maxPerHour.coerceIn(1, 100000))
            .putInt(KEY_CFG_DELAY, config.actionDelaySeconds.coerceIn(1, 300))
            .putInt(KEY_CFG_AUTO_DELAY_MS, config.autoActionDelayMs.coerceIn(10, 60000))
            .putBoolean(KEY_CFG_QUEUE_ON, config.queueEnabled)
            .putString(KEY_CFG_NOTICE, config.noticeBn.take(300))
            .putInt(KEY_CFG_VERSION, CURRENT_CFG_VERSION)
            .apply()
    }

    fun verifyAdminPin(pin: String): Boolean {
        val storedHash = prefs.getString(KEY_ADMIN_PIN_HASH, DEFAULT_ADMIN_PIN_HASH) ?: DEFAULT_ADMIN_PIN_HASH
        return sha256(pin.trim()) == storedHash
    }

    fun updateAdminPin(newPin: String) {
        val trimmed = newPin.trim()
        if (trimmed.length >= 4) {
            prefs.edit().putString(KEY_ADMIN_PIN_HASH, sha256(trimmed)).apply()
        }
    }

    fun loadCounters(): DailyCounters {
        val today = currentDateKey()
        val hour = currentHourWindowKey()
        val storedDate = prefs.getString(KEY_CNT_DATE, today).orEmpty()
        val storedHour = prefs.getString(KEY_CNT_HOUR_KEY, hour).orEmpty()
        val follow = if (storedDate == today) prefs.getInt(KEY_CNT_FOLLOW, 0) else 0
        val repost = if (storedDate == today) prefs.getInt(KEY_CNT_REPOST, 0) else 0
        val priv = if (storedDate == today) prefs.getInt(KEY_CNT_PRIVATE, 0) else 0
        val inbox = if (storedDate == today) prefs.getInt(KEY_CNT_INBOX, 0) else 0
        val hourCount = if (storedHour == hour) prefs.getInt(KEY_CNT_HOUR_COUNT, 0) else 0
        return DailyCounters(
            dateKey = today,
            followRemovedToday = follow,
            repostRemovedToday = repost,
            privateVideoToday = priv,
            inboxDeleteToday = inbox,
            hourWindowKey = hour,
            hourCount = hourCount
        )
    }

    fun saveCounters(counters: DailyCounters) {
        prefs.edit()
            .putString(KEY_CNT_DATE, counters.dateKey)
            .putInt(KEY_CNT_FOLLOW, counters.followRemovedToday.coerceAtLeast(0))
            .putInt(KEY_CNT_REPOST, counters.repostRemovedToday.coerceAtLeast(0))
            .putInt(KEY_CNT_PRIVATE, counters.privateVideoToday.coerceAtLeast(0))
            .putInt(KEY_CNT_INBOX, counters.inboxDeleteToday.coerceAtLeast(0))
            .putString(KEY_CNT_HOUR_KEY, counters.hourWindowKey)
            .putInt(KEY_CNT_HOUR_COUNT, counters.hourCount.coerceAtLeast(0))
            .apply()
    }

    fun loadInboxProtectedNames(): List<String> {
        val raw = prefs.getString(KEY_INBOX_PROTECTED, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotBlank()) add(v)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveInboxProtectedNames(names: List<String>) {
        val arr = JSONArray()
        names.map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(150)
            .forEach { arr.put(it.take(64)) }
        prefs.edit().putString(KEY_INBOX_PROTECTED, arr.toString()).apply()
    }

    fun loadFollowing(): List<FollowingItem> {
        val raw = prefs.getString(KEY_FOLLOWING_LIST, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { continue }
                    add(
                        FollowingItem(
                            id = id,
                            username = obj.optString("u"),
                            displayName = obj.optString("n"),
                            category = obj.optString("c", FollowingCategory.GENERAL.name),
                            whitelisted = obj.optBoolean("w", false),
                            status = obj.optString("s", FollowingStatus.QUEUED.name),
                            source = obj.optString("src", ItemSource.WEBVIEW.name)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveFollowing(items: List<FollowingItem>) {
        val arr = JSONArray()
        items.take(300).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("u", item.username)
                    put("n", item.displayName)
                    put("c", item.category)
                    put("w", item.whitelisted)
                    put("s", item.status)
                    put("src", item.source)
                }
            )
        }
        prefs.edit().putString(KEY_FOLLOWING_LIST, arr.toString()).apply()
    }

    fun loadReposts(): List<RepostItem> {
        val raw = prefs.getString(KEY_REPOST_LIST, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { continue }
                    add(
                        RepostItem(
                            id = id,
                            videoKey = obj.optString("k", id),
                            videoUrl = obj.optString("url"),
                            creatorHandle = obj.optString("h"),
                            caption = obj.optString("cap"),
                            whitelisted = obj.optBoolean("w", false),
                            status = obj.optString("s", RepostStatus.QUEUED.name),
                            source = obj.optString("src", ItemSource.WEBVIEW.name)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveReposts(items: List<RepostItem>) {
        val arr = JSONArray()
        items.take(300).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("k", item.videoKey)
                    put("url", item.videoUrl)
                    put("h", item.creatorHandle)
                    put("cap", item.caption)
                    put("w", item.whitelisted)
                    put("s", item.status)
                    put("src", item.source)
                }
            )
        }
        prefs.edit().putString(KEY_REPOST_LIST, arr.toString()).apply()
    }

    fun loadLogs(): List<UnfollowLog> {
        val raw = prefs.getString(KEY_LOGS_LIST, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { continue }
                    add(
                        UnfollowLog(
                            id = id,
                            actionType = obj.optString("a", LogActionType.UNFOLLOW.name),
                            targetUsername = obj.optString("t"),
                            resultStatus = obj.optString("r", LogResultStatus.SUCCESS.name),
                            modeUsed = obj.optString("m", QuotaMode.NORMAL.name)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun appendLog(action: LogActionType, target: String, status: LogResultStatus, mode: QuotaMode): List<UnfollowLog> {
        val newEntry = UnfollowLog(
            id = "log_${System.currentTimeMillis()}_${target.hashCode()}",
            actionType = action.name,
            targetUsername = target.take(100),
            resultStatus = status.name,
            modeUsed = mode.name
        )
        val updated = (listOf(newEntry) + loadLogs()).take(80)
        val arr = JSONArray()
        updated.forEach { log ->
            arr.put(
                JSONObject().apply {
                    put("id", log.id)
                    put("a", log.actionType)
                    put("t", log.targetUsername)
                    put("r", log.resultStatus)
                    put("m", log.modeUsed)
                }
            )
        }
        prefs.edit().putString(KEY_LOGS_LIST, arr.toString()).apply()
        return updated
    }

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val PREFS_NAME = "tamim_tt_rmv_store"
        // SHA-256 digest of the default admin PIN requested by the app owner
        private const val DEFAULT_ADMIN_PIN_HASH =
            "de9c985b04df0c6fa11ecd0acec8925ebaba4f36e1e74a2fc21d42bd7d82a8a5"

        private const val KEY_ADMIN_PIN_HASH = "admin_pin_hash"
        private const val KEY_TT_CONNECTED = "tt_connected"
        private const val KEY_TT_USERNAME = "tt_username"
        private const val KEY_TT_DISPLAY_NAME = "tt_display_name"
        private const val KEY_TT_AVATAR = "tt_avatar"
        private const val KEY_TT_TOTAL_FOLLOWING = "tt_total_following"
        private const val KEY_TT_TOTAL_REPOSTS = "tt_total_reposts"
        private const val KEY_TT_TOTAL_VIDEOS = "tt_total_videos"
        private const val KEY_TT_LAST_SYNC = "tt_last_sync"

        private const val CURRENT_CFG_VERSION = 5
        private const val KEY_CFG_VERSION = "cfg_version"
        private const val KEY_CFG_NORMAL = "cfg_normal"
        private const val KEY_CFG_RAMADAN = "cfg_ramadan"
        private const val KEY_CFG_RAMADAN_ON = "cfg_ramadan_on"
        private const val KEY_CFG_REPOST = "cfg_repost"
        private const val KEY_CFG_PRIVATE_LIMIT = "cfg_private_limit"
        private const val KEY_CFG_INBOX_LIMIT = "cfg_inbox_limit"
        private const val KEY_CFG_HOURLY = "cfg_hourly"
        private const val KEY_CFG_DELAY = "cfg_delay"
        private const val KEY_CFG_AUTO_DELAY_MS = "cfg_auto_delay_ms"
        private const val KEY_CFG_QUEUE_ON = "cfg_queue_on"
        private const val KEY_CFG_NOTICE = "cfg_notice"

        private const val KEY_CNT_DATE = "cnt_date"
        private const val KEY_CNT_FOLLOW = "cnt_follow"
        private const val KEY_CNT_REPOST = "cnt_repost"
        private const val KEY_CNT_PRIVATE = "cnt_private"
        private const val KEY_CNT_INBOX = "cnt_inbox"
        private const val KEY_CNT_HOUR_KEY = "cnt_hour_key"
        private const val KEY_CNT_HOUR_COUNT = "cnt_hour_count"

        private const val KEY_INBOX_PROTECTED = "inbox_protected_names"
        private const val KEY_FOLLOWING_LIST = "following_list"
        private const val KEY_REPOST_LIST = "repost_list"
        private const val KEY_LOGS_LIST = "logs_list"
    }
}
