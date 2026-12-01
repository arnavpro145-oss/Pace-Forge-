package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.repository.AiCoachRepository
import com.example.data.repository.AuthManager
import com.example.data.repository.PaceForgeRepository
import com.example.ui.screens.ActivityDetailScreen
import com.example.ui.screens.AiCoachScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MapsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.RecordScreen
import com.example.ui.theme.ForgeEmber
import com.example.ui.theme.ForgedSlate
import com.example.ui.theme.ObsidianCarbon
import com.example.ui.theme.SlateMuted
import com.example.ui.viewmodel.PaceForgeViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

const val ROUTE_HOME = "home"
const val ROUTE_RECORD = "record"
const val ROUTE_MAPS = "maps"
const val ROUTE_PROGRESS = "progress"
const val ROUTE_PROFILE = "profile"
const val ROUTE_AI_COACH = "ai_coach"
const val ROUTE_ACTIVITY_DETAIL = "activity_detail/{activityId}"

private data class TopLevelDestination(
    val route: String,
    val labelResId: Int,
    val icon: ImageVector,
    val testTag: String
)

private val topLevelDestinations = listOf(
    TopLevelDestination(ROUTE_HOME, R.string.nav_home, Icons.Filled.Home, "nav_home"),
    TopLevelDestination(ROUTE_RECORD, R.string.nav_record, Icons.AutoMirrored.Filled.DirectionsRun, "nav_record"),
    TopLevelDestination(ROUTE_MAPS, R.string.nav_maps, Icons.Filled.Map, "nav_maps"),
    TopLevelDestination(ROUTE_PROGRESS, R.string.nav_progress, Icons.Filled.BarChart, "nav_progress"),
    TopLevelDestination(ROUTE_PROFILE, R.string.nav_profile, Icons.Filled.Person, "nav_profile")
)

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    trySend(currentUser)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun PaceForgeNav() {
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedPaceForgeShell(userId = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedPaceForgeShell(userId: String) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: PaceForgeViewModel = viewModel(
        key = userId,
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = PaceForgeRepository(appContext)
                val ai = AiCoachRepository()
                return PaceForgeViewModel(repo, ai, userId) as T
            }
        }
    )

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val activities by viewModel.activities.collectAsStateWithLifecycle()
    val pagedActivities by viewModel.pagedActivities.collectAsStateWithLifecycle()
    val hasMorePaged by viewModel.hasMorePaged.collectAsStateWithLifecycle()
    val routes by viewModel.routes.collectAsStateWithLifecycle()
    val activePlan by viewModel.activeTrainingPlan.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val liveState by viewModel.liveTrackingState.collectAsStateWithLifecycle()
    val selectedSport by viewModel.selectedSport.collectAsStateWithLifecycle()
    val selectedCalibration by viewModel.selectedSportCalibration.collectAsStateWithLifecycle()
    val runningCalibration by viewModel.runningCalibration.collectAsStateWithLifecycle()
    val cyclingCalibration by viewModel.cyclingCalibration.collectAsStateWithLifecycle()
    val walkingCalibration by viewModel.walkingCalibration.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val aiChatState by viewModel.aiChatState.collectAsStateWithLifecycle()
    val aiPlanState by viewModel.aiPlanState.collectAsStateWithLifecycle()
    val aiActivityState by viewModel.aiActivityAnalysisState.collectAsStateWithLifecycle()
    val pendingFinishReview by viewModel.pendingFinishReview.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in topLevelDestinations.map { it.route }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(syncMessage) {
        val msg = syncMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearSyncBanner()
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = ObsidianCarbon,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = ForgedSlate,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            bottomBar = {
                if (showTopLevelNav && !useNavigationRail) {
                    NavigationBar(containerColor = ForgedSlate) {
                        val currentDest = navBackStackEntry?.destination
                        topLevelDestinations.forEach { dest ->
                            val selected = currentDest?.hierarchy?.any { it.route == dest.route } == true
                            val label = stringResource(dest.labelResId)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(dest.icon, contentDescription = label)
                                },
                                label = { Text(label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ForgeEmber,
                                    selectedTextColor = ForgeEmber,
                                    indicatorColor = ForgeEmber.copy(alpha = 0.18f),
                                    unselectedIconColor = SlateMuted,
                                    unselectedTextColor = SlateMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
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
            ) {
                if (showTopLevelNav && useNavigationRail) {
                    NavigationRail(
                        containerColor = ForgedSlate,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        val currentDest = navBackStackEntry?.destination
                        topLevelDestinations.forEach { dest ->
                            val selected = currentDest?.hierarchy?.any { it.route == dest.route } == true
                            val label = stringResource(dest.labelResId)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ForgeEmber,
                                    selectedTextColor = ForgeEmber,
                                    indicatorColor = ForgeEmber.copy(alpha = 0.18f),
                                    unselectedIconColor = SlateMuted,
                                    unselectedTextColor = SlateMuted
                                ),
                                modifier = Modifier.testTag("${dest.testTag}_rail")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    PaceForgeNavHost(
                        navController = navController,
                        viewModel = viewModel,
                        onNavigateTopLevel = ::navigateTopLevel,
                        onSignOut = {
                            AuthManager.signOut(credentialManager = credentialManager, scope = scope)
                        },
                        onDeleteAccount = {
                            val dataRes = viewModel.deleteAllUserDataBeforeAuthDelete()
                            if (dataRes.isFailure) {
                                dataRes
                            } else {
                                AuthManager.reauthenticateAndDeleteAuthUser(context, credentialManager)
                            }
                        },
                        profile = profile,
                        activities = activities,
                        pagedActivities = pagedActivities,
                        hasMorePaged = hasMorePaged,
                        routes = routes,
                        activePlan = activePlan,
                        chatMessages = chatMessages,
                        appSettings = appSettings,
                        liveState = liveState,
                        selectedSport = selectedSport,
                        selectedCalibration = selectedCalibration,
                        runningCalibration = runningCalibration,
                        cyclingCalibration = cyclingCalibration,
                        walkingCalibration = walkingCalibration,
                        isSyncing = isSyncing,
                        aiChatState = aiChatState,
                        aiPlanState = aiPlanState,
                        aiActivityState = aiActivityState,
                        pendingFinishReview = pendingFinishReview
                    )
                }
            }
        }
    }
}

@Composable
private fun PaceForgeNavHost(
    navController: NavHostController,
    viewModel: PaceForgeViewModel,
    onNavigateTopLevel: (String) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: suspend () -> Result<Unit>,
    profile: com.example.domain.UserProfile?,
    activities: List<com.example.domain.ActivityRecord>,
    pagedActivities: List<com.example.domain.ActivityRecord>,
    hasMorePaged: Boolean,
    routes: List<com.example.domain.SavedRoute>,
    activePlan: com.example.domain.TrainingPlan?,
    chatMessages: List<com.example.domain.ChatMessage>,
    appSettings: com.example.data.local.AppSettings,
    liveState: com.example.domain.LiveTrackingState,
    selectedSport: com.example.domain.SportType,
    selectedCalibration: com.example.domain.AutoPauseCalibration?,
    runningCalibration: com.example.domain.AutoPauseCalibration?,
    cyclingCalibration: com.example.domain.AutoPauseCalibration?,
    walkingCalibration: com.example.domain.AutoPauseCalibration?,
    isSyncing: Boolean,
    aiChatState: com.example.ui.viewmodel.AiTaskState,
    aiPlanState: com.example.ui.viewmodel.AiTaskState,
    aiActivityState: com.example.ui.viewmodel.AiTaskState,
    pendingFinishReview: Boolean
) {
    val context = LocalContext.current

    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME
    ) {
        composable(ROUTE_HOME) {
            HomeScreen(
                profile = profile,
                activities = activities,
                activePlan = activePlan,
                liveState = liveState,
                calibration = selectedCalibration,
                isSyncing = isSyncing,
                onSyncNow = { viewModel.syncNow(silent = false) },
                onNavigateRecord = { onNavigateTopLevel(ROUTE_RECORD) },
                onResumeRecovered = {
                    viewModel.startRecording(context, resumeRecovered = true)
                    onNavigateTopLevel(ROUTE_RECORD)
                },
                onDiscardRecovered = { viewModel.discardRecoverableSession() },
                onOpenActivity = { id -> navController.navigate("activity_detail/$id") },
                onOpenAiCoach = { navController.navigate(ROUTE_AI_COACH) },
                onOpenProfileSettings = { onNavigateTopLevel(ROUTE_PROFILE) }
            )
        }

        composable(ROUTE_RECORD) {
            RecordScreen(
                profile = profile,
                settings = appSettings,
                selectedSport = selectedSport,
                calibration = selectedCalibration,
                liveState = liveState,
                pendingFinishReview = pendingFinishReview,
                onSelectSport = viewModel::selectSport,
                onWarmupGps = { viewModel.startPassiveGpsWarmup(context) },
                onStopWarmupGps = { viewModel.stopPassiveGpsWarmup(context) },
                onStartRecording = { viewModel.startRecording(context, resumeRecovered = false) },
                onPauseRecording = { viewModel.pauseRecording(context) },
                onResumeRecording = { viewModel.resumeRecording(context) },
                onFinishRecording = { viewModel.requestFinishRecording(context) },
                onSaveFinishedWorkout = { title ->
                    viewModel.saveFinishedWorkout(title) { savedId ->
                        navController.navigate("activity_detail/$savedId")
                    }
                },
                onDiscardFinishedWorkout = viewModel::discardFinishedWorkout,
                onToggleAudioCues = viewModel::setAudioCues,
                onUpdateAutoPauseSettings = viewModel::updateAutoPauseSettings
            )
        }

        composable(ROUTE_MAPS) {
            MapsScreen(
                profile = profile,
                settings = appSettings,
                routes = routes,
                activities = activities,
                liveState = liveState,
                onSetMapStyle = viewModel::setMapStyle,
                onSaveCustomRoute = viewModel::saveCustomRoute,
                onToggleFavorite = viewModel::toggleRouteFavorite,
                onDeleteRoute = viewModel::deleteRoute,
                onOpenActivity = { id -> navController.navigate("activity_detail/$id") }
            )
        }

        composable(ROUTE_PROGRESS) {
            ProgressScreen(
                profile = profile,
                allActivities = activities,
                pagedActivities = pagedActivities,
                hasMorePaged = hasMorePaged,
                activePlan = activePlan,
                onLoadMore = { viewModel.loadMoreHistory(reset = false) },
                onOpenActivity = { id -> navController.navigate("activity_detail/$id") },
                onOpenAiCoach = { navController.navigate(ROUTE_AI_COACH) }
            )
        }

        composable(ROUTE_PROFILE) {
            ProfileScreen(
                profile = profile,
                settings = appSettings,
                runningCalibration = runningCalibration,
                cyclingCalibration = cyclingCalibration,
                walkingCalibration = walkingCalibration,
                isSyncing = isSyncing,
                onSaveProfile = viewModel::saveProfile,
                onUpdateAutoPauseSettings = viewModel::updateAutoPauseSettings,
                onUpdateUnitSystem = viewModel::updateUnitSystem,
                onSetAudioCues = viewModel::setAudioCues,
                onSetMapStyle = viewModel::setMapStyle,
                onSetMapEngine = viewModel::setMapEngine,
                onSetAiEnabled = viewModel::setAiEnabled,
                onSyncNow = { viewModel.syncNow(silent = false) },
                onSignOut = onSignOut,
                onDeleteAccount = onDeleteAccount
            )
        }

        composable(ROUTE_AI_COACH) {
            AiCoachScreen(
                profile = profile,
                settings = appSettings,
                messages = chatMessages,
                activePlan = activePlan,
                chatState = aiChatState,
                planState = aiPlanState,
                onBack = { navController.popBackStack() },
                onSendChat = { q -> viewModel.sendChatMessage(q) },
                onRetryChat = viewModel::retryLastChatMessage,
                onClearChat = viewModel::clearChatHistory,
                onEnableAi = { viewModel.setAiEnabled(true) },
                onRetryPlan = viewModel::retryTrainingPlan,
                onGeneratePlan = viewModel::generateTrainingPlan
            )
        }

        composable(
            route = ROUTE_ACTIVITY_DETAIL,
            arguments = listOf(navArgument("activityId") { type = NavType.StringType })
        ) { entry ->
            val activityId = entry.arguments?.getString("activityId") ?: ""
            val activityFlow = remember(activityId) { viewModel.observeActivity(activityId) }
            val activity by activityFlow.collectAsStateWithLifecycle(initialValue = null)

            ActivityDetailScreen(
                activity = activity,
                profile = profile,
                settings = appSettings,
                aiState = aiActivityState,
                onBack = {
                    viewModel.clearAiTaskStates()
                    navController.popBackStack()
                },
                onAnalyze = viewModel::analyzeActivity,
                onEnableAi = { viewModel.setAiEnabled(true) },
                onSaveAsRoute = { title, sport, pts, actId ->
                    viewModel.saveCustomRoute(title, sport, pts, actId)
                },
                onDeleteActivity = { id ->
                    viewModel.deleteActivity(id) {
                        navController.popBackStack()
                    }
                }
            )
        }
    }
}
