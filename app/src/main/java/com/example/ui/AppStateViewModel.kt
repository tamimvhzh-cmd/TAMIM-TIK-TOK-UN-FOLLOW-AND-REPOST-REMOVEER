package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ConnectedTikTokAccount
import com.example.data.DailyCounters
import com.example.data.FollowingCategory
import com.example.data.FollowingItem
import com.example.data.FollowingStatus
import com.example.data.ItemSource
import com.example.data.LocalAdminConfig
import com.example.data.LocalAppStore
import com.example.data.LogActionType
import com.example.data.LogResultStatus
import com.example.data.ParsedRepostEntry
import com.example.data.ParsedTikTokEntry
import com.example.data.QueueRunnerState
import com.example.data.RepostItem
import com.example.data.RepostQueueState
import com.example.data.RepostStatus
import com.example.data.TikTokImportParser
import com.example.data.TikTokPublicProfileFetcher
import com.example.data.UnfollowLog
import com.example.data.currentDateKey
import com.example.data.currentHourWindowKey
import com.example.data.extractVideoKey
import com.example.data.sanitizeDocId
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WebViewMode {
    CONNECT_FOLLOW,
    CONNECT_REPOST,
    OPEN_TARGET
}

data class ExtractedTikTokProfile(
    val loggedIn: Boolean = false,
    val username: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val totalFollowing: Int = 0,
    val totalReposts: Int = 0,
    val followingItems: List<ParsedTikTokEntry> = emptyList(),
    val repostItems: List<ParsedRepostEntry> = emptyList()
)

class AppStateViewModel(
    private val store: LocalAppStore
) : ViewModel() {

    private var followQueueJob: Job? = null
    private var repostQueueJob: Job? = null

    private val _account = MutableStateFlow(store.loadAccount())
    val account: StateFlow<ConnectedTikTokAccount> = _account.asStateFlow()

    private val _config = MutableStateFlow(store.loadConfig())
    val config: StateFlow<LocalAdminConfig> = _config.asStateFlow()

    private val _counters = MutableStateFlow(store.loadCounters())
    val counters: StateFlow<DailyCounters> = _counters.asStateFlow()

    private val _following = MutableStateFlow(store.loadFollowing())
    val following: StateFlow<List<FollowingItem>> = _following.asStateFlow()

    private val _reposts = MutableStateFlow(store.loadReposts())
    val reposts: StateFlow<List<RepostItem>> = _reposts.asStateFlow()

    private val _logs = MutableStateFlow(store.loadLogs())
    val logs: StateFlow<List<UnfollowLog>> = _logs.asStateFlow()

    private val _inboxProtectedNames = MutableStateFlow(store.loadInboxProtectedNames())
    val inboxProtectedNames: StateFlow<List<String>> = _inboxProtectedNames.asStateFlow()

    private val _followQueue = MutableStateFlow(QueueRunnerState())
    val followQueue: StateFlow<QueueRunnerState> = _followQueue.asStateFlow()

    private val _repostQueue = MutableStateFlow(RepostQueueState())
    val repostQueue: StateFlow<RepostQueueState> = _repostQueue.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _adminUnlocked = MutableStateFlow(false)
    val adminUnlocked: StateFlow<Boolean> = _adminUnlocked.asStateFlow()

    private val _isConnecting = MutableStateFlow(false)
    val isConnecting: StateFlow<Boolean> = _isConnecting.asStateFlow()

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun refreshCountersIfNewDay() {
        val fresh = store.loadCounters()
        if (fresh != _counters.value) {
            _counters.value = fresh
        }
    }

    fun refreshAllFromStore() {
        _account.value = store.loadAccount()
        _config.value = store.loadConfig()
        _counters.value = store.loadCounters()
        _logs.value = store.loadLogs()
        _inboxProtectedNames.value = store.loadInboxProtectedNames()
    }

    fun addInboxProtectedName(raw: String) {
        val cleaned = raw.trim().removePrefix("@").trim()
        if (cleaned.isBlank()) {
            _toastMessage.value = "সঠিক নাম বা ইউজারনেম লিখুন।"
            return
        }
        val current = _inboxProtectedNames.value
        if (current.any { it.equals(cleaned, ignoreCase = true) }) {
            _toastMessage.value = "এই নামটি আগে থেকেই সুরক্ষিত তালিকায় আছে।"
            return
        }
        val updated = (listOf(cleaned) + current).take(150)
        store.saveInboxProtectedNames(updated)
        _inboxProtectedNames.value = updated
        _toastMessage.value = "\"$cleaned\" সুরক্ষিত তালিকায় যোগ হয়েছে।"
    }

    fun removeInboxProtectedName(name: String) {
        val updated = _inboxProtectedNames.value.filterNot { it.equals(name, ignoreCase = true) }
        store.saveInboxProtectedNames(updated)
        _inboxProtectedNames.value = updated
    }

    // --- TikTok Connect & Sync ---

    fun applyExtractedProfile(extracted: ExtractedTikTokProfile, mode: WebViewMode) {
        val current = _account.value
        val cleanHandle = extracted.username.trim().let {
            when {
                it.isBlank() -> current.username
                it.startsWith("@") -> it
                else -> "@$it"
            }
        }
        val effectiveFollowing = maxOf(
            extracted.totalFollowing,
            if (extracted.followingItems.isNotEmpty()) extracted.followingItems.size else 0,
            if (mode == WebViewMode.CONNECT_FOLLOW) extracted.totalFollowing else current.totalFollowing
        )
        val effectiveReposts = maxOf(
            extracted.totalReposts,
            if (extracted.repostItems.isNotEmpty()) extracted.repostItems.size else 0,
            if (mode == WebViewMode.CONNECT_REPOST) extracted.totalReposts else current.totalReposts
        )

        val updatedAccount = ConnectedTikTokAccount(
            connected = true,
            username = cleanHandle.ifBlank { "@tiktok_user" },
            displayName = extracted.displayName.ifBlank { current.displayName.ifBlank { cleanHandle.removePrefix("@") } },
            avatarUrl = extracted.avatarUrl.ifBlank { current.avatarUrl },
            totalFollowing = effectiveFollowing,
            totalReposts = effectiveReposts,
            totalPublicVideos = current.totalPublicVideos,
            lastSyncedAt = System.currentTimeMillis()
        )
        store.saveAccount(updatedAccount)
        _account.value = updatedAccount

        var syncedFollowCount = 0
        if (extracted.followingItems.isNotEmpty()) {
            val existingById = _following.value.associateBy { it.id }.toMutableMap()
            extracted.followingItems.distinctBy { it.username.lowercase() }.forEach { entry ->
                val clean = entry.username.trim().let { if (it.startsWith("@")) it else "@$it" }
                val id = sanitizeDocId(clean.removePrefix("@"))
                val prev = existingById[id]
                existingById[id] = FollowingItem(
                    id = id,
                    username = clean,
                    displayName = entry.displayName.ifBlank { prev?.displayName.orEmpty() },
                    category = prev?.category ?: entry.category.name,
                    whitelisted = prev?.whitelisted ?: false,
                    status = prev?.status ?: FollowingStatus.QUEUED.name,
                    source = ItemSource.WEBVIEW.name
                )
                syncedFollowCount++
            }
            val newList = existingById.values.toList()
            store.saveFollowing(newList)
            _following.value = newList
            if (newList.size > updatedAccount.totalFollowing) {
                val bumped = updatedAccount.copy(totalFollowing = newList.size)
                store.saveAccount(bumped)
                _account.value = bumped
            }
            _logs.value = store.appendLog(
                LogActionType.SYNC,
                "${updatedAccount.username} ($syncedFollowCount following)",
                LogResultStatus.SUCCESS,
                _config.value.activeMode
            )
        }

        var syncedRepostCount = 0
        if (extracted.repostItems.isNotEmpty()) {
            val existingById = _reposts.value.associateBy { it.id }.toMutableMap()
            extracted.repostItems.distinctBy { extractVideoKey(it.videoUrl) }.forEach { entry ->
                val key = extractVideoKey(entry.videoUrl)
                val prev = existingById[key]
                existingById[key] = RepostItem(
                    id = key,
                    videoKey = key,
                    videoUrl = entry.videoUrl.trim(),
                    creatorHandle = entry.creatorHandle.ifBlank { prev?.creatorHandle.orEmpty() },
                    caption = entry.caption.ifBlank { prev?.caption.orEmpty() },
                    whitelisted = prev?.whitelisted ?: false,
                    status = prev?.status ?: RepostStatus.QUEUED.name,
                    source = ItemSource.WEBVIEW.name
                )
                syncedRepostCount++
            }
            val newList = existingById.values.toList()
            store.saveReposts(newList)
            _reposts.value = newList
            if (newList.size > _account.value.totalReposts) {
                val bumped = _account.value.copy(totalReposts = newList.size)
                store.saveAccount(bumped)
                _account.value = bumped
            }
            _logs.value = store.appendLog(
                LogActionType.REPOST_SYNC,
                "Reposts ($syncedRepostCount synced)",
                LogResultStatus.SUCCESS,
                _config.value.activeMode
            )
        }

        _toastMessage.value = when {
            syncedFollowCount > 0 -> "ফলো সিংক সফল: $syncedFollowCount টি পাওয়া গেছে।"
            syncedRepostCount > 0 -> "রিপোস্ট সিংক সফল: $syncedRepostCount টি পাওয়া গেছে।"
            else -> "TikTok অ্যাকাউন্ট কানেক্ট হয়েছে (${updatedAccount.username})"
        }
    }

    fun connectByUsername(rawHandle: String) {
        val cleaned = rawHandle
            .trim()
            .removePrefix("https://www.tiktok.com/")
            .removePrefix("http://www.tiktok.com/")
            .removePrefix("https://tiktok.com/")
            .substringBefore("?")
            .substringBefore("/")
            .removePrefix("@")
            .replace(Regex("[^A-Za-z0-9_.]"), "")
        if (cleaned.isBlank()) {
            _toastMessage.value = "সঠিক TikTok @username লিখুন।"
            return
        }
        if (_isConnecting.value) return
        _isConnecting.value = true
        viewModelScope.launch {
            try {
                val fetched = TikTokPublicProfileFetcher.fetch(cleaned)
                val current = _account.value
                val finalHandle = fetched.username.ifBlank { "@$cleaned" }
                val updated = ConnectedTikTokAccount(
                    connected = true,
                    username = finalHandle,
                    displayName = fetched.displayName.ifBlank { cleaned },
                    avatarUrl = fetched.avatarUrl.ifBlank {
                        if (current.username.equals(finalHandle, ignoreCase = true)) current.avatarUrl else ""
                    },
                    totalFollowing = if (fetched.totalFollowing > 0) {
                        maxOf(fetched.totalFollowing, _following.value.size)
                    } else {
                        maxOf(current.totalFollowing, _following.value.size)
                    },
                    totalReposts = if (fetched.totalReposts > 0) {
                        maxOf(fetched.totalReposts, _reposts.value.size)
                    } else {
                        maxOf(current.totalReposts, _reposts.value.size)
                    },
                    totalPublicVideos = if (fetched.totalPublicVideos > 0) {
                        fetched.totalPublicVideos
                    } else {
                        current.totalPublicVideos
                    },
                    lastSyncedAt = System.currentTimeMillis()
                )
                store.saveAccount(updated)
                _account.value = updated
                _logs.value = store.appendLog(
                    LogActionType.SYNC,
                    updated.username,
                    LogResultStatus.SUCCESS,
                    _config.value.activeMode
                )
                _toastMessage.value = if (fetched.fetchedFromWeb) {
                    "কানেক্ট সফল: ${updated.username}"
                } else {
                    "কানেক্ট হয়েছে: ${updated.username} (পাবলিক ডেটা সীমিত, পেন্সিল আইকন দিয়ে সংখ্যা সেট করতে পারেন)"
                }
            } finally {
                _isConnecting.value = false
            }
        }
    }

    fun syncConnectedProfile() {
        val handle = _account.value.username.trim().removePrefix("@")
        if (handle.isNotBlank() && handle != "tiktok_user") {
            connectByUsername(handle)
        } else {
            _toastMessage.value = "আগে আপনার TikTok @username দিয়ে কানেক্ট করুন।"
        }
    }

    fun updateManualCounts(handle: String, totalFollowing: Int, totalReposts: Int) {
        val current = _account.value
        val cleanHandle = handle.trim().let {
            when {
                it.isBlank() -> current.username.ifBlank { "@tiktok_user" }
                it.startsWith("@") -> it
                else -> "@$it"
            }
        }
        val updated = current.copy(
            connected = true,
            username = cleanHandle,
            totalFollowing = totalFollowing.coerceAtLeast(0),
            totalReposts = totalReposts.coerceAtLeast(0),
            lastSyncedAt = System.currentTimeMillis()
        )
        store.saveAccount(updated)
        _account.value = updated
        _toastMessage.value = "অ্যাকাউন্ট তথ্য আপডেট হয়েছে।"
    }

    fun updateManualPublicVideos(handle: String, totalVideos: Int) {
        val current = _account.value
        val cleanHandle = handle.trim().let {
            when {
                it.isBlank() -> current.username.ifBlank { "@tiktok_user" }
                it.startsWith("@") -> it
                else -> "@$it"
            }
        }
        val updated = current.copy(
            connected = true,
            username = cleanHandle,
            totalPublicVideos = totalVideos.coerceAtLeast(0),
            lastSyncedAt = System.currentTimeMillis()
        )
        store.saveAccount(updated)
        _account.value = updated
        _toastMessage.value = "মোট পাবলিক ভিডিও আপডেট হয়েছে।"
    }

    fun logoutTikTok() {
        followQueueJob?.cancel()
        repostQueueJob?.cancel()
        _followQueue.value = QueueRunnerState()
        _repostQueue.value = RepostQueueState()
        store.clearAccountAndData()
        _account.value = ConnectedTikTokAccount()
        _following.value = emptyList()
        _reposts.value = emptyList()
        _toastMessage.value = "TikTok অ্যাকাউন্ট লগ আউট করা হয়েছে।"
    }

    // --- Follow Clear Queue ---

    fun importFollowingText(raw: String) {
        val entries = TikTokImportParser.parse(raw)
        if (entries.isEmpty()) {
            _toastMessage.value = "ফাইলে কোনো সঠিক TikTok ইউজারনেম পাওয়া যায়নি।"
            return
        }
        val existingById = _following.value.associateBy { it.id }.toMutableMap()
        entries.forEach { entry ->
            val clean = entry.username.trim().let { if (it.startsWith("@")) it else "@$it" }
            val id = sanitizeDocId(clean.removePrefix("@"))
            val prev = existingById[id]
            existingById[id] = FollowingItem(
                id = id,
                username = clean,
                displayName = entry.displayName.ifBlank { prev?.displayName.orEmpty() },
                category = entry.category.name,
                whitelisted = prev?.whitelisted ?: false,
                status = FollowingStatus.QUEUED.name,
                source = ItemSource.IMPORT.name
            )
        }
        val updated = existingById.values.toList()
        store.saveFollowing(updated)
        _following.value = updated
        val acc = _account.value.copy(
            connected = true,
            username = _account.value.username.ifBlank { "@tiktok_user" },
            totalFollowing = maxOf(_account.value.totalFollowing, updated.size)
        )
        store.saveAccount(acc)
        _account.value = acc
        _logs.value = store.appendLog(
            LogActionType.IMPORT,
            "${entries.size} following imported",
            LogResultStatus.SUCCESS,
            _config.value.activeMode
        )
        _toastMessage.value = "${entries.size} টি ফলোয়িং ইমপোর্ট হয়েছে।"
    }

    fun addManualFollow(username: String) {
        val clean = username.trim().let { if (it.startsWith("@")) it else "@$it" }
        if (clean.length < 2) {
            _toastMessage.value = "সঠিক @username লিখুন।"
            return
        }
        val id = sanitizeDocId(clean.removePrefix("@"))
        val item = FollowingItem(
            id = id,
            username = clean,
            status = FollowingStatus.QUEUED.name,
            source = ItemSource.IMPORT.name
        )
        val updated = (listOf(item) + _following.value.filterNot { it.id == id })
        store.saveFollowing(updated)
        _following.value = updated
        val acc = _account.value.copy(totalFollowing = maxOf(_account.value.totalFollowing, updated.size))
        store.saveAccount(acc)
        _account.value = acc
        _toastMessage.value = "$clean ফলো কিউতে যোগ হয়েছে।"
    }

    fun toggleFollowWhitelist(item: FollowingItem) {
        val updated = _following.value.map {
            if (it.id == item.id) it.copy(whitelisted = !it.whitelisted) else it
        }
        store.saveFollowing(updated)
        _following.value = updated
    }

    fun requeueFollow(item: FollowingItem) {
        val updated = _following.value.map {
            if (it.id == item.id) it.copy(status = FollowingStatus.QUEUED.name) else it
        }
        store.saveFollowing(updated)
        _following.value = updated
    }

    fun deleteFollow(item: FollowingItem) {
        val updated = _following.value.filterNot { it.id == item.id }
        store.saveFollowing(updated)
        _following.value = updated
    }

    fun startFollowQueue() {
        refreshCountersIfNewDay()
        val cfg = _config.value
        val cnt = _counters.value
        if (!cfg.queueEnabled) {
            _toastMessage.value = "অ্যাডমিন সাময়িকভাবে ক্লিয়ার কিউ বন্ধ রেখেছেন।"
            return
        }
        val queued = _following.value.filter { !it.whitelisted && it.parsedStatus == FollowingStatus.QUEUED }
        if (queued.isEmpty()) {
            _toastMessage.value = "আগে 'স্ক্যান করুন' অথবা 'ইমপোর্ট' দিয়ে ফলোয়িং লিস্ট আনুন।"
            return
        }
        val dailyLeft = cnt.remainingFollowToday(cfg)
        val hourLeft = cnt.remainingThisHour(cfg)
        if (dailyLeft <= 0) {
            _followQueue.value = QueueRunnerState(
                running = false,
                limitReached = true,
                statusMessageBn = "আজকের ${cfg.activeMode.labelBn} লিমিট (${cfg.activeFollowDailyLimit}) পূর্ণ হয়েছে।"
            )
            return
        }
        if (hourLeft <= 0) {
            _followQueue.value = QueueRunnerState(
                running = false,
                limitReached = true,
                statusMessageBn = "এই ঘণ্টার সেফটি লিমিট (${cfg.maxPerHour}/hr) পূর্ণ হয়েছে।"
            )
            return
        }

        val sessionCap = minOf(queued.size, dailyLeft, hourLeft)
        val first = queued.first()
        followQueueJob?.cancel()
        _followQueue.value = QueueRunnerState(
            running = true,
            paused = false,
            currentTarget = first,
            countdownSeconds = cfg.actionDelaySeconds,
            processedInSession = 0,
            totalInSession = sessionCap,
            statusMessageBn = "প্রস্তুত হচ্ছে: ${first.username}"
        )
        runFollowCountdown(cfg.actionDelaySeconds)
    }

    private fun runFollowCountdown(seconds: Int) {
        followQueueJob?.cancel()
        followQueueJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                if (!_followQueue.value.running) return@launch
                if (_followQueue.value.paused) {
                    delay(400L)
                    continue
                }
                _followQueue.update { it.copy(countdownSeconds = remaining) }
                delay(1000L)
                remaining--
            }
            val target = _followQueue.value.currentTarget?.username.orEmpty()
            _followQueue.update {
                it.copy(
                    countdownSeconds = 0,
                    statusMessageBn = "$target খুলে আনফলো করুন, তারপর 'Unfollowed' চাপুন।"
                )
            }
        }
    }

    fun pauseResumeFollowQueue() {
        if (!_followQueue.value.running) return
        _followQueue.update {
            val paused = !it.paused
            it.copy(
                paused = paused,
                statusMessageBn = if (paused) "কিউ পজ করা হয়েছে" else "কিউ চালু হয়েছে"
            )
        }
    }

    fun cancelFollowQueue() {
        followQueueJob?.cancel()
        _followQueue.value = QueueRunnerState()
    }

    fun confirmFollowOutcome(outcome: FollowingStatus) {
        val state = _followQueue.value
        val target = state.currentTarget ?: return
        val cfg = _config.value
        followQueueJob?.cancel()

        val updatedList = _following.value.map {
            if (it.id == target.id) it.copy(status = outcome.name) else it
        }
        store.saveFollowing(updatedList)
        _following.value = updatedList

        var processed = state.processedInSession
        if (outcome == FollowingStatus.UNFOLLOWED) {
            processed++
            val old = store.loadCounters()
            val nextCnt = DailyCounters(
                dateKey = currentDateKey(),
                followRemovedToday = old.effectiveFollowToday + 1,
                repostRemovedToday = old.effectiveRepostToday,
                hourWindowKey = currentHourWindowKey(),
                hourCount = old.effectiveHourCount + 1
            )
            store.saveCounters(nextCnt)
            _counters.value = nextCnt
            if (_account.value.totalFollowing > 0) {
                val acc = _account.value.copy(totalFollowing = (_account.value.totalFollowing - 1).coerceAtLeast(0))
                store.saveAccount(acc)
                _account.value = acc
            }
            _logs.value = store.appendLog(LogActionType.UNFOLLOW, target.username, LogResultStatus.SUCCESS, cfg.activeMode)
        } else {
            _logs.value = store.appendLog(LogActionType.SKIP, target.username, LogResultStatus.SKIPPED, cfg.activeMode)
        }

        val nextTarget = updatedList.firstOrNull { !it.whitelisted && it.parsedStatus == FollowingStatus.QUEUED }
        val dailyLeft = _counters.value.remainingFollowToday(cfg)
        val hourLeft = _counters.value.remainingThisHour(cfg)
        if (nextTarget == null || processed >= state.totalInSession || dailyLeft <= 0 || hourLeft <= 0 || !cfg.queueEnabled) {
            _followQueue.value = QueueRunnerState(
                running = false,
                processedInSession = processed,
                totalInSession = state.totalInSession,
                limitReached = (dailyLeft <= 0 || hourLeft <= 0) && nextTarget != null,
                statusMessageBn = if (dailyLeft <= 0 || hourLeft <= 0) {
                    "আজকের সেফটি লিমিট পূর্ণ হয়েছে!"
                } else {
                    "সম্পন্ন! $processed টি আনফলো হয়েছে।"
                }
            )
            return
        }

        _followQueue.value = state.copy(
            running = true,
            paused = false,
            currentTarget = nextTarget,
            countdownSeconds = cfg.actionDelaySeconds,
            processedInSession = processed,
            statusMessageBn = "কুলডাউন: ${nextTarget.username}"
        )
        runFollowCountdown(cfg.actionDelaySeconds)
    }

    // --- Repost Clear Queue ---

    fun importRepostsText(raw: String) {
        val entries = TikTokImportParser.parseReposts(raw)
        if (entries.isEmpty()) {
            _toastMessage.value = "ফাইলে কোনো সঠিক TikTok ভিডিও লিংক পাওয়া যায়নি।"
            return
        }
        val existingById = _reposts.value.associateBy { it.id }.toMutableMap()
        entries.forEach { entry ->
            val key = extractVideoKey(entry.videoUrl)
            val prev = existingById[key]
            existingById[key] = RepostItem(
                id = key,
                videoKey = key,
                videoUrl = entry.videoUrl.trim(),
                creatorHandle = entry.creatorHandle.ifBlank { prev?.creatorHandle.orEmpty() },
                caption = entry.caption.ifBlank { prev?.caption.orEmpty() },
                whitelisted = prev?.whitelisted ?: false,
                status = RepostStatus.QUEUED.name,
                source = ItemSource.IMPORT.name
            )
        }
        val updated = existingById.values.toList()
        store.saveReposts(updated)
        _reposts.value = updated
        val acc = _account.value.copy(
            connected = true,
            username = _account.value.username.ifBlank { "@tiktok_user" },
            totalReposts = maxOf(_account.value.totalReposts, updated.size)
        )
        store.saveAccount(acc)
        _account.value = acc
        _logs.value = store.appendLog(
            LogActionType.REPOST_SYNC,
            "${entries.size} reposts imported",
            LogResultStatus.SUCCESS,
            _config.value.activeMode
        )
        _toastMessage.value = "${entries.size} টি রিপোস্ট লিংক ইমপোর্ট হয়েছে।"
    }

    fun addManualRepost(url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.length < 10 || !cleanUrl.contains("tiktok.com", ignoreCase = true)) {
            _toastMessage.value = "সঠিক TikTok ভিডিও লিংক দিন।"
            return
        }
        val key = extractVideoKey(cleanUrl)
        val creator = Regex("(@[A-Za-z0-9_.]+)").find(cleanUrl)?.groupValues?.get(1).orEmpty()
        val item = RepostItem(
            id = key,
            videoKey = key,
            videoUrl = cleanUrl,
            creatorHandle = creator,
            status = RepostStatus.QUEUED.name,
            source = ItemSource.IMPORT.name
        )
        val updated = listOf(item) + _reposts.value.filterNot { it.id == key }
        store.saveReposts(updated)
        _reposts.value = updated
        val acc = _account.value.copy(totalReposts = maxOf(_account.value.totalReposts, updated.size))
        store.saveAccount(acc)
        _account.value = acc
        _toastMessage.value = "রিপোস্ট ভিডিও কিউতে যোগ হয়েছে।"
    }

    fun toggleRepostWhitelist(item: RepostItem) {
        val updated = _reposts.value.map {
            if (it.id == item.id) it.copy(whitelisted = !it.whitelisted) else it
        }
        store.saveReposts(updated)
        _reposts.value = updated
    }

    fun requeueRepost(item: RepostItem) {
        val updated = _reposts.value.map {
            if (it.id == item.id) it.copy(status = RepostStatus.QUEUED.name) else it
        }
        store.saveReposts(updated)
        _reposts.value = updated
    }

    fun deleteRepost(item: RepostItem) {
        val updated = _reposts.value.filterNot { it.id == item.id }
        store.saveReposts(updated)
        _reposts.value = updated
    }

    fun startRepostQueue() {
        refreshCountersIfNewDay()
        val cfg = _config.value
        val cnt = _counters.value
        if (!cfg.queueEnabled) {
            _toastMessage.value = "অ্যাডমিন সাময়িকভাবে ক্লিয়ার কিউ বন্ধ রেখেছেন।"
            return
        }
        val queued = _reposts.value.filter { !it.whitelisted && it.parsedStatus == RepostStatus.QUEUED }
        if (queued.isEmpty()) {
            _toastMessage.value = "আগে 'স্ক্যান করুন' অথবা 'ইমপোর্ট' দিয়ে রিপোস্ট লিস্ট আনুন।"
            return
        }
        val dailyLeft = cnt.remainingRepostToday(cfg)
        val hourLeft = cnt.remainingThisHour(cfg)
        if (dailyLeft <= 0) {
            _repostQueue.value = RepostQueueState(
                running = false,
                limitReached = true,
                statusMessageBn = "আজকের রিপোস্ট লিমিট (${cfg.repostDailyLimit}/দিন) পূর্ণ হয়েছে।"
            )
            return
        }
        if (hourLeft <= 0) {
            _repostQueue.value = RepostQueueState(
                running = false,
                limitReached = true,
                statusMessageBn = "এই ঘণ্টার সেফটি লিমিট (${cfg.maxPerHour}/hr) পূর্ণ হয়েছে।"
            )
            return
        }

        val sessionCap = minOf(queued.size, dailyLeft, hourLeft)
        val first = queued.first()
        repostQueueJob?.cancel()
        _repostQueue.value = RepostQueueState(
            running = true,
            paused = false,
            currentTarget = first,
            countdownSeconds = cfg.actionDelaySeconds,
            processedInSession = 0,
            totalInSession = sessionCap,
            statusMessageBn = "প্রস্তুত হচ্ছে: ${first.shortLabel}"
        )
        runRepostCountdown(cfg.actionDelaySeconds)
    }

    private fun runRepostCountdown(seconds: Int) {
        repostQueueJob?.cancel()
        repostQueueJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                if (!_repostQueue.value.running) return@launch
                if (_repostQueue.value.paused) {
                    delay(400L)
                    continue
                }
                _repostQueue.update { it.copy(countdownSeconds = remaining) }
                delay(1000L)
                remaining--
            }
            _repostQueue.update {
                it.copy(
                    countdownSeconds = 0,
                    statusMessageBn = "ভিডিও খুলে রিপোস্ট তুলে নিন, তারপর 'Removed' চাপুন।"
                )
            }
        }
    }

    fun pauseResumeRepostQueue() {
        if (!_repostQueue.value.running) return
        _repostQueue.update {
            val paused = !it.paused
            it.copy(
                paused = paused,
                statusMessageBn = if (paused) "কিউ পজ করা হয়েছে" else "কিউ চালু হয়েছে"
            )
        }
    }

    fun cancelRepostQueue() {
        repostQueueJob?.cancel()
        _repostQueue.value = RepostQueueState()
    }

    fun confirmRepostOutcome(outcome: RepostStatus) {
        val state = _repostQueue.value
        val target = state.currentTarget ?: return
        val cfg = _config.value
        repostQueueJob?.cancel()

        val updatedList = _reposts.value.map {
            if (it.id == target.id) it.copy(status = outcome.name) else it
        }
        store.saveReposts(updatedList)
        _reposts.value = updatedList

        var processed = state.processedInSession
        if (outcome == RepostStatus.REMOVED) {
            processed++
            val old = store.loadCounters()
            val nextCnt = DailyCounters(
                dateKey = currentDateKey(),
                followRemovedToday = old.effectiveFollowToday,
                repostRemovedToday = old.effectiveRepostToday + 1,
                hourWindowKey = currentHourWindowKey(),
                hourCount = old.effectiveHourCount + 1
            )
            store.saveCounters(nextCnt)
            _counters.value = nextCnt
            if (_account.value.totalReposts > 0) {
                val acc = _account.value.copy(totalReposts = (_account.value.totalReposts - 1).coerceAtLeast(0))
                store.saveAccount(acc)
                _account.value = acc
            }
            _logs.value = store.appendLog(LogActionType.REPOST_REMOVE, target.shortLabel, LogResultStatus.SUCCESS, cfg.activeMode)
        } else {
            _logs.value = store.appendLog(LogActionType.SKIP, target.shortLabel, LogResultStatus.SKIPPED, cfg.activeMode)
        }

        val nextTarget = updatedList.firstOrNull { !it.whitelisted && it.parsedStatus == RepostStatus.QUEUED }
        val dailyLeft = _counters.value.remainingRepostToday(cfg)
        val hourLeft = _counters.value.remainingThisHour(cfg)
        if (nextTarget == null || processed >= state.totalInSession || dailyLeft <= 0 || hourLeft <= 0 || !cfg.queueEnabled) {
            _repostQueue.value = RepostQueueState(
                running = false,
                processedInSession = processed,
                totalInSession = state.totalInSession,
                limitReached = (dailyLeft <= 0 || hourLeft <= 0) && nextTarget != null,
                statusMessageBn = if (dailyLeft <= 0 || hourLeft <= 0) {
                    "আজকের রিপোস্ট লিমিট পূর্ণ হয়েছে!"
                } else {
                    "সম্পন্ন! $processed টি রিপোস্ট ক্লিয়ার হয়েছে।"
                }
            )
            return
        }

        _repostQueue.value = state.copy(
            running = true,
            paused = false,
            currentTarget = nextTarget,
            countdownSeconds = cfg.actionDelaySeconds,
            processedInSession = processed,
            statusMessageBn = "কুলডাউন: ${nextTarget.shortLabel}"
        )
        runRepostCountdown(cfg.actionDelaySeconds)
    }

    // --- Admin Controls ---

    fun tryUnlockAdmin(pin: String): Boolean {
        val ok = store.verifyAdminPin(pin)
        if (ok) {
            _adminUnlocked.value = true
            _toastMessage.value = "অ্যাডমিন প্যানেল আনলক হয়েছে!"
        }
        return ok
    }

    fun lockAdmin() {
        _adminUnlocked.value = false
    }

    fun saveAdminConfig(next: LocalAdminConfig) {
        store.saveConfig(next)
        _config.value = next
        _toastMessage.value = "অ্যাডমিন সেটিংস সংরক্ষিত হয়েছে!"
    }

    fun resetTodayCounters() {
        val reset = DailyCounters(
            dateKey = currentDateKey(),
            followRemovedToday = 0,
            repostRemovedToday = 0,
            privateVideoToday = 0,
            inboxDeleteToday = 0,
            hourWindowKey = currentHourWindowKey(),
            hourCount = 0
        )
        store.saveCounters(reset)
        _counters.value = reset
        _toastMessage.value = "আজকের কাউন্টার রিসেট হয়েছে।"
    }

    fun changeAdminPin(newPin: String) {
        if (newPin.trim().length < 4) {
            _toastMessage.value = "পাসওয়ার্ড কমপক্ষে ৪ সংখ্যার দিন।"
            return
        }
        store.updateAdminPin(newPin)
        _toastMessage.value = "নতুন অ্যাডমিন পাসওয়ার্ড সেভ হয়েছে।"
    }

    override fun onCleared() {
        followQueueJob?.cancel()
        repostQueueJob?.cancel()
        super.onCleared()
    }
}
