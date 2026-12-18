package com.example.data.firebase

import com.example.data.model.ActressProfile
import com.example.data.model.AdminAdsConfig
import com.example.data.model.AdminContentPackage
import com.example.data.model.AdminNotificationItem
import com.example.data.model.AppUpdateConfig
import com.example.data.model.BrokenLinkReport
import com.example.data.model.CatalogTitle
import com.example.data.model.EpisodeItem
import com.example.data.model.LiveChannel
import com.example.data.model.MyListEntry
import com.example.data.model.NetworkBrand
import com.example.data.model.SupportConfig
import com.example.data.model.UserProfile
import com.example.data.model.WatchHistoryEntry
import com.example.data.model.isExpired
import com.example.data.model.isManualNotification
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class SanFlixRepository(
    private val db: FirebaseFirestore?,
    val initError: String? = null
) {

    val isConfigured: Boolean
        get() = db != null

    companion object {
        private val ALLOWED_THEMES = setOf("CRIMSON_BLACK", "MIDNIGHT_CYAN", "OBSIDIAN_GOLD")
    }

    private suspend inline fun <T> runFirestoreCatching(
        operation: OperationType,
        path: String,
        crossinline block: suspend (FirebaseFirestore) -> T
    ): Result<T> {
        val firestore = db ?: return Result.failure(
            IllegalStateException(
                initError ?: "Firebase is not configured in this APK build (google-services.json missing)."
            )
        )
        return try {
            Result.success(block(firestore))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            handleFirestoreError(e, operation, path)
            Result.failure(e)
        }
    }

    fun observeAdminAdsConfig(): Flow<AdminAdsConfig> = callbackFlow {
        val firestore = db
        if (firestore == null) {
            trySend(AdminAdsConfig())
            close()
            return@callbackFlow
        }
        val path = "admin_config/ads"
        val registration = firestore.collection("admin_config")
            .document("ads")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.GET, path))
                    return@addSnapshotListener
                }
                val data = snapshot?.data
                val config = if (data == null) {
                    AdminAdsConfig()
                } else {
                    AdminAdsConfig(
                        unityGameId = (data["unity_game_id"] as? String
                            ?: data["unityGameId"] as? String).orEmpty(),
                        rewardedPlacementId = (data["rewarded_placement_id"] as? String
                            ?: data["rewarded_id"] as? String
                            ?: data["rewardedPlacementId"] as? String).orEmpty(),
                        interstitialPlacementId = (data["interstitial_placement_id"] as? String
                            ?: data["interstitial_id"] as? String
                            ?: data["interstitialPlacementId"] as? String).orEmpty(),
                        enableRealAds = (data["enable_real_ads"] as? Boolean)
                            ?: (data["enableRealAds"] as? Boolean)
                            ?: false,
                        updatedAt = snapshot.getTimestamp(
                            "updatedAt",
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    )
                }
                trySend(config)
            }
        awaitClose { registration.remove() }
    }

    fun observeSupportConfig(): Flow<SupportConfig> = callbackFlow {
        val firestore = db
        if (firestore == null) {
            trySend(SupportConfig())
            close()
            return@callbackFlow
        }
        val path = "admin_config/support"
        val registration = firestore.collection("admin_config")
            .document("support")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.GET, path))
                    return@addSnapshotListener
                }
                val data = snapshot?.data
                if (data == null) {
                    trySend(SupportConfig())
                    return@addSnapshotListener
                }
                val tiktokUrl = (data["tiktok_url"] as? String
                    ?: data["tiktokUrl"] as? String)
                    .orEmpty()
                    .trim()
                    .takeIf { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
                    ?: SupportConfig.DEFAULT_TIKTOK_URL
                val tiktokHandle = (data["tiktok_handle"] as? String
                    ?: data["tiktokHandle"] as? String)
                    .orEmpty()
                    .trim()
                    .ifBlank { SupportConfig.DEFAULT_TIKTOK_HANDLE }
                val message = (data["support_message"] as? String
                    ?: data["supportMessage"] as? String)
                    .orEmpty()
                    .trim()
                    .ifBlank { SupportConfig.DEFAULT_SUPPORT_MESSAGE }
                val updatedAt = snapshot.getTimestamp(
                    "updatedAt",
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                trySend(
                    SupportConfig(
                        tiktokUrl = tiktokUrl,
                        tiktokHandle = tiktokHandle,
                        supportMessage = message,
                        updatedAt = updatedAt
                    )
                )
            }
        awaitClose { registration.remove() }
    }

    fun observePopularNetworks(): Flow<List<NetworkBrand>?> = callbackFlow {
        val firestore = db
        if (firestore == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val path = "admin_config/popular_networks"
        val registration = firestore.collection("admin_config")
            .document("popular_networks")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.GET, path))
                    return@addSnapshotListener
                }
                val data = snapshot?.data
                val rawList = data?.get("channels") as? List<*>
                if (rawList == null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                val parsed = rawList.mapIndexedNotNull { idx, entry ->
                    val map = entry as? Map<*, *> ?: return@mapIndexedNotNull null
                    val name = (map["name"] as? String).orEmpty().trim()
                    if (name.isBlank()) return@mapIndexedNotNull null
                    val id = (map["id"] as? String)?.trim()?.ifBlank { "net_${idx + 1}" }
                        ?: "net_${idx + 1}"
                    val slug = (map["slug"] as? String)?.trim()?.ifBlank {
                        name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                    } ?: name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                    val tagline = (map["category"] as? String
                        ?: map["tagline"] as? String).orEmpty().trim().ifBlank { "Global" }
                    val accentHex = (map["accentHex"] as? String
                        ?: map["accent_hex"] as? String).orEmpty().trim().ifBlank { "#E50914" }
                    val logoUrl = (map["logoUrl"] as? String
                        ?: map["logo_url"] as? String
                        ?: map["icon_url"] as? String).orEmpty().trim()
                    val tmdbProviderId = (map["tmdbProviderId"] as? Number
                        ?: map["tmdb_provider_id"] as? Number)?.toInt()
                    val priority = (map["priority"] as? Number)?.toInt() ?: (idx + 1)
                    NetworkBrand(
                        id = id,
                        name = name,
                        tagline = tagline,
                        accentHex = accentHex,
                        slug = slug,
                        tmdbProviderId = tmdbProviderId,
                        priority = priority,
                        logoUrl = logoUrl
                    )
                }.sortedBy { if (it.priority > 0) it.priority else Int.MAX_VALUE }
                trySend(parsed)
            }
        awaitClose { registration.remove() }
    }

    fun observeAppUpdateConfig(): Flow<AppUpdateConfig?> = callbackFlow {
        val firestore = db
        if (firestore == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val path = "admin_config/app_update"
        val registration = firestore.collection("admin_config")
            .document("app_update")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.GET, path))
                    return@addSnapshotListener
                }
                val data = snapshot?.data
                if (data == null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                val latestVersion = (data["latest_version"] as? String
                    ?: data["latestVersion"] as? String).orEmpty().trim()
                val versionCode = (data["version_code"] as? Number
                    ?: data["versionCode"] as? Number)?.toInt() ?: 0
                val notesRaw = data["release_notes"] ?: data["releaseNotes"]
                val releaseNotes = when (notesRaw) {
                    is List<*> -> notesRaw.mapNotNull { it?.toString()?.trim() }.filter { it.isNotEmpty() }
                    is String -> notesRaw.lines().map { it.trim().removePrefix("•").trim() }.filter { it.isNotEmpty() }
                    else -> emptyList()
                }
                val downloadUrl = (data["download_url"] as? String
                    ?: data["downloadUrl"] as? String
                    ?: data["apk_url"] as? String).orEmpty().trim()
                val inviteLink = (data["invite_link"] as? String
                    ?: data["inviteLink"] as? String).orEmpty().trim()
                val sizeLabel = (data["size_label"] as? String
                    ?: data["sizeLabel"] as? String).orEmpty().trim()
                val mandatory = (data["mandatory"] as? Boolean) ?: false
                val updatedAt = snapshot.getTimestamp(
                    "updatedAt",
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: snapshot.getTimestamp(
                    "updated_at",
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )

                trySend(
                    AppUpdateConfig(
                        latestVersion = latestVersion,
                        versionCode = versionCode,
                        releaseNotes = releaseNotes,
                        downloadUrl = downloadUrl,
                        inviteLink = inviteLink,
                        sizeLabel = sizeLabel,
                        mandatory = mandatory,
                        updatedAt = updatedAt
                    )
                )
            }
        awaitClose { registration.remove() }
    }

    fun observeMovies(): Flow<List<CatalogTitle>> = observeTitleCollection(
        collectionName = "movies",
        defaultIsSeries = false
    )

    fun observeWebSeries(): Flow<List<CatalogTitle>> = observeTitleCollection(
        collectionName = "web_series",
        defaultIsSeries = true
    )

    private fun observeTitleCollection(
        collectionName: String,
        defaultIsSeries: Boolean
    ): Flow<List<CatalogTitle>> = callbackFlow {
        val firestore = db
        if (firestore == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = firestore.collection(collectionName)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.LIST, collectionName))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    parseCatalogTitle(doc, defaultIsSeries, collectionName)
                }.orEmpty().filter { it.published }
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    fun observeLiveTv(): Flow<List<LiveChannel>> = callbackFlow {
        val firestore = db
        if (firestore == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "live_tv"
        val registration = firestore.collection(path)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.LIST, path))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    parseLiveChannel(doc)
                }.orEmpty().filter { it.published }
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    fun observeActresses(): Flow<List<ActressProfile>> = callbackFlow {
        val firestore = db
        if (firestore == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "actresses"
        val registration = firestore.collection(path)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.LIST, path))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    parseActress(doc)
                }.orEmpty().filter { it.published }
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    fun observeNotifications(): Flow<List<AdminNotificationItem>> = callbackFlow {
        val firestore = db
        if (firestore == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "notifications"
        val registration = firestore.collection(path)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.LIST, path))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    parseNotification(doc)
                }.orEmpty().sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    fun observeBrokenLinkReports(): Flow<List<BrokenLinkReport>> = callbackFlow {
        val firestore = db
        if (firestore == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "reports"
        val registration = firestore.collection(path)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.LIST, path))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val contentTitle = (data["contentTitle"] as? String).orEmpty().trim()
                    if (contentTitle.isBlank()) return@mapNotNull null
                    BrokenLinkReport(
                        id = doc.id,
                        contentId = (data["contentId"] as? String).orEmpty(),
                        collection = (data["collection"] as? String).orEmpty().ifBlank { "movies" },
                        contentTitle = contentTitle,
                        failedUrl = (data["failedUrl"] as? String).orEmpty(),
                        description = (data["description"] as? String).orEmpty(),
                        resolved = (data["resolved"] as? Boolean) ?: false,
                        updatedUrl = (data["updatedUrl"] as? String).orEmpty(),
                        createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    )
                }.orEmpty().sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    fun observeRegisteredUsers(): Flow<List<UserProfile>> = callbackFlow {
        val firestore = db
        if (firestore == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "users"
        val registration = firestore.collection(path)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.LIST, path))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty().sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = callbackFlow {
        val firestore = db
        if (firestore == null || userId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val path = "users/$userId"
        val registration = firestore.collection("users")
            .document(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.GET, path))
                    return@addSnapshotListener
                }
                val profile = snapshot?.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                trySend(profile)
            }
        awaitClose { registration.remove() }
    }

    suspend fun fetchUserProfile(userId: String): UserProfile? {
        val firestore = db
        if (firestore == null || userId.isBlank()) return null
        return runCatching {
            firestore.collection("users")
                .document(userId)
                .get()
                .await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()
    }

    suspend fun updateUserAdminControls(
        userId: String,
        displayName: String,
        blocked: Boolean,
        dataSaverEnabled: Boolean
    ): Result<Unit> = runFirestoreCatching(OperationType.UPDATE, "users/$userId") { firestore ->
        require(userId.isNotBlank()) { "User ID is required" }
        val payload = mapOf(
            "displayName" to displayName.trim().ifBlank { "SanFlix Viewer" }.take(100),
            "blocked" to blocked,
            "dataSaverEnabled" to dataSaverEnabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        firestore.collection("users")
            .document(userId.trim())
            .set(payload, SetOptions.merge())
            .await()
    }

    suspend fun submitBrokenLinkReport(
        contentId: String,
        collection: String,
        contentTitle: String,
        failedUrl: String,
        description: String
    ): Result<String> = runFirestoreCatching(OperationType.CREATE, "reports") { firestore ->
        val docRef = firestore.collection("reports").document()
        val safeTitle = contentTitle.trim().ifBlank { "Untitled Content" }.take(200)
        val payload = mapOf(
            "contentId" to contentId.trim().take(120),
            "collection" to collection.trim().ifBlank { "movies" }.take(30),
            "contentTitle" to safeTitle,
            "failedUrl" to failedUrl.trim().take(1000),
            "description" to description.trim().take(600),
            "resolved" to false,
            "updatedUrl" to "",
            "createdAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        docRef.id
    }

    suspend fun resolveBrokenLinkReport(
        reportId: String,
        collection: String,
        contentId: String,
        newStreamUrl: String
    ): Result<Unit> = runFirestoreCatching(OperationType.UPDATE, "reports/$reportId") { firestore ->
        val cleanUrl = newStreamUrl.trim()
        if (cleanUrl.isNotBlank() && contentId.isNotBlank() && !contentId.startsWith("tmdb_")) {
            val targetCollection = when (collection.lowercase()) {
                "web_series" -> "web_series"
                "live_tv" -> "live_tv"
                else -> "movies"
            }
            firestore.collection(targetCollection)
                .document(contentId)
                .set(
                    mapOf(
                        "streamUrl" to cleanUrl,
                        "stream_url" to cleanUrl
                    ),
                    SetOptions.merge()
                )
                .await()
        }
        firestore.collection("reports")
            .document(reportId)
            .set(
                mapOf(
                    "resolved" to true,
                    "updatedUrl" to cleanUrl,
                    "resolvedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            .await()
    }

    suspend fun deleteBrokenLinkReport(reportId: String): Result<Unit> =
        runFirestoreCatching(OperationType.DELETE, "reports/$reportId") { firestore ->
            require(reportId.isNotBlank()) { "Report ID is required" }
            firestore.collection("reports")
                .document(reportId.trim())
                .delete()
                .await()
        }

    fun observeMyList(userId: String): Flow<List<MyListEntry>> = callbackFlow {
        val firestore = db
        if (firestore == null || userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "users/$userId/my_list"
        val registration = firestore.collection("users")
            .document(userId)
            .collection("my_list")
            .orderBy("addedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.LIST, path))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        MyListEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty()
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    fun observeWatchHistory(userId: String): Flow<List<WatchHistoryEntry>> = callbackFlow {
        val firestore = db
        if (firestore == null || userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "users/$userId/watch_history"
        val registration = firestore.collection("users")
            .document(userId)
            .collection("watch_history")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.LIST, path))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        WatchHistoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty()
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    suspend fun upsertUserProfile(
        userId: String,
        displayName: String,
        email: String,
        selectedTheme: String,
        dataSaverEnabled: Boolean
    ): Result<Unit> = runFirestoreCatching(OperationType.WRITE, "users/$userId") { firestore ->
        require(userId.isNotBlank()) { "User ID is required" }
        val safeTheme = if (selectedTheme in ALLOWED_THEMES) selectedTheme else "CRIMSON_BLACK"
        val payload = mapOf(
            "displayName" to displayName.trim().take(100),
            "email" to email.trim().take(120),
            "selectedTheme" to safeTheme,
            "dataSaverEnabled" to dataSaverEnabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        firestore.collection("users")
            .document(userId)
            .set(payload, SetOptions.merge())
            .await()
    }

    suspend fun addToMyList(userId: String, title: CatalogTitle): Result<Unit> =
        runFirestoreCatching(OperationType.WRITE, "users/$userId/my_list/${title.id}") { firestore ->
            val safeTitleId = title.id.trim().take(120)
            val safeTitle = title.title.trim().take(160)
            require(userId.isNotBlank() && safeTitleId.isNotBlank() && safeTitle.isNotBlank()) {
                "Invalid My List item"
            }
            val payload = mapOf(
                "titleId" to safeTitleId,
                "title" to safeTitle,
                "language" to title.language.trim().take(40),
                "qualityBadge" to title.qualityBadge.trim().take(32),
                "posterDrawableKey" to title.posterDrawableKey.trim().take(80),
                "posterUrl" to title.posterUrl.trim().take(1000),
                "addedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection("users")
                .document(userId)
                .collection("my_list")
                .document(safeTitleId)
                .set(payload, SetOptions.merge())
                .await()
        }

    suspend fun removeFromMyList(userId: String, titleId: String): Result<Unit> =
        runFirestoreCatching(OperationType.DELETE, "users/$userId/my_list/$titleId") { firestore ->
            require(userId.isNotBlank() && titleId.isNotBlank()) { "Invalid My List document path" }
            firestore.collection("users")
                .document(userId)
                .collection("my_list")
                .document(titleId.trim())
                .delete()
                .await()
        }

    suspend fun saveWatchProgress(
        userId: String,
        titleId: String,
        title: String,
        episodeLabel: String,
        positionMs: Long,
        durationMs: Long,
        posterDrawableKey: String,
        posterUrl: String
    ): Result<Unit> = runFirestoreCatching(OperationType.WRITE, "users/$userId/watch_history/$titleId") { firestore ->
        val safeTitleId = titleId.trim().take(120)
        val safeTitle = title.trim().ifBlank { "Untitled" }.take(160)
        require(userId.isNotBlank() && safeTitleId.isNotBlank()) { "Invalid watch history key" }
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(0L)
        val fraction = if (safeDur > 0L) {
            (safePos.toDouble() / safeDur.toDouble()).coerceIn(0.0, 1.0)
        } else 0.0
        val payload = mapOf(
            "titleId" to safeTitleId,
            "title" to safeTitle,
            "episodeLabel" to episodeLabel.trim().take(120),
            "positionMs" to safePos,
            "durationMs" to safeDur,
            "progressFraction" to fraction,
            "posterDrawableKey" to posterDrawableKey.trim().take(80),
            "posterUrl" to posterUrl.trim().take(1000),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        firestore.collection("users")
            .document(userId)
            .collection("watch_history")
            .document(safeTitleId)
            .set(payload, SetOptions.merge())
            .await()
    }

    // =========================================================================
    // ADMIN STUDIO FIRESTORE WRITES (Verified Admin Only via Firestore Rules)
    // =========================================================================

    suspend fun publishAdminContent(
        collection: String,
        title: String,
        quality: String,
        category: String,
        language: String,
        posterUrl: String,
        bannerUrl: String,
        streamUrl: String,
        isFeatured: Boolean,
        isLive: Boolean
    ): Result<String> = runFirestoreCatching(OperationType.CREATE, collection) { firestore ->
        val targetCollection = when (collection.lowercase()) {
            "web_series" -> "web_series"
            "live_tv" -> "live_tv"
            else -> "movies"
        }
        val docRef = firestore.collection(targetCollection).document()
        val parsedGenres = category.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val resolvedQuality = quality.trim().ifBlank { "4K HDR" }
        val resolvedLanguage = language.trim().ifBlank { "Hindi" }
        val resolvedPoster = posterUrl.trim()
        val resolvedBanner = bannerUrl.trim()

        val payload = if (targetCollection == "live_tv") {
            mapOf(
                "name" to title.trim(),
                "title" to title.trim(),
                "badgeText" to title.trim().take(6).uppercase().ifBlank { "LIVE" },
                "quality" to resolvedQuality,
                "qualityBadge" to resolvedQuality,
                "category" to category.trim().ifBlank { "Entertainment" },
                "language" to resolvedLanguage,
                "logoUrl" to resolvedPoster,
                "posterUrl" to resolvedPoster,
                "bannerUrl" to resolvedBanner,
                "streamUrl" to streamUrl.trim(),
                "isFeatured" to isFeatured,
                "is_featured" to isFeatured,
                "isLive" to true,
                "liveNow" to true,
                "published" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
        } else {
            mapOf(
                "title" to title.trim(),
                "quality" to resolvedQuality,
                "qualityBadge" to resolvedQuality,
                "category" to category.trim(),
                "genres" to parsedGenres,
                "language" to resolvedLanguage,
                "posterUrl" to resolvedPoster,
                "bannerUrl" to resolvedBanner,
                "streamUrl" to streamUrl.trim(),
                "isFeatured" to isFeatured,
                "is_featured" to isFeatured,
                "featuredHero" to isFeatured,
                "isLive" to isLive,
                "series" to (targetCollection == "web_series"),
                "published" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
        }

        docRef.set(payload).await()
        docRef.id
    }

    suspend fun publishContentPackage(pkg: AdminContentPackage): Result<String> =
        runFirestoreCatching(OperationType.WRITE, pkg.collection) { firestore ->
            val targetCollection = when (pkg.collection.lowercase()) {
                "web_series" -> "web_series"
                "live_tv" -> "live_tv"
                else -> "movies"
            }
            val docRef = if (pkg.editDocId.isNotBlank()) {
                firestore.collection(targetCollection).document(pkg.editDocId)
            } else {
                firestore.collection(targetCollection).document()
            }
            val mergedTags = buildList {
                addAll(pkg.tags)
                if (pkg.isPremium) add("Premium")
                if (pkg.matureRestricted) add("18+ Hub")
            }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val castList = pkg.castCrew.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val backupUrls = listOf(pkg.server2Url, pkg.server3Url, pkg.server4Url)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val resolvedQuality = when {
                pkg.downloadHdr.isNotBlank() || pkg.isPremium -> "4K HDR"
                pkg.download1080p.isNotBlank() -> "1080p HD"
                else -> "HD"
            }
            val serializedEpisodes = pkg.episodes.mapIndexed { idx, ep ->
                mapOf(
                    "number" to ep.number.coerceAtLeast(1),
                    "season" to ep.season.coerceAtLeast(1),
                    "title" to ep.title.ifBlank { "Episode ${ep.number.coerceAtLeast(idx + 1)}" },
                    "durationLabel" to ep.durationLabel.ifBlank { "42m" },
                    "synopsis" to ep.synopsis,
                    "streamUrl" to ep.streamUrl.trim(),
                    "backupStreamUrl" to ep.backupStreamUrl.trim(),
                    "downloadUrl" to ep.downloadUrl.trim()
                )
            }

            val firstEpisodeStream = pkg.episodes
                .firstOrNull { it.streamUrl.isNotBlank() || it.backupStreamUrl.isNotBlank() }
                ?.let { it.streamUrl.trim().ifBlank { it.backupStreamUrl.trim() } }
                .orEmpty()

            val primaryStream = pkg.server1Url.trim()
                .ifBlank { firstEpisodeStream }
                .ifBlank { pkg.downloadHdr.trim() }
                .ifBlank { pkg.download1080p.trim() }
                .ifBlank { pkg.download720p.trim() }
                .ifBlank { pkg.download480p.trim() }

            val payload: Map<String, Any> = if (targetCollection == "live_tv") {
                mapOf(
                    "name" to pkg.title.trim(),
                    "title" to pkg.title.trim(),
                    "badgeText" to pkg.title.trim().take(6).uppercase().ifBlank { "LIVE" },
                    "quality" to resolvedQuality,
                    "qualityBadge" to resolvedQuality,
                    "category" to mergedTags.firstOrNull().orEmpty().ifBlank { "Entertainment" },
                    "language" to pkg.language.trim().ifBlank { "Hindi" },
                    "currentProgram" to pkg.synopsis.trim().ifBlank { "Live Broadcast" },
                    "logoUrl" to pkg.posterUrl.trim(),
                    "posterUrl" to pkg.posterUrl.trim(),
                    "bannerUrl" to pkg.bannerUrl.trim(),
                    "streamUrl" to primaryStream,
                    "backupStreamUrls" to backupUrls,
                    "isFeatured" to pkg.isFeatured,
                    "is_featured" to pkg.isFeatured,
                    "isLive" to true,
                    "liveNow" to true,
                    "matureRestricted" to (pkg.matureRestricted || pkg.isMatureLive),
                    "published" to pkg.published,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "title" to pkg.title.trim(),
                    "tmdbId" to pkg.tmdbId.trim(),
                    "synopsis" to pkg.synopsis.trim(),
                    "castNames" to castList,
                    "rating" to pkg.rating,
                    "quality" to resolvedQuality,
                    "qualityBadge" to resolvedQuality,
                    "category" to mergedTags.joinToString(", "),
                    "genres" to mergedTags,
                    "language" to pkg.language.trim().ifBlank { "Hindi" },
                    "releaseYear" to pkg.releaseYear,
                    "seasonsCount" to pkg.seasonsCount,
                    "durationLabel" to if (targetCollection == "web_series") {
                        "${pkg.seasonsCount}S • ${maxOf(pkg.episodesCount, serializedEpisodes.size)} Eps"
                    } else "2h 15m",
                    "mediaFormat" to pkg.mediaFormat,
                    "streamType" to pkg.streamType,
                    "directStreamingMode" to pkg.directStreamingMode,
                    "matureRestricted" to pkg.matureRestricted,
                    "isPremium" to pkg.isPremium,
                    "maturityRating" to if (pkg.matureRestricted) "A 18+" else "U/A 13+",
                    "posterUrl" to pkg.posterUrl.trim(),
                    "bannerUrl" to pkg.bannerUrl.trim(),
                    "streamUrl" to primaryStream,
                    "backupStreamUrls" to backupUrls,
                    "trailerYoutubeId" to pkg.trailerYoutubeId.trim(),
                    "download480p" to pkg.download480p.trim(),
                    "download720p" to pkg.download720p.trim(),
                    "download1080p" to pkg.download1080p.trim(),
                    "downloadHdr" to pkg.downloadHdr.trim(),
                    "isFeatured" to pkg.isFeatured,
                    "is_featured" to pkg.isFeatured,
                    "featuredHero" to pkg.isFeatured,
                    "isLive" to (pkg.isLive || pkg.isMatureLive),
                    "series" to (targetCollection == "web_series"),
                    "episodes" to serializedEpisodes,
                    "languageLinks" to pkg.languageLinks
                        .mapKeys { it.key.trim() }
                        .mapValues { it.value.trim() }
                        .filter { it.key.isNotEmpty() && it.value.isNotEmpty() },
                    "published" to pkg.published,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            }

            docRef.set(payload, SetOptions.merge()).await()
            docRef.id
        }

    suspend fun bulkImportLiveChannels(
        channels: List<LiveChannel>,
        deleteLegacyIds: Set<String> = emptySet()
    ): Result<Int> = runFirestoreCatching(OperationType.WRITE, "live_tv") { firestore ->
        val validChannels = channels.filter {
            it.name.isNotBlank() &&
                !it.streamUrl.contains("example.com", ignoreCase = true)
        }
        if (validChannels.isEmpty() && deleteLegacyIds.isEmpty()) return@runFirestoreCatching 0

        if (deleteLegacyIds.isNotEmpty()) {
            deleteLegacyIds.chunked(400).forEach { chunk ->
                val delBatch = firestore.batch()
                chunk.forEach { legacyId ->
                    delBatch.delete(firestore.collection("live_tv").document(legacyId))
                }
                delBatch.commit().await()
            }
        }

        var importedCount = 0
        validChannels.chunked(400).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { ch ->
                val docId = ch.id.ifBlank {
                    "live_${ch.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}"
                }.take(80)
                val docRef = firestore.collection("live_tv").document(docId)
                val payload = mapOf(
                    "channel_name" to ch.name.trim(),
                    "name" to ch.name.trim(),
                    "title" to ch.name.trim(),
                    "badgeText" to ch.badgeText.ifBlank { ch.name.take(6).uppercase() },
                    "category" to ch.category.ifBlank { "Music" },
                    "region" to ch.region.ifBlank { "India" },
                    "language" to ch.language.ifBlank { "Hindi" },
                    "currentProgram" to ch.currentProgram.ifBlank { "${ch.name} Live" },
                    "logoUrl" to ch.logoUrl.trim(),
                    "logo_url" to ch.logoUrl.trim(),
                    "posterUrl" to ch.logoUrl.trim(),
                    "streamUrl" to ch.streamUrl.trim(),
                    "stream_url" to ch.streamUrl.trim(),
                    "qualityBadge" to ch.qualityBadge.ifBlank { "HD LIVE" },
                    "accentHex" to ch.accentHex.ifBlank { "#E50914" },
                    "isFeatured" to ch.isFeatured,
                    "is_featured" to ch.isFeatured,
                    "featured" to ch.isFeatured,
                    "liveNow" to true,
                    "isLive" to true,
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload, SetOptions.merge())
                importedCount++
            }
            batch.commit().await()
        }
        importedCount
    }

    suspend fun toggleContentFeatured(
        collection: String,
        docId: String,
        isFeatured: Boolean
    ): Result<Unit> = runFirestoreCatching(OperationType.UPDATE, "$collection/$docId") { firestore ->
        val targetCollection = when (collection.lowercase()) {
            "web_series" -> "web_series"
            "live_tv" -> "live_tv"
            else -> "movies"
        }
        val payload = mapOf(
            "isFeatured" to isFeatured,
            "is_featured" to isFeatured,
            "featuredHero" to isFeatured
        )
        firestore.collection(targetCollection)
            .document(docId)
            .set(payload, SetOptions.merge())
            .await()
    }

    suspend fun deleteContentItem(
        collection: String,
        docId: String
    ): Result<Unit> = runFirestoreCatching(OperationType.DELETE, "$collection/$docId") { firestore ->
        val targetCollection = when (collection.lowercase()) {
            "web_series" -> "web_series"
            "live_tv" -> "live_tv"
            else -> "movies"
        }
        firestore.collection(targetCollection)
            .document(docId)
            .delete()
            .await()
    }

    suspend fun saveAdminAdsConfig(
        enableRealAds: Boolean,
        unityGameId: String,
        rewardedPlacementId: String,
        interstitialPlacementId: String
    ): Result<Unit> = runFirestoreCatching(OperationType.WRITE, "admin_config/ads") { firestore ->
        val payload = mapOf(
            "enable_real_ads" to enableRealAds,
            "enableRealAds" to enableRealAds,
            "unity_game_id" to unityGameId.trim(),
            "unityGameId" to unityGameId.trim(),
            "rewarded_placement_id" to rewardedPlacementId.trim(),
            "rewardedPlacementId" to rewardedPlacementId.trim(),
            "interstitial_placement_id" to interstitialPlacementId.trim(),
            "interstitialPlacementId" to interstitialPlacementId.trim(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        firestore.collection("admin_config")
            .document("ads")
            .set(payload, SetOptions.merge())
            .await()
    }

    suspend fun publishAdminNotification(
        title: String,
        message: String,
        posterUrl: String,
        targetContentId: String,
        type: String,
        seasonNumber: Int = 0,
        episodeNumber: Int = 0,
        eventKey: String = "",
        topic: String = "sanflix_all_users",
        isManual: Boolean = false,
        expiresAtMillis: Long = 0L
    ): Result<Unit> = runFirestoreCatching(OperationType.CREATE, "notifications") { firestore ->
        val cleanType = type.trim().uppercase().ifBlank { "NEW_MOVIE" }
        val cleanEventKey = eventKey.trim()
        val docRef = if (cleanEventKey.isNotBlank()) {
            firestore.collection("notifications").document(cleanEventKey)
        } else {
            firestore.collection("notifications").document()
        }
        val payload = buildMap<String, Any> {
            put("eventKey", cleanEventKey.ifBlank { docRef.id })
            put("title", title.trim())
            put("message", message.trim())
            put("posterUrl", posterUrl.trim())
            put("targetContentId", targetContentId.trim())
            put("targetId", targetContentId.trim())
            put("seasonNumber", seasonNumber.coerceAtLeast(0))
            put("episodeNumber", episodeNumber.coerceAtLeast(0))
            put("type", cleanType)
            put("category", cleanType)
            put("topic", topic.trim().ifBlank { "sanflix_all_users" })
            put("isManual", isManual)
            if (expiresAtMillis > 0L) {
                put("expiresAtMillis", expiresAtMillis)
            }
            put("createdAt", FieldValue.serverTimestamp())
        }
        docRef.set(payload, SetOptions.merge()).await()
    }

    suspend fun deleteExpiredManualNotifications(nowMs: Long = System.currentTimeMillis()): Result<Int> =
        runFirestoreCatching(OperationType.DELETE, "notifications") { firestore ->
            val snapshot = firestore.collection("notifications").get().await()
            val expiredRefs = snapshot.documents.mapNotNull { doc ->
                val item = parseNotification(doc) ?: return@mapNotNull null
                if (item.isManualNotification() && item.isExpired(nowMs)) doc.reference else null
            }
            if (expiredRefs.isEmpty()) return@runFirestoreCatching 0
            expiredRefs.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }
            expiredRefs.size
        }

    suspend fun deleteNotification(notificationId: String): Result<Unit> =
        runFirestoreCatching(OperationType.DELETE, "notifications/$notificationId") { firestore ->
            require(notificationId.isNotBlank()) { "Notification ID is required" }
            firestore.collection("notifications")
                .document(notificationId.trim())
                .delete()
                .await()
        }

    suspend fun publishOtaRelease(
        latestVersion: String,
        apkUrl: String,
        releaseNotes: String,
        inviteLink: String = ""
    ): Result<Unit> = runFirestoreCatching(OperationType.WRITE, "admin_config/app_update") { firestore ->
        val cleanVersion = latestVersion.trim().removePrefix("v").removePrefix("V")
        val cleanUrl = apkUrl.trim()
        val cleanNotes = releaseNotes.trim()
        val cleanInvite = inviteLink.trim()
        val payload = mapOf(
            "latest_version" to cleanVersion,
            "apk_url" to cleanUrl,
            "download_url" to cleanUrl,
            "release_notes" to cleanNotes,
            "invite_link" to cleanInvite,
            "inviteLink" to cleanInvite,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        firestore.collection("admin_config")
            .document("app_update")
            .set(payload, SetOptions.merge())
            .await()
    }

    suspend fun saveTikTokSupportConfig(
        tiktokUrl: String,
        tiktokHandle: String,
        supportMessage: String
    ): Result<Unit> = runFirestoreCatching(OperationType.WRITE, "admin_config/support") { firestore ->
        val cleanUrl = tiktokUrl.trim().ifBlank { SupportConfig.DEFAULT_TIKTOK_URL }
        val cleanHandle = tiktokHandle.trim().ifBlank { SupportConfig.DEFAULT_TIKTOK_HANDLE }
        val cleanMsg = supportMessage.trim().ifBlank { SupportConfig.DEFAULT_SUPPORT_MESSAGE }
        val payload = mapOf(
            "tiktok_url" to cleanUrl,
            "tiktok_handle" to cleanHandle,
            "support_message" to cleanMsg,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        firestore.collection("admin_config")
            .document("support")
            .set(payload, SetOptions.merge())
            .await()
    }

    suspend fun savePopularNetworks(
        networks: List<NetworkBrand>
    ): Result<Unit> = runFirestoreCatching(OperationType.WRITE, "admin_config/popular_networks") { firestore ->
        val serialized = networks.mapIndexed { idx, net ->
            mapOf(
                "id" to net.id.ifBlank { "net_${idx + 1}" },
                "name" to net.name.trim(),
                "slug" to net.slug.ifBlank {
                    net.name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                },
                "category" to net.tagline.trim().ifBlank { "Global" },
                "tagline" to net.tagline.trim().ifBlank { "Global" },
                "accentHex" to net.accentHex.trim().ifBlank { "#E50914" },
                "tmdbProviderId" to net.tmdbProviderId,
                "tmdb_provider_id" to net.tmdbProviderId,
                "logoUrl" to net.logoUrl.trim(),
                "logo_url" to net.logoUrl.trim(),
                "icon_url" to net.logoUrl.trim(),
                "priority" to (if (net.priority > 0) net.priority else idx + 1)
            )
        }
        val payload = mapOf(
            "app_name" to "SanFlix-Pro",
            "total_channels" to serialized.size,
            "channels" to serialized,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        firestore.collection("admin_config")
            .document("popular_networks")
            .set(payload, SetOptions.merge())
            .await()
    }

    private fun parseCatalogTitle(
        doc: DocumentSnapshot,
        defaultIsSeries: Boolean,
        collectionName: String
    ): CatalogTitle? {
        val data = doc.data ?: return null
        val title = (data["title"] as? String ?: data["name"] as? String).orEmpty().trim()
        if (title.isBlank()) return null

        val genres = (data["genres"] as? List<*>)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            ?: ((data["category"] as? String) ?: (data["genre"] as? String))
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()

        val castNames = (data["castNames"] as? List<*> ?: data["cast"] as? List<*>)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val actressIds = (data["actressIds"] as? List<*> ?: data["actress_ids"] as? List<*>)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val episodesRaw = data["episodes"] as? List<*>
        val episodes = episodesRaw?.mapIndexedNotNull { idx, raw ->
            val map = raw as? Map<*, *> ?: return@mapIndexedNotNull null
            EpisodeItem(
                number = (map["number"] as? Number)?.toInt() ?: (idx + 1),
                season = (map["season"] as? Number)?.toInt() ?: 1,
                title = (map["title"] as? String).orEmpty().ifBlank { "Episode ${idx + 1}" },
                durationLabel = (map["durationLabel"] as? String
                    ?: map["duration"] as? String).orEmpty(),
                synopsis = (map["synopsis"] as? String ?: map["description"] as? String).orEmpty(),
                streamUrl = (map["streamUrl"] as? String
                    ?: map["stream_url"] as? String
                    ?: map["video_url"] as? String).orEmpty(),
                backupStreamUrl = (map["backupStreamUrl"] as? String
                    ?: map["backup_stream_url"] as? String).orEmpty(),
                downloadUrl = (map["downloadUrl"] as? String
                    ?: map["download_url"] as? String).orEmpty()
            )
        }.orEmpty()

        val backupStreamUrls = (data["backupStreamUrls"] as? List<*>)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val isFeatured = (data["isFeatured"] as? Boolean)
            ?: (data["is_featured"] as? Boolean)
            ?: (data["featuredHero"] as? Boolean)
            ?: (data["featured"] as? Boolean)
            ?: false

        val createdAtMs = doc.getTimestamp(
            "createdAt",
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        )?.toDate()?.time
            ?: (data["createdAt"] as? Number)?.toLong()
            ?: 0L

        val resolvedBanner = (data["bannerUrl"] as? String
            ?: data["banner_url"] as? String).orEmpty()
        val resolvedPoster = (data["posterUrl"] as? String
            ?: data["poster_url"] as? String
            ?: data["poster"] as? String
            ?: resolvedBanner).orEmpty()

        return CatalogTitle(
            id = doc.id,
            title = title,
            synopsis = (data["synopsis"] as? String ?: data["description"] as? String).orEmpty(),
            language = (data["language"] as? String).orEmpty().ifBlank { "Hindi" },
            genres = genres,
            network = (data["network"] as? String ?: data["platform"] as? String)
                .orEmpty()
                .ifBlank { "SanFlix Originals" },
            qualityBadge = (data["qualityBadge"] as? String
                ?: data["quality_badge"] as? String
                ?: data["quality"] as? String).orEmpty().ifBlank { "4K HDR" },
            releaseYear = (data["releaseYear"] as? Number
                ?: data["release_year"] as? Number
                ?: data["year"] as? Number)?.toInt() ?: 2025,
            durationLabel = (data["durationLabel"] as? String
                ?: data["duration"] as? String).orEmpty(),
            rating = (data["rating"] as? Number)?.toDouble() ?: 0.0,
            maturityRating = (data["maturityRating"] as? String
                ?: data["maturity_rating"] as? String).orEmpty().ifBlank { "U/A 13+" },
            posterDrawableKey = (data["posterDrawableKey"] as? String).orEmpty(),
            posterUrl = resolvedPoster,
            bannerUrl = resolvedBanner,
            streamUrl = (data["streamUrl"] as? String
                ?: data["stream_url"] as? String
                ?: data["video_url"] as? String).orEmpty(),
            backupStreamUrls = backupStreamUrls,
            trailerYoutubeId = (data["trailerYoutubeId"] as? String).orEmpty(),
            download480p = (data["download480p"] as? String).orEmpty(),
            download720p = (data["download720p"] as? String).orEmpty(),
            download1080p = (data["download1080p"] as? String).orEmpty(),
            downloadHdr = (data["downloadHdr"] as? String).orEmpty(),
            tmdbId = (data["tmdbId"] as? String).orEmpty(),
            mediaFormat = (data["mediaFormat"] as? String).orEmpty().ifBlank { if (defaultIsSeries) "Web Series" else "Movie" },
            streamType = (data["streamType"] as? String).orEmpty().ifBlank { "Auto-Detect (Recommended)" },
            directStreamingMode = (data["directStreamingMode"] as? Boolean) ?: true,
            matureRestricted = (data["matureRestricted"] as? Boolean) ?: false,
            isPremium = (data["isPremium"] as? Boolean)
                ?: (data["is_premium"] as? Boolean)
                ?: genres.any { it.equals("Premium", ignoreCase = true) },
            seasonsCount = (data["seasonsCount"] as? Number)?.toInt() ?: 1,
            actressIds = actressIds,
            castNames = castNames,
            featuredHero = isFeatured,
            isLive = (data["isLive"] as? Boolean) ?: (data["is_live"] as? Boolean) ?: false,
            collectionName = collectionName,
            topTenCategory = (data["topTenCategory"] as? String
                ?: data["top_ten_category"] as? String).orEmpty().ifBlank { "Global Movies" },
            topTenRank = (data["topTenRank"] as? Number
                ?: data["top_ten_rank"] as? Number)?.toInt() ?: 0,
            series = (data["series"] as? Boolean)
                ?: (data["is_series"] as? Boolean)
                ?: defaultIsSeries,
            episodes = episodes,
            languageLinks = ((data["languageLinks"] ?: data["language_links"]) as? Map<*, *>)
                ?.entries
                ?.mapNotNull { entry ->
                    val k = entry.key?.toString()?.trim().orEmpty()
                    val v = entry.value?.toString()?.trim().orEmpty()
                    if (k.isNotEmpty() && v.isNotEmpty()) k to v else null
                }
                ?.toMap()
                .orEmpty(),
            published = (data["published"] as? Boolean) ?: true,
            createdAtMillis = createdAtMs
        )
    }

    private fun parseLiveChannel(doc: DocumentSnapshot): LiveChannel? {
        val data = doc.data ?: return null
        val name = (data["channel_name"] as? String
            ?: data["name"] as? String
            ?: data["title"] as? String).orEmpty().trim()
        if (name.isBlank()) return null

        val createdAtMs = doc.getTimestamp(
            "createdAt",
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        )?.toDate()?.time
            ?: (data["createdAt"] as? Number)?.toLong()
            ?: 0L

        return LiveChannel(
            id = doc.id,
            name = name,
            badgeText = (data["badgeText"] as? String
                ?: data["badge_text"] as? String
                ?: name.take(6).uppercase()).ifBlank { "LIVE" },
            category = (data["category"] as? String).orEmpty().ifBlank { "Entertainment" },
            region = (data["region"] as? String).orEmpty().trim(),
            language = (data["language"] as? String).orEmpty().ifBlank { "Hindi" },
            currentProgram = (data["currentProgram"] as? String
                ?: data["current_program"] as? String
                ?: data["description"] as? String).orEmpty(),
            viewerCountLabel = (data["viewerCountLabel"] as? String
                ?: data["viewers"] as? String).orEmpty(),
            accentHex = (data["accentHex"] as? String
                ?: data["accent_hex"] as? String).orEmpty().ifBlank { "#E50914" },
            streamUrl = (data["streamUrl"] as? String
                ?: data["stream_url"] as? String
                ?: data["m3u8_url"] as? String).orEmpty(),
            logoUrl = (data["logoUrl"] as? String
                ?: data["logo_url"] as? String
                ?: data["posterUrl"] as? String
                ?: data["poster_url"] as? String).orEmpty(),
            bannerUrl = (data["bannerUrl"] as? String
                ?: data["banner_url"] as? String).orEmpty(),
            qualityBadge = (data["qualityBadge"] as? String
                ?: data["quality"] as? String).orEmpty().ifBlank { "HD LIVE" },
            isFeatured = (data["isFeatured"] as? Boolean)
                ?: (data["is_featured"] as? Boolean)
                ?: (data["featured"] as? Boolean)
                ?: false,
            liveNow = (data["liveNow"] as? Boolean)
                ?: (data["isLive"] as? Boolean)
                ?: (data["live_now"] as? Boolean)
                ?: true,
            matureRestricted = (data["matureRestricted"] as? Boolean)
                ?: (data["mature_restricted"] as? Boolean)
                ?: false,
            published = (data["published"] as? Boolean) ?: true,
            createdAtMillis = createdAtMs
        )
    }

    private fun parseActress(doc: DocumentSnapshot): ActressProfile? {
        val data = doc.data ?: return null
        val name = (data["name"] as? String).orEmpty().trim()
        if (name.isBlank()) return null

        val initials = (data["initials"] as? String).orEmpty().ifBlank {
            name.split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifBlank { "SF" }
        }

        return ActressProfile(
            id = doc.id,
            name = name,
            initials = initials,
            knownFor = (data["knownFor"] as? String
                ?: data["known_for"] as? String).orEmpty(),
            ringColorHex = (data["ringColorHex"] as? String
                ?: data["ring_color_hex"] as? String).orEmpty().ifBlank { "#E50914" },
            avatarDrawableKey = (data["avatarDrawableKey"] as? String).orEmpty(),
            avatarUrl = (data["avatarUrl"] as? String
                ?: data["avatar_url"] as? String
                ?: data["photo_url"] as? String).orEmpty(),
            published = (data["published"] as? Boolean) ?: true
        )
    }

    private fun parseNotification(doc: DocumentSnapshot): AdminNotificationItem? {
        val data = doc.data ?: return null
        val title = (data["title"] as? String).orEmpty().trim()
        if (title.isBlank()) return null

        val createdAt: Timestamp? = doc.getTimestamp(
            "createdAt",
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ) ?: doc.getTimestamp(
            "created_at",
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        )

        return AdminNotificationItem(
            id = doc.id,
            title = title,
            message = (data["message"] as? String ?: data["body"] as? String).orEmpty(),
            category = (data["category"] as? String ?: data["type"] as? String)
                .orEmpty()
                .uppercase()
                .ifBlank { "NEW_MOVIE" },
            posterUrl = (data["posterUrl"] as? String
                ?: data["poster_url"] as? String
                ?: data["image_url"] as? String).orEmpty(),
            targetId = (data["targetContentId"] as? String
                ?: data["targetId"] as? String
                ?: data["target_id"] as? String
                ?: data["movie_id"] as? String).orEmpty(),
            seasonNumber = (data["seasonNumber"] as? Number
                ?: data["season_number"] as? Number)?.toInt() ?: 0,
            episodeNumber = (data["episodeNumber"] as? Number
                ?: data["episode_number"] as? Number)?.toInt() ?: 0,
            eventKey = (data["eventKey"] as? String
                ?: data["event_key"] as? String).orEmpty().ifBlank { doc.id },
            isManual = (data["isManual"] as? Boolean)
                ?: (data["is_manual"] as? Boolean)
                ?: false,
            expiresAtMillis = (data["expiresAtMillis"] as? Number
                ?: data["expires_at_millis"] as? Number)?.toLong() ?: 0L,
            createdAt = createdAt
        )
    }

    suspend fun deleteUserAccountData(uid: String): Result<Unit> =
        runFirestoreCatching(OperationType.DELETE, "users/$uid") { firestore ->
            require(uid.isNotBlank()) { "User ID is required" }
            val userDoc = firestore.collection("users").document(uid)
            val myListDocs = userDoc.collection("my_list").get().await().documents
            val historyDocs = userDoc.collection("watch_history").get().await().documents
            val allRefs = buildList {
                myListDocs.forEach { add(it.reference) }
                historyDocs.forEach { add(it.reference) }
                add(userDoc)
            }
            allRefs.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }
        }
}
