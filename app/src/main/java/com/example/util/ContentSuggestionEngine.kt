package com.example.util

import com.example.data.model.CatalogTitle
import com.example.data.model.MyListEntry
import com.example.data.model.WatchHistoryEntry

data class SearchSuggestionBundle(
    val keywordSuggestions: List<String> = emptyList(),
    val directMatches: List<CatalogTitle> = emptyList(),
    val similarSuggestions: List<CatalogTitle> = emptyList(),
    val personalQuickPicks: List<CatalogTitle> = emptyList()
)

data class PersonalizedFeedResult(
    val titles: List<CatalogTitle> = emptyList(),
    val reasonLabel: String? = null
)

object ContentSuggestionEngine {

    private data class TasteProfile(
        val watchedIds: Set<String>,
        val savedIds: Set<String>,
        val genreWeights: Map<String, Double>,
        val languageWeights: Map<String, Double>,
        val castWeights: Map<String, Double>,
        val networkWeights: Map<String, Double>,
        val searchTokens: List<String>,
        val latestWatchedTitle: String?,
        val latestSearchQuery: String?
    ) {
        val hasPersonalSignals: Boolean
            get() = watchedIds.isNotEmpty() ||
                savedIds.isNotEmpty() ||
                genreWeights.isNotEmpty() ||
                languageWeights.isNotEmpty() ||
                searchTokens.isNotEmpty()
    }

    private fun buildTasteProfile(
        allTitles: List<CatalogTitle>,
        watchHistory: List<WatchHistoryEntry>,
        myList: List<MyListEntry>,
        recentSearches: List<String>,
        recentInterestTags: List<String>
    ): TasteProfile {
        val byId = allTitles.associateBy { it.id }
        val watchedIds = LinkedHashSet<String>()
        val savedIds = LinkedHashSet<String>()
        val genreWeights = LinkedHashMap<String, Double>()
        val languageWeights = LinkedHashMap<String, Double>()
        val castWeights = LinkedHashMap<String, Double>()
        val networkWeights = LinkedHashMap<String, Double>()

        fun addWeight(map: MutableMap<String, Double>, rawKey: String, weight: Double) {
            val key = rawKey.trim().lowercase()
            if (key.isNotBlank()) {
                map[key] = (map[key] ?: 0.0) + weight
            }
        }

        var latestWatchedTitle: String? = null
        watchHistory.forEachIndexed { idx, entry ->
            val id = entry.titleId.ifBlank { entry.id }
            if (id.isNotBlank()) watchedIds.add(id)
            if (idx == 0 && entry.title.isNotBlank()) {
                latestWatchedTitle = entry.title
            }
            val recencyFactor = (1.0 - (idx * 0.08)).coerceAtLeast(0.4)
            val matched = byId[id]
            if (matched != null) {
                matched.genres.forEach { g -> addWeight(genreWeights, g, 3.2 * recencyFactor) }
                addWeight(languageWeights, matched.language, 2.5 * recencyFactor)
                matched.castNames.forEach { c -> addWeight(castWeights, c, 2.6 * recencyFactor) }
                addWeight(networkWeights, matched.network, 1.4 * recencyFactor)
            }
        }

        myList.forEachIndexed { idx, entry ->
            val id = entry.titleId.ifBlank { entry.id }
            if (id.isNotBlank()) savedIds.add(id)
            val matched = byId[id]
            if (matched != null) {
                matched.genres.forEach { g -> addWeight(genreWeights, g, 2.2) }
                addWeight(languageWeights, matched.language, 1.8)
                matched.castNames.forEach { c -> addWeight(castWeights, c, 1.8) }
                addWeight(networkWeights, matched.network, 1.0)
            } else if (entry.language.isNotBlank()) {
                addWeight(languageWeights, entry.language, 1.2)
            }
            if (idx == 0 && latestWatchedTitle == null && entry.title.isNotBlank()) {
                latestWatchedTitle = entry.title
            }
        }

        recentInterestTags.forEachIndexed { idx, tag ->
            val boost = (1.4 - idx * 0.05).coerceAtLeast(0.5)
            addWeight(genreWeights, tag, boost)
            addWeight(languageWeights, tag, boost * 0.75)
        }

        val cleanSearches = recentSearches.map { it.trim() }.filter { it.isNotBlank() }
        val searchTokens = cleanSearches
            .flatMap { q ->
                val full = q.lowercase()
                val parts = full.split(Regex("\\s+")).filter { it.length >= 2 }
                (listOf(full) + parts).distinct()
            }
            .distinct()

        cleanSearches.forEachIndexed { idx, query ->
            val qFactor = (1.0 - idx * 0.1).coerceAtLeast(0.4)
            val qLower = query.lowercase()
            for (title in allTitles) {
                val titleMatched = title.title.contains(qLower, ignoreCase = true) ||
                    title.genres.any { it.equals(qLower, ignoreCase = true) } ||
                    title.language.equals(qLower, ignoreCase = true) ||
                    title.castNames.any { it.contains(qLower, ignoreCase = true) }
                if (titleMatched) {
                    title.genres.forEach { g -> addWeight(genreWeights, g, 2.0 * qFactor) }
                    addWeight(languageWeights, title.language, 1.6 * qFactor)
                    title.castNames.forEach { c -> addWeight(castWeights, c, 1.5 * qFactor) }
                }
            }
        }

        return TasteProfile(
            watchedIds = watchedIds,
            savedIds = savedIds,
            genreWeights = genreWeights,
            languageWeights = languageWeights,
            castWeights = castWeights,
            networkWeights = networkWeights,
            searchTokens = searchTokens,
            latestWatchedTitle = latestWatchedTitle,
            latestSearchQuery = cleanSearches.firstOrNull()
        )
    }

    private fun scoreCandidate(title: CatalogTitle, profile: TasteProfile): Double {
        var score = 0.0
        title.genres.forEach { g ->
            score += profile.genreWeights[g.lowercase()] ?: 0.0
        }
        score += profile.languageWeights[title.language.lowercase()] ?: 0.0
        title.castNames.forEach { c ->
            score += profile.castWeights[c.lowercase()] ?: 0.0
        }
        score += profile.networkWeights[title.network.lowercase()] ?: 0.0

        for (token in profile.searchTokens) {
            if (title.title.contains(token, ignoreCase = true)) score += 3.5
            if (title.genres.any { it.contains(token, ignoreCase = true) }) score += 2.2
            if (title.language.contains(token, ignoreCase = true)) score += 1.8
            if (title.castNames.any { it.contains(token, ignoreCase = true) }) score += 2.4
            if (title.synopsis.contains(token, ignoreCase = true)) score += 0.8
        }

        // Prefer unwatched titles for discovery while still keeping strong quality
        if (title.id !in profile.watchedIds) {
            score += 1.2
        } else {
            score -= 1.0
        }
        score += (title.rating.coerceIn(0.0, 10.0) * 0.15)
        return score
    }

    fun buildPersonalizedRecommendations(
        allTitles: List<CatalogTitle>,
        watchHistory: List<WatchHistoryEntry>,
        myList: List<MyListEntry>,
        recentSearches: List<String>,
        recentInterestTags: List<String>,
        limit: Int = 15
    ): PersonalizedFeedResult {
        if (allTitles.isEmpty()) return PersonalizedFeedResult()

        val profile = buildTasteProfile(
            allTitles = allTitles,
            watchHistory = watchHistory,
            myList = myList,
            recentSearches = recentSearches,
            recentInterestTags = recentInterestTags
        )

        if (!profile.hasPersonalSignals) {
            val fallback = allTitles
                .sortedByDescending { it.rating }
                .take(limit)
            return PersonalizedFeedResult(
                titles = fallback,
                reasonLabel = null
            )
        }

        val ranked = allTitles
            .map { it to scoreCandidate(it, profile) }
            .sortedWith(
                compareByDescending<Pair<CatalogTitle, Double>> { it.second }
                    .thenByDescending { it.first.rating }
            )
            .map { it.first }
            .distinctBy { it.id }
            .take(limit)

        val reason = when {
            profile.latestWatchedTitle != null && profile.latestSearchQuery != null ->
                "Based on \"${profile.latestWatchedTitle}\" & \"${profile.latestSearchQuery}\""
            profile.latestWatchedTitle != null ->
                "Because you watched ${profile.latestWatchedTitle}"
            profile.latestSearchQuery != null ->
                "Inspired by your search \"${profile.latestSearchQuery}\""
            else ->
                "Tailored to your taste"
        }

        return PersonalizedFeedResult(
            titles = ranked,
            reasonLabel = reason
        )
    }

    fun buildSearchSuggestions(
        query: String,
        allTitles: List<CatalogTitle>,
        recentSearches: List<String>,
        watchHistory: List<WatchHistoryEntry>,
        myList: List<MyListEntry>,
        recentInterestTags: List<String> = emptyList()
    ): SearchSuggestionBundle {
        if (allTitles.isEmpty()) {
            return SearchSuggestionBundle(
                keywordSuggestions = recentSearches.take(6)
            )
        }

        val trimmed = query.trim()
        val profile = buildTasteProfile(
            allTitles = allTitles,
            watchHistory = watchHistory,
            myList = myList,
            recentSearches = recentSearches,
            recentInterestTags = recentInterestTags
        )

        if (trimmed.isBlank()) {
            // Suggest top genres, languages, and cast keywords matching what they watch & search
            val keywordPool = LinkedHashSet<String>()
            profile.genreWeights.entries
                .sortedByDescending { it.value }
                .take(3)
                .forEach { (key, _) ->
                    val pretty = allTitles.flatMap { it.genres }
                        .firstOrNull { it.equals(key, ignoreCase = true) }
                        ?: key.replaceFirstChar { it.uppercase() }
                    keywordPool.add(pretty)
                }
            profile.languageWeights.entries
                .sortedByDescending { it.value }
                .take(2)
                .forEach { (key, _) ->
                    val pretty = allTitles.map { it.language }
                        .firstOrNull { it.equals(key, ignoreCase = true) }
                        ?: key.replaceFirstChar { it.uppercase() }
                    keywordPool.add(pretty)
                }
            allTitles.flatMap { it.genres }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .forEach { if (keywordPool.size < 8) keywordPool.add(it.key) }

            val quickPicks = buildPersonalizedRecommendations(
                allTitles = allTitles,
                watchHistory = watchHistory,
                myList = myList,
                recentSearches = recentSearches,
                recentInterestTags = recentInterestTags,
                limit = 10
            ).titles

            return SearchSuggestionBundle(
                keywordSuggestions = keywordPool.take(8),
                directMatches = emptyList(),
                similarSuggestions = emptyList(),
                personalQuickPicks = quickPicks
            )
        }

        val qLower = trimmed.lowercase()

        // 1. Live auto-complete keyword chips (titles, genres, languages, cast, networks)
        val chipPool = LinkedHashSet<String>()
        allTitles.forEach { item ->
            if (item.title.contains(qLower, ignoreCase = true)) {
                chipPool.add(item.title)
            }
            item.genres.forEach { g ->
                if (g.contains(qLower, ignoreCase = true)) chipPool.add(g)
            }
            if (item.language.contains(qLower, ignoreCase = true)) {
                chipPool.add(item.language)
            }
            item.castNames.forEach { cast ->
                if (cast.contains(qLower, ignoreCase = true)) chipPool.add(cast)
            }
            if (item.network.contains(qLower, ignoreCase = true)) {
                chipPool.add(item.network)
            }
        }

        // 2. Direct matches ranked by prefix > title contains > metadata match + taste boost
        val directMatches = allTitles
            .mapNotNull { item ->
                var matchScore = 0.0
                if (item.title.startsWith(qLower, ignoreCase = true)) matchScore += 20.0
                else if (item.title.contains(qLower, ignoreCase = true)) matchScore += 12.0

                if (item.genres.any { it.equals(qLower, ignoreCase = true) }) matchScore += 10.0
                else if (item.genres.any { it.contains(qLower, ignoreCase = true) }) matchScore += 6.0

                if (item.language.equals(qLower, ignoreCase = true)) matchScore += 9.0
                else if (item.language.contains(qLower, ignoreCase = true)) matchScore += 5.0

                if (item.castNames.any { it.contains(qLower, ignoreCase = true) }) matchScore += 8.0
                if (item.network.contains(qLower, ignoreCase = true)) matchScore += 5.0
                if (item.synopsis.contains(qLower, ignoreCase = true)) matchScore += 2.0

                if (matchScore <= 0.0) null
                else item to (matchScore + scoreCandidate(item, profile) * 0.25)
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { it.id }

        // 3. Similar suggestions derived from the genres/language/cast of the direct matches + user taste
        val directIds = directMatches.map { it.id }.toSet()
        val seedGenres = directMatches.flatMap { it.genres }.map { it.lowercase() }.toSet()
        val seedLanguages = directMatches.map { it.language.lowercase() }.toSet()
        val seedCast = directMatches.flatMap { it.castNames }.map { it.lowercase() }.toSet()

        val similar = allTitles
            .filter { it.id !in directIds }
            .mapNotNull { candidate ->
                var simScore = 0.0
                simScore += candidate.genres.count { it.lowercase() in seedGenres } * 3.5
                if (candidate.language.lowercase() in seedLanguages) simScore += 2.5
                simScore += candidate.castNames.count { it.lowercase() in seedCast } * 3.0
                simScore += scoreCandidate(candidate, profile) * 0.4
                if (simScore <= 0.5 && directMatches.isNotEmpty()) null
                else candidate to simScore
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(10)

        return SearchSuggestionBundle(
            keywordSuggestions = chipPool.take(8),
            directMatches = directMatches,
            similarSuggestions = similar,
            personalQuickPicks = emptyList()
        )
    }

    fun buildRelatedTitles(
        target: CatalogTitle,
        allTitles: List<CatalogTitle>,
        watchHistory: List<WatchHistoryEntry> = emptyList(),
        recentSearches: List<String> = emptyList(),
        limit: Int = 12
    ): List<CatalogTitle> {
        val profile = buildTasteProfile(
            allTitles = allTitles,
            watchHistory = watchHistory,
            myList = emptyList(),
            recentSearches = recentSearches,
            recentInterestTags = emptyList()
        )
        val targetGenres = target.genres.map { it.lowercase() }.toSet()
        val targetCast = target.castNames.map { it.lowercase() }.toSet()

        return allTitles
            .filter { it.id != target.id }
            .map { candidate ->
                var score = 0.0
                score += candidate.genres.count { it.lowercase() in targetGenres } * 4.0
                if (candidate.language.equals(target.language, ignoreCase = true)) score += 3.0
                score += candidate.castNames.count { it.lowercase() in targetCast } * 3.5
                if (candidate.network.equals(target.network, ignoreCase = true)) score += 1.5
                if (candidate.series == target.series) score += 1.0
                score += scoreCandidate(candidate, profile) * 0.25
                candidate to score
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(limit)
    }
}
