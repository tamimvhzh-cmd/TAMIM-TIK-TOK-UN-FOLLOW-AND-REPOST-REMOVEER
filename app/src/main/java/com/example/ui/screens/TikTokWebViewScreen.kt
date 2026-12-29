package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RepeatOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.FollowingCategory
import com.example.data.ParsedRepostEntry
import com.example.data.ParsedTikTokEntry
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
import com.example.ui.theme.RoyalSlateBlue
import com.example.ui.theme.WarningCoral
import org.json.JSONObject

private const val TIKTOK_LOGIN_URL = "https://www.tiktok.com/login"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TikTokWebViewScreen(
    pendingUrl: String?,
    isSyncing: Boolean,
    onPendingUrlConsumed: () -> Unit,
    onSyncExtracted: (handle: String, reportedTotal: Long, entries: List<ParsedTikTokEntry>) -> Unit,
    onSyncRepostsExtracted: (reportedTotal: Long, entries: List<ParsedRepostEntry>) -> Unit
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(TIKTOK_LOGIN_URL) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var showManualSyncDialog by remember { mutableStateOf(false) }
    var showManualRepostDialog by remember { mutableStateOf(false) }

    LaunchedEffect(pendingUrl, webViewRef) {
        if (!pendingUrl.isNullOrBlank() && webViewRef != null) {
            webViewRef?.loadUrl(pendingUrl)
            onPendingUrlConsumed()
        }
    }

    BackHandler(enabled = webViewRef?.canGoBack() == true) {
        webViewRef?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Browser Control Header
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = DeepAbyssNavy,
            border = BorderStroke(1.dp, ElectricSapphire.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { webViewRef?.goBack() },
                        enabled = webViewRef?.canGoBack() == true
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Web back",
                            tint = FrostWhite
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TikTok Safe Session",
                            style = MaterialTheme.typography.titleSmall,
                            color = GlowingSkyCyan
                        )
                        Text(
                            text = currentUrl.removePrefix("https://"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MistBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { webViewRef?.reload() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = FrostWhite)
                    }
                    IconButton(
                        onClick = {
                            CookieManager.getInstance().removeAllCookies(null)
                            CookieManager.getInstance().flush()
                            webViewRef?.clearCache(true)
                            webViewRef?.loadUrl(TIKTOK_LOGIN_URL)
                        },
                        modifier = Modifier.testTag("clear_tiktok_session_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Disconnect TikTok session",
                            tint = WarningCoral
                        )
                    }
                }
                if (pageProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { pageProgress / 100f },
                        color = GlowingSkyCyan,
                        trackColor = NavyOutline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }

        // Action Buttons: Analyze Following, Scan Reposts & Manual Update
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IridescentActionButton(
                text = if (isSyncing) "সিংক হচ্ছে..." else "Following",
                icon = if (isSyncing) null else Icons.Rounded.AutoAwesome,
                enabled = !isSyncing,
                onClick = {
                    val wv = webViewRef ?: return@IridescentActionButton
                    val js = """
                        (function() {
                          try {
                            var handle = '';
                            var totalFollowing = 0;
                            var pathMatch = (window.location.pathname || '').match(/^\/(@[A-Za-z0-9_.]+)/);
                            if (pathMatch) { handle = pathMatch[1]; }
                            var countEl = document.querySelector('[data-e2e="following-count"], [title*="Following"]');
                            if (countEl) {
                              var raw = (countEl.innerText || countEl.textContent || '').trim().toUpperCase();
                              if (raw.endsWith('K')) totalFollowing = Math.round(parseFloat(raw) * 1000);
                              else if (raw.endsWith('M')) totalFollowing = Math.round(parseFloat(raw) * 1000000);
                              else totalFollowing = parseInt(raw.replace(/[^0-9]/g, ''), 10) || 0;
                            }
                            var links = Array.from(document.querySelectorAll('a[href^="/@"]'));
                            var seen = {};
                            var items = [];
                            for (var i = 0; i < links.length && items.length < 100; i++) {
                              var href = links[i].getAttribute('href') || '';
                              var m = href.match(/^\/(@[A-Za-z0-9_.]+)\/?$/);
                              if (!m) continue;
                              var u = m[1];
                              if (u.toLowerCase() === handle.toLowerCase()) continue;
                              if (seen[u.toLowerCase()]) continue;
                              seen[u.toLowerCase()] = true;
                              var label = (links[i].innerText || '').trim().slice(0, 50);
                              items.push({ u: u, n: label });
                            }
                            return JSON.stringify({ handle: handle, total: totalFollowing, items: items });
                          } catch (e) {
                            return JSON.stringify({ handle: '', total: 0, items: [] });
                          }
                        })();
                    """.trimIndent()
                    wv.evaluateJavascript(js) { rawResult ->
                        val parsed = parseJsSnapshot(rawResult)
                        if (parsed.first.isBlank() && parsed.second == 0L && parsed.third.isEmpty()) {
                            showManualSyncDialog = true
                        } else {
                            onSyncExtracted(parsed.first, parsed.second, parsed.third)
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                testTag = "analyze_webview_button"
            )
            OutlinedButton(
                onClick = {
                    val wv = webViewRef ?: return@OutlinedButton
                    val js = """
                        (function() {
                          try {
                            var links = Array.from(document.querySelectorAll('a[href*="/video/"]'));
                            var seen = {};
                            var items = [];
                            for (var i = 0; i < links.length && items.length < 100; i++) {
                              var href = links[i].href || links[i].getAttribute('href') || '';
                              if (!href.includes('/video/')) continue;
                              if (href.startsWith('/')) href = 'https://www.tiktok.com' + href;
                              href = href.split('?')[0];
                              if (seen[href]) continue;
                              seen[href] = true;
                              var hm = href.match(/\/(@[A-Za-z0-9_.]+)\/video\//);
                              var handle = hm ? hm[1] : '';
                              var cap = (links[i].getAttribute('title') || links[i].innerText || '').trim().slice(0, 100);
                              items.push({ url: href, h: handle, c: cap });
                            }
                            return JSON.stringify({ total: items.length, items: items });
                          } catch (e) {
                            return JSON.stringify({ total: 0, items: [] });
                          }
                        })();
                    """.trimIndent()
                    wv.evaluateJavascript(js) { rawResult ->
                        val parsed = parseJsRepostSnapshot(rawResult)
                        if (parsed.second.isEmpty()) {
                            showManualRepostDialog = true
                        } else {
                            onSyncRepostsExtracted(parsed.first, parsed.second)
                        }
                    }
                },
                enabled = !isSyncing,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AuroraViolet.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PearlPinkGlint),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("scan_reposts_webview_button")
            ) {
                Icon(Icons.Rounded.RepeatOn, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Scan Reposts", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { showManualSyncDialog = true },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NavyOutline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostWhite),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("manual_sync_button")
            ) {
                Icon(Icons.Rounded.EditNote, contentDescription = "Manual count update", modifier = Modifier.size(20.dp))
            }
        }

        // Embedded TikTok WebView Frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianBlack)
                .border(1.dp, ElectricSapphire.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            cacheMode = WebSettings.LOAD_DEFAULT
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            userAgentString = settings.userAgentString
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                currentUrl = url ?: currentUrl
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                            }
                        }
                        loadUrl(pendingUrl ?: TIKTOK_LOGIN_URL)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (isSyncing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBlack.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = GlowingSkyCyan)
                }
            }
        }

        // Safety Disclaimer Footer
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = RoyalSlateBlue.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, NavyOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "টিপস: Profile → Following খুলে 'Following' অথবা Profile → Reposts খুলে 'Scan Reposts' চাপুন। ক্যাপচা এলে নিজে সম্পন্ন করুন।",
                style = MaterialTheme.typography.bodySmall,
                color = MistBlue,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }

    if (showManualSyncDialog) {
        ManualSnapshotDialog(
            onDismiss = { showManualSyncDialog = false },
            onSave = { handle, totalCount ->
                onSyncExtracted(handle, totalCount, emptyList())
                showManualSyncDialog = false
            }
        )
    }

    if (showManualRepostDialog) {
        ManualRepostSnapshotDialog(
            onDismiss = { showManualRepostDialog = false },
            onSave = { totalCount, url, caption ->
                val list = if (url.isNotBlank() && url.contains("tiktok.com", ignoreCase = true)) {
                    val creator = Regex("(@[A-Za-z0-9_.]+)").find(url)?.groupValues?.get(1).orEmpty()
                    listOf(ParsedRepostEntry(videoUrl = url.trim(), creatorHandle = creator, caption = caption.trim()))
                } else emptyList()
                onSyncRepostsExtracted(maxOf(totalCount, list.size.toLong()), list)
                showManualRepostDialog = false
            }
        )
    }
}

private fun parseJsSnapshot(rawResult: String?): Triple<String, Long, List<ParsedTikTokEntry>> {
    if (rawResult.isNullOrBlank() || rawResult == "null") return Triple("", 0L, emptyList())
    return try {
        val unquoted = if (rawResult.startsWith("\"") && rawResult.endsWith("\"")) {
            JSONObject("{\"v\":$rawResult}").getString("v")
        } else rawResult
        val obj = JSONObject(unquoted)
        val handle = obj.optString("handle", "").trim()
        val total = obj.optLong("total", 0L).coerceAtLeast(0L)
        val arr = obj.optJSONArray("items")
        val list = mutableListOf<ParsedTikTokEntry>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val u = item.optString("u", "").trim()
                if (u.isNotBlank()) {
                    list.add(
                        ParsedTikTokEntry(
                            username = u,
                            displayName = item.optString("n", ""),
                            category = FollowingCategory.GENERAL
                        )
                    )
                }
            }
        }
        Triple(handle, total, list)
    } catch (_: Exception) {
        Triple("", 0L, emptyList())
    }
}

private fun parseJsRepostSnapshot(rawResult: String?): Pair<Long, List<ParsedRepostEntry>> {
    if (rawResult.isNullOrBlank() || rawResult == "null") return 0L to emptyList()
    return try {
        val unquoted = if (rawResult.startsWith("\"") && rawResult.endsWith("\"")) {
            JSONObject("{\"v\":$rawResult}").getString("v")
        } else rawResult
        val obj = JSONObject(unquoted)
        val total = obj.optLong("total", 0L).coerceAtLeast(0L)
        val arr = obj.optJSONArray("items")
        val list = mutableListOf<ParsedRepostEntry>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val url = item.optString("url", "").trim()
                if (url.contains("/video/")) {
                    list.add(
                        ParsedRepostEntry(
                            videoUrl = url,
                            creatorHandle = item.optString("h", ""),
                            caption = item.optString("c", "")
                        )
                    )
                }
            }
        }
        maxOf(total, list.size.toLong()) to list
    } catch (_: Exception) {
        0L to emptyList()
    }
}

@Composable
private fun ManualSnapshotDialog(
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    var handle by remember { mutableStateOf("") }
    var countText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepAbyssNavy,
        title = { Text("প্রোফাইল স্ন্যাপশট আপডেট", color = FrostWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "ওয়েবপেজ থেকে অটো-রিড না হলে আপনার TikTok হ্যান্ডেল ও মোট Following সংখ্যা এখানে আপডেট করুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("TikTok Handle (যেমন @myid)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GlowingSkyCyan,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = countText,
                    onValueChange = { input -> countText = input.filter { it.isDigit() } },
                    label = { Text("মোট Following সংখ্যা") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GlowingSkyCyan,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val count = countText.toLongOrNull() ?: 0L
                    if (handle.isNotBlank() || count > 0L) onSave(handle.ifBlank { "@tiktok" }, count)
                }
            ) {
                Text("সেভ করুন", color = GlowingSkyCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল", color = MistBlue) }
        }
    )
}

@Composable
private fun ManualRepostSnapshotDialog(
    onDismiss: () -> Unit,
    onSave: (totalCount: Long, videoUrl: String, caption: String) -> Unit
) {
    var countText by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepAbyssNavy,
        title = { Text("রিপোস্ট স্ন্যাপশট আপডেট", color = FrostWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "পেজ থেকে ভিডিও লিংক অটো-স্ক্যান না হলে মোট রিপোস্ট সংখ্যা বা একটি TikTok ভিডিও লিংক এখানে যোগ করুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue
                )
                OutlinedTextField(
                    value = countText,
                    onValueChange = { input -> countText = input.filter { it.isDigit() } },
                    label = { Text("মোট Repost সংখ্যা") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PearlPinkGlint,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = { videoUrl = it },
                    label = { Text("ভিডিও URL (ঐচ্ছিক)") },
                    placeholder = { Text("https://www.tiktok.com/@user/video/...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AuroraViolet,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 120) caption = it },
                    label = { Text("ছোট নোট (ঐচ্ছিক)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AuroraViolet,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = FrostWhite,
                        unfocusedTextColor = FrostWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val count = countText.toLongOrNull() ?: 0L
                    if (count > 0L || videoUrl.isNotBlank()) {
                        onSave(count, videoUrl, caption)
                    }
                }
            ) {
                Text("সেভ করুন", color = PearlPinkGlint, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল", color = MistBlue) }
        }
    )
}

