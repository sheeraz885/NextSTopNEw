package com.yourteam.nextstop.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.yourteam.nextstop.data.local.LiveLocationStore
import com.yourteam.nextstop.data.local.NextStopDao
import com.yourteam.nextstop.data.local.toEntity
import com.yourteam.nextstop.data.remote.FirebaseErrorHandler
import com.yourteam.nextstop.data.remote.OperationType
import com.yourteam.nextstop.models.Bus
import com.yourteam.nextstop.models.LiveLocation
import com.yourteam.nextstop.models.Route
import com.yourteam.nextstop.utils.KarachiLocations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json

class DriverRepository(
    private val dao: NextStopDao,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val realtimeDb: FirebaseDatabase?
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun getCurrentUid(): String? = auth.currentUser?.uid

    fun observeAssignedRoutes(uid: String): Flow<List<Route>> = callbackFlow {
        val localJob = launch {
            dao.observeAssignedRoutes(uid).collect { entities ->
                trySend(entities.map { it.toModel(json) })
            }
        }
        val listener = firestore.collection("routes")
            .whereEqualTo("assignedDriverId", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    FirebaseErrorHandler.handleFirestoreError(error, OperationType.LIST, "routes", auth)
                    return@addSnapshotListener
                }
                val remoteRoutes = snapshot?.documents?.mapNotNull { it.toRoute(json) } ?: emptyList()
                launch {
                    remoteRoutes.forEach { dao.upsertRoute(it.toEntity(json)) }
                }
                trySend(remoteRoutes)
            }
        awaitClose {
            listener.remove()
            localJob.cancel()
        }
    }

    fun observeAllRoutes(): Flow<List<Route>> = callbackFlow {
        val localJob = launch {
            dao.observeRoutes().collect { entities ->
                trySend(entities.map { it.toModel(json) })
            }
        }
        val listener = firestore.collection("routes")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    FirebaseErrorHandler.handleFirestoreError(error, OperationType.LIST, "routes", auth)
                    return@addSnapshotListener
                }
                val remoteRoutes = snapshot?.documents?.mapNotNull { it.toRoute(json) } ?: emptyList()
                if (remoteRoutes.isNotEmpty()) {
                    launch {
                        remoteRoutes.forEach { dao.upsertRoute(it.toEntity(json)) }
                    }
                    trySend(remoteRoutes)
                }
            }
        awaitClose {
            listener.remove()
            localJob.cancel()
        }
    }

    suspend fun getBus(busId: String): Bus? {
        dao.getBus(busId)?.toModel()?.let { return it }
        return try {
            val snap = firestore.collection("buses").document(busId).get().await()
            val num = snap.getString("busNumber") ?: return null
            val bus = Bus(
                busId = snap.id,
                busNumber = num,
                busName = snap.getString("busName") ?: "Sindh Peoples Bus",
                status = snap.getString("status") ?: "inactive"
            )
            dao.upsertBus(bus.toEntity())
            bus
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.GET, "buses/$busId", auth)
            null
        }
    }

    suspend fun updateLiveLocation(busId: String, location: LiveLocation) {
        LiveLocationStore.updateLocation(busId, location)

        val driverId = location.driverId.ifBlank { auth.currentUser?.uid.orEmpty() }
        if (driverId.isBlank()) return

        // 1. Publish to Firebase Realtime Database (Spark free plan)
        try {
            realtimeDb?.getReference("live")?.child(busId)?.setValue(
                mapOf(
                    "latitude" to location.latitude,
                    "longitude" to location.longitude,
                    "speed" to location.speed.toDouble(),
                    "bearing" to location.bearing.toDouble(),
                    "timestamp" to location.timestamp,
                    "active" to location.active,
                    "direction" to location.direction,
                    "routeId" to location.routeId,
                    "driverId" to driverId
                )
            )
        } catch (e: Exception) {
            Log.w("DriverRepository", "RTDB live update skipped: ${e.message}")
        }

        // 2. Mirror to provisioned Cloud Firestore /live_locations/{busId} within Karachi geofence
        if (!KarachiLocations.isInsideKarachi(location.latitude, location.longitude)) {
            Log.w(
                "DriverRepository",
                "Device GPS (${location.latitude}, ${location.longitude}) is outside Karachi geofence; Firestore live broadcast skipped."
            )
            return
        }

        try {
            val payload = mapOf(
                "busId" to busId,
                "latitude" to location.latitude,
                "longitude" to location.longitude,
                "speed" to location.speed.toDouble().coerceIn(0.0, 200.0),
                "bearing" to location.bearing.toDouble().coerceIn(0.0, 360.0),
                "timestamp" to location.timestamp.coerceAtLeast(1L),
                "active" to location.active,
                "direction" to location.direction.take(20),
                "routeId" to location.routeId.take(128),
                "driverId" to driverId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection("live_locations").document(busId).set(payload).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.WRITE, "live_locations/$busId", auth)
        }
    }

    suspend fun clearLiveLocation(busId: String) {
        val last = LiveLocationStore.locations.value[busId]
        LiveLocationStore.markInactive(busId)

        val lat = if (last != null && KarachiLocations.isInsideKarachi(last.latitude, last.longitude)) {
            last.latitude
        } else {
            KarachiLocations.DEFAULT_CENTER.latitude
        }
        val lng = if (last != null && KarachiLocations.isInsideKarachi(last.latitude, last.longitude)) {
            last.longitude
        } else {
            KarachiLocations.DEFAULT_CENTER.longitude
        }
        val driverId = auth.currentUser?.uid ?: last?.driverId.orEmpty()
        val now = System.currentTimeMillis()

        try {
            realtimeDb?.getReference("live")?.child(busId)?.updateChildren(
                mapOf(
                    "active" to false,
                    "timestamp" to now
                )
            )
        } catch (e: Exception) {
            Log.w("DriverRepository", "RTDB clearLiveLocation skipped: ${e.message}")
        }

        if (driverId.isBlank()) return

        try {
            firestore.collection("live_locations").document(busId).set(
                mapOf(
                    "busId" to busId,
                    "latitude" to lat,
                    "longitude" to lng,
                    "speed" to 0.0,
                    "bearing" to 0.0,
                    "timestamp" to now,
                    "active" to false,
                    "direction" to (last?.direction ?: ""),
                    "routeId" to (last?.routeId ?: ""),
                    "driverId" to driverId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.WRITE, "live_locations/$busId", auth)
        }
    }
}
