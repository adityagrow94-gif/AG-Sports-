package com.example.ui.screens.player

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MatchResult
import com.example.data.model.Tournament
import com.example.data.model.UiState
import com.example.ui.theme.ArenaBlack
import com.example.ui.theme.ArenaNeonCard
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.BronzeRank
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmptyArenaState
import com.example.ui.theme.GoldRank
import com.example.ui.theme.LoadingSkeletonCard
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.theme.SilverRank
import com.example.ui.theme.StatusPill
import com.example.ui.theme.UserAvatar

@Composable
fun LeaderboardScreen(
    leaderboardsState: UiState<List<LeaderboardEntry>>,
    resultsState: UiState<List<MatchResult>>,
    tournamentsState: UiState<List<Tournament>>,
    appSettings: AppSettings
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedTournamentId by remember { mutableStateOf<String?>(null) }

    val entries = (leaderboardsState as? UiState.Success)?.data.orEmpty()
    val results = (resultsState as? UiState.Success)?.data.orEmpty()
    val tournaments = (tournamentsState as? UiState.Success)?.data.orEmpty()

    val playerBoard = entries.filter { it.scope == "PLAYER" }
    val teamBoard = entries.filter { it.scope == "TEAM" }
    val activeTourId = selectedTournamentId ?: tournaments.firstOrNull()?.id
    val tournamentBoard = entries.filter { it.scope == "TOURNAMENT" && (activeTourId == null || it.tournamentId == activeTourId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ArenaBlack)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("LEADERBOARD", style = MaterialTheme.typography.headlineLarge, color = CrispWhite)
            Text(
                text = "Scoring: ${appSettings.pointsPerKill} pt/kill • 1st = ${appSettings.calculatePlacementPoints(1)} pts • Tie-break: ${appSettings.tieBreakerOrder}",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricBlue
            )
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ArenaObsidian,
            contentColor = NeonPurpleLight
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Players") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Teams") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Events") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Results") })
        }

        when (leaderboardsState) {
            is UiState.Loading -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(3) { LoadingSkeletonCard() }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            if (playerBoard.isEmpty()) {
                                item {
                                    EmptyArenaState(
                                        title = "Player Rankings Pending",
                                        subtitle = "Rankings populate automatically as admins publish official match results.",
                                        icon = Icons.Default.Leaderboard
                                    )
                                }
                            } else {
                                itemsIndexed(playerBoard, key = { _, e -> e.id }) { idx, entry ->
                                    LeaderboardRowCard(rank = idx + 1, entry = entry)
                                }
                            }
                        }
                        1 -> {
                            if (teamBoard.isEmpty()) {
                                item {
                                    EmptyArenaState(
                                        title = "Team Rankings Pending",
                                        subtitle = "Duo & Squad team standings appear here once team match results are published.",
                                        icon = Icons.Default.Leaderboard
                                    )
                                }
                            } else {
                                itemsIndexed(teamBoard, key = { _, e -> e.id }) { idx, entry ->
                                    LeaderboardRowCard(rank = idx + 1, entry = entry)
                                }
                            }
                        }
                        2 -> {
                            if (tournaments.isNotEmpty()) {
                                item {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(tournaments, key = { it.id }) { t ->
                                            FilterChip(
                                                selected = t.id == activeTourId,
                                                onClick = { selectedTournamentId = t.id },
                                                label = { Text(t.name) }
                                            )
                                        }
                                    }
                                }
                            }
                            if (tournamentBoard.isEmpty()) {
                                item {
                                    EmptyArenaState(
                                        title = "No Standings For This Event",
                                        subtitle = "Select another tournament or await published match scores.",
                                        icon = Icons.Default.EmojiEvents
                                    )
                                }
                            } else {
                                itemsIndexed(tournamentBoard, key = { _, e -> e.id }) { idx, entry ->
                                    LeaderboardRowCard(rank = idx + 1, entry = entry)
                                }
                            }
                        }
                        else -> {
                            if (results.isEmpty()) {
                                item {
                                    EmptyArenaState(
                                        title = "No Published Results",
                                        subtitle = "Official match results and winners will appear here once published.",
                                        icon = Icons.Default.EmojiEvents
                                    )
                                }
                            } else {
                                items(results, key = { it.id }) { res ->
                                    ArenaNeonCard(
                                        borderColor = if (res.placement == 1L) GoldRank.copy(alpha = 0.6f) else NeonPurple.copy(alpha = 0.3f)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("#${res.placement} ${res.participantName}", style = MaterialTheme.typography.titleMedium, color = if (res.placement == 1L) GoldRank else CrispWhite)
                                                StatusPill(label = "${res.totalPoints} PTS", color = ElectricBlue)
                                            }
                                            Text("${res.tournamentName} • ${res.matchTitle}", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                                            Text(
                                                text = "Kills: ${res.kills} (${res.killPoints} pts) • Placement: ${res.placementPoints} pts",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeonPurpleLight
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardRowCard(rank: Int, entry: LeaderboardEntry) {
    val rankColor = when (rank) {
        1 -> GoldRank
        2 -> SilverRank
        3 -> BronzeRank
        else -> MutedSteel
    }
    ArenaNeonCard(
        borderColor = if (rank <= 3) rankColor.copy(alpha = 0.6f) else NeonPurple.copy(alpha = 0.25f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = rankColor
                )
            }
            UserAvatar(photoUrl = entry.photoUrl, displayName = entry.entityName, sizeDp = 42)
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.entityName, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                Text(
                    text = "${entry.matchesPlayed}M • ${entry.wins}W • Place: ${entry.placementPoints} • Kills: ${entry.killPoints}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSteel
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${entry.totalPoints}", style = MaterialTheme.typography.titleLarge, color = ElectricBlue)
                Text("PTS", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
            }
        }
    }
}
