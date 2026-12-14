package com.example.ui.screens.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.model.ArenaMatch
import com.example.data.model.MatchResult
import com.example.data.model.MatchStatus
import com.example.data.model.PrivateMatchDetails
import com.example.data.model.Registration
import com.example.data.model.Tournament
import com.example.data.model.UiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ArenaBlack
import com.example.ui.theme.ArenaNeonCard
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.EmptyArenaState
import com.example.ui.theme.GoldRank
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.theme.StatusPill
import com.example.ui.theme.matchStatusColor

@Composable
fun MyMatchesScreen(
    currentUserId: String,
    registrationsState: UiState<List<Registration>>,
    tournamentsState: UiState<List<Tournament>>,
    matchesState: UiState<List<ArenaMatch>>,
    eligibleRoomsState: UiState<List<PrivateMatchDetails>>,
    resultsState: UiState<List<MatchResult>>,
    onOpenTournamentDetail: (String) -> Unit,
    onCopiedMessage: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val clipboard = LocalClipboardManager.current

    val registrations = (registrationsState as? UiState.Success)?.data.orEmpty()
    val confirmedRegs = registrations.filter { it.status == "CONFIRMED" }
    val registeredTournamentIds = confirmedRegs.map { it.tournamentId }.toSet()

    val tournaments = (tournamentsState as? UiState.Success)?.data.orEmpty().associateBy { it.id }
    val matches = (matchesState as? UiState.Success)?.data.orEmpty()
    val myMatches = matches.filter {
        it.participantUids.contains(currentUserId) || registeredTournamentIds.contains(it.tournamentId)
    }

    val roomMap = (eligibleRoomsState as? UiState.Success)?.data.orEmpty().associateBy { it.matchId }
    val results = (resultsState as? UiState.Success)?.data.orEmpty()

    val filteredMatches = when (selectedTab) {
        0 -> myMatches.filter { it.parsedStatus == MatchStatus.SCHEDULED || it.parsedStatus == MatchStatus.LIVE }
        1 -> myMatches.filter { it.parsedStatus == MatchStatus.COMPLETED }
        else -> emptyList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ArenaBlack)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("MY MATCHES", style = MaterialTheme.typography.headlineLarge, color = CrispWhite)
            Text("Room credentials & registered brackets", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ArenaObsidian,
            contentColor = NeonPurpleLight
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Upcoming & Live") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Completed") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Registrations (${registrations.size})") })
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (selectedTab == 2) {
                if (registrations.isEmpty()) {
                    item {
                        EmptyArenaState(
                            title = "No Registrations Yet",
                            subtitle = "Join a Solo, Duo, or Squad tournament to track your entries here.",
                            icon = Icons.Default.SportsEsports
                        )
                    }
                } else {
                    items(registrations, key = { it.id }) { reg ->
                        val t = tournaments[reg.tournamentId]
                        ArenaNeonCard(onClick = { onOpenTournamentDetail(reg.tournamentId) }) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(reg.tournamentName, style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                                    StatusPill(
                                        label = reg.status,
                                        color = if (reg.status == "CONFIRMED") EmeraldLive else AmberWarning
                                    )
                                }
                                Text(
                                    text = "${reg.mode} ${reg.teamName?.let { "• Team $it" } ?: ""}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ElectricBlue
                                )
                                if (t != null) {
                                    Text(
                                        text = "${t.map} • ${t.matchDate} ${t.matchTime} (${t.parsedStatus.label})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedSteel
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (filteredMatches.isEmpty()) {
                    item {
                        EmptyArenaState(
                            title = if (selectedTab == 0) "No Upcoming or Live Matches" else "No Completed Matches",
                            subtitle = "Matches assigned to your registered tournaments will appear here with room info.",
                            icon = Icons.Default.SportsEsports
                        )
                    }
                } else {
                    items(filteredMatches, key = { it.id }) { match ->
                        val room = roomMap[match.id]
                        val matchResults = results.filter { it.matchId == match.id }
                        ArenaNeonCard(
                            borderColor = if (match.parsedStatus == MatchStatus.LIVE) EmeraldLive.copy(alpha = 0.6f) else NeonPurple.copy(alpha = 0.4f)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(match.title, style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                                        Text(match.tournamentName, style = MaterialTheme.typography.bodyMedium, color = ElectricBlue)
                                    }
                                    StatusPill(label = match.parsedStatus.label, color = matchStatusColor(match.parsedStatus))
                                }

                                Text(
                                    text = "${match.mode} • ${match.map} • ${match.matchDate} at ${match.matchTime}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSteel
                                )

                                // Private Room Box
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ArenaSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (room != null) ElectricBlue.copy(alpha = 0.6f) else NeonPurple.copy(alpha = 0.3f)
                                    )
                                ) {
                                    if (room != null) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Icon(Icons.Default.VpnKey, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                                                Text("PRIVATE ROOM CREDENTIALS", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
                                            }
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Column {
                                                    Text("Room ID: ${room.roomId}", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                                                    Text("Password: ${room.roomPassword}", style = MaterialTheme.typography.titleMedium, color = NeonPurpleLight)
                                                }
                                                IconButton(
                                                    onClick = {
                                                        clipboard.setText(AnnotatedString("Room ID: ${room.roomId}\nPassword: ${room.roomPassword}"))
                                                        onCopiedMessage("Room credentials copied")
                                                    }
                                                ) {
                                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy room details", tint = ElectricBlue)
                                                }
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Default.Lock, contentDescription = null, tint = MutedSteel, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = if (match.roomReleased) {
                                                    "Room access is restricted to verified eligible participants."
                                                } else {
                                                    "Room credentials hidden until release (${match.roomReleaseTime.ifBlank { "before match" }})."
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MutedSteel
                                            )
                                        }
                                    }
                                }

                                if (matchResults.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("PUBLISHED RESULTS", style = MaterialTheme.typography.labelLarge, color = GoldRank)
                                        matchResults.sortedBy { it.placement }.take(5).forEach { r ->
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("#${r.placement} ${r.participantName}", style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
                                                Text("${r.kills}K • ${r.totalPoints} PTS", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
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
}
