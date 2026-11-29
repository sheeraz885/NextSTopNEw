package com.yourteam.nextstop.models

data class LiveLocation(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val speed: Float = 0f,
    val bearing: Float = 0f,
    val timestamp: Long = 0L,
    val active: Boolean = false,
    val direction: String = "", // "outbound" or "inbound"
    val routeId: String = "",
    val driverId: String = "",
    val isSample: Boolean = false
)
