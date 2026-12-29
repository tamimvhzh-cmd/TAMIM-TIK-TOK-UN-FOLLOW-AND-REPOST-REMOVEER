package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UniCleanRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun configDoc() = db.collection("appConfig").document("global")
    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun followingCol(uid: String) = userDoc(uid).collection("following")
    private fun repostsCol(uid: String) = userDoc(uid).collection("reposts")
    private fun logsCol(uid: String) = userDoc(uid).collection("logs")
    private fun auditCol() = db.collection("adminAuditLogs")

    fun isCurrentUserAdmin(profile: UserProfile?): Boolean {
        val currentUser = auth.currentUser ?: return false
        return isDesignatedAdminEmail(currentUser.email, currentUser.isEmailVerified) ||
            profile?.userRole == UserRole.ADMIN
    }

    // --- Real-time Streams ---

    fun observeAppConfig(): Flow<AppConfig> = flow {
        val uid = requireUserId()
        val path = "appConfig/global"
        emitAll(
            configDoc().snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        AppConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: AppConfig()
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeFollowing(uid: String): Flow<List<FollowingItem>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/following"
        emitAll(
            followingCol(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(250)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FollowingItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeReposts(uid: String): Flow<List<RepostItem>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/reposts"
        emitAll(
            repostsCol(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(250)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RepostItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeLogs(uid: String): Flow<List<UnfollowLog>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/logs"
        emitAll(
            logsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(120)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UnfollowLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAdminAuditLogs(): Flow<List<AdminAuditLog>> = flow {
        val uid = requireUserId()
        val path = "adminAuditLogs"
        emitAll(
            auditCol()
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminAuditLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    // --- User Bootstrap & Profile ---

    suspend fun ensureUserProfileInitialized(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/${user.uid}"
        return try {
            val docRef = userDoc(user.uid)
            val existing = docRef.get().await()
            val today = currentDateKey()
            val hourKey = currentHourWindowKey()
            val isAdminAccount = isDesignatedAdminEmail(user.email, user.isEmailVerified)

            if (!existing.exists()) {
                val safeName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Tamim TT User").take(80)
                val safeEmail = (user.email ?: "").take(160)
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "role" to if (isAdminAccount) UserRole.ADMIN.name else UserRole.USER.name,
                    "tiktokHandle" to "",
                    "tiktokTotalFollowing" to 0L,
                    "tiktokTotalReposts" to 0L,
                    "todayDateKey" to today,
                    "todayUnfollowedCount" to 0L,
                    "todayRepostRemovedCount" to 0L,
                    "hourWindowKey" to hourKey,
                    "hourWindowCount" to 0L,
                    "bonusQuota" to 0L,
                    "suspended" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                // Roll over daily/hourly counters cleanly if date or hour changed
                val storedDate = existing.getString("todayDateKey") ?: ""
                val storedHour = existing.getString("hourWindowKey") ?: ""
                val updates = mutableMapOf<String, Any>()
                if (storedDate != today) {
                    updates["todayDateKey"] = today
                    updates["todayUnfollowedCount"] = 0L
                    updates["todayRepostRemovedCount"] = 0L
                }
                if (storedHour != hourKey) {
                    updates["hourWindowKey"] = hourKey
                    updates["hourWindowCount"] = 0L
                }
                if (updates.isNotEmpty()) {
                    updates["updatedAt"] = FieldValue.serverTimestamp()
                    docRef.update(updates).await()
                }
            }

            // Bootstrap global config if admin logs in first and doc doesn't exist
            if (isAdminAccount) {
                val cfgSnap = configDoc().get().await()
                if (!cfgSnap.exists()) {
                    configDoc().set(
                        mapOf(
                            "normalDailyLimit" to 50L,
                            "ramadanDailyLimit" to 20L,
                            "ramadanModeEnabled" to false,
                            "repostDailyLimit" to 30L,
                            "maxPerHour" to 12L,
                            "actionDelaySeconds" to 10L,
                            "queueEnabled" to true,
                            "announcementBn" to "নিরাপদ দৈনিক লিমিট মেনে ধীরে ধীরে ফলো ও রিপোস্ট ক্লিয়ার করুন।",
                            "announcementEn" to "Stay within safe daily limits for follow and repost cleanup.",
                            "updatedBy" to (user.email ?: user.uid).take(160),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncTikTokSnapshot(
        handle: String,
        reportedTotal: Long,
        entries: List<ParsedTikTokEntry>,
        source: ItemSource,
        modeUsed: QuotaMode
    ): Result<Int> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/following"
        return try {
            val uid = requireUserId()
            val cleanHandle = handle.trim().let {
                if (it.isNotEmpty() && !it.startsWith("@")) "@$it" else it
            }.take(60)
            val effectiveTotal = reportedTotal.coerceAtLeast(entries.size.toLong()).coerceAtMost(100_000L)

            val batch = db.batch()
            val profileRef = userDoc(uid)
            batch.update(
                profileRef,
                mapOf(
                    "tiktokHandle" to cleanHandle,
                    "tiktokTotalFollowing" to effectiveTotal,
                    "lastSyncedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Cap single batch to 180 entries to remain well below Firestore's 500-op batch ceiling
            val limited = entries.distinctBy { it.username.lowercase() }.take(180)
            limited.forEach { entry ->
                val cleanUser = entry.username.trim().let {
                    if (it.startsWith("@")) it else "@$it"
                }.take(60)
                val docId = sanitizeDocId(cleanUser.removePrefix("@"))
                val itemRef = followingCol(uid).document(docId)
                batch.set(
                    itemRef,
                    mapOf(
                        "userId" to uid,
                        "username" to cleanUser,
                        "displayName" to entry.displayName.take(80),
                        "category" to entry.category.name,
                        "whitelisted" to false,
                        "status" to FollowingStatus.QUEUED.name,
                        "source" to source.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val logRef = logsCol(uid).document()
            path = logRef.path
            batch.set(
                logRef,
                mapOf(
                    "userId" to uid,
                    "actionType" to if (source == ItemSource.IMPORT) LogActionType.IMPORT.name else LogActionType.SYNC.name,
                    "targetUsername" to "${cleanHandle.ifEmpty { "@tiktok" }} (${limited.size} synced)".take(100),
                    "resultStatus" to LogResultStatus.SUCCESS.name,
                    "modeUsed" to modeUsed.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(limited.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleWhitelist(item: FollowingItem): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/following/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Item ID required" }
            val ref = followingCol(uid).document(item.id)
            path = ref.path
            ref.update(
                mapOf(
                    "whitelisted" to !item.whitelisted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markItemRequeued(item: FollowingItem): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/following/${item.id}"
        return try {
            val uid = requireUserId()
            val ref = followingCol(uid).document(item.id)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to FollowingStatus.QUEUED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordUnfollowOutcome(
        item: FollowingItem,
        outcome: FollowingStatus,
        resultStatus: LogResultStatus,
        modeUsed: QuotaMode
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/following/${item.id}"
        return try {
            val uid = requireUserId()
            val today = currentDateKey()
            val hourKey = currentHourWindowKey()
            val profileRef = userDoc(uid)
            val snap = profileRef.get().await()
            val storedDate = snap.getString("todayDateKey") ?: ""
            val storedHour = snap.getString("hourWindowKey") ?: ""

            val batch = db.batch()
            val itemRef = followingCol(uid).document(item.id)
            path = itemRef.path
            batch.update(
                itemRef,
                mapOf(
                    "status" to outcome.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (outcome == FollowingStatus.UNFOLLOWED) {
                val counterUpdates = mutableMapOf<String, Any>(
                    "todayDateKey" to today,
                    "hourWindowKey" to hourKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                counterUpdates["todayUnfollowedCount"] = if (storedDate == today) FieldValue.increment(1L) else 1L
                counterUpdates["hourWindowCount"] = if (storedHour == hourKey) FieldValue.increment(1L) else 1L
                batch.update(profileRef, counterUpdates)
            }

            val logRef = logsCol(uid).document()
            batch.set(
                logRef,
                mapOf(
                    "userId" to uid,
                    "actionType" to if (outcome == FollowingStatus.UNFOLLOWED) LogActionType.UNFOLLOW.name else LogActionType.SKIP.name,
                    "targetUsername" to item.username.take(100),
                    "resultStatus" to resultStatus.name,
                    "modeUsed" to modeUsed.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFollowingItem(itemId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/following/$itemId"
        return try {
            val uid = requireUserId()
            val ref = followingCol(uid).document(itemId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addManualHandle(rawUsername: String, category: FollowingCategory): Result<Unit> {
        val clean = rawUsername.trim().let { if (it.startsWith("@")) it else "@$it" }
        if (clean.length < 2 || clean.length > 60) {
            return Result.failure(IllegalArgumentException("সঠিক TikTok username দিন (@সহ ১–৬০ অক্ষর)।"))
        }
        return syncTikTokSnapshot(
            handle = auth.currentUser?.displayName?.take(20) ?: "@my_tiktok",
            reportedTotal = 0L,
            entries = listOf(ParsedTikTokEntry(username = clean, displayName = "", category = category)),
            source = ItemSource.IMPORT,
            modeUsed = QuotaMode.NORMAL
        ).map { }
    }

    // --- Repost Remover Operations ---

    suspend fun syncRepostSnapshot(
        reportedTotal: Long,
        entries: List<ParsedRepostEntry>,
        source: ItemSource,
        modeUsed: QuotaMode
    ): Result<Int> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reposts"
        return try {
            val uid = requireUserId()
            val limited = entries.distinctBy { extractVideoKey(it.videoUrl) }.take(180)
            val effectiveTotal = reportedTotal.coerceAtLeast(limited.size.toLong()).coerceAtMost(100_000L)
            val batch = db.batch()
            batch.update(
                userDoc(uid),
                mapOf(
                    "tiktokTotalReposts" to effectiveTotal,
                    "lastSyncedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            limited.forEach { entry ->
                val cleanUrl = entry.videoUrl.trim().take(300)
                if (cleanUrl.length < 8) return@forEach
                val vKey = extractVideoKey(cleanUrl).take(100)
                val docRef = repostsCol(uid).document(vKey)
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "videoKey" to vKey,
                        "videoUrl" to cleanUrl,
                        "creatorHandle" to entry.creatorHandle.take(60),
                        "caption" to entry.caption.take(120),
                        "whitelisted" to false,
                        "status" to RepostStatus.QUEUED.name,
                        "source" to source.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val logRef = logsCol(uid).document()
            path = logRef.path
            batch.set(
                logRef,
                mapOf(
                    "userId" to uid,
                    "actionType" to LogActionType.REPOST_SYNC.name,
                    "targetUsername" to "Reposts (${limited.size} synced)".take(100),
                    "resultStatus" to LogResultStatus.SUCCESS.name,
                    "modeUsed" to modeUsed.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(limited.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRepostWhitelist(item: RepostItem): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reposts/${item.id}"
        return try {
            val uid = requireUserId()
            val ref = repostsCol(uid).document(item.id)
            path = ref.path
            ref.update(
                mapOf(
                    "whitelisted" to !item.whitelisted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun requeueRepost(item: RepostItem): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reposts/${item.id}"
        return try {
            val uid = requireUserId()
            val ref = repostsCol(uid).document(item.id)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to RepostStatus.QUEUED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRepost(itemId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reposts/$itemId"
        return try {
            val uid = requireUserId()
            val ref = repostsCol(uid).document(itemId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordRepostOutcome(
        item: RepostItem,
        outcome: RepostStatus,
        resultStatus: LogResultStatus,
        modeUsed: QuotaMode
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reposts/${item.id}"
        return try {
            val uid = requireUserId()
            val today = currentDateKey()
            val hourKey = currentHourWindowKey()
            val profileRef = userDoc(uid)
            val snap = profileRef.get().await()
            val storedDate = snap.getString("todayDateKey") ?: ""
            val storedHour = snap.getString("hourWindowKey") ?: ""

            val batch = db.batch()
            val ref = repostsCol(uid).document(item.id)
            path = ref.path
            batch.update(
                ref,
                mapOf(
                    "status" to outcome.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (outcome == RepostStatus.REMOVED) {
                val updates = mutableMapOf<String, Any>(
                    "todayDateKey" to today,
                    "hourWindowKey" to hourKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updates["todayRepostRemovedCount"] = if (storedDate == today) FieldValue.increment(1L) else 1L
                updates["hourWindowCount"] = if (storedHour == hourKey) FieldValue.increment(1L) else 1L
                batch.update(profileRef, updates)
            }
            batch.set(
                logsCol(uid).document(),
                mapOf(
                    "userId" to uid,
                    "actionType" to if (outcome == RepostStatus.REMOVED) LogActionType.REPOST_REMOVE.name else LogActionType.SKIP.name,
                    "targetUsername" to item.shortLabel.take(100),
                    "resultStatus" to resultStatus.name,
                    "modeUsed" to modeUsed.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addManualRepostUrl(url: String, caption: String): Result<Unit> {
        val cleanUrl = url.trim()
        if (cleanUrl.length < 12 || !cleanUrl.contains("tiktok.com", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("সঠিক TikTok ভিডিও লিংক দিন।"))
        }
        val creator = Regex("(@[A-Za-z0-9_.]+)").find(cleanUrl)?.groupValues?.get(1).orEmpty()
        return syncRepostSnapshot(
            reportedTotal = 0L,
            entries = listOf(ParsedRepostEntry(videoUrl = cleanUrl, creatorHandle = creator, caption = caption.trim())),
            source = ItemSource.IMPORT,
            modeUsed = QuotaMode.NORMAL
        ).map { }
    }

    // --- Admin Controls ---

    suspend fun saveAdminConfig(draft: AdminDraftConfig): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "appConfig/global"
        return try {
            require(draft.normalDailyLimit in 1..500) { "Normal limit must be between 1 and 500" }
            require(draft.ramadanDailyLimit in 1..500) { "Ramadan limit must be between 1 and 500" }
            require(draft.repostDailyLimit in 1..500) { "Repost daily limit must be between 1 and 500" }
            require(draft.maxPerHour in 1..100) { "Hourly cap must be between 1 and 100" }
            require(draft.actionDelaySeconds in 2..120) { "Delay must be between 2 and 120 seconds" }
            require(draft.announcementBn.length <= 300) { "Bengali notice max 300 chars" }
            require(draft.announcementEn.length <= 300) { "English notice max 300 chars" }

            val actorEmail = (user.email ?: user.uid).take(160)
            val cfgRef = configDoc()
            val exists = cfgRef.get().await().exists()
            val batch = db.batch()

            if (!exists) {
                batch.set(
                    cfgRef,
                    mapOf(
                        "normalDailyLimit" to draft.normalDailyLimit.toLong(),
                        "ramadanDailyLimit" to draft.ramadanDailyLimit.toLong(),
                        "ramadanModeEnabled" to draft.ramadanModeEnabled,
                        "repostDailyLimit" to draft.repostDailyLimit.toLong(),
                        "maxPerHour" to draft.maxPerHour.toLong(),
                        "actionDelaySeconds" to draft.actionDelaySeconds.toLong(),
                        "queueEnabled" to draft.queueEnabled,
                        "announcementBn" to draft.announcementBn.trim(),
                        "announcementEn" to draft.announcementEn.trim(),
                        "updatedBy" to actorEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    cfgRef,
                    mapOf(
                        "normalDailyLimit" to draft.normalDailyLimit.toLong(),
                        "ramadanDailyLimit" to draft.ramadanDailyLimit.toLong(),
                        "ramadanModeEnabled" to draft.ramadanModeEnabled,
                        "repostDailyLimit" to draft.repostDailyLimit.toLong(),
                        "maxPerHour" to draft.maxPerHour.toLong(),
                        "actionDelaySeconds" to draft.actionDelaySeconds.toLong(),
                        "queueEnabled" to draft.queueEnabled,
                        "announcementBn" to draft.announcementBn.trim(),
                        "announcementEn" to draft.announcementEn.trim(),
                        "updatedBy" to actorEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val summary = buildString {
                append("Normal=${draft.normalDailyLimit}/d, ")
                append("Ramadan=${draft.ramadanDailyLimit}/d (${if (draft.ramadanModeEnabled) "ON" else "OFF"}), ")
                append("Repost=${draft.repostDailyLimit}/d, ")
                append("Hr=${draft.maxPerHour}, Delay=${draft.actionDelaySeconds}s, ")
                append("Queue=${if (draft.queueEnabled) "ACTIVE" else "PAUSED"}")
            }.take(400)

            batch.set(
                auditCol().document(),
                mapOf(
                    "actorUid" to user.uid,
                    "actorEmail" to actorEmail,
                    "changeSummary" to summary,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateUserQuota(
        targetUser: UserProfile,
        newBonusQuota: Int,
        suspended: Boolean,
        resetTodayCount: Boolean
    ): Result<Unit> {
        val admin = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/${targetUser.userId}"
        return try {
            val safeBonus = newBonusQuota.coerceIn(0, 200)
            val updates = mutableMapOf<String, Any>(
                "bonusQuota" to safeBonus.toLong(),
                "suspended" to suspended,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (resetTodayCount) {
                updates["todayUnfollowedCount"] = 0L
                updates["todayRepostRemovedCount"] = 0L
                updates["hourWindowCount"] = 0L
            }

            val batch = db.batch()
            batch.update(userDoc(targetUser.userId), updates)
            batch.set(
                auditCol().document(),
                mapOf(
                    "actorUid" to admin.uid,
                    "actorEmail" to (admin.email ?: admin.uid).take(160),
                    "changeSummary" to "User ${targetUser.displayName.take(24)}: bonus=+$safeBonus, suspended=$suspended${if (resetTodayCount) ", reset=0" else ""}".take(400),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        uid: String,
        error: Throwable,
        op: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, op, path)
        }
    }
}
