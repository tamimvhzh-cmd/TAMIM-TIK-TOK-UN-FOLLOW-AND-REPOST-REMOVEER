package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminAuditLog
import com.example.data.AdminDraftConfig
import com.example.data.AppConfig
import com.example.data.FollowingCategory
import com.example.data.FollowingItem
import com.example.data.FollowingStatus
import com.example.data.ItemSource
import com.example.data.LogResultStatus
import com.example.data.ParsedRepostEntry
import com.example.data.ParsedTikTokEntry
import com.example.data.QueueRunnerState
import com.example.data.RepostItem
import com.example.data.RepostQueueState
import com.example.data.RepostStatus
import com.example.data.TikTokImportParser
import com.example.data.UiState
import com.example.data.UniCleanRepository
import com.example.data.UnfollowLog
import com.example.data.UserProfile
import com.example.data.extractFirestoreErrorMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UniCleanViewModel(
    private val userId: String,
    private val repository: UniCleanRepository
) : ViewModel() {

    private var queueJob: Job? = null
    private var repostQueueJob: Job? = null

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _pendingWebViewProfileUrl = MutableStateFlow<String?>(null)
    val pendingWebViewProfileUrl: StateFlow<String?> = _pendingWebViewProfileUrl.asStateFlow()

    private val _queueState = MutableStateFlow(QueueRunnerState())
    val queueState: StateFlow<QueueRunnerState> = _queueState.asStateFlow()

    private val _repostQueueState = MutableStateFlow(RepostQueueState())
    val repostQueueState: StateFlow<RepostQueueState> = _repostQueueState.asStateFlow()

    private val _isAdminSaving = MutableStateFlow(false)
    val isAdminSaving: StateFlow<Boolean> = _isAdminSaving.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    val appConfigState: StateFlow<UiState<AppConfig>> = repository.observeAppConfig()
        .map<AppConfig, UiState<AppConfig>> { UiState.Success(it) }
        .catch { error ->
            handleStreamCatch(error, "কনফিগ লোড করা যায়নি") { emit(it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(userId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            handleStreamCatch(error, "প্রোফাইল লোড করা যায়নি") { emit(it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val followingState: StateFlow<UiState<List<FollowingItem>>> = repository.observeFollowing(userId)
        .map<List<FollowingItem>, UiState<List<FollowingItem>>> { UiState.Success(it) }
        .catch { error ->
            handleStreamCatch(error, "ফলোয়িং তালিকা লোড করা যায়নি") { emit(it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val repostsState: StateFlow<UiState<List<RepostItem>>> = repository.observeReposts(userId)
        .map<List<RepostItem>, UiState<List<RepostItem>>> { UiState.Success(it) }
        .catch { error ->
            handleStreamCatch(error, "রিপোস্ট তালিকা লোড করা যায়নি") { emit(it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val logsState: StateFlow<UiState<List<UnfollowLog>>> = repository.observeLogs(userId)
        .map<List<UnfollowLog>, UiState<List<UnfollowLog>>> { UiState.Success(it) }
        .catch { error ->
            handleStreamCatch(error, "ইতিহাস লোড করা যায়নি") { emit(it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _adminUsersState = MutableStateFlow<UiState<List<UserProfile>>>(UiState.Loading)
    val adminUsersState: StateFlow<UiState<List<UserProfile>>> = _adminUsersState.asStateFlow()

    private val _adminAuditState = MutableStateFlow<UiState<List<AdminAuditLog>>>(UiState.Loading)
    val adminAuditState: StateFlow<UiState<List<AdminAuditLog>>> = _adminAuditState.asStateFlow()

    private var adminListenersStarted = false

    init {
        viewModelScope.launch {
            repository.ensureUserProfileInitialized()
                .onFailure { err ->
                    _toastMessage.value = extractFirestoreErrorMessage(err, "প্রোফাইল তৈরি করা যায়নি")
                }
            if (repository.isCurrentUserAdmin(null)) {
                startAdminListenersIfNeeded()
            }
        }
    }

    fun startAdminListenersIfNeeded() {
        if (adminListenersStarted) return
        adminListenersStarted = true
        viewModelScope.launch {
            repository.observeAllUsersForAdmin()
                .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
                .catch { error ->
                    handleStreamCatch(error, "ইউজার তালিকা লোড করা যায়নি") { emit(it) }
                }
                .collect { _adminUsersState.value = it }
        }
        viewModelScope.launch {
            repository.observeAdminAuditLogs()
                .map<List<AdminAuditLog>, UiState<List<AdminAuditLog>>> { UiState.Success(it) }
                .catch { error ->
                    handleStreamCatch(error, "অডিট লগ লোড করা যায়নি") { emit(it) }
                }
                .collect { _adminAuditState.value = it }
        }
    }

    fun isAdmin(profile: UserProfile?): Boolean = repository.isCurrentUserAdmin(profile)

    fun clearToast() {
        _toastMessage.value = null
    }

    fun clearPendingWebViewUrl() {
        _pendingWebViewProfileUrl.value = null
    }

    fun onWebViewSyncCompleted(
        handle: String,
        reportedTotal: Long,
        entries: List<ParsedTikTokEntry>
    ) {
        val config = (appConfigState.value as? UiState.Success)?.data ?: AppConfig()
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.syncTikTokSnapshot(
                handle = handle,
                reportedTotal = reportedTotal,
                entries = entries,
                source = ItemSource.WEBVIEW,
                modeUsed = config.activeMode
            )
            _isSyncing.value = false
            result.onSuccess { count ->
                _toastMessage.value = if (count > 0) {
                    "TikTok সিংক সফল: $count টি ফলোয়িং বিশ্লেষণ করা হয়েছে।"
                } else {
                    "TikTok প্রোফাইল আপডেট হয়েছে (মোট Following: $reportedTotal)।"
                }
            }.onFailure { err ->
                _toastMessage.value = extractFirestoreErrorMessage(err, "সিংক ব্যর্থ হয়েছে।")
            }
        }
    }

    fun importFromDocumentText(rawText: String) {
        val entries = TikTokImportParser.parse(rawText)
        if (entries.isEmpty()) {
            _toastMessage.value = "ফাইলে কোনো সঠিক TikTok ইউজারনেম পাওয়া যায়নি।"
            return
        }
        val config = (appConfigState.value as? UiState.Success)?.data ?: AppConfig()
        val profile = (userProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.syncTikTokSnapshot(
                handle = profile?.tiktokHandle.orEmpty().ifBlank { "@imported" },
                reportedTotal = maxOf(entries.size.toLong(), profile?.tiktokTotalFollowing ?: 0L),
                entries = entries,
                source = ItemSource.IMPORT,
                modeUsed = config.activeMode
            )
            _isSyncing.value = false
            result.onSuccess { count ->
                _toastMessage.value = "$count টি TikTok ফলোয়িং ইমপোর্ট সম্পন্ন হয়েছে।"
            }.onFailure { err ->
                _toastMessage.value = extractFirestoreErrorMessage(err, "ইমপোর্ট ব্যর্থ হয়েছে।")
            }
        }
    }

    fun addManualHandle(username: String, category: FollowingCategory) {
        viewModelScope.launch {
            repository.addManualHandle(username, category)
                .onSuccess { _toastMessage.value = "$username কিউতে যোগ করা হয়েছে।" }
                .onFailure { err -> _toastMessage.value = extractFirestoreErrorMessage(err, "যোগ করা যায়নি।") }
        }
    }

    fun toggleWhitelist(item: FollowingItem) {
        viewModelScope.launch {
            repository.toggleWhitelist(item)
                .onSuccess {
                    _toastMessage.value = if (!item.whitelisted) {
                        "${item.username} হোয়াইটলিস্টে সুরক্ষিত হয়েছে।"
                    } else {
                        "${item.username} হোয়াইটলিস্ট থেকে সরানো হয়েছে।"
                    }
                }
                .onFailure { err ->
                    _toastMessage.value = extractFirestoreErrorMessage(err, "আপডেট ব্যর্থ হয়েছে।")
                }
        }
    }

    fun requeueItem(item: FollowingItem) {
        viewModelScope.launch {
            repository.markItemRequeued(item)
                .onSuccess { _toastMessage.value = "${item.username} আবার কিউতে রাখা হয়েছে।" }
                .onFailure { err ->
                    _toastMessage.value = extractFirestoreErrorMessage(err, "রি-কিউ ব্যর্থ হয়েছে।")
                }
        }
    }

    fun deleteItem(item: FollowingItem) {
        viewModelScope.launch {
            repository.removeFollowingItem(item.id)
                .onFailure { err ->
                    _toastMessage.value = extractFirestoreErrorMessage(err, "ডিলিট করা যায়নি।")
                }
        }
    }

    /**
     * Guided One-Click Unfollow Queue:
     * Enforces Admin kill-switch, user suspension, Normal/Ramadan daily limit, hourly burst cap,
     * whitelist safety, and live cooldown countdown. Steps the user cleanly through each profile.
     */
    fun startGuidedQueue(autoAdvanceDemoStep: Boolean = false) {
        val config = (appConfigState.value as? UiState.Success)?.data ?: AppConfig()
        val profile = (userProfileState.value as? UiState.Success)?.data
        val allItems = (followingState.value as? UiState.Success)?.data.orEmpty()

        if (!config.queueEnabled) {
            _toastMessage.value = "অ্যাডমিন সাময়িকভাবে আনফলো কিউ বন্ধ রেখেছেন।"
            return
        }
        if (profile?.suspended == true) {
            _toastMessage.value = "আপনার অ্যাকাউন্টটি অ্যাডমিন কর্তৃক স্থগিত করা হয়েছে।"
            return
        }
        val queued = allItems.filter { !it.whitelisted && it.parsedStatus == FollowingStatus.QUEUED }
        if (queued.isEmpty()) {
            _toastMessage.value = "আনফলো করার মতো কোনো আন-হোয়াইটলিস্টেড অ্যাকাউন্ট নেই।"
            return
        }
        val remainingDaily = profile?.remainingToday(config) ?: config.activeBaseDailyLimit
        val remainingHourly = profile?.remainingThisHour(config) ?: config.maxPerHour.toInt()
        if (remainingDaily <= 0) {
            _queueState.value = QueueRunnerState(
                running = false,
                limitReached = true,
                statusMessageBn = "আজকের ${config.activeMode.labelBn} লিমিট শেষ হয়েছে।",
                statusMessageEn = "Daily ${config.activeMode.labelEn} quota reached."
            )
            return
        }
        if (remainingHourly <= 0) {
            _queueState.value = QueueRunnerState(
                running = false,
                limitReached = true,
                statusMessageBn = "এই ঘণ্টার সেফটি লিমিট (${config.maxPerHour}/hr) পূর্ণ হয়েছে।",
                statusMessageEn = "Hourly burst cap (${config.maxPerHour}/hr) reached."
            )
            return
        }

        val sessionCap = minOf(queued.size, remainingDaily, remainingHourly)
        val firstTarget = queued.first()
        queueJob?.cancel()
        _queueState.value = QueueRunnerState(
            running = true,
            paused = false,
            currentTarget = firstTarget,
            countdownSeconds = config.actionDelaySeconds.toInt(),
            processedInSession = 0,
            totalInSession = sessionCap,
            statusMessageBn = "কিউ প্রস্তুত: ${firstTarget.username}",
            statusMessageEn = "Queue active for ${firstTarget.username}"
        )

        queueJob = viewModelScope.launch {
            var remaining = config.actionDelaySeconds.toInt()
            while (remaining > 0) {
                if (!_queueState.value.running) return@launch
                if (_queueState.value.paused) {
                    delay(400L)
                    continue
                }
                _queueState.update { it.copy(countdownSeconds = remaining) }
                delay(1000L)
                remaining--
            }
            _queueState.update {
                it.copy(
                    countdownSeconds = 0,
                    statusMessageBn = "${firstTarget.username} TikTok-এ আনফলো করার জন্য প্রস্তুত।",
                    statusMessageEn = "Ready to unfollow ${firstTarget.username} in TikTok."
                )
            }
            if (autoAdvanceDemoStep) {
                val cleanHandle = firstTarget.username.removePrefix("@")
                _pendingWebViewProfileUrl.value = "https://www.tiktok.com/@$cleanHandle"
            }
        }
    }

    fun pauseOrResumeQueue() {
        val current = _queueState.value
        if (!current.running) return
        _queueState.update {
            val nextPaused = !it.paused
            it.copy(
                paused = nextPaused,
                statusMessageBn = if (nextPaused) "কিউ পজ করা হয়েছে" else "কিউ পুনরায় চালু হয়েছে",
                statusMessageEn = if (nextPaused) "Queue paused" else "Queue resumed"
            )
        }
    }

    fun cancelQueue() {
        queueJob?.cancel()
        _queueState.value = QueueRunnerState()
    }

    fun confirmCurrentTargetOutcome(outcome: FollowingStatus) {
        val currentState = _queueState.value
        val target = currentState.currentTarget ?: return
        val config = (appConfigState.value as? UiState.Success)?.data ?: AppConfig()
        val resultStatus = if (outcome == FollowingStatus.UNFOLLOWED) {
            LogResultStatus.SUCCESS
        } else {
            LogResultStatus.SKIPPED
        }

        queueJob?.cancel()
        viewModelScope.launch {
            val writeResult = repository.recordUnfollowOutcome(
                item = target,
                outcome = outcome,
                resultStatus = resultStatus,
                modeUsed = config.activeMode
            )
            writeResult.onFailure { err ->
                _toastMessage.value = extractFirestoreErrorMessage(err, "লগ সেভ হয়নি।")
                cancelQueue()
                return@launch
            }

            val updatedProcessed = currentState.processedInSession +
                if (outcome == FollowingStatus.UNFOLLOWED) 1 else 0

            val profile = (userProfileState.value as? UiState.Success)?.data
            val latestConfig = (appConfigState.value as? UiState.Success)?.data ?: config
            if (!latestConfig.queueEnabled || profile?.suspended == true) {
                _queueState.value = QueueRunnerState(
                    statusMessageBn = "অ্যাডমিন পলিসি অনুযায়ী কিউ বন্ধ হয়েছে।",
                    statusMessageEn = "Queue stopped by admin policy."
                )
                return@launch
            }

            val allItems = (followingState.value as? UiState.Success)?.data.orEmpty()
            val nextTarget = allItems.firstOrNull {
                it.id != target.id && !it.whitelisted && it.parsedStatus == FollowingStatus.QUEUED
            }

            val dailyLeft = (profile?.remainingToday(latestConfig) ?: 1) -
                if (outcome == FollowingStatus.UNFOLLOWED) 1 else 0
            val hourLeft = (profile?.remainingThisHour(latestConfig) ?: 1) -
                if (outcome == FollowingStatus.UNFOLLOWED) 1 else 0

            if (nextTarget == null || updatedProcessed >= currentState.totalInSession || dailyLeft <= 0 || hourLeft <= 0) {
                _queueState.value = QueueRunnerState(
                    running = false,
                    processedInSession = updatedProcessed,
                    totalInSession = currentState.totalInSession,
                    limitReached = (dailyLeft <= 0 || hourLeft <= 0) && nextTarget != null,
                    statusMessageBn = if (dailyLeft <= 0 || hourLeft <= 0) {
                        "নিরাপদ লিমিট পূর্ণ! আজকের জন্য কিউ থামানো হয়েছে।"
                    } else {
                        "সেশন সম্পন্ন! $updatedProcessed টি আনফলো রেকর্ড হয়েছে।"
                    },
                    statusMessageEn = if (dailyLeft <= 0 || hourLeft <= 0) {
                        "Safety quota reached. Queue paused automatically."
                    } else {
                        "Session complete. $updatedProcessed actions logged."
                    }
                )
                return@launch
            }

            val delaySec = latestConfig.actionDelaySeconds.toInt()
            _queueState.value = currentState.copy(
                running = true,
                paused = false,
                currentTarget = nextTarget,
                countdownSeconds = delaySec,
                processedInSession = updatedProcessed,
                statusMessageBn = "পরবর্তী কুলডাউন: ${nextTarget.username}",
                statusMessageEn = "Cooling down before ${nextTarget.username}"
            )
            queueJob = viewModelScope.launch {
                var remaining = delaySec
                while (remaining > 0) {
                    if (!_queueState.value.running) return@launch
                    if (_queueState.value.paused) {
                        delay(400L)
                        continue
                    }
                    _queueState.update { it.copy(countdownSeconds = remaining) }
                    delay(1000L)
                    remaining--
                }
                _queueState.update {
                    it.copy(
                        countdownSeconds = 0,
                        statusMessageBn = "${nextTarget.username} আনফলো করতে ট্যাপ করুন।",
                        statusMessageEn = "Tap to open ${nextTarget.username} in TikTok."
                    )
                }
            }
        }
    }

    fun openTargetInWebView(item: FollowingItem) {
        val clean = item.username.removePrefix("@").trim()
        if (clean.isNotEmpty()) {
            _pendingWebViewProfileUrl.value = "https://www.tiktok.com/@$clean"
        }
    }

    // --- Repost Remover Actions & Queue ---

    fun onWebViewRepostsSynced(reportedTotal: Long, entries: List<ParsedRepostEntry>) {
        val config = (appConfigState.value as? UiState.Success)?.data ?: AppConfig()
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.syncRepostSnapshot(
                reportedTotal = reportedTotal,
                entries = entries,
                source = ItemSource.WEBVIEW,
                modeUsed = config.activeMode
            )
            _isSyncing.value = false
            result.onSuccess { count ->
                _toastMessage.value = if (count > 0) {
                    "রিপোস্ট সিংক সফল: $count টি ভিডিও কিউতে যোগ হয়েছে।"
                } else {
                    "মোট Repost আপডেট হয়েছে ($reportedTotal)।"
                }
            }.onFailure { err ->
                _toastMessage.value = extractFirestoreErrorMessage(err, "রিপোস্ট সিংক ব্যর্থ হয়েছে।")
            }
        }
    }

    fun importRepostsRawText(rawText: String) {
        val entries = TikTokImportParser.parseReposts(rawText)
        if (entries.isEmpty()) {
            _toastMessage.value = "ফাইলে কোনো সঠিক TikTok ভিডিও/রিপোস্ট লিংক পাওয়া যায়নি।"
            return
        }
        val config = (appConfigState.value as? UiState.Success)?.data ?: AppConfig()
        val profile = (userProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.syncRepostSnapshot(
                reportedTotal = maxOf(entries.size.toLong(), profile?.tiktokTotalReposts ?: 0L),
                entries = entries,
                source = ItemSource.IMPORT,
                modeUsed = config.activeMode
            )
            _isSyncing.value = false
            result.onSuccess { count ->
                _toastMessage.value = "$count টি রিপোস্ট লিংক ইমপোর্ট হয়েছে।"
            }.onFailure { err ->
                _toastMessage.value = extractFirestoreErrorMessage(err, "রিপোস্ট ইমপোর্ট ব্যর্থ।")
            }
        }
    }

    fun addManualRepost(url: String, caption: String) {
        viewModelScope.launch {
            repository.addManualRepostUrl(url, caption)
                .onSuccess { _toastMessage.value = "রিপোস্ট ভিডিও কিউতে যোগ করা হয়েছে।" }
                .onFailure { err ->
                    _toastMessage.value = extractFirestoreErrorMessage(err, "লিংক যোগ করা যায়নি।")
                }
        }
    }

    fun toggleRepostWhitelist(item: RepostItem) {
        viewModelScope.launch {
            repository.toggleRepostWhitelist(item)
                .onSuccess {
                    _toastMessage.value = if (!item.whitelisted) {
                        "রিপোস্টটি সুরক্ষিত (Keep) করা হয়েছে।"
                    } else {
                        "রিপোস্টটি সুরক্ষিত তালিকা থেকে সরানো হয়েছে।"
                    }
                }
                .onFailure { err ->
                    _toastMessage.value = extractFirestoreErrorMessage(err, "আপডেট ব্যর্থ হয়েছে।")
                }
        }
    }

    fun requeueRepost(item: RepostItem) {
        viewModelScope.launch {
            repository.requeueRepost(item)
                .onSuccess { _toastMessage.value = "রিপোস্টটি আবার কিউতে রাখা হয়েছে।" }
                .onFailure { err ->
                    _toastMessage.value = extractFirestoreErrorMessage(err, "রি-কিউ ব্যর্থ হয়েছে।")
                }
        }
    }

    fun deleteRepost(item: RepostItem) {
        viewModelScope.launch {
            repository.deleteRepost(item.id)
                .onFailure { err ->
                    _toastMessage.value = extractFirestoreErrorMessage(err, "রিপোস্ট ডিলিট করা যায়নি।")
                }
        }
    }

    fun openRepostInWebView(item: RepostItem) {
        if (item.videoUrl.isNotBlank()) {
            _pendingWebViewProfileUrl.value = item.videoUrl
        }
    }

    fun startRepostQueue() {
        val config = (appConfigState.value as? UiState.Success)?.data ?: AppConfig()
        val profile = (userProfileState.value as? UiState.Success)?.data
        val allReposts = (repostsState.value as? UiState.Success)?.data.orEmpty()

        if (!config.queueEnabled) {
            _toastMessage.value = "অ্যাডমিন সাময়িকভাবে কিউ সিস্টেম বন্ধ রেখেছেন।"
            return
        }
        if (profile?.suspended == true) {
            _toastMessage.value = "আপনার অ্যাকাউন্টটি অ্যাডমিন কর্তৃক স্থগিত করা হয়েছে।"
            return
        }
        val queued = allReposts.filter { !it.whitelisted && it.parsedStatus == RepostStatus.QUEUED }
        if (queued.isEmpty()) {
            _toastMessage.value = "ক্লিয়ার করার মতো কোনো রিপোস্ট কিউতে নেই।"
            return
        }
        val remainingDaily = profile?.remainingRepostsToday(config) ?: config.safeRepostDailyLimit
        val remainingHourly = profile?.remainingThisHour(config) ?: config.maxPerHour.toInt()
        if (remainingDaily <= 0) {
            _repostQueueState.value = RepostQueueState(
                running = false,
                limitReached = true,
                statusMessageBn = "আজকের রিপোস্ট রিমুভ লিমিট (${config.safeRepostDailyLimit}/দিন) শেষ হয়েছে।"
            )
            return
        }
        if (remainingHourly <= 0) {
            _repostQueueState.value = RepostQueueState(
                running = false,
                limitReached = true,
                statusMessageBn = "এই ঘণ্টার সেফটি লিমিট (${config.maxPerHour}/hr) পূর্ণ হয়েছে।"
            )
            return
        }

        val sessionCap = minOf(queued.size, remainingDaily, remainingHourly)
        val firstTarget = queued.first()
        val delaySec = config.actionDelaySeconds.toInt()
        repostQueueJob?.cancel()
        _repostQueueState.value = RepostQueueState(
            running = true,
            paused = false,
            currentTarget = firstTarget,
            countdownSeconds = delaySec,
            processedInSession = 0,
            totalInSession = sessionCap,
            statusMessageBn = "প্রস্তুত হচ্ছে: ${firstTarget.shortLabel}"
        )

        repostQueueJob = viewModelScope.launch {
            var remaining = delaySec
            while (remaining > 0) {
                if (!_repostQueueState.value.running) return@launch
                if (_repostQueueState.value.paused) {
                    delay(400L)
                    continue
                }
                _repostQueueState.update { it.copy(countdownSeconds = remaining) }
                delay(1000L)
                remaining--
            }
            _repostQueueState.update {
                it.copy(
                    countdownSeconds = 0,
                    statusMessageBn = "ভিডিও খুলে রিপোস্ট তুলে নিন, তারপর 'Removed' চাপুন।"
                )
            }
        }
    }

    fun pauseOrResumeRepostQueue() {
        val current = _repostQueueState.value
        if (!current.running) return
        _repostQueueState.update {
            val nextPaused = !it.paused
            it.copy(
                paused = nextPaused,
                statusMessageBn = if (nextPaused) "রিপোস্ট কিউ পজ করা হয়েছে" else "রিপোস্ট কিউ চালু হয়েছে"
            )
        }
    }

    fun cancelRepostQueue() {
        repostQueueJob?.cancel()
        _repostQueueState.value = RepostQueueState()
    }

    fun confirmCurrentRepostOutcome(outcome: RepostStatus) {
        val currentState = _repostQueueState.value
        val target = currentState.currentTarget ?: return
        val config = (appConfigState.value as? UiState.Success)?.data ?: AppConfig()
        val resultStatus = if (outcome == RepostStatus.REMOVED) {
            LogResultStatus.SUCCESS
        } else {
            LogResultStatus.SKIPPED
        }

        repostQueueJob?.cancel()
        viewModelScope.launch {
            repository.recordRepostOutcome(
                item = target,
                outcome = outcome,
                resultStatus = resultStatus,
                modeUsed = config.activeMode
            ).onFailure { err ->
                _toastMessage.value = extractFirestoreErrorMessage(err, "রিপোস্ট লগ সেভ হয়নি।")
                cancelRepostQueue()
                return@launch
            }

            val updatedProcessed = currentState.processedInSession +
                if (outcome == RepostStatus.REMOVED) 1 else 0

            val profile = (userProfileState.value as? UiState.Success)?.data
            val latestConfig = (appConfigState.value as? UiState.Success)?.data ?: config
            if (!latestConfig.queueEnabled || profile?.suspended == true) {
                _repostQueueState.value = RepostQueueState(
                    statusMessageBn = "অ্যাডমিন পলিসি অনুযায়ী রিপোস্ট কিউ বন্ধ হয়েছে।"
                )
                return@launch
            }

            val allReposts = (repostsState.value as? UiState.Success)?.data.orEmpty()
            val nextTarget = allReposts.firstOrNull {
                it.id != target.id && !it.whitelisted && it.parsedStatus == RepostStatus.QUEUED
            }
            val dailyLeft = (profile?.remainingRepostsToday(latestConfig) ?: 1) -
                if (outcome == RepostStatus.REMOVED) 1 else 0
            val hourLeft = (profile?.remainingThisHour(latestConfig) ?: 1) -
                if (outcome == RepostStatus.REMOVED) 1 else 0

            if (nextTarget == null || updatedProcessed >= currentState.totalInSession || dailyLeft <= 0 || hourLeft <= 0) {
                _repostQueueState.value = RepostQueueState(
                    running = false,
                    processedInSession = updatedProcessed,
                    totalInSession = currentState.totalInSession,
                    limitReached = (dailyLeft <= 0 || hourLeft <= 0) && nextTarget != null,
                    statusMessageBn = if (dailyLeft <= 0 || hourLeft <= 0) {
                        "আজকের রিপোস্ট সেফটি লিমিট পূর্ণ হয়েছে।"
                    } else {
                        "সেশন সম্পন্ন! $updatedProcessed টি রিপোস্ট ক্লিয়ার হয়েছে।"
                    }
                )
                return@launch
            }

            val delaySec = latestConfig.actionDelaySeconds.toInt()
            _repostQueueState.value = currentState.copy(
                running = true,
                paused = false,
                currentTarget = nextTarget,
                countdownSeconds = delaySec,
                processedInSession = updatedProcessed,
                statusMessageBn = "পরবর্তী কুলডাউন: ${nextTarget.shortLabel}"
            )
            repostQueueJob = viewModelScope.launch {
                var remaining = delaySec
                while (remaining > 0) {
                    if (!_repostQueueState.value.running) return@launch
                    if (_repostQueueState.value.paused) {
                        delay(400L)
                        continue
                    }
                    _repostQueueState.update { it.copy(countdownSeconds = remaining) }
                    delay(1000L)
                    remaining--
                }
                _repostQueueState.update {
                    it.copy(
                        countdownSeconds = 0,
                        statusMessageBn = "ভিডিও খুলে রিপোস্ট তুলে নিন, তারপর 'Removed' চাপুন।"
                    )
                }
            }
        }
    }

    // --- Admin Actions ---

    fun saveAdminConfig(draft: AdminDraftConfig) {
        viewModelScope.launch {
            _isAdminSaving.value = true
            repository.saveAdminConfig(draft)
                .onSuccess {
                    _toastMessage.value = "অ্যাডমিন সেটিংস ক্লাউডে সংরক্ষিত হয়েছে!"
                }
                .onFailure { err ->
                    _toastMessage.value = extractFirestoreErrorMessage(err, "সেটিংস সংরক্ষণ ব্যর্থ।")
                }
            _isAdminSaving.value = false
        }
    }

    fun adminUpdateUser(
        user: UserProfile,
        bonusQuota: Int,
        suspended: Boolean,
        resetTodayCount: Boolean
    ) {
        viewModelScope.launch {
            repository.adminUpdateUserQuota(user, bonusQuota, suspended, resetTodayCount)
                .onSuccess {
                    _toastMessage.value = "${user.displayName}-এর কোটা আপডেট হয়েছে।"
                }
                .onFailure { err ->
                    _toastMessage.value = extractFirestoreErrorMessage(err, "ইউজার আপডেট ব্যর্থ।")
                }
        }
    }

    fun cleanupBeforeSignOut() {
        queueJob?.cancel()
        repostQueueJob?.cancel()
        _queueState.value = QueueRunnerState()
        _repostQueueState.value = RepostQueueState()
    }

    override fun onCleared() {
        queueJob?.cancel()
        repostQueueJob?.cancel()
        super.onCleared()
    }

    private suspend fun handleStreamCatch(
        error: Throwable,
        fallback: String,
        emitError: suspend (UiState.Error) -> Unit
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val message = extractFirestoreErrorMessage(firestoreError ?: error, fallback)
        emitError(UiState.Error(message))
    }
}
