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
        NetworkBrand("net_netflix", "Netflix", "Global Originals", "#E50914"),
        NetworkBrand("net_prime", "Prime Video", "Blockbuster Hits", "#00A8E1"),
        NetworkBrand("net_disney", "Disney+", "Family & Fantasy", "#1E66F5"),
        NetworkBrand("net_sonyliv", "SonyLIV", "Cricket & Drama", "#F59E0B"),
        NetworkBrand("net_zee5", "ZEE5", "Regional Cinema", "#A855F7"),
        NetworkBrand("net_sanflix", "SanFlix Originals", "4K HDR Exclusives", "#10B981")
    )
}
