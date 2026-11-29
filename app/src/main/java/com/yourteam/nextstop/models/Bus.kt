package com.yourteam.nextstop.models

import kotlinx.serialization.Serializable

@Serializable
data class Bus(
    val busId: String = "",
    val busNumber: String = "",
    val busName: String = "Sindh Peoples Bus",
    val status: String = "inactive" // "active" or "inactive"
)
