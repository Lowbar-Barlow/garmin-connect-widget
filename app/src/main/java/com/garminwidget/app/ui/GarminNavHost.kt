package com.garminwidget.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.glance.appwidget.updateAll
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.garminwidget.app.data.repository.SyncOutcome
import com.garminwidget.app.data.repository.SyncTrigger
import com.garminwidget.app.di.AppContainer
import com.garminwidget.app.model.AuthStatus
import com.garminwidget.app.model.DemoSnapshotFactory
import com.garminwidget.app.model.MetricType
import com.garminwidget.app.model.WidgetConfig
import com.garminwidget.app.ui.screens.CustomizeWidgetScreen
import com.garminwidget.app.ui.screens.DashboardScreen
import com.garminwidget.app.ui.screens.MetricDetailScreen
import com.garminwidget.app.ui.screens.SettingsScreen
import com.garminwidget.app.widget.GarminWidget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed class AppDeepLink {
    data object Dashboard : AppDeepLink()
    data class MetricDetail(val metric: MetricType) : AppDeepLink()
    data object Settings : AppDeepLink()
}

@Composable
fun GarminNavHost(
    container: AppContainer,
    deepLink: AppDeepLink?,
    onDeepLinkConsumed: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    val config by container.configStore.configFlow.collectAsState(initial = WidgetConfig())
    val snapshot by container.repository.snapshotFlow.collectAsState(initial = DemoSnapshotFactory.create())
    val authStatus by container.credentialStore.authStatus.collectAsState(initial = AuthStatus.NOT_CONFIGURED)

    var isSyncing by remember { mutableStateOf(false) }
    var syncError by remember { mutableStateOf<String?>(null) }

    fun refreshWidgets() {
        scope.launch {
            GarminWidget().updateAll(context)
        }
    }

    fun triggerSync(trigger: SyncTrigger) {
        scope.launch {
            isSyncing = true
            syncError = null
            when (val outcome = container.repository.sync(trigger)) {
                is SyncOutcome.Success -> syncError = null
                is SyncOutcome.AuthExpired -> syncError = null
                is SyncOutcome.Error -> syncError = outcome.message
            }
            GarminWidget().updateAll(context)
            isSyncing = false
        }
    }

    LaunchedEffect(Unit) {
        val persistedConfig = container.configStore.configFlow.first()
        val persistedAuth = container.credentialStore.authStatus.first()
        container.syncScheduler.schedulePeriodic(persistedConfig.refreshInterval)
        if (!persistedConfig.demoModeEnabled && persistedAuth == AuthStatus.VALID) {
            triggerSync(SyncTrigger.APP_OPEN)
        }
    }

    LaunchedEffect(deepLink) {
        when (deepLink) {
            is AppDeepLink.Dashboard -> {
                navController.navigate("dashboard") {
                    popUpTo("dashboard") { inclusive = false }
                    launchSingleTop = true
                }
                onDeepLinkConsumed()
            }
            is AppDeepLink.MetricDetail -> {
                navController.navigate("detail/${deepLink.metric.name}") { launchSingleTop = true }
                onDeepLinkConsumed()
            }
            is AppDeepLink.Settings -> {
                navController.navigate("settings") { launchSingleTop = true }
                onDeepLinkConsumed()
            }
            null -> Unit
        }
    }

    NavHost(navController = navController, startDestination = "dashboard") {
        composable("dashboard") {
            DashboardScreen(
                snapshot = snapshot,
                config = config,
                authStatus = authStatus,
                isSyncing = isSyncing,
                errorMessage = syncError,
                onRefresh = { triggerSync(SyncTrigger.MANUAL) },
                onMetricClick = { metric -> navController.navigate("detail/${metric.name}") },
                onOpenCustomize = { navController.navigate("customize") },
                onOpenSettings = { navController.navigate("settings") }
            )
        }

        composable(
            route = "detail/{metricType}",
            arguments = listOf(navArgument("metricType") { type = NavType.StringType })
        ) { entry ->
            val metricName = entry.arguments?.getString("metricType")
            val metric = MetricType.entries.firstOrNull { it.name == metricName } ?: MetricType.SLEEP_SCORE
            MetricDetailScreen(
                metric = metric,
                snapshot = snapshot,
                config = config,
                onBack = { navController.popBackStack() }
            )
        }

        composable("customize") {
            CustomizeWidgetScreen(
                snapshot = snapshot,
                config = config,
                authStatus = authStatus,
                onUpdateSlots = { slots ->
                    scope.launch {
                        container.configStore.updateSlots(slots)
                        GarminWidget().updateAll(context)
                    }
                },
                onUpdateLayout4x3Mode = { mode ->
                    scope.launch {
                        container.configStore.setLayout4x3Mode(mode)
                        GarminWidget().updateAll(context)
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable("settings") {
            SettingsScreen(
                config = config,
                authStatus = authStatus,
                onTestAndSaveKey = { key, region ->
                    val res = container.repository.testAndSaveApiKey(key, region)
                    val currentAuth = container.credentialStore.authStatus.first()
                    if (res.isSuccess || currentAuth == AuthStatus.VALID) {
                        val persistedInterval = container.configStore.configFlow.first().refreshInterval
                        container.syncScheduler.schedulePeriodic(persistedInterval)
                        GarminWidget().updateAll(context)
                    }
                    res.map { }
                },
                onUpdateRegion = { region ->
                    scope.launch {
                        container.configStore.setRegion(region)
                        container.credentialStore.clearCachedJwt()
                    }
                },
                onUpdateRefreshInterval = { interval ->
                    scope.launch {
                        container.configStore.setRefreshInterval(interval)
                        container.syncScheduler.schedulePeriodic(interval)
                    }
                },
                onUpdateUnitSystem = { units ->
                    scope.launch {
                        container.configStore.setUnitSystem(units)
                        GarminWidget().updateAll(context)
                    }
                },
                onUpdateGoals = { activeCal, intensityMin ->
                    scope.launch {
                        container.configStore.setActiveCaloriesGoal(activeCal)
                        container.configStore.setIntensityMinutesGoal(intensityMin)
                        GarminWidget().updateAll(context)
                    }
                },
                onToggleDemoMode = { enabled ->
                    scope.launch {
                        container.configStore.setDemoModeEnabled(enabled)
                        GarminWidget().updateAll(context)
                    }
                },
                onClearCredentials = {
                    scope.launch {
                        container.credentialStore.clearAll()
                        container.snapshotStore.clear()
                        container.configStore.setDemoModeEnabled(true)
                        GarminWidget().updateAll(context)
                    }
                },
                onBack = {
                    refreshWidgets()
                    navController.popBackStack()
                }
            )
        }
    }
}
