package com.yourteam.nextstop.models

import kotlinx.serialization.Serializable

@Serializable
data class GeoPoint(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0
)
