package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AdminSession
import com.example.data.model.UiState
import com.example.data.remote.authStateFlow
import com.example.data.remote.signOutUser
import com.example.data.repository.AdminRepository
import com.example.data.repository.PlayerRepository
import com.example.data.repository.TournamentRepository
import com.example.ui.screens.admin.AdminDashboardScreen
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.screens.auth.SplashScreen
import com.example.ui.screens.player.HomeScreen
import com.example.ui.screens.player.LeaderboardScreen
import com.example.ui.screens.player.MyMatchesScreen
import com.example.ui.screens.player.NotificationsScreen
import com.example.ui.screens.player.ProfileScreen
import com.example.ui.screens.player.SupportReportsScreen
import com.example.ui.screens.player.TeamsScreen
import com.example.ui.screens.player.TournamentDetailScreen
import com.example.ui.screens.player.TournamentsScreen
import com.example.ui.theme.ArenaBlack
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.FFArenaTheme
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.viewmodel.ActionFeedback
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.PlayerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class ArenaTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TOURNAMENTS("Tournaments", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_tournaments"),
    MY_MATCHES("My Matches", Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports, "nav_my_matches"),
    LEADERBOARD("Leaderboard", Icons.Filled.Leaderboard, Icons.Outlined.Leaderboard, "nav_leaderboard"),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
}

sealed interface ArenaOverlayRoute {
    data class TournamentDetail(val tournamentId: String) : ArenaOverlayRoute
    data object Teams : ArenaOverlayRoute
    data object Notifications : ArenaOverlayRoute
    data object Support : ArenaOverlayRoute
    data object AdminDashboard : ArenaOverlayRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            FFArenaTheme {
                FFArenaRoot()
            }
        }
    }
}

@Composable
private fun FFArenaRoot() {
    var splashComplete by rememberSaveable { mutableStateOf(false) }
    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    if (!splashComplete) {
        SplashScreen(onFinished = { splashComplete = true })
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            FFArenaAuthenticatedShell(user = user)
        }
    }
}

@Composable
private fun FFArenaAuthenticatedShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val playerViewModel: PlayerViewModel = viewModel(
        key = "player_${user.uid}",
        factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as Application
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                PlayerViewModel(
                    playerRepository = PlayerRepository(db),
                    tournamentRepository = TournamentRepository(db),
                    adminRepository = AdminRepository(db),
                    currentUserId = user.uid,
                    firebaseUser = user
                )
            }
        }
    )

    val userProfileState by playerViewModel.userProfile.collectAsStateWithLifecycle()
    val adminSession by playerViewModel.adminSession.collectAsStateWithLifecycle()
    val tournamentsState by playerViewModel.tournaments.collectAsStateWithLifecycle()
    val registrationsState by playerViewModel.myRegistrations.collectAsStateWithLifecycle()
    val teamsState by playerViewModel.teams.collectAsStateWithLifecycle()
    val invitationsState by playerViewModel.myInvitations.collectAsStateWithLifecycle()
    val publicPlayersState by playerViewModel.publicPlayers.collectAsStateWithLifecycle()
    val matchesState by playerViewModel.matches.collectAsStateWithLifecycle()
    val eligibleRoomsState by playerViewModel.eligibleRoomDetails.collectAsStateWithLifecycle()
    val resultsState by playerViewModel.publishedResults.collectAsStateWithLifecycle()
    val leaderboardsState by playerViewModel.leaderboards.collectAsStateWithLifecycle()
    val notificationsState by playerViewModel.notifications.collectAsStateWithLifecycle()
    val readNotificationIds by playerViewModel.readNotificationIds.collectAsStateWithLifecycle()
    val reportsState by playerViewModel.myReports.collectAsStateWithLifecycle()
    val appSettings by playerViewModel.appSettings.collectAsStateWithLifecycle()
    val isBusy by playerViewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var lastFeedbackError by remember { mutableStateOf(false) }

    LaunchedEffect(playerViewModel) {
        playerViewModel.feedback.collect { event ->
            val msg = when (event) {
                is ActionFeedback.Success -> {
                    lastFeedbackError = false
                    event.message
                }
                is ActionFeedback.Error -> {
                    lastFeedbackError = true
                    event.message
                }
            }
            snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(ArenaTab.HOME) }
    val overlayStack = remember { mutableStateListOf<ArenaOverlayRoute>() }

    val profile = (userProfileState as? UiState.Success)?.data
    val tournaments = (tournamentsState as? UiState.Success)?.data.orEmpty()
    val registrations = (registrationsState as? UiState.Success)?.data.orEmpty()
    val teams = (teamsState as? UiState.Success)?.data.orEmpty()
    val matches = (matchesState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val unreadCount = notifications.count { !readNotificationIds.contains(it.id) }

    val pushOverlay: (ArenaOverlayRoute) -> Unit = { route ->
        if (overlayStack.lastOrNull() != route) {
            overlayStack.add(route)
        }
    }
    val popOverlay: () -> Unit = {
        if (overlayStack.isNotEmpty()) {
            overlayStack.removeAt(overlayStack.lastIndex)
        }
    }

    // Automatically drop AdminDashboard route if admin privileges are revoked
    LaunchedEffect(adminSession.isAdmin) {
        if (!adminSession.isAdmin) {
            overlayStack.removeAll { it is ArenaOverlayRoute.AdminDashboard }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArenaBlack)
    ) {
        val topOverlay = overlayStack.lastOrNull()
        if (topOverlay != null) {
            when (topOverlay) {
                is ArenaOverlayRoute.TournamentDetail -> {
                    TournamentDetailScreen(
                        tournament = tournaments.find { it.id == topOverlay.tournamentId },
                        profile = profile,
                        registration = registrations.find {
                            it.tournamentId == topOverlay.tournamentId && it.status == "CONFIRMED"
                        },
                        myTeams = teams.filter { it.memberUids.contains(user.uid) },
                        isBusy = isBusy,
                        onBack = popOverlay,
                        onRegisterSolo = playerViewModel::registerSolo,
                        onRegisterTeam = playerViewModel::registerTeam,
                        onCancelRegistration = playerViewModel::cancelRegistration,
                        onOpenTeams = { pushOverlay(ArenaOverlayRoute.Teams) }
                    )
                }

                ArenaOverlayRoute.Teams -> {
                    TeamsScreen(
                        currentUserId = user.uid,
                        profile = profile,
                        teamsState = teamsState,
                        invitationsState = invitationsState,
                        publicPlayersState = publicPlayersState,
                        allowTeamCreation = appSettings.allowTeamCreation,
                        isBusy = isBusy,
                        onBack = popOverlay,
                        onCreateTeam = playerViewModel::createTeam,
                        onInvitePlayer = playerViewModel::invitePlayer,
                        onAcceptInvitation = playerViewModel::acceptInvitation,
                        onRejectInvitation = playerViewModel::rejectInvitation,
                        onRemoveMember = playerViewModel::removeTeamMember,
                        onAssignCaptain = playerViewModel::assignCaptain,
                        onLeaveTeam = playerViewModel::leaveTeam,
                        onDisbandTeam = playerViewModel::disbandTeam
                    )
                }

                ArenaOverlayRoute.Notifications -> {
                    NotificationsScreen(
                        notificationsState = notificationsState,
                        readIds = readNotificationIds,
                        onBack = popOverlay,
                        onMarkRead = playerViewModel::markNotificationRead
                    )
                }

                ArenaOverlayRoute.Support -> {
                    SupportReportsScreen(
                        userName = profile?.nickname?.ifBlank { profile.fullName } ?: "Player",
                        reportsState = reportsState,
                        isBusy = isBusy,
                        onBack = popOverlay,
                        onSubmitReport = { cat, subj, desc, relId ->
                            playerViewModel.submitReport(
                                userName = profile?.nickname?.ifBlank { profile.fullName } ?: "Player",
                                category = cat,
                                subject = subj,
                                description = desc,
                                relatedId = relId
                            )
                        }
                    )
                }

                ArenaOverlayRoute.AdminDashboard -> {
                    AdminDashboardHost(
                        userUid = user.uid,
                        adminSession = adminSession,
                        tournaments = tournaments,
                        teams = teams,
                        matches = matches,
                        leaderboardsState = leaderboardsState,
                        appSettings = appSettings,
                        onFeedback = { isError, msg ->
                            lastFeedbackError = isError
                            snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
                        },
                        onBackToPlayerApp = popOverlay
                    )
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                val mainScreenContent: @Composable (Modifier) -> Unit = { contentModifier ->
                    Box(modifier = contentModifier) {
                        when (selectedTab) {
                            ArenaTab.HOME -> HomeScreen(
                                userProfileState = userProfileState,
                                adminSession = adminSession,
                                tournamentsState = tournamentsState,
                                registrationsState = registrationsState,
                                publicPlayersState = publicPlayersState,
                                teamsState = teamsState,
                                resultsState = resultsState,
                                notificationsState = notificationsState,
                                unreadCount = unreadCount,
                                onOpenNotifications = { pushOverlay(ArenaOverlayRoute.Notifications) },
                                onOpenProfile = { selectedTab = ArenaTab.PROFILE },
                                onOpenTournaments = { selectedTab = ArenaTab.TOURNAMENTS },
                                onOpenTournamentDetail = { id -> pushOverlay(ArenaOverlayRoute.TournamentDetail(id)) },
                                onOpenTeams = { pushOverlay(ArenaOverlayRoute.Teams) },
                                onOpenSupport = { pushOverlay(ArenaOverlayRoute.Support) },
                                onOpenAdminPanel = {
                                    if (adminSession.isAdmin) {
                                        pushOverlay(ArenaOverlayRoute.AdminDashboard)
                                    }
                                }
                            )

                            ArenaTab.TOURNAMENTS -> TournamentsScreen(
                                tournamentsState = tournamentsState,
                                registrationsState = registrationsState,
                                onOpenTournamentDetail = { id -> pushOverlay(ArenaOverlayRoute.TournamentDetail(id)) }
                            )

                            ArenaTab.MY_MATCHES -> MyMatchesScreen(
                                currentUserId = user.uid,
                                registrationsState = registrationsState,
                                tournamentsState = tournamentsState,
                                matchesState = matchesState,
                                eligibleRoomsState = eligibleRoomsState,
                                resultsState = resultsState,
                                onOpenTournamentDetail = { id -> pushOverlay(ArenaOverlayRoute.TournamentDetail(id)) },
                                onCopiedMessage = { copiedText ->
                                    scope.launch {
                                        lastFeedbackError = false
                                        snackbarHostState.showSnackbar(
                                            message = copiedText,
                                            duration = SnackbarDuration.Short
                                        )
                                    }
                                }
                            )

                            ArenaTab.LEADERBOARD -> LeaderboardScreen(
                                leaderboardsState = leaderboardsState,
                                resultsState = resultsState,
                                tournamentsState = tournamentsState,
                                appSettings = appSettings
                            )

                            ArenaTab.PROFILE -> ProfileScreen(
                                currentUserId = user.uid,
                                userProfileState = userProfileState,
                                adminSession = adminSession,
                                registrationsState = registrationsState,
                                leaderboardsState = leaderboardsState,
                                resultsState = resultsState,
                                isBusy = isBusy,
                                onUpdateProfile = { fullName, nickname, freeFireUid ->
                                    playerViewModel.updateProfile(fullName, nickname, freeFireUid)
                                },
                                onOpenTeams = { pushOverlay(ArenaOverlayRoute.Teams) },
                                onOpenSupport = { pushOverlay(ArenaOverlayRoute.Support) },
                                onOpenAdminPanel = {
                                    if (adminSession.isAdmin) {
                                        pushOverlay(ArenaOverlayRoute.AdminDashboard)
                                    }
                                },
                                onSignOut = { signOutUser(credentialManager, scope) }
                            )
                        }
                    }
                }

                if (useNavRail) {
                    Scaffold(
                        containerColor = ArenaBlack,
                        contentWindowInsets = WindowInsets.statusBars
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            NavigationRail(
                                containerColor = ArenaObsidian,
                                contentColor = CrispWhite,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                ArenaTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { selectedTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = NeonPurpleLight,
                                            selectedTextColor = CrispWhite,
                                            indicatorColor = NeonPurple.copy(alpha = 0.25f),
                                            unselectedIconColor = MutedSteel,
                                            unselectedTextColor = MutedSteel
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                            mainScreenContent(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                } else {
                    Scaffold(
                        containerColor = ArenaBlack,
                        contentWindowInsets = WindowInsets.statusBars,
                        bottomBar = {
                            NavigationBar(
                                containerColor = ArenaObsidian,
                                tonalElevation = 0.dp
                            ) {
                                ArenaTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { selectedTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = NeonPurpleLight,
                                            selectedTextColor = CrispWhite,
                                            indicatorColor = NeonPurple.copy(alpha = 0.26f),
                                            unselectedIconColor = MutedSteel,
                                            unselectedTextColor = MutedSteel
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        mainScreenContent(
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = if (lastFeedbackError) CrimsonAlert.copy(alpha = 0.92f) else ArenaSurfaceElevated,
                contentColor = CrispWhite,
                actionColor = if (lastFeedbackError) CrispWhite else EmeraldLive,
                shape = MaterialTheme.shapes.medium
            )
        }
    }
}

@Composable
private fun AdminDashboardHost(
    userUid: String,
    adminSession: AdminSession,
    tournaments: List<com.example.data.model.Tournament>,
    teams: List<com.example.data.model.Team>,
    matches: List<com.example.data.model.ArenaMatch>,
    leaderboardsState: UiState<List<com.example.data.model.LeaderboardEntry>>,
    appSettings: com.example.data.model.AppSettings,
    onFeedback: suspend (isError: Boolean, message: String) -> Unit,
    onBackToPlayerApp: () -> Unit
) {
    if (!adminSession.isAdmin) {
        onBackToPlayerApp()
        return
    }

    val adminViewModel: AdminViewModel = viewModel(
        key = "admin_${userUid}_${adminSession.isOwner}",
        factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as Application
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AdminViewModel(
                    adminRepository = AdminRepository(db),
                    currentUserId = userUid,
                    isOwner = adminSession.isOwner
                )
            }
        }
    )

    LaunchedEffect(adminViewModel) {
        adminViewModel.feedback.collect { event ->
            when (event) {
                is ActionFeedback.Success -> onFeedback(false, event.message)
                is ActionFeedback.Error -> onFeedback(true, event.message)
            }
        }
    }

    AdminDashboardScreen(
        adminSession = adminSession,
        adminViewModel = adminViewModel,
        tournaments = tournaments,
        teams = teams,
        matches = matches,
        leaderboardsState = leaderboardsState,
        appSettings = appSettings,
        onBackToPlayerApp = onBackToPlayerApp
    )
}
