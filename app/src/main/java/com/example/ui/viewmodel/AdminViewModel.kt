package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminMember
import com.example.data.model.AdminPermission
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
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.AdminRepository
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

class AdminViewModel(
    private val adminRepository: AdminRepository,
    val currentUserId: String,
    val isOwner: Boolean
) : ViewModel() {

    private val _busy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableSharedFlow<ActionFeedback>()
    val feedback = _feedback.asSharedFlow()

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

    val allUsers: StateFlow<UiState<List<UserProfile>>> =
        adminRepository.observeAllUsers().asUiState("Failed to load players")

    val allRegistrations: StateFlow<UiState<List<Registration>>> =
        adminRepository.observeAllRegistrations().asUiState("Failed to load registrations")

    val allReports: StateFlow<UiState<List<SupportReport>>> =
        adminRepository.observeAllReports().asUiState("Failed to load reports")

    val allResults: StateFlow<UiState<List<MatchResult>>> =
        adminRepository.observeAllResults().asUiState("Failed to load results")

    val allPrivateMatchDetails: StateFlow<UiState<List<PrivateMatchDetails>>> =
        adminRepository.observeAllPrivateMatchDetails().asUiState("Failed to load room details")

    val allAdmins: StateFlow<UiState<List<AdminMember>>> =
        if (isOwner) {
            adminRepository.observeAllAdmins().asUiState("Failed to load admins")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val auditLogs: StateFlow<UiState<List<AuditLog>>> =
        if (isOwner) {
            adminRepository.observeAuditLogs().asUiState("Failed to load audit logs")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    private fun runAdminMutation(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val res = block()
                res.onSuccess {
                    _feedback.emit(ActionFeedback.Success(successMsg))
                }.onFailure { err ->
                    _feedback.emit(ActionFeedback.Error(err.message ?: "Admin action failed"))
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun createTournament(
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
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                adminRepository.createTournament(
                    name, description, mode, map, matchDate, matchTime,
                    registrationStart, registrationEnd, totalSlots, rules,
                    prizePool, bannerKey, bannerUrl, featured, status
                ).onSuccess {
                    _feedback.emit(ActionFeedback.Success("Tournament '$name' created"))
                }.onFailure {
                    _feedback.emit(ActionFeedback.Error(it.message ?: "Failed to create tournament"))
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun updateTournamentStatus(tournamentId: String, status: TournamentStatus) {
        runAdminMutation("Tournament status set to ${status.label}") {
            adminRepository.updateTournamentStatus(tournamentId, status)
        }
    }

    fun updateTournamentDetails(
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
    ) {
        runAdminMutation("Tournament updated") {
            adminRepository.updateTournamentDetails(
                tournamentId, name, description, map, matchDate, matchTime,
                totalSlots, prizePool, rules, featured
            )
        }
    }

    fun deleteTournament(tournamentId: String) {
        runAdminMutation("Tournament deleted") {
            adminRepository.deleteTournament(tournamentId)
        }
    }

    fun updateRegistrationStatus(registration: Registration, status: String) {
        runAdminMutation("Registration marked $status") {
            adminRepository.updateRegistrationStatus(registration, status)
        }
    }

    fun updateUserAccountStatus(userId: String, status: String) {
        runAdminMutation("Player account marked $status") {
            adminRepository.updateUserAccountStatus(userId, status)
        }
    }

    fun updatePlayerBadges(userId: String, badges: List<String>) {
        runAdminMutation("Player badges updated") {
            adminRepository.updatePlayerBadges(userId, badges)
        }
    }

    fun disbandTeam(teamId: String) {
        runAdminMutation("Team disbanded by admin") {
            adminRepository.disbandTeamAsAdmin(teamId)
        }
    }

    fun createMatch(
        tournament: Tournament,
        title: String,
        matchDate: String,
        matchTime: String,
        roomReleaseTime: String,
        participantUids: List<String>
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                adminRepository.createMatch(
                    tournament, title, matchDate, matchTime, roomReleaseTime, participantUids
                ).onSuccess {
                    _feedback.emit(ActionFeedback.Success("Match '$title' scheduled"))
                }.onFailure {
                    _feedback.emit(ActionFeedback.Error(it.message ?: "Failed to create match"))
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun updateMatchStatus(matchId: String, status: MatchStatus) {
        runAdminMutation("Match status updated to ${status.label}") {
            adminRepository.updateMatchStatus(matchId, status)
        }
    }

    fun deleteMatch(matchId: String) {
        runAdminMutation("Match deleted") {
            adminRepository.deleteMatch(matchId)
        }
    }

    fun saveRoomDetails(
        match: ArenaMatch,
        roomId: String,
        roomPassword: String,
        released: Boolean,
        eligibleUids: List<String>
    ) {
        runAdminMutation(if (released) "Room credentials released to eligible players" else "Room credentials saved") {
            adminRepository.saveRoomDetails(match, roomId, roomPassword, released, eligibleUids)
        }
    }

    fun publishMatchResult(
        match: ArenaMatch,
        participantId: String,
        participantName: String,
        participantType: String,
        placement: Int,
        kills: Int,
        settings: AppSettings,
        publishImmediately: Boolean
    ) {
        runAdminMutation(if (publishImmediately) "Result published & leaderboard updated" else "Draft result saved") {
            adminRepository.publishMatchResult(
                match, participantId, participantName, participantType,
                placement, kills, settings, publishImmediately
            )
        }
    }

    fun sendAnnouncement(
        title: String,
        body: String,
        type: NotificationType,
        targetUserId: String = "ALL",
        relatedId: String? = null
    ) {
        runAdminMutation("Notification broadcast sent") {
            adminRepository.sendNotification(title, body, type, targetUserId, relatedId)
        }
    }

    fun replyToReport(reportId: String, status: ReportStatus, adminReply: String) {
        runAdminMutation("Report updated") {
            adminRepository.replyToReport(reportId, status, adminReply)
        }
    }

    fun addOrUpdateAdmin(
        targetUid: String,
        email: String,
        displayName: String,
        permissions: List<AdminPermission>,
        status: String = "ACTIVE"
    ) {
        runAdminMutation("Admin privileges updated") {
            adminRepository.addOrUpdateAdmin(targetUid, email, displayName, permissions, status)
        }
    }

    fun removeAdditionalAdmin(targetUid: String) {
        runAdminMutation("Admin removed") {
            adminRepository.removeAdditionalAdmin(targetUid)
        }
    }

    fun saveAppSettings(
        pointsPerKill: Long,
        placementPoints: Map<String, Long>,
        tieBreakerOrder: String,
        allowTeamCreation: Boolean,
        supportEmail: String
    ) {
        runAdminMutation("Arena settings saved") {
            adminRepository.saveAppSettings(pointsPerKill, placementPoints, tieBreakerOrder, allowTeamCreation, supportEmail)
        }
    }
}
