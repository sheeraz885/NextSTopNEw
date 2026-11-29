package com.yourteam.nextstop.ui.admin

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yourteam.nextstop.models.Bus
import com.yourteam.nextstop.models.Route
import com.yourteam.nextstop.models.User

@Composable
fun AdminAssignmentsTab(
    routes: List<Route>,
    buses: List<Bus>,
    drivers: List<User>,
    onAssignDriver: (routeId: String, driverUid: String) -> Unit,
    onUnassignDriver: (routeId: String) -> Unit
) {
    var pickingRoute by remember { mutableStateOf<Route?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Driver & Bus Route Assignments",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Assign authorized Karachi drivers to routes. Schedule conflicts at the same departure time are prevented automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(routes, key = { it.routeId }) { route ->
            val bus = buses.find { it.busId == route.busId }
            val driver = drivers.find { it.uid == route.assignedDriverId }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "${route.routeCode.ifBlank { "Route" }} • ${route.name}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Bus: ${bus?.busNumber ?: "Unassigned"} • Dep: ${route.departureTime.ifBlank { "Not set" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Assigned Driver: ${driver?.name ?: "None"}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (driver != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { pickingRoute = route },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("assign_driver_button_${route.routeCode.ifBlank { route.routeId }}")
                        ) {
                            Text(if (driver == null) "Assign Driver" else "Reassign")
                        }
                        if (driver != null) {
                            OutlinedButton(
                                onClick = { onUnassignDriver(route.routeId) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Unassign")
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    pickingRoute?.let { route ->
        AlertDialog(
            onDismissRequest = { pickingRoute = null },
            title = { Text("Assign Driver to ${route.routeCode.ifBlank { route.name }}") },
            text = {
                val eligibleDrivers = drivers.filter { it.isActive && it.isAuthorized }
                if (eligibleDrivers.isEmpty()) {
                    Text("No active authorized drivers found. Add or activate a driver in the Manage tab.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(eligibleDrivers, key = { it.uid }) { driver ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAssignDriver(route.routeId, driver.uid)
                                        pickingRoute = null
                                    }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(driver.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    driver.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingRoute = null }) { Text("Close") }
            }
        )
    }
}
