package com.yourteam.nextstop.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentInd
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yourteam.nextstop.models.Route
import com.yourteam.nextstop.ui.components.NextStopTopBar
import com.yourteam.nextstop.ui.components.SharedTrackerScreen
import com.yourteam.nextstop.ui.student.LocationFreshness
import com.yourteam.nextstop.util.LocationUtils
import kotlinx.coroutines.launch

@Composable
fun AdminHomeScreen(
    viewModel: AdminViewModel,
    onLogout: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val collegeLocation by viewModel.collegeLocation.collectAsStateWithLifecycle()
    val buses by viewModel.buses.collectAsStateWithLifecycle()
    val routes by viewModel.routes.collectAsStateWithLifecycle()
    val drivers by viewModel.drivers.collectAsStateWithLifecycle()
    val liveLocations by viewModel.liveLocations.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var mirroredRoute by remember { mutableStateOf<Route?>(null) }

    fun showMessage(msg: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (mirroredRoute != null) {
        BackHandler { mirroredRoute = null }
        val activeRoute = routes.find { it.routeId == mirroredRoute?.routeId } ?: mirroredRoute!!
        val bus = buses.find { it.busId == activeRoute.busId }
        val liveLoc = liveLocations[activeRoute.busId]
        val isBusActive = liveLoc?.active == true
        val stops = activeRoute.stops.sortedBy { it.order }
        val passed = if (isBusActive && liveLoc != null) {
            LocationUtils.getPassedStopIds(liveLoc.latitude, liveLoc.longitude, stops)
        } else {
            emptySet()
        }
        val nextStop = if (isBusActive && liveLoc != null) {
            LocationUtils.findNextStop(liveLoc.latitude, liveLoc.longitude, stops)
        } else {
            null
        }
        val eta = if (isBusActive && liveLoc != null && nextStop != null) {
            LocationUtils.calculateEtaMinutes(
                liveLoc.latitude,
                liveLoc.longitude,
                nextStop.latitude,
                nextStop.longitude,
                liveLoc.speed * 3.6f
            )
        } else {
            -1
        }
        val freshness = if (liveLoc == null || !isBusActive) {
            LocationFreshness.Unavailable(0)
        } else {
            val mins = ((System.currentTimeMillis() - liveLoc.timestamp) / 60_000).toInt()
            if (mins in 2..10) LocationFreshness.Stale(mins) else LocationFreshness.Fresh
        }

        SharedTrackerScreen(
            route = activeRoute,
            bus = bus,
            stops = stops,
            busLocation = liveLoc,
            passengerLocation = null,
            isBusActive = isBusActive,
            nextStopName = nextStop?.stopName ?: "",
            etaMinutes = eta,
            passedStopIds = passed,
            locationFreshness = freshness,
            isStudentMode = false,
            onBack = { mirroredRoute = null }
        )
        return
    }

    Scaffold(
        topBar = {
            NextStopTopBar(
                title = "Karachi Fleet Admin",
                subtitle = collegeLocation.name,
                onLogout = onLogout
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = "Overview") },
                    label = { Text("Overview") },
                    modifier = Modifier.testTag("admin_tab_overview")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.AssignmentInd, contentDescription = "Assignments") },
                    label = { Text("Assignments") },
                    modifier = Modifier.testTag("admin_tab_assignments")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Manage") },
                    label = { Text("Manage") },
                    modifier = Modifier.testTag("admin_tab_manage")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> AdminDashboardTab(
                    buses = buses,
                    routes = routes,
                    drivers = drivers,
                    liveLocations = liveLocations,
                    onInspectRoute = { mirroredRoute = it }
                )
                1 -> AdminAssignmentsTab(
                    routes = routes,
                    buses = buses,
                    drivers = drivers,
                    onAssignDriver = { routeId, driverUid ->
                        viewModel.assignDriver(routeId, driverUid) { _, msg -> showMessage(msg) }
                    },
                    onUnassignDriver = { routeId ->
                        viewModel.unassignDriver(routeId) { _, msg -> showMessage(msg) }
                    }
                )
                2 -> AdminManageTab(
                    collegeLocation = collegeLocation,
                    buses = buses,
                    routes = routes,
                    drivers = drivers,
                    onUpdateCollegeLocation = { loc ->
                        viewModel.updateCollegeLocation(loc) { _, msg -> showMessage(msg) }
                    },
                    onAddBus = { num, name, status ->
                        viewModel.addBus(num, name, status) { _, msg -> showMessage(msg) }
                    },
                    onUpdateBus = { id, num, name, status ->
                        viewModel.updateBus(id, num, name, status) { _, msg -> showMessage(msg) }
                    },
                    onDeleteBus = { id ->
                        viewModel.deleteBus(id) { _, msg -> showMessage(msg) }
                    },
                    onAddRoute = { route ->
                        viewModel.addRoute(route) { _, msg -> showMessage(msg) }
                    },
                    onUpdateRoute = { route ->
                        viewModel.updateRoute(route) { _, msg -> showMessage(msg) }
                    },
                    onDeleteRoute = { id ->
                        viewModel.deleteRoute(id) { _, msg -> showMessage(msg) }
                    },
                    onInviteDriver = { email, name ->
                        viewModel.inviteDriver(email, name) { _, msg -> showMessage(msg) }
                    },
                    onUpdateDriverName = { uid, name ->
                        viewModel.updateDriverName(uid, name) { _, msg -> showMessage(msg) }
                    },
                    onToggleDriverActive = { driver ->
                        viewModel.toggleDriverActive(driver) { _, msg -> showMessage(msg) }
                    },
                    onDeleteDriver = { uid ->
                        viewModel.deleteDriver(uid) { _, msg -> showMessage(msg) }
                    },
                    onSeedDemo = { viewModel.seedKarachiRoutes { showMessage(it) } },
                    onUnseedDemo = { viewModel.clearSeededRoutes { showMessage(it) } }
                )
            }
        }
    }
}
