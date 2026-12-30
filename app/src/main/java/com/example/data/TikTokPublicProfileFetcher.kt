package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class PublicTikTokProfile(
    val username: String,
    val displayName: String,
    val avatarUrl: String,
    val totalFollowing: Int,
    val totalReposts: Int,
    val totalPublicVideos: Int = 0,
    val fetchedFromWeb: Boolean
)

/**
 * Fetches public TikTok profile metadata directly over HTTPS without launching
 * Android WebView (which TikTok /login frequently blocks with a blank white page).
 */
object TikTokPublicProfileFetcher {

    private const val CONNECT_TIMEOUT_MS = 8000
    private const val READ_TIMEOUT_MS = 8000
    private const val BROWSER_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    suspend fun fetch(rawHandle: String): PublicTikTokProfile = withContext(Dispatchers.IO) {
        val clean = rawHandle
            .trim()
            .removePrefix("https://www.tiktok.com/")
            .removePrefix("http://www.tiktok.com/")
            .removePrefix("https://tiktok.com/")
            .substringBefore("?")
            .substringBefore("/")
            .removePrefix("@")
            .replace(Regex("[^A-Za-z0-9_.]"), "")

        if (clean.isBlank()) {
            return@withContext PublicTikTokProfile(
                username = "",
                displayName = "",
                avatarUrl = "",
                totalFollowing = 0,
                totalReposts = 0,
                fetchedFromWeb = false
            )
        }

        // 1) Try full public profile HTML for exact following count + HD avatar
        val fromHtml = tryFetchFromProfileHtml(clean)
        if (fromHtml != null && (fromHtml.avatarUrl.isNotBlank() || fromHtml.totalFollowing > 0 || fromHtml.totalPublicVideos > 0 || fromHtml.displayName.isNotBlank())) {
            return@withContext fromHtml
        }

        // 2) Try TikTok's official public oEmbed endpoint for display name + avatar
        val fromOembed = tryFetchFromOembed(clean)
        if (fromOembed != null) {
            return@withContext fromOembed
        }

        // 3) Graceful offline/blocked fallback — keep user's real handle connected cleanly
        PublicTikTokProfile(
            username = "@$clean",
            displayName = clean,
            avatarUrl = "",
            totalFollowing = 0,
            totalReposts = 0,
            fetchedFromWeb = false
        )
    }

    private fun tryFetchFromProfileHtml(cleanHandle: String): PublicTikTokProfile? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("https://www.tiktok.com/@$cleanHandle")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", BROWSER_UA)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            }
            if (conn.responseCode !in 200..299) return null

            val html = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            val startTag = "<script id=\"__UNIVERSAL_DATA_FOR_REHYDRATION__\""
            val idx = html.indexOf(startTag)
            if (idx == -1) return null
            val gtIdx = html.indexOf('>', idx)
            val endIdx = html.indexOf("</script>", gtIdx)
            if (gtIdx == -1 || endIdx == -1) return null

            val jsonText = html.substring(gtIdx + 1, endIdx).trim()
            val root = JSONObject(jsonText)
            val scope = root.optJSONObject("__DEFAULT_SCOPE__") ?: return null
            val detail = scope.optJSONObject("webapp.user-detail") ?: return null
            val userInfo = detail.optJSONObject("userInfo") ?: return null
            val user = userInfo.optJSONObject("user") ?: return null
            val stats = userInfo.optJSONObject("stats")

            val uid = user.optString("uniqueId").ifBlank { cleanHandle }
            val nickname = user.optString("nickname").ifBlank { uid }
            val avatar = user.optString("avatarLarger").ifBlank {
                user.optString("avatarMedium").ifBlank { user.optString("avatarThumb") }
            }
            val following = stats?.optInt("followingCount", 0)?.coerceAtLeast(0) ?: 0
            val reposts = stats?.optInt("repostCount", 0)?.coerceAtLeast(0) ?: 0
            val videos = stats?.optInt("videoCount", 0)?.coerceAtLeast(0) ?: 0

            PublicTikTokProfile(
                username = "@$uid",
                displayName = nickname,
                avatarUrl = avatar,
                totalFollowing = following,
                totalReposts = reposts,
                totalPublicVideos = videos,
                fetchedFromWeb = true
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun tryFetchFromOembed(cleanHandle: String): PublicTikTokProfile? {
        var conn: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode("https://www.tiktok.com/@$cleanHandle", "UTF-8")
            val url = URL("https://www.tiktok.com/oembed?url=$encoded")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", BROWSER_UA)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) return null

            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            val obj = JSONObject(body)
            val authorId = obj.optString("author_unique_id").ifBlank { cleanHandle }
            val authorName = obj.optString("author_name").ifBlank { authorId }
            val thumb = obj.optString("thumbnail_url")
            PublicTikTokProfile(
                username = "@$authorId",
                displayName = authorName,
                avatarUrl = thumb,
                totalFollowing = 0,
                totalReposts = 0,
                fetchedFromWeb = true
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
