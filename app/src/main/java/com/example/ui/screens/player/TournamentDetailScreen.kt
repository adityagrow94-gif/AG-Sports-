package com.example.ui.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.Registration
import com.example.data.model.Team
import com.example.data.model.Tournament
import com.example.data.model.TournamentMode
import com.example.data.model.TournamentStatus
import com.example.data.model.UserProfile
import com.example.ui.theme.AmberWarning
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
import com.example.ui.theme.GoldRank
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.theme.PrimaryNeonButton
import com.example.ui.theme.SecondaryBlueButton
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TournamentBannerImage
import com.example.ui.theme.modeColor
import com.example.ui.theme.tournamentStatusColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentDetailScreen(
    tournament: Tournament?,
    profile: UserProfile?,
    registration: Registration?,
    myTeams: List<Team>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRegisterSolo: (Tournament, UserProfile) -> Unit,
    onRegisterTeam: (Tournament, Team, UserProfile) -> Unit,
    onCancelRegistration: (Registration) -> Unit,
    onOpenTeams: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showCancelDialog by remember { mutableStateOf(false) }
    var selectedTeamId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = ArenaBlack,
        topBar = {
            TopAppBar(
                title = { Text("TOURNAMENT DETAILS", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tournament_detail_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CrispWhite)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ArenaObsidian,
                    titleContentColor = CrispWhite
                )
            )
        }
    ) { padding ->
        if (tournament == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Tournament not found.", color = MutedSteel)
            }
            return@Scaffold
        }

        val mode = tournament.parsedMode
        val status = tournament.parsedStatus
        val isConfirmed = registration?.status == "CONFIRMED"
        val canCancel = isConfirmed &&
            registration?.userId == profile?.userId &&
            (status == TournamentStatus.UPCOMING || status == TournamentStatus.REGISTRATION_OPEN)

        val eligibleTeams = myTeams.filter {
            it.captainId == profile?.userId && it.parsedMode == mode
        }
        val activeSelectedTeam = eligibleTeams.firstOrNull { it.id == selectedTeamId } ?: eligibleTeams.firstOrNull()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(modifier = Modifier.height(200.dp)) {
                TournamentBannerImage(
                    bannerUrl = tournament.bannerUrl,
                    bannerKey = tournament.bannerKey,
                    contentDescription = tournament.name,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, ArenaBlack)))
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(label = mode.label, color = modeColor(mode))
                        StatusPill(label = status.label, color = tournamentStatusColor(status))
                        if (isConfirmed) {
                            StatusPill(label = "CONFIRMED", color = EmeraldLive)
                        }
                    }
                    Text(tournament.name, style = MaterialTheme.typography.headlineLarge, color = CrispWhite)
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Key Specs Card
                ArenaNeonCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DetailInfoRow(Icons.Default.LocationOn, "Map", tournament.map, ElectricBlue)
                        DetailInfoRow(Icons.Default.Schedule, "Match Schedule", "${tournament.matchDate} at ${tournament.matchTime}", NeonPurpleLight)
                        DetailInfoRow(Icons.Default.Info, "Registration Window", "${tournament.registrationStart} to ${tournament.registrationEnd}", MutedSteel)
                        if (tournament.prizePool.isNotBlank()) {
                            DetailInfoRow(Icons.Default.EmojiEvents, "Prize Pool", tournament.prizePool, GoldRank)
                        }

                        val ratio = if (tournament.totalSlots > 0) {
                            (tournament.registeredSlots.toFloat() / tournament.totalSlots.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Registered: ${tournament.registeredSlots} / ${tournament.totalSlots}", style = MaterialTheme.typography.labelLarge, color = CrispWhite)
                                Text("${tournament.availableSlots} slots remaining", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = NeonPurple,
                                trackColor = ArenaSurfaceElevated
                            )
                        }
                    }
                }

                // Description & Rules
                if (tournament.description.isNotBlank()) {
                    ArenaNeonCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("OVERVIEW", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
                            Text(tournament.description, style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
                        }
                    }
                }

                ArenaNeonCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("OFFICIAL RULES", style = MaterialTheme.typography.titleMedium, color = NeonPurpleLight)
                        Text(
                            text = tournament.rules.ifBlank { "Standard FF ARENA fair-play guidelines apply. No third-party tools or teaming." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSteel
                        )
                    }
                }

                // Registration Action Card
                ArenaNeonCard(
                    borderColor = if (isConfirmed) EmeraldLive.copy(alpha = 0.6f) else NeonPurple.copy(alpha = 0.6f)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when {
                            isConfirmed -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldLive)
                                    Text(
                                        text = if (registration?.teamName != null) {
                                            "Registered with ${registration.teamName}"
                                        } else {
                                            "Your slot is confirmed!"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EmeraldLive
                                    )
                                }
                                Text(
                                    text = "Private Room ID & Password will appear in My Matches once released by the admin.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSteel
                                )
                                if (canCancel) {
                                    SecondaryBlueButton(
                                        text = "Cancel Registration",
                                        onClick = { showCancelDialog = true },
                                        enabled = !isBusy,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("cancel_registration_button")
                                    )
                                }
                            }
                            registration?.status == "REJECTED" -> {
                                Text("Registration rejected by tournament admin.", style = MaterialTheme.typography.titleMedium, color = CrimsonAlert)
                            }
                            status != TournamentStatus.REGISTRATION_OPEN -> {
                                Text("Registration is currently ${status.label}.", style = MaterialTheme.typography.titleMedium, color = AmberWarning)
                            }
                            tournament.availableSlots <= 0 -> {
                                Text("This tournament has reached maximum capacity.", style = MaterialTheme.typography.titleMedium, color = CrimsonAlert)
                            }
                            profile == null -> {
                                Text("Loading player profile...", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                            }
                            profile.accountStatus != "ACTIVE" -> {
                                Text("Account suspended. Contact support for assistance.", style = MaterialTheme.typography.titleMedium, color = CrimsonAlert)
                            }
                            mode == TournamentMode.SOLO -> {
                                Text("Solo Entry (1 Player)", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                                PrimaryNeonButton(
                                    text = if (isBusy) "Registering..." else "Register Now (Solo)",
                                    onClick = { onRegisterSolo(tournament, profile) },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_solo_button")
                                )
                            }
                            else -> {
                                Text(
                                    text = "Select ${mode.label} Team (${mode.requiredSize} players required)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CrispWhite
                                )
                                if (eligibleTeams.isEmpty()) {
                                    Text(
                                        text = "You must be the captain of a ${mode.label} team to register.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedSteel
                                    )
                                    SecondaryBlueButton(
                                        text = "Create or Manage Team",
                                        icon = Icons.Default.Groups,
                                        onClick = onOpenTeams,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    eligibleTeams.forEach { team ->
                                        val isFull = team.memberUids.size == mode.requiredSize
                                        Surface(
                                            onClick = { selectedTeamId = team.id },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (activeSelectedTeam?.id == team.id) NeonPurple.copy(alpha = 0.16f) else ArenaSurface,
                                            border = BorderStroke(1.dp, if (activeSelectedTeam?.id == team.id) NeonPurple else ArenaBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                RadioButton(
                                                    selected = activeSelectedTeam?.id == team.id,
                                                    onClick = { selectedTeamId = team.id },
                                                    colors = RadioButtonDefaults.colors(selectedColor = NeonPurple)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("[${team.tag}] ${team.name}", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                                                    Text(
                                                        text = "${team.memberUids.size}/${mode.requiredSize} players ${if (isFull) "• Ready" else "• Incomplete"}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isFull) EmeraldLive else AmberWarning
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    val teamReady = activeSelectedTeam != null && activeSelectedTeam.memberUids.size == mode.requiredSize
                                    PrimaryNeonButton(
                                        text = if (isBusy) "Registering Team..." else "Register Selected Team",
                                        onClick = { activeSelectedTeam?.let { onRegisterTeam(tournament, it, profile) } },
                                        enabled = !isBusy && teamReady,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("register_team_button")
                                    )
                                    if (!teamReady) {
                                        SecondaryBlueButton(
                                            text = "Invite Teammates in My Teams",
                                            icon = Icons.Default.Groups,
                                            onClick = onOpenTeams,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showCancelDialog && registration != null) {
        ArenaConfirmDialog(
            title = "Cancel Registration?",
            message = "Your slot in ${tournament?.name ?: "this tournament"} will be released immediately.",
            confirmText = "Cancel Slot",
            isDestructive = true,
            onConfirm = {
                showCancelDialog = false
                onCancelRegistration(registration)
            },
            onDismiss = { showCancelDialog = false }
        )
    }
}

@Composable
private fun DetailInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    tint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MutedSteel)
            Text(value, style = MaterialTheme.typography.bodyLarge, color = CrispWhite)
        }
    }
}
