package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminSession
import com.example.data.model.AppSettings
import com.example.data.model.ArenaMatch
import com.example.data.model.ArenaNotification
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MatchResult
import com.example.data.model.PlayerPublic
import com.example.data.model.PrivateMatchDetails
import com.example.data.model.Registration
import com.example.data.model.ReportCategory
import com.example.data.model.SupportReport
import com.example.data.model.Team
import com.example.data.model.TeamInvitation
import com.example.data.model.Tournament
import com.example.data.model.TournamentMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.AdminRepository
import com.example.data.repository.PlayerRepository
import com.example.data.repository.TournamentRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ActionFeedback {
    data class Success(val message: String) : ActionFeedback
    data class Error(val message: String) : ActionFeedback
}

class PlayerViewModel(
    private val playerRepository: PlayerRepository,
    private val tournamentRepository: TournamentRepository,
    private val adminRepository: AdminRepository,
    val currentUserId: String,
    firebaseUser: FirebaseUser?
) : ViewModel() {

    private val _busy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableSharedFlow<ActionFeedback>()
    val feedback = _feedback.asSharedFlow()

    init {
        if (firebaseUser != null) {
            viewModelScope.launch {
                playerRepository.ensureUserProfile(firebaseUser)
                adminRepository.bootstrapOwnerAdminIfNeeded()
            }
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackMessage: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                emit(UiState.Error(root.message ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfile: StateFlow<UiState<UserProfile?>> =
        playerRepository.observeUserProfile(currentUserId)
            .asUiState("Failed to load profile")

    val adminSession: StateFlow<AdminSession> =
        adminRepository.observeAdminSession(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                emit(AdminSession())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = AdminSession()
            )

    val tournaments: StateFlow<UiState<List<Tournament>>> =
        tournamentRepository.observeTournaments()
            .asUiState("Failed to load tournaments")

    val myRegistrations: StateFlow<UiState<List<Registration>>> =
        tournamentRepository.observeMyRegistrations(currentUserId)
            .asUiState("Failed to load registrations")

    val teams: StateFlow<UiState<List<Team>>> =
        tournamentRepository.observeTeams()
            .asUiState("Failed to load teams")

    val myInvitations: StateFlow<UiState<List<TeamInvitation>>> =
        tournamentRepository.observeMyInvitations(currentUserId)
            .asUiState("Failed to load invitations")

    val publicPlayers: StateFlow<UiState<List<PlayerPublic>>> =
        playerRepository.observePublicPlayers()
            .asUiState("Failed to load players")

    val matches: StateFlow<UiState<List<ArenaMatch>>> =
        tournamentRepository.observeMatches()
            .asUiState("Failed to load matches")

    val eligibleRoomDetails: StateFlow<UiState<List<PrivateMatchDetails>>> =
        tournamentRepository.observeEligibleRoomDetails(currentUserId)
            .asUiState("Failed to load room details")

    val publishedResults: StateFlow<UiState<List<MatchResult>>> =
        tournamentRepository.observePublishedResults()
            .asUiState("Failed to load match results")

    val leaderboards: StateFlow<UiState<List<LeaderboardEntry>>> =
        tournamentRepository.observeLeaderboards()
            .asUiState("Failed to load leaderboards")

    val notifications: StateFlow<UiState<List<ArenaNotification>>> =
        playerRepository.observeNotifications(currentUserId)
            .asUiState("Failed to load notifications")

    val readNotificationIds: StateFlow<Set<String>> =
        playerRepository.observeReadNotificationIds(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptySet()
            )

    val myReports: StateFlow<UiState<List<SupportReport>>> =
        playerRepository.observeUserReports(currentUserId)
            .asUiState("Failed to load reports")

    val appSettings: StateFlow<AppSettings> =
        tournamentRepository.observeAppSettings()
            .catch { error ->
                if (error is CancellationException) throw error
                emit(AppSettings())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = AppSettings()
            )

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val res = block()
                res.onSuccess {
                    _feedback.emit(ActionFeedback.Success(successMessage))
                }.onFailure { err ->
                    _feedback.emit(ActionFeedback.Error(err.message ?: "Operation failed"))
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun updateProfile(fullName: String, nickname: String, freeFireUid: String, photoUrl: String? = null) {
        runMutation("Profile updated") {
            playerRepository.updateProfile(currentUserId, fullName, nickname, freeFireUid, photoUrl)
        }
    }

    fun registerSolo(tournament: Tournament, profile: UserProfile) {
        runMutation("Registered for ${tournament.name}") {
            tournamentRepository.registerSolo(tournament, profile)
        }
    }

    fun registerTeam(tournament: Tournament, team: Team, profile: UserProfile) {
        runMutation("Team ${team.name} registered for ${tournament.name}") {
            tournamentRepository.registerTeam(tournament, team, profile)
        }
    }

    fun cancelRegistration(registration: Registration) {
        runMutation("Registration cancelled") {
            tournamentRepository.cancelRegistration(registration)
        }
    }

    fun createTeam(name: String, tag: String, mode: TournamentMode, captain: UserProfile) {
        runMutation("Team $name created") {
            tournamentRepository.createTeam(name, tag, mode, captain)
        }
    }

    fun invitePlayer(team: Team, captain: UserProfile, targetPlayer: PlayerPublic) {
        runMutation("Invitation sent to ${targetPlayer.nickname}") {
            tournamentRepository.invitePlayerToTeam(team, captain, targetPlayer)
        }
    }

    fun acceptInvitation(invitation: TeamInvitation, profile: UserProfile) {
        runMutation("Joined ${invitation.teamName}") {
            tournamentRepository.acceptInvitation(invitation, profile)
        }
    }

    fun rejectInvitation(invitationId: String) {
        runMutation("Invitation declined") {
            tournamentRepository.rejectInvitation(invitationId)
        }
    }

    fun removeTeamMember(team: Team, targetUid: String) {
        runMutation("Member removed from ${team.name}") {
            tournamentRepository.removeTeamMember(team, targetUid)
        }
    }

    fun assignCaptain(team: Team, newCaptainUid: String) {
        runMutation("Team captain updated") {
            tournamentRepository.assignCaptain(team, newCaptainUid)
        }
    }

    fun leaveTeam(team: Team) {
        runMutation("Left ${team.name}") {
            tournamentRepository.leaveTeam(team)
        }
    }

    fun disbandTeam(team: Team) {
        runMutation("Team ${team.name} disbanded") {
            tournamentRepository.disbandTeam(team)
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            playerRepository.markNotificationRead(currentUserId, notificationId)
        }
    }

    fun submitReport(
        userName: String,
        category: ReportCategory,
        subject: String,
        description: String,
        relatedId: String? = null
    ) {
        runMutation("Support report submitted") {
            playerRepository.submitReport(currentUserId, userName, category, subject, description, relatedId)
        }
    }
}
