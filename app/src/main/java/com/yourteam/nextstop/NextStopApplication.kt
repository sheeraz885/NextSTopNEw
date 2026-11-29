package com.yourteam.nextstop

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.util.Log
import com.yourteam.nextstop.di.AppContainer
import org.maplibre.android.MapLibre

class NextStopApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        try {
            MapLibre.getInstance(this)
        } catch (e: Exception) {
            Log.e("NextStopApp", "MapLibre initialization warning: ${e.message}")
        }
        container = AppContainer(this)
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        val name = "Bus Proximity Alerts"
        val descriptionText = "Notifications for when your Karachi bus is approaching your stop"
        val importance = NotificationManager.IMPORTANCE_HIGH
        val channel = NotificationChannel("bus_proximity", name, importance).apply {
            description = descriptionText
        }
        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }
}
