package com.example.ui.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PlayerPublic
import com.example.data.model.Team
import com.example.data.model.TeamInvitation
import com.example.data.model.TournamentMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.theme.ArenaBlack
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaConfirmDialog
import com.example.ui.theme.ArenaNeonCard
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.EmptyArenaState
import com.example.ui.theme.GoldRank
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.theme.PrimaryNeonButton
import com.example.ui.theme.SecondaryBlueButton
import com.example.ui.theme.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamsScreen(
    currentUserId: String,
    profile: UserProfile?,
    teamsState: UiState<List<Team>>,
    invitationsState: UiState<List<TeamInvitation>>,
    publicPlayersState: UiState<List<PlayerPublic>>,
    allowTeamCreation: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onCreateTeam: (String, String, TournamentMode, UserProfile) -> Unit,
    onInvitePlayer: (Team, UserProfile, PlayerPublic) -> Unit,
    onAcceptInvitation: (TeamInvitation, UserProfile) -> Unit,
    onRejectInvitation: (String) -> Unit,
    onRemoveMember: (Team, String) -> Unit,
    onAssignCaptain: (Team, String) -> Unit,
    onLeaveTeam: (Team) -> Unit,
    onDisbandTeam: (Team) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var inviteTargetTeam by remember { mutableStateOf<Team?>(null) }
    var confirmDisbandTeam by remember { mutableStateOf<Team?>(null) }

    val allTeams = (teamsState as? UiState.Success)?.data.orEmpty()
    val myTeams = allTeams.filter { it.memberUids.contains(currentUserId) }
    val pendingInvites = (invitationsState as? UiState.Success)?.data.orEmpty().filter { it.status == "PENDING" }
    val players = (publicPlayersState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = ArenaBlack,
        topBar = {
            TopAppBar(
                title = { Text("TEAM COMMAND", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("teams_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CrispWhite)
                    }
                },
                actions = {
                    if (allowTeamCreation && profile != null) {
                        IconButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("create_team_icon_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Create Team", tint = ElectricBlue)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ArenaObsidian, titleContentColor = CrispWhite)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ArenaObsidian,
                contentColor = NeonPurpleLight
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("My Teams (${myTeams.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Invites (${pendingInvites.size})") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Directory") })
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        if (myTeams.isEmpty()) {
                            item {
                                EmptyArenaState(
                                    title = "No Teams Yet",
                                    subtitle = "Create a Duo or Squad roster or accept an invite to compete in team brackets.",
                                    icon = Icons.Default.Groups,
                                    actionLabel = if (allowTeamCreation && profile != null) "Create Team" else null,
                                    onAction = if (allowTeamCreation && profile != null) { { showCreateDialog = true } } else null
                                )
                            }
                        } else {
                            items(myTeams, key = { it.id }) { team ->
                                TeamDetailCard(
                                    team = team,
                                    currentUserId = currentUserId,
                                    isBusy = isBusy,
                                    onInvite = { inviteTargetTeam = team },
                                    onRemoveMember = { uid -> onRemoveMember(team, uid) },
                                    onAssignCaptain = { uid -> onAssignCaptain(team, uid) },
                                    onLeave = { onLeaveTeam(team) },
                                    onDisband = { confirmDisbandTeam = team }
                                )
                            }
                        }
                    }
                    1 -> {
                        if (pendingInvites.isEmpty()) {
                            item {
                                EmptyArenaState(
                                    title = "No Pending Invitations",
                                    subtitle = "Team captains can invite you by your nickname or Free Fire UID.",
                                    icon = Icons.Default.PersonAdd
                                )
                            }
                        } else {
                            items(pendingInvites, key = { it.id }) { inv ->
                                ArenaNeonCard(borderColor = ElectricBlue.copy(alpha = 0.5f)) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(inv.teamName, style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                                            StatusPill(label = inv.mode, color = NeonPurpleLight)
                                        }
                                        Text("Invited by Captain ${inv.captainName}", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            PrimaryNeonButton(
                                                text = "Accept",
                                                onClick = { profile?.let { onAcceptInvitation(inv, it) } },
                                                enabled = !isBusy && profile != null,
                                                modifier = Modifier.weight(1f)
                                            )
                                            SecondaryBlueButton(
                                                text = "Reject",
                                                onClick = { onRejectInvitation(inv.id) },
                                                enabled = !isBusy,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        items(allTeams, key = { it.id }) { team ->
                            ArenaNeonCard {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.img_team_crest_1797236036739),
                                        contentDescription = team.name,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("[${team.tag}] ${team.name}", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                                        Text("${team.mode} • ${team.memberUids.size}/${team.parsedMode.requiredSize} Members", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                                    }
                                    StatusPill(label = "${team.totalPoints} PTS", color = ElectricBlue)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog && profile != null) {
        CreateTeamDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, tag, mode ->
                showCreateDialog = false
                onCreateTeam(name, tag, mode, profile)
            }
        )
    }

    if (inviteTargetTeam != null && profile != null) {
        InvitePlayerDialog(
            team = inviteTargetTeam!!,
            players = players.filter { !inviteTargetTeam!!.memberUids.contains(it.userId) },
            onDismiss = { inviteTargetTeam = null },
            onInvite = { target ->
                onInvitePlayer(inviteTargetTeam!!, profile, target)
                inviteTargetTeam = null
            }
        )
    }

    if (confirmDisbandTeam != null) {
        ArenaConfirmDialog(
            title = "Disband ${confirmDisbandTeam!!.name}?",
            message = "This permanently deletes the team roster.",
            confirmText = "Disband",
            isDestructive = true,
            onConfirm = {
                val t = confirmDisbandTeam!!
                confirmDisbandTeam = null
                onDisbandTeam(t)
            },
            onDismiss = { confirmDisbandTeam = null }
        )
    }
}

@Composable
private fun TeamDetailCard(
    team: Team,
    currentUserId: String,
    isBusy: Boolean,
    onInvite: () -> Unit,
    onRemoveMember: (String) -> Unit,
    onAssignCaptain: (String) -> Unit,
    onLeave: () -> Unit,
    onDisband: () -> Unit
) {
    val isCaptain = team.captainId == currentUserId
    val maxMembers = team.parsedMode.requiredSize

    ArenaNeonCard(borderColor = NeonPurple.copy(alpha = 0.55f)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(
                    painter = painterResource(R.drawable.img_team_crest_1797236036739),
                    contentDescription = team.name,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("[${team.tag}] ${team.name}", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                    Text("${team.parsedMode.label} • ${team.memberUids.size}/$maxMembers Members • ${team.wins}W", style = MaterialTheme.typography.bodyMedium, color = ElectricBlue)
                }
                StatusPill(
                    label = if (team.memberUids.size == maxMembers) "READY" else "NEED ${maxMembers - team.memberUids.size}",
                    color = if (team.memberUids.size == maxMembers) EmeraldLive else NeonPurpleLight
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ROSTER", style = MaterialTheme.typography.labelLarge, color = MutedSteel)
                team.memberUids.forEach { memberUid ->
                    val memberName = team.memberNames[memberUid] ?: memberUid.take(8)
                    val memberIsCaptain = memberUid == team.captainId
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ArenaSurface,
                        border = BorderStroke(1.dp, ArenaBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (memberIsCaptain) {
                                    Icon(Icons.Default.Star, contentDescription = "Captain", tint = GoldRank, modifier = Modifier.size(16.dp))
                                }
                                Text(memberName, style = MaterialTheme.typography.bodyLarge, color = CrispWhite)
                            }
                            if (isCaptain && !memberIsCaptain) {
                                Row {
                                    IconButton(onClick = { onAssignCaptain(memberUid) }, enabled = !isBusy) {
                                        Icon(Icons.Default.Star, contentDescription = "Assign Captain", tint = ElectricBlue, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onRemoveMember(memberUid) }, enabled = !isBusy) {
                                        Icon(Icons.Default.PersonRemove, contentDescription = "Remove Member", tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isCaptain && team.memberUids.size < maxMembers) {
                    PrimaryNeonButton(
                        text = "Invite Player",
                        icon = Icons.Default.PersonAdd,
                        onClick = onInvite,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (isCaptain) {
                    SecondaryBlueButton(
                        text = "Disband",
                        icon = Icons.Default.Delete,
                        onClick = onDisband,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    SecondaryBlueButton(
                        text = "Leave Team",
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        onClick = onLeave,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateTeamDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, TournamentMode) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(TournamentMode.SQUAD) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaSurfaceElevated,
        title = { Text("Create Esports Team", color = CrispWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Team Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it.take(6).uppercase() },
                    label = { Text("Tag (2-6 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == TournamentMode.DUO,
                        onClick = { mode = TournamentMode.DUO },
                        label = { Text("Duo (2)") }
                    )
                    FilterChip(
                        selected = mode == TournamentMode.SQUAD,
                        onClick = { mode = TournamentMode.SQUAD },
                        label = { Text("Squad (4)") }
                    )
                }
            }
        },
        confirmButton = {
            PrimaryNeonButton(
                text = "Create",
                enabled = name.trim().length >= 2 && tag.trim().length >= 2,
                onClick = { onConfirm(name.trim(), tag.trim(), mode) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedSteel) }
        }
    )
}

@Composable
private fun InvitePlayerDialog(
    team: Team,
    players: List<PlayerPublic>,
    onDismiss: () -> Unit,
    onInvite: (PlayerPublic) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = players.filter {
        val q = query.trim().lowercase()
        q.isBlank() || it.nickname.lowercase().contains(q) || it.freeFireUid.lowercase().contains(q)
    }.take(20)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaSurfaceElevated,
        title = { Text("Invite to ${team.name}", color = CrispWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search Nickname or FF UID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text("No matching players found.", color = MutedSteel, style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filtered, key = { it.userId }) { p ->
                            Surface(
                                onClick = { onInvite(p) },
                                shape = RoundedCornerShape(10.dp),
                                color = ArenaSurface,
                                border = BorderStroke(1.dp, ArenaBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(p.nickname.ifBlank { "Player" }, color = CrispWhite, style = MaterialTheme.typography.titleMedium)
                                        Text("UID: ${p.freeFireUid.ifBlank { "Not set" }}", color = MutedSteel, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text("INVITE", color = ElectricBlue, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = MutedSteel) }
        }
    )
}
