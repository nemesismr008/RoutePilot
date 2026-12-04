package com.routepilot.app.ui.navigation

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.service.LiveRouteForegroundService
import com.routepilot.app.ui.components.ContactCustomerDialog
import com.routepilot.app.ui.screens.addressbook.AddressBookScreen
import com.routepilot.app.ui.screens.addressbook.AddressBookViewModel
import com.routepilot.app.ui.screens.help.HelpScreen
import com.routepilot.app.ui.screens.home.HomeScreen
import com.routepilot.app.ui.screens.messaging.MessageTemplatesScreen
import com.routepilot.app.ui.screens.messaging.MessageTemplatesViewModel
import com.routepilot.app.ui.screens.optimizer.OptimizeScreen
import com.routepilot.app.ui.screens.optimizer.OptimizeViewModel
import com.routepilot.app.ui.screens.pod.ProofOfDeliveryScreen
import com.routepilot.app.ui.screens.reports.ReportsScreen
import com.routepilot.app.ui.screens.reports.ReportsViewModel
import com.routepilot.app.ui.screens.routes.CreateEditRouteScreen
import com.routepilot.app.ui.screens.routes.RouteDetailScreen
import com.routepilot.app.ui.screens.routes.RoutesListScreen
import com.routepilot.app.ui.screens.routes.RoutesViewModel
import com.routepilot.app.ui.screens.settings.BackupRestoreScreen
import com.routepilot.app.ui.screens.settings.SettingsScreen
import com.routepilot.app.ui.screens.settings.SettingsViewModel
import com.routepilot.app.ui.screens.stops.BarcodeScannerScreen
import com.routepilot.app.ui.screens.stops.CreateEditStopScreen
import com.routepilot.app.ui.screens.stops.ImportStopsScreen
import com.routepilot.app.ui.screens.stops.StopEditorViewModel
import com.routepilot.app.ui.theme.PilotBlue
import com.routepilot.app.util.NavigationHandoff

@Composable
fun RoutePilotScaffold(
    navController: NavHostController = rememberNavController(),
    startDestination: String = RoutePilotDestinations.HOME
) {
    val context = LocalContext.current
    val routesViewModel: RoutesViewModel = hiltViewModel()
    val stopEditorViewModel: StopEditorViewModel = hiltViewModel()
    val addressBookViewModel: AddressBookViewModel = hiltViewModel()
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val reportsViewModel: ReportsViewModel = hiltViewModel()
    val templatesViewModel: MessageTemplatesViewModel = hiltViewModel()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val userSettings by routesViewModel.settings.collectAsState()
    val templates by routesViewModel.messageTemplates.collectAsState()

    var contactModalStop by remember { mutableStateOf<StopEntity?>(null) }

    val showBottomBar = currentRoute in setOf(
        RoutePilotDestinations.HOME,
        RoutePilotDestinations.ROUTES,
        RoutePilotDestinations.ADDRESS_BOOK
    )

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                Surface(shadowElevation = 6.dp) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        BottomNavTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (currentRoute != tab.route) {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PilotBlue,
                                    selectedTextColor = PilotBlue,
                                    indicatorColor = PilotBlue.copy(alpha = 0.12f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(RoutePilotDestinations.HOME) {
                HomeScreen(
                    onCreateRoute = {
                        navController.navigate(RoutePilotDestinations.createRoute())
                    },
                    onAddCurrentLocationStop = {
                        navController.navigate(
                            RoutePilotDestinations.createStop(useCurrentLocation = true)
                        )
                    },
                    onOpenFavoriteStops = {
                        navController.navigate(RoutePilotDestinations.FAVORITE_STOPS)
                    },
                    onOpenReports = {
                        navController.navigate(RoutePilotDestinations.REPORTS)
                    },
                    onOpenImportStops = {
                        navController.navigate(RoutePilotDestinations.importStops())
                    },
                    onOpenBackupRestore = {
                        navController.navigate(RoutePilotDestinations.BACKUP_RESTORE)
                    },
                    onOpenSettings = {
                        navController.navigate(RoutePilotDestinations.SETTINGS)
                    },
                    onOpenHelp = {
                        navController.navigate(RoutePilotDestinations.HELP)
                    }
                )
            }

            composable(RoutePilotDestinations.ROUTES) {
                RoutesListScreen(
                    viewModel = routesViewModel,
                    onOpenRouteDetail = { routeId ->
                        navController.navigate(RoutePilotDestinations.routeDetail(routeId))
                    },
                    onCreateNewRoute = {
                        navController.navigate(RoutePilotDestinations.createRoute())
                    },
                    onEditRoute = { routeId ->
                        navController.navigate(RoutePilotDestinations.createRoute(routeId))
                    }
                )
            }

            composable(RoutePilotDestinations.ADDRESS_BOOK) {
                AddressBookScreen(
                    viewModel = addressBookViewModel,
                    onBack = null,
                    onNavigateToRoute = { routeId ->
                        navController.navigate(RoutePilotDestinations.routeDetail(routeId))
                    }
                )
            }

            composable(RoutePilotDestinations.FAVORITE_STOPS) {
                AddressBookScreen(
                    viewModel = addressBookViewModel,
                    onBack = { navController.popBackStack() },
                    onNavigateToRoute = { routeId ->
                        navController.navigate(RoutePilotDestinations.routeDetail(routeId))
                    }
                )
            }

            composable(
                route = RoutePilotDestinations.CREATE_ROUTE,
                arguments = listOf(
                    navArgument("editRouteId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { backStackEntry ->
                val editId = backStackEntry.arguments?.getLong("editRouteId")?.takeIf { it > 0L }
                CreateEditRouteScreen(
                    viewModel = routesViewModel,
                    editRouteId = editId,
                    onBack = { navController.popBackStack() },
                    onRouteSaved = { savedRouteId ->
                        navController.popBackStack()
                        navController.navigate(RoutePilotDestinations.routeDetail(savedRouteId))
                    }
                )
            }

            composable(
                route = RoutePilotDestinations.ROUTE_DETAIL,
                arguments = listOf(navArgument("routeId") { type = NavType.LongType })
            ) { backStackEntry ->
                val routeId = backStackEntry.arguments?.getLong("routeId") ?: return@composable
                RouteDetailScreen(
                    routeId = routeId,
                    viewModel = routesViewModel,
                    onBack = { navController.popBackStack() },
                    onEditRoute = { id ->
                        navController.navigate(RoutePilotDestinations.createRoute(id))
                    },
                    onAddStopToRoute = { id, useCurrent ->
                        navController.navigate(
                            RoutePilotDestinations.createStop(
                                routeId = id,
                                useCurrentLocation = useCurrent
                            )
                        )
                    },
                    onEditStop = { rId, sId ->
                        navController.navigate(
                            RoutePilotDestinations.createStop(routeId = rId, stopId = sId)
                        )
                    },
                    onOpenOptimize = { id ->
                        navController.navigate(RoutePilotDestinations.optimizeRoute(id))
                    },
                    onOpenImportForRoute = { id ->
                        navController.navigate(RoutePilotDestinations.importStops(id))
                    },
                    onOpenScannerForRoute = { id ->
                        navController.navigate(RoutePilotDestinations.barcodeScanner(id))
                    },
                    onOpenProofOfDelivery = { rId, sId ->
                        navController.navigate(RoutePilotDestinations.proofOfDelivery(rId, sId))
                    },
                    onLaunchNavigationForStop = { stop ->
                        NavigationHandoff.launchNavigation(
                            context = context,
                            latitude = stop.latitude,
                            longitude = stop.longitude,
                            label = stop.name,
                            navApp = userSettings.defaultNavApp
                        )
                    },
                    onContactCustomerForStop = { stop ->
                        contactModalStop = stop
                    },
                    onToggleLiveRouteService = { rId, start ->
                        if (start) {
                            LiveRouteForegroundService.start(context, rId)
                        } else {
                            LiveRouteForegroundService.stop(context)
                        }
                    }
                )
            }

            composable(
                route = RoutePilotDestinations.CREATE_STOP,
                arguments = listOf(
                    navArgument("routeId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument("stopId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument("contactId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument("useCurrentLocation") {
                        type = NavType.BoolType
                        defaultValue = false
                    }
                )
            ) { backStackEntry ->
                val routeId = backStackEntry.arguments?.getLong("routeId")?.takeIf { it > 0L }
                val stopId = backStackEntry.arguments?.getLong("stopId")?.takeIf { it > 0L }
                val contactId = backStackEntry.arguments?.getLong("contactId")?.takeIf { it > 0L }
                val useCurrent = backStackEntry.arguments?.getBoolean("useCurrentLocation") ?: false
                CreateEditStopScreen(
                    viewModel = stopEditorViewModel,
                    routeId = routeId,
                    stopId = stopId,
                    contactId = contactId,
                    useCurrentLocation = useCurrent,
                    onBack = { navController.popBackStack() },
                    onOpenScanner = {
                        navController.navigate(RoutePilotDestinations.barcodeScanner(routeId))
                    },
                    onSaved = { navController.popBackStack() }
                )
            }

            composable(
                route = RoutePilotDestinations.OPTIMIZE_ROUTE,
                arguments = listOf(navArgument("routeId") { type = NavType.LongType })
            ) {
                val optimizeViewModel: OptimizeViewModel = hiltViewModel()
                OptimizeScreen(
                    viewModel = optimizeViewModel,
                    onBack = { navController.popBackStack() },
                    onOptimizationFinished = {
                        navController.popBackStack()
                    }
                )
            }

            composable(
                route = RoutePilotDestinations.IMPORT_STOPS,
                arguments = listOf(
                    navArgument("targetRouteId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { backStackEntry ->
                val targetRouteId = backStackEntry.arguments?.getLong("targetRouteId")?.takeIf { it > 0L }
                ImportStopsScreen(
                    viewModel = stopEditorViewModel,
                    targetRouteId = targetRouteId,
                    onBack = { navController.popBackStack() },
                    onImportComplete = { createdRouteId ->
                        navController.popBackStack()
                        if (createdRouteId != null && createdRouteId > 0L) {
                            navController.navigate(RoutePilotDestinations.routeDetail(createdRouteId))
                        }
                    }
                )
            }

            composable(RoutePilotDestinations.REPORTS) {
                ReportsScreen(
                    viewModel = reportsViewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(RoutePilotDestinations.BACKUP_RESTORE) {
                BackupRestoreScreen(
                    viewModel = settingsViewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(RoutePilotDestinations.SETTINGS) {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onBack = { navController.popBackStack() },
                    onNavigateToBackupRestore = {
                        navController.navigate(RoutePilotDestinations.BACKUP_RESTORE)
                    },
                    onNavigateToTemplates = {
                        navController.navigate(RoutePilotDestinations.MESSAGE_TEMPLATES)
                    }
                )
            }

            composable(RoutePilotDestinations.MESSAGE_TEMPLATES) {
                MessageTemplatesScreen(
                    viewModel = templatesViewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = RoutePilotDestinations.PROOF_OF_DELIVERY,
                arguments = listOf(
                    navArgument("routeId") { type = NavType.LongType },
                    navArgument("stopId") { type = NavType.LongType }
                )
            ) { backStackEntry ->
                val rId = backStackEntry.arguments?.getLong("routeId") ?: return@composable
                val sId = backStackEntry.arguments?.getLong("stopId") ?: return@composable
                ProofOfDeliveryScreen(
                    routeId = rId,
                    stopId = sId,
                    repository = routesViewModel.repository,
                    onBack = { navController.popBackStack() },
                    onCompletePod = { navController.popBackStack() }
                )
            }

            composable(
                route = RoutePilotDestinations.BARCODE_SCANNER,
                arguments = listOf(
                    navArgument("routeId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { backStackEntry ->
                val routeId = backStackEntry.arguments?.getLong("routeId")?.takeIf { it > 0L }
                BarcodeScannerScreen(
                    viewModel = stopEditorViewModel,
                    routeId = routeId,
                    onBack = { navController.popBackStack() },
                    onScannedAndAdded = { navController.popBackStack() }
                )
            }

            composable(RoutePilotDestinations.HELP) {
                HelpScreen(onBack = { navController.popBackStack() })
            }
        }

        // Contact Customer Modal Dialog
        contactModalStop?.let { stop ->
            ContactCustomerDialog(
                context = context,
                stop = stop,
                templates = templates,
                onDismiss = { contactModalStop = null }
            )
        }
    }
}
