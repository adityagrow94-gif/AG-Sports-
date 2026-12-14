package com.example.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminPermission
import com.example.data.model.AdminSession
import com.example.data.model.ArenaMatch
import com.example.data.model.MatchStatus
import com.example.data.model.PrivateMatchDetails
import com.example.data.model.Registration
import com.example.data.model.Team
import com.example.data.model.Tournament
import com.example.data.model.TournamentMode
import com.example.data.model.TournamentStatus
import com.example.data.model.UserProfile
import com.example.ui.theme.ArenaConfirmDialog
import com.example.ui.theme.ArenaNeonCard
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.theme.PrimaryNeonButton
import com.example.ui.theme.SecondaryBlueButton
import com.example.ui.theme.StatusPill
import com.example.ui.theme.matchStatusColor
import com.example.ui.theme.tournamentStatusColor
import com.example.ui.viewmodel.AdminViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminTournamentsTab(
    adminSession: AdminSession,
    tournaments: List<Tournament>,
    isBusy: Boolean,
    adminViewModel: AdminViewModel
) {
    var search by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var editingTournament by remember { mutableStateOf<Tournament?>(null) }
    var deletingTournament by remember { mutableStateOf<Tournament?>(null) }

    val filtered = tournaments.filter {
        search.isBlank() || it.name.contains(search, ignoreCase = true) || it.mode.contains(search, ignoreCase = true)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search tournaments") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                if (adminSession.hasPermission(AdminPermission.CREATE_TOURNAMENTS)) {
                    PrimaryNeonButton(
                        text = "New",
                        icon = Icons.Default.Add,
                        onClick = { showCreate = true }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { t ->
            ArenaNeonCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.name, style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                            Text("${t.mode} • ${t.map} • ${t.registeredSlots}/${t.totalSlots} slots", style = MaterialTheme.typography.bodyMedium, color = ElectricBlue)
                        }
                        StatusPill(label = t.parsedStatus.label, color = tournamentStatusColor(t.parsedStatus))
                    }

                    if (adminSession.hasPermission(AdminPermission.EDIT_TOURNAMENTS)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TournamentStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = t.parsedStatus == st,
                                    onClick = { if (!isBusy) adminViewModel.updateTournamentStatus(t.id, st) },
                                    label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryBlueButton(
                                text = "Edit",
                                icon = Icons.Default.Edit,
                                onClick = { editingTournament = t },
                                modifier = Modifier.weight(1f)
                            )
                            if (adminSession.isOwner) {
                                IconButton(onClick = { deletingTournament = t }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateEditTournamentDialog(
            existing = null,
            onDismiss = { showCreate = false },
            onSaveCreate = { name, desc, mode, map, date, time, regStart, regEnd, slots, prize, rules, bannerKey, bannerUrl, featured, status ->
                showCreate = false
                adminViewModel.createTournament(
                    name, desc, mode, map, date, time, regStart, regEnd,
                    slots, rules, prize, bannerKey, bannerUrl, featured, status
                )
            },
            onSaveEdit = { _, _, _, _, _, _, _, _, _, _ -> }
        )
    }

    if (editingTournament != null) {
        val target = editingTournament!!
        CreateEditTournamentDialog(
            existing = target,
            onDismiss = { editingTournament = null },
            onSaveCreate = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
            onSaveEdit = { id, name, desc, map, date, time, slots, prize, rules, featured ->
                editingTournament = null
                adminViewModel.updateTournamentDetails(id, name, desc, map, date, time, slots, prize, rules, featured)
            }
        )
    }

    if (deletingTournament != null) {
        ArenaConfirmDialog(
            title = "Delete Tournament?",
            message = "Permanently remove ${deletingTournament!!.name}?",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                val id = deletingTournament!!.id
                deletingTournament = null
                adminViewModel.deleteTournament(id)
            },
            onDismiss = { deletingTournament = null }
        )
    }
}

@Composable
private fun CreateEditTournamentDialog(
    existing: Tournament?,
    onDismiss: () -> Unit,
    onSaveCreate: (String, String, TournamentMode, String, String, String, String, String, Long, String, String, String, String?, Boolean, TournamentStatus) -> Unit,
    onSaveEdit: (String, String, String, String, String, String, Long, String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var mode by remember { mutableStateOf(existing?.parsedMode ?: TournamentMode.SOLO) }
    var map by remember { mutableStateOf(existing?.map ?: "BERMUDA") }
    var matchDate by remember { mutableStateOf(existing?.matchDate ?: "2026-12-20") }
    var matchTime by remember { mutableStateOf(existing?.matchTime ?: "20:00") }
    var regStart by remember { mutableStateOf(existing?.registrationStart ?: "2026-12-14") }
    var regEnd by remember { mutableStateOf(existing?.registrationEnd ?: "2026-12-19") }
    var totalSlots by remember { mutableStateOf((existing?.totalSlots ?: 48L).toString()) }
    var prizePool by remember { mutableStateOf(existing?.prizePool ?: "$500 Prize Pool") }
    var rules by remember { mutableStateOf(existing?.rules ?: "Mobile only. Fair play required.") }
    var bannerKey by remember { mutableStateOf(existing?.bannerKey ?: "hero") }
    var bannerUrl by remember { mutableStateOf(existing?.bannerUrl ?: "") }
    var featured by remember { mutableStateOf(existing?.featured ?: true) }
    var status by remember { mutableStateOf(existing?.parsedStatus ?: TournamentStatus.REGISTRATION_OPEN) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaSurfaceElevated,
        title = { Text(if (existing == null) "Create Tournament" else "Edit Tournament", color = CrispWhite) },
        text = {
            Column(
                modifier = Modifier
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(80) }, label = { Text("Tournament Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it.take(1000) }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                if (existing == null) {
                    Text("Mode", style = MaterialTheme.typography.labelMedium, color = MutedSteel)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TournamentMode.entries.forEach { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label) })
                        }
                    }
                    Text("Initial Status", style = MaterialTheme.typography.labelMedium, color = MutedSteel)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(TournamentStatus.UPCOMING, TournamentStatus.REGISTRATION_OPEN).forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                        }
                    }
                }
                OutlinedTextField(value = map, onValueChange = { map = it.take(40) }, label = { Text("Map (BERMUDA / PURGATORY / KALAHARI)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = matchDate, onValueChange = { matchDate = it.take(30) }, label = { Text("Match Date") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = matchTime, onValueChange = { matchTime = it.take(20) }, label = { Text("Match Time") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (existing == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = regStart, onValueChange = { regStart = it.take(30) }, label = { Text("Reg Start") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = regEnd, onValueChange = { regEnd = it.take(30) }, label = { Text("Reg End") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = totalSlots, onValueChange = { totalSlots = it.filter(Char::isDigit).take(3) }, label = { Text("Total Slots") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = prizePool, onValueChange = { prizePool = it.take(60) }, label = { Text("Prize Pool") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = bannerUrl, onValueChange = { bannerUrl = it.take(500) }, label = { Text("Banner Image URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("hero", "battleground", "crest").forEach { key ->
                        FilterChip(selected = bannerKey == key, onClick = { bannerKey = key }, label = { Text(key) })
                    }
                }
                OutlinedTextField(value = rules, onValueChange = { rules = it.take(2000) }, label = { Text("Rules") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Featured on Home Banner", color = CrispWhite)
                    Switch(checked = featured, onCheckedChange = { featured = it })
                }
            }
        },
        confirmButton = {
            val parsedSlots = totalSlots.toLongOrNull()?.coerceIn(2L, 100L) ?: 48L
            PrimaryNeonButton(
                text = if (existing == null) "Create" else "Save",
                enabled = name.trim().length >= 3 && map.trim().length >= 2 && matchDate.isNotBlank() && matchTime.isNotBlank(),
                onClick = {
                    if (existing == null) {
                        onSaveCreate(name, description, mode, map, matchDate, matchTime, regStart, regEnd, parsedSlots, prizePool, rules, bannerKey, bannerUrl.ifBlank { null }, featured, status)
                    } else {
                        onSaveEdit(existing.id, name, description, map, matchDate, matchTime, parsedSlots, prizePool, rules, featured)
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedSteel) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPlayersTab(
    adminSession: AdminSession,
    users: List<UserProfile>,
    isBusy: Boolean,
    adminViewModel: AdminViewModel
) {
    var query by remember { mutableStateOf("") }
    var badgeEditUser by remember { mutableStateOf<UserProfile?>(null) }
    val clipboard = LocalClipboardManager.current

    val filtered = users.filter {
        query.isBlank() || it.nickname.contains(query, true) || it.fullName.contains(query, true) || it.email.contains(query, true) || it.freeFireUid.contains(query, true)
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search players by name, email, or FF UID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        items(filtered, key = { it.userId }) { user ->
            val isActive = user.accountStatus == "ACTIVE"
            ArenaNeonCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${user.nickname} (${user.fullName})", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            Text(user.email, style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                            Text("FF UID: ${user.freeFireUid.ifBlank { "N/A" }} • ${user.totalPoints} PTS • ${user.wins}W", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                        }
                        StatusPill(label = user.accountStatus, color = if (isActive) EmeraldLive else CrimsonAlert)
                    }
                    if (user.badges.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            user.badges.forEach { b -> StatusPill(label = b, color = NeonPurpleLight) }
                        }
                    }
                    if (adminSession.hasPermission(AdminPermission.VIEW_PLAYERS)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryBlueButton(
                                text = if (isActive) "Suspend" else "Activate",
                                enabled = !isBusy,
                                onClick = { adminViewModel.updateUserAccountStatus(user.userId, if (isActive) "SUSPENDED" else "ACTIVE") },
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryBlueButton(
                                text = "Badges",
                                icon = Icons.Default.EmojiEvents,
                                enabled = !isBusy,
                                onClick = { badgeEditUser = user },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { clipboard.setText(AnnotatedString(user.userId)) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy User UID", tint = ElectricBlue)
                            }
                        }
                    }
                }
            }
        }
    }

    if (badgeEditUser != null) {
        val target = badgeEditUser!!
        val presets = listOf("Champion", "MVP", "Top Fragger", "Booyah King", "Verified Pro", "Captain")
        var selectedBadges by remember(target.userId) { mutableStateOf(target.badges.toSet()) }
        var customBadge by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { badgeEditUser = null },
            containerColor = ArenaSurfaceElevated,
            title = { Text("Manage Badges: ${target.nickname}", color = CrispWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        (presets + selectedBadges).distinct().forEach { badge ->
                            FilterChip(
                                selected = selectedBadges.contains(badge),
                                onClick = {
                                    selectedBadges = if (selectedBadges.contains(badge)) selectedBadges - badge else selectedBadges + badge
                                },
                                label = { Text(badge) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customBadge,
                            onValueChange = { customBadge = it.take(32) },
                            label = { Text("Custom Badge") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryBlueButton(
                            text = "Add",
                            enabled = customBadge.isNotBlank(),
                            onClick = {
                                selectedBadges = selectedBadges + customBadge.trim()
                                customBadge = ""
                            }
                        )
                    }
                }
            },
            confirmButton = {
                PrimaryNeonButton(
                    text = "Save Badges",
                    onClick = {
                        val uid = target.userId
                        badgeEditUser = null
                        adminViewModel.updatePlayerBadges(uid, selectedBadges.toList())
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { badgeEditUser = null }) { Text("Cancel", color = MutedSteel) }
            }
        )
    }
}

@Composable
fun AdminTeamsTab(
    adminSession: AdminSession,
    teams: List<Team>,
    isBusy: Boolean,
    adminViewModel: AdminViewModel
) {
    var query by remember { mutableStateOf("") }
    var confirmDisband by remember { mutableStateOf<Team?>(null) }
    val filtered = teams.filter {
        query.isBlank() || it.name.contains(query, true) || it.tag.contains(query, true)
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search teams by name or tag") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        items(filtered, key = { it.id }) { team ->
            ArenaNeonCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("[${team.tag}] ${team.name}", style = MaterialTheme.typography.titleMedium, color = CrispWhite, modifier = Modifier.weight(1f))
                        StatusPill(label = "${team.mode} ${team.memberUids.size}/${team.parsedMode.requiredSize}", color = ElectricBlue)
                    }
                    Text("Members: ${team.memberNames.values.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${team.totalPoints} PTS • ${team.wins} Wins", style = MaterialTheme.typography.labelSmall, color = NeonPurpleLight)
                        if (adminSession.isAdmin) {
                            IconButton(onClick = { if (!isBusy) confirmDisband = team }) {
                                Icon(Icons.Default.Delete, contentDescription = "Disband Team", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDisband != null) {
        ArenaConfirmDialog(
            title = "Disband Team?",
            message = "Remove [${confirmDisband!!.tag}] ${confirmDisband!!.name} permanently?",
            confirmText = "Disband",
            isDestructive = true,
            onConfirm = {
                val id = confirmDisband!!.id
                confirmDisband = null
                adminViewModel.disbandTeam(id)
            },
            onDismiss = { confirmDisband = null }
        )
    }
}

@Composable
fun AdminRegistrationsTab(
    adminSession: AdminSession,
    registrations: List<Registration>,
    isBusy: Boolean,
    adminViewModel: AdminViewModel
) {
    var query by remember { mutableStateOf("") }
    val filtered = registrations.filter {
        query.isBlank() || it.tournamentName.contains(query, true) || it.playerName.contains(query, true) || (it.teamName?.contains(query, true) == true)
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Filter by tournament, player, or team") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        items(filtered, key = { it.id }) { reg ->
            ArenaNeonCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(reg.tournamentName, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            Text("${reg.mode} • ${reg.teamName ?: reg.playerName} (${reg.memberUids.size} members)", style = MaterialTheme.typography.bodyMedium, color = ElectricBlue)
                        }
                        StatusPill(
                            label = reg.status,
                            color = if (reg.status == "CONFIRMED") EmeraldLive else CrimsonAlert
                        )
                    }
                    if (adminSession.hasPermission(AdminPermission.VIEW_REGISTRATIONS)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (reg.status != "CONFIRMED") {
                                PrimaryNeonButton(
                                    text = "Approve",
                                    enabled = !isBusy,
                                    onClick = { adminViewModel.updateRegistrationStatus(reg, "CONFIRMED") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (reg.status == "CONFIRMED") {
                                SecondaryBlueButton(
                                    text = "Reject",
                                    enabled = !isBusy,
                                    onClick = { adminViewModel.updateRegistrationStatus(reg, "REJECTED") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminMatchesTab(
    adminSession: AdminSession,
    tournaments: List<Tournament>,
    registrations: List<Registration>,
    matches: List<ArenaMatch>,
    privateDetails: List<PrivateMatchDetails>,
    isBusy: Boolean,
    adminViewModel: AdminViewModel
) {
    var showCreateMatch by remember { mutableStateOf(false) }
    var roomEditMatch by remember { mutableStateOf<ArenaMatch?>(null) }
    var deletingMatch by remember { mutableStateOf<ArenaMatch?>(null) }
    val roomMap = privateDetails.associateBy { it.matchId }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (adminSession.hasPermission(AdminPermission.MANAGE_MATCHES)) {
            item {
                PrimaryNeonButton(
                    text = "Create Match",
                    icon = Icons.Default.Add,
                    onClick = { showCreateMatch = true },
                    enabled = tournaments.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        items(matches, key = { it.id }) { match ->
            val priv = roomMap[match.id]
            ArenaNeonCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(match.title, style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                            Text("${match.tournamentName} • ${match.map} • ${match.matchDate} ${match.matchTime}", style = MaterialTheme.typography.bodyMedium, color = ElectricBlue)
                        }
                        StatusPill(label = match.parsedStatus.label, color = matchStatusColor(match.parsedStatus))
                    }
                    Text(
                        text = "Eligible Players: ${match.participantUids.size} • Room: ${if (priv?.released == true) "RELEASED (${priv.roomId})" else if (priv != null) "SAVED (Hidden)" else "Not set"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonPurpleLight
                    )

                    if (adminSession.hasPermission(AdminPermission.MANAGE_MATCHES)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MatchStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = match.parsedStatus == st,
                                    onClick = { if (!isBusy) adminViewModel.updateMatchStatus(match.id, st) },
                                    label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SecondaryBlueButton(
                                text = "Configure & Release Room",
                                icon = Icons.Default.VpnKey,
                                onClick = { roomEditMatch = match },
                                modifier = Modifier.weight(1f)
                            )
                            if (adminSession.isOwner) {
                                IconButton(onClick = { deletingMatch = match }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Match", tint = CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateMatch && tournaments.isNotEmpty()) {
        var selectedTournament by remember { mutableStateOf(tournaments.first()) }
        var title by remember { mutableStateOf("Match 1 - Finals") }
        var date by remember { mutableStateOf(selectedTournament.matchDate) }
        var time by remember { mutableStateOf(selectedTournament.matchTime) }
        var releaseTime by remember { mutableStateOf("15 mins before start") }

        AlertDialog(
            onDismissRequest = { showCreateMatch = false },
            containerColor = ArenaSurfaceElevated,
            title = { Text("Create Match", color = CrispWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Select Tournament", style = MaterialTheme.typography.labelMedium, color = MutedSteel)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(tournaments, key = { it.id }) { t ->
                            FilterChip(
                                selected = selectedTournament.id == t.id,
                                onClick = {
                                    selectedTournament = t
                                    date = t.matchDate
                                    time = t.matchTime
                                },
                                label = { Text(t.name) }
                            )
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it.take(80) }, label = { Text("Match Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = date, onValueChange = { date = it.take(30) }, label = { Text("Match Date") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = time, onValueChange = { time = it.take(20) }, label = { Text("Match Time") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = releaseTime, onValueChange = { releaseTime = it.take(40) }, label = { Text("Room Release Time") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                PrimaryNeonButton(
                    text = "Create Match",
                    enabled = title.trim().length >= 2,
                    onClick = {
                        val eligible = registrations
                            .filter { it.tournamentId == selectedTournament.id && it.status == "CONFIRMED" }
                            .flatMap { it.memberUids }
                            .distinct()
                        showCreateMatch = false
                        adminViewModel.createMatch(selectedTournament, title, date, time, releaseTime, eligible)
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showCreateMatch = false }) { Text("Cancel", color = MutedSteel) } }
        )
    }

    if (roomEditMatch != null) {
        val m = roomEditMatch!!
        val existingPriv = roomMap[m.id]
        var roomId by remember { mutableStateOf(existingPriv?.roomId ?: "") }
        var roomPass by remember { mutableStateOf(existingPriv?.roomPassword ?: "") }
        var releaseNow by remember { mutableStateOf(existingPriv?.released ?: false) }

        val confirmedEligible = registrations
            .filter { it.tournamentId == m.tournamentId && it.status == "CONFIRMED" }
            .flatMap { it.memberUids }
            .distinct()
            .ifEmpty { m.participantUids }

        AlertDialog(
            onDismissRequest = { roomEditMatch = null },
            containerColor = ArenaSurfaceElevated,
            title = { Text("Private Room: ${m.title}", color = CrispWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Eligible confirmed players: ${confirmedEligible.size}", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                    OutlinedTextField(value = roomId, onValueChange = { roomId = it.take(64) }, label = { Text("Room ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = roomPass, onValueChange = { roomPass = it.take(64) }, label = { Text("Room Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Release to Eligible Players", color = CrispWhite)
                        Switch(checked = releaseNow, onCheckedChange = { releaseNow = it })
                    }
                }
            },
            confirmButton = {
                PrimaryNeonButton(
                    text = if (releaseNow) "Save & Release" else "Save Hidden",
                    enabled = roomId.isNotBlank() && roomPass.isNotBlank(),
                    onClick = {
                        roomEditMatch = null
                        adminViewModel.saveRoomDetails(m, roomId, roomPass, releaseNow, confirmedEligible)
                    }
                )
            },
            dismissButton = { TextButton(onClick = { roomEditMatch = null }) { Text("Cancel", color = MutedSteel) } }
        )
    }

    if (deletingMatch != null) {
        ArenaConfirmDialog(
            title = "Delete Match?",
            message = "Permanently remove ${deletingMatch!!.title}?",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                val id = deletingMatch!!.id
                deletingMatch = null
                adminViewModel.deleteMatch(id)
            },
            onDismiss = { deletingMatch = null }
        )
    }
}
