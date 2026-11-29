package com.yourteam.nextstop.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.yourteam.nextstop.models.Stop
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object LocationUtils {
    private const val EARTH_RADIUS_KM = 6371.0
    private const val MIN_SPEED_KMH = 18.0

    fun isGpsEnabled(context: Context): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    fun haversineKm(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) *
            cos(Math.toRadians(lat2)) *
            sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_KM * c
    }

    /**
     * Calculates ETA in minutes along the route stops from bus location to target stop,
     * using actual bus speed when available and a realistic city traffic floor.
     */
    fun calculateRouteEtaMinutes(
        busLat: Double,
        busLon: Double,
        targetStop: Stop,
        routeStops: List<Stop>,
        speedKmh: Float
    ): Int {
        val sortedStops = routeStops.sortedBy { it.order }
        val nextStop = findNextStop(busLat, busLon, sortedStops)
        val distKm = if (nextStop != null && targetStop.order >= nextStop.order) {
            var total = haversineKm(busLat, busLon, nextStop.latitude, nextStop.longitude)
            val startIdx = sortedStops.indexOfFirst { it.stopId == nextStop.stopId }
            val endIdx = sortedStops.indexOfFirst { it.stopId == targetStop.stopId }
            if (startIdx >= 0 && endIdx > startIdx) {
                for (i in startIdx until endIdx) {
                    total += haversineKm(
                        sortedStops[i].latitude, sortedStops[i].longitude,
                        sortedStops[i + 1].latitude, sortedStops[i + 1].longitude
                    )
                }
            }
            total
        } else {
            haversineKm(busLat, busLon, targetStop.latitude, targetStop.longitude)
        }
        val effectiveSpeed = maxOf(speedKmh.toDouble(), MIN_SPEED_KMH)
        val timeHours = distKm / effectiveSpeed
        return (timeHours * 60).toInt().coerceAtLeast(1)
    }

    fun calculateEtaMinutes(
        busLat: Double, busLon: Double,
        stopLat: Double, stopLon: Double,
        speedKmh: Float
    ): Int {
        val distKm = haversineKm(busLat, busLon, stopLat, stopLon)
        val effectiveSpeed = maxOf(speedKmh.toDouble(), MIN_SPEED_KMH)
        val timeHours = distKm / effectiveSpeed
        return (timeHours * 60).toInt().coerceAtLeast(1)
    }

    fun findNextStop(
        busLat: Double,
        busLon: Double,
        stops: List<Stop>
    ): Stop? {
        if (stops.isEmpty()) return null
        val sortedStops = stops.sortedBy { it.order }
        if (sortedStops.size == 1) return sortedStops[0]

        var bestSegmentIndex = 0
        var bestProjectionDist = Double.MAX_VALUE

        for (i in 0 until sortedStops.size - 1) {
            val ax = sortedStops[i].latitude
            val ay = sortedStops[i].longitude
            val bx = sortedStops[i + 1].latitude
            val by = sortedStops[i + 1].longitude

            val dx = bx - ax
            val dy = by - ay
            val len2 = dx * dx + dy * dy
            val t = if (len2 < 1e-10) 0.0
            else ((busLat - ax) * dx + (busLon - ay) * dy) / len2
            val tClamped = t.coerceIn(0.0, 1.0)

            val projLat = ax + tClamped * dx
            val projLon = ay + tClamped * dy
            val dist = haversineKm(busLat, busLon, projLat, projLon)
            if (dist < bestProjectionDist) {
                bestProjectionDist = dist
                bestSegmentIndex = i
            }
        }

        val segEnd = sortedStops[bestSegmentIndex + 1]
        val distToSegEnd = haversineKm(busLat, busLon, segEnd.latitude, segEnd.longitude)

        return if (distToSegEnd < 0.25 && bestSegmentIndex + 2 < sortedStops.size) {
            sortedStops[bestSegmentIndex + 2]
        } else {
            sortedStops[bestSegmentIndex + 1]
        }
    }

    fun getPassedStopIds(
        busLat: Double,
        busLon: Double,
        stops: List<Stop>
    ): Set<String> {
        if (stops.isEmpty()) return emptySet()
        val sortedStops = stops.sortedBy { it.order }
        val nextStop = findNextStop(busLat, busLon, stops) ?: return emptySet()
        return sortedStops
            .filter { it.order < nextStop.order }
            .map { it.stopId }
            .toSet()
    }

    fun vectorToBitmap(context: Context, vectorResId: Int, sizePx: Int = 96): Bitmap? {
        return try {
            val vectorDrawable = ContextCompat.getDrawable(context, vectorResId) ?: return null
            val width = vectorDrawable.intrinsicWidth.takeIf { it > 0 } ?: sizePx
            val height = vectorDrawable.intrinsicHeight.takeIf { it > 0 } ?: sizePx
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            vectorDrawable.setBounds(0, 0, canvas.width, canvas.height)
            vectorDrawable.draw(canvas)
            bitmap
        } catch (_: Exception) {
            null
        }
    }
}
