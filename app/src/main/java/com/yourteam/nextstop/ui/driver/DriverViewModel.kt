package com.yourteam.nextstop.ui.driver

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yourteam.nextstop.data.repository.DriverRepository
import com.yourteam.nextstop.models.Bus
import com.yourteam.nextstop.models.Route
import com.yourteam.nextstop.models.TripState
import com.yourteam.nextstop.service.LocationForegroundService
import com.yourteam.nextstop.util.LocationUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class DriverUiState(
    val isLoading: Boolean = true,
    val assignedRoutes: List<Route> = emptyList(),
    val availableRoutes: List<Route> = emptyList(),
    val assignedBuses: Map<String, Bus> = emptyMap(),
    val tripState: TripState = TripState.Stopped,
    val activeRouteId: String? = null,
    val isGpsEnabled: Boolean = true,
    val errorMessage: String? = null
)

class DriverViewModel(
    private val appContext: Context,
    private val driverRepository: DriverRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DriverUiState())
    val uiState: StateFlow<DriverUiState> = _uiState.asStateFlow()

    private var service: LocationForegroundService? = null
    private var isBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val localBinder = binder as LocationForegroundService.LocalBinder
            service = localBinder.getService()
            isBound = true

            viewModelScope.launch {
                localBinder.getService().tripState.collectLatest { tripState ->
                    _uiState.value = _uiState.value.copy(tripState = tripState)
                }
            }
            viewModelScope.launch {
                localBinder.getService().activeRouteId.collectLatest { routeId ->
                    _uiState.value = _uiState.value.copy(activeRouteId = routeId)
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            isBound = false
        }
    }

    init {
        refreshGpsStatus()
        observeDriverRoutes()
        bindToServiceIfRunning()
    }

    fun refreshGpsStatus() {
        _uiState.value = _uiState.value.copy(
            isGpsEnabled = LocationUtils.isGpsEnabled(appContext)
        )
    }

    private fun observeDriverRoutes() {
        viewModelScope.launch {
            val uid = driverRepository.getCurrentUid()
            if (uid == null) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Not signed in"
                )
                return@launch
            }
            driverRepository.observeAllRoutes().collectLatest { routes ->
                val busMap = mutableMapOf<String, Bus>()
                routes.forEach { route ->
                    if (route.busId.isNotBlank() && !busMap.containsKey(route.busId)) {
                        driverRepository.getBus(route.busId)?.let { bus ->
                            busMap[route.busId] = bus
                        }
                    }
                }
                val assigned = routes.filter { it.assignedDriverId == uid }
                val available = routes
                    .filter { it.assignedDriverId != uid && it.status == "active" }
                    .sortedWith(
                        compareByDescending<Route> { it.routeCode.equals("R9", ignoreCase = true) }
                            .thenBy { it.routeCode }
                            .thenBy { it.name }
                    )

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    assignedRoutes = assigned,
                    availableRoutes = available,
                    assignedBuses = busMap
                )
            }
        }
    }

    private fun bindToServiceIfRunning() {
        val intent = Intent(appContext, LocationForegroundService::class.java)
        appContext.bindService(intent, serviceConnection, 0)
    }

    fun startTrip(route: Route) {
        refreshGpsStatus()
        val intent = Intent(appContext, LocationForegroundService::class.java).apply {
            action = LocationForegroundService.ACTION_START
            putExtra(LocationForegroundService.EXTRA_ROUTE_ID, route.routeId)
            putExtra(LocationForegroundService.EXTRA_BUS_ID, route.busId)
            putExtra(LocationForegroundService.EXTRA_DIRECTION, route.direction)
        }
        appContext.startForegroundService(intent)
        _uiState.value = _uiState.value.copy(activeRouteId = route.routeId)
        appContext.bindService(
            Intent(appContext, LocationForegroundService::class.java),
            serviceConnection,
            Context.BIND_AUTO_CREATE
        )
    }

    fun stopTrip() {
        val intent = Intent(appContext, LocationForegroundService::class.java).apply {
            action = LocationForegroundService.ACTION_STOP
        }
        appContext.startService(intent)
        _uiState.value = _uiState.value.copy(
            tripState = TripState.Stopped,
            activeRouteId = null
        )
    }

    override fun onCleared() {
        super.onCleared()
        if (isBound) {
            try {
                appContext.unbindService(serviceConnection)
            } catch (_: Exception) { }
            isBound = false
        }
    }

    class Factory(
        private val appContext: Context,
        private val driverRepository: DriverRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DriverViewModel(appContext.applicationContext, driverRepository) as T
        }
    }
}
