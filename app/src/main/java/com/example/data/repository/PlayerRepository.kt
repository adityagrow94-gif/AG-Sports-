package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ArenaNotification
import com.example.data.model.PlayerPublic
import com.example.data.model.ReportCategory
import com.example.data.model.SupportReport
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.friendlyFirestoreErrorMessage
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PlayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val userRef = db.collection("users").document(uid)
        val publicRef = db.collection("player_public").document(uid)
        return try {
            val snap = userRef.get().await()
            val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Arena Player"
            val email = user.email?.takeIf { it.isNotBlank() } ?: "$uid@ffarena.gg"
            val photoUrl = user.photoUrl?.toString()
            if (!snap.exists()) {
                val userPayload = mapOf(
                    "userId" to uid,
                    "fullName" to displayName.take(80),
                    "email" to email.take(120),
                    "photoUrl" to photoUrl,
                    "freeFireUid" to "",
                    "nickname" to displayName.take(40),
                    "accountStatus" to "ACTIVE",
                    "totalParticipations" to 0L,
                    "totalPoints" to 0L,
                    "wins" to 0L,
                    "badges" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                val publicPayload = mapOf(
                    "userId" to uid,
                    "nickname" to displayName.take(40),
                    "freeFireUid" to "",
                    "photoUrl" to photoUrl,
                    "totalPoints" to 0L,
                    "wins" to 0L,
                    "totalParticipations" to 0L,
                    "badges" to emptyList<String>(),
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                val batch = db.batch()
                batch.set(userRef, userPayload)
                batch.set(publicRef, publicPayload)
                batch.commit().await()
            } else if (!publicRef.get().await().exists()) {
                val existingProfile = snap.toObject(UserProfile::class.java)
                val publicPayload = mapOf(
                    "userId" to uid,
                    "nickname" to (existingProfile?.nickname?.ifBlank { displayName } ?: displayName).take(40),
                    "freeFireUid" to (existingProfile?.freeFireUid ?: ""),
                    "photoUrl" to (existingProfile?.photoUrl ?: photoUrl),
                    "totalPoints" to (existingProfile?.totalPoints ?: 0L),
                    "wins" to (existingProfile?.wins ?: 0L),
                    "totalParticipations" to (existingProfile?.totalParticipations ?: 0L),
                    "badges" to (existingProfile?.badges ?: emptyList<String>()),
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                publicRef.set(publicPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePublicPlayers(): Flow<List<PlayerPublic>> = flow {
        val uid = requireUserId()
        val path = "player_public"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlayerPublic::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.totalPoints }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateProfile(
        uid: String,
        fullName: String,
        nickname: String,
        freeFireUid: String,
        photoUrl: String?
    ): Result<Unit> {
        val userPath = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Cannot update another player's profile." }
            require(fullName.trim().length in 1..80) { "Full name must be 1 to 80 characters." }
            require(nickname.trim().length in 1..40) { "In-game nickname must be 1 to 40 characters." }
            require(freeFireUid.trim().length <= 30) { "Free Fire UID must be at most 30 characters." }

            val userUpdates = mutableMapOf<String, Any>(
                "fullName" to fullName.trim(),
                "nickname" to nickname.trim(),
                "freeFireUid" to freeFireUid.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!photoUrl.isNullOrBlank()) {
                userUpdates["photoUrl"] = photoUrl.trim().take(500)
            }

            val publicUpdates = mutableMapOf<String, Any>(
                "nickname" to nickname.trim(),
                "freeFireUid" to freeFireUid.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!photoUrl.isNullOrBlank()) {
                publicUpdates["photoUrl"] = photoUrl.trim().take(500)
            }

            val batch = db.batch()
            batch.update(db.collection("users").document(uid), userUpdates)
            batch.update(db.collection("player_public").document(uid), publicUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userPath)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    fun observeNotifications(uid: String): Flow<List<ArenaNotification>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val broadcastFlow = db.collection("notifications")
            .whereEqualTo("targetUserId", "ALL")
            .snapshots()
            .map { it.toObjects(ArenaNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

        val directFlow = db.collection("notifications")
            .whereEqualTo("targetUserId", uid)
            .snapshots()
            .map { it.toObjects(ArenaNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

        emitAll(
            combine(broadcastFlow, directFlow) { allList, userList ->
                (allList + userList)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }.catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "notifications")
                }
                throw error
            }
        )
    }

    fun observeReadNotificationIds(uid: String): Flow<Set<String>> = flow {
        if (uid.isBlank()) {
            emit(emptySet())
            return@flow
        }
        emitAll(
            db.collection("users").document(uid).collection("read_notifications")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "users/$uid/read_notifications")
                    }
                    throw error
                }
        )
    }

    suspend fun markNotificationRead(uid: String, notificationId: String): Result<Unit> {
        val path = "users/$uid/read_notifications/$notificationId"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            require(notificationId.isNotBlank())
            db.document(path).set(
                mapOf(
                    "notificationId" to notificationId,
                    "readAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    fun observeUserReports(uid: String): Flow<List<SupportReport>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("reports")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "reports")
                    }
                    throw error
                }
        )
    }

    suspend fun submitReport(
        uid: String,
        userName: String,
        category: ReportCategory,
        subject: String,
        description: String,
        relatedId: String? = null
    ): Result<Unit> {
        val docRef = db.collection("reports").document()
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            require(subject.trim().length in 3..100) { "Subject must be 3 to 100 characters." }
            require(description.trim().length in 5..1000) { "Description must be 5 to 1000 characters." }

            val payload = mapOf(
                "userId" to uid,
                "userName" to userName.ifBlank { "Player" }.take(80),
                "category" to category.name,
                "subject" to subject.trim(),
                "description" to description.trim(),
                "relatedId" to relatedId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }
}
