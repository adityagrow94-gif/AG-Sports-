package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TournamentMode(val label: String, val requiredSize: Int) {
    SOLO("Solo", 1),
    DUO("Duo", 2),
    SQUAD("Squad", 4);

    companion object {
        fun safeValueOf(raw: String): TournamentMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SOLO
    }
}

enum class TournamentStatus(val label: String) {
    UPCOMING("Upcoming"),
    REGISTRATION_OPEN("Registration Open"),
    REGISTRATION_CLOSED("Registration Closed"),
    LIVE("Live"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    companion object {
        fun safeValueOf(raw: String): TournamentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UPCOMING
    }
}

enum class MatchStatus(val label: String) {
    SCHEDULED("Scheduled"),
    LIVE("Live"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    companion object {
        fun safeValueOf(raw: String): MatchStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SCHEDULED
    }
}

enum class RegistrationStatus(val label: String) {
    CONFIRMED("Confirmed"),
    CANCELLED("Cancelled"),
    REJECTED("Rejected");

    companion object {
        fun safeValueOf(raw: String): RegistrationStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CONFIRMED
    }
}

enum class AdminRole {
    OWNER,
    ADMIN;

    companion object {
        fun safeValueOf(raw: String): AdminRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ADMIN
    }
}

enum class AdminPermission(val label: String) {
    CREATE_TOURNAMENTS("Create Tournaments"),
    EDIT_TOURNAMENTS("Edit Tournaments"),
    VIEW_REGISTRATIONS("View Registrations"),
    MANAGE_MATCHES("Manage Matches & Rooms"),
    PUBLISH_RESULTS("Publish Results & Leaderboards"),
    SEND_ANNOUNCEMENTS("Send Announcements"),
    VIEW_PLAYERS("Manage Permitted Players")
}

enum class NotificationType(val label: String) {
    NEW_TOURNAMENT("New Tournament"),
    REGISTRATION_CONFIRMED("Registration Confirmed"),
    REGISTRATION_CANCELLED("Registration Cancelled"),
    TOURNAMENT_UPDATE("Tournament Update"),
    MATCH_REMINDER("Match Reminder"),
    ROOM_RELEASED("Room Credentials Released"),
    RESULTS_PUBLISHED("Results Published"),
    ANNOUNCEMENT("Announcement");

    companion object {
        fun safeValueOf(raw: String): NotificationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ANNOUNCEMENT
    }
}

enum class ReportCategory(val label: String) {
    TOURNAMENT_ISSUE("Tournament Issue"),
    INCORRECT_RESULT("Incorrect Result"),
    TECHNICAL_PROBLEM("Technical Problem"),
    FEEDBACK("Feedback");

    companion object {
        fun safeValueOf(raw: String): ReportCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FEEDBACK
    }
}

enum class ReportStatus(val label: String) {
    OPEN("Open"),
    IN_REVIEW("In Review"),
    RESOLVED("Resolved"),
    CLOSED("Closed");

    companion object {
        fun safeValueOf(raw: String): ReportStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val freeFireUid: String = "",
    val nickname: String = "",
    val accountStatus: String = "ACTIVE",
    val totalParticipations: Long = 0L,
    val totalPoints: Long = 0L,
    val wins: Long = 0L,
    val badges: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerPublic(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nickname: String = "",
    val freeFireUid: String = "",
    val photoUrl: String? = null,
    val totalPoints: Long = 0L,
    val wins: Long = 0L,
    val totalParticipations: Long = 0L,
    val badges: List<String> = emptyList(),
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminMember(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "ADMIN",
    val status: String = "ACTIVE",
    val permissions: List<String> = emptyList(),
    val addedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasPermission(perm: AdminPermission): Boolean {
        if (role == "OWNER") return true
        return status == "ACTIVE" && permissions.contains(perm.name)
    }
}

@Keep
@IgnoreExtraProperties
data class Tournament(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val bannerUrl: String? = null,
    val bannerKey: String = "hero",
    val mode: String = "SOLO",
    val map: String = "BERMUDA",
    val matchDate: String = "",
    val matchTime: String = "",
    val registrationStart: String = "",
    val registrationEnd: String = "",
    val totalSlots: Long = 48L,
    val registeredSlots: Long = 0L,
    val rules: String = "",
    val status: String = "UPCOMING",
    val featured: Boolean = false,
    val prizePool: String = "",
    val visibility: String = "PUBLIC",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val availableSlots: Long get() = (totalSlots - registeredSlots).coerceAtLeast(0L)
    val parsedMode: TournamentMode get() = TournamentMode.safeValueOf(mode)
    val parsedStatus: TournamentStatus get() = TournamentStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class Registration(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentName: String = "",
    val mode: String = "SOLO",
    val userId: String = "",
    val playerName: String = "",
    val teamId: String? = null,
    val teamName: String? = null,
    val memberUids: List<String> = emptyList(),
    val status: String = "CONFIRMED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: RegistrationStatus get() = RegistrationStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class Team(
    @DocumentId val id: String = "",
    val name: String = "",
    val tag: String = "",
    val mode: String = "SQUAD",
    val captainId: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val crestKey: String = "crest",
    val wins: Long = 0L,
    val totalPoints: Long = 0L,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedMode: TournamentMode get() = TournamentMode.safeValueOf(mode)
}

@Keep
@IgnoreExtraProperties
data class TeamInvitation(
    @DocumentId val id: String = "",
    val teamId: String = "",
    val teamName: String = "",
    val mode: String = "SQUAD",
    val captainId: String = "",
    val captainName: String = "",
    val invitedUserId: String = "",
    val invitedUserName: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaMatch(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentName: String = "",
    val title: String = "",
    val mode: String = "SOLO",
    val map: String = "BERMUDA",
    val matchDate: String = "",
    val matchTime: String = "",
    val roomReleaseTime: String = "",
    val roomReleased: Boolean = false,
    val participantUids: List<String> = emptyList(),
    val status: String = "SCHEDULED",
    val visibility: String = "PUBLIC",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: MatchStatus get() = MatchStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class PrivateMatchDetails(
    @DocumentId val id: String = "",
    val matchId: String = "",
    val tournamentId: String = "",
    val roomId: String = "",
    val roomPassword: String = "",
    val released: Boolean = false,
    val eligibleUids: List<String> = emptyList(),
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchResult(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentName: String = "",
    val matchId: String = "",
    val matchTitle: String = "",
    val participantId: String = "",
    val participantName: String = "",
    val participantType: String = "PLAYER",
    val mode: String = "SOLO",
    val placement: Long = 1L,
    val kills: Long = 0L,
    val placementPoints: Long = 0L,
    val killPoints: Long = 0L,
    val totalPoints: Long = 0L,
    val published: Boolean = false,
    val visibility: String = "ADMIN_ONLY",
    val publishedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val scope: String = "PLAYER",
    val tournamentId: String = "",
    val entityId: String = "",
    val entityName: String = "",
    val photoUrl: String? = null,
    val matchesPlayed: Long = 0L,
    val placementPoints: Long = 0L,
    val killPoints: Long = 0L,
    val totalPoints: Long = 0L,
    val wins: Long = 0L,
    val bestPlacement: Long = 100L,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "ANNOUNCEMENT",
    val targetScope: String = "ALL",
    val targetUserId: String = "ALL",
    val relatedId: String? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: NotificationType get() = NotificationType.safeValueOf(type)
}

@Keep
@IgnoreExtraProperties
data class ReadNotificationMarker(
    @DocumentId val id: String = "",
    val notificationId: String = "",
    @ServerTimestamp val readAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val category: String = "FEEDBACK",
    val subject: String = "",
    val description: String = "",
    val relatedId: String? = null,
    val status: String = "OPEN",
    val adminReply: String? = null,
    val handledBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: ReportCategory get() = ReportCategory.safeValueOf(category)
    val parsedStatus: ReportStatus get() = ReportStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorEmail: String = "",
    val actorRole: String = "ADMIN",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "",
    val pointsPerKill: Long = 1L,
    val placementPoints: Map<String, Long> = defaultPlacementPoints(),
    val tieBreakerOrder: String = "WINS_THEN_KILLS",
    val allowTeamCreation: Boolean = true,
    val supportEmail: String = "support@ffarena.gg",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun calculatePlacementPoints(placement: Int): Long {
        return placementPoints[placement.toString()] ?: 0L
    }

    companion object {
        fun defaultPlacementPoints(): Map<String, Long> = mapOf(
            "1" to 12L,
            "2" to 9L,
            "3" to 8L,
            "4" to 7L,
            "5" to 6L,
            "6" to 5L,
            "7" to 4L,
            "8" to 3L,
            "9" to 2L,
            "10" to 1L
        )
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class AdminSession(
    val isOwner: Boolean = false,
    val isAdmin: Boolean = false,
    val member: AdminMember? = null
) {
    fun hasPermission(perm: AdminPermission): Boolean {
        if (isOwner) return true
        return isAdmin && member?.hasPermission(perm) == true
    }
}
