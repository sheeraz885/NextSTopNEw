package com.yourteam.nextstop.data.local

import com.yourteam.nextstop.models.LiveLocation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Reactive in-memory store for real-time bus GPS coordinates,
 * replacing Firebase Realtime Database when running locally.
 */
object LiveLocationStore {
    private val _locations = MutableStateFlow<Map<String, LiveLocation>>(emptyMap())
    val locations: StateFlow<Map<String, LiveLocation>> = _locations.asStateFlow()

    fun observeAll(): Flow<Map<String, LiveLocation>> = locations

    fun observeBus(busId: String): Flow<LiveLocation?> =
        locations.map { it[busId] }

    fun updateLocation(busId: String, location: LiveLocation) {
        _locations.update { current ->
            current + (busId to location)
        }
    }

    fun markInactive(busId: String) {
        _locations.update { current ->
            val existing = current[busId]
            if (existing != null) {
                current + (busId to existing.copy(active = false))
            } else {
                current
            }
        }
    }

    fun clearAll() {
        _locations.value = emptyMap()
    }
}
