package com.yourteam.nextstop.models

import kotlinx.serialization.Serializable

@Serializable
data class User(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "",
    val isActive: Boolean = true,
    val isAuthorized: Boolean = true,
    val assignedStopId: String? = null,
    val homeStopId: String? = null,
    val alertEnabled: Boolean = false
)
