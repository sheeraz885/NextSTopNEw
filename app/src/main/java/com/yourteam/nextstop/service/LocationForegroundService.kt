package com.yourteam.nextstop.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Binder
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.yourteam.nextstop.MainActivity
import com.yourteam.nextstop.NextStopApplication
import com.yourteam.nextstop.R
import com.yourteam.nextstop.data.local.NextStopDao
import com.yourteam.nextstop.data.repository.DriverRepository
import com.yourteam.nextstop.models.LiveLocation
import com.yourteam.nextstop.models.TripState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LocationForegroundService : Service() {

    companion object {
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val EXTRA_ROUTE_ID = "EXTRA_ROUTE_ID"
        const val EXTRA_BUS_ID = "EXTRA_BUS_ID"
        const val EXTRA_DIRECTION = "EXTRA_DIRECTION"
        private const val NOTIFICATION_CHANNEL_ID = "bus_tracking_channel"
        private const val NOTIFICATION_ID = 101
    }

    private val driverRepository: DriverRepository by lazy {
        (application as NextStopApplication).container.driverRepository
    }
    private val dao: NextStopDao by lazy {
        (application as NextStopApplication).container.dao
    }

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback

    private val _tripState = MutableStateFlow<TripState>(TripState.Stopped)
    val tripState: StateFlow<TripState> = _tripState.asStateFlow()

    private val _isTracking = MutableStateFlow(false)
    val isTracking: StateFlow<Boolean> = _isTracking.asStateFlow()

    private val _activeRouteId = MutableStateFlow<String?>(null)
    val activeRouteId: StateFlow<String?> = _activeRouteId.asStateFlow()

    private var currentRouteId: String? = null
    private var currentBusId: String? = null
    private var currentDirection: String = "to_city"

    inner class LocalBinder : Binder() {
        fun getService(): LocationForegroundService = this@LocationForegroundService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()
        initLocationCallback()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val routeId = intent.getStringExtra(EXTRA_ROUTE_ID)
                val busId = intent.getStringExtra(EXTRA_BUS_ID)
                val direction = intent.getStringExtra(EXTRA_DIRECTION) ?: "to_city"
                if (routeId != null && busId != null) {
                    startTracking(routeId, busId, direction)
                }
            }
            ACTION_STOP -> {
                stopTracking()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private fun startTracking(routeId: String, busId: String, direction: String) {
        currentRouteId = routeId
        currentBusId = busId
        currentDirection = direction
        _activeRouteId.value = routeId
        _isTracking.value = true

        startForeground(NOTIFICATION_ID, buildNotification())

        serviceScope.launch {
            try {
                dao.updateBusStatus(busId, "active")
            } catch (_: Exception) { }
        }

        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            4000L
        ).setMinUpdateIntervalMillis(2000L)
            .build()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
            == PackageManager.PERMISSION_GRANTED
        ) {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
        }
    }

    private fun stopTracking() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
        val busId = currentBusId
        if (busId != null) {
            serviceScope.launch {
                try {
                    driverRepository.clearLiveLocation(busId)
                    dao.updateBusStatus(busId, "inactive")
                } catch (_: Exception) { }
            }
        }
        _isTracking.value = false
        _tripState.value = TripState.Stopped
        currentRouteId = null
        currentBusId = null
        _activeRouteId.value = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun initLocationCallback() {
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location = result.lastLocation ?: return
                val busId = currentBusId ?: return
                val routeId = currentRouteId ?: ""
                val driverId = driverRepository.getCurrentUid() ?: ""

                val validSpeed = if (location.hasSpeed() && location.speed > 0.5f) location.speed else 0f

                _tripState.value = TripState.Running(
                    speed = validSpeed,
                    latitude = location.latitude,
                    longitude = location.longitude
                )

                val liveLocation = LiveLocation(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    speed = validSpeed,
                    bearing = if (location.hasBearing()) location.bearing else 0f,
                    timestamp = System.currentTimeMillis(),
                    active = true,
                    direction = currentDirection,
                    routeId = routeId,
                    driverId = driverId,
                    isSample = false
                )

                serviceScope.launch {
                    try {
                        driverRepository.updateLiveLocation(busId, liveLocation)
                    } catch (_: Exception) { }
                }
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            "Karachi Bus Tracking",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows when the driver GPS trip tracking is active"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("NextStop Karachi")
            .setContentText("Live GPS trip tracking is active")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }
}
