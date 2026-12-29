package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Message
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RepeatOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.example.data.FollowingCategory
import com.example.data.ParsedRepostEntry
import com.example.data.ParsedTikTokEntry
import com.example.ui.ExtractedTikTokProfile
import com.example.ui.WebViewMode
import com.example.ui.components.IridescentActionButton
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.DeepAbyssNavy
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.GlowingSkyCyan
import com.example.ui.theme.MistBlue
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PearlPinkGlint
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.WarningCoral
import com.example.ui.theme.WarningCoralContainer
import kotlinx.coroutines.delay
import org.json.JSONObject

const val TIKTOK_EMAIL_LOGIN_URL = "https://www.tiktok.com/login/phone-or-email/email"
private const val TIKTOK_PHONE_LOGIN_URL = "https://www.tiktok.com/login/phone-or-email/phone"
private const val TIKTOK_DESKTOP_LOGIN_URL = "https://www.tiktok.com/login"
private const val TIKTOK_HOME_URL = "https://www.tiktok.com/"
private const val TIKTOK_PROFILE_URL = "https://www.tiktok.com/profile"
private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private fun buildCleanMobileUserAgent(context: Context): String {
    return try {
        val def = WebSettings.getDefaultUserAgent(context)
        def
            .replace("; wv", "")
            .replace(Regex("\\sVersion/\\d+\\.\\d+"), "")
            .trim()
            .ifBlank {
                "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            }
    } catch (_: Exception) {
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}

private fun applyRequestedWithHeaderRemoval(settings: WebSettings) {
    try {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
            // Prevents leaking the Android app package name in X-Requested-With HTTP headers
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
        }
    } catch (_: Exception) {
        // Ignore gracefully if the device WebView provider lacks this feature
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TikTokFullScreenBrowser(
    initialUrl: String = TIKTOK_EMAIL_LOGIN_URL,
    mode: WebViewMode,
    onClose: () -> Unit,
    onExtracted: (ExtractedTikTokProfile, Boolean /* returnToApp */) -> Unit
) {
    val context = LocalContext.current
    val startsOnLogin = remember(initialUrl) { initialUrl.contains("/login", ignoreCase = true) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var hasLoginCookie by remember { mutableStateOf(hasTikTokSessionCookie()) }
    var autoReturned by remember { mutableStateOf(false) }
    // Default to Desktop UA on login pages because TikTok's mobile web /login blocks Android WebViews
    var desktopMode by remember { mutableStateOf(startsOnLogin) }
    var pageErrorMessage by remember { mutableStateOf<String?>(null) }
    var loginFormLooksBlank by remember { mutableStateOf(false) }
    var showDirectHandleDialog by remember { mutableStateOf(false) }
    var pageLoadTick by remember { mutableIntStateOf(0) }

    BackHandler {
        if (webViewRef?.canGoBack() == true) {
            webViewRef?.goBack()
        } else {
            onClose()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
        }
    }

    // Auto-detect blank white /login shells after page load so the user gets immediate help
    LaunchedEffect(pageLoadTick, currentUrl) {
        if (mode == WebViewMode.OPEN_TARGET) {
            loginFormLooksBlank = false
            return@LaunchedEffect
        }
        val onLogin = currentUrl.contains("/login", ignoreCase = true)
        if (!onLogin) {
            loginFormLooksBlank = false
            return@LaunchedEffect
        }
        loginFormLooksBlank = false
        delay(3500L)
        val wv = webViewRef ?: return@LaunchedEffect
        val checkJs = """
            (function() {
              try {
                var inputs = document.querySelectorAll('input, textarea').length;
                var txt = (document.body && document.body.innerText ? document.body.innerText.trim() : '');
                return inputs + '|' + txt.length;
              } catch (e) { return '0|0'; }
            })();
        """.trimIndent()
        wv.evaluateJavascript(checkJs) { raw ->
            val clean = raw?.trim()?.trim('"').orEmpty()
            val parts = clean.split('|')
            val inputCount = parts.getOrNull(0)?.toIntOrNull() ?: 0
            val textLen = parts.getOrNull(1)?.toIntOrNull() ?: 0
            if (inputCount == 0 && textLen < 80) {
                loginFormLooksBlank = true
            }
        }
    }

    fun navigateWithUa(url: String, useDesktop: Boolean) {
        val wv = webViewRef ?: return
        desktopMode = useDesktop
        pageErrorMessage = null
        loginFormLooksBlank = false
        wv.settings.userAgentString = if (useDesktop) DESKTOP_USER_AGENT else buildCleanMobileUserAgent(wv.context)
        applyRequestedWithHeaderRemoval(wv.settings)
        wv.settings.useWideViewPort = true
        wv.settings.loadWithOverviewMode = true
        wv.loadUrl(url)
    }

    fun openExternalBrowser(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        } catch (_: Exception) {
            pageErrorMessage = "বাইরের ব্রাউজার খোলা যায়নি।"
        }
    }

    fun runExtract(returnToApp: Boolean) {
        val wv = webViewRef ?: run {
            if (returnToApp) onClose()
            return
        }
        val js = """
            (function() {
              try {
                var handle = '';
                var displayName = '';
                var avatarUrl = '';
                var totalFollowing = 0;
                var totalReposts = 0;

                function parseNum(txt) {
                  if (!txt) return 0;
                  var s = String(txt).trim().toUpperCase().replace(/,/g, '');
                  if (s.endsWith('K')) return Math.round(parseFloat(s) * 1000) || 0;
                  if (s.endsWith('M')) return Math.round(parseFloat(s) * 1000000) || 0;
                  return parseInt(s.replace(/[^0-9]/g, ''), 10) || 0;
                }

                // 1) Try TikTok rehydration JSON first for exact counts, nickname, and HD avatar
                try {
                  var dataEl = document.getElementById('__UNIVERSAL_DATA_FOR_REHYDRATION__');
                  if (dataEl && dataEl.textContent) {
                    var parsed = JSON.parse(dataEl.textContent);
                    var scope = parsed['__DEFAULT_SCOPE__'] || {};
                    var detail = scope['webapp.user-detail'] || {};
                    var userInfo = detail.userInfo || {};
                    var u = userInfo.user || {};
                    var st = userInfo.stats || {};
                    if (u.uniqueId) handle = '@' + u.uniqueId;
                    if (u.nickname) displayName = String(u.nickname).slice(0, 60);
                    if (u.avatarLarger || u.avatarMedium) avatarUrl = u.avatarLarger || u.avatarMedium;
                    if (typeof st.followingCount === 'number') totalFollowing = st.followingCount;
                    if (typeof st.repostCount === 'number') totalReposts = st.repostCount;
                  }
                } catch (_err) {}

                // 2) Fallback to visible DOM selectors
                var pathMatch = (window.location.pathname || '').match(/^\/(@[A-Za-z0-9_.]+)/);
                if (pathMatch && !handle) { handle = pathMatch[1]; }

                var titleEl = document.querySelector('[data-e2e="user-title"]');
                if (titleEl && !handle) {
                  var t = (titleEl.innerText || '').trim();
                  if (t) handle = t.startsWith('@') ? t : '@' + t;
                }
                var subEl = document.querySelector('[data-e2e="user-subtitle"]');
                if (subEl && !displayName) displayName = (subEl.innerText || '').trim().slice(0, 60);

                var avatarEl = document.querySelector('[data-e2e="user-avatar"] img, img[class*="ImgAvatar"], img[src*="tiktokcdn"]');
                if (avatarEl && !avatarUrl) avatarUrl = avatarEl.src || avatarEl.getAttribute('src') || '';

                var followEl = document.querySelector('[data-e2e="following-count"], a[href*="/following"] strong, [title*="Following"]');
                if (followEl && totalFollowing <= 0) totalFollowing = parseNum(followEl.innerText || followEl.textContent);

                var followLinks = Array.from(document.querySelectorAll('a[href^="/@"]'));
                var seenU = {};
                var followItems = [];
                for (var i = 0; i < followLinks.length && followItems.length < 150; i++) {
                  var href = followLinks[i].getAttribute('href') || '';
                  var m = href.match(/^\/(@[A-Za-z0-9_.]+)\/?$/);
                  if (!m) continue;
                  var un = m[1];
                  if (handle && un.toLowerCase() === handle.toLowerCase()) continue;
                  if (seenU[un.toLowerCase()]) continue;
                  seenU[un.toLowerCase()] = true;
                  var label = (followLinks[i].innerText || '').trim().slice(0, 50);
                  followItems.push({ u: un, n: label });
                }

                var videoLinks = Array.from(document.querySelectorAll('a[href*="/video/"]'));
                var seenV = {};
                var repostItems = [];
                for (var j = 0; j < videoLinks.length && repostItems.length < 150; j++) {
                  var vhref = videoLinks[j].href || videoLinks[j].getAttribute('href') || '';
                  if (vhref.indexOf('/video/') === -1) continue;
                  if (vhref.startsWith('/')) vhref = 'https://www.tiktok.com' + vhref;
                  vhref = vhref.split('?')[0];
                  if (seenV[vhref]) continue;
                  seenV[vhref] = true;
                  var hm = vhref.match(/\/(@[A-Za-z0-9_.]+)\/video\//);
                  var vh = hm ? hm[1] : '';
                  var cap = (videoLinks[j].getAttribute('title') || videoLinks[j].innerText || '').trim().slice(0, 100);
                  repostItems.push({ url: vhref, h: vh, c: cap });
                }
                if (repostItems.length > totalReposts) totalReposts = repostItems.length;

                return JSON.stringify({
                  handle: handle,
                  displayName: displayName,
                  avatarUrl: avatarUrl,
                  totalFollowing: totalFollowing,
                  totalReposts: totalReposts,
                  followingItems: followItems,
                  repostItems: repostItems
                });
              } catch (e) {
                return JSON.stringify({});
              }
            })();
        """.trimIndent()
        wv.evaluateJavascript(js) { rawResult ->
            val parsed = parseFullProfileSnapshot(rawResult, loggedIn = hasTikTokSessionCookie())
            onExtracted(parsed, returnToApp)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        // Slim Full-Screen Top Control Bar + Quick Switchers
        Surface(
            color = DeepAbyssNavy,
            border = BorderStroke(1.dp, NavyOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onClose() },
                        modifier = Modifier.testTag("webview_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to app",
                            tint = FrostWhite
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasLoginCookie) "লগইন সম্পন্ন — তথ্য সিংক করুন" else if (desktopMode) "TikTok (ডেস্কটপ মোড)" else "TikTok লগইন",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (hasLoginCookie) SafeEmerald else GlowingSkyCyan,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentUrl.removePrefix("https://"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MistBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            pageErrorMessage = null
                            loginFormLooksBlank = false
                            webViewRef?.reload()
                        }
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = FrostWhite)
                    }
                    IconButton(
                        onClick = { runExtract(returnToApp = true) },
                        modifier = Modifier.testTag("webview_done_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Done and return to app",
                            tint = SafeEmerald
                        )
                    }
                }

                if (mode != WebViewMode.OPEN_TARGET) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QuickWebChip(
                            label = "@username",
                            icon = Icons.Rounded.AlternateEmail,
                            selected = false,
                            accent = SafeEmerald,
                            onClick = { showDirectHandleDialog = true }
                        )
                        QuickWebChip(
                            label = if (desktopMode) "মোবাইল" else "ডেস্কটপ",
                            icon = if (desktopMode) Icons.Rounded.PhoneAndroid else Icons.Rounded.Computer,
                            selected = desktopMode,
                            accent = AuroraViolet,
                            onClick = {
                                val nextDesktop = !desktopMode
                                val target = if (nextDesktop) TIKTOK_DESKTOP_LOGIN_URL else TIKTOK_EMAIL_LOGIN_URL
                                navigateWithUa(target, useDesktop = nextDesktop)
                            }
                        )
                        QuickWebChip(
                            label = "ইমেইল",
                            icon = Icons.Rounded.Email,
                            selected = currentUrl.contains("/email"),
                            accent = ElectricSapphire,
                            onClick = { navigateWithUa(TIKTOK_EMAIL_LOGIN_URL, useDesktop = desktopMode) }
                        )
                        QuickWebChip(
                            label = "ফোন",
                            icon = Icons.Rounded.PhoneAndroid,
                            selected = currentUrl.contains("/phone"),
                            accent = GlowingSkyCyan,
                            onClick = { navigateWithUa(TIKTOK_PHONE_LOGIN_URL, useDesktop = desktopMode) }
                        )
                        QuickWebChip(
                            label = "হোম",
                            icon = Icons.Rounded.Home,
                            selected = currentUrl.trimEnd('/') == TIKTOK_HOME_URL.trimEnd('/'),
                            accent = MistBlue,
                            onClick = { navigateWithUa(TIKTOK_HOME_URL, useDesktop = desktopMode) }
                        )
                    }
                }

                if (pageProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { pageProgress / 100f },
                        color = ElectricSapphire,
                        trackColor = NavyOutline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }

        if (pageErrorMessage != null) {
            Surface(
                color = WarningCoralContainer,
                border = BorderStroke(1.dp, WarningCoral.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = WarningCoral, modifier = Modifier.size(18.dp))
                    Text(
                        text = pageErrorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = FrostWhite,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(onClick = { showDirectHandleDialog = true }) {
                        Text("@username", color = SafeEmerald, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Full-Screen WebView + Smart Blank-Page Recovery Overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(ObsidianBlack)
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.apply {
                            javaScriptEnabled = true
                            javaScriptCanOpenWindowsAutomatically = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            setSupportMultipleWindows(true)
                            cacheMode = WebSettings.LOAD_DEFAULT
                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            mediaPlaybackRequiresUserGesture = true
                            userAgentString = if (startsOnLogin) DESKTOP_USER_AGENT else buildCleanMobileUserAgent(ctx)
                            applyRequestedWithHeaderRemoval(this)
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val target = request?.url?.toString().orEmpty()
                                return handleWebViewUrlOverride(view, target)
                            }

                            @Deprecated("Deprecated in Java")
                            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                                return handleWebViewUrlOverride(view, url.orEmpty())
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    pageErrorMessage = "পেজ লোড হয়নি (${error?.description ?: "নেটওয়ার্ক সমস্যা"})।"
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                val safeUrl = url.orEmpty()
                                if (safeUrl.startsWith("http")) {
                                    currentUrl = safeUrl
                                }
                                try {
                                    CookieManager.getInstance().flush()
                                } catch (_: Exception) {
                                    // ignore
                                }
                                hasLoginCookie = hasTikTokSessionCookie()
                                pageLoadTick++

                                // Make desktop TikTok login form fit cleanly on a phone screen
                                if (desktopMode && safeUrl.contains("/login", ignoreCase = true)) {
                                    view?.evaluateJavascript(
                                        """
                                        (function(){
                                          var m = document.querySelector('meta[name="viewport"]');
                                          if (!m) {
                                            m = document.createElement('meta');
                                            m.name = 'viewport';
                                            document.head.appendChild(m);
                                          }
                                          m.content = 'width=device-width, initial-scale=0.85, maximum-scale=3.0, user-scalable=yes';
                                        })();
                                        """.trimIndent(),
                                        null
                                    )
                                }

                                // Auto-grab public profile info when viewing /@username
                                val isPublicProfile = safeUrl.contains("/@", ignoreCase = false) &&
                                    !safeUrl.contains("/video/", ignoreCase = true)
                                if (isPublicProfile && mode != WebViewMode.OPEN_TARGET) {
                                    runExtract(returnToApp = false)
                                }

                                // After cookie login succeeds, gently jump to profile once
                                if (hasLoginCookie && !autoReturned && mode != WebViewMode.OPEN_TARGET) {
                                    val isStillLogin = safeUrl.contains("/login", ignoreCase = true)
                                    val isProfile = isPublicProfile || safeUrl.contains("/profile", ignoreCase = true)
                                    if (!isStillLogin && !isProfile && safeUrl.contains("tiktok.com")) {
                                        autoReturned = true
                                        view?.loadUrl(TIKTOK_PROFILE_URL)
                                    }
                                }
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                            }

                            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean = true

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?
                            ): Boolean {
                                val mainView = view ?: return false
                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                val popup = WebView(mainView.context).apply {
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            v: WebView?,
                                            req: WebResourceRequest?
                                        ): Boolean {
                                            val target = req?.url?.toString().orEmpty()
                                            if (!handleWebViewUrlOverride(mainView, target)) {
                                                mainView.loadUrl(target)
                                            }
                                            v?.destroy()
                                            return true
                                        }
                                    }
                                }
                                transport.webView = popup
                                resultMsg.sendToTarget()
                                return true
                            }
                        }
                        loadUrl(initialUrl)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Helpful overlay if TikTok blocks the /login form body with a blank white page
            if (loginFormLooksBlank && !hasLoginCookie && mode != WebViewMode.OPEN_TARGET) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBlack.copy(alpha = 0.88f))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = DeepAbyssNavy,
                        border = BorderStroke(1.2.dp, ElectricSapphire.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = AuroraViolet,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "TikTok লগইন ফর্ম লোড হয়নি",
                                style = MaterialTheme.typography.titleMedium,
                                color = FrostWhite,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "TikTok অনেক ফোনের ইন-অ্যাপ WebView-তে /login পেজ খালি রাখে। নিচের সহজ উপায়ে সরাসরি আপনার অ্যাকাউন্ট কানেক্ট করুন:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistBlue,
                                textAlign = TextAlign.Center
                            )
                            IridescentActionButton(
                                text = "@username দিয়ে কানেক্ট করুন",
                                icon = Icons.Rounded.AlternateEmail,
                                onClick = { showDirectHandleDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "direct_handle_connect_button"
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val nextDesktop = !desktopMode
                                        navigateWithUa(TIKTOK_DESKTOP_LOGIN_URL, useDesktop = nextDesktop)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, GlowingSkyCyan.copy(alpha = 0.6f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GlowingSkyCyan),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text(if (desktopMode) "মোবাইল চেষ্টা" else "ডেস্কটপ চেষ্টা", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { openExternalBrowser(TIKTOK_EMAIL_LOGIN_URL) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, NavyOutline),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Chrome", maxLines = 1)
                                }
                            }
                            TextButton(onClick = { loginFormLooksBlank = false }) {
                                Text("পেজটি আবার দেখুন", color = MistBlue)
                            }
                        }
                    }
                }
            }
        }

        // Bottom Sticky Sync Bar
        Surface(
            color = DeepAbyssNavy,
            border = BorderStroke(1.dp, NavyOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (mode == WebViewMode.CONNECT_FOLLOW) {
                    OutlinedButton(
                        onClick = { showDirectHandleDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GlowingSkyCyan.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GlowingSkyCyan),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("@user", maxLines = 1)
                    }
                } else if (mode == WebViewMode.CONNECT_REPOST) {
                    OutlinedButton(
                        onClick = { showDirectHandleDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, PearlPinkGlint.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PearlPinkGlint),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.RepeatOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("@user", maxLines = 1)
                    }
                }
                IridescentActionButton(
                    text = if (mode == WebViewMode.OPEN_TARGET) "ফিরে যান" else "সেভ ও ফিরুন",
                    icon = Icons.Rounded.CheckCircle,
                    onClick = { runExtract(returnToApp = true) },
                    modifier = Modifier.weight(1f),
                    testTag = "webview_sync_and_return_button"
                )
            }
        }
    }

    if (showDirectHandleDialog) {
        var handleInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDirectHandleDialog = false },
            containerColor = DeepAbyssNavy,
            title = { Text("TikTok @username দিন", color = FrostWhite, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "লগইন ছাড়াই আপনার পাবলিক প্রোফাইল খুলে ছবি, নাম ও মোট ফলোয়িং সংখ্যা নিয়ে নেওয়া হবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistBlue
                    )
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = { handleInput = it },
                        label = { Text("TikTok Username") },
                        placeholder = { Text("@yourname") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SafeEmerald,
                            unfocusedBorderColor = NavyOutline,
                            focusedTextColor = FrostWhite,
                            unfocusedTextColor = FrostWhite
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("direct_handle_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = handleInput.trim().removePrefix("@").replace(Regex("\\s+"), "")
                        if (clean.isNotBlank()) {
                            showDirectHandleDialog = false
                            loginFormLooksBlank = false
                            navigateWithUa("https://www.tiktok.com/@$clean", useDesktop = false)
                            onExtracted(
                                ExtractedTikTokProfile(loggedIn = true, username = "@$clean"),
                                false
                            )
                        }
                    },
                    modifier = Modifier.testTag("direct_handle_confirm")
                ) {
                    Text("প্রোফাইল খুলুন", color = SafeEmerald, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDirectHandleDialog = false }) {
                    Text("বাতিল", color = MistBlue)
                }
            }
        )
    }
}

@Composable
private fun QuickWebChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else ObsidianBlack.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, if (selected) accent else NavyOutline),
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accent else MistBlue,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) FrostWhite else MistBlue,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/**
 * Prevents Android WebView net::ERR_UNKNOWN_URL_SCHEME when TikTok tries to hijack
 * navigation to snssdk1233://, tiktok://, aweme://, intent://, or market://.
 */
private fun handleWebViewUrlOverride(view: WebView?, rawUrl: String): Boolean {
    if (rawUrl.isBlank()) return true
    val lower = rawUrl.lowercase()
    if (lower.startsWith("http://") || lower.startsWith("https://")) {
        return false
    }
    if (lower.startsWith("intent://")) {
        try {
            val intent = Intent.parseUri(rawUrl, Intent.URI_INTENT_SCHEME)
            val fallback = intent.getStringExtra("browser_fallback_url")
            if (!fallback.isNullOrBlank() && fallback.startsWith("https://", ignoreCase = true)) {
                view?.loadUrl(fallback)
            }
        } catch (_: Exception) {
            // Silently ignore malformed intent URLs
        }
        return true
    }
    return true
}

private fun hasTikTokSessionCookie(): Boolean {
    return try {
        val cookie = CookieManager.getInstance().getCookie("https://www.tiktok.com").orEmpty()
        cookie.contains("sessionid=") || cookie.contains("sid_tt=") || cookie.contains("uid_tt=")
    } catch (_: Exception) {
        false
    }
}

fun clearTikTokWebViewCookies() {
    try {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
    } catch (_: Exception) {
        // Ignore on devices without WebView provider
    }
}

private fun parseFullProfileSnapshot(rawResult: String?, loggedIn: Boolean): ExtractedTikTokProfile {
    if (rawResult.isNullOrBlank() || rawResult == "null") {
        return ExtractedTikTokProfile(loggedIn = loggedIn)
    }
    return try {
        val unquoted = if (rawResult.startsWith("\"") && rawResult.endsWith("\"")) {
            JSONObject("{\"v\":$rawResult}").getString("v")
        } else rawResult
        val obj = JSONObject(unquoted)

        val fArr = obj.optJSONArray("followingItems")
        val fList = mutableListOf<ParsedTikTokEntry>()
        if (fArr != null) {
            for (i in 0 until fArr.length()) {
                val item = fArr.optJSONObject(i) ?: continue
                val u = item.optString("u").trim()
                if (u.isNotBlank()) {
                    fList.add(ParsedTikTokEntry(u, item.optString("n"), FollowingCategory.GENERAL))
                }
            }
        }

        val vArr = obj.optJSONArray("repostItems")
        val vList = mutableListOf<ParsedRepostEntry>()
        if (vArr != null) {
            for (i in 0 until vArr.length()) {
                val item = vArr.optJSONObject(i) ?: continue
                val url = item.optString("url").trim()
                if (url.contains("/video/")) {
                    vList.add(ParsedRepostEntry(url, item.optString("h"), item.optString("c")))
                }
            }
        }

        ExtractedTikTokProfile(
            loggedIn = loggedIn,
            username = obj.optString("handle").trim(),
            displayName = obj.optString("displayName").trim(),
            avatarUrl = obj.optString("avatarUrl").trim(),
            totalFollowing = obj.optInt("totalFollowing", 0).coerceAtLeast(0),
            totalReposts = obj.optInt("totalReposts", 0).coerceAtLeast(0),
            followingItems = fList,
            repostItems = vList
        )
    } catch (_: Exception) {
        ExtractedTikTokProfile(loggedIn = loggedIn)
    }
}
