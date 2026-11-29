package com.yourteam.nextstop.ui.admin

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yourteam.nextstop.data.repository.AdminRepository
import com.yourteam.nextstop.models.Bus
import com.yourteam.nextstop.models.CollegeLocation
import com.yourteam.nextstop.models.LiveLocation
import com.yourteam.nextstop.models.Route
import com.yourteam.nextstop.models.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: AdminRepository
) : ViewModel() {

    val collegeLocation: StateFlow<CollegeLocation> = repository.observeCollegeLocation()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CollegeLocation())

    val buses: StateFlow<List<Bus>> = repository.observeBuses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routes: StateFlow<List<Route>> = repository.observeRoutes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val drivers: StateFlow<List<User>> = repository.observeDrivers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveLocations: StateFlow<Map<String, LiveLocation>> = repository.observeAllLiveLocations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun updateCollegeLocation(newLocation: CollegeLocation, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                repository.updateCollegeLocation(newLocation)
                onResult(true, "Karachi hub updated")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to update hub location")
            }
        }
    }

    fun assignDriver(routeId: String, newDriverUid: String, onResult: (Boolean, String) -> Unit) {
        val targetRoute = routes.value.find { it.routeId == routeId } ?: return
        val driver = drivers.value.find { it.uid == newDriverUid }
        if (driver != null && (!driver.isActive || !driver.isAuthorized)) {
            onResult(false, "Driver is inactive or not authorized")
            return
        }
        val timeConflict = routes.value.any {
            it.routeId != routeId &&
                it.assignedDriverId == newDriverUid &&
                it.departureTime == targetRoute.departureTime
        }
        if (timeConflict) {
            onResult(false, "Driver is already scheduled at ${targetRoute.departureTime}")
            return
        }
        viewModelScope.launch {
            try {
                repository.assignDriverToRoute(routeId, newDriverUid)
                onResult(true, "Driver assigned successfully")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to assign driver")
            }
        }
    }

    fun unassignDriver(routeId: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                repository.unassignDriverFromRoute(routeId)
                onResult(true, "Driver unassigned")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to unassign driver")
            }
        }
    }

    fun addBus(busNumber: String, busName: String, status: String, onResult: (Boolean, String) -> Unit) {
        val normalized = busNumber.trim()
        if (normalized.length !in 3..25) {
            onResult(false, "Registration number must be 3 to 25 characters")
            return
        }
        if (buses.value.any { it.busNumber.equals(normalized, ignoreCase = true) }) {
            onResult(false, "Bus '$normalized' already exists")
            return
        }
        viewModelScope.launch {
            try {
                repository.addBus(
                    Bus(
                        busNumber = normalized,
                        busName = busName.ifBlank { "Sindh Peoples Bus" },
                        status = status
                    )
                )
                onResult(true, "Bus added successfully")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to add bus")
            }
        }
    }

    fun updateBus(busId: String, busNumber: String, busName: String, status: String, onResult: (Boolean, String) -> Unit) {
        val normalized = busNumber.trim()
        if (normalized.length !in 3..25) {
            onResult(false, "Invalid registration number")
            return
        }
        viewModelScope.launch {
            try {
                repository.updateBus(busId, normalized, busName.ifBlank { "Sindh Peoples Bus" }, status)
                onResult(true, "Bus updated successfully")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to update bus")
            }
        }
    }

    fun deleteBus(busId: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                repository.deleteBus(busId)
                onResult(true, "Bus deleted successfully")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to delete bus")
            }
        }
    }

    fun addRoute(route: Route, onResult: (Boolean, String) -> Unit) {
        if (route.name.isBlank()) {
            onResult(false, "Route name cannot be empty")
            return
        }
        if (route.stops.isEmpty()) {
            onResult(false, "Route must have at least one stop")
            return
        }
        if (route.busId.isBlank()) {
            onResult(false, "Please assign a bus to this route")
            return
        }
        viewModelScope.launch {
            try {
                repository.addRoute(route)
                onResult(true, "Karachi route added successfully")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to add route")
            }
        }
    }

    fun updateRoute(route: Route, onResult: (Boolean, String) -> Unit) {
        if (route.name.isBlank() || route.stops.isEmpty()) {
            onResult(false, "Invalid route details")
            return
        }
        viewModelScope.launch {
            try {
                repository.updateRoute(route)
                onResult(true, "Route updated successfully")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to update route")
            }
        }
    }

    fun deleteRoute(routeId: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                repository.deleteRoute(routeId)
                onResult(true, "Route deleted successfully")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to delete route")
            }
        }
    }

    fun deleteDriver(driverUid: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                repository.deleteDriver(driverUid)
                onResult(true, "Driver deleted successfully")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to delete driver")
            }
        }
    }

    fun updateDriverName(driverUid: String, newName: String, onResult: (Boolean, String) -> Unit) {
        if (newName.isBlank()) {
            onResult(false, "Name cannot be empty")
            return
        }
        viewModelScope.launch {
            try {
                repository.updateDriverName(driverUid, newName.trim())
                onResult(true, "Driver updated")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to update driver")
            }
        }
    }

    fun toggleDriverActive(driver: User, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                val nextActive = !driver.isActive
                repository.updateDriverStatus(driver.uid, authorized = nextActive, active = nextActive)
                onResult(true, if (nextActive) "Driver authorized & active" else "Driver deactivated")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to update driver status")
            }
        }
    }

    fun inviteDriver(email: String, name: String = "", onResult: (Boolean, String) -> Unit) {
        if (email.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            onResult(false, "Please enter a valid email address")
            return
        }
        viewModelScope.launch {
            try {
                repository.inviteDriver(email.trim(), name)
                onResult(true, "Driver invited & authorized")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult(false, e.message ?: "Failed to invite driver")
            }
        }
    }

    fun seedKarachiRoutes(onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                repository.seedKarachiRoutes()
                onResult("Karachi routes synced from local JSON (including Route R9)!")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult("Seeding failed: ${e.message}")
            }
        }
    }

    fun clearSeededRoutes(onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                repository.clearSeededKarachiRoutes()
                onResult("Seeded sample fleet data removed.")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onResult("Removal failed: ${e.message}")
            }
        }
    }

    class Factory(private val repository: AdminRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AdminViewModel(repository) as T
        }
    }
}
