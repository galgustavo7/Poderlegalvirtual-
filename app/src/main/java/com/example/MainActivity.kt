package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.BlueprintModalSheet
import com.example.ui.components.SqlSchemaSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpedientesScreen
import com.example.ui.screens.QueuesScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.theme.PoderLegalVirtualTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.PoderLegalViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PoderLegalVirtualTheme {
                PoderLegalApp()
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    NavDestination(AppTab.HOME, R.string.nav_home, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    NavDestination(AppTab.CASES, R.string.nav_cases, Icons.Filled.Gavel, Icons.Outlined.Gavel, "nav_cases"),
    NavDestination(AppTab.QUEUES, R.string.nav_queues, Icons.Filled.Layers, Icons.Outlined.Layers, "nav_queues"),
    NavDestination(AppTab.RULES, R.string.nav_rules, Icons.Filled.Notifications, Icons.Outlined.Notifications, "nav_rules")
)

@Composable
private fun PoderLegalApp(viewModel: PoderLegalViewModel = viewModel()) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val showBlueprint by viewModel.showBlueprint.collectAsStateWithLifecycle()
    val showSqlSchemas by viewModel.showSqlSchemas.collectAsStateWithLifecycle()
    val cacheTelemetry by viewModel.cacheTelemetry.collectAsStateWithLifecycle()
    val totalAcuerdos by viewModel.totalAcuerdosCount.collectAsStateWithLifecycle()
    val sentAlerts by viewModel.sentAlertsCount.collectAsStateWithLifecycle()
    val duplicatesBlocked by viewModel.totalDuplicatesBlocked.collectAsStateWithLifecycle()
    val failedCount by viewModel.failedJobsCount.collectAsStateWithLifecycle()
    val pipelineState by viewModel.pipelineState.collectAsStateWithLifecycle()
    val queueSummaries by viewModel.queueSummaries.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val selectedExpediente by viewModel.selectedExpediente.collectAsStateWithLifecycle()
    val selectedAcuerdos by viewModel.selectedAcuerdos.collectAsStateWithLifecycle()
    val recentJobs by viewModel.recentJobs.collectAsStateWithLifecycle()
    val failedJobs by viewModel.failedJobs.collectAsStateWithLifecycle()
    val workerActive by viewModel.workerActive.collectAsStateWithLifecycle()
    val watchRules by viewModel.watchRules.collectAsStateWithLifecycle()
    val alertLogs by viewModel.alertLogs.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    if (selectedTab != AppTab.HOME) {
        BackHandler { viewModel.selectTab(AppTab.HOME) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = if (useRail) Modifier.navigationBarsPadding() else Modifier
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Destinations.forEach { dest ->
                            val isSelected = selectedTab == dest.tab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    BadgedNavIcon(
                                        dest = dest,
                                        selected = isSelected,
                                        failedCount = failedCount
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Destinations.forEach { dest ->
                            val isSelected = selectedTab == dest.tab
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    BadgedNavIcon(
                                        dest = dest,
                                        selected = isSelected,
                                        failedCount = failedCount
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        AppTab.HOME -> DashboardScreen(
                            cacheTelemetry = cacheTelemetry,
                            totalAcuerdos = totalAcuerdos,
                            sentAlerts = sentAlerts,
                            duplicatesBlocked = duplicatesBlocked,
                            failedCount = failedCount,
                            pipelineState = pipelineState,
                            queueSummaries = queueSummaries,
                            onRunPipeline = viewModel::runFullPipeline,
                            onOpenBlueprint = { viewModel.setBlueprintVisible(true) },
                            onOpenSqlSchemas = { viewModel.setSqlSchemasVisible(true) },
                            onNavigate = viewModel::selectTab
                        )

                        AppTab.CASES -> ExpedientesScreen(
                            searchState = searchState,
                            selectedExpediente = selectedExpediente,
                            selectedAcuerdos = selectedAcuerdos,
                            onQueryChange = viewModel::updateSearchQuery,
                            onSelectMateria = viewModel::selectMateria,
                            onSelectEntidad = viewModel::selectEntidad,
                            onClearFilters = viewModel::clearSearchFilters,
                            onRepeatQuery = viewModel::repeatCachedQuery,
                            onFlushCache = viewModel::flushRedisCache,
                            onPageChange = viewModel::goToPage,
                            onSelectExpediente = viewModel::openExpedienteDetail,
                            onCloseDetail = viewModel::closeExpedienteDetail,
                            onQuickWatch = viewModel::watchExpedienteQuick
                        )

                        AppTab.QUEUES -> QueuesScreen(
                            queueSummaries = queueSummaries,
                            recentJobs = recentJobs,
                            failedJobs = failedJobs,
                            workerActive = workerActive,
                            duplicatesBlocked = duplicatesBlocked,
                            onDispatchSlowBatch = viewModel::dispatchSlowBatch,
                            onDispatchUrgentAlert = viewModel::dispatchUrgentAlert,
                            onInjectDuplicate = viewModel::injectDuplicateRetry,
                            onInjectFailure = viewModel::injectNetworkFailure,
                            onProcessQueueNow = viewModel::processQueueNow,
                            onRetryFailedJob = viewModel::retryFailedJob,
                            onPurgeFailedJob = viewModel::purgeFailedJob,
                            onClearAllFailed = viewModel::clearAllFailedJobs
                        )

                        AppTab.RULES -> RulesScreen(
                            rules = watchRules,
                            alertLogs = alertLogs,
                            onAddRule = viewModel::addWatchRule,
                            onToggleRule = viewModel::toggleWatchRule,
                            onDeleteRule = viewModel::deleteWatchRule,
                            onOpenBlueprint = { viewModel.setBlueprintVisible(true) },
                            onOpenSqlSchemas = { viewModel.setSqlSchemasVisible(true) }
                        )
                    }
                }
            }
        }
    }

    if (showBlueprint) {
        BlueprintModalSheet(onDismiss = { viewModel.setBlueprintVisible(false) })
    }

    if (showSqlSchemas) {
        SqlSchemaSheet(
            onDismiss = { viewModel.setSqlSchemasVisible(false) },
            onCopied = { msg -> viewModel.showMessage(msg) }
        )
    }
}

@Composable
private fun BadgedNavIcon(
    dest: NavDestination,
    selected: Boolean,
    failedCount: Int
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    val label = stringResource(dest.labelRes)
    if (dest.tab == AppTab.QUEUES && failedCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(failedCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}
