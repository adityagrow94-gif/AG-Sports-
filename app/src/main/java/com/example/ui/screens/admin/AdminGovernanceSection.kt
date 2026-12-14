package com.example.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminMember
import com.example.data.model.AdminPermission
import com.example.data.model.AdminSession
import com.example.data.model.AppSettings
import com.example.data.model.ArenaMatch
import com.example.data.model.AuditLog
import com.example.data.model.MatchResult
import com.example.data.model.NotificationType
import com.example.data.model.Registration
import com.example.data.model.ReportStatus
import com.example.data.model.SupportReport
import com.example.data.model.UserProfile
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ArenaNeonCard
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GoldRank
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.theme.PrimaryNeonButton
import com.example.ui.theme.SecondaryBlueButton
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.AdminViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminResultsTab(
    adminSession: AdminSession,
    matches: List<ArenaMatch>,
    registrations: List<Registration>,
    results: List<MatchResult>,
    appSettings: AppSettings,
    isBusy: Boolean,
    adminViewModel: AdminViewModel
) {
    var selectedMatch by remember(matches) { mutableStateOf(matches.firstOrNull()) }
    var participantId by remember { mutableStateOf("") }
    var participantName by remember { mutableStateOf("") }
    var participantType by remember { mutableStateOf("PLAYER") }
    var placementText by remember { mutableStateOf("1") }
    var killsText by remember { mutableStateOf("5") }
    var publishNow by remember { mutableStateOf(true) }

    val placementVal = placementText.toIntOrNull()?.coerceIn(1, 100) ?: 1
    val killsVal = killsText.toIntOrNull()?.coerceIn(0, 100) ?: 0
    val calcPlacePts = appSettings.calculatePlacementPoints(placementVal)
    val calcKillPts = killsVal.toLong() * appSettings.pointsPerKill
    val calcTotal = calcPlacePts + calcKillPts

    val matchRegs = registrations.filter {
        selectedMatch != null && it.tournamentId == selectedMatch!!.tournamentId && it.status == "CONFIRMED"
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (adminSession.hasPermission(AdminPermission.PUBLISH_RESULTS)) {
            item {
                ArenaNeonCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("RECORD & PUBLISH MATCH RESULT", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                        if (matches.isEmpty()) {
                            Text("Create a match first before recording results.", color = MutedSteel)
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(matches, key = { it.id }) { m ->
                                    FilterChip(
                                        selected = selectedMatch?.id == m.id,
                                        onClick = { selectedMatch = m },
                                        label = { Text(m.title) }
                                    )
                                }
                            }
                            if (matchRegs.isNotEmpty()) {
                                Text("Quick Pick Confirmed Participant:", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(matchRegs, key = { it.id }) { r ->
                                        val pId = r.teamId ?: r.userId
                                        val pName = r.teamName ?: r.playerName
                                        val pType = if (r.teamId != null) "TEAM" else "PLAYER"
                                        FilterChip(
                                            selected = participantId == pId,
                                            onClick = {
                                                participantId = pId
                                                participantName = pName
                                                participantType = pType
                                            },
                                            label = { Text(pName) }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(value = participantId, onValueChange = { participantId = it.take(128) }, label = { Text("Participant UID or Team ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = participantName, onValueChange = { participantName = it.take(80) }, label = { Text("Player or Team Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = participantType == "PLAYER", onClick = { participantType = "PLAYER" }, label = { Text("PLAYER") })
                                FilterChip(selected = participantType == "TEAM", onClick = { participantType = "TEAM" }, label = { Text("TEAM") })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = placementText, onValueChange = { placementText = it.filter(Char::isDigit).take(3) }, label = { Text("Placement #") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = killsText, onValueChange = { killsText = it.filter(Char::isDigit).take(3) }, label = { Text("Kills") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            Text(
                                text = "Calculated Score: Placement $calcPlacePts + Kills $calcKillPts = $calcTotal PTS",
                                style = MaterialTheme.typography.titleMedium,
                                color = GoldRank
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Publish Immediately & Update Leaderboard", color = CrispWhite)
                                Switch(checked = publishNow, onCheckedChange = { publishNow = it })
                            }
                            PrimaryNeonButton(
                                text = if (publishNow) "Publish Official Result" else "Save Draft Result",
                                enabled = !isBusy && selectedMatch != null && participantId.isNotBlank() && participantName.isNotBlank(),
                                onClick = {
                                    selectedMatch?.let { m ->
                                        adminViewModel.publishMatchResult(
                                            m, participantId.trim(), participantName.trim(),
                                            participantType, placementVal, killsVal, appSettings, publishNow
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        items(results, key = { it.id }) { res ->
            ArenaNeonCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("#${res.placement} ${res.participantName} (${res.kills}K)", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            Text("${res.tournamentName} • ${res.matchTitle}", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                        }
                        StatusPill(
                            label = if (res.published) "${res.totalPoints} PTS • LIVE" else "DRAFT",
                            color = if (res.published) EmeraldLive else AmberWarning
                        )
                    }
                    if (!res.published && adminSession.hasPermission(AdminPermission.PUBLISH_RESULTS)) {
                        val matchObj = matches.find { it.id == res.matchId }
                        if (matchObj != null) {
                            SecondaryBlueButton(
                                text = "Publish Draft to Leaderboard",
                                enabled = !isBusy,
                                onClick = {
                                    adminViewModel.publishMatchResult(
                                        matchObj, res.participantId, res.participantName, res.participantType,
                                        res.placement.toInt(), res.kills.toInt(), appSettings, true
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminNotificationsTab(
    adminSession: AdminSession,
    isBusy: Boolean,
    adminViewModel: AdminViewModel
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(NotificationType.ANNOUNCEMENT) }
    var targetUserId by remember { mutableStateOf("ALL") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ArenaNeonCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("DISPATCH NOTIFICATION", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                    if (!adminSession.hasPermission(AdminPermission.SEND_ANNOUNCEMENTS)) {
                        Text("You do not have permission to send announcements.", color = CrimsonAlert)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                NotificationType.ANNOUNCEMENT,
                                NotificationType.NEW_TOURNAMENT,
                                NotificationType.MATCH_REMINDER,
                                NotificationType.TOURNAMENT_UPDATE
                            ).forEach { nt ->
                                FilterChip(selected = type == nt, onClick = { type = nt }, label = { Text(nt.label) })
                            }
                        }
                        OutlinedTextField(value = targetUserId, onValueChange = { targetUserId = it.take(128) }, label = { Text("Target ('ALL' or Player UID)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = title, onValueChange = { title = it.take(100) }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = body, onValueChange = { body = it.take(500) }, label = { Text("Message") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                        PrimaryNeonButton(
                            text = "Send Notification",
                            enabled = !isBusy && title.isNotBlank() && body.isNotBlank(),
                            onClick = {
                                adminViewModel.sendAnnouncement(title, body, type, targetUserId.ifBlank { "ALL" })
                                title = ""
                                body = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminReportsTab(
    reports: List<SupportReport>,
    isBusy: Boolean,
    adminViewModel: AdminViewModel
) {
    var replyingReport by remember { mutableStateOf<SupportReport?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(reports, key = { it.id }) { report ->
            ArenaNeonCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(report.subject, style = MaterialTheme.typography.titleMedium, color = CrispWhite, modifier = Modifier.weight(1f))
                        StatusPill(label = report.parsedStatus.label, color = ElectricBlue)
                    }
                    Text("From: ${report.userName} • ${report.parsedCategory.label}", style = MaterialTheme.typography.labelSmall, color = NeonPurpleLight)
                    Text(report.description, style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                    if (!report.adminReply.isNullOrBlank()) {
                        Text("Reply: ${report.adminReply}", style = MaterialTheme.typography.bodyMedium, color = EmeraldLive)
                    }
                    SecondaryBlueButton(
                        text = "Respond / Update Status",
                        enabled = !isBusy,
                        onClick = { replyingReport = report },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (replyingReport != null) {
        val rep = replyingReport!!
        var replyText by remember { mutableStateOf(rep.adminReply ?: "") }
        var newStatus by remember { mutableStateOf(rep.parsedStatus) }

        AlertDialog(
            onDismissRequest = { replyingReport = null },
            containerColor = ArenaSurfaceElevated,
            title = { Text("Handle Ticket", color = CrispWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportStatus.entries.forEach { st ->
                            FilterChip(selected = newStatus == st, onClick = { newStatus = st }, label = { Text(st.label, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    OutlinedTextField(value = replyText, onValueChange = { replyText = it.take(1000) }, label = { Text("Admin Reply") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                PrimaryNeonButton(
                    text = "Update",
                    onClick = {
                        replyingReport = null
                        adminViewModel.replyToReport(rep.id, newStatus, replyText)
                    }
                )
            },
            dismissButton = { TextButton(onClick = { replyingReport = null }) { Text("Cancel", color = MutedSteel) } }
        )
    }
}

@Composable
fun AdminManagementTab(
    adminSession: AdminSession,
    admins: List<AdminMember>,
    users: List<UserProfile>,
    auditLogs: List<AuditLog>,
    isBusy: Boolean,
    adminViewModel: AdminViewModel
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingAdmin by remember { mutableStateOf<AdminMember?>(null) }

    if (!adminSession.isOwner) {
        Column(Modifier.padding(24.dp)) {
            Text("Owner privileges required to manage admins or view audit logs.", color = CrimsonAlert)
        }
        return
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            PrimaryNeonButton(
                text = "Add Additional Admin",
                icon = Icons.Default.Add,
                onClick = { showAddDialog = true },
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(admins, key = { it.uid }) { admin ->
            val isOwnerRow = admin.role == "OWNER"
            ArenaNeonCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(admin.displayName, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            Text(admin.email, style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                        }
                        StatusPill(label = "${admin.role} • ${admin.status}", color = if (isOwnerRow) GoldRank else ElectricBlue)
                    }
                    Text("Permissions: ${admin.permissions.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = NeonPurpleLight)
                    if (!isOwnerRow) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            val nextStatus = if (admin.status == "ACTIVE") "SUSPENDED" else "ACTIVE"
                            SecondaryBlueButton(
                                text = if (admin.status == "ACTIVE") "Suspend" else "Activate",
                                enabled = !isBusy,
                                onClick = {
                                    adminViewModel.addOrUpdateAdmin(
                                        admin.uid, admin.email, admin.displayName,
                                        admin.permissions.mapNotNull { runCatching { AdminPermission.valueOf(it) }.getOrNull() },
                                        nextStatus
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { editingAdmin = admin }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Permissions", tint = ElectricBlue)
                            }
                            IconButton(onClick = { adminViewModel.removeAdditionalAdmin(admin.uid) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove Admin", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("AUDIT LOGS (${auditLogs.size})", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
        }
        items(auditLogs.take(30), key = { it.id }) { log ->
            ArenaNeonCard {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${log.action} • ${log.targetType}", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
                    Text("${log.actorRole} (${log.actorEmail}): ${log.details}", style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
                }
            }
        }
    }

    if (showAddDialog || editingAdmin != null) {
        val target = editingAdmin
        var uid by remember(target) { mutableStateOf(target?.uid ?: "") }
        var email by remember(target) { mutableStateOf(target?.email ?: "") }
        var name by remember(target) { mutableStateOf(target?.displayName ?: "") }
        var selectedPerms by remember(target) {
            mutableStateOf(
                target?.permissions?.mapNotNull { runCatching { AdminPermission.valueOf(it) }.getOrNull() }?.toSet()
                    ?: setOf(AdminPermission.CREATE_TOURNAMENTS, AdminPermission.VIEW_REGISTRATIONS)
            )
        }

        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                editingAdmin = null
            },
            containerColor = ArenaSurfaceElevated,
            title = { Text(if (target == null) "Authorize Additional Admin" else "Edit Admin Permissions", color = CrispWhite) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (target == null && users.isNotEmpty()) {
                        Text("Pick from Players (optional):", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                        LazyColumn(modifier = Modifier.height(96.dp)) {
                            items(users, key = { it.userId }) { u ->
                                TextButton(onClick = {
                                    uid = u.userId
                                    email = u.email
                                    name = u.nickname
                                }) {
                                    Text("${u.nickname} (${u.email})", color = CrispWhite)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = uid,
                        onValueChange = { if (target == null) uid = it.trim() },
                        enabled = target == null,
                        label = { Text("User UID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = email, onValueChange = { email = it.trim() }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Permissions", style = MaterialTheme.typography.labelMedium, color = NeonPurpleLight)
                    AdminPermission.entries.forEach { perm ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = selectedPerms.contains(perm),
                                onCheckedChange = { checked ->
                                    selectedPerms = if (checked) selectedPerms + perm else selectedPerms - perm
                                }
                            )
                            Text(perm.label, style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
                        }
                    }
                }
            },
            confirmButton = {
                PrimaryNeonButton(
                    text = if (target == null) "Authorize" else "Save",
                    enabled = uid.isNotBlank() && email.contains("@"),
                    onClick = {
                        val status = target?.status ?: "ACTIVE"
                        showAddDialog = false
                        editingAdmin = null
                        adminViewModel.addOrUpdateAdmin(uid, email, name, selectedPerms.toList(), status)
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddDialog = false
                    editingAdmin = null
                }) { Text("Cancel", color = MutedSteel) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminSettingsTab(
    adminSession: AdminSession,
    appSettings: AppSettings,
    isBusy: Boolean,
    adminViewModel: AdminViewModel
) {
    if (!adminSession.isOwner) {
        Column(Modifier.padding(24.dp)) {
            Text("Only the Arena Owner can modify protected scoring and platform settings.", color = CrimsonAlert)
        }
        return
    }

    var killPoints by remember(appSettings) { mutableStateOf(appSettings.pointsPerKill.toString()) }
    var firstPlace by remember(appSettings) { mutableStateOf(appSettings.calculatePlacementPoints(1).toString()) }
    var secondPlace by remember(appSettings) { mutableStateOf(appSettings.calculatePlacementPoints(2).toString()) }
    var thirdPlace by remember(appSettings) { mutableStateOf(appSettings.calculatePlacementPoints(3).toString()) }
    var tieBreaker by remember(appSettings) { mutableStateOf(appSettings.tieBreakerOrder) }
    var allowTeams by remember(appSettings) { mutableStateOf(appSettings.allowTeamCreation) }
    var supportEmail by remember(appSettings) { mutableStateOf(appSettings.supportEmail) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ArenaNeonCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SCORING & ARENA SETTINGS", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                    OutlinedTextField(value = killPoints, onValueChange = { killPoints = it.filter(Char::isDigit).take(3) }, label = { Text("Points Per Kill") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = firstPlace, onValueChange = { firstPlace = it.filter(Char::isDigit).take(3) }, label = { Text("1st Place") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = secondPlace, onValueChange = { secondPlace = it.filter(Char::isDigit).take(3) }, label = { Text("2nd Place") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = thirdPlace, onValueChange = { thirdPlace = it.filter(Char::isDigit).take(3) }, label = { Text("3rd Place") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Tie-Breaker Rule", style = MaterialTheme.typography.labelMedium, color = MutedSteel)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("WINS_THEN_KILLS", "KILLS_THEN_WINS", "POINTS_ONLY").forEach { opt ->
                            FilterChip(selected = tieBreaker == opt, onClick = { tieBreaker = opt }, label = { Text(opt.replace("_", " ")) })
                        }
                    }
                    OutlinedTextField(value = supportEmail, onValueChange = { supportEmail = it.take(120) }, label = { Text("Support Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Allow Team Creation", color = CrispWhite)
                        Switch(checked = allowTeams, onCheckedChange = { allowTeams = it })
                    }
                    PrimaryNeonButton(
                        text = "Save Settings",
                        enabled = !isBusy,
                        onClick = {
                            val updatedMap = appSettings.placementPoints.toMutableMap()
                            updatedMap["1"] = firstPlace.toLongOrNull() ?: 12L
                            updatedMap["2"] = secondPlace.toLongOrNull() ?: 9L
                            updatedMap["3"] = thirdPlace.toLongOrNull() ?: 8L
                            adminViewModel.saveAppSettings(
                                pointsPerKill = killPoints.toLongOrNull() ?: 1L,
                                placementPoints = updatedMap,
                                tieBreakerOrder = tieBreaker,
                                allowTeamCreation = allowTeams,
                                supportEmail = supportEmail
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
