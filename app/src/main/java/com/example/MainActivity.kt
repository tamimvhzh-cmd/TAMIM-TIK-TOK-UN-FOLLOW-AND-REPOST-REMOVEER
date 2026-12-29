package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppConfig
import com.example.data.UiState
import com.example.data.UniCleanRepository
import com.example.data.signOutFromGoogle
import com.example.ui.UniCleanViewModel
import com.example.ui.components.BrandBackgroundBox
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AnalyzeQueueScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RepostRemoverScreen
import com.example.ui.screens.TikTokWebViewScreen
import com.example.ui.theme.DeepAbyssNavy
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.GlowingSkyCyan
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.MistBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalSlateBlue
import com.example.ui.theme.UniCleanTheme
import com.example.ui.theme.WarningCoral
import com.example.ui.theme.WarningCoralContainer
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class AppDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    ANALYZE("analyze", "Analyze", Icons.Rounded.Analytics, Icons.Outlined.Analytics),
    TIKTOK("tiktok", "TikTok", Icons.Rounded.Public, Icons.Outlined.Public),
    HISTORY("history", "History", Icons.Rounded.History, Icons.Outlined.History),
    ADMIN("admin", "Admin", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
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
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    val context = LocalContext.current
    val isFirebaseReady = remember(context) {
        try {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        } catch (_: Exception) {
            false
        }
    }

    if (!isFirebaseReady) {
        MissingFirebaseConfigScreen()
        return
    }

    var currentUser by remember {
        mutableStateOf(
            try {
                Firebase.auth.currentUser
            } catch (_: Exception) {
                null
            }
        )
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            UniCleanMainShell(currentUserId = uid)
        }
    }
}

@Composable
private fun MissingFirebaseConfigScreen() {
    var openLocalTikTok by remember { mutableStateOf(false) }

    if (openLocalTikTok) {
        BackHandler { openLocalTikTok = false }
        BrandBackgroundBox {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    TikTokWebViewScreen(
                        pendingUrl = null,
                        isSyncing = false,
                        onPendingUrlConsumed = {},
                        onSyncExtracted = { _, _, _ -> },
                        onSyncRepostsExtracted = { _, _ -> }
                    )
                }
            }
        }
        return
    }

    BrandBackgroundBox {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = DeepAbyssNavy.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, WarningCoral.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(WarningCoralContainer, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = "Firebase config missing",
                            tint = WarningCoral,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = "Firebase কনফিগারেশন পাওয়া যায়নি",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = FrostWhite,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "এই APK-টি app/google-services.json ছাড়াই GitHub-এ বিল্ড হয়েছে। Google Sign-In ও অ্যাডমিন প্যানেল চালু করতে GitHub রিপোর app/ ফোল্ডারে google-services.json ফাইলটি আপলোড করে আবার বিল্ড করুন।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistBlue,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { openLocalTikTok = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricSapphire,
                            contentColor = FrostWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("open_offline_tiktok_button")
                    ) {
                        Text("এখনই TikTok WebView খুলুন", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun UniCleanMainShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val repository = remember(context) { UniCleanRepository(context) }
    val vm: UniCleanViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer { UniCleanViewModel(currentUserId, repository) }
        }
    )

    val configState by vm.appConfigState.collectAsStateWithLifecycle()
    val profileState by vm.userProfileState.collectAsStateWithLifecycle()
    val followingState by vm.followingState.collectAsStateWithLifecycle()
    val repostsState by vm.repostsState.collectAsStateWithLifecycle()
    val logsState by vm.logsState.collectAsStateWithLifecycle()
    val queueState by vm.queueState.collectAsStateWithLifecycle()
    val repostQueueState by vm.repostQueueState.collectAsStateWithLifecycle()
    val adminUsersState by vm.adminUsersState.collectAsStateWithLifecycle()
    val adminAuditState by vm.adminAuditState.collectAsStateWithLifecycle()
    val isAdminSaving by vm.isAdminSaving.collectAsStateWithLifecycle()
    val isSyncing by vm.isSyncing.collectAsStateWithLifecycle()
    val pendingUrl by vm.pendingWebViewProfileUrl.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()

    val activeConfig = (configState as? UiState.Success)?.data ?: AppConfig()
    val profile = (profileState as? UiState.Success)?.data
    val following = (followingState as? UiState.Success)?.data.orEmpty()
    val reposts = (repostsState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()
    val isAdmin = vm.isAdmin(profile)

    var currentDest by remember { mutableStateOf(AppDestination.HOME) }
    var showRepostScreen by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearToast()
    }

    LaunchedEffect(pendingUrl) {
        if (!pendingUrl.isNullOrBlank()) {
            currentDest = AppDestination.TIKTOK
        }
    }

    BackHandler(enabled = currentDest != AppDestination.HOME || showRepostScreen) {
        if (currentDest == AppDestination.HOME && showRepostScreen) {
            showRepostScreen = false
        } else {
            currentDest = AppDestination.HOME
        }
    }

    val performSignOut: () -> Unit = {
        signOutFromGoogle(
            credentialManager = credentialManager,
            scope = scope,
            onBeforeSignOut = { vm.cleanupBeforeSignOut() }
        )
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
                            AppDestination.entries.forEach { dest ->
                                val selected = currentDest == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        showRepostScreen = false
                                        currentDest = dest
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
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
                                    modifier = Modifier.testTag("nav_${dest.route}")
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
                            AppDestination.entries.forEach { dest ->
                                val selected = currentDest == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        showRepostScreen = false
                                        currentDest = dest
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = GlowingSkyCyan,
                                        selectedTextColor = GlowingSkyCyan,
                                        indicatorColor = ElectricSapphire.copy(alpha = 0.26f),
                                        unselectedIconColor = MistBlue,
                                        unselectedTextColor = MistBlue
                                    )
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
                        val contentModifier = if (currentDest == AppDestination.TIKTOK) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp)
                        }
                        Box(modifier = contentModifier) {
                            when (currentDest) {
                                AppDestination.HOME -> if (showRepostScreen) {
                                    RepostRemoverScreen(
                                        config = activeConfig,
                                        profile = profile,
                                        reposts = reposts,
                                        queueState = repostQueueState,
                                        onBack = { showRepostScreen = false },
                                        onStartQueue = { vm.startRepostQueue() },
                                        onPauseResume = { vm.pauseOrResumeRepostQueue() },
                                        onCancelQueue = { vm.cancelRepostQueue() },
                                        onConfirmOutcome = { outcome -> vm.confirmCurrentRepostOutcome(outcome) },
                                        onOpenInTikTok = { item -> vm.openRepostInWebView(item) },
                                        onToggleWhitelist = { item -> vm.toggleRepostWhitelist(item) },
                                        onRequeue = { item -> vm.requeueRepost(item) },
                                        onDelete = { item -> vm.deleteRepost(item) },
                                        onImportRawText = { raw -> vm.importRepostsRawText(raw) },
                                        onAddManualUrl = { url, caption -> vm.addManualRepost(url, caption) },
                                        onGoToTikTokScan = {
                                            showRepostScreen = false
                                            currentDest = AppDestination.TIKTOK
                                        }
                                    )
                                } else {
                                    HomeScreen(
                                        config = activeConfig,
                                        profile = profile,
                                        following = following,
                                        reposts = reposts,
                                        isAdmin = isAdmin,
                                        onConnectTikTok = { currentDest = AppDestination.TIKTOK },
                                        onOpenAnalyze = { currentDest = AppDestination.ANALYZE },
                                        onStartOneClickClean = {
                                            currentDest = AppDestination.ANALYZE
                                            vm.startGuidedQueue(autoAdvanceDemoStep = false)
                                        },
                                        onOpenRepostRemover = { showRepostScreen = true },
                                        onScanReposts = { currentDest = AppDestination.TIKTOK },
                                        onOpenAdmin = { currentDest = AppDestination.ADMIN },
                                        onSignOut = performSignOut
                                    )
                                }
                                AppDestination.ANALYZE -> AnalyzeQueueScreen(
                                    config = activeConfig,
                                    profile = profile,
                                    following = following,
                                    queueState = queueState,
                                    onStartQueue = { vm.startGuidedQueue(autoAdvanceDemoStep = false) },
                                    onPauseResume = { vm.pauseOrResumeQueue() },
                                    onCancelQueue = { vm.cancelQueue() },
                                    onConfirmOutcome = { outcome -> vm.confirmCurrentTargetOutcome(outcome) },
                                    onOpenInTikTok = { item -> vm.openTargetInWebView(item) },
                                    onToggleWhitelist = { item -> vm.toggleWhitelist(item) },
                                    onRequeue = { item -> vm.requeueItem(item) },
                                    onDeleteItem = { item -> vm.deleteItem(item) },
                                    onImportRawText = { raw -> vm.importFromDocumentText(raw) },
                                    onAddManualHandle = { handle, cat -> vm.addManualHandle(handle, cat) },
                                    onGoToTikTokLogin = { currentDest = AppDestination.TIKTOK }
                                )
                                AppDestination.TIKTOK -> TikTokWebViewScreen(
                                    pendingUrl = pendingUrl,
                                    isSyncing = isSyncing,
                                    onPendingUrlConsumed = { vm.clearPendingWebViewUrl() },
                                    onSyncExtracted = { handle, total, entries ->
                                        vm.onWebViewSyncCompleted(handle, total, entries)
                                        if (entries.isNotEmpty()) {
                                            currentDest = AppDestination.ANALYZE
                                        }
                                    },
                                    onSyncRepostsExtracted = { total, entries ->
                                        vm.onWebViewRepostsSynced(total, entries)
                                        if (entries.isNotEmpty()) {
                                            showRepostScreen = true
                                            currentDest = AppDestination.HOME
                                        }
                                    }
                                )
                                AppDestination.HISTORY -> HistoryScreen(logs = logs)
                                AppDestination.ADMIN -> AdminPanelScreen(
                                    isAdmin = isAdmin,
                                    config = activeConfig,
                                    adminUsersState = adminUsersState,
                                    adminAuditState = adminAuditState,
                                    isSaving = isAdminSaving,
                                    onEnsureAdminDataLoaded = { vm.startAdminListenersIfNeeded() },
                                    onSaveConfig = { draft -> vm.saveAdminConfig(draft) },
                                    onUpdateUser = { user, bonus, suspended, reset ->
                                        vm.adminUpdateUser(user, bonus, suspended, reset)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
