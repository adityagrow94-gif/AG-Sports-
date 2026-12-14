package com.example.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Registration
import com.example.data.model.Tournament
import com.example.data.model.TournamentMode
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.ui.theme.ArenaBlack
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaNeonCard
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.EmptyArenaState
import com.example.ui.theme.ErrorArenaCard
import com.example.ui.theme.GoldRank
import com.example.ui.theme.LoadingSkeletonCard
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.PrimaryNeonButton
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TournamentBannerImage
import com.example.ui.theme.modeColor
import com.example.ui.theme.tournamentStatusColor

@Composable
fun TournamentsScreen(
    tournamentsState: UiState<List<Tournament>>,
    registrationsState: UiState<List<Registration>>,
    onOpenTournamentDetail: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf<TournamentMode?>(null) }
    var selectedStatus by remember { mutableStateOf<TournamentStatus?>(null) }

    val regMap = (registrationsState as? UiState.Success)?.data.orEmpty().associateBy { it.tournamentId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ArenaBlack)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "TOURNAMENTS",
                style = MaterialTheme.typography.headlineLarge,
                color = CrispWhite
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search tournament, map, or prize...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ElectricBlue) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonPurple,
                    unfocusedBorderColor = ArenaBorder,
                    focusedContainerColor = ArenaSurface,
                    unfocusedContainerColor = ArenaSurface,
                    focusedTextColor = CrispWhite,
                    unfocusedTextColor = CrispWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tournament_search_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    ModeFilterChip("All Modes", selectedMode == null) { selectedMode = null }
                }
                items(TournamentMode.entries) { mode ->
                    ModeFilterChip(mode.label, selectedMode == mode) {
                        selectedMode = if (selectedMode == mode) null else mode
                    }
                }
                item {
                    ModeFilterChip("Open Only", selectedStatus == TournamentStatus.REGISTRATION_OPEN) {
                        selectedStatus = if (selectedStatus == TournamentStatus.REGISTRATION_OPEN) null else TournamentStatus.REGISTRATION_OPEN
                    }
                }
                item {
                    ModeFilterChip("Live", selectedStatus == TournamentStatus.LIVE) {
                        selectedStatus = if (selectedStatus == TournamentStatus.LIVE) null else TournamentStatus.LIVE
                    }
                }
            }
        }

        when (tournamentsState) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(3) { LoadingSkeletonCard() }
                }
            }
            is UiState.Error -> {
                Box(Modifier.padding(16.dp)) { ErrorArenaCard(tournamentsState.message) }
            }
            is UiState.Success -> {
                val filtered = tournamentsState.data.filter { t ->
                    val q = searchQuery.trim().lowercase()
                    val matchesQuery = q.isBlank() ||
                        t.name.lowercase().contains(q) ||
                        t.map.lowercase().contains(q) ||
                        t.prizePool.lowercase().contains(q)
                    val matchesMode = selectedMode == null || t.parsedMode == selectedMode
                    val matchesStatus = selectedStatus == null || t.parsedStatus == selectedStatus
                    matchesQuery && matchesMode && matchesStatus
                }

                if (filtered.isEmpty()) {
                    Box(Modifier.padding(16.dp)) {
                        EmptyArenaState(
                            title = "No Matching Tournaments",
                            subtitle = "Try clearing filters or check back when admins schedule new brackets.",
                            icon = Icons.Default.EmojiEvents
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(filtered, key = { it.id }) { tournament ->
                            TournamentListCard(
                                tournament = tournament,
                                regStatus = regMap[tournament.id]?.status,
                                onViewDetails = { onOpenTournamentDetail(tournament.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = NeonPurple.copy(alpha = 0.25f),
            selectedLabelColor = CrispWhite,
            containerColor = ArenaSurface,
            labelColor = MutedSteel
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = ArenaBorder,
            selectedBorderColor = NeonPurple
        )
    )
}

@Composable
private fun TournamentListCard(
    tournament: Tournament,
    regStatus: String?,
    onViewDetails: () -> Unit
) {
    val fillRatio = if (tournament.totalSlots > 0) {
        (tournament.registeredSlots.toFloat() / tournament.totalSlots.toFloat()).coerceIn(0f, 1f)
    } else 0f

    ArenaNeonCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tournament_card_${tournament.id}"),
        onClick = onViewDetails
    ) {
        Column {
            Box(modifier = Modifier.height(126.dp)) {
                TournamentBannerImage(
                    bannerUrl = tournament.bannerUrl,
                    bannerKey = tournament.bannerKey,
                    contentDescription = tournament.name,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, ArenaSurface.copy(alpha = 0.94f)))
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusPill(label = tournament.parsedMode.label, color = modeColor(tournament.parsedMode))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (regStatus == "CONFIRMED") {
                            StatusPill(label = "REGISTERED", color = EmeraldLive)
                        }
                        StatusPill(label = tournament.parsedStatus.label, color = tournamentStatusColor(tournament.parsedStatus))
                    }
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tournament.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = CrispWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (tournament.prizePool.isNotBlank()) {
                        Text(
                            text = tournament.prizePool,
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldRank
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                        Text(tournament.map, style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(16.dp))
                        Text("${tournament.matchDate} • ${tournament.matchTime}", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Total Slots: ${tournament.totalSlots} (${tournament.registeredSlots} joined)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSteel
                        )
                        Text(
                            text = "${tournament.availableSlots} available",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlue
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fillRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = NeonPurple,
                        trackColor = ArenaSurfaceElevated
                    )
                }

                PrimaryNeonButton(
                    text = "View Details",
                    onClick = onViewDetails,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
