package com.example.ui.screens.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminSession
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MatchResult
import com.example.data.model.Registration
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.theme.ArenaBlack
import com.example.ui.theme.ArenaConfirmDialog
import com.example.ui.theme.ArenaNeonCard
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GoldRank
import com.example.ui.theme.LoadingSkeletonCard
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.theme.PrimaryNeonButton
import com.example.ui.theme.SecondaryBlueButton
import com.example.ui.theme.StatusPill
import com.example.ui.theme.UserAvatar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    currentUserId: String,
    userProfileState: UiState<UserProfile?>,
    adminSession: AdminSession,
    registrationsState: UiState<List<Registration>>,
    leaderboardsState: UiState<List<LeaderboardEntry>>,
    resultsState: UiState<List<MatchResult>>,
    isBusy: Boolean,
    onUpdateProfile: (String, String, String) -> Unit,
    onOpenTeams: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onSignOut: () -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val profile = (userProfileState as? UiState.Success)?.data
    val regs = (registrationsState as? UiState.Success)?.data.orEmpty().filter { it.status == "CONFIRMED" }
    val playerBoard = (leaderboardsState as? UiState.Success)?.data.orEmpty().filter { it.scope == "PLAYER" }
    val rankIdx = playerBoard.indexOfFirst { it.entityId == currentUserId }
    val currentRankText = if (rankIdx >= 0) "#${rankIdx + 1}" else "Unranked"
    val myResults = (resultsState as? UiState.Success)?.data.orEmpty().filter { it.participantId == currentUserId }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ArenaBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("PLAYER PROFILE", style = MaterialTheme.typography.headlineLarge, color = CrispWhite)
        }

        if (userProfileState is UiState.Loading) {
            item { LoadingSkeletonCard() }
        } else if (profile != null) {
            // Identity Card
            item {
                ArenaNeonCard(borderColor = NeonPurple.copy(alpha = 0.6f)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            UserAvatar(photoUrl = profile.photoUrl, displayName = profile.nickname, sizeDp = 64)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile.nickname.ifBlank { profile.fullName }, style = MaterialTheme.typography.headlineMedium, color = CrispWhite)
                                Text(profile.fullName, style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                                Text(profile.email, style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                            }
                            StatusPill(
                                label = profile.accountStatus,
                                color = if (profile.accountStatus == "ACTIVE") EmeraldLive else GoldRank
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ArenaSurface,
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("FREE FIRE UID", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                                    Text(
                                        text = profile.freeFireUid.ifBlank { "Tap Edit to link your UID" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ElectricBlue
                                    )
                                }
                                SecondaryBlueButton(
                                    text = "Edit",
                                    icon = Icons.Default.Edit,
                                    onClick = { showEditDialog = true },
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("edit_profile_button")
                                )
                            }
                        }
                    }
                }
            }

            // Stats Grid
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatBoxCard("Joined", regs.size.toString(), Modifier.weight(1f))
                    StatBoxCard("Matches", profile.totalParticipations.toString(), Modifier.weight(1f))
                    StatBoxCard("Points", profile.totalPoints.toString(), Modifier.weight(1f))
                    StatBoxCard("Rank", currentRankText, Modifier.weight(1f))
                }
            }

            // Badges
            item {
                ArenaNeonCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("EARNED BADGES", style = MaterialTheme.typography.titleMedium, color = GoldRank)
                        if (profile.badges.isEmpty()) {
                            Text("Win tournaments or reach top placements to unlock arena badges.", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                profile.badges.forEach { badge ->
                                    StatusPill(label = badge, color = GoldRank)
                                }
                            }
                        }
                    }
                }
            }

            // Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (adminSession.isAdmin) {
                        PrimaryNeonButton(
                            text = if (adminSession.isOwner) "Open Owner Admin Dashboard" else "Open Admin Dashboard",
                            icon = Icons.Default.AdminPanelSettings,
                            onClick = onOpenAdminPanel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_admin_button")
                        )
                    }
                    SecondaryBlueButton(
                        text = "Manage My Teams & Invitations",
                        icon = Icons.Default.Groups,
                        onClick = onOpenTeams,
                        modifier = Modifier.fillMaxWidth()
                    )
                    SecondaryBlueButton(
                        text = "Support & Submit Report",
                        icon = Icons.Default.SupportAgent,
                        onClick = onOpenSupport,
                        modifier = Modifier.fillMaxWidth()
                    )
                    SecondaryBlueButton(
                        text = "Sign Out",
                        icon = Icons.AutoMirrored.Filled.Logout,
                        onClick = { showSignOutConfirm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    )
                }
            }

            // Match History
            item {
                Text("MATCH HISTORY", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
            }
            if (myResults.isEmpty()) {
                item {
                    Text("No completed match results recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                }
            } else {
                items(myResults, key = { it.id }) { res ->
                    ArenaNeonCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = if (res.placement == 1L) GoldRank else ElectricBlue, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("${res.tournamentName} • ${res.matchTitle}", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                                    Text("Placement #${res.placement} • ${res.kills} Kills", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                                }
                            }
                            Text("+${res.totalPoints} PTS", style = MaterialTheme.typography.titleMedium, color = NeonPurpleLight)
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog && profile != null) {
        EditProfileDialog(
            profile = profile,
            isBusy = isBusy,
            onDismiss = { showEditDialog = false },
            onSave = { fullName, nickname, ffUid ->
                showEditDialog = false
                onUpdateProfile(fullName, nickname, ffUid)
            }
        )
    }

    if (showSignOutConfirm) {
        ArenaConfirmDialog(
            title = "Sign Out?",
            message = "You can sign back in anytime with your Google account.",
            confirmText = "Sign Out",
            isDestructive = true,
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false }
        )
    }
}

@Composable
private fun StatBoxCard(label: String, value: String, modifier: Modifier = Modifier) {
    ArenaNeonCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = ElectricBlue)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MutedSteel)
        }
    }
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var fullName by remember { mutableStateOf(profile.fullName) }
    var nickname by remember { mutableStateOf(profile.nickname) }
    var ffUid by remember { mutableStateOf(profile.freeFireUid) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaSurfaceElevated,
        title = { Text("Edit Profile", color = CrispWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it.take(80) },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it.take(40) },
                    label = { Text("In-Game Nickname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ffUid,
                    onValueChange = { ffUid = it.take(30) },
                    label = { Text("Free Fire UID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            PrimaryNeonButton(
                text = "Save",
                enabled = !isBusy && fullName.isNotBlank() && nickname.isNotBlank(),
                onClick = { onSave(fullName, nickname, ffUid) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedSteel) }
        }
    )
}
