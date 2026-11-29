package com.yourteam.nextstop.ui.student

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yourteam.nextstop.data.repository.StudentRepository
import com.yourteam.nextstop.models.Bus
import com.yourteam.nextstop.models.GeoPoint
import com.yourteam.nextstop.models.LiveLocation
import com.yourteam.nextstop.models.Route
import com.yourteam.nextstop.models.Stop
import com.yourteam.nextstop.service.ProximityNotificationService
import com.yourteam.nextstop.util.LocationUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Direction { ALL_ROUTES, TO_CITY, FROM_CITY }

data class BusWithEta(
    val bus: Bus,
    val route: Route,
    val etaMinutes: Int, // -1 = unavailable (insufficient GPS), -2 = passed
    val isLive: Boolean
)

sealed class LocationFreshness {
    data object Fresh : LocationFreshness()
    data class Stale(val minutesAgo: Int) : LocationFreshness()
    data class Unavailable(val minutesAgo: Int) : LocationFreshness()
}

class StudentViewModel(
    private val repository: StudentRepository,
    private val notificationService: ProximityNotificationService
) : ViewModel() {

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _passengerLocation = MutableStateFlow<GeoPoint?>(null)
    val passengerLocation: StateFlow<GeoPoint?> = _passengerLocation.asStateFlow()

    val buses: StateFlow<List<Bus>> = repository.observeBuses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routes: StateFlow<List<Route>> = repository.observeRoutes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveLocations: StateFlow<Map<String, LiveLocation>> = repository.observeAllLiveLocations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _selectedRoute = MutableStateFlow<Route?>(null)
    val selectedRoute: StateFlow<Route?> = _selectedRoute.asStateFlow()

    private val _assignedStopId = MutableStateFlow<String?>(null)
    val assignedStopId: StateFlow<String?> = _assignedStopId.asStateFlow()

    private val _alertEnabled = MutableStateFlow(false)
    val alertEnabled: StateFlow<Boolean> = _alertEnabled.asStateFlow()

    private var lastNotifiedAt: Long = 0L

    private val _routeStops = MutableStateFlow<List<Stop>>(emptyList())
    val routeStops: StateFlow<List<Stop>> = _routeStops.asStateFlow()

    private val _busLocation = MutableStateFlow<LiveLocation?>(null)
    val busLocation: StateFlow<LiveLocation?> = _busLocation.asStateFlow()

    private val _etaMinutes = MutableStateFlow(-1)
    val etaMinutes: StateFlow<Int> = _etaMinutes.asStateFlow()

    private val _boardingEtaMinutes = MutableStateFlow<Int?>(null)
    val boardingEtaMinutes: StateFlow<Int?> = _boardingEtaMinutes.asStateFlow()

    private val _nextStopName = MutableStateFlow("")
    val nextStopName: StateFlow<String> = _nextStopName.asStateFlow()

    private val _isBusActive = MutableStateFlow(false)
    val isBusActive: StateFlow<Boolean> = _isBusActive.asStateFlow()

    private val _passedStopIds = MutableStateFlow<Set<String>>(emptySet())
    val passedStopIds: StateFlow<Set<String>> = _passedStopIds.asStateFlow()

    private val _timeTicker = MutableStateFlow(System.currentTimeMillis())

    val locationFreshness: StateFlow<LocationFreshness> = combine(
        _busLocation,
        _timeTicker
    ) { location, _ ->
        if (location == null) return@combine LocationFreshness.Unavailable(0)
        val ageMs = System.currentTimeMillis() - location.timestamp
        val minutesAgo = (ageMs / 60_000).toInt()
        when {
            !location.active || minutesAgo > 10 -> LocationFreshness.Unavailable(minutesAgo)
            minutesAgo in 2..10 -> LocationFreshness.Stale(minutesAgo)
            else -> LocationFreshness.Fresh
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocationFreshness.Unavailable(0))

    private val _needsHomeStopSetup = MutableStateFlow<Boolean?>(null)
    val needsHomeStopSetup: StateFlow<Boolean?> = _needsHomeStopSetup.asStateFlow()

    private val _direction = MutableStateFlow(Direction.ALL_ROUTES)
    val direction: StateFlow<Direction> = _direction.asStateFlow()

    private val _homeStop = MutableStateFlow<Stop?>(null)
    val homeStop: StateFlow<Stop?> = _homeStop.asStateFlow()

    val availableStops: StateFlow<List<Stop>> = routes.map { routeList ->
        routeList.flatMap { it.stops }
            .distinctBy { it.stopName.trim().lowercase() }
            .sortedBy { it.stopName }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredBuses: StateFlow<List<BusWithEta>> = combine(
        _direction,
        _homeStop,
        buses,
        routes,
        liveLocations,
        _searchQuery
    ) { values ->
        val dir = values[0] as Direction
        val homeStopObj = values[1] as Stop?
        @Suppress("UNCHECKED_CAST")
        val busList = values[2] as List<Bus>
        @Suppress("UNCHECKED_CAST")
        val routeList = values[3] as List<Route>
        @Suppress("UNCHECKED_CAST")
        val locs = values[4] as Map<String, LiveLocation>
        val query = (values[5] as String).trim().lowercase()

        if (routeList.isEmpty()) return@combine emptyList()

        val directionFiltered = when (dir) {
            Direction.ALL_ROUTES -> routeList
            Direction.TO_CITY -> routeList.filter { it.direction == "to_city" }
            Direction.FROM_CITY -> routeList.filter { it.direction == "from_city" }
        }

        val queryFiltered = if (query.isBlank()) {
            directionFiltered
        } else {
            directionFiltered.filter { route ->
                route.name.lowercase().contains(query) ||
                    route.routeCode.lowercase().contains(query) ||
                    route.startName.lowercase().contains(query) ||
                    route.endName.lowercase().contains(query) ||
                    route.stops.any { it.stopName.lowercase().contains(query) }
            }
        }

        val prioritized = queryFiltered.sortedWith(
            compareByDescending<Route> { it.routeCode.equals("R9", ignoreCase = true) }
                .thenBy { it.routeCode }
                .thenBy { it.name }
        )

        prioritized.map { route ->
            val bus = busList.find { it.busId == route.busId }
                ?: Bus(busId = route.busId, busNumber = "Unassigned", busName = route.serviceType)
            val loc = locs[route.busId]
            val directionMatch = loc?.direction.isNullOrEmpty() ||
                route.direction.isEmpty() ||
                loc?.direction == route.direction
            val isLive = loc?.active == true && directionMatch

            val eta = if (isLive && loc != null && homeStopObj != null) {
                val matchingStop = route.stops.find { it.stopName.equals(homeStopObj.stopName, ignoreCase = true) }
                if (matchingStop != null) {
                    val passed = LocationUtils.getPassedStopIds(loc.latitude, loc.longitude, route.stops)
                    if (passed.contains(matchingStop.stopId)) {
                        -2
                    } else {
                        LocationUtils.calculateRouteEtaMinutes(
                            busLat = loc.latitude,
                            busLon = loc.longitude,
                            targetStop = matchingStop,
                            routeStops = route.stops,
                            speedKmh = loc.speed * 3.6f
                        )
                    }
                } else {
                    -1
                }
            } else {
                -1
            }

            BusWithEta(
                bus = bus,
                route = route,
                etaMinutes = eta,
                isLive = isLive
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadStudentData()
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                _timeTicker.value = System.currentTimeMillis()
            }
        }
        viewModelScope.launch {
            routes.collectLatest { routeList ->
                val route = _selectedRoute.value
                if (route != null) {
                    val refreshed = routeList.find { it.routeId == route.routeId } ?: route
                    loadRouteStops(refreshed)
                    updateTrackingState(_busLocation.value)
                }
                val currentStop = _homeStop.value
                if (currentStop != null && routeList.isNotEmpty()) {
                    val stillExists = routeList.any { r ->
                        r.stops.any { it.stopName.equals(currentStop.stopName, ignoreCase = true) }
                    }
                    if (!stillExists) {
                        _homeStop.value = null
                        _needsHomeStopSetup.value = true
                    }
                }
            }
        }
        viewModelScope.launch {
            liveLocations.collectLatest { locations ->
                val route = _selectedRoute.value ?: return@collectLatest
                updateTrackingState(locations[route.busId])
            }
        }
    }

    private fun loadStudentData() {
        viewModelScope.launch {
            val uid = repository.getCurrentUid()
            if (uid != null) {
                _assignedStopId.value = repository.getAssignedStopId(uid)
                _alertEnabled.value = repository.getAlertEnabled(uid)
                val homeId = repository.getHomeStopId(uid)
                _needsHomeStopSetup.value = homeId.isNullOrBlank()
                if (!homeId.isNullOrBlank()) {
                    val allStops = repository.getAllRoutes().flatMap { it.stops }
                    _homeStop.value = allStops.find { it.stopName.equals(homeId, ignoreCase = true) }
                        ?: allStops.find { it.stopId == homeId }
                }
            } else {
                _needsHomeStopSetup.value = false
            }
            _isLoading.value = false
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updatePassengerLocation(point: GeoPoint) {
        _passengerLocation.value = point
    }

    fun setDirection(dir: Direction) {
        _direction.value = dir
    }

    fun changeHomeStop(stop: Stop) {
        viewModelScope.launch {
            try {
                val uid = repository.getCurrentUid() ?: return@launch
                repository.setHomeStopId(uid, stop.stopName)
                _homeStop.value = stop
                _needsHomeStopSetup.value = false
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _errorMessage.value = e.message ?: "Failed to update boarding stop"
            }
        }
    }

    private fun loadRouteStops(route: Route) {
        val rawStops = route.stops.sortedBy { it.order }.toMutableList()
        if (route.endName.isNotBlank() && route.endLat != 0.0) {
            val maxOrder = rawStops.maxOfOrNull { it.order } ?: 0
            rawStops.add(
                Stop(
                    stopId = "endpoint_${route.routeId}",
                    stopName = route.endName,
                    latitude = route.endLat,
                    longitude = route.endLng,
                    order = maxOrder + 1
                )
            )
        }
        val deduped = rawStops.distinctBy { it.stopName.trim().lowercase() }
        _routeStops.value = deduped.map { stop ->
            if (stop.stopId.isEmpty()) stop.copy(stopId = "temp_${stop.stopName}") else stop
        }

        val homeName = _homeStop.value?.stopName
        if (!homeName.isNullOrBlank()) {
            val matching = _routeStops.value.find { it.stopName.equals(homeName, ignoreCase = true) }
            if (matching != null) {
                _assignedStopId.value = matching.stopId
            }
        }
    }

    fun selectRoute(route: Route?) {
        _selectedRoute.value = route
        if (route == null) {
            _routeStops.value = emptyList()
            _busLocation.value = null
            _isBusActive.value = false
            _etaMinutes.value = -1
            _boardingEtaMinutes.value = null
            _nextStopName.value = ""
            _passedStopIds.value = emptySet()
        } else {
            loadRouteStops(route)
            val location = liveLocations.value[route.busId]
            updateTrackingState(location)
        }
    }

    private fun updateTrackingState(location: LiveLocation?) {
        _busLocation.value = location
        val route = _selectedRoute.value
        val directionMatch = location?.direction.isNullOrEmpty() ||
            route?.direction.isNullOrEmpty() ||
            location?.direction == route?.direction

        val active = location?.active == true && directionMatch
        _isBusActive.value = active

        if (location != null && active) {
            val stops = _routeStops.value
            if (stops.isEmpty()) return
            val passed = LocationUtils.getPassedStopIds(location.latitude, location.longitude, stops)
            _passedStopIds.value = passed

            val nextStop = LocationUtils.findNextStop(location.latitude, location.longitude, stops)
            if (nextStop != null) {
                _nextStopName.value = nextStop.stopName
                val speedKmh = location.speed * 3.6f
                _etaMinutes.value = LocationUtils.calculateEtaMinutes(
                    busLat = location.latitude,
                    busLon = location.longitude,
                    stopLat = nextStop.latitude,
                    stopLon = nextStop.longitude,
                    speedKmh = speedKmh
                )

                val assignedStopId = _assignedStopId.value
                val assignedStop = stops.find { it.stopId == assignedStopId }
                if (assignedStop != null) {
                    if (passed.contains(assignedStopId)) {
                        _boardingEtaMinutes.value = -2
                    } else {
                        _boardingEtaMinutes.value = LocationUtils.calculateRouteEtaMinutes(
                            busLat = location.latitude,
                            busLon = location.longitude,
                            targetStop = assignedStop,
                            routeStops = stops,
                            speedKmh = speedKmh
                        )
                    }
                } else {
                    _boardingEtaMinutes.value = null
                }

                checkProximity(location, stops)
            }
        } else {
            _etaMinutes.value = -1
            _boardingEtaMinutes.value = null
            _nextStopName.value = ""
            _passedStopIds.value = emptySet()
        }
    }

    private fun checkProximity(location: LiveLocation, stops: List<Stop>) {
        if (!_alertEnabled.value) return
        val assignedStopId = _assignedStopId.value ?: return
        val assignedStop = stops.find { it.stopId == assignedStopId } ?: return
        if (_passedStopIds.value.contains(assignedStopId)) return

        val distanceMeters = LocationUtils.haversineKm(
            location.latitude, location.longitude,
            assignedStop.latitude, assignedStop.longitude
        ) * 1000.0

        if (distanceMeters < 500.0) {
            val currentTime = System.currentTimeMillis()
            if (currentTime - lastNotifiedAt > 5 * 60 * 1000) {
                val routeName = _selectedRoute.value?.name ?: "Karachi Bus"
                notificationService.sendProximityNotification(
                    busNumber = routeName,
                    stopName = assignedStop.stopName
                )
                lastNotifiedAt = currentTime
            }
        }
    }

    fun updateAssignedStop(stop: Stop) {
        viewModelScope.launch {
            try {
                _assignedStopId.value = stop.stopId
                _homeStop.value = stop
                lastNotifiedAt = 0L
                updateTrackingState(_busLocation.value)
                val uid = repository.getCurrentUid() ?: return@launch
                repository.updateAssignedStopId(uid, stop.stopId)
                repository.setHomeStopId(uid, stop.stopName)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _errorMessage.value = e.message ?: "Failed to update boarding stop"
            }
        }
    }

    fun toggleAlertEnabled() {
        viewModelScope.launch {
            try {
                val uid = repository.getCurrentUid() ?: return@launch
                val newState = !_alertEnabled.value
                repository.updateAlertEnabled(uid, newState)
                _alertEnabled.value = newState
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _errorMessage.value = e.message ?: "Failed to update alert setting"
            }
        }
    }

    class Factory(
        private val repository: StudentRepository,
        private val notificationService: ProximityNotificationService
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudentViewModel(repository, notificationService) as T
        }
    }
}
