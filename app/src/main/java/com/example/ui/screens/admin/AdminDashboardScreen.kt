package com.example.ui.screens.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Scoreboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AdminSession
import com.example.data.model.AppSettings
import com.example.data.model.ArenaMatch
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MatchStatus
import com.example.data.model.Team
import com.example.data.model.Tournament
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.ui.screens.player.LeaderboardScreen
import com.example.ui.theme.ArenaBlack
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaNeonCard
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ArenaSurface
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
import com.example.ui.viewmodel.AdminViewModel

enum class AdminSection(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Default.Dashboard),
    TOURNAMENTS("Tournaments", Icons.Default.EmojiEvents),
    PLAYERS("Players", Icons.Default.People),
    TEAMS("Teams", Icons.Default.Groups),
    REGISTRATIONS("Registrations", Icons.Default.HowToReg),
    MATCHES("Matches", Icons.Default.SportsEsports),
    RESULTS("Results", Icons.Default.Scoreboard),
    LEADERBOARD("Leaderboard", Icons.Default.Leaderboard),
    NOTIFICATIONS("Notifications", Icons.Default.Campaign),
    REPORTS("Reports", Icons.Default.Report),
    ADMIN_MANAGEMENT("Admins", Icons.Default.AdminPanelSettings),
    SETTINGS("Settings", Icons.Default.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    adminSession: AdminSession,
    adminViewModel: AdminViewModel,
    tournaments: List<Tournament>,
    teams: List<Team>,
    matches: List<ArenaMatch>,
    leaderboardsState: UiState<List<LeaderboardEntry>>,
    appSettings: AppSettings,
    onBackToPlayerApp: () -> Unit
) {
    BackHandler(onBack = onBackToPlayerApp)

    if (!adminSession.isAdmin) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ArenaBlack),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("ACCESS DENIED", style = MaterialTheme.typography.headlineLarge, color = CrimsonAlert)
                Text("Verified Owner or Admin privileges are required.", color = MutedSteel)
            }
        }
        return
    }

    var currentSection by remember { mutableStateOf(AdminSection.DASHBOARD) }
    val isBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()
    val users = (adminViewModel.allUsers.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val registrations = (adminViewModel.allRegistrations.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val reports = (adminViewModel.allReports.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val allResults = (adminViewModel.allResults.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val privateDetails = (adminViewModel.allPrivateMatchDetails.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val admins = (adminViewModel.allAdmins.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val auditLogs = (adminViewModel.auditLogs.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = ArenaBlack,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ADMIN COMMAND", style = MaterialTheme.typography.titleLarge)
                        StatusPill(
                            label = if (adminSession.isOwner) "OWNER" else "ADMIN",
                            color = if (adminSession.isOwner) GoldRank else ElectricBlue
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackToPlayerApp, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Player App", tint = CrispWhite)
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
            if (isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = NeonPurple)
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AdminSection.entries) { sec ->
                    FilterChip(
                        selected = currentSection == sec,
                        onClick = { currentSection = sec },
                        leadingIcon = { Icon(sec.icon, contentDescription = null) },
                        label = { Text(sec.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonPurple.copy(alpha = 0.25f),
                            selectedLabelColor = CrispWhite,
                            containerColor = ArenaSurface,
                            labelColor = MutedSteel
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = currentSection == sec,
                            borderColor = ArenaBorder,
                            selectedBorderColor = NeonPurple
                        )
                    )
                }
            }

            when (currentSection) {
                AdminSection.DASHBOARD -> {
                    val upcomingCount = tournaments.count {
                        it.parsedStatus == TournamentStatus.UPCOMING || it.parsedStatus == TournamentStatus.REGISTRATION_OPEN
                    }
                    val liveMatchesCount = matches.count { it.parsedStatus == MatchStatus.LIVE }
                    val completedMatchesCount = matches.count { it.parsedStatus == MatchStatus.COMPLETED }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AdminMetricCard("Total Players", users.size.toString(), ElectricBlue, Modifier.weight(1f)) { currentSection = AdminSection.PLAYERS }
                                AdminMetricCard("Tournaments", tournaments.size.toString(), NeonPurpleLight, Modifier.weight(1f)) { currentSection = AdminSection.TOURNAMENTS }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AdminMetricCard("Upcoming", upcomingCount.toString(), GoldRank, Modifier.weight(1f)) { currentSection = AdminSection.TOURNAMENTS }
                                AdminMetricCard("Live Matches", liveMatchesCount.toString(), EmeraldLive, Modifier.weight(1f)) { currentSection = AdminSection.MATCHES }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AdminMetricCard("Completed", completedMatchesCount.toString(), MutedSteel, Modifier.weight(1f)) { currentSection = AdminSection.RESULTS }
                                AdminMetricCard("Registrations", registrations.size.toString(), ElectricBlue, Modifier.weight(1f)) { currentSection = AdminSection.REGISTRATIONS }
                            }
                        }
                        item {
                            ArenaNeonCard(onClick = { currentSection = AdminSection.REPORTS }) {
                                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Open Support Reports", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                                    StatusPill(label = reports.count { it.status == "OPEN" }.toString(), color = CrimsonAlert)
                                }
                            }
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("QUICK COMMANDS", style = MaterialTheme.typography.titleMedium, color = NeonPurpleLight)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    PrimaryNeonButton(
                                        text = "Tournaments",
                                        icon = Icons.Default.EmojiEvents,
                                        onClick = { currentSection = AdminSection.TOURNAMENTS },
                                        modifier = Modifier.weight(1f)
                                    )
                                    SecondaryBlueButton(
                                        text = "Rooms & Matches",
                                        icon = Icons.Default.SportsEsports,
                                        onClick = { currentSection = AdminSection.MATCHES },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SecondaryBlueButton(
                                        text = "Publish Results",
                                        icon = Icons.Default.Scoreboard,
                                        onClick = { currentSection = AdminSection.RESULTS },
                                        modifier = Modifier.weight(1f)
                                    )
                                    SecondaryBlueButton(
                                        text = "Broadcast",
                                        icon = Icons.Default.Campaign,
                                        onClick = { currentSection = AdminSection.NOTIFICATIONS },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
                AdminSection.TOURNAMENTS -> AdminTournamentsTab(adminSession, tournaments, isBusy, adminViewModel)
                AdminSection.PLAYERS -> AdminPlayersTab(adminSession, users, isBusy, adminViewModel)
                AdminSection.TEAMS -> AdminTeamsTab(adminSession, teams, isBusy, adminViewModel)
                AdminSection.REGISTRATIONS -> AdminRegistrationsTab(adminSession, registrations, isBusy, adminViewModel)
                AdminSection.MATCHES -> AdminMatchesTab(adminSession, tournaments, registrations, matches, privateDetails, isBusy, adminViewModel)
                AdminSection.RESULTS -> AdminResultsTab(adminSession, matches, registrations, allResults, appSettings, isBusy, adminViewModel)
                AdminSection.LEADERBOARD -> LeaderboardScreen(
                    leaderboardsState = leaderboardsState,
                    resultsState = UiState.Success(allResults.filter { it.published }),
                    tournamentsState = UiState.Success(tournaments),
                    appSettings = appSettings
                )
                AdminSection.NOTIFICATIONS -> AdminNotificationsTab(adminSession, isBusy, adminViewModel)
                AdminSection.REPORTS -> AdminReportsTab(reports, isBusy, adminViewModel)
                AdminSection.ADMIN_MANAGEMENT -> AdminManagementTab(adminSession, admins, users, auditLogs, isBusy, adminViewModel)
                AdminSection.SETTINGS -> AdminSettingsTab(adminSession, appSettings, isBusy, adminViewModel)
            }
        }
    }
}

@Composable
private fun AdminMetricCard(
    title: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ArenaNeonCard(
        modifier = modifier,
        borderColor = accent.copy(alpha = 0.45f),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.displayLarge, color = accent)
            Text(title, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
        }
    }
}
