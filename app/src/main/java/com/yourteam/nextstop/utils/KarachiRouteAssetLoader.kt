package com.yourteam.nextstop.utils

import android.content.Context
import com.yourteam.nextstop.models.GeoPoint
import com.yourteam.nextstop.models.Route
import com.yourteam.nextstop.models.Stop
import kotlinx.serialization.json.Json
import org.json.JSONObject

object KarachiRouteAssetLoader {

    private val jsonParser = Json { ignoreUnknownKeys = true }

    fun loadRoutes(context: Context): List<Route> {
        return try {
            val raw = context.assets.open("karachi_routes.json")
                .bufferedReader()
                .use { it.readText() }
            jsonParser.decodeFromString<List<Route>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Parses local GeoJSON LineString coordinates for a given routeId or falls back to route stops.
     * GeoJSON coordinates are [longitude, latitude].
     */
    fun loadGeoJsonPath(context: Context, routeId: String, fallbackStops: List<Stop>): List<GeoPoint> {
        try {
            val raw = context.assets.open("karachi_routes.geojson")
                .bufferedReader()
                .use { it.readText() }
            val root = JSONObject(raw)
            val features = root.optJSONArray("features") ?: return fallbackStops.map {
                GeoPoint(it.latitude, it.longitude)
            }
            for (i in 0 until features.length()) {
                val feature = features.getJSONObject(i)
                val props = feature.optJSONObject("properties") ?: continue
                if (props.optString("routeId") == routeId) {
                    val geom = feature.optJSONObject("geometry") ?: continue
                    if (geom.optString("type") == "LineString") {
                        val coords = geom.optJSONArray("coordinates") ?: continue
                        val points = mutableListOf<GeoPoint>()
                        for (j in 0 until coords.length()) {
                            val pair = coords.getJSONArray(j)
                            val lng = pair.getDouble(0)
                            val lat = pair.getDouble(1)
                            points.add(GeoPoint(lat, lng))
                        }
                        if (points.size >= 2) return points
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to route stops
        }
        return fallbackStops.sortedBy { it.order }.map { GeoPoint(it.latitude, it.longitude) }
    }

    /**
     * Builds a GeoJSON FeatureCollection string on the fly for MapLibre GeoJsonSource.
     */
    fun buildRouteGeoJson(pathPoints: List<GeoPoint>, stops: List<Stop>): String {
        val sb = StringBuilder()
        sb.append("""{"type":"FeatureCollection","features":[""")

        var hasFeature = false
        if (pathPoints.size >= 2) {
            val coordsJson = pathPoints.joinToString(",") { "[${it.longitude},${it.latitude}]" }
            sb.append("""{"type":"Feature","properties":{"kind":"route"},"geometry":{"type":"LineString","coordinates":[$coordsJson]}}""")
            hasFeature = true
        }

        stops.sortedBy { it.order }.forEachIndexed { idx, stop ->
            if (hasFeature) sb.append(",")
            val kind = when (idx) {
                0 -> "start"
                stops.lastIndex -> "end"
                else -> "stop"
            }
            val safeName = stop.stopName.replace("\"", "\\\"")
            sb.append(
                """{"type":"Feature","properties":{"kind":"$kind","stopId":"${stop.stopId}","title":"$safeName"},"geometry":{"type":"Point","coordinates":[${stop.longitude},${stop.latitude}]}}"""
            )
            hasFeature = true
        }

        sb.append("]}")
        return sb.toString()
    }
}
