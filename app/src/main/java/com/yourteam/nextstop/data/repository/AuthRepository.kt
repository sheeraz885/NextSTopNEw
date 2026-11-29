package com.yourteam.nextstop.data.repository

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.yourteam.nextstop.data.local.NextStopDao
import com.yourteam.nextstop.data.local.toEntity
import com.yourteam.nextstop.data.remote.FirebaseErrorHandler
import com.yourteam.nextstop.data.remote.OperationType
import com.yourteam.nextstop.models.User
import com.yourteam.nextstop.utils.HackathonSeeder
import com.yourteam.nextstop.utils.KarachiRouteAssetLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AuthRepository(
    private val context: Context,
    private val dao: NextStopDao,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    private val prefs = context.getSharedPreferences("nextstop_auth_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    suspend fun ensureLocalSeeded() = withContext(Dispatchers.IO) {
        if (dao.getAllRoutes().isEmpty()) {
            HackathonSeeder.seedDatabase(context, dao)
        }
    }

    suspend fun restoreSession(): User? {
        ensureLocalSeeded()
        val firebaseUser = auth.currentUser ?: return null
        return syncAndResolveUser(firebaseUser)
    }

    suspend fun signInWithGoogleIdToken(
        idToken: String,
        requestedRole: String = "student",
        preferredName: String? = null,
        preferredHomeStop: String? = null
    ): User {
        ensureLocalSeeded()
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val result = auth.signInWithCredential(credential).await()
        val firebaseUser = result.user
            ?: throw IllegalStateException("Google Sign-In did not return a Firebase user")
        return syncAndResolveUser(
            firebaseUser = firebaseUser,
            requestedRole = requestedRole,
            preferredName = preferredName,
            preferredHomeStop = preferredHomeStop
        )
    }

    private suspend fun syncAndResolveUser(
        firebaseUser: FirebaseUser,
        requestedRole: String? = null,
        preferredName: String? = null,
        preferredHomeStop: String? = null
    ): User {
        val uid = firebaseUser.uid
        val email = (firebaseUser.email ?: "").trim().lowercase()
        val cleanPreferredName = preferredName?.trim()?.takeIf { it.isNotBlank() }
        val cleanPreferredStop = preferredHomeStop?.trim()?.takeIf { it.isNotBlank() }
        val displayName = cleanPreferredName
            ?: firebaseUser.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").ifBlank { "Karachi Commuter" }
        val isVerified = firebaseUser.isEmailVerified

        val isBootstrappedAdmin = isVerified && email == BOOTSTRAPPED_ADMIN_EMAIL
        var isAdminMarkerPresent = false
        if (!isBootstrappedAdmin) {
            try {
                val adminSnap = withTimeoutOrNull(4000L) {
                    firestore.collection("admins").document(uid).get().await()
                }
                isAdminMarkerPresent = adminSnap?.exists() == true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }

        var existingDocData: Map<String, Any>? = null
        try {
            val snap = withTimeoutOrNull(4000L) {
                firestore.collection("users").document(uid).get().await()
            }
            if (snap != null && snap.exists()) {
                existingDocData = snap.data
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.GET, "users/$uid", auth)
        }

        val localCachedUser = dao.getUser(uid)?.toModel()

        val invitedDriver = if (isVerified && email.isNotBlank() && !isBootstrappedAdmin && !isAdminMarkerPresent) {
            checkAndClaimInvitedDriver(email)
        } else {
            false
        }

        val existingRole = (existingDocData?.get("role") as? String)
            ?: localCachedUser?.role
            ?: prefs.getString(KEY_ACTIVE_ROLE, null)

        val resolvedRole = when (requestedRole) {
            "admin" -> {
                if (!isBootstrappedAdmin && !isAdminMarkerPresent) {
                    throw IllegalStateException("This Google account is not authorized as a Fleet Admin. Please use the Student or Driver portal.")
                }
                "admin"
            }
            "driver" -> "driver"
            "student" -> "student"
            else -> when {
                !existingRole.isNullOrBlank() -> existingRole
                isBootstrappedAdmin || isAdminMarkerPresent -> "admin"
                invitedDriver -> "driver"
                else -> "student"
            }
        }

        val isActive = (existingDocData?.get("isActive") as? Boolean) ?: localCachedUser?.isActive ?: true
        val isAuthorized = (existingDocData?.get("isAuthorized") as? Boolean) ?: localCachedUser?.isAuthorized ?: true

        if (resolvedRole == "driver" && (!isActive || !isAuthorized)) {
            throw IllegalStateException("Driver account is deactivated or awaiting admin authorization.")
        }

        val assignedStopId = (existingDocData?.get("assignedStopId") as? String) ?: localCachedUser?.assignedStopId
        val homeStopId = cleanPreferredStop
            ?: (existingDocData?.get("homeStopId") as? String)
            ?: localCachedUser?.homeStopId
        val alertEnabled = (existingDocData?.get("alertEnabled") as? Boolean) ?: localCachedUser?.alertEnabled ?: false
        val savedName = cleanPreferredName
            ?: (existingDocData?.get("name") as? String)?.takeIf { it.isNotBlank() }
            ?: localCachedUser?.name?.takeIf { it.isNotBlank() }
            ?: displayName

        val user = User(
            uid = uid,
            name = savedName,
            email = email,
            role = resolvedRole,
            isActive = isActive,
            isAuthorized = isAuthorized,
            assignedStopId = assignedStopId,
            homeStopId = homeStopId,
            alertEnabled = alertEnabled
        )

        try {
            if (existingDocData == null) {
                val payload = hashMapOf<String, Any?>(
                    "userId" to uid,
                    "name" to user.name,
                    "email" to user.email,
                    "role" to user.role,
                    "isActive" to user.isActive,
                    "isAuthorized" to user.isAuthorized,
                    "assignedStopId" to user.assignedStopId,
                    "homeStopId" to user.homeStopId,
                    "alertEnabled" to user.alertEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                firestore.collection("users").document(uid).set(payload).await()
            } else if (existingRole != resolvedRole || cleanPreferredName != null || cleanPreferredStop != null) {
                val updates = mutableMapOf<String, Any?>(
                    "role" to user.role,
                    "name" to user.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPreferredStop != null) {
                    updates["homeStopId"] = cleanPreferredStop
                }
                firestore.collection("users").document(uid).update(updates).await()
            }

            if (isBootstrappedAdmin) {
                ensureBootstrappedAdminArtifacts(uid, email)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.WRITE, "users/$uid", auth)
        }

        dao.upsertUser(user.toEntity())
        prefs.edit()
            .putString(KEY_CURRENT_UID, user.uid)
            .putString(KEY_ACTIVE_ROLE, user.role)
            .apply()
        _currentUser.value = user
        return user
    }

    private suspend fun checkAndClaimInvitedDriver(email: String): Boolean {
        val safeId = FirebaseErrorHandler.safeDocId(email)
        return try {
            withTimeoutOrNull(3500L) {
                val docRef = firestore.collection("invited_drivers").document(safeId)
                val snap = docRef.get().await()
                if (snap.exists()) {
                    true
                } else {
                    val querySnap = firestore.collection("invited_drivers")
                        .whereEqualTo("email", email)
                        .limit(1)
                        .get()
                        .await()
                    !querySnap.isEmpty
                }
            } ?: false
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w("AuthRepository", "Invited driver lookup skipped: ${e.message}")
            false
        }
    }

    private suspend fun ensureBootstrappedAdminArtifacts(uid: String, email: String) {
        try {
            val adminRef = firestore.collection("admins").document(uid)
            val adminSnap = adminRef.get().await()
            if (!adminSnap.exists()) {
                adminRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to email,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val routesSnap = firestore.collection("routes").limit(1).get().await()
            if (routesSnap.isEmpty) {
                seedKarachiFleetToFirestore()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            FirebaseErrorHandler.handleFirestoreError(e, OperationType.WRITE, "admins/$uid", auth)
        }
    }

    suspend fun seedKarachiFleetToFirestore() {
        val batch = firestore.batch()

        val hubRef = firestore.collection("config").document("college")
        batch.set(
            hubRef,
            mapOf(
                "name" to "Karachi Central (Tower)",
                "latitude" to 24.8486,
                "longitude" to 67.0085,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        val buses = listOf(
            Triple("BUS001", "KHI-R9-001 (Demo)", "Sindh Peoples Bus — Route R9"),
            Triple("BUS002", "KHI-R1-002 (Demo)", "Sindh Peoples Bus — Route R1"),
            Triple("BUS003", "KHI-R2-003 (Demo)", "Sindh Peoples Bus — Route R2"),
            Triple("BUS004", "KHI-R3-004 (Demo)", "Sindh Peoples Bus — Route R3"),
            Triple("BUS005", "KHI-EV1-005 (Demo)", "Sindh EV Bus — Route EV-1")
        )
        buses.forEach { (id, num, name) ->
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

        val routes = KarachiRouteAssetLoader.loadRoutes(context)
        routes.forEach { route ->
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
    }

    fun getCurrentUid(): String? = auth.currentUser?.uid ?: _currentUser.value?.uid

    suspend fun logout() {
        withContext(NonCancellable) {
            prefs.edit()
                .remove(KEY_CURRENT_UID)
                .remove(KEY_ACTIVE_ROLE)
                .apply()
            _currentUser.value = null
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (_: Exception) { }
            auth.signOut()
        }
    }

    companion object {
        private const val KEY_CURRENT_UID = "current_uid"
        private const val KEY_ACTIVE_ROLE = "active_role"
        const val BOOTSTRAPPED_ADMIN_EMAIL = "sherazahmed5456@gmail.com"
    }
}
