package com.yourteam.nextstop.ui.driver

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yourteam.nextstop.models.Bus
import com.yourteam.nextstop.models.Route
import com.yourteam.nextstop.models.TripState
import com.yourteam.nextstop.ui.components.DriverShimmerSkeleton
import com.yourteam.nextstop.ui.components.NextStopTopBar

@Composable
fun DriverHomeScreen(
    viewModel: DriverViewModel,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingStartRoute by remember { mutableStateOf<Route?>(null) }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    var locationGranted by remember { mutableStateOf(hasLocationPermission()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val fine = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        locationGranted = fine || coarse || hasLocationPermission()
        viewModel.refreshGpsStatus()
        if (locationGranted) {
            pendingStartRoute?.let { route ->
                viewModel.startTrip(route)
                pendingStartRoute = null
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                locationGranted = hasLocationPermission()
                viewModel.refreshGpsStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            NextStopTopBar(
                title = "Karachi Driver Console",
                subtitle = "Real-Time GPS Tracking",
                onLogout = onLogout
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!uiState.isGpsEnabled) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.GpsOff, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Device GPS is off. Enable GPS to broadcast live bus location.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        TextButton(
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            },
                            modifier = Modifier.testTag("enable_gps_button")
                        ) {
                            Text("Enable GPS")
                        }
                    }
                }
            }

            if (!locationGranted) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Warning, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Location permission is required to stream live bus coordinates.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(
                            onClick = {
                                val perms = buildList {
                                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }.toTypedArray()
                                permissionLauncher.launch(perms)
                            },
                            modifier = Modifier.testTag("grant_location_permission_button")
                        ) {
                            Text("Allow")
                        }
                    }
                }
            }

            ActiveTripBanner(
                tripState = uiState.tripState,
                isGpsEnabled = uiState.isGpsEnabled,
                onStopTrip = { viewModel.stopTrip() }
            )

            if (uiState.isLoading) {
                DriverShimmerSkeleton(modifier = Modifier.weight(1f))
            } else if (uiState.assignedRoutes.isEmpty() && uiState.availableRoutes.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsBus,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No Routes Available Yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ask an administrator to add a Karachi route (such as R9).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (uiState.assignedRoutes.isNotEmpty()) {
                        item(key = "assigned_header") {
                            Text(
                                text = "Assigned Karachi Routes (${uiState.assignedRoutes.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(uiState.assignedRoutes, key = { "assigned_${it.routeId}" }) { route ->
                            val bus = uiState.assignedBuses[route.busId]
                            val isThisRouteActive = uiState.activeRouteId == route.routeId &&
                                uiState.tripState is TripState.Running
                            val isAnotherActive = uiState.activeRouteId != null &&
                                uiState.activeRouteId != route.routeId &&
                                uiState.tripState is TripState.Running

                            DriverRouteCard(
                                route = route,
                                bus = bus,
                                isActive = isThisRouteActive,
                                canStart = !isAnotherActive && route.busId.isNotBlank(),
                                onStartTrip = {
                                    if (!hasLocationPermission()) {
                                        pendingStartRoute = route
                                        val perms = buildList {
                                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                add(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }.toTypedArray()
                                        permissionLauncher.launch(perms)
                                    } else {
                                        viewModel.startTrip(route)
                                    }
                                },
                                onStopTrip = { viewModel.stopTrip() }
                            )
                        }
                    }

                    if (uiState.availableRoutes.isNotEmpty()) {
                        item(key = "available_header") {
                            Column(modifier = Modifier.padding(top = if (uiState.assignedRoutes.isNotEmpty()) 6.dp else 0.dp)) {
                                Text(
                                    text = "Available Karachi Routes (${uiState.availableRoutes.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Select any route below (including Route R9) to start live GPS broadcasting.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(uiState.availableRoutes, key = { "avail_${it.routeId}" }) { route ->
                            val bus = uiState.assignedBuses[route.busId]
                            val isThisRouteActive = uiState.activeRouteId == route.routeId &&
                                uiState.tripState is TripState.Running
                            val isAnotherActive = uiState.activeRouteId != null &&
                                uiState.activeRouteId != route.routeId &&
                                uiState.tripState is TripState.Running

                            DriverRouteCard(
                                route = route,
                                bus = bus,
                                isActive = isThisRouteActive,
                                canStart = !isAnotherActive && route.busId.isNotBlank(),
                                onStartTrip = {
                                    if (!hasLocationPermission()) {
                                        pendingStartRoute = route
                                        val perms = buildList {
                                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                add(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }.toTypedArray()
                                        permissionLauncher.launch(perms)
                                    } else {
                                        viewModel.startTrip(route)
                                    }
                                },
                                onStopTrip = { viewModel.stopTrip() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveTripBanner(
    tripState: TripState,
    isGpsEnabled: Boolean,
    onStopTrip: () -> Unit
) {
    val containerColor = when (tripState) {
        is TripState.Running -> MaterialTheme.colorScheme.tertiaryContainer
        is TripState.Stopped -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (isGpsEnabled) Icons.Default.GpsFixed else Icons.Default.GpsOff,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    val statusTitle = when (tripState) {
                        is TripState.Running -> "Broadcasting Live GPS"
                        is TripState.Stopped -> "Trip Inactive"
                    }
                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val detail = when (tripState) {
                        is TripState.Running -> {
                            val kmh = "%.1f".format(tripState.speed * 3.6f)
                            if (tripState.latitude == 0.0 && tripState.longitude == 0.0) {
                                "Acquiring Fused Location Provider GPS lock..."
                            } else {
                                "Speed: $kmh km/h • ${"%.4f".format(tripState.latitude)}, ${"%.4f".format(tripState.longitude)}"
                            }
                        }
                        is TripState.Stopped -> "Press Start Trip on a route below to begin"
                    }
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (tripState is TripState.Running) {
                OutlinedButton(
                    onClick = onStopTrip,
                    modifier = Modifier.testTag("banner_stop_trip_button")
                ) {
                    Text("Stop")
                }
            }
        }
    }
}

@Composable
private fun DriverRouteCard(
    route: Route,
    bus: Bus?,
    isActive: Boolean,
    canStart: Boolean,
    onStartTrip: () -> Unit,
    onStopTrip: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${route.routeCode.ifBlank { "Route" }} • ${route.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${route.startName} → ${route.endName} (${route.stops.size} stops)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Bus: ${bus?.busNumber ?: "Unassigned"} (${bus?.busName ?: route.serviceType})",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            if (route.departureTime.isNotBlank()) {
                Text(
                    text = "Departure: ${route.departureTime} • Est. ${route.estimatedDurationMinutes} min",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isActive) {
                Button(
                    onClick = onStopTrip,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("stop_trip_button_${route.routeCode.ifBlank { route.routeId }}")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Stop Trip")
                }
            } else {
                Button(
                    onClick = onStartTrip,
                    enabled = canStart,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("start_trip_button_${route.routeCode.ifBlank { route.routeId }}")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Start Trip")
                }
            }
        }
    }
}
