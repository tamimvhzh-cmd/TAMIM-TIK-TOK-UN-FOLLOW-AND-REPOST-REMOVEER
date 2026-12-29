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
    private var lastSuccessLabel: String = ""
    private var lastSuccessMode: AutoClearMode = AutoClearMode.FOLLOW
    private var lastPillRefreshAt: Long = 0L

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
                    dailyUsed = if (mode == AutoClearMode.FOLLOW) cnt.effectiveFollowToday else cnt.effectiveRepostToday,
                    dailyLimit = if (mode == AutoClearMode.FOLLOW) cfg.activeFollowDailyLimit else cfg.repostDailyLimit,
                    statusTextBn = if (mode == AutoClearMode.FOLLOW) {
                        "Following লিস্ট খুলে Start চাপুন"
                    } else {
                        "Repost ভিডিও খুলে Start চাপুন"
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
            updatePillStatus(if (activeMode == AutoClearMode.FOLLOW) "আনফলো চলছে..." else "রিপোস্ট ক্লিয়ার চলছে...")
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
        val remainingDaily = if (activeMode == AutoClearMode.FOLLOW) {
            cnt.remainingFollowToday(cfg)
        } else {
            cnt.remainingRepostToday(cfg)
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
        cachedWhitelist = loadWhitelistedHandles()
        cachedDelayMs = cfg.autoActionDelayMs.coerceIn(10, 60000).toLong()
        updateOverlayAppearance()
        updatePillStatus(if (activeMode == AutoClearMode.FOLLOW) "টার্বো আনফলো চলছে..." else "রিপোস্ট ক্লিয়ার চলছে...")

        workerJob?.cancel()
        workerJob = serviceScope.launch {
            if (activeMode == AutoClearMode.FOLLOW) {
                runFollowClearLoop()
            } else {
                runRepostClearLoop()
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
        val dailyLeft = if (mode == AutoClearMode.FOLLOW) {
            (cnt.remainingFollowToday(cfg) - pendingFollowDelta).coerceAtLeast(0)
        } else {
            (cnt.remainingRepostToday(cfg) - pendingRepostDelta).coerceAtLeast(0)
        }
        if (dailyLeft <= 0) {
            stopAutomation()
            updatePillStatus("আজকের লিমিট পূর্ণ!")
            return false
        }
        if (cnt.remainingThisHour(cfg) - (pendingFollowDelta + pendingRepostDelta) <= 0) {
            stopAutomation()
            updatePillStatus("ঘণ্টার লিমিট পূর্ণ!")
            return false
        }
        return true
    }

    private fun recordSuccessFast(mode: AutoClearMode, targetLabel: String) {
        sessionCount++
        pendingPersistCount++
        if (mode == AutoClearMode.FOLLOW) pendingFollowDelta++ else pendingRepostDelta++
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
        val totalDelta = fDelta + rDelta
        if (totalDelta <= 0) return

        pendingPersistCount = 0
        pendingFollowDelta = 0
        pendingRepostDelta = 0

        val cfg = store.loadConfig()
        val old = store.loadCounters()
        val nextCnt = DailyCounters(
            dateKey = currentDateKey(),
            followRemovedToday = old.effectiveFollowToday + fDelta,
            repostRemovedToday = old.effectiveRepostToday + rDelta,
            hourWindowKey = currentHourWindowKey(),
            hourCount = old.effectiveHourCount + totalDelta
        )
        store.saveCounters(nextCnt)

        val acc = store.loadAccount()
        if (acc.connected) {
            val updatedAcc = acc.copy(
                totalFollowing = (acc.totalFollowing - fDelta).coerceAtLeast(0),
                totalReposts = (acc.totalReposts - rDelta).coerceAtLeast(0)
            )
            store.saveAccount(updatedAcc)
        }

        store.appendLog(
            action = if (lastSuccessMode == AutoClearMode.FOLLOW) LogActionType.UNFOLLOW else LogActionType.REPOST_REMOVE,
            target = if (totalDelta > 1) "${lastSuccessLabel.take(40)} (+${totalDelta - 1})" else lastSuccessLabel.take(60),
            status = LogResultStatus.SUCCESS,
            mode = cfg.activeMode
        )

        val used = if (lastSuccessMode == AutoClearMode.FOLLOW) nextCnt.effectiveFollowToday else nextCnt.effectiveRepostToday
        val limit = if (lastSuccessMode == AutoClearMode.FOLLOW) cfg.activeFollowDailyLimit else cfg.repostDailyLimit
        AutoClearBridge.updateState {
            it.copy(
                sessionRemoved = sessionCount,
                dailyUsed = used,
                dailyLimit = limit,
                statusTextBn = if (lastSuccessMode == AutoClearMode.FOLLOW) "আনফলো: $sessionCount" else "রিপোস্ট রিমুভ: $sessionCount"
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

    @SuppressLint("ClickableViewAccessibility")
    private fun createFloatingPill() {
        val accentHex = if (activeMode == AutoClearMode.FOLLOW) "#00DFB8" else "#FF3358"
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
            text = "${activeMode.labelBn} ক্লিয়ার"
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
            val accentHex = if (activeMode == AutoClearMode.FOLLOW) "#00DFB8" else "#FF3358"
            val accentColor = Color.parseColor(accentHex)
            pillContainer?.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#FF16181D"))
                setStroke(dp(1.5f), accentColor)
            }
            modeLabelView?.text = "${activeMode.labelBn} ক্লিয়ার"
            modeLabelView?.setTextColor(accentColor)
            countLabelView?.text = "$sessionCount"
            speedToggleBtn?.text = currentSpeedLabel(store.loadConfig().autoActionDelayMs)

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
