package com.yourteam.nextstop.di

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FirebaseFirestore
import com.yourteam.nextstop.R
import com.yourteam.nextstop.data.local.NextStopDatabase
import com.yourteam.nextstop.data.repository.AdminRepository
import com.yourteam.nextstop.data.repository.AuthRepository
import com.yourteam.nextstop.data.repository.DriverRepository
import com.yourteam.nextstop.data.repository.StudentRepository
import com.yourteam.nextstop.service.ProximityNotificationService

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = NextStopDatabase.getInstance(appContext)
    val dao = database.nextStopDao()

    val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }

    val realtimeDb: FirebaseDatabase? by lazy {
        try {
            val projectId = FirebaseApp.getInstance().options.projectId
            val configuredUrl = FirebaseApp.getInstance().options.databaseUrl
            when {
                !configuredUrl.isNullOrBlank() -> FirebaseDatabase.getInstance(configuredUrl)
                !projectId.isNullOrBlank() ->
                    FirebaseDatabase.getInstance("https://$projectId-default-rtdb.firebaseio.com")
                else -> FirebaseDatabase.getInstance()
            }
        } catch (e: Exception) {
            Log.w("AppContainer", "Firebase Realtime Database unavailable: ${e.message}")
            null
        }
    }

    val authRepository = AuthRepository(appContext, dao, auth, firestore)
    val adminRepository = AdminRepository(appContext, dao, auth, firestore, realtimeDb)
    val driverRepository = DriverRepository(dao, auth, firestore, realtimeDb)
    val studentRepository = StudentRepository(appContext, dao, auth, firestore, realtimeDb)
    val proximityNotificationService = ProximityNotificationService(appContext)
}
