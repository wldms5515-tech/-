package com.example.data.firebase

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

sealed interface SharedPortfolioSnapshot {
    data class Available(val portfolio: SharedPortfolio) : SharedPortfolioSnapshot
    data object PrivateOrUnavailable : SharedPortfolioSnapshot
}

class PortfolioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Google 로그인이 필요합니다.")
        check(uid == expectedUserId) { "로그인 계정 불일치로 요청이 취소되었습니다." }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeHoldings(userId: String): Flow<List<PortfolioHolding>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/holdings"
        emitAll(
            db.collection("users").document(userId).collection("holdings")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PortfolioHolding::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.symbol }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFriendLinks(userId: String): Flow<List<FriendLink>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/friendLinks"
        emitAll(
            db.collection("users").document(userId).collection("friendLinks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FriendLink::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.nickname }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSharedPortfolio(shareCode: String): Flow<SharedPortfolioSnapshot> = flow {
        val code = shareCode.trim().uppercase()
        if (!SHARE_CODE_REGEX.matches(code)) {
            emit(SharedPortfolioSnapshot.PrivateOrUnavailable)
            return@flow
        }
        val path = "sharedPortfolios/$code"
        emitAll(
            db.collection("sharedPortfolios").document(code)
                .snapshots()
                .map<DocumentSnapshot, SharedPortfolioSnapshot> { snapshot ->
                    val portfolio = if (snapshot.exists()) {
                        snapshot.toObject(
                            SharedPortfolio::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                    if (portfolio != null) {
                        SharedPortfolioSnapshot.Available(portfolio)
                    } else {
                        SharedPortfolioSnapshot.PrivateOrUnavailable
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        // Friend switched their portfolio to private
                        emit(SharedPortfolioSnapshot.PrivateOrUnavailable)
                    } else {
                        val toLog = firestoreError ?: (error as? Exception)
                        if (toLog != null && auth.currentUser != null) {
                            handleFirestoreError(toLog, OperationType.GET, path)
                        }
                        emit(SharedPortfolioSnapshot.PrivateOrUnavailable)
                    }
                }
        )
    }

    suspend fun ensureUserInitialized(
        userId: String,
        rawDisplayName: String?,
        rawPhotoUrl: String?
    ): Result<UserProfile> {
        val userPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userDocRef = db.collection("users").document(uid)
            val existingSnap = userDocRef.get().await()

            val displayName = (rawDisplayName?.trim()?.takeIf { it.isNotEmpty() } ?: "투자자").take(50)
            val photoUrl = rawPhotoUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(500)

            val profile = if (existingSnap.exists()) {
                existingSnap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = displayName,
                    photoUrl = photoUrl,
                    shareCode = generateShareCode(),
                    portfolioPublic = true,
                    watchlist = DEFAULT_WATCHLIST
                )
            } else {
                val shareCode = generateShareCode()
                val userPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", displayName)
                    if (photoUrl != null) put("photoUrl", photoUrl)
                    put("shareCode", shareCode)
                    put("portfolioPublic", true)
                    put("watchlist", DEFAULT_WATCHLIST)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                userDocRef.set(userPayload).await()

                UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = displayName,
                    photoUrl = photoUrl,
                    shareCode = shareCode,
                    portfolioPublic = true,
                    watchlist = DEFAULT_WATCHLIST
                )
            }

            // Ensure corresponding sharedPortfolio document exists
            val sharedRef = db.collection("sharedPortfolios").document(profile.shareCode)
            val sharedSnap = sharedRef.get().await()
            if (!sharedSnap.exists()) {
                val sharedPayload = buildMap<String, Any> {
                    put("ownerId", uid)
                    put("shareCode", profile.shareCode)
                    put("displayName", profile.displayName.take(50).ifBlank { "투자자" })
                    profile.photoUrl?.takeIf { it.isNotBlank() }?.let { put("photoUrl", it.take(500)) }
                    put("portfolioPublic", profile.portfolioPublic)
                    put("holdingSymbols", emptyList<String>())
                    put("holdingNames", emptyList<String>())
                    put("holdingShares", emptyList<Double>())
                    put("holdingAvgCosts", emptyList<Double>())
                    put("lastTotalValue", 0.0)
                    put("lastTotalCost", 0.0)
                    put("lastReturnPercent", 0.0)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                sharedRef.set(sharedPayload).await()
            }

            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    suspend fun updateWatchlist(userId: String, watchlist: List<String>): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val sanitized = watchlist
                .map { it.trim().uppercase() }
                .filter { it.isNotBlank() && it.length <= 12 }
                .distinct()
                .take(30)

            db.collection("users").document(uid).update(
                mapOf(
                    "watchlist" to sanitized,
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

    suspend fun upsertHolding(
        userId: String,
        rawSymbol: String,
        rawCompanyName: String,
        shares: Double,
        avgCost: Double
    ): Result<Unit> {
        val symbol = rawSymbol.trim().uppercase()
        val holdingId = symbol.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "users/$userId/holdings/$holdingId"
        return try {
            val uid = requireUserId(userId)
            require(symbol.isNotBlank() && symbol.length <= 12 && SYMBOL_REGEX.matches(symbol)) {
                "올바른 종목 티커를 입력해 주세요."
            }
            require(shares > 0.0 && shares <= 100_000_000.0) { "보유 수량은 0보다 커야 합니다." }
            require(avgCost > 0.0 && avgCost <= 100_000_000.0) { "평균 매입단가는 0보다 커야 합니다." }
            val companyName = rawCompanyName.trim().ifBlank { symbol }.take(80)

            val docRef = db.collection("users").document(uid)
                .collection("holdings").document(holdingId)
            val snapshot = docRef.get().await()

            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "companyName" to companyName,
                        "shares" to shares,
                        "avgCost" to avgCost,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "symbol" to symbol,
                        "companyName" to companyName,
                        "shares" to shares,
                        "avgCost" to avgCost,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHolding(userId: String, holdingId: String): Result<Unit> {
        val path = "users/$userId/holdings/$holdingId"
        return try {
            val uid = requireUserId(userId)
            require(holdingId.isNotBlank()) { "삭제할 종목 ID가 없습니다." }
            db.collection("users").document(uid)
                .collection("holdings").document(holdingId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setPortfolioPublic(
        userId: String,
        shareCode: String,
        isPublic: Boolean
    ): Result<Unit> {
        val userPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            val userRef = db.collection("users").document(uid)
            batch.update(
                userRef,
                mapOf(
                    "portfolioPublic" to isPublic,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (SHARE_CODE_REGEX.matches(shareCode)) {
                val sharedRef = db.collection("sharedPortfolios").document(shareCode)
                batch.update(
                    sharedRef,
                    mapOf(
                        "portfolioPublic" to isPublic,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userPath)
            Result.failure(e)
        }
    }

    suspend fun syncSharedPortfolio(
        userId: String,
        profile: UserProfile,
        holdings: List<PortfolioHolding>,
        totalValue: Double,
        totalCost: Double,
        returnPercent: Double
    ): Result<Unit> {
        val code = profile.shareCode
        if (!SHARE_CODE_REGEX.matches(code)) return Result.success(Unit)
        val path = "sharedPortfolios/$code"
        return try {
            val uid = requireUserId(userId)
            val validHoldings = holdings
                .filter { it.symbol.isNotBlank() && it.shares > 0.0 && it.avgCost > 0.0 }
                .take(30)

            val safeTotalValue = totalValue.coerceIn(0.0, 100_000_000_000_000.0)
            val safeTotalCost = totalCost.coerceIn(0.0, 100_000_000_000_000.0)
            val safeReturnPct = returnPercent.coerceIn(-100.0, 100_000.0)

            val symbols = validHoldings.map { it.symbol.take(12) }
            val names = validHoldings.map { it.companyName.ifBlank { it.symbol }.take(80) }
            val sharesList = validHoldings.map { it.shares.coerceIn(0.0001, 100_000_000.0) }
            val avgCostsList = validHoldings.map { it.avgCost.coerceIn(0.0001, 100_000_000.0) }

            val docRef = db.collection("sharedPortfolios").document(code)
            val existingSnap = docRef.get().await()

            if (existingSnap.exists()) {
                val updatePayload = buildMap<String, Any> {
                    put("displayName", profile.displayName.ifBlank { "투자자" }.take(50))
                    profile.photoUrl?.takeIf { it.isNotBlank() }?.let { put("photoUrl", it.take(500)) }
                    put("portfolioPublic", profile.portfolioPublic)
                    put("holdingSymbols", symbols)
                    put("holdingNames", names)
                    put("holdingShares", sharesList)
                    put("holdingAvgCosts", avgCostsList)
                    put("lastTotalValue", safeTotalValue)
                    put("lastTotalCost", safeTotalCost)
                    put("lastReturnPercent", safeReturnPct)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = buildMap<String, Any> {
                    put("ownerId", uid)
                    put("shareCode", code)
                    put("displayName", profile.displayName.ifBlank { "투자자" }.take(50))
                    profile.photoUrl?.takeIf { it.isNotBlank() }?.let { put("photoUrl", it.take(500)) }
                    put("portfolioPublic", profile.portfolioPublic)
                    put("holdingSymbols", symbols)
                    put("holdingNames", names)
                    put("holdingShares", sharesList)
                    put("holdingAvgCosts", avgCostsList)
                    put("lastTotalValue", safeTotalValue)
                    put("lastTotalCost", safeTotalCost)
                    put("lastReturnPercent", safeReturnPct)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addFriendByShareCode(
        userId: String,
        myShareCode: String,
        rawCode: String
    ): Result<String> {
        val code = rawCode.trim().uppercase()
        val lookupPath = "sharedPortfolios/$code"
        return try {
            val uid = requireUserId(userId)
            if (!SHARE_CODE_REGEX.matches(code)) {
                return Result.failure(IllegalArgumentException("초대 코드는 6~12자리 영문 대문자와 숫자여야 합니다."))
            }
            if (code == myShareCode) {
                return Result.failure(IllegalArgumentException("본인의 초대 코드는 추가할 수 없습니다."))
            }

            val sharedSnap = try {
                db.collection("sharedPortfolios").document(code).get().await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    return Result.failure(IllegalStateException("친구가 포트폴리오를 비공개로 설정했습니다."))
                }
                throw e
            }

            if (!sharedSnap.exists()) {
                return Result.failure(IllegalArgumentException("초대 코드($code)에 해당하는 친구를 찾을 수 없습니다."))
            }

            val friendPortfolio = sharedSnap.toObject(
                SharedPortfolio::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("친구 포트폴리오를 불러오지 못했습니다."))

            val linkRef = db.collection("users").document(uid)
                .collection("friendLinks").document(code)
            val existingLink = linkRef.get().await()
            val nickname = friendPortfolio.displayName.ifBlank { code }.take(50)

            if (existingLink.exists()) {
                linkRef.update(
                    mapOf(
                        "nickname" to nickname,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                linkRef.set(
                    mapOf(
                        "shareCode" to code,
                        "friendOwnerId" to friendPortfolio.ownerId,
                        "nickname" to nickname,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(nickname)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, lookupPath)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(userId: String, shareCode: String): Result<Unit> {
        val code = shareCode.trim().uppercase()
        val path = "users/$userId/friendLinks/$code"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("friendLinks").document(code)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun checkIsAdmin(userId: String): Boolean {
        val user = auth.currentUser ?: return false
        if (user.uid != userId) return false
        if (user.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified) {
            return true
        }
        return try {
            db.collection("admins").document(userId).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    fun observeAnnouncements(): Flow<List<Announcement>> = flow {
        val path = "announcements"
        emitAll(
            db.collection("announcements")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Announcement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Announcement> { it.pinned }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                            .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun createAnnouncement(
        userId: String,
        rawAuthorName: String,
        rawTitle: String,
        rawContent: String,
        category: AnnouncementCategory,
        pinned: Boolean
    ): Result<Unit> {
        val docId = generateAnnouncementId()
        val path = "announcements/$docId"
        return try {
            val uid = requireUserId(userId)
            val title = rawTitle.trim()
            val content = rawContent.trim()
            require(title.isNotBlank() && title.length <= 100) { "공지 제목은 1~100자로 입력해 주세요." }
            require(content.isNotBlank() && content.length <= 2000) { "공지 내용은 1~2000자로 입력해 주세요." }
            val authorName = rawAuthorName.trim().ifBlank { "관리자" }.take(50)

            val payload = mapOf(
                "title" to title,
                "content" to content,
                "category" to category.code,
                "pinned" to pinned,
                "published" to true,
                "authorId" to uid,
                "authorName" to authorName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("announcements").document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAnnouncement(
        userId: String,
        announcementId: String,
        rawTitle: String,
        rawContent: String,
        category: AnnouncementCategory,
        pinned: Boolean
    ): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireUserId(userId)
            val title = rawTitle.trim()
            val content = rawContent.trim()
            require(announcementId.isNotBlank()) { "수정할 공지 ID가 없습니다." }
            require(title.isNotBlank() && title.length <= 100) { "공지 제목은 1~100자로 입력해 주세요." }
            require(content.isNotBlank() && content.length <= 2000) { "공지 내용은 1~2000자로 입력해 주세요." }

            db.collection("announcements").document(announcementId).update(
                mapOf(
                    "title" to title,
                    "content" to content,
                    "category" to category.code,
                    "pinned" to pinned,
                    "published" to true,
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

    suspend fun toggleAnnouncementPinned(
        userId: String,
        announcementId: String,
        pinned: Boolean
    ): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireUserId(userId)
            require(announcementId.isNotBlank()) { "공지 ID가 없습니다." }
            db.collection("announcements").document(announcementId).update(
                mapOf(
                    "pinned" to pinned,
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

    suspend fun deleteAnnouncement(userId: String, announcementId: String): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireUserId(userId)
            require(announcementId.isNotBlank()) { "삭제할 공지 ID가 없습니다." }
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun generateShareCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return buildString {
            append("SP")
            repeat(6) {
                append(chars[random.nextInt(chars.length)])
            }
        }
    }

    private fun generateAnnouncementId(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val random = SecureRandom()
        val suffix = buildString {
            repeat(6) { append(chars[random.nextInt(chars.length)]) }
        }
        return "notice_${System.currentTimeMillis()}_$suffix"
    }

    private companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "wldms5515@gmail.com"
        val SHARE_CODE_REGEX = Regex("^[A-Z0-9]{6,12}$")
        val SYMBOL_REGEX = Regex("^[A-Z0-9.\\-\\^]+$")
    }
}
