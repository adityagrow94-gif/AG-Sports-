package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AppSettings
import com.example.data.model.ArenaMatch
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MatchResult
import com.example.data.model.PlayerPublic
import com.example.data.model.PrivateMatchDetails
import com.example.data.model.Registration
import com.example.data.model.Team
import com.example.data.model.TeamInvitation
import com.example.data.model.Tournament
import com.example.data.model.TournamentMode
import com.example.data.model.UserProfile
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

class TournamentRepository(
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

    fun observeTournaments(): Flow<List<Tournament>> = flow {
        val uid = requireUserId()
        val path = "tournaments"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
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

    fun observeMyRegistrations(uid: String): Flow<List<Registration>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "registrations"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Registration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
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

    suspend fun registerSolo(tournament: Tournament, profile: UserProfile): Result<Unit> {
        val uid = requireUserId()
        val regId = "${tournament.id}_$uid"
        val tourRef = db.collection("tournaments").document(tournament.id)
        val regRef = db.collection("registrations").document(regId)
        return try {
            require(profile.accountStatus == "ACTIVE") { "Your account is currently suspended." }
            require(tournament.parsedMode == TournamentMode.SOLO) { "This tournament requires a team." }

            db.runTransaction { tx ->
                val tourSnap = tx.get(tourRef)
                val currentStatus = tourSnap.getString("status") ?: "UPCOMING"
                val totalSlots = tourSnap.getLong("totalSlots") ?: 0L
                val registeredSlots = tourSnap.getLong("registeredSlots") ?: 0L
                check(currentStatus == "REGISTRATION_OPEN") { "Registration is not open for this tournament." }
                check(registeredSlots < totalSlots) { "All tournament slots are full." }

                val existingReg = tx.get(regRef)
                if (existingReg.exists()) {
                    val prevStatus = existingReg.getString("status") ?: ""
                    check(prevStatus != "CONFIRMED") { "You are already registered for this tournament." }
                    check(prevStatus != "REJECTED") { "Your registration was rejected by an admin." }
                    tx.update(
                        regRef,
                        mapOf(
                            "status" to "CONFIRMED",
                            "memberUids" to listOf(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        regRef,
                        mapOf(
                            "tournamentId" to tournament.id,
                            "tournamentName" to tournament.name,
                            "mode" to tournament.mode,
                            "userId" to uid,
                            "playerName" to profile.nickname.ifBlank { profile.fullName },
                            "memberUids" to listOf(uid),
                            "status" to "CONFIRMED",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    tourRef,
                    mapOf(
                        "registeredSlots" to (registeredSlots + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            sendPersonalNotification(
                uid = uid,
                title = "Registration Confirmed",
                body = "You are locked in for ${tournament.name} (${tournament.mode}).",
                type = "REGISTRATION_CONFIRMED",
                relatedId = tournament.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, regRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun registerTeam(tournament: Tournament, team: Team, profile: UserProfile): Result<Unit> {
        val uid = requireUserId()
        val regId = "${tournament.id}_$uid"
        val tourRef = db.collection("tournaments").document(tournament.id)
        val regRef = db.collection("registrations").document(regId)
        return try {
            require(profile.accountStatus == "ACTIVE") { "Your account is currently suspended." }
            require(team.captainId == uid) { "Only the team captain can register the team." }
            require(team.mode == tournament.mode) { "Team mode (${team.mode}) must match tournament mode (${tournament.mode})." }
            val requiredSize = tournament.parsedMode.requiredSize
            require(team.memberUids.size == requiredSize) {
                "${tournament.parsedMode.label} requires exactly $requiredSize players. Your team currently has ${team.memberUids.size}."
            }

            db.runTransaction { tx ->
                val tourSnap = tx.get(tourRef)
                val currentStatus = tourSnap.getString("status") ?: "UPCOMING"
                val totalSlots = tourSnap.getLong("totalSlots") ?: 0L
                val registeredSlots = tourSnap.getLong("registeredSlots") ?: 0L
                check(currentStatus == "REGISTRATION_OPEN") { "Registration is not open for this tournament." }
                check(registeredSlots < totalSlots) { "All tournament slots are full." }

                val existingReg = tx.get(regRef)
                if (existingReg.exists()) {
                    val prevStatus = existingReg.getString("status") ?: ""
                    check(prevStatus != "CONFIRMED") { "Your team is already registered for this tournament." }
                    check(prevStatus != "REJECTED") { "Registration was rejected by an admin." }
                    tx.update(
                        regRef,
                        mapOf(
                            "status" to "CONFIRMED",
                            "teamId" to team.id,
                            "teamName" to team.name,
                            "memberUids" to team.memberUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        regRef,
                        mapOf(
                            "tournamentId" to tournament.id,
                            "tournamentName" to tournament.name,
                            "mode" to tournament.mode,
                            "userId" to uid,
                            "playerName" to profile.nickname.ifBlank { profile.fullName },
                            "teamId" to team.id,
                            "teamName" to team.name,
                            "memberUids" to team.memberUids,
                            "status" to "CONFIRMED",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    tourRef,
                    mapOf(
                        "registeredSlots" to (registeredSlots + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            sendPersonalNotification(
                uid = uid,
                title = "Team Registered",
                body = "${team.name} is confirmed for ${tournament.name}.",
                type = "REGISTRATION_CONFIRMED",
                relatedId = tournament.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, regRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun cancelRegistration(registration: Registration): Result<Unit> {
        val uid = requireUserId()
        val regRef = db.collection("registrations").document(registration.id)
        val tourRef = db.collection("tournaments").document(registration.tournamentId)
        return try {
            check(registration.userId == uid) { "Only the registering player or captain can cancel." }
            db.runTransaction { tx ->
                val tourSnap = tx.get(tourRef)
                val tourStatus = tourSnap.getString("status") ?: "UPCOMING"
                val registeredSlots = tourSnap.getLong("registeredSlots") ?: 0L
                check(tourStatus == "UPCOMING" || tourStatus == "REGISTRATION_OPEN") {
                    "Cancellation is closed because the tournament is $tourStatus."
                }
                val regSnap = tx.get(regRef)
                check(regSnap.getString("status") == "CONFIRMED") { "Registration is not active." }

                tx.update(
                    regRef,
                    mapOf(
                        "status" to "CANCELLED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    tourRef,
                    mapOf(
                        "registeredSlots" to (registeredSlots - 1L).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            sendPersonalNotification(
                uid = uid,
                title = "Registration Cancelled",
                body = "Your slot for ${registration.tournamentName} has been released.",
                type = "REGISTRATION_CANCELLED",
                relatedId = registration.tournamentId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, regRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    private suspend fun sendPersonalNotification(
        uid: String,
        title: String,
        body: String,
        type: String,
        relatedId: String
    ) {
        try {
            db.collection("notifications").document().set(
                mapOf(
                    "title" to title.take(100),
                    "body" to body.take(500),
                    "type" to type,
                    "targetScope" to "USER",
                    "targetUserId" to uid,
                    "relatedId" to relatedId,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Non-blocking notification write
        }
    }

    // --- TEAMS & INVITATIONS ---

    fun observeTeams(): Flow<List<Team>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("teams")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Team::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.totalPoints }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "teams")
                    }
                    throw error
                }
        )
    }

    fun observeMyInvitations(uid: String): Flow<List<TeamInvitation>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("team_invitations")
                .whereEqualTo("invitedUserId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TeamInvitation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "team_invitations")
                    }
                    throw error
                }
        )
    }

    suspend fun createTeam(
        name: String,
        tag: String,
        mode: TournamentMode,
        captain: UserProfile
    ): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("teams").document()
        return try {
            require(mode == TournamentMode.DUO || mode == TournamentMode.SQUAD) {
                "Teams can only be Duo or Squad."
            }
            require(name.trim().length in 2..40) { "Team name must be 2 to 40 characters." }
            require(tag.trim().length in 2..6) { "Team tag must be 2 to 6 characters." }
            val captainDisplay = captain.nickname.ifBlank { captain.fullName }

            docRef.set(
                mapOf(
                    "name" to name.trim(),
                    "tag" to tag.trim().uppercase(),
                    "mode" to mode.name,
                    "captainId" to uid,
                    "memberUids" to listOf(uid),
                    "memberNames" to mapOf(uid to captainDisplay),
                    "crestKey" to "crest",
                    "wins" to 0L,
                    "totalPoints" to 0L,
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun invitePlayerToTeam(
        team: Team,
        captain: UserProfile,
        targetPlayer: PlayerPublic
    ): Result<Unit> {
        val uid = requireUserId()
        val invId = "${team.id}_${targetPlayer.userId}"
        val invRef = db.collection("team_invitations").document(invId)
        return try {
            check(team.captainId == uid) { "Only the team captain can invite players." }
            check(!team.memberUids.contains(targetPlayer.userId)) { "Player is already on your team." }
            check(team.memberUids.size < team.parsedMode.requiredSize) {
                "Your ${team.parsedMode.label} roster is already full."
            }

            invRef.set(
                mapOf(
                    "teamId" to team.id,
                    "teamName" to team.name,
                    "mode" to team.mode,
                    "captainId" to uid,
                    "captainName" to captain.nickname.ifBlank { captain.fullName },
                    "invitedUserId" to targetPlayer.userId,
                    "invitedUserName" to targetPlayer.nickname.ifBlank { "Player" },
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, invRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun acceptInvitation(invitation: TeamInvitation, profile: UserProfile): Result<Unit> {
        val uid = requireUserId()
        val invRef = db.collection("team_invitations").document(invitation.id)
        val teamRef = db.collection("teams").document(invitation.teamId)
        return try {
            check(invitation.invitedUserId == uid)
            val playerName = profile.nickname.ifBlank { profile.fullName }

            db.runTransaction { tx ->
                val teamSnap = tx.get(teamRef)
                check(teamSnap.exists()) { "This team no longer exists." }
                val mode = TournamentMode.safeValueOf(teamSnap.getString("mode") ?: "SQUAD")
                val existingMembers = (teamSnap.get("memberUids") as? List<*>)
                    ?.mapNotNull { it as? String } ?: emptyList()
                check(!existingMembers.contains(uid)) { "You are already a member of this team." }
                check(existingMembers.size < mode.requiredSize) { "This team roster is already full." }

                val existingNames = (teamSnap.get("memberNames") as? Map<*, *>)
                    ?.entries?.mapNotNull { (k, v) ->
                        val ks = k as? String
                        val vs = v as? String
                        if (ks != null && vs != null) ks to vs else null
                    }?.toMap()?.toMutableMap() ?: mutableMapOf()
                existingNames[uid] = playerName

                tx.update(
                    invRef,
                    mapOf(
                        "status" to "ACCEPTED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    teamRef,
                    mapOf(
                        "memberUids" to (existingMembers + uid),
                        "memberNames" to existingNames,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, teamRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun rejectInvitation(invitationId: String): Result<Unit> {
        requireUserId()
        val invRef = db.collection("team_invitations").document(invitationId)
        return try {
            invRef.update(
                mapOf(
                    "status" to "REJECTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, invRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun removeTeamMember(team: Team, targetUid: String): Result<Unit> {
        val uid = requireUserId()
        val teamRef = db.collection("teams").document(team.id)
        return try {
            check(team.captainId == uid) { "Only the captain can remove members." }
            check(targetUid != uid) { "Captain cannot remove themselves. Transfer captaincy or disband." }
            val updatedMembers = team.memberUids.filter { it != targetUid }
            val updatedNames = team.memberNames.filterKeys { it != targetUid }
            teamRef.update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "memberNames" to updatedNames,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, teamRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun assignCaptain(team: Team, newCaptainUid: String): Result<Unit> {
        val uid = requireUserId()
        val teamRef = db.collection("teams").document(team.id)
        return try {
            check(team.captainId == uid) { "Only the current captain can transfer captaincy." }
            check(team.memberUids.contains(newCaptainUid)) { "New captain must be a team member." }
            teamRef.update(
                mapOf(
                    "captainId" to newCaptainUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, teamRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun leaveTeam(team: Team): Result<Unit> {
        val uid = requireUserId()
        val teamRef = db.collection("teams").document(team.id)
        return try {
            check(team.captainId != uid) { "Transfer captaincy or disband the team instead of leaving." }
            val updatedMembers = team.memberUids.filter { it != uid }
            val updatedNames = team.memberNames.filterKeys { it != uid }
            teamRef.update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "memberNames" to updatedNames,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, teamRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    suspend fun disbandTeam(team: Team): Result<Unit> {
        val uid = requireUserId()
        val teamRef = db.collection("teams").document(team.id)
        return try {
            check(team.captainId == uid) { "Only the team captain can disband the team." }
            teamRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, teamRef.path)
            Result.failure(Exception(friendlyFirestoreErrorMessage(e), e))
        }
    }

    // --- MATCHES, PRIVATE ROOMS, RESULTS, LEADERBOARD, SETTINGS ---

    fun observeMatches(): Flow<List<ArenaMatch>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("matches")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ArenaMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "matches")
                    }
                    throw error
                }
        )
    }

    fun observeEligibleRoomDetails(uid: String): Flow<List<PrivateMatchDetails>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("private_match_details")
                .whereEqualTo("released", true)
                .whereArrayContains("eligibleUids", uid)
                .snapshots()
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

    fun observePublishedResults(): Flow<List<MatchResult>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("results")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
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

    fun observeLeaderboards(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("leaderboards")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<LeaderboardEntry> { it.totalPoints }
                                .thenByDescending { it.wins }
                                .thenByDescending { it.killPoints }
                                .thenBy { it.bestPlacement }
                        )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "leaderboards")
                    }
                    throw error
                }
        )
    }

    fun observeAppSettings(): Flow<AppSettings> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("app_settings").document("global")
                .snapshots()
                .map { snap ->
                    snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AppSettings()
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, "app_settings/global")
                    }
                    throw error
                }
        )
    }
}
