package com.yourteam.nextstop.models

import kotlinx.serialization.Serializable

@Serializable
data class Route(
    val routeId: String = "",
    val routeCode: String = "",
    val name: String = "",
    val description: String = "",
    val serviceType: String = "Peoples Bus Service",
    val direction: String = "to_city", // "to_city" or "from_city"
    val busId: String = "",
    val departureTime: String = "",
    val estimatedDurationMinutes: Int = 0,
    val status: String = "active",
    val assignedDriverId: String? = null,
    val startName: String = "",
    val endName: String = "",
    val endLat: Double = 0.0,
    val endLng: Double = 0.0,
    val stops: List<Stop> = emptyList()
)

@Serializable
data class Stop(
    val stopId: String = "",
    val stopName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val order: Int = 0
)
