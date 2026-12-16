package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.AccountBalanceWallet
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.payment.PaymentGatewayClient
import com.example.data.repository.ArenaRepository
import com.example.data.sync.BotSyncClient
import com.example.data.sync.SpectatorChecklistStore
import com.example.data.sync.SpectatorPlaybookCatalog
import com.example.ui.screens.ArenaLobbyScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HostRoomSheet
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.ModeratorSyncConsoleScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RoomDetailScreen
import com.example.ui.screens.SpectatorPlaybookScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.GunmetalSurface
import com.example.ui.theme.ScarDropTheme
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCharcoal
import com.example.ui.theme.TacticalSilver
import com.example.ui.viewmodel.MainArenaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_ARENA = "arena"
const val ROUTE_LEADERBOARD = "leaderboard"
const val ROUTE_WALLET = "wallet"
const val ROUTE_PROFILE = "profile"
const val ROUTE_ROOM_DETAIL = "room/{tournamentId}"
const val ROUTE_MOD_CONSOLE = "mod_console"
const val ROUTE_SPECTATOR_PLAYBOOK = "spectator_playbook"

private data class TopNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopNavItems = listOf(
    TopNavItem(ROUTE_ARENA, R.string.nav_arena, Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports),
    TopNavItem(ROUTE_LEADERBOARD, R.string.nav_leaderboard, Icons.Filled.Leaderboard, Icons.Outlined.Leaderboard),
    TopNavItem(ROUTE_WALLET, R.string.nav_wallet, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    TopNavItem(ROUTE_PROFILE, R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScarDropTheme {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedArenaShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "Operator",
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedArenaShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?
) {
    val viewModel: MainArenaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainArenaViewModel(
                    repository = ArenaRepository(db),
                    paymentClient = PaymentGatewayClient(),
                    botSyncClient = BotSyncClient(),
                    checklistStore = SpectatorChecklistStore(app.applicationContext),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName
                )
            }
        }
    )

    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val tournamentsState by viewModel.tournamentsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val selectedTournamentState by viewModel.selectedTournamentState.collectAsStateWithLifecycle()
    val selectedEntriesState by viewModel.selectedEntriesState.collectAsStateWithLifecycle()
    val roomCredentials by viewModel.roomCredentials.collectAsStateWithLifecycle()
    val credentialsLoading by viewModel.credentialsLoading.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val isModerator by viewModel.isModeratorState.collectAsStateWithLifecycle()
    val moderators by viewModel.moderatorsState.collectAsStateWithLifecycle()
    val botSyncLogs by viewModel.botSyncLogsState.collectAsStateWithLifecycle()
    val spectatorChecklist by viewModel.spectatorChecklistState.collectAsStateWithLifecycle()
    val isScanningOrSyncing by viewModel.isScanningOrSyncing.collectAsStateWithLifecycle()
    val parsedTelemetry by viewModel.parsedTelemetry.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val appContext = androidx.compose.ui.platform.LocalContext.current

    val userProfile = (userProfileState as? com.example.data.model.UiState.Success)?.data
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in TopNavItems.map { it.route }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showHostRoomSheet by remember { mutableStateOf(false) }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(TacticalCharcoal)
    ) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = TacticalCharcoal,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useNavRail) {
                    NavigationBar(
                        containerColor = GunmetalSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        TopNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = TacticalAmber,
                                    selectedTextColor = TacticalAmber,
                                    indicatorColor = AmberMuted,
                                    unselectedIconColor = TacticalSilver,
                                    unselectedTextColor = TacticalSilver
                                ),
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                if (showTopLevelNav && useNavRail) {
                    NavigationRail(
                        containerColor = GunmetalSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TopNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = TacticalAmber,
                                    selectedTextColor = TacticalAmber,
                                    indicatorColor = AmberMuted,
                                    unselectedIconColor = TacticalSilver,
                                    unselectedTextColor = TacticalSilver
                                ),
                                modifier = Modifier.testTag("rail_${item.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_ARENA,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    composable(ROUTE_ARENA) {
                        ArenaLobbyScreen(
                            tournamentsState = tournamentsState,
                            userProfile = userProfile,
                            currentUserId = currentUserId,
                            onSelectTournament = { tid ->
                                viewModel.selectTournament(tid)
                                navController.navigate("room/$tid")
                            },
                            onOpenHostSheet = { showHostRoomSheet = true },
                            onNavigateToWallet = { navigateTopLevel(ROUTE_WALLET) },
                            onNavigateToProfile = {
                                scope.launch {
                                    if (userProfile?.hasLinkedScarfallId != true) {
                                        snackbarHostState.showSnackbar("Link your ScarFall IGN & UID first.")
                                    }
                                }
                                navigateTopLevel(ROUTE_PROFILE)
                            }
                        )
                    }

                    composable(ROUTE_LEADERBOARD) {
                        LeaderboardScreen(
                            leaderboardState = leaderboardState,
                            currentUserId = currentUserId,
                            onNavigateToProfile = { navigateTopLevel(ROUTE_PROFILE) }
                        )
                    }

                    composable(ROUTE_WALLET) {
                        WalletScreen(
                            userProfile = userProfile,
                            transactionsState = transactionsState,
                            gatewayStatus = viewModel.gatewayConfigStatus,
                            isSubmitting = isSubmitting,
                            onTopUp = { amount, gateway, methodLabel ->
                                viewModel.topUpWallet(
                                    currentBalance = userProfile?.coinBalance ?: 0L,
                                    amountCoins = amount,
                                    gateway = gateway,
                                    paymentMethodLabel = methodLabel
                                )
                            },
                            onWithdraw = { amount, dest, gateway ->
                                viewModel.withdrawCoins(
                                    currentBalance = userProfile?.coinBalance ?: 0L,
                                    amountCoins = amount,
                                    destinationHandle = dest,
                                    gateway = gateway
                                )
                            }
                        )
                    }

                    composable(ROUTE_PROFILE) {
                        ProfileScreen(
                            userProfile = userProfile,
                            currentUserId = currentUserId,
                            userEmail = userEmail,
                            isModerator = isModerator,
                            isBootstrappedAdmin = viewModel.isBootstrappedAdmin,
                            gatewayStatus = viewModel.gatewayConfigStatus,
                            isSubmitting = isSubmitting,
                            onSaveScarfallProfile = { name, ign, sfUid, region ->
                                viewModel.updateScarfallProfile(
                                    displayName = name,
                                    scarfallIgn = ign,
                                    scarfallUid = sfUid,
                                    region = region,
                                    currentProfile = userProfile
                                )
                            },
                            onOpenModeratorConsole = { navController.navigate(ROUTE_MOD_CONSOLE) },
                            onNotifyCopied = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }

                    composable(ROUTE_MOD_CONSOLE) {
                        val allRooms = (tournamentsState as? com.example.data.model.UiState.Success)?.data.orEmpty()
                        ModeratorSyncConsoleScreen(
                            isBootstrappedAdmin = viewModel.isBootstrappedAdmin,
                            tournaments = allRooms,
                            moderators = moderators,
                            botSyncLogs = botSyncLogs,
                            botConfigStatus = viewModel.botSyncConfigStatus,
                            spectatorCompletedCount = SpectatorPlaybookCatalog.checklistSteps.count { it.id in spectatorChecklist },
                            spectatorTotalCount = SpectatorPlaybookCatalog.checklistSteps.size,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onSelectRoomForSync = { tid ->
                                viewModel.selectTournament(tid)
                                navController.navigate("room/$tid")
                            },
                            onOpenSpectatorPlaybook = {
                                navController.navigate(ROUTE_SPECTATOR_PLAYBOOK)
                            },
                            onAddModerator = { targetUid, label ->
                                viewModel.addModerator(targetUid, label)
                            },
                            onRemoveModerator = { targetUid ->
                                viewModel.removeModerator(targetUid)
                            },
                            onNotifyCopied = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }

                    composable(ROUTE_SPECTATOR_PLAYBOOK) {
                        val activeRoom = (selectedTournamentState as? com.example.data.model.UiState.Success)?.data
                        SpectatorPlaybookScreen(
                            completedStepIds = spectatorChecklist,
                            botConfigStatus = viewModel.botSyncConfigStatus,
                            activeRoomTitle = activeRoom?.title,
                            activeRoomCredentials = roomCredentials,
                            onToggleStep = { stepId -> viewModel.toggleSpectatorChecklistStep(stepId) },
                            onResetChecklist = { viewModel.resetSpectatorChecklist() },
                            onNotifyCopied = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = ROUTE_ROOM_DETAIL,
                        arguments = listOf(navArgument("tournamentId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val tid = backStackEntry.arguments?.getString("tournamentId").orEmpty()
                        LaunchedEffect(tid) {
                            if (tid.isNotBlank()) {
                                viewModel.selectTournament(tid)
                            }
                        }
                        RoomDetailScreen(
                            tournamentState = selectedTournamentState,
                            entriesState = selectedEntriesState,
                            roomCredentials = roomCredentials,
                            credentialsLoading = credentialsLoading,
                            userProfile = userProfile,
                            currentUserId = currentUserId,
                            isModerator = isModerator,
                            isSubmitting = isSubmitting,
                            isScanningOrSyncing = isScanningOrSyncing,
                            parsedTelemetry = parsedTelemetry,
                            botConfigStatus = viewModel.botSyncConfigStatus,
                            onBack = {
                                viewModel.selectTournament(null)
                                navController.popBackStack()
                            },
                            onJoinRoom = { room, teammates ->
                                if (userProfile != null) {
                                    viewModel.joinRoom(room, userProfile, teammates)
                                }
                            },
                            onRefreshCredentials = { viewModel.loadRoomCredentials(it) },
                            onUpdateCredentials = { roomId, code, pass ->
                                viewModel.updateRoomCredentials(roomId, code, pass)
                            },
                            onUpdateStatus = { roomId, status ->
                                viewModel.updateTournamentStatus(roomId, status)
                            },
                            onRecordResult = { roomId, entryUid, kills, place, prize ->
                                viewModel.recordEntryResult(roomId, entryUid, kills, place, prize)
                            },
                            onClaimPrize = { room, entry ->
                                if (userProfile != null) {
                                    viewModel.claimPrize(room, entry, userProfile)
                                }
                            },
                            onClaimRefund = { room, entry ->
                                if (userProfile != null) {
                                    viewModel.claimRefund(room, entry, userProfile)
                                }
                            },
                            onScanScreenshot = { uri ->
                                viewModel.scanScreenshot(appContext, uri)
                            },
                            onPullBotSync = { roomId ->
                                viewModel.pullBotRoomSync(roomId)
                            },
                            onParseManualJson = { rawJson ->
                                viewModel.parseManualBotJson(rawJson)
                            },
                            onClearTelemetry = {
                                viewModel.clearParsedTelemetry()
                            },
                            onApplyLiveSync = { room, code, pass, slots, status, scores, entries, source, onDone ->
                                viewModel.applyLiveRoomSync(
                                    tournament = room,
                                    roomCode = code,
                                    roomPassword = pass,
                                    filledSlots = slots,
                                    status = status,
                                    scoreRows = scores,
                                    currentEntries = entries,
                                    source = source,
                                    onApplied = onDone
                                )
                            },
                            onNavigateToProfile = { navigateTopLevel(ROUTE_PROFILE) },
                            onNavigateToWallet = { navigateTopLevel(ROUTE_WALLET) },
                            onOpenSpectatorPlaybook = { navController.navigate(ROUTE_SPECTATOR_PLAYBOOK) },
                            onNotifyCopied = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showHostRoomSheet && userProfile != null) {
        HostRoomSheet(
            userProfile = userProfile,
            isSubmitting = isSubmitting,
            onDismiss = { showHostRoomSheet = false },
            onCreateRoom = { title, hostIgn, format, mapName, entryFee, prizePool, perKillBonus, maxSlots, rulesSummary, startTimeMillis, roomCode, roomPassword ->
                viewModel.createRoom(
                    title = title,
                    hostIgn = hostIgn,
                    format = format,
                    mapName = mapName,
                    entryFee = entryFee,
                    prizePool = prizePool,
                    perKillBonus = perKillBonus,
                    maxSlots = maxSlots,
                    rulesSummary = rulesSummary,
                    startTimeMillis = startTimeMillis,
                    roomCode = roomCode,
                    roomPassword = roomPassword,
                    onCreated = { tid ->
                        showHostRoomSheet = false
                        viewModel.selectTournament(tid)
                        navController.navigate("room/$tid")
                    }
                )
            }
        )
    }
}
