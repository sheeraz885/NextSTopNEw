package com.yourteam.nextstop.models

import kotlinx.serialization.Serializable

@Serializable
data class CollegeLocation(
    val name: String = "Karachi Central (Tower)",
    val latitude: Double = 24.8607,
    val longitude: Double = 67.0011
)
