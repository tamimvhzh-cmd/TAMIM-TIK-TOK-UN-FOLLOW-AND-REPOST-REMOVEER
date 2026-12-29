package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Message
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RepeatOn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TikTokFullScreenBrowser(
    initialUrl: String = TIKTOK_EMAIL_LOGIN_URL,
    mode: WebViewMode,
    onClose: () -> Unit,
    onExtracted: (ExtractedTikTokProfile, Boolean /* returnToApp */) -> Unit
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var hasLoginCookie by remember { mutableStateOf(hasTikTokSessionCookie()) }
    var autoReturned by remember { mutableStateOf(false) }
    var desktopMode by remember { mutableStateOf(false) }
    var pageErrorMessage by remember { mutableStateOf<String?>(null) }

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

    fun navigateWithUa(url: String, useDesktop: Boolean) {
        val wv = webViewRef ?: return
        desktopMode = useDesktop
        pageErrorMessage = null
        val ctx = wv.context
        wv.settings.userAgentString = if (useDesktop) DESKTOP_USER_AGENT else buildCleanMobileUserAgent(ctx)
        wv.settings.useWideViewPort = true
        wv.settings.loadWithOverviewMode = true
        wv.loadUrl(url)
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

                var pathMatch = (window.location.pathname || '').match(/^\/(@[A-Za-z0-9_.]+)/);
                if (pathMatch) { handle = pathMatch[1]; }

                var titleEl = document.querySelector('[data-e2e="user-title"]');
                if (titleEl && !handle) {
                  var t = (titleEl.innerText || '').trim();
                  if (t) handle = t.startsWith('@') ? t : '@' + t;
                }
                var subEl = document.querySelector('[data-e2e="user-subtitle"]');
                if (subEl) displayName = (subEl.innerText || '').trim().slice(0, 60);

                var avatarEl = document.querySelector('[data-e2e="user-avatar"] img, img[class*="ImgAvatar"], img[src*="tiktokcdn"]');
                if (avatarEl) avatarUrl = avatarEl.src || avatarEl.getAttribute('src') || '';

                var followEl = document.querySelector('[data-e2e="following-count"], a[href*="/following"] strong, [title*="Following"]');
                if (followEl) totalFollowing = parseNum(followEl.innerText || followEl.textContent);

                var followLinks = Array.from(document.querySelectorAll('a[href^="/@"]'));
                var seenU = {};
                var followItems = [];
                for (var i = 0; i < followLinks.length && followItems.length < 120; i++) {
                  var href = followLinks[i].getAttribute('href') || '';
                  var m = href.match(/^\/(@[A-Za-z0-9_.]+)\/?$/);
                  if (!m) continue;
                  var u = m[1];
                  if (handle && u.toLowerCase() === handle.toLowerCase()) continue;
                  if (seenU[u.toLowerCase()]) continue;
                  seenU[u.toLowerCase()] = true;
                  var label = (followLinks[i].innerText || '').trim().slice(0, 50);
                  followItems.push({ u: u, n: label });
                }

                var videoLinks = Array.from(document.querySelectorAll('a[href*="/video/"]'));
                var seenV = {};
                var repostItems = [];
                for (var j = 0; j < videoLinks.length && repostItems.length < 120; j++) {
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
                if (repostItems.length > 0) totalReposts = repostItems.length;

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
        // Slim Full-Screen Top Control Bar + Login Mode Switcher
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
                            text = if (hasLoginCookie) "লগইন সম্পন্ন — তথ্য সিংক করুন" else "TikTok লগইন",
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

                // Helpful quick switchers so user is NEVER stuck on a blank /login modal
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
                            label = "ইমেইল",
                            icon = Icons.Rounded.Email,
                            selected = currentUrl.contains("/email") && !desktopMode,
                            accent = ElectricSapphire,
                            onClick = { navigateWithUa(TIKTOK_EMAIL_LOGIN_URL, useDesktop = false) }
                        )
                        QuickWebChip(
                            label = "ফোন",
                            icon = Icons.Rounded.PhoneAndroid,
                            selected = currentUrl.contains("/phone") && !desktopMode,
                            accent = GlowingSkyCyan,
                            onClick = { navigateWithUa(TIKTOK_PHONE_LOGIN_URL, useDesktop = false) }
                        )
                        QuickWebChip(
                            label = "ডেস্কটপ",
                            icon = Icons.Rounded.Computer,
                            selected = desktopMode,
                            accent = AuroraViolet,
                            onClick = {
                                val nextDesktop = !desktopMode
                                val target = if (nextDesktop) TIKTOK_DESKTOP_LOGIN_URL else TIKTOK_EMAIL_LOGIN_URL
                                navigateWithUa(target, useDesktop = nextDesktop)
                            }
                        )
                        QuickWebChip(
                            label = "হোম",
                            icon = Icons.Rounded.Home,
                            selected = currentUrl.trimEnd('/') == TIKTOK_HOME_URL.trimEnd('/'),
                            accent = SafeEmerald,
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

        // Inline load error banner if page fails to load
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
                    TextButton(
                        onClick = {
                            pageErrorMessage = null
                            navigateWithUa(TIKTOK_DESKTOP_LOGIN_URL, useDesktop = true)
                        }
                    ) {
                        Text("ডেস্কটপ", color = GlowingSkyCyan, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Full-Screen WebView (blocks snssdk1233://, intent://, tiktok:// redirects & handles popups inline)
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
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            mediaPlaybackRequiresUserGesture = true
                            // Strip only '; wv' while keeping real device Chromium version for Sec-CH-UA parity
                            userAgentString = buildCleanMobileUserAgent(ctx)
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
                                    pageErrorMessage = "পেজ লোড হয়নি (${error?.description ?: "নেটওয়ার্ক সমস্যা"})। 'ডেস্কটপ' বা রিলোড চাপুন।"
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                val safeUrl = url.orEmpty()
                                if (safeUrl.startsWith("http")) {
                                    currentUrl = safeUrl
                                }
                                hasLoginCookie = hasTikTokSessionCookie()
                                // After login succeeds and leaves /login, gently load profile once so count/avatar can be grabbed
                                if (hasLoginCookie && !autoReturned && mode != WebViewMode.OPEN_TARGET) {
                                    val isStillLogin = safeUrl.contains("/login", ignoreCase = true)
                                    val isProfile = safeUrl.contains("/@", ignoreCase = false) ||
                                        safeUrl.contains("/profile", ignoreCase = true)
                                    if (!isStillLogin && !isProfile && safeUrl.contains("tiktok.com")) {
                                        autoReturned = true
                                        view?.loadUrl(TIKTOK_PROFILE_URL)
                                    } else if (isProfile) {
                                        runExtract(returnToApp = false)
                                    }
                                }
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                            }

                            // Keep popup login / captcha windows inside this same WebView instead of going blank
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
        }

        // Bottom Sticky Sync Bar inside Full-Screen Browser (short labels — no truncation!)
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
                        onClick = { navigateWithUa(TIKTOK_PROFILE_URL, useDesktop = desktopMode) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GlowingSkyCyan.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GlowingSkyCyan),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("প্রোফাইল", maxLines = 1)
                    }
                } else if (mode == WebViewMode.CONNECT_REPOST) {
                    OutlinedButton(
                        onClick = { navigateWithUa(TIKTOK_PROFILE_URL, useDesktop = desktopMode) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, PearlPinkGlint.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PearlPinkGlint),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.RepeatOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("প্রোফাইল", maxLines = 1)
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
    // Block snssdk1233://, tiktok://, aweme://, market://, javascript:, file://, etc.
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
