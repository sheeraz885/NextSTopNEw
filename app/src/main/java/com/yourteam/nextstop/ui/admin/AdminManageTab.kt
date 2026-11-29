package com.yourteam.nextstop.ui.admin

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yourteam.nextstop.models.Bus
import com.yourteam.nextstop.models.CollegeLocation
import com.yourteam.nextstop.models.Route
import com.yourteam.nextstop.models.Stop
import com.yourteam.nextstop.models.User
import com.yourteam.nextstop.ui.components.CustomPlacesSearchField

@Composable
fun AdminManageTab(
    collegeLocation: CollegeLocation,
    buses: List<Bus>,
    routes: List<Route>,
    drivers: List<User>,
    onUpdateCollegeLocation: (CollegeLocation) -> Unit,
    onAddBus: (busNumber: String, busName: String, status: String) -> Unit,
    onUpdateBus: (busId: String, busNumber: String, busName: String, status: String) -> Unit,
    onDeleteBus: (busId: String) -> Unit,
    onAddRoute: (Route) -> Unit,
    onUpdateRoute: (Route) -> Unit,
    onDeleteRoute: (routeId: String) -> Unit,
    onInviteDriver: (email: String, name: String) -> Unit,
    onUpdateDriverName: (uid: String, name: String) -> Unit,
    onToggleDriverActive: (User) -> Unit,
    onDeleteDriver: (uid: String) -> Unit,
    onSeedDemo: () -> Unit,
    onUnseedDemo: () -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) }
    var showHubDialog by remember { mutableStateOf(false) }
    var showBusDialog by remember { mutableStateOf<Bus?>(null) }
    var isAddingBus by remember { mutableStateOf(false) }
    var showDriverDialog by remember { mutableStateOf<User?>(null) }
    var isAddingDriver by remember { mutableStateOf(false) }
    var showRouteDialog by remember { mutableStateOf<Route?>(null) }
    var isAddingRoute by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("Routes", "Buses", "Drivers").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3)
                ) {
                    Text(label)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showHubDialog = true },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.LocationCity, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Karachi Hub", maxLines = 1)
            }
            OutlinedButton(
                onClick = onSeedDemo,
                modifier = Modifier
                    .weight(1f)
                    .testTag("seed_karachi_demo_button")
            ) {
                Text("Seed Demo Fleet", maxLines = 1)
            }
            TextButton(onClick = onUnseedDemo) {
                Text("Clear")
            }
        }

        Button(
            onClick = {
                when (subTab) {
                    0 -> {
                        isAddingRoute = true
                        showRouteDialog = Route(
                            busId = buses.firstOrNull()?.busId.orEmpty(),
                            serviceType = "Sindh Peoples Bus Service",
                            departureTime = "07:30 AM"
                        )
                    }
                    1 -> {
                        isAddingBus = true
                        showBusDialog = Bus(status = "active")
                    }
                    2 -> {
                        isAddingDriver = true
                        showDriverDialog = User(role = "driver")
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_add_entity_button")
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                when (subTab) {
                    0 -> "Add Karachi Route"
                    1 -> "Add Bus"
                    else -> "Add & Authorize Driver"
                }
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (subTab) {
                0 -> items(routes, key = { it.routeId }) { route ->
                    val bus = buses.find { it.busId == route.busId }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${route.routeCode.ifBlank { "Route" }} • ${route.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${route.startName} → ${route.endName} (${route.stops.size} stops)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Bus: ${bus?.busNumber ?: "None"} • ${route.serviceType}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = {
                                isAddingRoute = false
                                showRouteDialog = route
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit route")
                            }
                            IconButton(onClick = { onDeleteRoute(route.routeId) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete route")
                            }
                        }
                    }
                }

                1 -> items(buses, key = { it.busId }) { bus ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bus.busNumber,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${bus.busName} • Status: ${bus.status}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                isAddingBus = false
                                showBusDialog = bus
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit bus")
                            }
                            IconButton(onClick = { onDeleteBus(bus.busId) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete bus")
                            }
                        }
                    }
                }

                2 -> items(drivers, key = { it.uid }) { driver ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = driver.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = driver.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (driver.isActive && driver.isAuthorized) "Authorized & Active" else "Deactivated",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (driver.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            }
                            Switch(
                                checked = driver.isActive && driver.isAuthorized,
                                onCheckedChange = { onToggleDriverActive(driver) }
                            )
                            IconButton(onClick = {
                                isAddingDriver = false
                                showDriverDialog = driver
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit driver")
                            }
                            IconButton(onClick = { onDeleteDriver(driver.uid) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete driver")
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showHubDialog) {
        var hubName by remember { mutableStateOf(collegeLocation.name) }
        var hubLat by remember { mutableStateOf(collegeLocation.latitude) }
        var hubLng by remember { mutableStateOf(collegeLocation.longitude) }
        AlertDialog(
            onDismissRequest = { showHubDialog = false },
            title = { Text("Karachi Hub Location") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomPlacesSearchField(
                        label = "Select Karachi Hub",
                        initialValue = hubName,
                        onPlaceSelected = { n, lat, lng ->
                            hubName = n
                            hubLat = lat
                            hubLng = lng
                        }
                    )
                    Text(
                        text = "Coordinates: ${"%.4f".format(hubLat)}, ${"%.4f".format(hubLng)}",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateCollegeLocation(CollegeLocation(hubName, hubLat, hubLng))
                    showHubDialog = false
                }) { Text("Save Hub") }
            },
            dismissButton = {
                TextButton(onClick = { showHubDialog = false }) { Text("Cancel") }
            }
        )
    }

    showBusDialog?.let { editingBus ->
        var busNum by remember { mutableStateOf(editingBus.busNumber) }
        var busName by remember { mutableStateOf(editingBus.busName) }
        var isActive by remember { mutableStateOf(editingBus.status.equals("active", ignoreCase = true)) }

        AlertDialog(
            onDismissRequest = { showBusDialog = null },
            title = { Text(if (isAddingBus) "Add Karachi Bus" else "Edit Bus") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = busNum,
                        onValueChange = { busNum = it },
                        label = { Text("Registration (e.g., KHI-SPB-901)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = busName,
                        onValueChange = { busName = it },
                        label = { Text("Fleet / Model (e.g., Sindh Peoples Bus R9)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active in Service")
                        Switch(checked = isActive, onCheckedChange = { isActive = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val status = if (isActive) "active" else "inactive"
                    if (isAddingBus) onAddBus(busNum, busName, status)
                    else onUpdateBus(editingBus.busId, busNum, busName, status)
                    showBusDialog = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showBusDialog = null }) { Text("Cancel") }
            }
        )
    }

    showDriverDialog?.let { editingDriver ->
        var driverEmail by remember { mutableStateOf(editingDriver.email) }
        var driverName by remember { mutableStateOf(editingDriver.name) }

        AlertDialog(
            onDismissRequest = { showDriverDialog = null },
            title = { Text(if (isAddingDriver) "Add & Authorize Driver" else "Edit Driver") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = driverName,
                        onValueChange = { driverName = it },
                        label = { Text("Driver Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isAddingDriver) {
                        OutlinedTextField(
                            value = driverEmail,
                            onValueChange = { driverEmail = it },
                            label = { Text("Driver Email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (isAddingDriver) onInviteDriver(driverEmail, driverName)
                    else onUpdateDriverName(editingDriver.uid, driverName)
                    showDriverDialog = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showDriverDialog = null }) { Text("Cancel") }
            }
        )
    }

    showRouteDialog?.let { editingRoute ->
        RouteEditorDialog(
            initialRoute = editingRoute,
            isNew = isAddingRoute,
            buses = buses,
            onDismiss = { showRouteDialog = null },
            onSave = { saved ->
                if (isAddingRoute) onAddRoute(saved) else onUpdateRoute(saved)
                showRouteDialog = null
            }
        )
    }
}

@Composable
private fun RouteEditorDialog(
    initialRoute: Route,
    isNew: Boolean,
    buses: List<Bus>,
    onDismiss: () -> Unit,
    onSave: (Route) -> Unit
) {
    var routeCode by remember { mutableStateOf(initialRoute.routeCode) }
    var routeName by remember { mutableStateOf(initialRoute.name) }
    var serviceType by remember { mutableStateOf(initialRoute.serviceType) }
    var departureTime by remember { mutableStateOf(initialRoute.departureTime) }
    var selectedBusId by remember { mutableStateOf(initialRoute.busId) }
    var direction by remember { mutableStateOf(initialRoute.direction) }
    val stopList = remember {
        mutableStateListOf<Stop>().apply { addAll(initialRoute.stops.sortedBy { it.order }) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Karachi Route" else "Edit Karachi Route") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = routeCode,
                        onValueChange = { routeCode = it },
                        label = { Text("Route Code (e.g., R9, R1, EV-1)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = routeName,
                        onValueChange = { routeName = it },
                        label = { Text("Route Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = serviceType,
                        onValueChange = { serviceType = it },
                        label = { Text("Service (Peoples Bus / EV / Pink Bus)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = departureTime,
                        onValueChange = { departureTime = it },
                        label = { Text("Departure Time (e.g., 07:30 AM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = direction == "to_city",
                            onClick = { direction = "to_city" },
                            label = { Text("Inbound / City") }
                        )
                        FilterChip(
                            selected = direction == "from_city",
                            onClick = { direction = "from_city" },
                            label = { Text("Outbound") }
                        )
                    }
                }
                item {
                    Text("Assign Bus:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        buses.take(4).forEach { bus ->
                            FilterChip(
                                selected = selectedBusId == bus.busId,
                                onClick = { selectedBusId = bus.busId },
                                label = { Text(bus.busNumber, maxLines = 1) }
                            )
                        }
                    }
                }
                item {
                    CustomPlacesSearchField(
                        label = "Add Karachi Stop",
                        onPlaceSelected = { name, lat, lng ->
                            val nextOrder = (stopList.maxOfOrNull { it.order } ?: 0) + 1
                            stopList.add(
                                Stop(
                                    stopId = "stop_${System.currentTimeMillis()}_$nextOrder",
                                    stopName = name,
                                    latitude = lat,
                                    longitude = lng,
                                    order = nextOrder
                                )
                            )
                        }
                    )
                }
                items(stopList, key = { "${it.stopId}_${it.order}" }) { stop ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssistChip(
                            onClick = {},
                            label = { Text("${stop.order}. ${stop.stopName}") },
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { stopList.remove(stop) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove stop")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val reordered = stopList.mapIndexed { idx, s -> s.copy(order = idx + 1) }
                val first = reordered.firstOrNull()
                val last = reordered.lastOrNull()
                onSave(
                    initialRoute.copy(
                        routeCode = routeCode.trim(),
                        name = routeName.trim(),
                        serviceType = serviceType.trim().ifBlank { "Sindh Peoples Bus Service" },
                        departureTime = departureTime.trim(),
                        busId = selectedBusId,
                        direction = direction,
                        startName = first?.stopName ?: initialRoute.startName,
                        endName = last?.stopName ?: initialRoute.endName,
                        endLat = last?.latitude ?: initialRoute.endLat,
                        endLng = last?.longitude ?: initialRoute.endLng,
                        stops = reordered
                    )
                )
            }) { Text("Save Route") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
