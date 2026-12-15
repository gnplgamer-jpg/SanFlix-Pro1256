package com.example.data.tmdb

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class CastCrewMember(
    val id: String,
    val name: String,
    val role: String,
    val avatarUrl: String
)

data class TmdbAutoFillResult(
    val title: String,
    val tmdbId: String,
    val synopsis: String,
    val castCrew: String,
    val rating: Double,
    val releaseYear: Int,
    val seasonsCount: Int,
    val episodesCount: Int,
    val posterUrl: String,
    val backdropUrl: String,
    val trailerYoutubeId: String,
    val tags: List<String>,
    val language: String,
    val isSeries: Boolean,
    val sourceLabel: String = "TMDB"
)

data class StreamValidationResult(
    val isReachable: Boolean,
    val statusCode: Int,
    val contentType: String,
    val message: String
)

class TmdbRepository {

    companion object {
        private const val TAG = "TmdbRepository"
        private const val BASE_URL = "https://api.themoviedb.org/3"
        private const val POSTER_BASE = "https://image.tmdb.org/t/p/w500"
        private const val BACKDROP_BASE = "https://image.tmdb.org/t/p/w780"
        private const val PLACEHOLDER_KEY = "TMDB_API_KEY_PLACEHOLDER"
    }

    fun resolveEffectiveKey(runtimeApiKey: String = ""): String {
        val runtimeClean = runtimeApiKey.trim()
        if (runtimeClean.isNotEmpty() && runtimeClean != PLACEHOLDER_KEY) {
            return runtimeClean
        }
        val buildKey = BuildConfig.TMDB_API_KEY.trim()
        return if (buildKey.isNotEmpty() && buildKey != PLACEHOLDER_KEY) buildKey else ""
    }

    fun isConfigured(runtimeApiKey: String = ""): Boolean =
        resolveEffectiveKey(runtimeApiKey).isNotEmpty()

    /**
     * Fetches official watch-provider logos from TMDB (`/watch/providers/movie` & `/tv`,
     * regional first then global fallback) and maps `provider_id -> https://image.tmdb.org/t/p/w300<logo_path>`.
     */
    suspend fun fetchWatchProviderLogos(
        region: String = "IN",
        runtimeApiKey: String = ""
    ): Map<Int, String> = withContext(Dispatchers.IO) {
        val apiKey = resolveEffectiveKey(runtimeApiKey)
        if (apiKey.isEmpty()) return@withContext emptyMap()

        val cleanRegion = region.trim().uppercase().ifBlank { "IN" }
        val endpoints = listOf(
            "$BASE_URL/watch/providers/movie?watch_region=$cleanRegion",
            "$BASE_URL/watch/providers/tv?watch_region=$cleanRegion",
            "$BASE_URL/watch/providers/movie"
        )
        val logoMap = LinkedHashMap<Int, String>()
        for (endpoint in endpoints) {
            val json = fetchTmdbJson(endpoint, apiKey) ?: continue
            val results = json.optJSONArray("results") ?: continue
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val providerId = obj.optInt("provider_id", -1)
                val logoPath = obj.optString("logo_path").trim()
                if (providerId > 0 && logoPath.isNotEmpty() && !logoMap.containsKey(providerId)) {
                    val normalizedPath = if (logoPath.startsWith("/")) logoPath else "/$logoPath"
                    logoMap[providerId] = "https://image.tmdb.org/t/p/w300$normalizedPath"
                }
            }
        }
        logoMap
    }

    suspend fun scrapeByQueryOrLink(
        rawInput: String,
        preferSeries: Boolean,
        runtimeApiKey: String = ""
    ): TmdbAutoFillResult? = withContext(Dispatchers.IO) {
        val query = rawInput.trim()
        if (query.isEmpty()) return@withContext null

        val apiKey = resolveEffectiveKey(runtimeApiKey)
        if (apiKey.isNotEmpty()) {
            val tmdbResult = fetchViaTmdbApi(query, preferSeries, apiKey)
            if (tmdbResult != null) return@withContext tmdbResult
        }

        // Automatic Zero-Key Live Metadata Fallback (works out-of-the-box even when TMDB_API_KEY is not set)
        fetchViaPublicMetadataFallback(query, preferSeries)
    }

    private fun fetchViaTmdbApi(
        query: String,
        preferSeries: Boolean,
        apiKey: String
    ): TmdbAutoFillResult? {
        val imdbMatch = Regex("tt\\d{6,10}").find(query)?.value
        val tmdbUrlMatch = Regex("themoviedb\\.org/(movie|tv)/(\\d+)").find(query)
        val pureDigits = query.toIntOrNull()

        var resolvedType = if (preferSeries) "tv" else "movie"
        var resolvedId: Int? = null

        when {
            imdbMatch != null -> {
                val found = fetchTmdbJson("$BASE_URL/find/$imdbMatch?external_source=imdb_id", apiKey)
                val movieHits = found?.optJSONArray("movie_results")
                val tvHits = found?.optJSONArray("tv_results")
                if (movieHits != null && movieHits.length() > 0 && (!preferSeries || tvHits == null || tvHits.length() == 0)) {
                    resolvedType = "movie"
                    resolvedId = movieHits.optJSONObject(0)?.optInt("id")
                } else if (tvHits != null && tvHits.length() > 0) {
                    resolvedType = "tv"
                    resolvedId = tvHits.optJSONObject(0)?.optInt("id")
                }
            }
            tmdbUrlMatch != null -> {
                resolvedType = tmdbUrlMatch.groupValues[1]
                resolvedId = tmdbUrlMatch.groupValues[2].toIntOrNull()
            }
            pureDigits != null -> {
                resolvedId = pureDigits
            }
            else -> {
                val preferredEndpoint = if (preferSeries) "tv" else "movie"
                val primaryJson = fetchTmdbJson(
                    "$BASE_URL/search/$preferredEndpoint?query=${encode(query)}&include_adult=true",
                    apiKey
                )
                val primaryHit = primaryJson?.optJSONArray("results")?.optJSONObject(0)
                if (primaryHit != null && primaryHit.optInt("id", 0) > 0) {
                    resolvedType = preferredEndpoint
                    resolvedId = primaryHit.optInt("id")
                } else {
                    val multiJson = fetchTmdbJson(
                        "$BASE_URL/search/multi?query=${encode(query)}&include_adult=true",
                        apiKey
                    )
                    val results = multiJson?.optJSONArray("results")
                    if (results != null) {
                        for (i in 0 until results.length()) {
                            val hit = results.optJSONObject(i) ?: continue
                            val mType = hit.optString("media_type")
                            if (mType == "movie" || mType == "tv") {
                                resolvedType = mType
                                resolvedId = hit.optInt("id")
                                break
                            }
                        }
                    }
                }
            }
        }

        val finalId = resolvedId ?: return null
        var details = fetchTmdbJson("$BASE_URL/$resolvedType/$finalId?append_to_response=credits,videos", apiKey)
        if (details == null && pureDigits != null) {
            resolvedType = if (resolvedType == "movie") "tv" else "movie"
            details = fetchTmdbJson("$BASE_URL/$resolvedType/$finalId?append_to_response=credits,videos", apiKey)
        }
        val obj = details ?: return null

        val isSeries = resolvedType == "tv"
        val title = if (isSeries) {
            obj.optString("name").ifBlank { obj.optString("original_name") }
        } else {
            obj.optString("title").ifBlank { obj.optString("original_title") }
        }
        if (title.isBlank()) return null

        val synopsis = obj.optString("overview")
        val rating = obj.optDouble("vote_average", 8.0).coerceIn(1.0, 10.0)
        val dateStr = if (isSeries) obj.optString("first_air_date") else obj.optString("release_date")
        val year = dateStr.take(4).toIntOrNull() ?: 2026
        val seasons = if (isSeries) obj.optInt("number_of_seasons", 1).coerceAtLeast(1) else 1
        val episodes = if (isSeries) obj.optInt("number_of_episodes", 8) else 0

        val posterPath = obj.optString("poster_path")
        val backdropPath = obj.optString("backdrop_path")
        val posterUrl = if (posterPath.isNotBlank()) "$POSTER_BASE$posterPath" else ""
        val backdropUrl = if (backdropPath.isNotBlank()) "$BACKDROP_BASE$backdropPath" else posterUrl

        val castNames = ArrayList<String>()
        val credits = obj.optJSONObject("credits")
        val castArr = credits?.optJSONArray("cast")
        if (castArr != null) {
            for (i in 0 until minOf(castArr.length(), 6)) {
                val n = castArr.optJSONObject(i)?.optString("name").orEmpty()
                if (n.isNotBlank()) castNames.add(n)
            }
        }
        val crewArr = credits?.optJSONArray("crew")
        if (crewArr != null) {
            for (i in 0 until crewArr.length()) {
                val c = crewArr.optJSONObject(i) ?: continue
                if (c.optString("job").equals("Director", ignoreCase = true)) {
                    val d = c.optString("name")
                    if (d.isNotBlank()) {
                        castNames.add("Dir. $d")
                        break
                    }
                }
            }
        }

        var trailerKey = ""
        val videosArr = obj.optJSONObject("videos")?.optJSONArray("results")
        if (videosArr != null) {
            for (i in 0 until videosArr.length()) {
                val v = videosArr.optJSONObject(i) ?: continue
                if (v.optString("site").equals("YouTube", ignoreCase = true)) {
                    val k = v.optString("key")
                    if (k.isNotBlank()) {
                        if (v.optString("type").equals("Trailer", ignoreCase = true)) {
                            trailerKey = k
                            break
                        } else if (trailerKey.isEmpty()) {
                            trailerKey = k
                        }
                    }
                }
            }
        }

        val tags = ArrayList<String>()
        val genresArr = obj.optJSONArray("genres")
        if (genresArr != null) {
            for (i in 0 until genresArr.length()) {
                val gName = genresArr.optJSONObject(i)?.optString("name").orEmpty()
                if (gName.isNotBlank()) tags.add(gName)
            }
        }
        val origLang = obj.optString("original_language", "en").lowercase()
        val mappedLanguage = mapLanguageAndAddRegionTag(origLang, tags)

        return TmdbAutoFillResult(
            title = title,
            tmdbId = finalId.toString(),
            synopsis = synopsis,
            castCrew = castNames.joinToString(", "),
            rating = rating,
            releaseYear = year,
            seasonsCount = seasons,
            episodesCount = episodes,
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            trailerYoutubeId = trailerKey,
            tags = tags.distinct(),
            language = mappedLanguage,
            isSeries = isSeries,
            sourceLabel = "TMDB API"
        )
    }

    /**
     * Public zero-key live metadata fetcher combining:
     * 1) Public TMDB page OpenGraph metadata (for direct themoviedb.org links or numeric TMDB IDs)
     * 2) IMDb public suggestion endpoint (title / IMDb ID, cast, year, official poster)
     * 3) TVMaze public API (Web Series synopsis, genres, rating, cast, episodes)
     * 4) iTunes public movie search API (Movie synopsis, genre, year, high-res artwork)
     */
    private fun fetchViaPublicMetadataFallback(
        query: String,
        preferSeries: Boolean
    ): TmdbAutoFillResult? {
        // 1. Direct TMDB link or numeric TMDB ID -> scrape public OpenGraph tags from themoviedb.org
        val tmdbUrlMatch = Regex("themoviedb\\.org/(movie|tv)/(\\d+)").find(query)
        val pureDigits = query.toIntOrNull()
        if (tmdbUrlMatch != null || pureDigits != null) {
            val type = tmdbUrlMatch?.groupValues?.get(1) ?: if (preferSeries) "tv" else "movie"
            val id = tmdbUrlMatch?.groupValues?.get(2) ?: pureDigits.toString()
            val ogResult = fetchTmdbPublicPageOg(type, id)
                ?: if (pureDigits != null) fetchTmdbPublicPageOg(if (type == "movie") "tv" else "movie", id) else null
            if (ogResult != null) return ogResult
        }

        // Clean search term if user pasted an IMDb URL
        val imdbId = Regex("tt\\d{6,10}").find(query)?.value
        val searchTerm = imdbId ?: query

        // 2. Query IMDb public suggestion API (zero-key)
        val imdbHit = fetchImdbSuggestion(searchTerm, preferSeries)
        val resolvedTitle = imdbHit?.title?.ifBlank { searchTerm } ?: searchTerm
        val detectedSeries = imdbHit?.isSeries ?: preferSeries

        // 3. Enrich with TVMaze (if series) or iTunes (if movie)
        val tvMaze = if (detectedSeries || preferSeries) fetchTvMazeShow(resolvedTitle) else null
        val itunes = if (!detectedSeries && tvMaze == null) fetchItunesMovie(resolvedTitle) else null

        if (imdbHit == null && tvMaze == null && itunes == null) {
            // One last cross-check in case user picked wrong media type tab
            val altTv = fetchTvMazeShow(resolvedTitle)
            val altMovie = if (altTv == null) fetchItunesMovie(resolvedTitle) else null
            return altTv ?: altMovie
        }

        val finalTitle = imdbHit?.title?.ifBlank { null }
            ?: tvMaze?.title?.ifBlank { null }
            ?: itunes?.title?.ifBlank { null }
            ?: return null

        val finalIsSeries = when {
            imdbHit != null -> imdbHit.isSeries
            tvMaze != null -> true
            else -> false
        }
        val finalSynopsis = tvMaze?.synopsis?.ifBlank { null }
            ?: itunes?.synopsis?.ifBlank { null }
            ?: imdbHit?.synopsis.orEmpty()
        val finalCast = imdbHit?.castCrew?.ifBlank { null }
            ?: tvMaze?.castCrew?.ifBlank { null }
            ?: itunes?.castCrew.orEmpty()
        val finalPoster = imdbHit?.posterUrl?.ifBlank { null }
            ?: tvMaze?.posterUrl?.ifBlank { null }
            ?: itunes?.posterUrl.orEmpty()
        val finalBackdrop = tvMaze?.backdropUrl?.ifBlank { null }
            ?: imdbHit?.backdropUrl?.ifBlank { null }
            ?: finalPoster
        val finalYear = imdbHit?.releaseYear?.takeIf { it > 1900 }
            ?: tvMaze?.releaseYear?.takeIf { it > 1900 }
            ?: itunes?.releaseYear?.takeIf { it > 1900 }
            ?: 2026
        val finalRating = tvMaze?.rating?.takeIf { it > 0.0 }
            ?: itunes?.rating?.takeIf { it > 0.0 }
            ?: 8.2
        val mergedTags = buildList {
            tvMaze?.tags?.let { addAll(it) }
            itunes?.tags?.let { addAll(it) }
            if (isEmpty()) add(if (finalIsSeries) "Web Series" else "Action")
        }.distinct()
        val finalLang = tvMaze?.language?.ifBlank { null }
            ?: itunes?.language?.ifBlank { null }
            ?: "Hindi"

        val resolvedTmdbId = imdbHit?.tmdbId?.ifBlank { null } ?: tvMaze?.tmdbId.orEmpty()
        val resolvedTrailerKey = resolveTrailerKeySync(
            title = finalTitle,
            releaseYear = finalYear,
            tmdbId = resolvedTmdbId,
            isSeries = finalIsSeries,
            apiKey = ""
        ).orEmpty()

        return TmdbAutoFillResult(
            title = finalTitle,
            tmdbId = resolvedTmdbId,
            synopsis = finalSynopsis,
            castCrew = finalCast,
            rating = finalRating.coerceIn(1.0, 10.0),
            releaseYear = finalYear,
            seasonsCount = tvMaze?.seasonsCount ?: 1,
            episodesCount = tvMaze?.episodesCount ?: if (finalIsSeries) 8 else 0,
            posterUrl = finalPoster,
            backdropUrl = finalBackdrop,
            trailerYoutubeId = resolvedTrailerKey,
            tags = mergedTags,
            language = finalLang,
            isSeries = finalIsSeries,
            sourceLabel = "Live Metadata"
        )
    }

    private fun fetchTmdbPublicPageOg(type: String, id: String): TmdbAutoFillResult? {
        val html = fetchText("https://www.themoviedb.org/$type/$id") ?: return null
        val ogTitle = extractMetaContent(html, "og:title")
            ?.replace(Regex("\\s*—\\s*The Movie Database.*$"), "")
            ?.trim()
            .orEmpty()
        if (ogTitle.isBlank()) return null

        val yearMatch = Regex("\\((\\d{4})\\)").find(ogTitle)?.groupValues?.get(1)?.toIntOrNull()
        val cleanTitle = ogTitle.replace(Regex("\\s*\\(\\d{4}\\)\\s*$"), "").trim()
        val ogDesc = extractMetaContent(html, "og:description").orEmpty().trim()
        val ogImage = extractMetaContent(html, "og:image").orEmpty().trim()
            .let { img ->
                when {
                    img.startsWith("http") -> img
                    img.startsWith("/") -> "https://image.tmdb.org$img"
                    else -> ""
                }
            }
        val trailerKey = extractYoutubeKeyFromTmdbHtml(html)
            ?: fetchYoutubeKeyFromTmdbVideosPage(type, id)
            ?: fetchYoutubeTrailerKeyFromYoutubeSearch(cleanTitle.ifBlank { ogTitle }, yearMatch ?: 0)
            ?: ""

        return TmdbAutoFillResult(
            title = cleanTitle.ifBlank { ogTitle },
            tmdbId = id,
            synopsis = ogDesc,
            castCrew = "",
            rating = 8.2,
            releaseYear = yearMatch ?: 2026,
            seasonsCount = 1,
            episodesCount = if (type == "tv") 8 else 0,
            posterUrl = ogImage,
            backdropUrl = ogImage,
            trailerYoutubeId = trailerKey,
            tags = listOf(if (type == "tv") "Web Series" else "Movie"),
            language = "Hindi",
            isSeries = type == "tv",
            sourceLabel = "TMDB Web"
        )
    }

    /**
     * Automatically resolves an official YouTube Trailer Video ID (11-char key) for direct in-app playback:
     * 1) TMDB API `/movie/{id}/videos` or `/tv/{id}/videos` (when TMDB API key is configured)
     * 2) Zero-key TMDB public web page (`/movie|tv/{id}/videos?active_nav_item=Trailers`)
     * 3) Zero-key live YouTube official trailer lookup
     */
    suspend fun fetchTrailerYoutubeKey(
        title: String,
        releaseYear: Int = 0,
        tmdbId: String = "",
        isSeries: Boolean = false,
        runtimeApiKey: String = ""
    ): String? = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() && tmdbId.isBlank()) return@withContext null
        val apiKey = resolveEffectiveKey(runtimeApiKey)
        resolveTrailerKeySync(
            title = cleanTitle,
            releaseYear = releaseYear,
            tmdbId = tmdbId.trim(),
            isSeries = isSeries,
            apiKey = apiKey
        )
    }

    private fun resolveTrailerKeySync(
        title: String,
        releaseYear: Int,
        tmdbId: String,
        isSeries: Boolean,
        apiKey: String
    ): String? {
        // Tier 1: TMDB API when key is configured
        if (apiKey.isNotEmpty()) {
            val apiKeyHit = fetchTrailerKeyViaTmdbApi(
                title = title,
                releaseYear = releaseYear,
                tmdbId = tmdbId,
                isSeries = isSeries,
                apiKey = apiKey
            )
            if (!apiKeyHit.isNullOrBlank()) return apiKeyHit
        }

        // Tier 2: Zero-key TMDB public web page scrape
        val tmdbType = if (isSeries) "tv" else "movie"
        val numericId = extractNumericTmdbId(tmdbId)
            ?: searchTmdbPublicWebId(title, releaseYear, tmdbType)
        if (!numericId.isNullOrBlank()) {
            val webHit = fetchYoutubeKeyFromTmdbVideosPage(tmdbType, numericId)
                ?: fetchYoutubeKeyFromTmdbVideosPage(if (tmdbType == "movie") "tv" else "movie", numericId)
            if (!webHit.isNullOrBlank()) return webHit
        }

        // Tier 3: Zero-key live YouTube official trailer videoId resolver
        if (title.isNotBlank()) {
            return fetchYoutubeTrailerKeyFromYoutubeSearch(title, releaseYear)
        }
        return null
    }

    private fun fetchTrailerKeyViaTmdbApi(
        title: String,
        releaseYear: Int,
        tmdbId: String,
        isSeries: Boolean,
        apiKey: String
    ): String? {
        var resolvedType = if (isSeries) "tv" else "movie"
        var resolvedId: Int? = extractNumericTmdbId(tmdbId)?.toIntOrNull()

        if (resolvedId == null) {
            val imdbId = Regex("tt\\d{6,10}").find(tmdbId)?.value
            if (imdbId != null) {
                val found = fetchTmdbJson("$BASE_URL/find/$imdbId?external_source=imdb_id", apiKey)
                val movieHits = found?.optJSONArray("movie_results")
                val tvHits = found?.optJSONArray("tv_results")
                if (!isSeries && movieHits != null && movieHits.length() > 0) {
                    resolvedType = "movie"
                    resolvedId = movieHits.optJSONObject(0)?.optInt("id")
                } else if (tvHits != null && tvHits.length() > 0) {
                    resolvedType = "tv"
                    resolvedId = tvHits.optJSONObject(0)?.optInt("id")
                } else if (movieHits != null && movieHits.length() > 0) {
                    resolvedType = "movie"
                    resolvedId = movieHits.optJSONObject(0)?.optInt("id")
                }
            }
        }

        if (resolvedId == null && title.isNotBlank()) {
            val yearParam = if (releaseYear > 1900) {
                if (isSeries) "&first_air_date_year=$releaseYear" else "&year=$releaseYear"
            } else {
                ""
            }
            val searchJson = fetchTmdbJson(
                "$BASE_URL/search/$resolvedType?query=${encode(title)}$yearParam&include_adult=true",
                apiKey
            ) ?: fetchTmdbJson(
                "$BASE_URL/search/multi?query=${encode(title)}&include_adult=true",
                apiKey
            )
            val results = searchJson?.optJSONArray("results")
            if (results != null && results.length() > 0) {
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val id = item.optInt("id", 0)
                    if (id > 0) {
                        val mediaType = item.optString("media_type")
                        if (mediaType == "movie" || mediaType == "tv") {
                            resolvedType = mediaType
                        }
                        resolvedId = id
                        break
                    }
                }
            }
        }

        val finalId = resolvedId ?: return null
        val videosJson = fetchTmdbJson("$BASE_URL/$resolvedType/$finalId/videos", apiKey)
            ?: fetchTmdbJson("$BASE_URL/${if (resolvedType == "movie") "tv" else "movie"}/$finalId/videos", apiKey)
            ?: return null
        val results = videosJson.optJSONArray("results") ?: return null

        var officialTrailer: String? = null
        var anyTrailer: String? = null
        var anyTeaser: String? = null
        var anyYoutube: String? = null

        for (i in 0 until results.length()) {
            val v = results.optJSONObject(i) ?: continue
            if (!v.optString("site").equals("YouTube", ignoreCase = true)) continue
            val key = v.optString("key").trim()
            if (!isValidYoutubeKey(key)) continue
            val type = v.optString("type").lowercase()
            val official = v.optBoolean("official", false)
            when {
                type == "trailer" && official -> {
                    officialTrailer = key
                    break
                }
                type == "trailer" && anyTrailer == null -> anyTrailer = key
                type == "teaser" && anyTeaser == null -> anyTeaser = key
                anyYoutube == null -> anyYoutube = key
            }
        }
        return officialTrailer ?: anyTrailer ?: anyTeaser ?: anyYoutube
    }

    private fun extractNumericTmdbId(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        if (clean.all { it.isDigit() }) return clean
        return Regex("themoviedb\\.org/(?:movie|tv)/(\\d+)").find(clean)?.groupValues?.getOrNull(1)
    }

    private fun searchTmdbPublicWebId(title: String, releaseYear: Int, preferredType: String): String? {
        if (title.isBlank()) return null
        val q = if (releaseYear > 1900) "$title $releaseYear" else title
        val html = fetchText("https://www.themoviedb.org/search/$preferredType?query=${encode(q)}")
            ?: fetchText("https://www.themoviedb.org/search?query=${encode(title)}")
            ?: return null
        val preferredMatch = Regex("""href="/$preferredType/(\d+)""").find(html)?.groupValues?.getOrNull(1)
        if (!preferredMatch.isNullOrBlank()) return preferredMatch
        return Regex("""href="/(?:movie|tv)/(\d+)""").find(html)?.groupValues?.getOrNull(1)
    }

    private fun fetchYoutubeKeyFromTmdbVideosPage(type: String, numericId: String): String? {
        val trailersHtml = fetchText("https://www.themoviedb.org/$type/$numericId/videos?active_nav_item=Trailers")
        extractYoutubeKeyFromTmdbHtml(trailersHtml.orEmpty())?.let { return it }
        val mainHtml = fetchText("https://www.themoviedb.org/$type/$numericId")
        return extractYoutubeKeyFromTmdbHtml(mainHtml.orEmpty())
    }

    private fun extractYoutubeKeyFromTmdbHtml(html: String): String? {
        if (html.isBlank()) return null
        val patterns = listOf(
            Regex("""data-site=["']YouTube["'][^>]*data-id=["']([A-Za-z0-9_-]{11})["']""", RegexOption.IGNORE_CASE),
            Regex("""data-id=["']([A-Za-z0-9_-]{11})["'][^>]*data-site=["']YouTube["']""", RegexOption.IGNORE_CASE),
            Regex("""class=["'][^"']*play_trailer[^"']*["'][^>]*data-id=["']([A-Za-z0-9_-]{11})["']""", RegexOption.IGNORE_CASE),
            Regex("""youtube\.com/(?:watch\?v=|embed/)([A-Za-z0-9_-]{11})""", RegexOption.IGNORE_CASE),
            Regex("""youtu\.be/([A-Za-z0-9_-]{11})""", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val key = regex.find(html)?.groupValues?.getOrNull(1)
            if (key != null && isValidYoutubeKey(key)) return key
        }
        return null
    }

    private fun fetchYoutubeTrailerKeyFromYoutubeSearch(title: String, releaseYear: Int): String? {
        val query = buildString {
            append(title.trim())
            if (releaseYear > 1900) {
                append(' ')
                append(releaseYear)
            }
            append(" official trailer")
        }
        val html = fetchText("https://www.youtube.com/results?search_query=${encode(query)}") ?: return null
        val match = Regex(""""videoId"\s*:\s*"([A-Za-z0-9_-]{11})"""").find(html)
        val key = match?.groupValues?.getOrNull(1)
        return key?.takeIf { isValidYoutubeKey(it) }
    }

    private fun isValidYoutubeKey(key: String): Boolean =
        key.matches(Regex("^[A-Za-z0-9_-]{11}$"))

    private fun fetchImdbSuggestion(query: String, preferSeries: Boolean): TmdbAutoFillResult? {
        val encoded = encode(query.lowercase()).replace("+", "%20")
        val json = fetchJson("https://v3.sg.media-imdb.com/suggestion/x/$encoded.json") ?: return null
        val arr = json.optJSONArray("d") ?: return null
        if (arr.length() == 0) return null

        var bestObj: JSONObject? = null
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val id = item.optString("id")
            if (!id.startsWith("tt")) continue
            val qid = item.optString("qid").lowercase()
            val isTv = qid.contains("series") || qid.contains("tv")
            if (bestObj == null) bestObj = item
            if ((preferSeries && isTv) || (!preferSeries && !isTv)) {
                bestObj = item
                break
            }
        }
        val chosen = bestObj ?: return null
        val title = chosen.optString("l").trim()
        if (title.isBlank()) return null

        val qid = chosen.optString("qid").lowercase()
        val isSeries = qid.contains("series") || qid.contains("tv")
        val poster = chosen.optJSONObject("i")?.optString("imageUrl").orEmpty().trim()
        val year = chosen.optInt("y", 2026).takeIf { it > 1900 } ?: 2026
        val cast = chosen.optString("s").trim()

        return TmdbAutoFillResult(
            title = title,
            tmdbId = chosen.optString("id"),
            synopsis = "",
            castCrew = cast,
            rating = 8.2,
            releaseYear = year,
            seasonsCount = 1,
            episodesCount = if (isSeries) 8 else 0,
            posterUrl = poster,
            backdropUrl = poster,
            trailerYoutubeId = "",
            tags = emptyList(),
            language = "Hindi",
            isSeries = isSeries,
            sourceLabel = "IMDb Live"
        )
    }

    private fun fetchTvMazeShow(query: String): TmdbAutoFillResult? {
        val json = fetchJson("https://api.tvmaze.com/singlesearch/shows?q=${encode(query)}&embed=cast")
            ?: return null
        val name = json.optString("name").trim()
        if (name.isBlank()) return null

        val rawSummary = json.optString("summary")
        val synopsis = stripHtml(rawSummary)
        val rating = json.optJSONObject("rating")?.optDouble("average", 8.2)
            ?.takeIf { !it.isNaN() && it > 0.0 } ?: 8.2
        val premiered = json.optString("premiered")
        val year = premiered.take(4).toIntOrNull() ?: 2026
        val imageObj = json.optJSONObject("image")
        val poster = imageObj?.optString("original").orEmpty()
            .ifBlank { imageObj?.optString("medium").orEmpty() }
            .replace("http://", "https://")
        val language = json.optString("language").ifBlank { "English" }

        val tags = ArrayList<String>()
        val genres = json.optJSONArray("genres")
        if (genres != null) {
            for (i in 0 until genres.length()) {
                val g = genres.optString(i).trim()
                if (g.isNotBlank()) tags.add(g)
            }
        }

        val castNames = ArrayList<String>()
        val castArr = json.optJSONObject("_embedded")?.optJSONArray("cast")
        if (castArr != null) {
            for (i in 0 until minOf(castArr.length(), 6)) {
                val personName = castArr.optJSONObject(i)
                    ?.optJSONObject("person")
                    ?.optString("name")
                    .orEmpty()
                    .trim()
                if (personName.isNotBlank()) castNames.add(personName)
            }
        }

        val imdbId = json.optJSONObject("externals")?.optString("imdb").orEmpty()

        return TmdbAutoFillResult(
            title = name,
            tmdbId = imdbId,
            synopsis = synopsis,
            castCrew = castNames.joinToString(", "),
            rating = rating.coerceIn(1.0, 10.0),
            releaseYear = year,
            seasonsCount = 1,
            episodesCount = 8,
            posterUrl = poster,
            backdropUrl = poster,
            trailerYoutubeId = "",
            tags = tags.distinct(),
            language = language,
            isSeries = true,
            sourceLabel = "TVMaze Live"
        )
    }

    private fun fetchItunesMovie(query: String): TmdbAutoFillResult? {
        val json = fetchJson("https://itunes.apple.com/search?term=${encode(query)}&media=movie&limit=5")
            ?: return null
        val results = json.optJSONArray("results") ?: return null
        if (results.length() == 0) return null

        val hit = results.optJSONObject(0) ?: return null
        val title = hit.optString("trackName").trim()
        if (title.isBlank()) return null

        val synopsis = hit.optString("longDescription")
            .ifBlank { hit.optString("shortDescription") }
            .trim()
        val year = hit.optString("releaseDate").take(4).toIntOrNull() ?: 2026
        val genre = hit.optString("primaryGenreName").trim()
        val director = hit.optString("artistName").trim()
        val rawArt = hit.optString("artworkUrl100").trim()
        val poster = rawArt.replace("100x100bb", "600x600bb")

        return TmdbAutoFillResult(
            title = title,
            tmdbId = "",
            synopsis = synopsis,
            castCrew = if (director.isNotBlank()) "Dir. $director" else "",
            rating = 8.2,
            releaseYear = year,
            seasonsCount = 1,
            episodesCount = 0,
            posterUrl = poster,
            backdropUrl = poster,
            trailerYoutubeId = "",
            tags = listOfNotNull(genre.takeIf { it.isNotBlank() }),
            language = "Hindi",
            isSeries = false,
            sourceLabel = "iTunes Live"
        )
    }

    private fun mapLanguageAndAddRegionTag(origLang: String, tags: MutableList<String>): String =
        when (origLang) {
            "hi" -> {
                tags.add("Bollywood")
                "Hindi"
            }
            "ne" -> {
                tags.add("Nepali")
                "Nepali"
            }
            "ta" -> {
                tags.add("South Indian")
                "Tamil"
            }
            "te" -> {
                tags.add("Tollywood")
                "Telugu"
            }
            "bho" -> {
                tags.add("Bhojpuri")
                "Bhojpuri"
            }
            else -> {
                tags.add("Hollywood")
                "English"
            }
        }

    suspend fun validateStreamUrl(urlString: String): StreamValidationResult = withContext(Dispatchers.IO) {
        val clean = com.example.player.StreamLinkResolver.sanitizeInputUrl(urlString)
        if (clean.isEmpty()) {
            return@withContext StreamValidationResult(
                isReachable = false,
                statusCode = 0,
                contentType = "",
                message = "Invalid URL — paste a valid https:// stream, CDN, or embed link"
            )
        }
        val resolved = com.example.player.StreamLinkResolver.classify(clean)
        if (resolved.isLikelyExpired) {
            return@withContext StreamValidationResult(
                isReachable = false,
                statusCode = 403,
                contentType = "",
                message = "Signed CDN Link Expired (X-Amz-Expires elapsed) — generate a fresh URL"
            )
        }
        val targetUrl = resolved.url.ifBlank { clean }
        val browserUa = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        var connection: HttpURLConnection? = null
        try {
            // Presigned S3 / Cloudflare R2 / Google Drive URLs require GET with Range (HEAD often returns 403).
            val startWithRangeGet = com.example.player.StreamLinkResolver.isPresignedCloudUrl(targetUrl) ||
                resolved.kind == com.example.player.StreamLinkKind.SIGNED_CDN_DIRECT ||
                resolved.kind == com.example.player.StreamLinkKind.GOOGLE_DRIVE_DIRECT

            connection = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = if (startWithRangeGet) "GET" else "HEAD"
                instanceFollowRedirects = true
                connectTimeout = 9_000
                readTimeout = 9_000
                setRequestProperty("User-Agent", browserUa)
                setRequestProperty("Accept", "*/*")
                if (startWithRangeGet) {
                    setRequestProperty("Range", "bytes=0-1")
                }
            }
            var code = connection.responseCode
            var contentType = connection.contentType.orEmpty()
            if (!startWithRangeGet && (code == 400 || code == 403 || code == 405 || code == 501)) {
                connection.disconnect()
                connection = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = 9_000
                    readTimeout = 9_000
                    setRequestProperty("Range", "bytes=0-1024")
                    setRequestProperty("User-Agent", browserUa)
                    setRequestProperty("Accept", "*/*")
                }
                code = connection.responseCode
                contentType = connection.contentType.orEmpty()
            }
            val ctLower = contentType.lowercase()
            val isHtmlResponse = ctLower.contains("text/html")
            val isOk = code in 200..399
            val isCloudflareProtectedEmbed = (code == 403 || code == 503) &&
                resolved.kind == com.example.player.StreamLinkKind.WEB_EMBED
            val isGoogleDrive = resolved.kind == com.example.player.StreamLinkKind.GOOGLE_DRIVE_DIRECT

            val statusMessage = when {
                isOk && isGoogleDrive && isHtmlResponse ->
                    "Google Drive Ready (Large File • Auto-Fallback to Drive Web Player)"
                isOk && isGoogleDrive ->
                    "Google Drive Direct Stream Ready (HTTP $code)"
                isOk && isHtmlResponse -> "Web Embed Ready (HTTP $code)"
                isOk -> "${resolved.badgeLabel} Ready (HTTP $code)"
                isCloudflareProtectedEmbed -> "Web Embed Page (Plays inside WebView • HTTP $code)"
                code == 403 && isGoogleDrive -> "Google Drive Private or Rate-Limited (Set 'Anyone with the link' • HTTP 403)"
                code == 403 && startWithRangeGet -> "Signed CDN Expired or Forbidden (HTTP 403)"
                else -> "Unreachable (HTTP $code)"
            }

            StreamValidationResult(
                isReachable = isOk || isCloudflareProtectedEmbed,
                statusCode = code,
                contentType = contentType,
                message = statusMessage
            )
        } catch (err: Exception) {
            StreamValidationResult(
                isReachable = false,
                statusCode = 0,
                contentType = "",
                message = "Error: ${err.message?.take(48) ?: "Connection failed"}"
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchTmdbJson(urlWithoutKey: String, apiKey: String): JSONObject? {
        val isBearerToken = apiKey.startsWith("eyJ") || apiKey.length > 50
        val finalUrl = if (isBearerToken) {
            urlWithoutKey
        } else {
            val sep = if (urlWithoutKey.contains("?")) "&" else "?"
            "$urlWithoutKey${sep}api_key=${encode(apiKey)}"
        }
        return fetchJson(
            urlString = finalUrl,
            bearerToken = if (isBearerToken) apiKey else null
        )
    }

    private fun fetchJson(urlString: String, bearerToken: String? = null): JSONObject? {
        val text = fetchText(urlString, bearerToken = bearerToken, accept = "application/json")
            ?: return null
        return try {
            JSONObject(text)
        } catch (err: Exception) {
            Log.w(TAG, "JSON parse error: ${err.message}")
            null
        }
    }

    private fun fetchText(
        urlString: String,
        bearerToken: String? = null,
        accept: String = "*/*"
    ): String? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 9_000
                readTimeout = 9_000
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android 14; Mobile) SanFlix-Pro/1.0")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
            }
            if (connection.responseCode in 200..299) {
                BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
            } else {
                Log.w(TAG, "HTTP ${connection.responseCode} for $urlString")
                null
            }
        } catch (err: Exception) {
            Log.w(TAG, "Network error for $urlString: ${err.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun extractMetaContent(html: String, propertyName: String): String? {
        val p1 = Regex(
            """<meta[^>]*property=["']$propertyName["'][^>]*content=["']([^"']*)["']""",
            RegexOption.IGNORE_CASE
        )
        val p2 = Regex(
            """<meta[^>]*content=["']([^"']*)["'][^>]*property=["']$propertyName["']""",
            RegexOption.IGNORE_CASE
        )
        val raw = p1.find(html)?.groupValues?.get(1) ?: p2.find(html)?.groupValues?.get(1)
        return raw?.let { decodeHtmlEntities(it) }
    }

    private fun stripHtml(raw: String): String =
        decodeHtmlEntities(raw.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim())

    private fun decodeHtmlEntities(text: String): String =
        text.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
