package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.notifications.D4yloNotificationManager
import com.example.ui.D4yloViewModel
import com.example.ui.screens.ActivitiesScreen
import com.example.ui.screens.ActivityDetailSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DynamicSplashScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.D4yloTheme

object D4yloRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_ACTIVITIES = "activities"
    const val ROUTE_INSIGHTS = "insights"
    const val ROUTE_SETTINGS = "settings"
}

private enum class AppRootStage {
    SPLASH,
    LAUNCH_HUB,
    COMPANION_SHELL
}

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopDestinations = listOf(
    TopLevelDestination(
        route = D4yloRoutes.ROUTE_DASHBOARD,
        labelRes = R.string.nav_today,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_tab_today"
    ),
    TopLevelDestination(
        route = D4yloRoutes.ROUTE_ACTIVITIES,
        labelRes = R.string.nav_activities,
        selectedIcon = Icons.Rounded.GridView,
        unselectedIcon = Icons.Outlined.GridView,
        testTag = "nav_tab_activities"
    ),
    TopLevelDestination(
        route = D4yloRoutes.ROUTE_INSIGHTS,
        labelRes = R.string.nav_insights,
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_insights"
    )
)

class MainActivity : ComponentActivity() {

    private val viewModel: D4yloViewModel by viewModels {
        D4yloViewModel.Factory((application as D4yloApplication).container)
    }

    private var openedFromNotification by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLinkIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            var rootStage by rememberSaveable {
                mutableStateOf(
                    if (openedFromNotification) AppRootStage.COMPANION_SHELL else AppRootStage.SPLASH
                )
            }

            LaunchedEffect(openedFromNotification) {
                if (openedFromNotification && uiState.activeItems.isNotEmpty()) {
                    rootStage = AppRootStage.COMPANION_SHELL
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
                onResult = { viewModel.refreshDiagnostics() }
            )

            val requestNotificationPermission: () -> Unit = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.refreshDiagnostics()
                }
            }

            D4yloTheme(themeMode = uiState.preferences.themeMode) {
                AnimatedContent(
                    targetState = rootStage,
                    transitionSpec = {
                        fadeIn(tween(320)) togetherWith fadeOut(tween(240))
                    },
                    label = "d4ylo_root_stage"
                ) { stage ->
                    when (stage) {
                        AppRootStage.SPLASH -> {
                            DynamicSplashScreen(
                                uiState = uiState,
                                onFinished = { rootStage = AppRootStage.LAUNCH_HUB }
                            )
                        }

                        AppRootStage.LAUNCH_HUB -> {
                            OnboardingScreen(
                                uiState = uiState,
                                onActivateAutopilot = { selectedIds ->
                                    if (selectedIds.isNotEmpty()) {
                                        viewModel.completeOnboarding(selectedIds, triggerPulse = true)
                                        requestNotificationPermission()
                                    }
                                },
                                onOpenHomeAndSettings = { selectedIds ->
                                    if (selectedIds.isNotEmpty()) {
                                        viewModel.completeOnboarding(selectedIds, triggerPulse = false)
                                        rootStage = AppRootStage.COMPANION_SHELL
                                    }
                                },
                                onIslandAction = { id, outcome -> viewModel.logInteraction(id, outcome) },
                                onDispatchNotification = { id -> viewModel.sendLiveNotification(id) }
                            )
                        }

                        AppRootStage.COMPANION_SHELL -> {
                            D4yloMainShell(
                                viewModel = viewModel,
                                onBackToLaunchHub = {
                                    openedFromNotification = false
                                    rootStage = AppRootStage.LAUNCH_HUB
                                },
                                onRequestNotificationPermission = requestNotificationPermission
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLinkIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDiagnostics()
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val openActivityId = intent?.getStringExtra(D4yloNotificationManager.EXTRA_OPEN_ACTIVITY_ID)
        if (!openActivityId.isNullOrBlank()) {
            openedFromNotification = true
            viewModel.focusActivity(openActivityId)
        }
    }
}

@Composable
private fun D4yloMainShell(
    viewModel: D4yloViewModel,
    onBackToLaunchHub: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: D4yloRoutes.ROUTE_DASHBOARD

    var detailSheetActivityId by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = currentRoute == D4yloRoutes.ROUTE_DASHBOARD) {
        onBackToLaunchHub()
    }

    LaunchedEffect(uiState.focusedActivityId) {
        if (uiState.focusedActivityId != null && currentRoute != D4yloRoutes.ROUTE_DASHBOARD) {
            navController.navigate(D4yloRoutes.ROUTE_DASHBOARD) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val showNavigationChrome = currentRoute != D4yloRoutes.ROUTE_SETTINGS

    val navigateToTopLevel: (String) -> Unit = { route ->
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
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavRail = maxWidth >= 600.dp

        if (useNavRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (showNavigationChrome) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        Spacer(Modifier.weight(1f))
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    D4yloNavHost(
                        navController = navController,
                        viewModel = viewModel,
                        onBackToLaunchHub = onBackToLaunchHub,
                        onOpenDetailSheet = { detailSheetActivityId = it },
                        onNavigateToActivities = { navigateToTopLevel(D4yloRoutes.ROUTE_ACTIVITIES) },
                        onRequestNotificationPermission = onRequestNotificationPermission
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showNavigationChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            TopDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                D4yloNavHost(
                    navController = navController,
                    viewModel = viewModel,
                    onBackToLaunchHub = onBackToLaunchHub,
                    onOpenDetailSheet = { detailSheetActivityId = it },
                    onNavigateToActivities = { navigateToTopLevel(D4yloRoutes.ROUTE_ACTIVITIES) },
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }

    val selectedRoutine = detailSheetActivityId?.let { id ->
        uiState.allRoutines.firstOrNull { it.activityId == id }
    }
    if (selectedRoutine != null) {
        ActivityDetailSheet(
            routine = selectedRoutine,
            onDismiss = { detailSheetActivityId = null },
            onAction = { id, outcome -> viewModel.logInteraction(id, outcome) },
            onSendTestNotification = { id -> viewModel.sendLiveNotification(id) },
            onSaveManualSchedule = { id, slots, priority, autoAdapt ->
                viewModel.updateManualSchedule(id, slots, priority, autoAdapt)
            },
            onRestoreAutopilot = { id -> viewModel.restoreActivityToAutopilot(id) }
        )
    }
}

@Composable
private fun D4yloNavHost(
    navController: androidx.navigation.NavHostController,
    viewModel: D4yloViewModel,
    onBackToLaunchHub: () -> Unit,
    onOpenDetailSheet: (String) -> Unit,
    onNavigateToActivities: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = D4yloRoutes.ROUTE_DASHBOARD,
        modifier = modifier
    ) {
        composable(D4yloRoutes.ROUTE_DASHBOARD) {
            DashboardScreen(
                uiState = uiState,
                onAction = { id, outcome -> viewModel.logInteraction(id, outcome) },
                onDispatchNotification = { id -> viewModel.sendLiveNotification(id) },
                onSelectActivityDetail = onOpenDetailSheet,
                onFocusActivity = { id -> viewModel.focusActivity(id) },
                onBackToLaunch = onBackToLaunchHub,
                onOpenSettings = { navController.navigate(D4yloRoutes.ROUTE_SETTINGS) },
                onOpenActivities = onNavigateToActivities,
                onRequestNotificationPermission = onRequestNotificationPermission
            )
        }
        composable(D4yloRoutes.ROUTE_ACTIVITIES) {
            ActivitiesScreen(
                uiState = uiState,
                onToggleActivity = { id, enabled -> viewModel.toggleActivity(id, enabled) },
                onSelectActivityDetail = onOpenDetailSheet
            )
        }
        composable(D4yloRoutes.ROUTE_INSIGHTS) {
            InsightsScreen(
                uiState = uiState,
                onAction = { id, outcome -> viewModel.logInteraction(id, outcome) },
                onSelectPreviewActivity = { id -> viewModel.playPreviewSound(id) },
                onSendTestNotification = { id -> viewModel.sendLiveNotification(id) }
            )
        }
        composable(D4yloRoutes.ROUTE_SETTINGS) {
            SettingsScreen(
                preferences = uiState.preferences,
                onNavigateBack = { navController.popBackStack() },
                onSetGlobalAutoAdapt = { viewModel.setGlobalAutoAdapt(it) },
                onSetSensitivity = { viewModel.setAdaptationSensitivity(it) },
                onSetQuietHoursEnabled = { viewModel.setQuietHoursEnabled(it) },
                onSetQuietHoursWindow = { start, end -> viewModel.setQuietHoursWindow(start, end) },
                onSetSoundEnabled = { viewModel.setNotificationSound(it) },
                onSetVibrationEnabled = { viewModel.setNotificationVibration(it) },
                onSetSmartCompactStyle = { viewModel.setSmartCompactStyle(it) },
                onSetSnoozeDuration = { viewModel.setSnoozeDuration(it) },
                onSetThemeMode = { viewModel.setThemeMode(it) },
                onRunReconcileNow = { viewModel.runReconcileNow() },
                onResetLearningData = { viewModel.resetLearningData() }
            )
        }
    }
}
