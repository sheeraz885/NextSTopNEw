package com.yourteam.nextstop.data.remote

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

object FirebaseErrorHandler {
    private const val TAG = "FirestoreError"

    fun handleFirestoreError(
        error: Throwable,
        operationType: OperationType,
        path: String?,
        auth: FirebaseAuth
    ) {
        val user = auth.currentUser
        val providerArray = JSONArray()
        user?.providerData?.forEach { info ->
            val providerObj = JSONObject().apply {
                put("providerId", info.providerId)
                put("displayName", info.displayName ?: JSONObject.NULL)
                put("email", info.email ?: JSONObject.NULL)
                put("photoUrl", info.photoUrl?.toString() ?: JSONObject.NULL)
            }
            providerArray.put(providerObj)
        }

        val authInfo = JSONObject().apply {
            put("userId", user?.uid ?: JSONObject.NULL)
            put("email", user?.email ?: JSONObject.NULL)
            put("emailVerified", user?.isEmailVerified ?: false)
            put("isAnonymous", user?.isAnonymous ?: false)
            put("tenantId", user?.tenantId ?: JSONObject.NULL)
            put("providerInfo", providerArray)
        }

        val errorInfo = JSONObject().apply {
            put("error", error.message ?: error.javaClass.simpleName)
            put("operationType", operationType.name.lowercase())
            put("path", path ?: JSONObject.NULL)
            put("authInfo", authInfo)
        }

        val jsonPayload = errorInfo.toString()
        Log.e(TAG, "Firestore Error ($operationType at $path): $jsonPayload", error)
    }

    fun safeDocId(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(128)
            .ifBlank { "doc_${System.currentTimeMillis()}" }
    }
}
