package com.example.ui.screens.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdminSession
import com.example.data.model.ArenaNotification
import com.example.data.model.MatchResult
import com.example.data.model.PlayerPublic
import com.example.data.model.Registration
import com.example.data.model.Team
import com.example.data.model.Tournament
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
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
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.theme.PrimaryNeonButton
import com.example.ui.theme.SecondaryBlueButton
import com.example.ui.theme.SectionHeader
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TournamentBannerImage
import com.example.ui.theme.UserAvatar
import com.example.ui.theme.modeColor
import com.example.ui.theme.tournamentStatusColor

@Composable
fun HomeScreen(
    userProfileState: UiState<UserProfile?>,
    adminSession: AdminSession,
    tournamentsState: UiState<List<Tournament>>,
    registrationsState: UiState<List<Registration>>,
    publicPlayersState: UiState<List<PlayerPublic>>,
    teamsState: UiState<List<Team>>,
    resultsState: UiState<List<MatchResult>>,
    notificationsState: UiState<List<ArenaNotification>>,
    unreadCount: Int,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenTournaments: () -> Unit,
    onOpenTournamentDetail: (String) -> Unit,
    onOpenTeams: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenAdminPanel: () -> Unit
) {
    val profile = (userProfileState as? UiState.Success)?.data
    val tournaments = (tournamentsState as? UiState.Success)?.data.orEmpty()
    val registrations = (registrationsState as? UiState.Success)?.data.orEmpty()
    val players = (publicPlayersState as? UiState.Success)?.data.orEmpty()
    val teams = (teamsState as? UiState.Success)?.data.orEmpty()
    val results = (resultsState as? UiState.Success)?.data.orEmpty()
    val announcements = (notificationsState as? UiState.Success)?.data
        .orEmpty()
        .filter { it.targetScope == "ALL" }
        .take(5)

    val regMap = registrations.associateBy { it.tournamentId }

    val featuredTournament = tournaments.firstOrNull { it.featured && it.parsedStatus != TournamentStatus.CANCELLED }
        ?: tournaments.firstOrNull { it.parsedStatus == TournamentStatus.REGISTRATION_OPEN }
        ?: tournaments.firstOrNull()

    val liveTournaments = tournaments.filter { it.parsedStatus == TournamentStatus.LIVE }
    val openTournaments = tournaments.filter { it.parsedStatus == TournamentStatus.REGISTRATION_OPEN }
    val upcomingTournaments = tournaments.filter { it.parsedStatus == TournamentStatus.UPCOMING }
    val recentWinners = results.filter { it.placement == 1L }.take(6)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ArenaBlack),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Top Header
        item {
            HomeTopBar(
                profile = profile,
                adminSession = adminSession,
                unreadCount = unreadCount,
                onOpenNotifications = onOpenNotifications,
                onOpenProfile = onOpenProfile,
                onOpenAdminPanel = onOpenAdminPanel
            )
        }

        if (adminSession.isAdmin) {
            item {
                ArenaNeonCard(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("home_admin_command_card"),
                    borderColor = NeonPurpleLight.copy(alpha = 0.7f),
                    onClick = onOpenAdminPanel
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = NeonPurpleLight,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = if (adminSession.isOwner) "OWNER ADMIN PANEL" else "ADMIN PANEL",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = CrispWhite
                                )
                                Text(
                                    text = "Manage tournaments, rooms, players & results",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ElectricBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        StatusPill(label = "OPEN", color = NeonPurpleLight)
                    }
                }
            }
        }

        // Featured Banner
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                when (tournamentsState) {
                    is UiState.Loading -> LoadingSkeletonCard(Modifier.height(210.dp))
                    is UiState.Error -> ErrorArenaCard(tournamentsState.message)
                    is UiState.Success -> {
                        if (featuredTournament != null) {
                            FeaturedTournamentBanner(
                                tournament = featuredTournament,
                                isRegistered = regMap[featuredTournament.id]?.status == "CONFIRMED",
                                onClick = { onOpenTournamentDetail(featuredTournament.id) }
                            )
                        } else {
                            EmptyArenaState(
                                title = "Arena Standby",
                                subtitle = "No tournaments published yet. Check back soon or launch an event from the Admin Panel.",
                                icon = Icons.Default.EmojiEvents,
                                actionLabel = if (adminSession.isAdmin) "Open Admin Panel" else "Browse Tournaments",
                                onAction = if (adminSession.isAdmin) onOpenAdminPanel else onOpenTournaments
                            )
                        }
                    }
                }
            }
        }

        // Quick Action Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SecondaryBlueButton(
                    text = "My Teams",
                    icon = Icons.Default.Groups,
                    onClick = onOpenTeams,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_teams_button")
                )
                SecondaryBlueButton(
                    text = "Support",
                    icon = Icons.Default.SupportAgent,
                    onClick = onOpenSupport,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_support_button")
                )
            }
        }

        // Live Tournaments
        if (liveTournaments.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        SectionHeader("Live Tournaments", "Matches in progress now", "See All", onOpenTournaments)
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(liveTournaments, key = { "live_${it.id}" }) { t ->
                            TournamentHomeCard(
                                tournament = t,
                                regStatus = regMap[t.id]?.status,
                                onViewDetails = { onOpenTournamentDetail(t.id) }
                            )
                        }
                    }
                }
            }
        }

        // Registration Open
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    SectionHeader("Registration Open", "Claim your slot before lock", "View All", onOpenTournaments)
                }
                if (openTournaments.isEmpty()) {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        EmptyArenaState(
                            title = "No Open Registrations",
                            subtitle = "New Solo, Duo, and Squad brackets open here when scheduled.",
                            icon = Icons.Default.EmojiEvents
                        )
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(openTournaments, key = { "open_${it.id}" }) { t ->
                            TournamentHomeCard(
                                tournament = t,
                                regStatus = regMap[t.id]?.status,
                                onViewDetails = { onOpenTournamentDetail(t.id) }
                            )
                        }
                    }
                }
            }
        }

        // Upcoming Tournaments
        if (upcomingTournaments.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        SectionHeader("Upcoming Tournaments", "Prepare your squad", "View All", onOpenTournaments)
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(upcomingTournaments, key = { "upcoming_${it.id}" }) { t ->
                            TournamentHomeCard(
                                tournament = t,
                                regStatus = regMap[t.id]?.status,
                                onViewDetails = { onOpenTournamentDetail(t.id) }
                            )
                        }
                    }
                }
            }
        }

        // Top Players
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader("Top Players", "Highest career arena points")
                if (players.isEmpty()) {
                    Text("Players will appear once profiles and match points are recorded.", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(players.take(10), key = { it.userId }) { player ->
                            ArenaNeonCard(
                                modifier = Modifier.width(154.dp),
                                borderColor = NeonPurple.copy(alpha = 0.35f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    UserAvatar(photoUrl = player.photoUrl, displayName = player.nickname, sizeDp = 48)
                                    Text(
                                        text = player.nickname.ifBlank { "Player" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CrispWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${player.totalPoints} PTS • ${player.wins}W",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElectricBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Featured Teams
        if (teams.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader("Featured Teams", "Verified Duo & Squad rosters", "Manage", onOpenTeams)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(teams.take(8), key = { it.id }) { team ->
                            ArenaNeonCard(
                                modifier = Modifier.width(185.dp),
                                borderColor = ElectricBlue.copy(alpha = 0.35f),
                                onClick = onOpenTeams
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.img_team_crest_1797236036739),
                                        contentDescription = team.name,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "[${team.tag}] ${team.name}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = CrispWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${team.mode} • ${team.memberUids.size}/${team.parsedMode.requiredSize}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonPurpleLight
                                        )
                                        Text(
                                            text = "${team.totalPoints} PTS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricBlue
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Winners & Latest Results
        if (recentWinners.isNotEmpty() || results.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader("Recent Winners & Latest Results", "Official verified match outcomes")
                    (if (recentWinners.isNotEmpty()) recentWinners else results.take(5)).forEach { res ->
                        ArenaNeonCard(borderColor = if (res.placement == 1L) GoldRank.copy(alpha = 0.55f) else ArenaBorder) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "#${res.placement} ${res.participantName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (res.placement == 1L) GoldRank else CrispWhite
                                    )
                                    Text(
                                        text = "${res.tournamentName} • ${res.matchTitle}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedSteel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusPill(
                                    label = "${res.totalPoints} PTS (${res.kills}K)",
                                    color = if (res.placement == 1L) GoldRank else ElectricBlue
                                )
                            }
                        }
                    }
                }
            }
        }

        // Announcements
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader("Announcements", "Official arena dispatches", "All", onOpenNotifications)
                if (announcements.isEmpty()) {
                    ArenaNeonCard {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, tint = NeonPurpleLight)
                            Text("No active announcements right now.", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                        }
                    }
                } else {
                    announcements.forEach { note ->
                        ArenaNeonCard(
                            borderColor = NeonPurple.copy(alpha = 0.4f),
                            onClick = onOpenNotifications
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Campaign, contentDescription = null, tint = NeonPurpleLight, modifier = Modifier.size(18.dp))
                                    Text(note.title, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                                }
                                Text(note.body, style = MaterialTheme.typography.bodyMedium, color = MutedSteel, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    profile: UserProfile?,
    adminSession: AdminSession,
    unreadCount: Int,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAdminPanel: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_arena_emblem_1797236036246),
                contentDescription = "FF ARENA Logo",
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .border(1.dp, NeonPurpleLight, CircleShape),
                contentScale = ContentScale.Crop
            )
            Column {
                Text(
                    text = "FF ARENA",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = CrispWhite
                )
                Text(
                    text = "Hey, ${profile?.nickname?.ifBlank { profile.fullName } ?: "Challenger"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ElectricBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (adminSession.isAdmin) {
                Surface(
                    onClick = onOpenAdminPanel,
                    modifier = Modifier.testTag("open_admin_panel_chip"),
                    shape = RoundedCornerShape(12.dp),
                    color = NeonPurple.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, NeonPurpleLight)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.AdminPanelSettings,
                            contentDescription = "Admin Panel",
                            tint = NeonPurpleLight,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (adminSession.isOwner) "OWNER ADMIN" else "ADMIN",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = CrispWhite
                        )
                    }
                }
            }

            IconButton(
                onClick = onOpenNotifications,
                modifier = Modifier.testTag("notifications_bell_button")
            ) {
                BadgedBox(
                    badge = {
                        if (unreadCount > 0) {
                            Badge(containerColor = NeonPurple, contentColor = CrispWhite) {
                                Text(if (unreadCount > 9) "9+" else unreadCount.toString())
                            }
                        }
                    }
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = CrispWhite)
                }
            }

            Box(
                modifier = Modifier
                    .clickable(onClick = onOpenProfile)
                    .testTag("home_profile_avatar")
            ) {
                UserAvatar(
                    photoUrl = profile?.photoUrl,
                    displayName = profile?.nickname ?: profile?.fullName ?: "A",
                    sizeDp = 38
                )
            }
        }
    }
}

@Composable
private fun FeaturedTournamentBanner(
    tournament: Tournament,
    isRegistered: Boolean,
    onClick: () -> Unit
) {
    ArenaNeonCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("featured_tournament_banner"),
        borderColor = NeonPurple.copy(alpha = 0.7f),
        onClick = onClick
    ) {
        Box(modifier = Modifier.height(220.dp)) {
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
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.25f),
                                ArenaBlack.copy(alpha = 0.92f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(label = tournament.parsedMode.label, color = modeColor(tournament.parsedMode))
                    StatusPill(label = tournament.parsedStatus.label, color = tournamentStatusColor(tournament.parsedStatus))
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tournament.name,
                        style = MaterialTheme.typography.headlineLarge,
                        color = CrispWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "${tournament.map} • ${tournament.matchDate} ${tournament.matchTime}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ElectricBlue
                        )
                        if (tournament.prizePool.isNotBlank()) {
                            Text(
                                text = tournament.prizePool,
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldRank
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${tournament.availableSlots} / ${tournament.totalSlots} slots left",
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedSteel
                        )
                        PrimaryNeonButton(
                            text = if (isRegistered) "Registered ✓" else "Register Now",
                            onClick = onClick,
                            modifier = Modifier.height(40.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TournamentHomeCard(
    tournament: Tournament,
    regStatus: String?,
    onViewDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fillRatio = if (tournament.totalSlots > 0) {
        (tournament.registeredSlots.toFloat() / tournament.totalSlots.toFloat()).coerceIn(0f, 1f)
    } else 0f

    ArenaNeonCard(
        modifier = modifier.width(276.dp),
        borderColor = ArenaBorder,
        containerColor = ArenaSurface,
        onClick = onViewDetails
    ) {
        Column {
            Box(modifier = Modifier.height(106.dp)) {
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
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ArenaSurface.copy(alpha = 0.9f))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusPill(label = tournament.parsedMode.label, color = modeColor(tournament.parsedMode))
                    StatusPill(
                        label = regStatus ?: tournament.parsedStatus.label,
                        color = if (regStatus == "CONFIRMED") EmeraldLive else tournamentStatusColor(tournament.parsedStatus)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = tournament.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(15.dp))
                    Text(tournament.map, style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = NeonPurpleLight, modifier = Modifier.size(15.dp))
                    Text("${tournament.matchDate} ${tournament.matchTime}", style = MaterialTheme.typography.bodyMedium, color = MutedSteel, maxLines = 1)
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Slots: ${tournament.registeredSlots}/${tournament.totalSlots}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSteel
                        )
                        Text(
                            text = "${tournament.availableSlots} open",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlue
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fillRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50)),
                        color = NeonPurple,
                        trackColor = ArenaSurfaceElevated
                    )
                }

                PrimaryNeonButton(
                    text = "View Details",
                    onClick = onViewDetails,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                )
            }
        }
    }
}
