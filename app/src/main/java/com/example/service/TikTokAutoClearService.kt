package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.DailyCounters
import com.example.data.LocalAppStore
import com.example.data.LogActionType
import com.example.data.LogResultStatus
import com.example.data.currentDateKey
import com.example.data.currentHourWindowKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

/**
 * Real Android AccessibilityService that renders a compact draggable floating control
 * pill (Start / Pause / Stop / Close) over the official English TikTok app via
 * TYPE_ACCESSIBILITY_OVERLAY (no SYSTEM_ALERT_WINDOW permission required).
 */
class TikTokAutoClearService : AccessibilityService() {

    private lateinit var store: LocalAppStore
    private lateinit var windowManager: WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var workerJob: Job? = null
    private var overlayView: View? = null
    private var overlayParams: WindowManager.LayoutParams? = null

    private var modeLabelView: TextView? = null
    private var countLabelView: TextView? = null
    private var statusLabelView: TextView? = null
    private var speedToggleBtn: TextView? = null
    private var playPauseBtn: TextView? = null
    private var stopBtn: TextView? = null
    private var pillContainer: LinearLayout? = null

    @Volatile
    private var activeMode: AutoClearMode = AutoClearMode.FOLLOW
    @Volatile
    private var isRunning: Boolean = false
    @Volatile
    private var isPaused: Boolean = false
    @Volatile
    private var sessionCount: Int = 0
    @Volatile
    private var lastTikTokPackageSeenAt: Long = 0L

    private val clickedRowKeys = mutableSetOf<String>()
    private var cachedWhitelist: Set<String> = emptySet()
    private var cachedDelayMs: Long = 165L
    private var pendingPersistCount: Int = 0
    private var pendingFollowDelta: Int = 0
    private var pendingRepostDelta: Int = 0
    private var pendingPrivateDelta: Int = 0
    private var pendingInboxDelta: Int = 0
    private val skippedInboxRowKeys = mutableSetOf<String>()
    private var cachedInboxProtectedNames: List<String> = emptyList()
    private var lastSuccessLabel: String = ""
    private var lastSuccessMode: AutoClearMode = AutoClearMode.FOLLOW
    private var lastPillRefreshAt: Long = 0L

    @Volatile
    private var lastTikTokToastText: String = ""
    @Volatile
    private var lastTikTokToastAt: Long = 0L

    private data class FollowCandidate(
        val node: AccessibilityNodeInfo,
        val rowKey: String,
        val rowLabel: String,
        val needsConfirmDialog: Boolean
    )

    private enum class FollowScreenType {
        FOLLOWING_LIST,
        PROFILE_OR_VIDEO,
        MAIN_HOME_NAV,
        UNKNOWN
    }

    private data class FollowScreenAnalysis(
        val screenType: FollowScreenType,
        val liveFollowingCount: Int?,
        val listIsExplicitlyEmpty: Boolean
    )

    private enum class PrivateScreenType {
        PUBLIC_POSTS_SCREEN,
        SELECT_MULTIPLE_POPUP,
        PROFILE_VIDEO_GRID,
        WRONG_SUB_SCREEN,
        MAIN_HOME_NAV,
        UNKNOWN
    }

    private data class PrivateScreenAnalysis(
        val screenType: PrivateScreenType,
        val selectedCount: Int,
        val makePrivateNode: AccessibilityNodeInfo?,
        val selectMultipleNode: AccessibilityNodeInfo?,
        val headerBottomY: Int,
        val footerTopY: Int,
        val isEmptyState: Boolean
    )

    private enum class InboxScreenType {
        INBOX_LIST,
        CONTEXT_MENU,
        DELETE_DIALOG,
        WRONG_SUB_SCREEN,
        UNKNOWN
    }

    private data class InboxChatCandidate(
        val rowKey: String,
        val title: String,
        val pressX: Float,
        val pressY: Float,
        val rowTop: Int
    )

    private data class InboxScreenAnalysis(
        val screenType: InboxScreenType,
        val isPinnedInMenu: Boolean,
        val deleteMenuNode: AccessibilityNodeInfo?,
        val confirmDeleteNode: AccessibilityNodeInfo?,
        val headerBottomY: Int,
        val bottomNavTopY: Int
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        store = LocalAppStore(applicationContext)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        AutoClearBridge.attachService(this)
        AutoClearBridge.consumePendingOverlayMode()?.let { mode ->
            showOverlay(mode)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg in AutoClearBridge.TIKTOK_PACKAGES) {
            lastTikTokPackageSeenAt = System.currentTimeMillis()
            if (event?.eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED) {
                val toastMsg = event.text?.joinToString(" ")?.trim().orEmpty()
                if (toastMsg.isNotBlank()) {
                    lastTikTokToastText = toastMsg
                    lastTikTokToastAt = System.currentTimeMillis()
                }
            }
        } else if (isRunning && !isPaused && pkg.isNotBlank() && pkg != packageName && pkg != "com.android.systemui") {
            // Confirm active window genuinely left TikTok (ignores keyboards, ColorOS smart sidebar, etc.)
            val activePkg = rootInActiveWindow?.packageName?.toString().orEmpty()
            if (activePkg.isNotBlank() && activePkg !in AutoClearBridge.TIKTOK_PACKAGES && activePkg != packageName) {
                pauseAutomation("TikTok বন্ধ — বিরতি")
            }
        }
    }

    override fun onInterrupt() {
        pauseAutomation("সিস্টেম বিরতি")
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        stopAutomation()
        hideOverlay()
        AutoClearBridge.detachService()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        stopAutomation()
        hideOverlay()
        serviceScope.cancel()
        AutoClearBridge.detachService()
        super.onDestroy()
    }

    fun showOverlay(mode: AutoClearMode) {
        activeMode = mode
        sessionCount = 0
        clickedRowKeys.clear()
        mainHandler.post {
            if (overlayView == null) {
                createFloatingPill()
            }
            updateOverlayAppearance()
            AutoClearBridge.updateState {
                val cfg = store.loadConfig()
                val cnt = store.loadCounters()
                it.copy(
                    overlayVisible = true,
                    activeMode = mode,
                    isRunning = isRunning,
                    isPaused = isPaused,
                    sessionRemoved = sessionCount,
                    dailyUsed = when (mode) {
                        AutoClearMode.FOLLOW -> cnt.effectiveFollowToday
                        AutoClearMode.REPOST -> cnt.effectiveRepostToday
                        AutoClearMode.PRIVATE_VIDEO -> cnt.effectivePrivateVideoToday
                        AutoClearMode.INBOX_DELETE -> cnt.effectiveInboxDeleteToday
                    },
                    dailyLimit = when (mode) {
                        AutoClearMode.FOLLOW -> cfg.activeFollowDailyLimit
                        AutoClearMode.REPOST -> cfg.repostDailyLimit
                        AutoClearMode.PRIVATE_VIDEO -> cfg.privateVideoDailyLimit
                        AutoClearMode.INBOX_DELETE -> cfg.inboxDeleteDailyLimit
                    },
                    statusTextBn = when (mode) {
                        AutoClearMode.FOLLOW -> "Following লিস্ট খুলে Start চাপুন"
                        AutoClearMode.REPOST -> "Repost ভিডিও খুলে Start চাপুন"
                        AutoClearMode.PRIVATE_VIDEO -> "প্রোফাইল ভিডিও বা Public posts খুলে Start"
                        AutoClearMode.INBOX_DELETE -> "TikTok Inbox খুলে Start চাপুন"
                    }
                )
            }
        }
    }

    fun hideOverlay() {
        mainHandler.post {
            overlayView?.let { v ->
                try {
                    windowManager.removeView(v)
                } catch (_: Exception) {
                    // Already removed
                }
            }
            overlayView = null
            overlayParams = null
            AutoClearBridge.updateState { it.copy(overlayVisible = false) }
        }
    }

    private fun togglePlayPause() {
        if (!isRunning) {
            startAutomation()
        } else if (isPaused) {
            isPaused = false
            updatePillStatus(
                when (activeMode) {
                    AutoClearMode.FOLLOW -> "আনফলো চলছে..."
                    AutoClearMode.REPOST -> "রিপোস্ট ক্লিয়ার চলছে..."
                    AutoClearMode.PRIVATE_VIDEO -> "ভিডিও প্রাইভেট চলছে..."
                    AutoClearMode.INBOX_DELETE -> "ইনবক্স ডিলিট চলছে..."
                }
            )
            updateOverlayAppearance()
        } else {
            pauseAutomation("বিরতি নেওয়া হয়েছে")
        }
    }

    private fun startAutomation() {
        val cfg = store.loadConfig()
        val cnt = store.loadCounters()
        if (!cfg.queueEnabled) {
            updatePillStatus("অ্যাডমিন কিউ বন্ধ রেখেছেন")
            return
        }
        val remainingDaily = when (activeMode) {
            AutoClearMode.FOLLOW -> cnt.remainingFollowToday(cfg)
            AutoClearMode.REPOST -> cnt.remainingRepostToday(cfg)
            AutoClearMode.PRIVATE_VIDEO -> cnt.remainingPrivateVideoToday(cfg)
            AutoClearMode.INBOX_DELETE -> cnt.remainingInboxDeleteToday(cfg)
        }
        if (remainingDaily <= 0) {
            updatePillStatus("আজকের লিমিট পূর্ণ!")
            return
        }
        if (cnt.remainingThisHour(cfg) <= 0) {
            updatePillStatus("ঘণ্টার লিমিট পূর্ণ!")
            return
        }

        isRunning = true
        isPaused = false
        clickedRowKeys.clear()
        skippedInboxRowKeys.clear()
        lastTikTokToastText = ""
        lastTikTokToastAt = 0L
        cachedWhitelist = loadWhitelistedHandles()
        cachedInboxProtectedNames = store.loadInboxProtectedNames().map { it.trim().lowercase() }.filter { it.isNotBlank() }
        cachedDelayMs = cfg.autoActionDelayMs.coerceIn(10, 60000).toLong()
        updateOverlayAppearance()
        updatePillStatus(
            when (activeMode) {
                AutoClearMode.FOLLOW -> "টার্বো আনফলো চলছে..."
                AutoClearMode.REPOST -> "রিপোস্ট ক্লিয়ার চলছে..."
                AutoClearMode.PRIVATE_VIDEO -> "অটো ভিডিও প্রাইভেট চলছে..."
                AutoClearMode.INBOX_DELETE -> "ইনবক্স ডিলিট চলছে..."
            }
        )

        workerJob?.cancel()
        workerJob = serviceScope.launch {
            when (activeMode) {
                AutoClearMode.FOLLOW -> runFollowClearLoop()
                AutoClearMode.REPOST -> runRepostClearLoop()
                AutoClearMode.PRIVATE_VIDEO -> runVideoPrivateLoop()
                AutoClearMode.INBOX_DELETE -> runInboxDeleteLoop()
            }
        }
    }

    private fun pauseAutomation(reasonBn: String) {
        if (!isRunning) return
        isPaused = true
        flushPendingStats()
        updatePillStatus(reasonBn)
        updateOverlayAppearance()
    }

    fun stopAutomation() {
        workerJob?.cancel()
        workerJob = null
        isRunning = false
        isPaused = false
        flushPendingStats()
        clickedRowKeys.clear()
        updateOverlayAppearance()
        updatePillStatus("বন্ধ করা হয়েছে")
    }

    // =========================================================================
    // FOLLOW CLEAR ENGINE (English TikTok UI: "Following", "Requested", "Friends")
    // =========================================================================

    private suspend fun runFollowClearLoop() {
        var emptyScrolls = 0
        var unknownFrames = 0
        val screenH = resources.displayMetrics.heightPixels
        val screenW = resources.displayMetrics.widthPixels

        while (serviceScope.isActive && isRunning) {
            if (isPaused) {
                delay(200L)
                continue
            }
            if (!checkLimitsOrStop(AutoClearMode.FOLLOW)) break

            val root = rootInActiveWindow
            val pkg = root?.packageName?.toString().orEmpty()
            if (pkg.isNotBlank() && pkg !in AutoClearBridge.TIKTOK_PACKAGES) {
                pauseAutomation("TikTok অ্যাপে ফিরে যান")
                delay(350L)
                continue
            }

            // Handle any "Unfollow" confirmation modal before analyzing the underlying screen
            if (tryClickConfirmUnfollow()) {
                delay(120L)
                continue
            }

            // Guard against accidentally leaving the Following list OR reaching Following 0
            val analysis = analyzeFollowScreen(root, screenW, screenH)
            if (analysis.screenType == FollowScreenType.FOLLOWING_LIST) {
                unknownFrames = 0
                val liveCount = analysis.liveFollowingCount
                if (liveCount == 0 || analysis.listIsExplicitlyEmpty) {
                    finishFollowClearAtZero()
                    break
                }
            } else if (analysis.screenType == FollowScreenType.PROFILE_OR_VIDEO) {
                val recovered = recoverToFollowingList(screenW, screenH)
                if (!recovered) {
                    pauseAutomation("লিস্টে ফিরতে পারিনি — বিরতি")
                    delay(400L)
                } else {
                    emptyScrolls = 0
                    unknownFrames = 0
                }
                continue
            } else if (analysis.screenType == FollowScreenType.MAIN_HOME_NAV) {
                pauseAutomation("Following লিস্ট খুলে Resume চাপুন")
                delay(400L)
                continue
            } else {
                unknownFrames++
                if (unknownFrames >= 6) {
                    pauseAutomation("Following লিস্ট পাওয়া যায়নি")
                    unknownFrames = 0
                }
                delay(180L)
                continue
            }

            // Single-pass batch scan: collects ALL visible unfollow buttons on screen in one traversal
            val batch = findAllFollowingButtons(root, screenW, screenH, cachedWhitelist)

            if (batch.isNotEmpty()) {
                emptyScrolls = 0
                var clicksSinceCheck = 0
                for (candidate in batch) {
                    if (!serviceScope.isActive || !isRunning || isPaused) break
                    if (!checkLimitsOrStop(AutoClearMode.FOLLOW)) return

                    // Quick safety check: if an accidental click opened a profile/video mid-batch, stop & auto-back!
                    val liveRoot = rootInActiveWindow
                    val livePkg = liveRoot?.packageName?.toString().orEmpty()
                    if (livePkg.isNotBlank() && livePkg !in AutoClearBridge.TIKTOK_PACKAGES) {
                        pauseAutomation("TikTok অ্যাপে ফিরে যান")
                        break
                    }

                    clickedRowKeys.add(candidate.rowKey)
                    val tapped = clickFollowButtonOnly(candidate.node, screenW)
                    if (tapped) {
                        clicksSinceCheck++
                        if (candidate.needsConfirmDialog) {
                            // "Friends" button opens a confirmation modal in TikTok
                            delay(if (cachedDelayMs <= 40L) 60L else 120L)
                            tryClickConfirmUnfollow()
                        }
                        recordSuccessFast(AutoClearMode.FOLLOW, candidate.rowLabel.ifBlank { "TikTok account" })
                        delay(computeFollowDelayMs())

                        // Check every click normally; at ultra-fast (>12/s) check every 3 clicks to keep speed crisp
                        val checkEvery = if (cachedDelayMs < 80L) 3 else 1
                        if (clicksSinceCheck >= checkEvery || candidate.needsConfirmDialog) {
                            clicksSinceCheck = 0
                            val postRoot = rootInActiveWindow
                            if (postRoot != null) {
                                val postCheck = analyzeFollowScreen(postRoot, screenW, screenH)
                                if (postCheck.screenType == FollowScreenType.PROFILE_OR_VIDEO) {
                                    // Roll back the accidental click count so counters stay honest
                                    rollbackLastAccidentalClick()
                                    recoverToFollowingList(screenW, screenH)
                                    break
                                } else if (postCheck.screenType == FollowScreenType.FOLLOWING_LIST &&
                                    (postCheck.liveFollowingCount == 0 || postCheck.listIsExplicitlyEmpty)
                                ) {
                                    finishFollowClearAtZero()
                                    return
                                }
                            }
                        }
                    } else {
                        // Node disappeared or shifted into a non-target button — break batch & re-scan cleanly
                        break
                    }
                }
                flushPendingStats()
            } else {
                flushPendingStats()
                emptyScrolls++
                if (emptyScrolls >= 6) {
                    val finalCheck = analyzeFollowScreen(rootInActiveWindow, screenW, screenH)
                    if (finalCheck.liveFollowingCount == 0 || finalCheck.listIsExplicitlyEmpty) {
                        finishFollowClearAtZero()
                    } else {
                        stopAutomation()
                        updatePillStatus("সম্পন্ন! ($sessionCount টি আনফলো)")
                    }
                    break
                }
                updatePillStatus("স্ক্রল করা হচ্ছে...")
                performScrollDown(screenW, screenH)
                clickedRowKeys.clear()
                delay(280L)
            }
        }
    }

    private suspend fun recoverToFollowingList(screenW: Int, screenH: Int): Boolean {
        flushPendingStats()
        updatePillStatus("প্রোফাইলে গেছে — ব্যাক করছে...")
        for (attempt in 1..4) {
            if (!serviceScope.isActive || !isRunning || isPaused) return false
            val currentRoot = rootInActiveWindow
            val pkg = currentRoot?.packageName?.toString().orEmpty()
            if (pkg.isNotBlank() && pkg !in AutoClearBridge.TIKTOK_PACKAGES) return false

            val check = analyzeFollowScreen(currentRoot, screenW, screenH)
            if (check.screenType == FollowScreenType.FOLLOWING_LIST) {
                clickedRowKeys.clear()
                if (check.liveFollowingCount == 0 || check.listIsExplicitlyEmpty) {
                    finishFollowClearAtZero()
                    return true
                }
                updatePillStatus("আবার আনফলো শুরু হচ্ছে...")
                delay(220L)
                return true
            }
            if (check.screenType == FollowScreenType.MAIN_HOME_NAV) {
                // Never press Back out of TikTok onto the phone's home screen
                return false
            }

            performGlobalAction(GLOBAL_ACTION_BACK)
            delay(420L)
        }
        val finalCheck = analyzeFollowScreen(rootInActiveWindow, screenW, screenH)
        return if (finalCheck.screenType == FollowScreenType.FOLLOWING_LIST) {
            clickedRowKeys.clear()
            updatePillStatus("আবার আনফলো শুরু হচ্ছে...")
            delay(200L)
            true
        } else {
            false
        }
    }

    private fun finishFollowClearAtZero() {
        flushPendingStats()
        val acc = store.loadAccount()
        if (acc.connected && acc.totalFollowing != 0) {
            store.saveAccount(acc.copy(totalFollowing = 0))
        }
        stopAutomation()
        updatePillStatus("সম্পন্ন! Following 0")
    }

    private fun rollbackLastAccidentalClick() {
        if (sessionCount > 0) sessionCount--
        if (pendingPersistCount > 0) pendingPersistCount--
        if (pendingFollowDelta > 0) pendingFollowDelta--
        mainHandler.post { countLabelView?.text = "$sessionCount" }
    }

    private fun analyzeFollowScreen(
        root: AccessibilityNodeInfo?,
        screenW: Int,
        screenH: Int
    ): FollowScreenAnalysis {
        if (root == null) return FollowScreenAnalysis(FollowScreenType.UNKNOWN, null, false)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var count = 0

        var hasFollowingTab = false
        var hasFollowersTab = false
        var hasFriendsTab = false
        var liveFollowingCount: Int? = null
        var hasProfileSignals = false
        var hasVideoSignals = false
        var hasBackArrow = false
        var listIsEmpty = false
        var mainNavHits = 0

        val tabMaxY = (screenH * 0.22f).toInt()
        val profileSignalMaxY = (screenH * 0.48f).toInt()
        val navMinY = (screenH * 0.85f).toInt()
        val backMaxY = (screenH * 0.14f).toInt()
        val backMaxX = (screenW * 0.18f).toInt()
        val shareMinX = (screenW * 0.72f).toInt()
        val followingTabRegex = Regex("""^following(?:\s+([\d,.]+[km]?))?$""", RegexOption.IGNORE_CASE)
        val followersTabRegex = Regex("""^followers(?:\s+[\d,.]+[km]?)?$""", RegexOption.IGNORE_CASE)
        val friendsTabRegex = Regex("""^friends(?:\s+[\d,.]+[km]?)?$""", RegexOption.IGNORE_CASE)
        val mainNavTokens = setOf("home", "inbox", "profile", "discover", "shop")

        while (queue.isNotEmpty() && count < 420) {
            val node = queue.removeFirst()
            count++

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val label = text.ifBlank { desc }
            val lower = label.lowercase()

            if (label.isNotBlank()) {
                val rect = Rect()
                node.getBoundsInScreen(rect)

                // Detect bottom navigation bar (main TikTok Home/Inbox/Profile feed)
                if (rect.centerY() >= navMinY && lower in mainNavTokens) {
                    mainNavHits++
                }

                // Detect top-left back arrow
                if (rect.centerY() <= backMaxY && rect.left <= backMaxX && lower.contains("back")) {
                    hasBackArrow = true
                }

                // Detect own Following / Followers / Friends top tab bar
                if (rect.centerY() in 1..tabMaxY) {
                    val fMatch = followingTabRegex.matchEntire(label)
                    if (fMatch != null) {
                        hasFollowingTab = true
                        val numToken = fMatch.groupValues.getOrNull(1).orEmpty()
                        if (numToken.isNotBlank()) {
                            liveFollowingCount = parseCountToken(numToken)
                        }
                    } else if (followersTabRegex.matches(label)) {
                        hasFollowersTab = true
                    } else if (friendsTabRegex.matches(label)) {
                        hasFriendsTab = true
                    }
                }

                // Detect user profile page signals (Message, Send a wave, Edit profile, Likes stat)
                if (rect.centerY() <= profileSignalMaxY && (
                        lower == "message" ||
                            lower == "edit profile" ||
                            lower == "send a" ||
                            lower.startsWith("send a ") ||
                            lower == "likes" ||
                            lower == "follow back" && rect.width() > screenW * 0.25f && rect.centerX() < screenW * 0.65f
                        )
                ) {
                    hasProfileSignals = true
                }

                // Detect video player signals (Share right icon, comment/message input bar, template chip)
                if ((lower.startsWith("share") && rect.centerX() >= shareMinX && rect.centerY() in (screenH * 0.35f).toInt()..(screenH * 0.90f).toInt()) ||
                    lower == "add 1st" ||
                    lower.contains("try this template") ||
                    lower.startsWith("add comment") ||
                    (rect.centerY() >= navMinY && lower.startsWith("message "))
                ) {
                    hasVideoSignals = true
                }

                // Explicit empty following state text
                if (lower.contains("no following") ||
                    lower.contains("aren't following anyone") ||
                    lower.contains("not following anyone")
                ) {
                    listIsEmpty = true
                }
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        val type = when {
            hasVideoSignals || hasProfileSignals -> FollowScreenType.PROFILE_OR_VIDEO
            hasFollowingTab && (hasFollowersTab || hasFriendsTab) -> FollowScreenType.FOLLOWING_LIST
            mainNavHits >= 2 -> FollowScreenType.MAIN_HOME_NAV
            hasBackArrow -> FollowScreenType.PROFILE_OR_VIDEO
            else -> FollowScreenType.UNKNOWN
        }
        return FollowScreenAnalysis(type, liveFollowingCount, listIsEmpty)
    }

    private fun parseCountToken(raw: String): Int? {
        val cleaned = raw.trim().replace(",", "").lowercase()
        if (cleaned.isBlank()) return null
        return try {
            when {
                cleaned.endsWith("k") -> (cleaned.dropLast(1).toDouble() * 1_000).toInt()
                cleaned.endsWith("m") -> (cleaned.dropLast(1).toDouble() * 1_000_000).toInt()
                else -> cleaned.toInt()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun findAllFollowingButtons(
        root: AccessibilityNodeInfo?,
        screenW: Int,
        screenH: Int,
        whitelistedHandles: Set<String>
    ): List<FollowCandidate> {
        root ?: return emptyList()
        val results = mutableListOf<Pair<Int, FollowCandidate>>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var count = 0
        val minY = (screenH * 0.14f).toInt()
        val maxY = (screenH * 0.92f).toInt()
        val minCenterX = (screenW * 0.50f).toInt()
        val maxBtnWidth = (screenW * 0.42f).toInt()
        val maxBtnHeight = (screenH * 0.10f).toInt()
        val overlayRect = getOverlayScreenRect()
        val hasWhitelist = whitelistedHandles.isNotEmpty()

        while (queue.isNotEmpty() && count < 450) {
            val node = queue.removeFirst()
            count++

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val label = text.ifBlank { desc }
            val lower = label.lowercase()

            val isTargetLabel = lower == "following" || lower == "requested" || lower == "friends"
            if (isTargetLabel) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val coveredByPill = overlayRect != null && overlayRect.contains(rect.centerX(), rect.centerY())
                val validPosition = !coveredByPill &&
                    rect.centerY() in minY..maxY &&
                    rect.centerX() >= minCenterX &&
                    rect.width() in 30..maxBtnWidth &&
                    rect.height() in 20..maxBtnHeight

                if (validPosition) {
                    val rowText = if (hasWhitelist) collectRowText(node) else ""
                    val rowLower = rowText.lowercase()
                    val isWhitelisted = hasWhitelist && whitelistedHandles.any { wl ->
                        wl.isNotBlank() && rowLower.contains(wl)
                    }
                    val rowKey = "${rect.centerY() / 28}_${lower}_${rowText.take(24)}"
                    if (!isWhitelisted && rowKey !in clickedRowKeys) {
                        val firstToken = if (rowText.isNotBlank()) {
                            rowText
                                .split(" ", "\n", "•")
                                .firstOrNull { it.length in 2..32 && !it.equals(label, ignoreCase = true) }
                                .orEmpty()
                        } else {
                            label
                        }
                        results.add(
                            rect.centerY() to FollowCandidate(
                                node = node,
                                rowKey = rowKey,
                                rowLabel = firstToken,
                                needsConfirmDialog = lower == "friends"
                            )
                        )
                    }
                }
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return results.sortedBy { it.first }.map { it.second }
    }

    private fun tryClickConfirmUnfollow(): Boolean {
        val nodes = collectAllRoots()
        for (root in nodes) {
            val target = findExactTextNode(root, setOf("unfollow")) ?: continue
            val rect = Rect()
            target.getBoundsInScreen(rect)
            if (rect.width() > 20 && rect.height() > 20) {
                return clickNodeOrGesture(target)
            }
        }
        return false
    }

    // =========================================================================
    // REPOST CLEAR ENGINE (English TikTok UI: Share -> Remove repost -> Swipe)
    // =========================================================================

    private suspend fun runRepostClearLoop() {
        var consecutiveMisses = 0
        val screenH = resources.displayMetrics.heightPixels
        val screenW = resources.displayMetrics.widthPixels

        while (serviceScope.isActive && isRunning) {
            if (isPaused) {
                delay(300L)
                continue
            }
            if (!checkLimitsOrStop(AutoClearMode.REPOST)) break

            val root = rootInActiveWindow
            val pkg = root?.packageName?.toString().orEmpty()
            if (pkg.isNotBlank() && pkg !in AutoClearBridge.TIKTOK_PACKAGES) {
                pauseAutomation("TikTok অ্যাপে ফিরে যান")
                delay(500L)
                continue
            }

            // Step 1: Find & tap the Share icon on the right side of the video player
            val shareNode = findShareButton(root, screenW, screenH)
            if (shareNode != null) {
                clickNodeOrGesture(shareNode)
            } else {
                // If Share node lacks contentDescription, tap right-side share bar safely as last resort?
                // Better to fail cleanly rather than blind-tap wrong areas
                consecutiveMisses++
                if (consecutiveMisses >= 5) {
                    stopAutomation()
                    updatePillStatus("Share বাটন পাওয়া যায়নি")
                    break
                }
                updatePillStatus("পরের ভিডিওতে যাচ্ছে...")
                performSwipeUpNextVideo(screenW, screenH)
                delay(computeActionDelayMs())
                continue
            }

            // Step 2: Poll all overlay windows for "Remove repost" / "Undo repost"
            var removed = false
            for (attempt in 0..3) {
                delay(if (attempt == 0) 650L else 380L)
                if (!isRunning || isPaused) break
                val removeNode = findRemoveRepostNode()
                if (removeNode != null) {
                    if (clickNodeOrGesture(removeNode)) {
                        removed = true
                        consecutiveMisses = 0
                        recordSuccess(AutoClearMode.REPOST, "Repost video")
                        break
                    }
                }
            }

            if (!isRunning) break
            if (!removed && !isPaused) {
                // Close Share sheet and skip to next video
                performGlobalAction(GLOBAL_ACTION_BACK)
                delay(400L)
                consecutiveMisses++
                if (consecutiveMisses >= 5) {
                    stopAutomation()
                    updatePillStatus("সম্পন্ন! ($sessionCount টি রিপোস্ট)")
                    break
                }
                updatePillStatus("রিপোস্ট নেই — পরের ভিডিও")
            }

            delay(computeActionDelayMs())
            if (isRunning && !isPaused) {
                performSwipeUpNextVideo(screenW, screenH)
                delay(650L)
            }
        }
    }

    private fun findShareButton(
        root: AccessibilityNodeInfo?,
        screenW: Int,
        screenH: Int
    ): AccessibilityNodeInfo? {
        root ?: return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var count = 0
        val minX = (screenW * 0.68f).toInt()
        val minY = (screenH * 0.35f).toInt()
        val maxY = (screenH * 0.90f).toInt()

        while (queue.isNotEmpty() && count < 400) {
            val node = queue.removeFirst()
            count++
            val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val id = node.viewIdResourceName?.lowercase().orEmpty()

            val looksLikeShare = desc.startsWith("share") ||
                text == "share" ||
                (desc.contains("share video") || desc.contains("share post")) ||
                id.endsWith("share_btn") || id.endsWith("share_button")

            if (looksLikeShare) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (rect.centerX() >= minX && rect.centerY() in minY..maxY && rect.width() > 20) {
                    return node
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun findRemoveRepostNode(): AccessibilityNodeInfo? {
        val targets = listOf("remove repost", "undo repost")
        for (root in collectAllRoots()) {
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            var count = 0
            while (queue.isNotEmpty() && count < 450) {
                val node = queue.removeFirst()
                count++
                val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
                val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
                if (targets.any { text.contains(it) || desc.contains(it) }) {
                    val rect = Rect()
                    node.getBoundsInScreen(rect)
                    if (rect.width() > 16 && rect.height() > 16) {
                        return node
                    }
                }
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.add(it) }
                }
            }
        }
        return null
    }

    // =========================================================================
    // VIDEO PRIVATE ENGINE (English TikTok UI: "Select multiple" -> 25/batch -> "Make private")
    // =========================================================================

    private suspend fun runVideoPrivateLoop() {
        val targetBatchSize = 25
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels

        var emptyScrolls = 0
        var unknownFrames = 0
        var tapAttemptedInScroll = 0
        var batchStartedAt = 0L
        var gridRowOffset = 0

        while (serviceScope.isActive && isRunning) {
            if (isPaused) {
                delay(220L)
                continue
            }
            if (!checkLimitsOrStop(AutoClearMode.PRIVATE_VIDEO)) break

            val root = rootInActiveWindow
            val pkg = root?.packageName?.toString().orEmpty()
            if (pkg.isNotBlank() && pkg !in AutoClearBridge.TIKTOK_PACKAGES) {
                pauseAutomation("TikTok অ্যাপে ফিরে যান")
                delay(350L)
                continue
            }

            // Dismiss any confirmation dialog for "Make private" if TikTok shows one
            if (tryClickConfirmMakePrivate()) {
                delay(400L)
                continue
            }

            val analysis = analyzePrivateScreen(screenW, screenH)

            when (analysis.screenType) {
                PrivateScreenType.SELECT_MULTIPLE_POPUP -> {
                    unknownFrames = 0
                    val selectBtn = analysis.selectMultipleNode
                    if (selectBtn != null) {
                        updatePillStatus("Select multiple খোলা হচ্ছে...")
                        clickNodeFast(selectBtn)
                        delay(750L)
                        emptyScrolls = 0
                        tapAttemptedInScroll = 0
                        gridRowOffset = 0
                        batchStartedAt = System.currentTimeMillis()
                    } else {
                        delay(250L)
                    }
                    continue
                }

                PrivateScreenType.PROFILE_VIDEO_GRID -> {
                    unknownFrames = 0
                    updatePillStatus("ভিডিও ধরে Select multiple...")
                    val longPressTarget = findFirstProfileVideoPoint(root, analysis.headerBottomY, screenW, screenH)
                    if (longPressTarget != null) {
                        dispatchLongPressGesture(longPressTarget.first, longPressTarget.second, 680L)
                        // Wait for popup menu ("Select multiple")
                        var popupFound = false
                        repeat(7) {
                            delay(180L)
                            val check = analyzePrivateScreen(screenW, screenH)
                            if (check.screenType == PrivateScreenType.SELECT_MULTIPLE_POPUP && check.selectMultipleNode != null) {
                                clickNodeFast(check.selectMultipleNode)
                                popupFound = true
                                return@repeat
                            } else if (check.screenType == PrivateScreenType.PUBLIC_POSTS_SCREEN) {
                                popupFound = true
                                return@repeat
                            }
                        }
                        if (popupFound) {
                            delay(650L)
                            emptyScrolls = 0
                            tapAttemptedInScroll = 0
                            gridRowOffset = 0
                            batchStartedAt = System.currentTimeMillis()
                        } else {
                            delay(350L)
                        }
                    } else {
                        if (analysis.isEmptyState) {
                            finishPrivateVideosComplete()
                            break
                        }
                        pauseAutomation("প্রোফাইল ভিডিও গ্রিড পাওয়া যায়নি")
                        delay(450L)
                    }
                    continue
                }

                PrivateScreenType.PUBLIC_POSTS_SCREEN -> {
                    unknownFrames = 0
                    if (analysis.isEmptyState && analysis.selectedCount == 0) {
                        finishPrivateVideosComplete()
                        break
                    }

                    val sawMaxCapToast = isRecentToastContaining(
                        keywords = listOf("up to 25", "max 25", "select up to"),
                        sinceMs = batchStartedAt
                    )

                    val effectiveSelected = maxOf(analysis.selectedCount, tapAttemptedInScroll)
                    val shouldSubmitBatch = analysis.selectedCount >= targetBatchSize ||
                        sawMaxCapToast ||
                        (effectiveSelected >= targetBatchSize && analysis.selectedCount > 0) ||
                        (emptyScrolls >= 2 && analysis.selectedCount > 0) ||
                        (emptyScrolls >= 2 && tapAttemptedInScroll > 0)

                    if (shouldSubmitBatch) {
                        val expectedBatch = if (analysis.selectedCount > 0) analysis.selectedCount else tapAttemptedInScroll.coerceAtMost(targetBatchSize)
                        val makeBtn = analysis.makePrivateNode
                        if (makeBtn != null) {
                            updatePillStatus("$expectedBatch টি ভিডিও প্রাইভেট হচ্ছে...")
                            val submitTime = System.currentTimeMillis()
                            clickNodeFast(makeBtn)

                            // Wait for optional confirm dialog OR "set to private" toast / UI refresh
                            var confirmedCount = 0
                            var completed = false
                            repeat(10) {
                                delay(280L)
                                if (tryClickConfirmMakePrivate()) {
                                    delay(350L)
                                }
                                val toastCount = parsePrivateSuccessToastCount(submitTime)
                                if (toastCount != null && toastCount > 0) {
                                    confirmedCount = toastCount
                                    completed = true
                                    return@repeat
                                }
                                val after = analyzePrivateScreen(screenW, screenH)
                                if (after.screenType == PrivateScreenType.PUBLIC_POSTS_SCREEN && after.selectedCount == 0 && it >= 2) {
                                    completed = true
                                    return@repeat
                                }
                                if (after.screenType == PrivateScreenType.PROFILE_VIDEO_GRID && it >= 2) {
                                    completed = true
                                    return@repeat
                                }
                            }

                            val finalBatch = when {
                                confirmedCount > 0 -> confirmedCount
                                completed -> expectedBatch
                                else -> expectedBatch
                            }
                            recordPrivateBatch(finalBatch)
                            tapAttemptedInScroll = 0
                            emptyScrolls = 0
                            gridRowOffset = 0
                            batchStartedAt = System.currentTimeMillis()
                            delay(850L)
                            continue
                        } else {
                            delay(250L)
                            continue
                        }
                    }

                    // Otherwise select more videos in this batch (up to 25)
                    val remainingToSelect = (targetBatchSize - effectiveSelected).coerceAtLeast(1)
                    val explicitNodes = findExplicitVideoSelectNodes(root, analysis.headerBottomY, analysis.footerTopY, screenW)
                    var clickedAny = false

                    if (explicitNodes.isNotEmpty()) {
                        var countNow = 0
                        for (node in explicitNodes) {
                            if (!isRunning || isPaused) break
                            if (countNow >= remainingToSelect) break
                            val r = Rect()
                            node.getBoundsInScreen(r)
                            val overlayRect = getOverlayScreenRect()
                            if (overlayRect != null && overlayRect.contains(r.centerX(), r.centerY())) continue
                            if (clickNodeFast(node)) {
                                clickedAny = true
                                countNow++
                                tapAttemptedInScroll++
                                updatePillStatus("সিলেক্ট: ${minOf(maxOf(analysis.selectedCount + countNow, tapAttemptedInScroll), targetBatchSize)}/25")
                                delay(105L)
                            }
                        }
                        if (clickedAny) {
                            emptyScrolls = 0
                            delay(220L)
                            val afterTap = analyzePrivateScreen(screenW, screenH)
                            if (afterTap.selectedCount < targetBatchSize && afterTap.selectedCount > 0 && countNow >= explicitNodes.size) {
                                performScrollDown(screenW, screenH)
                                delay(580L)
                            }
                            continue
                        }
                    } else {
                        // Compute exact 3-column grid top-right ○ selection circles inside Public posts screen
                        val targets = computeGridSelectionPoints(
                            screenW = screenW,
                            headerBottomY = analysis.headerBottomY,
                            footerTopY = analysis.footerTopY,
                            startRowIndex = gridRowOffset,
                            maxCount = remainingToSelect
                        )
                        val overlayRect = getOverlayScreenRect()
                        val validTargets = targets.filter { pt ->
                            overlayRect == null || !overlayRect.contains(pt.first.toInt(), pt.second.toInt())
                        }
                        if (validTargets.isNotEmpty()) {
                            val prevSelected = analysis.selectedCount
                            var tappedHere = 0
                            for ((tx, ty) in validTargets) {
                                if (!isRunning || isPaused) break
                                if (isRecentToastContaining(listOf("up to 25", "max 25", "select up to"), batchStartedAt)) {
                                    break
                                }
                                if (dispatchTapGesture(tx, ty)) {
                                    clickedAny = true
                                    tappedHere++
                                    tapAttemptedInScroll++
                                    val displaySel = minOf(prevSelected + tappedHere, targetBatchSize)
                                    updatePillStatus("সিলেক্ট: $displaySel/25")
                                    delay(115L)
                                }
                            }
                            delay(260L)
                            val checkAfter = analyzePrivateScreen(screenW, screenH)
                            if (checkAfter.selectedCount == prevSelected && prevSelected == 0 && tappedHere > 0) {
                                // Nothing got selected — likely empty grid area
                                emptyScrolls++
                                tapAttemptedInScroll = 0
                            } else if (checkAfter.selectedCount == prevSelected && prevSelected > 0) {
                                // Reached end of selectable videos on this screen
                                emptyScrolls++
                            } else {
                                emptyScrolls = 0
                                if (checkAfter.selectedCount > 0) {
                                    tapAttemptedInScroll = checkAfter.selectedCount
                                }
                            }

                            if (checkAfter.selectedCount < targetBatchSize && emptyScrolls < 2) {
                                gridRowOffset = 0
                                performScrollDown(screenW, screenH)
                                delay(620L)
                            }
                            continue
                        }
                    }

                    // If nothing clicked in this pass, scroll down or declare empty
                    emptyScrolls++
                    if (emptyScrolls >= 2 && analysis.selectedCount == 0 && tapAttemptedInScroll == 0) {
                        finishPrivateVideosComplete()
                        break
                    } else if (emptyScrolls < 2) {
                        performScrollDown(screenW, screenH)
                        delay(600L)
                    }
                }

                PrivateScreenType.WRONG_SUB_SCREEN -> {
                    val recovered = recoverToPublicPosts(screenW, screenH)
                    if (!recovered) {
                        pauseAutomation("Public posts-এ ফিরতে পারিনি")
                        delay(450L)
                    } else {
                        unknownFrames = 0
                        emptyScrolls = 0
                    }
                }

                PrivateScreenType.MAIN_HOME_NAV -> {
                    pauseAutomation("প্রোফাইল খুলে Resume চাপুন")
                    delay(450L)
                }

                PrivateScreenType.UNKNOWN -> {
                    unknownFrames++
                    if (unknownFrames >= 6) {
                        pauseAutomation("ভিডিও পেজ পাওয়া যায়নি")
                        unknownFrames = 0
                    }
                    delay(350L)
                }
            }
        }
    }

    private fun analyzePrivateScreen(screenW: Int, screenH: Int): PrivateScreenAnalysis {
        val roots = collectAllRoots()
        var hasPublicPostsHeader = false
        var hasCancelTop = false
        var hasMakePrivateBtn = false
        var makePrivateNode: AccessibilityNodeInfo? = null
        var selectMultipleNode: AccessibilityNodeInfo? = null
        var selectedCount = 0
        var hasEditProfile = false
        var hasShareProfile = false
        var hasBottomHomeNav = false
        var hasEmptyText = false
        var hasProfileNav = false
        var headerBottomY = (screenH * 0.14f).toInt()
        var footerTopY = (screenH * 0.87f).toInt()

        val selectedRegex = Regex("""(\d{1,3})\s*selected""", RegexOption.IGNORE_CASE)

        for (root in roots) {
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            var visited = 0
            while (queue.isNotEmpty() && visited < 550) {
                val node = queue.removeFirst()
                visited++
                val text = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()
                val lower = text.lowercase()
                val descLower = desc.lowercase()

                val rect = Rect()
                node.getBoundsInScreen(rect)

                if (lower == "select multiple" || descLower == "select multiple") {
                    selectMultipleNode = node
                }
                if (lower == "public posts" || descLower == "public posts") {
                    hasPublicPostsHeader = true
                    if (!rect.isEmpty && rect.bottom > headerBottomY && rect.bottom < screenH * 0.28f) {
                        headerBottomY = rect.bottom + dp(6)
                    }
                }
                if ((lower == "cancel" || descLower == "cancel") && !rect.isEmpty && rect.top < screenH * 0.18f && rect.centerX() > screenW * 0.55f) {
                    hasCancelTop = true
                    if (rect.bottom > headerBottomY && rect.bottom < screenH * 0.28f) {
                        headerBottomY = rect.bottom + dp(6)
                    }
                }
                if (lower == "make private" || descLower == "make private") {
                    hasMakePrivateBtn = true
                    makePrivateNode = node
                    if (!rect.isEmpty && rect.top > screenH * 0.65f && rect.top < footerTopY) {
                        footerTopY = rect.top - dp(8)
                    }
                }
                selectedRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { n ->
                    if (n > selectedCount) selectedCount = n
                    hasPublicPostsHeader = true
                    if (!rect.isEmpty && rect.bottom > headerBottomY && rect.bottom < screenH * 0.28f) {
                        headerBottomY = rect.bottom + dp(6)
                    }
                }
                if (lower.contains("edit profile") || lower == "edit") {
                    hasEditProfile = true
                }
                if (lower.contains("share profile")) {
                    hasShareProfile = true
                }
                if ((lower == "home" || descLower == "home") && rect.top > screenH * 0.80f) {
                    hasBottomHomeNav = true
                }
                if ((lower == "profile" || descLower == "profile") && rect.top > screenH * 0.80f) {
                    hasProfileNav = true
                }
                if (lower.contains("no public posts") ||
                    lower.contains("no videos yet") ||
                    lower.contains("no posts yet") ||
                    lower.contains("all videos are private") ||
                    lower.contains("share your first video")
                ) {
                    hasEmptyText = true
                }

                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.add(it) }
                }
            }
        }

        val screenType = when {
            selectMultipleNode != null -> PrivateScreenType.SELECT_MULTIPLE_POPUP
            hasMakePrivateBtn || (hasPublicPostsHeader && hasCancelTop) || selectedCount > 0 -> PrivateScreenType.PUBLIC_POSTS_SCREEN
            hasEditProfile || hasShareProfile -> PrivateScreenType.PROFILE_VIDEO_GRID
            hasBottomHomeNav && hasProfileNav -> PrivateScreenType.MAIN_HOME_NAV
            roots.isNotEmpty() -> PrivateScreenType.WRONG_SUB_SCREEN
            else -> PrivateScreenType.UNKNOWN
        }

        return PrivateScreenAnalysis(
            screenType = screenType,
            selectedCount = selectedCount,
            makePrivateNode = makePrivateNode,
            selectMultipleNode = selectMultipleNode,
            headerBottomY = headerBottomY.coerceIn((screenH * 0.08f).toInt(), (screenH * 0.72f).toInt()),
            footerTopY = footerTopY.coerceIn((screenH * 0.45f).toInt(), (screenH * 0.94f).toInt()),
            isEmptyState = hasEmptyText
        )
    }

    private fun tryClickConfirmMakePrivate(): Boolean {
        val roots = collectAllRoots()
        for (root in roots) {
            val hasConfirmContext = findTextContaining(root, listOf("set to private", "make these", "make selected", "private?")) != null
            if (!hasConfirmContext) continue
            val confirmBtn = findExactTextNode(root, setOf("make private", "confirm", "yes", "ok"))
            if (confirmBtn != null) {
                return clickNodeFast(confirmBtn)
            }
        }
        return false
    }

    private fun findTextContaining(root: AccessibilityNodeInfo, keywords: List<String>): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var count = 0
        while (queue.isNotEmpty() && count < 320) {
            val node = queue.removeFirst()
            count++
            val t = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val d = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            if (keywords.any { t.contains(it) || d.contains(it) }) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun findFirstProfileVideoPoint(
        root: AccessibilityNodeInfo?,
        headerBottomY: Int,
        screenW: Int,
        screenH: Int
    ): Pair<Float, Float>? {
        // Prefer an actual video thumbnail node inside the profile 3-column grid
        if (root != null) {
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            var visited = 0
            val gridCandidates = mutableListOf<Rect>()
            while (queue.isNotEmpty() && visited < 500) {
                val node = queue.removeFirst()
                visited++
                val r = Rect()
                node.getBoundsInScreen(r)
                val looksLikeTile = r.width() in (screenW * 0.24f).toInt()..(screenW * 0.40f).toInt() &&
                    r.height() in (screenW * 0.28f).toInt()..(screenW * 0.65f).toInt() &&
                    r.top > screenH * 0.28f &&
                    r.bottom < screenH * 0.90f &&
                    (node.isClickable || node.isLongClickable)
                if (looksLikeTile) {
                    gridCandidates.add(r)
                }
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.add(it) }
                }
            }
            val best = gridCandidates.minWithOrNull(compareBy({ it.top / 40 }, { it.left }))
            if (best != null) {
                return best.exactCenterX() to best.exactCenterY()
            }
        }
        // Fallback: first column of profile video grid
        return (screenW * 0.17f) to (screenH * 0.62f).coerceAtLeast(headerBottomY + dp(80).toFloat())
    }

    private fun findExplicitVideoSelectNodes(
        root: AccessibilityNodeInfo?,
        headerBottomY: Int,
        footerTopY: Int,
        screenW: Int
    ): List<AccessibilityNodeInfo> {
        if (root == null) return emptyList()
        val found = mutableListOf<Pair<Rect, AccessibilityNodeInfo>>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 650) {
            val node = queue.removeFirst()
            visited++
            val r = Rect()
            node.getBoundsInScreen(r)
            if (r.isEmpty || r.top < headerBottomY || r.bottom > footerTopY) {
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.add(it) }
                }
                continue
            }
            val cls = node.className?.toString().orEmpty().lowercase()
            val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            val isUncheckedSelector = (node.isCheckable && !node.isChecked) ||
                ((cls.contains("checkbox") || cls.contains("radiobutton")) && !node.isChecked) ||
                (desc.contains("not selected") || desc.contains("unselected") || desc == "select")

            if (isUncheckedSelector && r.width() <= (screenW * 0.25f).toInt() && r.height() <= (screenW * 0.25f).toInt()) {
                found.add(r to node)
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return found
            .sortedWith(compareBy({ it.first.top / 40 }, { it.first.left }))
            .map { it.second }
    }

    private fun computeGridSelectionPoints(
        screenW: Int,
        headerBottomY: Int,
        footerTopY: Int,
        startRowIndex: Int,
        maxCount: Int
    ): List<Pair<Float, Float>> {
        val points = mutableListOf<Pair<Float, Float>>()
        val cols = 3
        val tileW = screenW / cols.toFloat()
        val tileH = tileW * 1.33f
        val startY = headerBottomY + dp(20).toFloat()
        val safeEndY = footerTopY - dp(16).toFloat()
        if (safeEndY <= startY) return emptyList()

        val maxRows = ((safeEndY - startY) / tileH).toInt().coerceAtLeast(1)
        for (row in startRowIndex until maxRows) {
            val circleY = startY + row * tileH + dp(12).toFloat()
            if (circleY > safeEndY) break
            for (col in 0 until cols) {
                if (points.size >= maxCount) return points
                val circleX = (col + 1) * tileW - dp(18).toFloat()
                points.add(circleX to circleY)
            }
        }
        return points
    }

    private suspend fun recoverToPublicPosts(screenW: Int, screenH: Int): Boolean {
        updatePillStatus("ব্যাক করে ফিরছে...")
        repeat(3) {
            if (!isRunning || isPaused) return false
            performGlobalAction(GLOBAL_ACTION_BACK)
            delay(520L)
            val check = analyzePrivateScreen(screenW, screenH)
            if (check.screenType == PrivateScreenType.PUBLIC_POSTS_SCREEN ||
                check.screenType == PrivateScreenType.PROFILE_VIDEO_GRID ||
                check.screenType == PrivateScreenType.SELECT_MULTIPLE_POPUP
            ) {
                updatePillStatus("ফিরে এসেছে — রিজিউম হচ্ছে...")
                delay(250L)
                return true
            }
            if (check.screenType == PrivateScreenType.MAIN_HOME_NAV) {
                return false
            }
        }
        return false
    }

    private fun isRecentToastContaining(keywords: List<String>, sinceMs: Long): Boolean {
        if (lastTikTokToastAt <= sinceMs || lastTikTokToastAt == 0L) return false
        val lower = lastTikTokToastText.lowercase()
        return keywords.any { lower.contains(it) }
    }

    private fun parsePrivateSuccessToastCount(sinceMs: Long): Int? {
        if (lastTikTokToastAt < sinceMs || lastTikTokToastAt == 0L) return null
        val lower = lastTikTokToastText.lowercase()
        if (!lower.contains("set to private") && !lower.contains("private")) return null
        return Regex("""(\d{1,3})""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun recordPrivateBatch(batchCount: Int) {
        if (batchCount <= 0) return
        sessionCount += batchCount
        pendingPersistCount += batchCount
        pendingPrivateDelta += batchCount
        lastSuccessLabel = "$batchCount টি ভিডিও প্রাইভেট"
        lastSuccessMode = AutoClearMode.PRIVATE_VIDEO
        flushPendingStats()
        updateOverlayAppearance()
    }

    private fun finishPrivateVideosComplete() {
        flushPendingStats()
        val acc = store.loadAccount()
        if (acc.connected) {
            store.saveAccount(acc.copy(totalPublicVideos = 0))
        }
        val cfg = store.loadConfig()
        val cnt = store.loadCounters()
        AutoClearBridge.updateState {
            it.copy(
                sessionRemoved = sessionCount,
                dailyUsed = cnt.effectivePrivateVideoToday,
                dailyLimit = cfg.privateVideoDailyLimit,
                statusTextBn = "সম্পন্ন! সব ভিডিও প্রাইভেট"
            )
        }
        stopAutomation()
        updatePillStatus("সম্পন্ন! সব ভিডিও প্রাইভেট")
    }

    private fun dispatchLongPressGesture(x: Float, y: Float, durationMs: Long = 650L): Boolean {
        return try {
            val path = Path().apply { moveTo(x, y) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
            dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
        } catch (_: Exception) {
            false
        }
    }

    // =========================================================================
    // INBOX CHAT AUTO-DELETE ENGINE (Skip Pinned/Unpin + System Rows + Protected List)
    // =========================================================================

    private suspend fun runInboxDeleteLoop() {
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels

        var emptyScrolls = 0
        var unknownFrames = 0
        var lastActionTitle = "Chat"

        while (serviceScope.isActive && isRunning) {
            if (isPaused) {
                delay(220L)
                continue
            }
            if (!checkLimitsOrStop(AutoClearMode.INBOX_DELETE)) break

            val root = rootInActiveWindow
            val pkg = root?.packageName?.toString().orEmpty()
            if (pkg.isNotBlank() && pkg !in AutoClearBridge.TIKTOK_PACKAGES) {
                pauseAutomation("TikTok অ্যাপে ফিরে যান")
                delay(350L)
                continue
            }

            val analysis = analyzeInboxScreen(screenW, screenH)

            when (analysis.screenType) {
                InboxScreenType.DELETE_DIALOG -> {
                    unknownFrames = 0
                    val confirmBtn = analysis.confirmDeleteNode
                    if (confirmBtn != null) {
                        clickNodeFast(confirmBtn)
                        delay(380L)
                        recordInboxDeleteSuccess(lastActionTitle)
                        emptyScrolls = 0
                    } else {
                        delay(200L)
                    }
                    continue
                }

                InboxScreenType.CONTEXT_MENU -> {
                    unknownFrames = 0
                    if (analysis.isPinnedInMenu) {
                        // Double-layer safety: "Unpin" present => pinned chat, NEVER delete!
                        updatePillStatus("পিন চ্যাট বাদ: ${lastActionTitle.take(16)}")
                        skippedInboxRowKeys.add(lastActionTitle.lowercase())
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        delay(320L)
                    } else if (analysis.deleteMenuNode != null) {
                        clickNodeFast(analysis.deleteMenuNode)
                        var confirmed = false
                        repeat(7) {
                            delay(150L)
                            val dlg = analyzeInboxScreen(screenW, screenH)
                            if (dlg.screenType == InboxScreenType.DELETE_DIALOG && dlg.confirmDeleteNode != null) {
                                clickNodeFast(dlg.confirmDeleteNode)
                                confirmed = true
                                return@repeat
                            }
                        }
                        if (confirmed) {
                            delay(380L)
                            recordInboxDeleteSuccess(lastActionTitle)
                            emptyScrolls = 0
                        } else {
                            performGlobalAction(GLOBAL_ACTION_BACK)
                            delay(280L)
                        }
                    } else {
                        skippedInboxRowKeys.add(lastActionTitle.lowercase())
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        delay(280L)
                    }
                    continue
                }

                InboxScreenType.INBOX_LIST -> {
                    unknownFrames = 0
                    val candidate = findNextInboxChatCandidate(
                        screenW = screenW,
                        screenH = screenH,
                        headerBottomY = analysis.headerBottomY,
                        bottomNavTopY = analysis.bottomNavTopY
                    )
                    if (candidate == null) {
                        emptyScrolls++
                        if (emptyScrolls >= 3) {
                            finishInboxDeleteComplete()
                            break
                        }
                        updatePillStatus("পরবর্তী চ্যাট খোঁজা হচ্ছে...")
                        performScrollDown(screenW, screenH)
                        delay(650L)
                        continue
                    }

                    lastActionTitle = candidate.title
                    updatePillStatus("চেক করছে: ${candidate.title.take(18)}")
                    val pressed = dispatchLongPressGesture(candidate.pressX, candidate.pressY, 620L)
                    if (!pressed) {
                        skippedInboxRowKeys.add(candidate.rowKey)
                        delay(220L)
                        continue
                    }

                    // Wait for context popup menu ("Pin"/"Unpin" + "Delete")
                    var handledPopup = false
                    repeat(7) {
                        delay(150L)
                        if (!isRunning || isPaused) return@repeat
                        val popup = analyzeInboxScreen(screenW, screenH)
                        if (popup.screenType == InboxScreenType.CONTEXT_MENU) {
                            handledPopup = true
                            if (popup.isPinnedInMenu) {
                                // Pinned chat detected via "Unpin" option -> SKIP safely!
                                skippedInboxRowKeys.add(candidate.rowKey)
                                skippedInboxRowKeys.add(candidate.title.lowercase())
                                updatePillStatus("পিন চ্যাট বাদ: ${candidate.title.take(16)}")
                                performGlobalAction(GLOBAL_ACTION_BACK)
                                delay(340L)
                            } else if (popup.deleteMenuNode != null) {
                                clickNodeFast(popup.deleteMenuNode)
                                // Poll for "Delete this chat?" confirmation modal
                                var deleted = false
                                repeat(7) {
                                    delay(145L)
                                    val dlg = analyzeInboxScreen(screenW, screenH)
                                    if (dlg.screenType == InboxScreenType.DELETE_DIALOG && dlg.confirmDeleteNode != null) {
                                        clickNodeFast(dlg.confirmDeleteNode)
                                        deleted = true
                                        return@repeat
                                    }
                                }
                                if (deleted) {
                                    delay(400L)
                                    recordInboxDeleteSuccess(candidate.title)
                                    emptyScrolls = 0
                                } else {
                                    performGlobalAction(GLOBAL_ACTION_BACK)
                                    skippedInboxRowKeys.add(candidate.rowKey)
                                    delay(260L)
                                }
                            } else {
                                skippedInboxRowKeys.add(candidate.rowKey)
                                performGlobalAction(GLOBAL_ACTION_BACK)
                                delay(260L)
                            }
                            return@repeat
                        } else if (popup.screenType == InboxScreenType.DELETE_DIALOG && popup.confirmDeleteNode != null) {
                            handledPopup = true
                            clickNodeFast(popup.confirmDeleteNode)
                            delay(400L)
                            recordInboxDeleteSuccess(candidate.title)
                            emptyScrolls = 0
                            return@repeat
                        }
                    }

                    if (!handledPopup && isRunning && !isPaused) {
                        // Dismiss anything unintended (e.g., if a system row didn't show menu)
                        skippedInboxRowKeys.add(candidate.rowKey)
                        val checkNow = analyzeInboxScreen(screenW, screenH)
                        if (checkNow.screenType == InboxScreenType.WRONG_SUB_SCREEN) {
                            recoverToInboxList(screenW, screenH)
                        }
                        delay(200L)
                    }
                }

                InboxScreenType.WRONG_SUB_SCREEN -> {
                    val recovered = recoverToInboxList(screenW, screenH)
                    if (!recovered) {
                        pauseAutomation("Inbox-এ ফিরতে পারিনি — বিরতি")
                        delay(420L)
                    } else {
                        unknownFrames = 0
                    }
                }

                InboxScreenType.UNKNOWN -> {
                    unknownFrames++
                    if (unknownFrames >= 6) {
                        pauseAutomation("TikTok Inbox পাওয়া যায়নি")
                        unknownFrames = 0
                    }
                    delay(350L)
                }
            }
        }
    }

    private fun analyzeInboxScreen(screenW: Int, screenH: Int): InboxScreenAnalysis {
        val roots = collectAllRoots()
        var hasInboxHeader = false
        var hasBottomNavInbox = false
        var hasBottomNavHome = false
        var hasDeleteThisChat = false
        var hasCannotBeUndone = false
        var hasCancelBtn = false
        var dialogDeleteNode: AccessibilityNodeInfo? = null

        var hasMenuPin = false
        var hasMenuUnpin = false
        var hasMenuArchive = false
        var hasMenuMute = false
        var hasMenuReport = false
        var menuDeleteNode: AccessibilityNodeInfo? = null

        var headerBottomY = (screenH * 0.20f).toInt()
        var bottomNavTopY = (screenH * 0.87f).toInt()

        for (root in roots) {
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            var visited = 0
            while (queue.isNotEmpty() && visited < 550) {
                val node = queue.removeFirst()
                visited++
                val text = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()
                val lower = text.lowercase()
                val descLower = desc.lowercase()

                val r = Rect()
                node.getBoundsInScreen(r)

                if ((lower == "inbox" || descLower == "inbox") && !r.isEmpty) {
                    if (r.top < screenH * 0.16f) {
                        hasInboxHeader = true
                        if (r.bottom + dp(6) > headerBottomY && r.bottom < screenH * 0.25f) {
                            headerBottomY = r.bottom + dp(6)
                        }
                    } else if (r.top > screenH * 0.80f) {
                        hasBottomNavInbox = true
                        if (r.top - dp(6) < bottomNavTopY && r.top > screenH * 0.72f) {
                            bottomNavTopY = r.top - dp(6)
                        }
                    }
                }
                if ((lower == "home" || descLower == "home") && !r.isEmpty && r.top > screenH * 0.80f) {
                    hasBottomNavHome = true
                }
                if (lower == "create" && !r.isEmpty && r.top < screenH * 0.28f && r.left < screenW * 0.30f) {
                    if (r.bottom + dp(12) > headerBottomY && r.bottom < screenH * 0.35f) {
                        headerBottomY = r.bottom + dp(12)
                    }
                }
                if ((lower.contains("new followers have moved") || lower.contains("find it in activity")) && !r.isEmpty && r.top < screenH * 0.38f) {
                    if (r.bottom + dp(10) > headerBottomY && r.bottom < screenH * 0.42f) {
                        headerBottomY = r.bottom + dp(10)
                    }
                }

                // Dialog detection
                if (lower.contains("delete this chat") || lower.contains("delete chat")) {
                    hasDeleteThisChat = true
                }
                if (lower.contains("cannot be undone") || lower.contains("action cannot be undone")) {
                    hasCannotBeUndone = true
                }
                if (lower == "cancel" || descLower == "cancel") {
                    hasCancelBtn = true
                }

                // Popup context menu detection
                if (lower == "pin" || descLower == "pin") hasMenuPin = true
                if (lower == "unpin" || descLower == "unpin") hasMenuUnpin = true
                if (lower == "archive" || descLower == "archive") hasMenuArchive = true
                if (lower == "mute" || descLower == "mute") hasMenuMute = true
                if (lower == "report" || descLower == "report") hasMenuReport = true

                if (lower == "delete" || descLower == "delete") {
                    // Dialog delete sits on right half near middle-bottom; popup delete sits inside menu list
                    if (dialogDeleteNode == null && !r.isEmpty && r.centerX() > screenW * 0.45f) {
                        dialogDeleteNode = node
                    }
                    if (menuDeleteNode == null && !r.isEmpty) {
                        menuDeleteNode = node
                    }
                }

                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.add(it) }
                }
            }
        }

        val isDeleteDialog = hasDeleteThisChat || (hasCannotBeUndone && hasCancelBtn && dialogDeleteNode != null)
        val isContextMenu = !isDeleteDialog &&
            (hasMenuPin || hasMenuUnpin || hasMenuArchive) &&
            (menuDeleteNode != null || hasMenuMute || hasMenuReport)

        val screenType = when {
            isDeleteDialog -> InboxScreenType.DELETE_DIALOG
            isContextMenu -> InboxScreenType.CONTEXT_MENU
            hasInboxHeader || (hasBottomNavInbox && hasBottomNavHome) -> InboxScreenType.INBOX_LIST
            roots.isNotEmpty() -> InboxScreenType.WRONG_SUB_SCREEN
            else -> InboxScreenType.UNKNOWN
        }

        return InboxScreenAnalysis(
            screenType = screenType,
            isPinnedInMenu = hasMenuUnpin,
            deleteMenuNode = menuDeleteNode,
            confirmDeleteNode = dialogDeleteNode ?: menuDeleteNode,
            headerBottomY = headerBottomY.coerceIn((screenH * 0.10f).toInt(), (screenH * 0.42f).toInt()),
            bottomNavTopY = bottomNavTopY.coerceIn((screenH * 0.72f).toInt(), (screenH * 0.94f).toInt())
        )
    }

    private fun findNextInboxChatCandidate(
        screenW: Int,
        screenH: Int,
        headerBottomY: Int,
        bottomNavTopY: Int
    ): InboxChatCandidate? {
        val roots = collectAllRoots()
        val minRowW = (screenW * 0.68f).toInt()
        val minRowH = dp(48)
        val maxRowH = dp(122)
        val overlayRect = getOverlayScreenRect()

        val candidates = mutableListOf<InboxChatCandidate>()
        val seenRectTops = mutableSetOf<Int>()

        for (root in roots) {
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            var visited = 0
            while (queue.isNotEmpty() && visited < 650) {
                val node = queue.removeFirst()
                visited++
                val r = Rect()
                node.getBoundsInScreen(r)

                if (!r.isEmpty &&
                    r.width() >= minRowW &&
                    r.height() in minRowH..maxRowH &&
                    r.top >= headerBottomY &&
                    r.bottom <= bottomNavTopY &&
                    (node.isClickable || node.isLongClickable)
                ) {
                    val bucketTop = r.top / 20
                    if (bucketTop !in seenRectTops) {
                        val sb = StringBuilder()
                        val descSb = StringBuilder()
                        gatherTextAndDesc(node, sb, descSb, 0)
                        val rowText = sb.toString().trim()
                        val rowDesc = descSb.toString().trim()
                        val combinedLower = "$rowText $rowDesc".lowercase()

                        if (rowText.isNotBlank() && !shouldSkipInboxRow(combinedLower)) {
                            val titleLine = extractFirstMeaningfulTitle(node).ifBlank { rowText.take(36) }
                            val key = titleLine.lowercase().trim()
                            if (key.isNotBlank() && key !in skippedInboxRowKeys) {
                                // Long-press center-left (42% X) to avoid hitting the right camera button
                                val pressX = screenW * 0.42f
                                val pressY = r.exactCenterY()
                                val underOverlay = overlayRect != null && overlayRect.contains(pressX.toInt(), pressY.toInt())
                                if (!underOverlay) {
                                    seenRectTops.add(bucketTop)
                                    candidates.add(
                                        InboxChatCandidate(
                                            rowKey = key,
                                            title = titleLine,
                                            pressX = pressX,
                                            pressY = pressY,
                                            rowTop = r.top
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.add(it) }
                }
            }
        }

        return candidates.minByOrNull { it.rowTop }
    }

    private fun shouldSkipInboxRow(combinedLower: String): Boolean {
        val systemKeywords = listOf(
            "activity & new followers",
            "new followers have moved",
            "find it in activity",
            "system notifications",
            "creator updates",
            "tiktok shop",
            "shop orders",
            "monetization",
            "account updates",
            "privacy updates",
            "liked your photo",
            "liked your video",
            "started following you",
            "pinned",
            "unpin"
        )
        if (systemKeywords.any { combinedLower.contains(it) }) return true
        if (cachedInboxProtectedNames.any { prot -> prot.isNotBlank() && combinedLower.contains(prot) }) return true
        if (skippedInboxRowKeys.any { skipped -> skipped.length >= 2 && combinedLower.contains(skipped) }) return true
        return false
    }

    private fun extractFirstMeaningfulTitle(node: AccessibilityNodeInfo): String {
        val texts = mutableListOf<String>()
        collectTextsList(node, texts, 0)
        return texts.firstOrNull { t ->
            val low = t.lowercase()
            t.length >= 2 &&
                !low.startsWith("say hi to") &&
                low != "sent" &&
                low != "sent today" &&
                low != "seen" &&
                low != "now" &&
                !Regex("""^\d+[smhdw]$""").matches(low)
        }.orEmpty()
    }

    private fun collectTextsList(node: AccessibilityNodeInfo?, out: MutableList<String>, depth: Int) {
        if (node == null || depth > 5 || out.size >= 8) return
        val t = node.text?.toString()?.trim().orEmpty()
        if (t.isNotBlank()) out.add(t)
        for (i in 0 until node.childCount) {
            collectTextsList(node.getChild(i), out, depth + 1)
        }
    }

    private fun gatherTextAndDesc(
        node: AccessibilityNodeInfo?,
        textOut: StringBuilder,
        descOut: StringBuilder,
        depth: Int
    ) {
        if (node == null || depth > 5 || textOut.length > 160) return
        val t = node.text?.toString()?.trim().orEmpty()
        val d = node.contentDescription?.toString()?.trim().orEmpty()
        if (t.isNotBlank()) textOut.append(t).append(' ')
        if (d.isNotBlank()) descOut.append(d).append(' ')
        for (i in 0 until node.childCount) {
            gatherTextAndDesc(node.getChild(i), textOut, descOut, depth + 1)
        }
    }

    private suspend fun recoverToInboxList(screenW: Int, screenH: Int): Boolean {
        updatePillStatus("ব্যাক করে Inbox-এ ফিরছে...")
        repeat(3) {
            if (!isRunning || isPaused) return false
            performGlobalAction(GLOBAL_ACTION_BACK)
            delay(500L)
            val check = analyzeInboxScreen(screenW, screenH)
            if (check.screenType == InboxScreenType.INBOX_LIST) {
                updatePillStatus("Inbox-এ ফিরে এসেছে...")
                delay(240L)
                return true
            }
        }
        return false
    }

    private fun recordInboxDeleteSuccess(chatTitle: String) {
        sessionCount++
        pendingPersistCount++
        pendingInboxDelta++
        lastSuccessLabel = chatTitle.take(40)
        lastSuccessMode = AutoClearMode.INBOX_DELETE
        flushPendingStats()
        updateOverlayAppearance()
    }

    private fun finishInboxDeleteComplete() {
        flushPendingStats()
        val cfg = store.loadConfig()
        val cnt = store.loadCounters()
        AutoClearBridge.updateState {
            it.copy(
                sessionRemoved = sessionCount,
                dailyUsed = cnt.effectiveInboxDeleteToday,
                dailyLimit = cfg.inboxDeleteDailyLimit,
                statusTextBn = "সম্পন্ন! সব সাধারণ চ্যাট ডিলিট"
            )
        }
        stopAutomation()
        updatePillStatus("সম্পন্ন! সব সাধারণ চ্যাট ডিলিট")
    }

    // =========================================================================
    // HELPERS: Node Search, Gestures, Whitelist, Counters
    // =========================================================================

    private fun collectAllRoots(): List<AccessibilityNodeInfo> {
        val roots = mutableListOf<AccessibilityNodeInfo>()
        try {
            windows?.forEach { win ->
                val r = win.root ?: return@forEach
                if (r.packageName?.toString() in AutoClearBridge.TIKTOK_PACKAGES) {
                    roots.add(r)
                }
            }
        } catch (_: Exception) {
            // ignore
        }
        rootInActiveWindow?.let { active ->
            if (roots.none { it == active }) roots.add(active)
        }
        return roots
    }

    private fun findExactTextNode(root: AccessibilityNodeInfo, accepted: Set<String>): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var count = 0
        while (queue.isNotEmpty() && count < 300) {
            val node = queue.removeFirst()
            count++
            val t = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val d = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            if (t in accepted || d in accepted) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun collectRowText(buttonNode: AccessibilityNodeInfo): String {
        val sb = StringBuilder()
        var current: AccessibilityNodeInfo? = buttonNode.parent
        var depth = 0
        while (current != null && depth < 2) {
            gatherText(current, sb, 0)
            if (sb.length > 6) break
            current = current.parent
            depth++
        }
        return sb.toString().trim()
    }

    private fun gatherText(node: AccessibilityNodeInfo?, sb: StringBuilder, depth: Int) {
        if (node == null || depth > 4 || sb.length > 120) return
        val t = node.text?.toString()?.trim().orEmpty()
        if (t.isNotBlank()) sb.append(t).append(' ')
        for (i in 0 until node.childCount) {
            gatherText(node.getChild(i), sb, depth + 1)
        }
    }

    private fun clickFollowButtonOnly(node: AccessibilityNodeInfo, screenW: Int): Boolean {
        // Refresh to verify TikTok hasn't recycled/shifted this row into a username or "Follow back" button
        val refreshedOk = try {
            node.refresh()
        } catch (_: Exception) {
            false
        }
        if (!refreshedOk) return false

        val label = node.text?.toString()?.trim().orEmpty()
            .ifBlank { node.contentDescription?.toString()?.trim().orEmpty() }
            .lowercase()
        if (label != "following" && label != "requested" && label != "friends") {
            return false
        }

        val maxParentWidth = (screenW * 0.46f).toInt()
        var clickable: AccessibilityNodeInfo? = node
        var depth = 0
        while (clickable != null && depth < 4) {
            val pRect = Rect()
            clickable.getBoundsInScreen(pRect)
            // Stop before ever clicking a full-width user row container (which opens their profile)
            if (pRect.width() > maxParentWidth) break
            if (clickable.isClickable && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            clickable = clickable.parent
            depth++
        }

        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.isEmpty || rect.centerX() < screenW * 0.50f || rect.width() > maxParentWidth) {
            return false
        }
        val overlayRect = getOverlayScreenRect()
        if (overlayRect != null && overlayRect.contains(rect.centerX(), rect.centerY())) {
            return false
        }
        return dispatchTapGesture(rect.exactCenterX(), rect.exactCenterY())
    }

    private fun clickNodeFast(node: AccessibilityNodeInfo): Boolean {
        var clickable: AccessibilityNodeInfo? = node
        var depth = 0
        while (clickable != null && depth < 4) {
            if (clickable.isClickable && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            clickable = clickable.parent
            depth++
        }
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.isEmpty) return false
        return dispatchTapGesture(rect.exactCenterX(), rect.exactCenterY())
    }

    private fun clickNodeOrGesture(node: AccessibilityNodeInfo): Boolean = clickNodeFast(node)

    private fun dispatchTapGesture(x: Float, y: Float): Boolean {
        return try {
            val path = Path().apply { moveTo(x, y) }
            val durationMs = if (cachedDelayMs < 60L) 20L else 45L
            val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
            dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
        } catch (_: Exception) {
            false
        }
    }

    private fun performScrollDown(screenW: Int, screenH: Int) {
        try {
            val x = screenW * 0.50f
            val path = Path().apply {
                moveTo(x, screenH * 0.80f)
                lineTo(x, screenH * 0.18f)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 180L)
            dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
        } catch (_: Exception) {
            // ignore
        }
    }

    private fun getOverlayScreenRect(): Rect? {
        val v = overlayView ?: return null
        return try {
            val loc = IntArray(2)
            v.getLocationOnScreen(loc)
            if (v.width <= 0 || v.height <= 0) null
            else Rect(loc[0] - 8, loc[1] - 8, loc[0] + v.width + 8, loc[1] + v.height + 8)
        } catch (_: Exception) {
            null
        }
    }

    private fun performSwipeUpNextVideo(screenW: Int, screenH: Int) {
        try {
            val x = screenW * 0.50f
            val path = Path().apply {
                moveTo(x, screenH * 0.80f)
                lineTo(x, screenH * 0.18f)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 300L)
            dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
        } catch (_: Exception) {
            // ignore
        }
    }

    private fun loadWhitelistedHandles(): Set<String> {
        return try {
            store.loadFollowing()
                .filter { it.whitelisted }
                .map { it.username.trim().removePrefix("@").lowercase() }
                .filter { it.isNotBlank() }
                .toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun checkLimitsOrStop(mode: AutoClearMode): Boolean {
        val cfg = store.loadConfig()
        val cnt = store.loadCounters()
        if (!cfg.queueEnabled) {
            stopAutomation()
            updatePillStatus("অ্যাডমিন বন্ধ রেখেছেন")
            return false
        }
        val dailyLeft = when (mode) {
            AutoClearMode.FOLLOW -> (cnt.remainingFollowToday(cfg) - pendingFollowDelta).coerceAtLeast(0)
            AutoClearMode.REPOST -> (cnt.remainingRepostToday(cfg) - pendingRepostDelta).coerceAtLeast(0)
            AutoClearMode.PRIVATE_VIDEO -> (cnt.remainingPrivateVideoToday(cfg) - pendingPrivateDelta).coerceAtLeast(0)
            AutoClearMode.INBOX_DELETE -> (cnt.remainingInboxDeleteToday(cfg) - pendingInboxDelta).coerceAtLeast(0)
        }
        if (dailyLeft <= 0) {
            stopAutomation()
            updatePillStatus("আজকের লিমিট পূর্ণ!")
            return false
        }
        val pendingAll = pendingFollowDelta + pendingRepostDelta + pendingPrivateDelta + pendingInboxDelta
        if (cnt.remainingThisHour(cfg) - pendingAll <= 0) {
            stopAutomation()
            updatePillStatus("ঘণ্টার লিমিট পূর্ণ!")
            return false
        }
        return true
    }

    private fun recordSuccessFast(mode: AutoClearMode, targetLabel: String) {
        sessionCount++
        pendingPersistCount++
        when (mode) {
            AutoClearMode.FOLLOW -> pendingFollowDelta++
            AutoClearMode.REPOST -> pendingRepostDelta++
            AutoClearMode.PRIVATE_VIDEO -> pendingPrivateDelta++
            AutoClearMode.INBOX_DELETE -> pendingInboxDelta++
        }
        lastSuccessLabel = targetLabel
        lastSuccessMode = mode

        val now = System.currentTimeMillis()
        if (now - lastPillRefreshAt >= 100L) {
            lastPillRefreshAt = now
            countLabelView?.text = "$sessionCount"
        }
        val flushThreshold = when {
            cachedDelayMs <= 40L -> 25
            cachedDelayMs <= 180L -> 10
            else -> 6
        }
        if (pendingPersistCount >= flushThreshold) {
            flushPendingStats()
        }
    }

    private fun flushPendingStats() {
        val fDelta = pendingFollowDelta
        val rDelta = pendingRepostDelta
        val pDelta = pendingPrivateDelta
        val iDelta = pendingInboxDelta
        val totalDelta = fDelta + rDelta + pDelta + iDelta
        if (totalDelta <= 0) return

        pendingPersistCount = 0
        pendingFollowDelta = 0
        pendingRepostDelta = 0
        pendingPrivateDelta = 0
        pendingInboxDelta = 0

        val cfg = store.loadConfig()
        val old = store.loadCounters()
        val nextCnt = DailyCounters(
            dateKey = currentDateKey(),
            followRemovedToday = old.effectiveFollowToday + fDelta,
            repostRemovedToday = old.effectiveRepostToday + rDelta,
            privateVideoToday = old.effectivePrivateVideoToday + pDelta,
            inboxDeleteToday = old.effectiveInboxDeleteToday + iDelta,
            hourWindowKey = currentHourWindowKey(),
            hourCount = old.effectiveHourCount + totalDelta
        )
        store.saveCounters(nextCnt)

        val acc = store.loadAccount()
        if (acc.connected) {
            val updatedAcc = acc.copy(
                totalFollowing = (acc.totalFollowing - fDelta).coerceAtLeast(0),
                totalReposts = (acc.totalReposts - rDelta).coerceAtLeast(0),
                totalPublicVideos = (acc.totalPublicVideos - pDelta).coerceAtLeast(0)
            )
            store.saveAccount(updatedAcc)
        }

        val logAction = when (lastSuccessMode) {
            AutoClearMode.FOLLOW -> LogActionType.UNFOLLOW
            AutoClearMode.REPOST -> LogActionType.REPOST_REMOVE
            AutoClearMode.PRIVATE_VIDEO -> LogActionType.VIDEO_PRIVATE
            AutoClearMode.INBOX_DELETE -> LogActionType.INBOX_DELETE
        }
        store.appendLog(
            action = logAction,
            target = if (totalDelta > 1 && lastSuccessMode != AutoClearMode.PRIVATE_VIDEO && lastSuccessMode != AutoClearMode.INBOX_DELETE) {
                "${lastSuccessLabel.take(40)} (+${totalDelta - 1})"
            } else {
                lastSuccessLabel.take(60)
            },
            status = LogResultStatus.SUCCESS,
            mode = cfg.activeMode
        )

        val used = when (lastSuccessMode) {
            AutoClearMode.FOLLOW -> nextCnt.effectiveFollowToday
            AutoClearMode.REPOST -> nextCnt.effectiveRepostToday
            AutoClearMode.PRIVATE_VIDEO -> nextCnt.effectivePrivateVideoToday
            AutoClearMode.INBOX_DELETE -> nextCnt.effectiveInboxDeleteToday
        }
        val limit = when (lastSuccessMode) {
            AutoClearMode.FOLLOW -> cfg.activeFollowDailyLimit
            AutoClearMode.REPOST -> cfg.repostDailyLimit
            AutoClearMode.PRIVATE_VIDEO -> cfg.privateVideoDailyLimit
            AutoClearMode.INBOX_DELETE -> cfg.inboxDeleteDailyLimit
        }
        AutoClearBridge.updateState {
            it.copy(
                sessionRemoved = sessionCount,
                dailyUsed = used,
                dailyLimit = limit,
                statusTextBn = when (lastSuccessMode) {
                    AutoClearMode.FOLLOW -> "আনফলো: $sessionCount"
                    AutoClearMode.REPOST -> "রিপোস্ট রিমুভ: $sessionCount"
                    AutoClearMode.PRIVATE_VIDEO -> "প্রাইভেট হয়েছে: $sessionCount"
                    AutoClearMode.INBOX_DELETE -> "ডিলিট হয়েছে: $sessionCount"
                }
            )
        }
        mainHandler.post { countLabelView?.text = "$sessionCount" }
    }

    private fun recordSuccess(mode: AutoClearMode, targetLabel: String) {
        recordSuccessFast(mode, targetLabel)
        flushPendingStats()
        updateOverlayAppearance()
    }

    private fun computeFollowDelayMs(): Long {
        val base = cachedDelayMs.coerceIn(10L, 60000L)
        return when {
            base <= 50L -> base
            base <= 250L -> (base + Random.nextLong(-10L, 12L)).coerceAtLeast(10L)
            else -> (base + Random.nextLong(-40L, 50L)).coerceAtLeast(180L)
        }
    }

    private fun computeActionDelayMs(): Long {
        val base = cachedDelayMs.coerceIn(300L, 60000L)
        val jitter = Random.nextLong(-60L, 80L)
        return (base + jitter).coerceAtLeast(280L)
    }

    private fun cycleSpeedPreset() {
        val cfg = store.loadConfig()
        val nextMs = when {
            cfg.autoActionDelayMs <= 20 -> 165    // ~6/sec
            cfg.autoActionDelayMs <= 220 -> 330   // ~3/sec
            cfg.autoActionDelayMs <= 500 -> 1000  // ~1/sec
            cfg.autoActionDelayMs <= 1200 -> 10   // 100/sec (Max Turbo)
            else -> 165                           // ~6/sec
        }
        cachedDelayMs = nextMs.toLong()
        store.saveConfig(cfg.copy(autoActionDelayMs = nextMs))
        updateOverlayAppearance()
    }

    private fun currentSpeedLabel(delayMs: Int): String {
        return if (delayMs < 1000) {
            val perSec = kotlin.math.round(1000f / delayMs.coerceAtLeast(10)).toInt().coerceIn(1, 100)
            "⚡ $perSec/s"
        } else {
            val perMin = (60000f / delayMs).toInt().coerceAtLeast(1)
            "⚡ $perMin/m"
        }
    }

    // =========================================================================
    // DRAGGABLE FLOATING CONTROL PILL (TYPE_ACCESSIBILITY_OVERLAY)
    // =========================================================================

    private fun modeAccentHex(mode: AutoClearMode): String = when (mode) {
        AutoClearMode.FOLLOW -> "#00DFB8"
        AutoClearMode.REPOST -> "#FF3358"
        AutoClearMode.PRIVATE_VIDEO -> "#FFB800"
        AutoClearMode.INBOX_DELETE -> "#38BDF8"
    }

    private fun modePillTitle(mode: AutoClearMode): String = when (mode) {
        AutoClearMode.FOLLOW -> "ফলো ক্লিয়ার"
        AutoClearMode.REPOST -> "রিপোস্ট ক্লিয়ার"
        AutoClearMode.PRIVATE_VIDEO -> "প্রাইভেট"
        AutoClearMode.INBOX_DELETE -> "ইনবক্স"
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createFloatingPill() {
        val accentHex = modeAccentHex(activeMode)
        val accentColor = Color.parseColor(accentHex)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#FF16181D"))
                setStroke(dp(1.5f), accentColor)
            }
            elevation = dp(8).toFloat()
        }
        pillContainer = root

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val modeLabel = TextView(this).apply {
            text = modePillTitle(activeMode)
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, dp(8), 0)
        }
        modeLabelView = modeLabel

        val countLabel = TextView(this).apply {
            text = "0"
            setTextColor(Color.parseColor("#FAFAFC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, dp(10), 0)
        }
        countLabelView = countLabel

        val playBtn = makePillButton("Start", "#00DFB8", "#0A0A0C") {
            togglePlayPause()
        }
        playPauseBtn = playBtn

        val sBtn = makePillButton("Stop", "#282C36", "#FF4D6D") {
            stopAutomation()
        }
        stopBtn = sBtn

        val closeBtn = TextView(this).apply {
            text = "×"
            setTextColor(Color.parseColor("#A7ACB8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(2), dp(2), dp(2))
            setOnClickListener {
                stopAutomation()
                hideOverlay()
            }
        }

        topRow.addView(modeLabel)
        topRow.addView(countLabel)
        topRow.addView(playBtn)
        topRow.addView(spacer(6))
        topRow.addView(sBtn)
        topRow.addView(closeBtn)

        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, 0)
        }

        val statusView = TextView(this).apply {
            text = "প্রস্তুত"
            setTextColor(Color.parseColor("#A7ACB8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        statusLabelView = statusView

        val speedBtn = TextView(this).apply {
            text = currentSpeedLabel(store.loadConfig().autoActionDelayMs)
            setTextColor(Color.parseColor("#00DFB8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), dp(2), dp(8), dp(2))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#242833"))
                setStroke(dp(1), Color.parseColor("#3A4152"))
            }
            setOnClickListener { cycleSpeedPreset() }
        }
        speedToggleBtn = speedBtn

        bottomRow.addView(statusView)
        bottomRow.addView(spacer(6))
        bottomRow.addView(speedBtn)

        root.addView(topRow)
        root.addView(bottomRow)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(110)
        }

        // Smooth drag anywhere on the pill
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        root.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        moved = true
                        params.x = initialX + dx
                        params.y = (initialY + dy).coerceAtLeast(dp(36))
                        try {
                            windowManager.updateViewLayout(root, params)
                        } catch (_: Exception) {
                            // ignore
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> moved
                else -> false
            }
        }

        overlayView = root
        overlayParams = params
        try {
            windowManager.addView(root, params)
        } catch (_: Exception) {
            overlayView = null
        }
    }

    private fun makePillButton(
        label: String,
        bgHex: String,
        fgHex: String,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor(fgHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun updatePillStatus(msg: String) {
        AutoClearBridge.updateState { it.copy(statusTextBn = msg) }
        mainHandler.post {
            statusLabelView?.text = msg
        }
    }

    private fun updateOverlayAppearance() {
        mainHandler.post {
            val accentHex = modeAccentHex(activeMode)
            val accentColor = Color.parseColor(accentHex)
            pillContainer?.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#FF16181D"))
                setStroke(dp(1.5f), accentColor)
            }
            modeLabelView?.text = modePillTitle(activeMode)
            modeLabelView?.setTextColor(accentColor)
            countLabelView?.text = "$sessionCount"
            speedToggleBtn?.text = currentSpeedLabel(store.loadConfig().autoActionDelayMs)
            speedToggleBtn?.visibility = if (activeMode == AutoClearMode.PRIVATE_VIDEO || activeMode == AutoClearMode.INBOX_DELETE) View.GONE else View.VISIBLE

            playPauseBtn?.apply {
                text = when {
                    !isRunning -> "Start"
                    isPaused -> "Resume"
                    else -> "Pause"
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(12).toFloat()
                    setColor(
                        if (!isRunning || isPaused) Color.parseColor(accentHex)
                        else Color.parseColor("#FFB800")
                    )
                }
                setTextColor(Color.parseColor("#0A0A0C"))
            }

            stopBtn?.visibility = if (isRunning) View.VISIBLE else View.GONE
            AutoClearBridge.updateState {
                it.copy(
                    activeMode = activeMode,
                    isRunning = isRunning,
                    isPaused = isPaused,
                    sessionRemoved = sessionCount
                )
            }
        }
    }

    private fun spacer(widthDp: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(dp(widthDp), 1)
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics
    ).toInt()
}
