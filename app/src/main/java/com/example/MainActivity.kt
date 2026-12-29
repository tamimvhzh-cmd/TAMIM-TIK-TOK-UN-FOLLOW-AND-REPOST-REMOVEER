package com.example

import android.graphics.Color as AndroidColor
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
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.RepeatOn
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.runtime.key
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FollowingStatus
import com.example.data.LocalAppStore
import com.example.data.RepostStatus
import com.example.ui.AppStateViewModel
import com.example.ui.WebViewMode
import com.example.ui.components.BrandBackgroundBox
import com.example.ui.screens.FollowClearTabScreen
import com.example.ui.screens.RepostClearTabScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TIKTOK_EMAIL_LOGIN_URL
import com.example.ui.screens.TikTokFullScreenBrowser
import com.example.ui.screens.clearTikTokWebViewCookies
import com.example.ui.theme.DeepAbyssNavy
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.GlowingSkyCyan
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.MistBlue
import com.example.ui.theme.RoyalSlateBlue
import com.example.ui.theme.UniCleanTheme

private const val TIKTOK_LOGIN_URL = TIKTOK_EMAIL_LOGIN_URL
private const val TIKTOK_PROFILE_URL = "https://www.tiktok.com/profile"

private enum class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    REPOST("repost", "রিপোস্ট ক্লিয়ার", Icons.Rounded.RepeatOn, Icons.Outlined.RepeatOn),
    FOLLOW("follow", "ফলো ক্লিয়ার", Icons.Rounded.PersonRemove, Icons.Outlined.PersonRemove),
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
    val followQueue by vm.followQueue.collectAsStateWithLifecycle()
    val repostQueue by vm.repostQueue.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val adminUnlocked by vm.adminUnlocked.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(BottomTab.REPOST) }
    var webViewOpen by remember { mutableStateOf(false) }
    var webViewUrl by remember { mutableStateOf(TIKTOK_LOGIN_URL) }
    var webViewMode by remember { mutableStateOf(WebViewMode.CONNECT_REPOST) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.refreshCountersIfNewDay()
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearToast()
    }

    fun openBrowser(url: String, mode: WebViewMode) {
        webViewUrl = url
        webViewMode = mode
        webViewOpen = true
    }

    // Full-screen TikTok browser overlay (hides bottom navigation bar completely)
    if (webViewOpen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            key(webViewUrl, webViewMode) {
                TikTokFullScreenBrowser(
                    initialUrl = webViewUrl,
                    mode = webViewMode,
                    onClose = { webViewOpen = false },
                    onExtracted = { extracted, returnToApp ->
                        if (webViewMode != WebViewMode.OPEN_TARGET) {
                            vm.applyExtractedProfile(extracted, webViewMode)
                        }
                        if (returnToApp) {
                            webViewOpen = false
                        }
                    }
                )
            }
        }
        return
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
                                    onConnectClick = { openBrowser(TIKTOK_LOGIN_URL, WebViewMode.CONNECT_REPOST) },
                                    onScanClick = {
                                        val handle = account.username.trim().removePrefix("@")
                                        val target = if (handle.isNotBlank() && handle != "tiktok_user") {
                                            "https://www.tiktok.com/@$handle"
                                        } else TIKTOK_PROFILE_URL
                                        openBrowser(target, WebViewMode.CONNECT_REPOST)
                                    },
                                    onClearClick = { vm.startRepostQueue() },
                                    onPauseResume = { vm.pauseResumeRepostQueue() },
                                    onCancelQueue = { vm.cancelRepostQueue() },
                                    onMarkRemoved = { vm.confirmRepostOutcome(RepostStatus.REMOVED) },
                                    onSkip = { vm.confirmRepostOutcome(RepostStatus.SKIPPED) },
                                    onOpenVideo = { item ->
                                        val target = item.videoUrl.trim().let {
                                            if (it.startsWith("http://") || it.startsWith("https://")) it else TIKTOK_PROFILE_URL
                                        }
                                        openBrowser(target, WebViewMode.OPEN_TARGET)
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
                                    onConnectClick = { openBrowser(TIKTOK_LOGIN_URL, WebViewMode.CONNECT_FOLLOW) },
                                    onScanClick = {
                                        val handle = account.username.trim().removePrefix("@")
                                        val target = if (handle.isNotBlank() && handle != "tiktok_user") {
                                            "https://www.tiktok.com/@$handle"
                                        } else TIKTOK_PROFILE_URL
                                        openBrowser(target, WebViewMode.CONNECT_FOLLOW)
                                    },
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
                                            TIKTOK_PROFILE_URL
                                        }
                                        openBrowser(target, WebViewMode.OPEN_TARGET)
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

                                BottomTab.SETTINGS -> SettingsScreen(
                                    account = account,
                                    config = config,
                                    counters = counters,
                                    logs = logs,
                                    adminUnlocked = adminUnlocked,
                                    onConnectTikTok = { openBrowser(TIKTOK_LOGIN_URL, WebViewMode.CONNECT_FOLLOW) },
                                    onLogoutTikTok = {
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
}
