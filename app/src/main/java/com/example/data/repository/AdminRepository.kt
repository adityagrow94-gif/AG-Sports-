package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AdminMember
import com.example.data.model.AdminPermission
import com.example.data.model.AdminSession
import com.example.data.model.AppSettings
import com.example.data.model.ArenaMatch
import com.example.data.model.AuditLog
import com.example.data.model.MatchResult
import com.example.data.model.MatchStatus
import com.example.data.model.NotificationType
import com.example.data.model.PrivateMatchDetails
import com.example.data.model.Registration
import com.example.data.model.ReportStatus
import com.example.data.model.SupportReport
import com.example.data.model.Tournament
import com.example.data.model.TournamentMode
import com.example.data.model.TournamentStatus
import com.example.data.model.UserProfile
import com.example.data.remote.BOOTSTRAPPED_OWNER_EMAIL
import com.example.data.remote.OperationType
import com.example.data.remote.friendlyFirestoreErrorMessage
import com.example.data.remote.handleFirestoreError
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

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    fun isCurrentUserBootstrappedOwner(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email == BOOTSTRAPPED_OWNER_EMAIL
    }

    fun observeAdminSession(uid: String): Flow<AdminSession> = flow {
        if (uid.isBlank()) {
            emit(AdminSession())
            return@flow
        }
        val isOwner = isCurrentUserBootstrappedOwner()
        emitAll(
            db.collection("admins").document(uid)
                .snapshots()
                .map { snap ->
                    val member = snap.toObject(AdminMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    val activeAdmin = isOwner || (member != null && member.status == "ACTIVE")
                    AdminSession(
                        isOwner = isOwner,
                        isAdmin = activeAdmin,
                        member = member
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (isOwner) {
                        emit(AdminSession(isOwner = true, isAdmin = true, member = null))
                    } else {
                        emit(AdminSession())
                    }
                }
        )
    }

    suspend fun bootstrapOwnerAdminIfNeeded(): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        if (!isCurrentUserBootstrappedOwner()) return Result.success(Unit)
        val docRef = db.collection("admins").document(user.uid)
        return try {
            if (!docRef.get().await().exists()) {
                docRef.set(
                    mapOf(
                        "uid" to user.uid,
                        "email" to (user.email ?: BOOTSTRAPPED_OWNER_EMAIL),
                        "displayName" to (user.displayName?.ifBlank { "Arena Owner" } ?: "Arena Owner"),
                        "role" to "OWNER",
                        "status" to "ACTIVE",
                        "permissions" to AdminPermission.entries.map { it.name },
                        "addedBy" to user.uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val settingsRef = db.collection("app_settings").document("global")
            if (!settingsRef.get().await().exists()) {
                settingsRef.set(
                    mapOf(
                        "pointsPerKill" to 1L,
                        "placementPoints" to AppSettings.defaultPlacementPoints(),
                        "tieBreakerOrder" to "WINS_THEN_KILLS",
                        "allowTeamCreation" to true,
                        "supportEmail" to "support@ffarena.gg",
                        "updatedBy" to user.uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    private suspend fun recordAuditLog(action: String, targetType: String, targetId: String, details: String) {
        val user = auth.currentUser ?: return
        val role = if (isCurrentUserBootstrappedOwner()) "OWNER" else "ADMIN"
        try {
            db.collection("audit_logs").document().set(
                mapOf(
                    "actorId" to user.uid,
                    "actorEmail" to (user.email ?: "admin@ffarena.gg"),
                    "actorRole" to role,
                    "action" to action.take(80),
                    "targetType" to targetType.take(40),
                    "targetId" to targetId.take(128),
                    "details" to details.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Non-blocking audit log write
        }
    }

    // --- ADMIN STREAMS ---

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "users")
                    }
                    throw error
                }
        )
    }

    fun observeAllRegistrations(): Flow<List<Registration>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("registrations").snapshots()
                .map { snap ->
                    snap.toObjects(Registration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "registrations")
                    }
                    throw error
                }
        )
    }

    fun observeAllReports(): Flow<List<SupportReport>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reports").snapshots()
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

    fun observeAllAdmins(): Flow<List<AdminMember>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("admins").snapshots()
                .map { snap ->
                    snap.toObjects(AdminMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.role == "OWNER" }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "admins")
                    }
                    throw error
                }
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("audit_logs").snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "audit_logs")
                    }
                    throw error
                }
        )
    }

    fun observeAllResults(): Flow<List<MatchResult>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("results").snapshots()
                .map { snap ->
                    snap.toObjects(MatchResult::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "results")
                    }
                    throw error
                }
        )
    }

    fun observeAllPrivateMatchDetails(): Flow<List<PrivateMatchDetails>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("private_match_details").snapshots()
                .map { snap ->
                    snap.toObjects(PrivateMatchDetails::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "private_match_details")
                    }
                    throw error
                }
        )
    }

    // --- TOURNAMENT MANAGEMENT ---

    suspend fun createTournament(
        name: String,
        description: String,
        mode: TournamentMode,
        map: String,
        matchDate: String,
        matchTime: String,
        registrationStart: String,
        registrationEnd: String,
        totalSlots: Long,
        rules: String,
        prizePool: String,
        bannerKey: String,
        bannerUrl: String?,
        featured: Boolean,
        status: TournamentStatus
    ): Result<String> {
        val uid = requireUserId()
        val docRef = db.collection("tournaments").document()
        return try {
            require(name.trim().length in 3..80) { "Tournament name must be 3 to 80 characters." }
            require(totalSlots in 2L..100L) { "Total slots must be between 2 and 100." }

            val payload = mapOf(
                "name" to name.trim(),
                "description" to description.trim().take(1000),
                "bannerUrl" to bannerUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500),
                "bannerKey" to bannerKey.ifBlank { "hero" },
                "mode" to mode.name,
                "map" to map.trim().uppercase(),
                "matchDate" to matchDate.trim(),
                "matchTime" to matchTime.trim(),
                "registrationStart" to registrationStart.trim(),
                "registrationEnd" to registrationEnd.trim(),
                "totalSlots" to totalSlots,
                "registeredSlots" to 0L,
                "rules" to rules.trim().take(2000),
                "status" to status.name,
                "featured" to featured,
                "prizePool" to prizePool.trim().take(60),
                "visibility" to "PUBLIC",
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            recordAuditLog("CREATE_TOURNAMENT", "TOURNAMENT", docRef.id, "Created ${name.trim()} (${mode.name})")
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun updateTournamentStatus(tournamentId: String, status: TournamentStatus): Result<Unit> {
        requireUserId()
        val docRef = db.collection("tournaments").document(tournamentId)
        return try {
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog("UPDATE_TOURNAMENT_STATUS", "TOURNAMENT", tournamentId, "Set status to ${status.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun updateTournamentDetails(
        tournamentId: String,
        name: String,
        description: String,
        map: String,
        matchDate: String,
        matchTime: String,
        totalSlots: Long,
        prizePool: String,
        rules: String,
        featured: Boolean
    ): Result<Unit> {
        requireUserId()
        val docRef = db.collection("tournaments").document(tournamentId)
        return try {
            require(name.trim().length in 3..80) { "Tournament name must be 3 to 80 characters." }
            require(totalSlots in 2L..100L) { "Total slots must be between 2 and 100." }
            docRef.update(
                mapOf(
                    "name" to name.trim(),
                    "description" to description.trim().take(1000),
                    "map" to map.trim().uppercase(),
                    "matchDate" to matchDate.trim(),
                    "matchTime" to matchTime.trim(),
                    "totalSlots" to totalSlots,
                    "prizePool" to prizePool.trim().take(60),
                    "rules" to rules.trim().take(2000),
                    "featured" to featured,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog("EDIT_TOURNAMENT", "TOURNAMENT", tournamentId, "Updated $name")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun deleteTournament(tournamentId: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("tournaments").document(tournamentId)
        return try {
            docRef.delete().await()
            recordAuditLog("DELETE_TOURNAMENT", "TOURNAMENT", tournamentId, "Deleted tournament $tournamentId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    // --- REGISTRATION & PLAYER MANAGEMENT ---

    suspend fun updateRegistrationStatus(registration: Registration, newStatus: String): Result<Unit> {
        requireUserId()
        val regRef = db.collection("registrations").document(registration.id)
        val tourRef = db.collection("tournaments").document(registration.tournamentId)
        return try {
            db.runTransaction { tx ->
                val regSnap = tx.get(regRef)
                val prevStatus = regSnap.getString("status") ?: "CONFIRMED"
                val tourSnap = tx.get(tourRef)
                val currentSlots = tourSnap.getLong("registeredSlots") ?: 0L
                val totalSlots = tourSnap.getLong("totalSlots") ?: 0L

                val nextSlots = when {
                    prevStatus == "CONFIRMED" && newStatus != "CONFIRMED" -> (currentSlots - 1L).coerceAtLeast(0L)
                    prevStatus != "CONFIRMED" && newStatus == "CONFIRMED" -> {
                        check(currentSlots < totalSlots) { "No available slots left in tournament." }
                        currentSlots + 1L
                    }
                    else -> currentSlots
                }

                tx.update(
                    regRef,
                    mapOf(
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (tourSnap.exists() && nextSlots != currentSlots) {
                    tx.update(
                        tourRef,
                        mapOf(
                            "registeredSlots" to nextSlots,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            recordAuditLog("UPDATE_REGISTRATION", "REGISTRATION", registration.id, "Set status to $newStatus")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, regRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun updateUserAccountStatus(userId: String, newStatus: String): Result<Unit> {
        requireUserId()
        val userRef = db.collection("users").document(userId)
        return try {
            userRef.update(
                mapOf(
                    "accountStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog("UPDATE_PLAYER_STATUS", "USER", userId, "Set accountStatus to $newStatus")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun updatePlayerBadges(userId: String, badges: List<String>): Result<Unit> {
        requireUserId()
        val userRef = db.collection("users").document(userId)
        val publicRef = db.collection("player_public").document(userId)
        val cleanBadges = badges.map { it.trim().take(32) }.filter { it.isNotBlank() }.distinct().take(20)
        return try {
            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "badges" to cleanBadges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (publicRef.get().await().exists()) {
                batch.update(
                    publicRef,
                    mapOf(
                        "badges" to cleanBadges,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            recordAuditLog("UPDATE_PLAYER_BADGES", "USER", userId, "Updated badges: ${cleanBadges.joinToString(", ")}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun disbandTeamAsAdmin(teamId: String): Result<Unit> {
        requireUserId()
        val teamRef = db.collection("teams").document(teamId)
        return try {
            teamRef.delete().await()
            recordAuditLog("ADMIN_DISBAND_TEAM", "TEAM", teamId, "Admin disbanded team $teamId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, teamRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    // --- MATCH & PRIVATE ROOM MANAGEMENT ---

    suspend fun createMatch(
        tournament: Tournament,
        title: String,
        matchDate: String,
        matchTime: String,
        roomReleaseTime: String,
        participantUids: List<String>
    ): Result<String> {
        val uid = requireUserId()
        val docRef = db.collection("matches").document()
        return try {
            require(title.trim().length in 2..80) { "Match title must be 2 to 80 characters." }
            docRef.set(
                mapOf(
                    "tournamentId" to tournament.id,
                    "tournamentName" to tournament.name,
                    "title" to title.trim(),
                    "mode" to tournament.mode,
                    "map" to tournament.map,
                    "matchDate" to matchDate.trim(),
                    "matchTime" to matchTime.trim(),
                    "roomReleaseTime" to roomReleaseTime.trim(),
                    "roomReleased" to false,
                    "participantUids" to participantUids.distinct().take(100),
                    "status" to "SCHEDULED",
                    "visibility" to "PUBLIC",
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog("CREATE_MATCH", "MATCH", docRef.id, "Created $title for ${tournament.name}")
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun updateMatchStatus(matchId: String, status: MatchStatus): Result<Unit> {
        requireUserId()
        val docRef = db.collection("matches").document(matchId)
        return try {
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog("UPDATE_MATCH_STATUS", "MATCH", matchId, "Updated match status to ${status.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun deleteMatch(matchId: String): Result<Unit> {
        requireUserId()
        val matchRef = db.collection("matches").document(matchId)
        return try {
            matchRef.delete().await()
            recordAuditLog("DELETE_MATCH", "MATCH", matchId, "Deleted match $matchId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, matchRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun saveRoomDetails(
        match: ArenaMatch,
        roomId: String,
        roomPassword: String,
        released: Boolean,
        eligibleUids: List<String>
    ): Result<Unit> {
        val uid = requireUserId()
        val matchRef = db.collection("matches").document(match.id)
        val privateRef = db.collection("private_match_details").document(match.id)
        return try {
            require(roomId.trim().length in 1..64) { "Room ID must be 1 to 64 characters." }
            require(roomPassword.trim().length in 1..64) { "Room Password must be 1 to 64 characters." }
            val cleanEligible = eligibleUids.distinct().take(100)

            val existing = privateRef.get().await()
            val batch = db.batch()
            if (existing.exists()) {
                batch.update(
                    privateRef,
                    mapOf(
                        "roomId" to roomId.trim(),
                        "roomPassword" to roomPassword.trim(),
                        "released" to released,
                        "eligibleUids" to cleanEligible,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    privateRef,
                    mapOf(
                        "matchId" to match.id,
                        "tournamentId" to match.tournamentId,
                        "roomId" to roomId.trim(),
                        "roomPassword" to roomPassword.trim(),
                        "released" to released,
                        "eligibleUids" to cleanEligible,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                matchRef,
                mapOf(
                    "roomReleased" to released,
                    "participantUids" to cleanEligible,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            if (released) {
                for (targetUid in cleanEligible) {
                    sendNotification(
                        title = "Room Details Released",
                        body = "Room credentials are now live for ${match.title} (${match.tournamentName}). Check My Matches!",
                        type = NotificationType.ROOM_RELEASED,
                        targetUserId = targetUid,
                        relatedId = match.id
                    )
                }
            }
            recordAuditLog("SAVE_ROOM_DETAILS", "MATCH", match.id, "Released=$released for ${cleanEligible.size} players")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, privateRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    // --- RESULT & LEADERBOARD ENGINE ---

    suspend fun publishMatchResult(
        match: ArenaMatch,
        participantId: String,
        participantName: String,
        participantType: String,
        placement: Int,
        kills: Int,
        settings: AppSettings,
        publishImmediately: Boolean
    ): Result<Unit> {
        val uid = requireUserId()
        val resultId = "${match.id}_${participantId}"
        val resultRef = db.collection("results").document(resultId)
        return try {
            require(placement in 1..100) { "Placement must be between 1 and 100." }
            require(kills in 0..100) { "Kills must be between 0 and 100." }
            val placementPts = settings.calculatePlacementPoints(placement)
            val killPts = kills.toLong() * settings.pointsPerKill
            val totalPts = placementPts + killPts
            val isWin = placement == 1

            val existingResult = resultRef.get().await()
            if (existingResult.exists()) {
                resultRef.update(
                    mapOf(
                        "placement" to placement.toLong(),
                        "kills" to kills.toLong(),
                        "placementPoints" to placementPts,
                        "killPoints" to killPts,
                        "totalPoints" to totalPts,
                        "published" to publishImmediately,
                        "visibility" to if (publishImmediately) "PUBLIC" else "ADMIN_ONLY",
                        "publishedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                resultRef.set(
                    mapOf(
                        "tournamentId" to match.tournamentId,
                        "tournamentName" to match.tournamentName,
                        "matchId" to match.id,
                        "matchTitle" to match.title,
                        "participantId" to participantId,
                        "participantName" to participantName.take(80),
                        "participantType" to participantType,
                        "mode" to match.mode,
                        "placement" to placement.toLong(),
                        "kills" to kills.toLong(),
                        "placementPoints" to placementPts,
                        "killPoints" to killPts,
                        "totalPoints" to totalPts,
                        "published" to publishImmediately,
                        "visibility" to if (publishImmediately) "PUBLIC" else "ADMIN_ONLY",
                        "publishedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (publishImmediately) {
                recalculateLeaderboardForParticipant(
                    participantId = participantId,
                    participantName = participantName,
                    participantType = participantType,
                    tournamentId = match.tournamentId
                )
                sendNotification(
                    title = "Results Published",
                    body = "Official results for ${match.title} (${match.tournamentName}) are now live!",
                    type = NotificationType.RESULTS_PUBLISHED,
                    targetUserId = "ALL",
                    relatedId = match.tournamentId
                )
            }
            recordAuditLog(
                if (publishImmediately) "PUBLISH_RESULT" else "SAVE_DRAFT_RESULT",
                "RESULT",
                resultId,
                "$participantName #$placement ($kills kills, $totalPts pts, win=$isWin)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, resultRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    private suspend fun recalculateLeaderboardForParticipant(
        participantId: String,
        participantName: String,
        participantType: String,
        tournamentId: String
    ) {
        // Aggregate all published results for this participant to keep totals 100% consistent and idempotent!
        val allPublished = db.collection("results")
            .whereEqualTo("visibility", "PUBLIC")
            .whereEqualTo("participantId", participantId)
            .get()
            .await()
            .toObjects(MatchResult::class.java)

        val totalMatches = allPublished.size.toLong()
        val totalPlacementPts = allPublished.sumOf { it.placementPoints }
        val totalKillPts = allPublished.sumOf { it.killPoints }
        val totalPoints = allPublished.sumOf { it.totalPoints }
        val totalWins = allPublished.count { it.placement == 1L }.toLong()
        val bestPlacement = allPublished.minOfOrNull { it.placement } ?: 100L

        val globalEntryId = "${participantType}_$participantId"
        upsertLeaderboardDoc(
            entryId = globalEntryId,
            scope = participantType,
            tournamentId = "",
            entityId = participantId,
            entityName = participantName,
            matchesPlayed = totalMatches,
            placementPoints = totalPlacementPts,
            killPoints = totalKillPts,
            totalPoints = totalPoints,
            wins = totalWins,
            bestPlacement = bestPlacement
        )

        val tourResults = allPublished.filter { it.tournamentId == tournamentId }
        if (tourResults.isNotEmpty()) {
            val tourEntryId = "TOURNAMENT_${tournamentId}_$participantId"
            upsertLeaderboardDoc(
                entryId = tourEntryId,
                scope = "TOURNAMENT",
                tournamentId = tournamentId,
                entityId = participantId,
                entityName = participantName,
                matchesPlayed = tourResults.size.toLong(),
                placementPoints = tourResults.sumOf { it.placementPoints },
                killPoints = tourResults.sumOf { it.killPoints },
                totalPoints = tourResults.sumOf { it.totalPoints },
                wins = tourResults.count { it.placement == 1L }.toLong(),
                bestPlacement = tourResults.minOfOrNull { it.placement } ?: 100L
            )
        }

        if (participantType == "PLAYER") {
            val userRef = db.collection("users").document(participantId)
            val publicRef = db.collection("player_public").document(participantId)
            if (userRef.get().await().exists()) {
                userRef.update(
                    mapOf(
                        "totalPoints" to totalPoints,
                        "wins" to totalWins,
                        "totalParticipations" to totalMatches,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (publicRef.get().await().exists()) {
                publicRef.update(
                    mapOf(
                        "totalPoints" to totalPoints,
                        "wins" to totalWins,
                        "totalParticipations" to totalMatches,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    private suspend fun upsertLeaderboardDoc(
        entryId: String,
        scope: String,
        tournamentId: String,
        entityId: String,
        entityName: String,
        matchesPlayed: Long,
        placementPoints: Long,
        killPoints: Long,
        totalPoints: Long,
        wins: Long,
        bestPlacement: Long
    ) {
        val docRef = db.collection("leaderboards").document(entryId)
        val snap = docRef.get().await()
        if (snap.exists()) {
            docRef.update(
                mapOf(
                    "entityName" to entityName.take(80),
                    "matchesPlayed" to matchesPlayed,
                    "placementPoints" to placementPoints,
                    "killPoints" to killPoints,
                    "totalPoints" to totalPoints,
                    "wins" to wins,
                    "bestPlacement" to bestPlacement,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "scope" to scope,
                    "tournamentId" to tournamentId,
                    "entityId" to entityId,
                    "entityName" to entityName.take(80),
                    "matchesPlayed" to matchesPlayed,
                    "placementPoints" to placementPoints,
                    "killPoints" to killPoints,
                    "totalPoints" to totalPoints,
                    "wins" to wins,
                    "bestPlacement" to bestPlacement,
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    // --- NOTIFICATIONS & REPORTS ---

    suspend fun sendNotification(
        title: String,
        body: String,
        type: NotificationType,
        targetUserId: String = "ALL",
        relatedId: String? = null
    ): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("notifications").document()
        return try {
            require(title.trim().length in 1..100) { "Title must be 1 to 100 characters." }
            require(body.trim().length in 1..500) { "Message must be 1 to 500 characters." }
            val scope = if (targetUserId == "ALL") "ALL" else "USER"
            val payload = mapOf(
                "title" to title.trim(),
                "body" to body.trim(),
                "type" to type.name,
                "targetScope" to scope,
                "targetUserId" to targetUserId,
                "relatedId" to relatedId?.takeIf { it.isNotBlank() }?.take(128),
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            recordAuditLog("SEND_NOTIFICATION", "NOTIFICATION", docRef.id, "Sent ${type.name} to $targetUserId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun replyToReport(reportId: String, status: ReportStatus, adminReply: String): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("reports").document(reportId)
        return try {
            val payload = mutableMapOf<String, Any>(
                "status" to status.name,
                "handledBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (adminReply.isNotBlank()) {
                payload["adminReply"] = adminReply.trim().take(1000)
            }
            docRef.update(payload).await()
            recordAuditLog("UPDATE_REPORT", "REPORT", reportId, "Status=${status.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    // --- OWNER-ONLY ADMIN & SETTINGS MANAGEMENT ---

    suspend fun addOrUpdateAdmin(
        targetUid: String,
        email: String,
        displayName: String,
        permissions: List<AdminPermission>,
        status: String = "ACTIVE"
    ): Result<Unit> {
        val ownerUid = requireUserId()
        val docRef = db.collection("admins").document(targetUid.trim())
        return try {
            require(targetUid.isNotBlank()) { "Target User UID is required." }
            require(email.trim().length in 3..120) { "Valid email is required." }
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "email" to email.trim(),
                        "displayName" to displayName.trim().ifBlank { "Admin" },
                        "status" to status,
                        "permissions" to permissions.map { it.name },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "uid" to targetUid.trim(),
                        "email" to email.trim(),
                        "displayName" to displayName.trim().ifBlank { "Admin" },
                        "role" to "ADMIN",
                        "status" to status,
                        "permissions" to permissions.map { it.name },
                        "addedBy" to ownerUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            recordAuditLog("UPSERT_ADMIN", "ADMIN", targetUid.trim(), "Status=$status, Perms=${permissions.size}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun removeAdditionalAdmin(targetUid: String): Result<Unit> {
        val ownerUid = requireUserId()
        val docRef = db.collection("admins").document(targetUid)
        return try {
            check(targetUid != ownerUid) { "Owner cannot remove themselves." }
            docRef.delete().await()
            recordAuditLog("REMOVE_ADMIN", "ADMIN", targetUid, "Removed admin $targetUid")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun saveAppSettings(
        pointsPerKill: Long,
        placementPoints: Map<String, Long>,
        tieBreakerOrder: String,
        allowTeamCreation: Boolean,
        supportEmail: String
    ): Result<Unit> {
        val ownerUid = requireUserId()
        val docRef = db.collection("app_settings").document("global")
        return try {
            require(pointsPerKill in 0L..100L) { "Points per kill must be 0 to 100." }
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "pointsPerKill" to pointsPerKill,
                        "placementPoints" to placementPoints,
                        "tieBreakerOrder" to tieBreakerOrder,
                        "allowTeamCreation" to allowTeamCreation,
                        "supportEmail" to supportEmail.trim(),
                        "updatedBy" to ownerUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "pointsPerKill" to pointsPerKill,
                        "placementPoints" to placementPoints,
                        "tieBreakerOrder" to tieBreakerOrder,
                        "allowTeamCreation" to allowTeamCreation,
                        "supportEmail" to supportEmail.trim(),
                        "updatedBy" to ownerUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            recordAuditLog("UPDATE_SETTINGS", "APP_SETTINGS", "global", "KillPts=$pointsPerKill, Teams=$allowTeamCreation")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }
}
