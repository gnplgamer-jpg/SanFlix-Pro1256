package com.example.data.model

/**
 * Pure UI filter taxonomy (languages, genres, and platform tags).
 * Contains ZERO sample movies, ZERO fake shows, and ZERO placeholder channels.
 * All streaming content is loaded 100% dynamically from Firebase Firestore.
 */
object CatalogTaxonomy {

    val filterChips: List<String> = listOf(
        "All Languages",
        "Hindi",
        "English",
        "Bhojpuri",
        "South Dubbed",
        "Action",
        "Comedy",
        "Romance",
        "Horror",
        "Crime"
    )

    val networks: List<NetworkBrand> = listOf(
        NetworkBrand("net_1", "Netflix", "Global", "#E50914", slug = "netflix", tmdbProviderId = 8, priority = 1),
        NetworkBrand("net_2", "Prime Video", "Global", "#00A8E1", slug = "prime-video", tmdbProviderId = 119, priority = 2),
        NetworkBrand("net_3", "JioHotstar", "South Asia", "#0F52BA", slug = "jiohotstar", tmdbProviderId = 122, priority = 3),
        NetworkBrand("net_4", "SonyLIV", "South Asia", "#F59E0B", slug = "sonyliv", tmdbProviderId = 237, priority = 4),
        NetworkBrand("net_5", "ZEE5", "South Asia", "#7C3AED", slug = "zee5", tmdbProviderId = 232, priority = 5),
        NetworkBrand("net_6", "Disney+", "Global", "#1E66F5", slug = "disney-plus", tmdbProviderId = 337, priority = 6),
        NetworkBrand("net_7", "Max (HBO)", "Global", "#002BE7", slug = "max", tmdbProviderId = 1899, priority = 7),
        NetworkBrand("net_8", "MX Player", "South Asia", "#2563EB", slug = "mx-player", tmdbProviderId = 515, priority = 8),
        NetworkBrand("net_9", "Apple TV+", "Global", "#71717A", slug = "apple-tv-plus", tmdbProviderId = 350, priority = 9),
        NetworkBrand("net_10", "Crunchyroll", "Anime", "#F97316", slug = "crunchyroll", tmdbProviderId = 283, priority = 10),
        NetworkBrand("net_11", "YouTube", "Regional & Free", "#FF0000", slug = "youtube", tmdbProviderId = 192, priority = 11),
        NetworkBrand("net_12", "ULLU", "Indian Web Series", "#DB2777", slug = "ullu", tmdbProviderId = null, priority = 12)
    )
}
