package com.yourteam.nextstop.data.repository

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.yourteam.nextstop.data.local.CollegeConfigEntity
import com.yourteam.nextstop.data.local.InvitedDriverEntity
import com.yourteam.nextstop.data.local.LiveLocationStore
import com.yourteam.nextstop.data.local.NextStopDao
import com.yourteam.nextstop.data.local.toEntity
import com.yourteam.nextstop.data.remote.FirebaseErrorHandler
import com.yourteam.nextstop.data.remote.OperationType
import com.yourteam.nextstop.models.Bus
import com.yourteam.nextstop.models.CollegeLocation
import com.yourteam.nextstop.models.LiveLocation
import com.yourteam.nextstop.models.Route
import com.yourteam.nextstop.models.Stop
import com.yourteam.nextstop.models.User
import com.yourteam.nextstop.utils.HackathonSeeder
import com.yourteam.nextstop.utils.KarachiLocations
import com.yourteam.nextstop.utils.KarachiRouteAssetLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class AdminRepository(
    private val context: Context,
    private val dao: NextStopDao,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val realtimeDb: FirebaseDatabase?
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeBuses(): Flow<List<Bus>> = callbackFlow {
        val localJob = launch {
            dao.observeBuses().collect { entities ->
                trySend(entities.map { it.toModel() })
            }
        }
        val listener = firestore.collection("buses").addSnapshotListener { snapshot, error ->
            if (error != null) {
                FirebaseErrorHandler.handleFirestoreError(error, OperationType.LIST, "buses", auth)
                return@addSnapshotListener
            }
            val remoteList = snapshot?.documents?.mapNotNull { doc ->
                val busNumber = doc.getString("busNumber") ?: return@mapNotNull null
                Bus(
                    busId = doc.id,
                    busNumber = busNumber,
                    busName = doc.getString("busName") ?: "Sindh Peoples Bus",
                    status = doc.getString("status") ?: "inactive"
                )
            } ?: emptyList()
            if (remoteList.isNotEmpty()) {
                launch {
                    remoteList.forEach { dao.upsertBus(it.toEntity()) }
                }
                trySend(remoteList)
            }
        }
        awaitClose {
            listener.remove()
            localJob.cancel()
        }
    }

    fun observeRoutes(): Flow<List<Route>> = callbackFlow {
        val localJob = launch {
            dao.observeRoutes().collect { entities ->
                trySend(entities.map { it.toModel(json) })
            }
        }
        val listener = firestore.collection("routes").addSnapshotListener { snapshot, error ->
            if (error != null) {
                FirebaseErrorHandler.handleFirestoreError(error, OperationType.LIST, "routes", auth)
                return@addSnapshotListener
            }
            val remoteList = snapshot?.documents?.mapNotNull { doc ->
                doc.toRoute(json)
            } ?: emptyList()
            if (remoteList.isNotEmpty()) {
                launch {
                    remoteList.forEach { dao.upsertRoute(it.toEntity(json)) }
                }
                trySend(remoteList)
            }
        }
        awaitClose {
            listener.remove()
            localJob.cancel()
        }
    }

    fun observeDrivers(): Flow<List<User>> = callbackFlow {
        val localJob = launch {
            dao.observeDrivers().collect { entities ->
                trySend(entities.map { it.toModel() })
            }
        }
        val listener = firestore.collection("users")
            .whereEqualTo("role", "driver")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    FirebaseErrorHandler.handleFirestoreError(error, OperationType.LIST, "users", auth)
                    return@addSnapshotListener
                }
                val remoteDrivers = snapshot?.documents?.mapNotNull { doc ->
                    val uid = doc.getString("userId") ?: doc.id
                    val name = doc.getString("name") ?: ""
                    val email = doc.getString("email") ?: ""
                    User(
                        uid = uid,
                        name = name,
                        email = email,
                        role = doc.getString("role") ?: "driver",
                        isActive = doc.getBoolean("isActive") ?: true,
                        isAuthorized = doc.getBoolean("isAuthorized") ?: true,
                        assignedStopId = doc.getString("assignedStopId"),
                        homeStopId = doc.getString("homeStopId"),
                        alertEnabled = doc.getBoolean("alertEnabled") ?: false
                    )
                } ?: emptyList()
                launch {
                    remoteDrivers.forEach { dao.upsertUser(it.toEntity()) }
                }
                trySend(remoteDrivers)
            }
        awaitClose {
            listener.remove()
            localJob.cancel()
        }
    }

    fun observeAllLiveLocations(): Flow<Map<String, LiveLocation>> {
        val firestoreFlow = callbackFlow<Map<String, LiveLocation>> {
            val listener = firestore.collection("live_locations").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    FirebaseErrorHandler.handleFirestoreError(error, OperationType.LIST, "live_locations", auth)
                    return@addSnapshotListener
                }
                val map = mutableMapOf<String, LiveLocation>()
                snapshot?.documents?.forEach { doc ->
                    doc.toLiveLocation()?.let { map[doc.id] = it }
                }
                trySend(map)
            }
            awaitClose { listener.remove() }
        }

        val rtdbFlow = callbackFlow<Map<String, LiveLocation>> {
            val ref = realtimeDb?.getReference("live")
            if (ref == null) {
                trySend(emptyMap())
                awaitClose { }
                return@callbackFlow
            }
            val valueListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val map = mutableMapOf<String, LiveLocation>()
                    snapshot.children.forEach { child ->
                        val busId = child.key ?: return@forEach
                        child.toLiveLocation()?.let { map[busId] = it }
                    }
                    trySend(map)
                }

                override fun onCancelled(error: DatabaseError) {
                    // Gracefully degrade if RTDB is disabled or permission denied
                }
            }
            ref.addValueEventListener(valueListener)
            awaitClose { ref.removeEventListener(valueListener) }
        }

        return combine(LiveLocationStore.observeAll(), firestoreFlow, rtdbFlow) { local, fs, rtdb ->
            mergeLiveMaps(local, fs, rtdb)
        }
    }

    fun observeCollegeLocation(): Flow<CollegeLocation> = callbackFlow {
        val localJob = launch {
            dao.observeCollegeLocation().collect { entity ->
                trySend(entity?.toModel() ?: CollegeLocation())
            }
        }
        val listener = firestore.collection("config").document("college")
            .addSnapshotListener { doc, error ->
                if (error != null) {
                    FirebaseErrorHandler.handleFirestoreError(error, OperationType.GET, "config/college", auth)
                    return@addSnapshotListener
                }
                if (doc != null && doc.exists()) {
                    val name = doc.getString("name") ?: "Karachi Central (Tower)"
                    val lat = doc.getDouble("latitude") ?: 24.8486
                    val lng = doc.getDouble("longitude") ?: 67.0085
                    val loc = CollegeLocation(name, lat, lng)
                    launch {
                        dao.upsertCollegeLocation(CollegeConfigEntity("college", name, lat, lng))
                    }
                    trySend(loc)
                }
            }
        awaitClose {
            listener.remove()
            localJob.cancel()
        }
    }

    suspend fun updateCollegeLocation(collegeLocation: CollegeLocation) {
        if (!KarachiLocations.isInsideKarachi(collegeLocation.latitude, collegeLocation.longitude)) {
            throw IllegalArgumentException("Hub location must remain within Karachi bounds.")
        }
        dao.upsertCollegeLocation(
            CollegeConfigEntity(
                id = "college",
                name = collegeLocation.name,
                latitude = collegeLocation.latitude,
                longitude = collegeLocation.longitude
            )
        )
        try {
            firestore.collection("config").document("college").set(
                mapOf(
                    "name" to collegeLocation.name,
                    "latitude" to collegeLocation.latitude,
                    "longitude" to collegeLocation.longitude,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.WRITE, "config/college", auth)
            throw e
        }
    }

    suspend fun assignDriverToRoute(routeId: String, newDriverUid: String) {
        dao.updateRouteDriver(routeId, newDriverUid)
        try {
            firestore.collection("routes").document(routeId).update(
                mapOf(
                    "assignedDriverId" to newDriverUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "routes/$routeId", auth)
            throw e
        }
    }

    suspend fun unassignDriverFromRoute(routeId: String) {
        dao.updateRouteDriver(routeId, null)
        try {
            firestore.collection("routes").document(routeId).update(
                mapOf(
                    "assignedDriverId" to null,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "routes/$routeId", auth)
            throw e
        }
    }

    suspend fun addBus(bus: Bus) {
        val id = bus.busId.ifBlank { "BUS_${UUID.randomUUID().toString().take(6).uppercase()}" }
        val target = bus.copy(busId = id)
        dao.upsertBus(target.toEntity())
        try {
            firestore.collection("buses").document(id).set(
                mapOf(
                    "busNumber" to target.busNumber,
                    "busName" to target.busName,
                    "status" to target.status,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.CREATE, "buses/$id", auth)
            throw e
        }
    }

    suspend fun updateBus(busId: String, busNumber: String, busName: String, status: String) {
        dao.updateBus(busId, busNumber, busName, status)
        try {
            firestore.collection("buses").document(busId).update(
                mapOf(
                    "busNumber" to busNumber,
                    "busName" to busName,
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "buses/$busId", auth)
            throw e
        }
    }

    suspend fun deleteBus(busId: String) {
        dao.deleteBus(busId)
        try {
            firestore.collection("buses").document(busId).delete().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.DELETE, "buses/$busId", auth)
            throw e
        }
    }

    suspend fun addRoute(route: Route) {
        val id = route.routeId.ifBlank { "route_${UUID.randomUUID().toString().take(8)}" }
        val target = route.copy(routeId = id)
        dao.upsertRoute(target.toEntity(json))
        try {
            firestore.collection("routes").document(id).set(
                hashMapOf<String, Any?>(
                    "routeCode" to target.routeCode,
                    "name" to target.name,
                    "description" to target.description,
                    "serviceType" to target.serviceType,
                    "direction" to target.direction,
                    "busId" to target.busId,
                    "departureTime" to target.departureTime,
                    "estimatedDurationMinutes" to target.estimatedDurationMinutes,
                    "status" to target.status,
                    "assignedDriverId" to target.assignedDriverId,
                    "startName" to target.startName,
                    "endName" to target.endName,
                    "endLat" to target.endLat,
                    "endLng" to target.endLng,
                    "stopsJson" to json.encodeToString(target.stops),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.CREATE, "routes/$id", auth)
            throw e
        }
    }

    suspend fun updateRoute(route: Route) {
        dao.upsertRoute(route.toEntity(json))
        try {
            firestore.collection("routes").document(route.routeId).update(
                hashMapOf<String, Any?>(
                    "routeCode" to route.routeCode,
                    "name" to route.name,
                    "description" to route.description,
                    "serviceType" to route.serviceType,
                    "direction" to route.direction,
                    "busId" to route.busId,
                    "departureTime" to route.departureTime,
                    "estimatedDurationMinutes" to route.estimatedDurationMinutes,
                    "status" to route.status,
                    "assignedDriverId" to route.assignedDriverId,
                    "startName" to route.startName,
                    "endName" to route.endName,
                    "endLat" to route.endLat,
                    "endLng" to route.endLng,
                    "stopsJson" to json.encodeToString(route.stops),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "routes/${route.routeId}", auth)
            throw e
        }
    }

    suspend fun deleteRoute(routeId: String) {
        dao.deleteRoute(routeId)
        try {
            firestore.collection("routes").document(routeId).delete().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.DELETE, "routes/$routeId", auth)
            throw e
        }
    }

    suspend fun inviteDriver(email: String, name: String = "") {
        val normalized = email.trim().lowercase()
        val inviteId = FirebaseErrorHandler.safeDocId(normalized)
        val displayName = name.trim().ifBlank {
            normalized.substringBefore("@")
                .replace(".", " ")
                .replaceFirstChar { it.uppercase() }
        }
        val currentAdminUid = auth.currentUser?.uid ?: "admin"

        dao.upsertInvitedDriver(
            InvitedDriverEntity(
                email = normalized,
                createdAt = System.currentTimeMillis()
            )
        )

        try {
            firestore.collection("invited_drivers").document(inviteId).set(
                mapOf(
                    "email" to normalized,
                    "name" to displayName,
                    "createdBy" to currentAdminUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val existingSnap = firestore.collection("users")
                .whereEqualTo("email", normalized)
                .limit(1)
                .get()
                .await()
            val existingDoc = existingSnap.documents.firstOrNull()
            if (existingDoc != null) {
                firestore.collection("users").document(existingDoc.id).update(
                    mapOf(
                        "role" to "driver",
                        "isActive" to true,
                        "isAuthorized" to true,
                        "name" to displayName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.WRITE, "invited_drivers/$inviteId", auth)
            throw e
        }
    }

    suspend fun updateDriverStatus(driverUid: String, authorized: Boolean, active: Boolean) {
        dao.updateDriverStatus(driverUid, authorized, active)
        try {
            firestore.collection("users").document(driverUid).update(
                mapOf(
                    "isAuthorized" to authorized,
                    "isActive" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$driverUid", auth)
            throw e
        }
    }

    suspend fun deleteDriver(driverUid: String) {
        val allRoutes = dao.getAllRoutes()
        allRoutes.filter { it.assignedDriverId == driverUid }.forEach { route ->
            unassignDriverFromRoute(route.routeId)
        }
        dao.deleteUser(driverUid)
        try {
            firestore.collection("users").document(driverUid).delete().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.DELETE, "users/$driverUid", auth)
            throw e
        }
    }

    suspend fun updateDriverName(driverUid: String, newName: String) {
        dao.updateUserName(driverUid, newName)
        try {
            firestore.collection("users").document(driverUid).update(
                mapOf(
                    "name" to newName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$driverUid", auth)
            throw e
        }
    }

    suspend fun seedKarachiRoutes() {
        HackathonSeeder.seedDatabase(context, dao)
        try {
            val batch = firestore.batch()
            batch.set(
                firestore.collection("config").document("college"),
                mapOf(
                    "name" to "Karachi Central (Tower)",
                    "latitude" to 24.8486,
                    "longitude" to 67.0085,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            listOf(
                Triple("BUS001", "KHI-R9-001 (Demo)", "Sindh Peoples Bus — Route R9"),
                Triple("BUS002", "KHI-R1-002 (Demo)", "Sindh Peoples Bus — Route R1"),
                Triple("BUS003", "KHI-R2-003 (Demo)", "Sindh Peoples Bus — Route R2"),
                Triple("BUS004", "KHI-R3-004 (Demo)", "Sindh Peoples Bus — Route R3"),
                Triple("BUS005", "KHI-EV1-005 (Demo)", "Sindh EV Bus — Route EV-1")
            ).forEach { (id, num, name) ->
                batch.set(
                    firestore.collection("buses").document(id),
                    mapOf(
                        "busNumber" to num,
                        "busName" to name,
                        "status" to "inactive",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            KarachiRouteAssetLoader.loadRoutes(context).forEach { route ->
                batch.set(
                    firestore.collection("routes").document(route.routeId),
                    hashMapOf<String, Any?>(
                        "routeCode" to route.routeCode,
                        "name" to route.name,
                        "description" to route.description,
                        "serviceType" to route.serviceType,
                        "direction" to route.direction,
                        "busId" to route.busId,
                        "departureTime" to route.departureTime,
                        "estimatedDurationMinutes" to route.estimatedDurationMinutes,
                        "status" to route.status,
                        "assignedDriverId" to route.assignedDriverId,
                        "startName" to route.startName,
                        "endName" to route.endName,
                        "endLat" to route.endLat,
                        "endLng" to route.endLng,
                        "stopsJson" to json.encodeToString(route.stops),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.WRITE, "routes", auth)
            throw e
        }
    }

    suspend fun clearSeededKarachiRoutes() {
        HackathonSeeder.unseedDatabase(dao)
        try {
            val batch = firestore.batch()
            listOf("BUS001", "BUS002", "BUS003", "BUS004", "BUS005").forEach {
                batch.delete(firestore.collection("buses").document(it))
            }
            listOf(
                "route_r9_to_tower",
                "route_r9_to_hadeed",
                "route_r1_to_dockyard",
                "route_r2_korangi",
                "route_r3_ftc",
                "route_ev1_clifton"
            ).forEach {
                batch.delete(firestore.collection("routes").document(it))
            }
            batch.commit().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.DELETE, "routes", auth)
            throw e
        }
    }
}

internal fun DocumentSnapshot.toRoute(json: Json): Route? {
    val name = getString("name") ?: return null
    val stopsJson = getString("stopsJson") ?: "[]"
    val decodedStops = try {
        json.decodeFromString<List<Stop>>(stopsJson)
    } catch (_: Exception) {
        emptyList()
    }
    return Route(
        routeId = id,
        routeCode = getString("routeCode") ?: "",
        name = name,
        description = getString("description") ?: "",
        serviceType = getString("serviceType") ?: "Peoples Bus Service",
        direction = getString("direction") ?: "to_city",
        busId = getString("busId") ?: "",
        departureTime = getString("departureTime") ?: "",
        estimatedDurationMinutes = getLong("estimatedDurationMinutes")?.toInt() ?: 0,
        status = getString("status") ?: "active",
        assignedDriverId = getString("assignedDriverId"),
        startName = getString("startName") ?: "",
        endName = getString("endName") ?: "",
        endLat = getDouble("endLat") ?: 0.0,
        endLng = getDouble("endLng") ?: 0.0,
        stops = decodedStops
    )
}

internal fun DocumentSnapshot.toLiveLocation(): LiveLocation? {
    val lat = getDouble("latitude") ?: return null
    val lng = getDouble("longitude") ?: return null
    return LiveLocation(
        latitude = lat,
        longitude = lng,
        speed = (getDouble("speed") ?: 0.0).toFloat(),
        bearing = (getDouble("bearing") ?: 0.0).toFloat(),
        timestamp = getLong("timestamp") ?: 0L,
        active = getBoolean("active") ?: false,
        direction = getString("direction") ?: "",
        routeId = getString("routeId") ?: "",
        driverId = getString("driverId") ?: "",
        isSample = false
    )
}

internal fun DataSnapshot.toLiveLocation(): LiveLocation? {
    val lat = child("latitude").getValue(Double::class.java) ?: return null
    val lng = child("longitude").getValue(Double::class.java) ?: return null
    return LiveLocation(
        latitude = lat,
        longitude = lng,
        speed = (child("speed").getValue(Double::class.java) ?: 0.0).toFloat(),
        bearing = (child("bearing").getValue(Double::class.java) ?: 0.0).toFloat(),
        timestamp = child("timestamp").getValue(Long::class.java) ?: 0L,
        active = child("active").getValue(Boolean::class.java) ?: false,
        direction = child("direction").getValue(String::class.java) ?: "",
        routeId = child("routeId").getValue(String::class.java) ?: "",
        driverId = child("driverId").getValue(String::class.java) ?: "",
        isSample = false
    )
}

internal fun mergeLiveMaps(
    vararg maps: Map<String, LiveLocation>
): Map<String, LiveLocation> {
    val merged = mutableMapOf<String, LiveLocation>()
    maps.forEach { map ->
        map.forEach { (busId, loc) ->
            val current = merged[busId]
            if (current == null || loc.timestamp >= current.timestamp) {
                merged[busId] = loc
            }
        }
    }
    return merged
}
