package com.yourteam.nextstop.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.yourteam.nextstop.models.Bus
import com.yourteam.nextstop.models.CollegeLocation
import com.yourteam.nextstop.models.Route
import com.yourteam.nextstop.models.Stop
import com.yourteam.nextstop.models.User
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val uid: String,
    val name: String,
    val email: String,
    val role: String,
    val isActive: Boolean = true,
    val isAuthorized: Boolean = true,
    val assignedStopId: String? = null,
    val homeStopId: String? = null,
    val alertEnabled: Boolean = false
) {
    fun toModel(): User = User(
        uid = uid,
        name = name,
        email = email,
        role = role,
        isActive = isActive,
        isAuthorized = isAuthorized,
        assignedStopId = assignedStopId,
        homeStopId = homeStopId,
        alertEnabled = alertEnabled
    )
}

fun User.toEntity(): UserEntity = UserEntity(
    uid = uid,
    name = name,
    email = email,
    role = role,
    isActive = isActive,
    isAuthorized = isAuthorized,
    assignedStopId = assignedStopId,
    homeStopId = homeStopId,
    alertEnabled = alertEnabled
)

@Entity(tableName = "buses")
data class BusEntity(
    @PrimaryKey val busId: String,
    val busNumber: String,
    val busName: String = "Sindh Peoples Bus",
    val status: String = "inactive"
) {
    fun toModel(): Bus = Bus(
        busId = busId,
        busNumber = busNumber,
        busName = busName,
        status = status
    )
}

fun Bus.toEntity(): BusEntity = BusEntity(
    busId = busId,
    busNumber = busNumber,
    busName = busName,
    status = status
)

@Entity(tableName = "routes")
data class RouteEntity(
    @PrimaryKey val routeId: String,
    val routeCode: String = "",
    val name: String,
    val description: String = "",
    val serviceType: String = "Peoples Bus Service",
    val direction: String,
    val busId: String,
    val departureTime: String,
    val estimatedDurationMinutes: Int = 0,
    val status: String = "active",
    val assignedDriverId: String? = null,
    val startName: String = "",
    val endName: String = "",
    val endLat: Double = 0.0,
    val endLng: Double = 0.0,
    val stopsJson: String = "[]"
) {
    fun toModel(json: Json = Json): Route {
        val decodedStops = try {
            json.decodeFromString<List<Stop>>(stopsJson)
        } catch (_: Exception) {
            emptyList()
        }
        return Route(
            routeId = routeId,
            routeCode = routeCode,
            name = name,
            description = description,
            serviceType = serviceType,
            direction = direction,
            busId = busId,
            departureTime = departureTime,
            estimatedDurationMinutes = estimatedDurationMinutes,
            status = status,
            assignedDriverId = assignedDriverId,
            startName = startName,
            endName = endName,
            endLat = endLat,
            endLng = endLng,
            stops = decodedStops
        )
    }
}

fun Route.toEntity(json: Json = Json): RouteEntity = RouteEntity(
    routeId = routeId,
    routeCode = routeCode,
    name = name,
    description = description,
    serviceType = serviceType,
    direction = direction,
    busId = busId,
    departureTime = departureTime,
    estimatedDurationMinutes = estimatedDurationMinutes,
    status = status,
    assignedDriverId = assignedDriverId,
    startName = startName,
    endName = endName,
    endLat = endLat,
    endLng = endLng,
    stopsJson = json.encodeToString(stops)
)

@Entity(tableName = "invited_drivers")
data class InvitedDriverEntity(
    @PrimaryKey val email: String,
    val createdAt: Long
)

@Entity(tableName = "college_config")
data class CollegeConfigEntity(
    @PrimaryKey val id: String = "college",
    val name: String,
    val latitude: Double,
    val longitude: Double
) {
    fun toModel(): CollegeLocation = CollegeLocation(
        name = name,
        latitude = latitude,
        longitude = longitude
    )
}
