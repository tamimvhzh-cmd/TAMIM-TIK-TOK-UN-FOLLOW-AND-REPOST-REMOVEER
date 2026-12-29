package com.example.data

import org.json.JSONArray
import org.json.JSONObject

object TikTokImportParser {
    private val handleRegex = Regex("@?[A-Za-z0-9_.]{2,32}")

    /**
     * Parses official TikTok exported JSON (e.g., Activity -> Following List) or plain TXT handle lists.
     * Zero broad storage permissions needed; fed via SAF / OpenDocument content stream.
     */
    fun parse(rawContent: String): List<ParsedTikTokEntry> {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) return emptyList()

        val fromJson = tryParseJson(trimmed)
        if (fromJson.isNotEmpty()) return fromJson.distinctBy { it.username.lowercase() }.take(180)

        return trimmed.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { line ->
                val token = line.split(',', '\t', ' ').firstOrNull { candidate ->
                    val stripped = candidate.removePrefix("@")
                    stripped.length in 2..32 && handleRegex.matches(candidate) &&
                        !stripped.equals("date", ignoreCase = true) &&
                        !stripped.equals("username", ignoreCase = true) &&
                        !stripped.startsWith("http", ignoreCase = true)
                } ?: return@mapNotNull null
                val cleanHandle = if (token.startsWith("@")) token else "@$token"
                ParsedTikTokEntry(
                    username = cleanHandle,
                    displayName = "",
                    category = FollowingCategory.NON_MUTUAL
                )
            }
            .distinctBy { it.username.lowercase() }
            .take(180)
            .toList()
    }

    private fun tryParseJson(text: String): List<ParsedTikTokEntry> {
        if (!text.startsWith("{") && !text.startsWith("[")) return emptyList()
        val results = mutableListOf<ParsedTikTokEntry>()
        try {
            if (text.startsWith("[")) {
                extractFromArray(JSONArray(text), results)
            } else {
                extractFromObject(JSONObject(text), results)
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return results
    }

    private fun extractFromObject(obj: JSONObject, out: MutableList<ParsedTikTokEntry>) {
        val keys = listOf("UserName", "username", "handle", "uniqueId")
        for (key in keys) {
            val value = obj.optString(key, "").trim()
            if (value.isNotEmpty() && value.length <= 40) {
                val handle = if (value.startsWith("@")) value else "@$value"
                out.add(
                    ParsedTikTokEntry(
                        username = handle,
                        displayName = obj.optString("nickname", obj.optString("displayName", "")).take(60),
                        category = FollowingCategory.NON_MUTUAL
                    )
                )
                return
            }
        }
        val names = obj.keys()
        while (names.hasNext() && out.size < 200) {
            val key = names.next()
            when (val child = obj.opt(key)) {
                is JSONArray -> extractFromArray(child, out)
                is JSONObject -> extractFromObject(child, out)
            }
        }
    }

    private fun extractFromArray(arr: JSONArray, out: MutableList<ParsedTikTokEntry>) {
        for (i in 0 until arr.length()) {
            if (out.size >= 200) break
            when (val item = arr.opt(i)) {
                is JSONObject -> extractFromObject(item, out)
                is String -> {
                    val v = item.trim()
                    if (v.length in 2..32 && handleRegex.matches(v)) {
                        out.add(
                            ParsedTikTokEntry(
                                username = if (v.startsWith("@")) v else "@$v",
                                displayName = "",
                                category = FollowingCategory.NON_MUTUAL
                            )
                        )
                    }
                }
            }
        }
    }

    private val videoUrlRegex = Regex("https?://(?:www\\.|vm\\.|vt\\.|m\\.)?tiktok\\.com/[^\\s\"',<>]+")

    fun parseReposts(rawContent: String): List<ParsedRepostEntry> {
        val text = rawContent.trim()
        if (text.isEmpty()) return emptyList()
        val found = mutableListOf<ParsedRepostEntry>()
        videoUrlRegex.findAll(text).forEach { match ->
            val url = match.value.trimEnd(')', ']', '}', ';', '.')
            if (url.length in 12..300) {
                val handleMatch = Regex("(@[A-Za-z0-9_.]+)").find(url)
                found.add(
                    ParsedRepostEntry(
                        videoUrl = url,
                        creatorHandle = handleMatch?.groupValues?.get(1).orEmpty().take(60),
                        caption = ""
                    )
                )
            }
        }
        return found.distinctBy { extractVideoKey(it.videoUrl) }.take(180)
    }
}
