package com.yourteam.nextstop.data.repository

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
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
import com.yourteam.nextstop.utils.KarachiRouteAssetLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json

class StudentRepository(
    private val context: Context,
    private val dao: NextStopDao,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val realtimeDb: FirebaseDatabase?
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun getCurrentUid(): String? = auth.currentUser?.uid

    suspend fun getAssignedStopId(uid: String): String? {
        return try {
            val doc = firestore.collection("users").document(uid).get().await()
            doc.getString("assignedStopId") ?: dao.getUser(uid)?.assignedStopId
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            dao.getUser(uid)?.assignedStopId
        }
    }

    suspend fun getHomeStopId(uid: String): String? {
        return try {
            val doc = firestore.collection("users").document(uid).get().await()
            (doc.getString("homeStopId") ?: dao.getUser(uid)?.homeStopId)?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            dao.getUser(uid)?.homeStopId?.takeIf { it.isNotBlank() }
        }
    }

    suspend fun setHomeStopId(uid: String, stopId: String) {
        dao.updateHomeStopId(uid, stopId)
        try {
            firestore.collection("users").document(uid).update(
                mapOf(
                    "homeStopId" to stopId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid", auth)
            throw e
        }
    }

    suspend fun getAlertEnabled(uid: String): Boolean {
        return try {
            val doc = firestore.collection("users").document(uid).get().await()
            doc.getBoolean("alertEnabled") ?: dao.getUser(uid)?.alertEnabled ?: false
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            dao.getUser(uid)?.alertEnabled ?: false
        }
    }

    suspend fun updateAlertEnabled(uid: String, enabled: Boolean) {
        dao.updateAlertEnabled(uid, enabled)
        try {
            firestore.collection("users").document(uid).update(
                mapOf(
                    "alertEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid", auth)
            throw e
        }
    }

    suspend fun getAllRoutes(): List<Route> {
        val local = dao.getAllRoutes().map { it.toModel(json) }
        if (local.isNotEmpty()) return local
        return try {
            val snap = firestore.collection("routes").get().await()
            val remote = snap.documents.mapNotNull { it.toRoute(json) }
            if (remote.isNotEmpty()) {
                remote.forEach { dao.upsertRoute(it.toEntity(json)) }
                remote
            } else {
                KarachiRouteAssetLoader.loadRoutes(context)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            KarachiRouteAssetLoader.loadRoutes(context)
        }
    }

    suspend fun updateAssignedStopId(uid: String, stopId: String) {
        dao.updateAssignedStopId(uid, stopId)
        try {
            firestore.collection("users").document(uid).update(
                mapOf(
                    "assignedStopId" to stopId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid", auth)
            throw e
        }
    }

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
}
