package com.example.data.live

import android.util.Log
import com.example.data.model.LiveChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Live TV Feed & CMS Parser.
 * Combines curated fast Indian/Global entertainment channels (TV Shows, Movies, Music, Kids, Sports)
 * with live auto-refreshed public iptv-org playlists so stream URLs and original broadcaster logos
 * always stay fresh, working, and fast.
 */
class LiveTvFeedRepository {

    companion object {
        private const val TAG = "LiveTvFeedRepository"

        const val IPTV_INDIA_URL = "https://iptv-org.github.io/iptv/countries/in.m3u"
        const val IPTV_HINDI_URL = "https://iptv-org.github.io/iptv/languages/hin.m3u"
        const val IPTV_NEPAL_URL = "https://iptv-org.github.io/iptv/countries/np.m3u"
        const val IPTV_MUSIC_URL = "https://iptv-org.github.io/iptv/categories/music.m3u"
        const val IPTV_SPORTS_URL = "https://iptv-org.github.io/iptv/categories/sports.m3u"
        const val IPTV_KIDS_URL = "https://iptv-org.github.io/iptv/categories/kids.m3u"
        const val IPTV_MOVIES_URL = "https://iptv-org.github.io/iptv/categories/movies.m3u"
        const val IPTV_ENTERTAINMENT_URL = "https://iptv-org.github.io/iptv/categories/entertainment.m3u"

        private val ATTR_REGEX = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

        private val NEWS_EXCLUSION_KEYWORDS = listOf(
            "news", "khabar", "samachar", "aaj tak", "abp", "ndtv", "republic",
            "times now", "cnn", "bbc ", "al jazeera", "dw ", "euronews",
            "france 24", "nhk", "cnbc", "bloomberg", "wion", "tv9", "news18",
            "news24", "india tv", "dd news", "ap1", "avenues", "bharat24",
            "headline", "bulletin", "press tv", "rt ", "fox business", "msnbc",
            "sansad", "parliament", "devotional", "bhakti", "aastha", "sanskar", "satsang"
        )
    }

    /**
     * Fetches live active streams from iptv-org (India, Hindi, Nepal, Movies, Music, Kids, Sports, Entertainment),
     * refreshes our curated channels with the latest working URLs & original broadcaster logos,
     * and appends top verified working channels with logos so users always have fast, working feeds.
     */
    suspend fun fetchDynamicOfficialLiveChannels(): List<LiveChannel> = withContext(Dispatchers.IO) {
        val baseChannels = DefaultLiveTvCatalog.verifiedOfficialChannels
        val fetchedCandidates = coroutineScope {
            val indiaJob = async { fetchM3uFromUrl(IPTV_INDIA_URL, "India", "Hindi", maxItems = 180) }
            val hindiJob = async { fetchM3uFromUrl(IPTV_HINDI_URL, "India", "Hindi", maxItems = 140) }
            val nepalJob = async { fetchM3uFromUrl(IPTV_NEPAL_URL, "Nepal", "Nepali", maxItems = 60) }
            val kidsJob = async { fetchM3uFromUrl(IPTV_KIDS_URL, "Global", "Hindi", "Kids", maxItems = 60) }
            val sportsJob = async { fetchM3uFromUrl(IPTV_SPORTS_URL, "Global", "English", "Sports", maxItems = 60) }
            val musicJob = async { fetchM3uFromUrl(IPTV_MUSIC_URL, "India", "Hindi", "Music", maxItems = 60) }
            val moviesJob = async { fetchM3uFromUrl(IPTV_MOVIES_URL, "India", "Hindi", "Movies", maxItems = 60) }
            val entJob = async { fetchM3uFromUrl(IPTV_ENTERTAINMENT_URL, "India", "Hindi", "TV Shows", maxItems = 60) }

            buildList {
                addAll(indiaJob.await())
                addAll(hindiJob.await())
                addAll(nepalJob.await())
                addAll(entJob.await())
                addAll(moviesJob.await())
                addAll(musicJob.await())
                addAll(kidsJob.await())
                addAll(sportsJob.await())
            }
        }

        if (fetchedCandidates.isEmpty()) return@withContext baseChannels

        // 1. Refresh curated channels with fresher live HTTPS URLs & original tvg-logo PNGs when available
        val refreshedCurated = baseChannels.map { curated ->
            val match = findBestMatchingFeed(curated.name, fetchedCandidates)
            if (match != null) {
                curated.copy(
                    streamUrl = match.streamUrl.ifBlank { curated.streamUrl },
                    logoUrl = if (isValidHttpsImage(match.logoUrl)) match.logoUrl else curated.logoUrl
                )
            } else {
                curated
            }
        }

        val existingKeys = refreshedCurated.map { normalizeMatchKey(it.name) }.toMutableSet()

        // 2. Append top working India / Nepal / Kids / Sports / Movies / Music channels that have original logos
        val extraVerified = fetchedCandidates
            .asSequence()
            .filter { ch ->
                ch.streamUrl.startsWith("https://", ignoreCase = true) &&
                    isValidHttpsImage(ch.logoUrl) &&
                    !isNewsChannel(ch) &&
                    ch.category in setOf("TV Shows", "Movies", "Music", "Kids", "Sports") &&
                    (ch.region in setOf("India", "Nepal") || ch.category in setOf("Kids", "Sports"))
            }
            .filter { ch ->
                val key = normalizeMatchKey(ch.name)
                key.length >= 3 && existingKeys.add(key)
            }
            .take(28)
            .toList()

        refreshedCurated + extraVerified
    }

    private fun findBestMatchingFeed(targetName: String, candidates: List<LiveChannel>): LiveChannel? {
        val normalizedTarget = normalizeMatchKey(targetName)
        if (normalizedTarget.isEmpty()) return null
        return candidates.firstOrNull { candidate ->
            val key = normalizeMatchKey(candidate.name)
            key == normalizedTarget && candidate.streamUrl.startsWith("https://", ignoreCase = true)
        } ?: candidates.firstOrNull { candidate ->
            val key = normalizeMatchKey(candidate.name)
            normalizedTarget.length >= 4 &&
                candidate.streamUrl.startsWith("https://", ignoreCase = true) &&
                (key.startsWith(normalizedTarget) || normalizedTarget.startsWith(key))
        }
    }

    private fun normalizeMatchKey(raw: String): String =
        raw.lowercase()
            .replace("hd", "")
            .replace("india", "")
            .replace("tv", "")
            .replace("live", "")
            .replace(Regex("[^a-z0-9]+"), "")
            .trim()

    suspend fun fetchM3uFromUrl(
        playlistUrl: String,
        defaultRegion: String = "Global",
        defaultLanguage: String = "English",
        forcedCategory: String? = null,
        maxItems: Int = 80
    ): List<LiveChannel> = withContext(Dispatchers.IO) {
        val raw = downloadText(playlistUrl) ?: return@withContext emptyList()
        parseM3uContent(
            m3uText = raw,
            defaultRegion = defaultRegion,
            defaultLanguage = defaultLanguage,
            forcedCategory = forcedCategory,
            maxItems = maxItems
        )
    }

    fun parseM3uContent(
        m3uText: String,
        defaultRegion: String = "Global",
        defaultLanguage: String = "English",
        forcedCategory: String? = null,
        maxItems: Int = 100
    ): List<LiveChannel> {
        val results = ArrayList<LiveChannel>()
        val lines = m3uText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

        var i = 0
        while (i < lines.size && results.size < maxItems) {
            val line = lines[i]
            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                val attrs = HashMap<String, String>()
                ATTR_REGEX.findAll(line).forEach { match ->
                    attrs[match.groupValues[1].lowercase()] = match.groupValues[2].trim()
                }
                val commaIdx = line.lastIndexOf(',')
                val rawName = if (commaIdx >= 0 && commaIdx + 1 < line.length) {
                    line.substring(commaIdx + 1).trim()
                } else {
                    attrs["tvg-name"].orEmpty().trim()
                }

                var streamUrl = ""
                var j = i + 1
                while (j < lines.size) {
                    val candidate = lines[j]
                    if (candidate.startsWith("#EXTINF", ignoreCase = true)) break
                    if (!candidate.startsWith("#")) {
                        streamUrl = candidate
                        i = j
                        break
                    }
                    j++
                }

                val skipUnreliable = rawName.contains("[Geo-blocked]", ignoreCase = true) ||
                    rawName.contains("[Not 24/7]", ignoreCase = true)
                val cleanName = rawName
                    .replace(Regex("""\s*\([^)]*\)"""), "")
                    .replace(Regex("""\s*\[[^\]]*]"""), "")
                    .trim()

                val logoUrl = attrs["tvg-logo"].orEmpty().trim()
                val rawGroup = forcedCategory ?: attrs["group-title"].orEmpty().trim()
                val normalizedCategory = normalizeCategory(rawGroup, cleanName)
                val isNews = isNewsEntry(cleanName, rawGroup, normalizedCategory)

                if (!skipUnreliable &&
                    !isNews &&
                    cleanName.isNotBlank() &&
                    isValidLiveStreamUrl(streamUrl)
                ) {
                    val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(28)
                    val uniqueHash = (cleanName.lowercase() + "|" + streamUrl.trim()).hashCode().toUInt().toString(16)
                    val detectedRegion = detectRegion(cleanName, defaultRegion)
                    val accentHex = accentForCategory(normalizedCategory)
                    results.add(
                        LiveChannel(
                            id = "cms_${detectedRegion.lowercase()}_${slug.ifBlank { "ch" }}_$uniqueHash",
                            name = cleanName,
                            badgeText = cleanName.take(8).uppercase(),
                            category = normalizedCategory,
                            region = detectedRegion,
                            language = detectLanguage(cleanName, detectedRegion, defaultLanguage),
                            currentProgram = "$normalizedCategory Live • $detectedRegion",
                            viewerCountLabel = "HD",
                            accentHex = accentHex,
                            streamUrl = streamUrl,
                            logoUrl = if (isValidHttpsImage(logoUrl)) logoUrl else "",
                            qualityBadge = if (rawName.contains("1080", true)) "1080p HD" else "HD LIVE",
                            isFeatured = false,
                            liveNow = true,
                            published = true
                        )
                    )
                }
            }
            i++
        }
        return results
    }

    fun parseJsonChannels(jsonText: String): List<LiveChannel> {
        return try {
            val arr = JSONArray(jsonText.trim())
            val out = ArrayList<LiveChannel>()
            for (idx in 0 until arr.length()) {
                val obj = arr.optJSONObject(idx) ?: continue
                val name = obj.optString("channel_name")
                    .ifBlank { obj.optString("name") }
                    .ifBlank { obj.optString("title") }
                    .trim()
                val streamUrl = obj.optString("stream_url")
                    .ifBlank { obj.optString("streamUrl") }
                    .trim()
                val logoUrl = obj.optString("logo_url")
                    .ifBlank { obj.optString("logoUrl") }
                    .ifBlank { obj.optString("posterUrl") }
                    .trim()
                val rawCategory = obj.optString("category")
                val category = normalizeCategory(rawCategory, name)
                val region = obj.optString("region").ifBlank { "India" }.trim()
                val language = obj.optString("language").ifBlank { "Hindi" }.trim()
                val featured = obj.optBoolean("featured", obj.optBoolean("isFeatured", false))

                if (name.isNotBlank() &&
                    !isNewsEntry(name, rawCategory, category) &&
                    isValidLiveStreamUrl(streamUrl)
                ) {
                    val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(28)
                    val uniqueHash = (name.lowercase() + "|" + streamUrl.trim()).hashCode().toUInt().toString(16)
                    out.add(
                        LiveChannel(
                            id = "cms_${slug.ifBlank { "ch" }}_$uniqueHash",
                            name = name,
                            badgeText = name.take(8).uppercase(),
                            category = category,
                            region = region,
                            language = language,
                            currentProgram = "$category Live • $region",
                            viewerCountLabel = if (featured) "FEATURED" else "HD",
                            accentHex = accentForCategory(category),
                            streamUrl = streamUrl,
                            logoUrl = if (isValidHttpsImage(logoUrl)) logoUrl else "",
                            qualityBadge = "HD LIVE",
                            isFeatured = featured,
                            liveNow = true,
                            published = true
                        )
                    )
                }
            }
            out
        } catch (err: Exception) {
            Log.w(TAG, "JSON channel parse failed: ${err.message}")
            emptyList()
        }
    }

    fun isValidOfficialChannel(channel: LiveChannel): Boolean {
        if (channel.name.isBlank()) return false
        if (DefaultLiveTvCatalog.isLegacyRemovedChannel(channel)) return false
        if (isNewsChannel(channel)) return false
        val stream = channel.streamUrl.trim()
        if (stream.isEmpty()) return false
        return isValidLiveStreamUrl(stream)
    }

    fun isNewsChannel(channel: LiveChannel): Boolean {
        return isNewsEntry(channel.name, channel.category, channel.category)
    }

    private fun isNewsEntry(name: String, rawGroup: String, normalizedCategory: String): Boolean {
        if (normalizedCategory.equals("News", ignoreCase = true)) return true
        val combined = "$name $rawGroup".lowercase()
        return NEWS_EXCLUSION_KEYWORDS.any { combined.contains(it) }
    }

    private fun isValidLiveStreamUrl(url: String): Boolean {
        val clean = url.trim().lowercase()
        if (!clean.startsWith("https://") && !clean.startsWith("http://")) return false
        if (clean.contains("example.com") || clean.contains("localhost")) return false
        return clean.contains(".m3u8") || clean.contains(".mpd") || clean.contains("/live") || clean.contains("hls")
    }

    private fun isValidHttpsImage(url: String): Boolean {
        val clean = url.trim().lowercase()
        if (!clean.startsWith("https://")) return false
        if (clean.contains("example.com")) return false
        val pathOnly = clean.substringBefore('?')
        if (pathOnly.endsWith(".svg")) return false
        return true
    }

    private fun normalizeCategory(raw: String, name: String): String {
        val combined = "$raw $name".lowercase()
        return when {
            combined.contains("news") || combined.contains("khabar") || combined.contains("samachar") -> "News"
            combined.contains("kid") || combined.contains("cartoon") || combined.contains("toon") ||
                combined.contains("anim") || combined.contains("gubbare") || combined.contains("chumbak") ||
                combined.contains("pogo") || combined.contains("nick") || combined.contains("hungama") -> "Kids"
            combined.contains("sport") || combined.contains("cricket") || combined.contains("fifa") ||
                combined.contains("red bull") || combined.contains("football") -> "Sports"
            combined.contains("music") || combined.contains("mtv") || combined.contains("9xm") ||
                combined.contains("jalwa") || combined.contains("mastiii") || combined.contains("showbox") ||
                combined.contains("e24") || combined.contains("zoom") -> "Music"
            combined.contains("movie") || combined.contains("cinema") || combined.contains("film") ||
                combined.contains("bollywood") || combined.contains("kadak") || combined.contains("goldmines") ||
                combined.contains("bhojpuri") || combined.contains("filamchi") -> "Movies"
            combined.contains("entertain") || combined.contains("serial") || combined.contains("show") ||
                combined.contains("drama") || combined.contains("dangal") || combined.contains("shemaroo") ||
                combined.contains("dd national") || combined.contains("dd bharati") ||
                combined.contains("manoranjan") || combined.contains("comedy") -> "TV Shows"
            else -> "TV Shows"
        }
    }

    private fun detectRegion(name: String, fallback: String): String {
        val lower = name.lowercase()
        return when {
            lower.contains("nepal") || lower.contains("kantipur") -> "Nepal"
            lower.contains("india") || lower.contains("b4u") || lower.contains("9xm") ||
                lower.contains("jalwa") || lower.contains("mastiii") || lower.contains("showbox") ||
                lower.contains("dangal") || lower.contains("shemaroo") || lower.contains("gubbare") ||
                lower.contains("goldmines") || lower.contains("manoranjan") || lower.contains("zoom") ||
                lower.contains("dd ") || lower.contains("hindi") || lower.contains("bhojpuri") -> "India"
            else -> fallback
        }
    }

    private fun detectLanguage(name: String, region: String, fallback: String): String {
        val lower = name.lowercase()
        return when {
            lower.contains("nepali") || region.equals("Nepal", true) -> "Nepali"
            lower.contains("bhojpuri") -> "Bhojpuri"
            lower.contains("punjabi") -> "Punjabi"
            lower.contains("hindi") || lower.contains("b4u") || lower.contains("9xm") ||
                lower.contains("dangal") || lower.contains("shemaroo") || lower.contains("gubbare") ||
                lower.contains("mastiii") || lower.contains("goldmines") || lower.contains("dd ") -> "Hindi"
            lower.contains("english") || lower.contains("pbs") || lower.contains("red bull") ||
                lower.contains("fifa") || lower.contains("trace") -> "English"
            else -> fallback
        }
    }

    private fun accentForCategory(category: String): String = when (category) {
        "TV Shows" -> "#F97316"
        "Movies" -> "#E50914"
        "Music" -> "#EC4899"
        "Kids" -> "#10B981"
        "Sports" -> "#2563EB"
        else -> "#E50914"
    }

    private fun downloadText(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 9_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36")
            }
            if (conn.responseCode in 200..299) {
                BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            } else {
                Log.w(TAG, "M3U fetch failed HTTP ${conn.responseCode} for $urlString")
                null
            }
        } catch (err: Exception) {
            Log.w(TAG, "M3U network error for $urlString: ${err.message}")
            null
        } finally {
            conn?.disconnect()
        }
    }
}
