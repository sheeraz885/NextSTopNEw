package com.yourteam.nextstop.ui.student

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.location.LocationServices
import com.yourteam.nextstop.models.GeoPoint
import com.yourteam.nextstop.models.Stop
import com.yourteam.nextstop.ui.components.NextStopTopBar
import com.yourteam.nextstop.ui.components.SharedTrackerScreen
import com.yourteam.nextstop.ui.components.ShimmerListSkeleton
import com.yourteam.nextstop.ui.utils.formatEta

@SuppressLint("MissingPermission")
@Composable
fun StudentHomeScreen(
    viewModel: StudentViewModel,
    onNeedsSetup: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val needsSetup by viewModel.needsHomeStopSetup.collectAsStateWithLifecycle()
    val selectedRoute by viewModel.selectedRoute.collectAsStateWithLifecycle()
    val homeStop by viewModel.homeStop.collectAsStateWithLifecycle()
    val availableStops by viewModel.availableStops.collectAsStateWithLifecycle()
    val direction by viewModel.direction.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filteredBuses by viewModel.filteredBuses.collectAsStateWithLifecycle()
    val passengerLocation by viewModel.passengerLocation.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    val buses by viewModel.buses.collectAsStateWithLifecycle()
    val routeStops by viewModel.routeStops.collectAsStateWithLifecycle()
    val busLocation by viewModel.busLocation.collectAsStateWithLifecycle()
    val isBusActive by viewModel.isBusActive.collectAsStateWithLifecycle()
    val nextStopName by viewModel.nextStopName.collectAsStateWithLifecycle()
    val etaMinutes by viewModel.etaMinutes.collectAsStateWithLifecycle()
    val boardingEtaMinutes by viewModel.boardingEtaMinutes.collectAsStateWithLifecycle()
    val assignedStopId by viewModel.assignedStopId.collectAsStateWithLifecycle()
    val passedStopIds by viewModel.passedStopIds.collectAsStateWithLifecycle()
    val locationFreshness by viewModel.locationFreshness.collectAsStateWithLifecycle()
    val alertEnabled by viewModel.alertEnabled.collectAsStateWithLifecycle()

    var showChangeStopDialog by remember { mutableStateOf(false) }

    val fusedLocationClient = remember(context) {
        LocationServices.getFusedLocationProviderClient(context)
    }

    fun fetchPassengerLocation() {
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    viewModel.updatePassengerLocation(GeoPoint(loc.latitude, loc.longitude))
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            fetchPassengerLocation()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.toggleAlertEnabled()
    }

    LaunchedEffect(needsSetup) {
        if (needsSetup == true) {
            onNeedsSetup()
        }
    }

    LaunchedEffect(Unit) {
        fetchPassengerLocation()
    }

    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    if (selectedRoute != null) {
        BackHandler { viewModel.selectRoute(null) }
        val activeRoute = selectedRoute!!
        val assignedBus = buses.find { it.busId == activeRoute.busId }
        SharedTrackerScreen(
            route = activeRoute,
            bus = assignedBus,
            stops = routeStops,
            busLocation = busLocation,
            passengerLocation = passengerLocation,
            isBusActive = isBusActive,
            nextStopName = nextStopName,
            etaMinutes = etaMinutes,
            boardingEtaMinutes = boardingEtaMinutes,
            assignedStopId = assignedStopId,
            passedStopIds = passedStopIds,
            locationFreshness = locationFreshness,
            isStudentMode = true,
            alertEnabled = alertEnabled,
            onToggleAlert = {
                if (!alertEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.toggleAlertEnabled()
                    }
                } else {
                    viewModel.toggleAlertEnabled()
                }
            },
            onSelectBoardingStop = { stop -> viewModel.updateAssignedStop(stop) },
            onBack = { viewModel.selectRoute(null) }
        )
        return
    }

    Scaffold(
        topBar = {
            NextStopTopBar(
                title = "Karachi Bus Tracker",
                subtitle = homeStop?.let { "Boarding: ${it.stopName}" } ?: "Karachi, Sindh",
                onLogout = onLogout
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Your Boarding Stop",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = homeStop?.stopName ?: "Tap Change to choose stop",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val hasFine = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasFine) {
                                    fetchPassengerLocation()
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.testTag("passenger_gps_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = "Refresh my location"
                            )
                        }
                        TextButton(
                            onClick = { showChangeStopDialog = true },
                            modifier = Modifier.testTag("change_boarding_stop_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.EditLocationAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Change")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = { Text("Search Karachi routes or stops (e.g., R9, Tower, Saddar)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("passenger_route_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = direction == Direction.ALL_ROUTES,
                    onClick = { viewModel.setDirection(Direction.ALL_ROUTES) },
                    label = { Text("All Karachi") },
                    modifier = Modifier.testTag("filter_all_routes")
                )
                FilterChip(
                    selected = direction == Direction.TO_CITY,
                    onClick = { viewModel.setDirection(Direction.TO_CITY) },
                    label = { Text("Inbound / City") },
                    modifier = Modifier.testTag("filter_to_city")
                )
                FilterChip(
                    selected = direction == Direction.FROM_CITY,
                    onClick = { viewModel.setDirection(Direction.FROM_CITY) },
                    label = { Text("Outbound") },
                    modifier = Modifier.testTag("filter_from_city")
                )
            }

            if (isLoading) {
                ShimmerListSkeleton(modifier = Modifier.weight(1f))
            } else if (filteredBuses.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DirectionsBus,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No matching Karachi bus routes found",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Try searching R9, Gulshan-e-Hadeed, Malir, Saddar, or Tower.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredBuses, key = { it.route.routeId }) { item ->
                        RouteFleetCard(
                            item = item,
                            onClick = { viewModel.selectRoute(item.route) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (showChangeStopDialog) {
        ChangeStopDialog(
            stops = availableStops,
            currentStop = homeStop,
            onDismiss = { showChangeStopDialog = false },
            onSelect = { stop ->
                viewModel.changeHomeStop(stop)
                showChangeStopDialog = false
            }
        )
    }
}

@Composable
private fun RouteFleetCard(
    item: BusWithEta,
    onClick: () -> Unit
) {
    val route = item.route
    val bus = item.bus
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("route_card_${route.routeCode.ifBlank { route.routeId }}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = route.routeCode.ifBlank { "BUS" },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = route.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${route.serviceType} • ${bus.busNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val statusLabel = when {
                    item.isLive -> "Active"
                    bus.status.equals("active", ignoreCase = true) -> "Inactive"
                    else -> "Offline"
                }
                AssistChip(
                    onClick = onClick,
                    label = { Text(statusLabel, style = MaterialTheme.typography.labelSmall) }
                )
            }

            if (route.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = route.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (item.isLive) {
                            "ETA: ${formatEta(item.etaMinutes)}"
                        } else {
                            "${route.stops.size} stops • Dep ${route.departureTime.ifBlank { "Scheduled" }}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun ChangeStopDialog(
    stops: List<Stop>,
    currentStop: Stop?,
    onDismiss: () -> Unit,
    onSelect: (Stop) -> Unit
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(stops, filter) {
        if (filter.isBlank()) stops
        else stops.filter { it.stopName.contains(filter.trim(), ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Boarding Stop (Karachi)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text("Search stop...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(filtered, key = { it.stopName }) { stop ->
                        val isCurrent = currentStop?.stopName.equals(stop.stopName, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(stop) }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stop.stopName,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (isCurrent) {
                                Text(
                                    text = "Current",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
