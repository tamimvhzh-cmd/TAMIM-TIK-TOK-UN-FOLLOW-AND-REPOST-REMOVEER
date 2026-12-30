package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.RepeatOn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.RepeatOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FollowingStatus
import com.example.data.LocalAppStore
import com.example.data.RepostStatus
import com.example.service.AutoClearBridge
import com.example.service.AutoClearMode
import com.example.ui.AppStateViewModel
import com.example.ui.components.BrandBackgroundBox
import com.example.ui.screens.AccessibilityDisclosureDialog
import com.example.ui.screens.FollowClearTabScreen
import com.example.ui.screens.InboxTabScreen
import com.example.ui.screens.PrivateVideoTabScreen
import com.example.ui.screens.RepostClearTabScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.clearTikTokWebViewCookies
import com.example.ui.theme.DeepAbyssNavy
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.GlowingSkyCyan
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.MistBlue
import com.example.ui.theme.RoyalSlateBlue
import com.example.ui.theme.UniCleanTheme

private const val TIKTOK_HOME_URL = "https://www.tiktok.com/"

private enum class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    REPOST("repost", "রিপোস্ট", Icons.Rounded.RepeatOn, Icons.Outlined.RepeatOn),
    FOLLOW("follow", "ফলো", Icons.Rounded.PersonRemove, Icons.Outlined.PersonRemove),
    PRIVATE("private", "প্রাইভেট", Icons.Rounded.Lock, Icons.Outlined.Lock),
    INBOX("inbox", "ইনবক্স", Icons.Rounded.DeleteSweep, Icons.Outlined.DeleteSweep),
    SETTINGS("settings", "সেটিং", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            UniCleanTheme {
                TamimAppRoot()
            }
        }
    }
}

@Composable
private fun TamimAppRoot() {
    val context = LocalContext.current
    val store = remember(context) { LocalAppStore(context) }
    val vm: AppStateViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AppStateViewModel(store) }
        }
    )

    val account by vm.account.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val counters by vm.counters.collectAsStateWithLifecycle()
    val following by vm.following.collectAsStateWithLifecycle()
    val reposts by vm.reposts.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val inboxProtectedNames by vm.inboxProtectedNames.collectAsStateWithLifecycle()
    val followQueue by vm.followQueue.collectAsStateWithLifecycle()
    val repostQueue by vm.repostQueue.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val adminUnlocked by vm.adminUnlocked.collectAsStateWithLifecycle()
    val isConnecting by vm.isConnecting.collectAsStateWithLifecycle()
    val autoClearState by AutoClearBridge.state.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(BottomTab.REPOST) }
    var showDisclosureDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Refresh counters, logs, and Accessibility status whenever returning from TikTok / Settings
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.refreshAllFromStore()
        AutoClearBridge.refreshServiceEnabled(context)
    }

    LaunchedEffect(Unit) {
        vm.refreshAllFromStore()
        AutoClearBridge.refreshServiceEnabled(context)
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearToast()
    }

    fun openInTikTokOrBrowser(url: String) {
        val safeUrl = if (url.startsWith("http://") || url.startsWith("https://")) url else TIKTOK_HOME_URL
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            vm.showToast("TikTok অ্যাপ বা ব্রাউজার খোলা যায়নি।")
        }
    }

    fun openOwnProfileInTikTok() {
        val handle = account.username.trim().removePrefix("@")
        val target = if (handle.isNotBlank() && handle != "tiktok_user") {
            "https://www.tiktok.com/@$handle"
        } else {
            TIKTOK_HOME_URL
        }
        openInTikTokOrBrowser(target)
    }

    fun startAutoClear(mode: AutoClearMode) {
        if (!AutoClearBridge.refreshServiceEnabled(context)) {
            showDisclosureDialog = true
            return
        }
        val launched = AutoClearBridge.launchWithOverlay(context, mode)
        if (!launched) {
            vm.showToast("আগে আপনার ফোনে TikTok অ্যাপ ইনস্টল করুন।")
        } else {
            vm.showToast(
                when (mode) {
                    AutoClearMode.FOLLOW -> "TikTok Following লিস্টে গিয়ে ফ্লোটিং Start চাপুন।"
                    AutoClearMode.REPOST -> "TikTok Reposts ভিডিও খুলে ফ্লোটিং Start চাপুন।"
                    AutoClearMode.PRIVATE_VIDEO -> "TikTok প্রোফাইল বা Public posts খুলে ফ্লোটিং Start চাপুন।"
                    AutoClearMode.INBOX_DELETE -> "TikTok Inbox লিস্টে গিয়ে ফ্লোটিং Start চাপুন।"
                }
            )
        }
    }

    BackHandler(enabled = currentTab != BottomTab.REPOST) {
        if (currentTab == BottomTab.SETTINGS && adminUnlocked) {
            vm.lockAdmin()
        } else {
            currentTab = BottomTab.REPOST
        }
    }

    BrandBackgroundBox {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = RoyalSlateBlue,
                            contentColor = FrostWhite,
                            actionColor = GlowingSkyCyan
                        )
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MidnightVoid.copy(alpha = 0.96f),
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            BottomTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (currentTab == BottomTab.SETTINGS && tab != BottomTab.SETTINGS && adminUnlocked) {
                                            vm.lockAdmin()
                                        }
                                        currentTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = GlowingSkyCyan,
                                        selectedTextColor = GlowingSkyCyan,
                                        indicatorColor = ElectricSapphire.copy(alpha = 0.24f),
                                        unselectedIconColor = MistBlue,
                                        unselectedTextColor = MistBlue
                                    ),
                                    modifier = Modifier.testTag("tab_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = DeepAbyssNavy.copy(alpha = 0.95f),
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            BottomTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (currentTab == BottomTab.SETTINGS && tab != BottomTab.SETTINGS && adminUnlocked) {
                                            vm.lockAdmin()
                                        }
                                        currentTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = GlowingSkyCyan,
                                        selectedTextColor = GlowingSkyCyan,
                                        indicatorColor = ElectricSapphire.copy(alpha = 0.26f),
                                        unselectedIconColor = MistBlue,
                                        unselectedTextColor = MistBlue
                                    ),
                                    modifier = Modifier.testTag("rail_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 680.dp)
                        ) {
                            when (currentTab) {
                                BottomTab.REPOST -> RepostClearTabScreen(
                                    account = account,
                                    config = config,
                                    counters = counters,
                                    reposts = reposts,
                                    queueState = repostQueue,
                                    autoClearState = autoClearState,
                                    isConnecting = isConnecting,
                                    onConnectUsername = { vm.connectByUsername(it) },
                                    onRequestEnableAssistant = { showDisclosureDialog = true },
                                    onStartAutoClear = { startAutoClear(AutoClearMode.REPOST) },
                                    onOpenExternalTikTok = { openOwnProfileInTikTok() },
                                    onSyncProfile = { vm.syncConnectedProfile() },
                                    onClearClick = { vm.startRepostQueue() },
                                    onPauseResume = { vm.pauseResumeRepostQueue() },
                                    onCancelQueue = { vm.cancelRepostQueue() },
                                    onMarkRemoved = { vm.confirmRepostOutcome(RepostStatus.REMOVED) },
                                    onSkip = { vm.confirmRepostOutcome(RepostStatus.SKIPPED) },
                                    onOpenVideo = { item ->
                                        val target = item.videoUrl.trim().ifBlank { TIKTOK_HOME_URL }
                                        openInTikTokOrBrowser(target)
                                    },
                                    onToggleWhitelist = { vm.toggleRepostWhitelist(it) },
                                    onRequeue = { vm.requeueRepost(it) },
                                    onDelete = { vm.deleteRepost(it) },
                                    onImportRaw = { vm.importRepostsText(it) },
                                    onAddManualUrl = { vm.addManualRepost(it) },
                                    onEditManualCount = { handle, count ->
                                        vm.updateManualCounts(handle, account.totalFollowing, count)
                                    }
                                )

                                BottomTab.FOLLOW -> FollowClearTabScreen(
                                    account = account,
                                    config = config,
                                    counters = counters,
                                    following = following,
                                    queueState = followQueue,
                                    autoClearState = autoClearState,
                                    isConnecting = isConnecting,
                                    onConnectUsername = { vm.connectByUsername(it) },
                                    onRequestEnableAssistant = { showDisclosureDialog = true },
                                    onStartAutoClear = { startAutoClear(AutoClearMode.FOLLOW) },
                                    onOpenExternalTikTok = { openOwnProfileInTikTok() },
                                    onSyncProfile = { vm.syncConnectedProfile() },
                                    onClearClick = { vm.startFollowQueue() },
                                    onPauseResume = { vm.pauseResumeFollowQueue() },
                                    onCancelQueue = { vm.cancelFollowQueue() },
                                    onMarkUnfollowed = { vm.confirmFollowOutcome(FollowingStatus.UNFOLLOWED) },
                                    onSkip = { vm.confirmFollowOutcome(FollowingStatus.SKIPPED) },
                                    onOpenProfile = { item ->
                                        val cleanHandle = item.username.trim().removePrefix("@")
                                        val target = if (cleanHandle.isNotBlank()) {
                                            "https://www.tiktok.com/@$cleanHandle"
                                        } else {
                                            TIKTOK_HOME_URL
                                        }
                                        openInTikTokOrBrowser(target)
                                    },
                                    onToggleWhitelist = { vm.toggleFollowWhitelist(it) },
                                    onRequeue = { vm.requeueFollow(it) },
                                    onDelete = { vm.deleteFollow(it) },
                                    onImportRaw = { vm.importFollowingText(it) },
                                    onAddManualHandle = { vm.addManualFollow(it) },
                                    onEditManualCount = { handle, count ->
                                        vm.updateManualCounts(handle, count, account.totalReposts)
                                    }
                                )

                                BottomTab.PRIVATE -> PrivateVideoTabScreen(
                                    account = account,
                                    config = config,
                                    counters = counters,
                                    autoClearState = autoClearState,
                                    isConnecting = isConnecting,
                                    onConnectUsername = { vm.connectByUsername(it) },
                                    onRequestEnableAssistant = { showDisclosureDialog = true },
                                    onStartAutoPrivate = { startAutoClear(AutoClearMode.PRIVATE_VIDEO) },
                                    onOpenExternalTikTok = { openOwnProfileInTikTok() },
                                    onSyncProfile = { vm.syncConnectedProfile() },
                                    onEditManualCount = { handle, count ->
                                        vm.updateManualPublicVideos(handle, count)
                                    }
                                )

                                BottomTab.INBOX -> InboxTabScreen(
                                    account = account,
                                    config = config,
                                    counters = counters,
                                    protectedNames = inboxProtectedNames,
                                    autoClearState = autoClearState,
                                    isConnecting = isConnecting,
                                    onConnectUsername = { vm.connectByUsername(it) },
                                    onRequestEnableAssistant = { showDisclosureDialog = true },
                                    onStartAutoInboxDelete = { startAutoClear(AutoClearMode.INBOX_DELETE) },
                                    onOpenExternalTikTok = { openOwnProfileInTikTok() },
                                    onAddProtectedName = { vm.addInboxProtectedName(it) },
                                    onRemoveProtectedName = { vm.removeInboxProtectedName(it) }
                                )

                                BottomTab.SETTINGS -> SettingsScreen(
                                    account = account,
                                    config = config,
                                    counters = counters,
                                    logs = logs,
                                    adminUnlocked = adminUnlocked,
                                    isConnecting = isConnecting,
                                    onConnectUsername = { vm.connectByUsername(it) },
                                    onLogoutTikTok = {
                                        AutoClearBridge.stopAndHideOverlay()
                                        clearTikTokWebViewCookies()
                                        vm.logoutTikTok()
                                    },
                                    onTryUnlockAdmin = { vm.tryUnlockAdmin(it) },
                                    onLockAdmin = { vm.lockAdmin() },
                                    onSaveConfig = { vm.saveAdminConfig(it) },
                                    onResetCounters = { vm.resetTodayCounters() },
                                    onChangeAdminPin = { vm.changeAdminPin(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDisclosureDialog) {
        AccessibilityDisclosureDialog(
            onDismiss = { showDisclosureDialog = false },
            onOpenSettings = {
                showDisclosureDialog = false
                AutoClearBridge.openAccessibilitySettings(context)
            },
            onOpenAppInfo = {
                AutoClearBridge.openAppInfoSettings(context)
            }
        )
    }
}
