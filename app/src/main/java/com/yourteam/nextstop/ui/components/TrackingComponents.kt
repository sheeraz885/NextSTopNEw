package com.yourteam.nextstop.ui.components

import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yourteam.nextstop.R
import com.yourteam.nextstop.models.Bus
import com.yourteam.nextstop.models.GeoPoint
import com.yourteam.nextstop.models.LiveLocation
import com.yourteam.nextstop.models.Route
import com.yourteam.nextstop.models.Stop
import com.yourteam.nextstop.ui.student.LocationFreshness
import com.yourteam.nextstop.ui.utils.formatEta
import com.yourteam.nextstop.util.LocationUtils
import com.yourteam.nextstop.utils.KarachiLocations
import com.yourteam.nextstop.utils.KarachiRouteAssetLoader
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource

private const val OPENFREEMAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
private const val ROUTE_SOURCE_ID = "karachi-route-source"
private const val LIVE_SOURCE_ID = "karachi-live-source"
private const val BUS_ICON_ID = "karachi-bus-icon"
private const val DEST_ICON_ID = "karachi-dest-icon"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedTrackerScreen(
    route: Route,
    bus: Bus?,
    stops: List<Stop>,
    busLocation: LiveLocation?,
    passengerLocation: GeoPoint? = null,
    isBusActive: Boolean,
    nextStopName: String,
    etaMinutes: Int,
    boardingEtaMinutes: Int? = null,
    assignedStopId: String? = null,
    passedStopIds: Set<String> = emptySet(),
    locationFreshness: LocationFreshness = LocationFreshness.Unavailable(0),
    isStudentMode: Boolean = false,
    alertEnabled: Boolean = false,
    onToggleAlert: (() -> Unit)? = null,
    onSelectBoardingStop: ((Stop) -> Unit)? = null,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (route.routeCode.isNotBlank()) {
                                "${route.routeCode}: ${route.name}"
                            } else {
                                route.name
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${route.serviceType} • ${bus?.busNumber ?: "Unassigned"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("tracker_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    BusTrackingMap(
                        route = route,
                        stops = stops,
                        busLocation = busLocation,
                        passengerLocation = passengerLocation,
                        assignedStopId = assignedStopId,
                        isBusActive = isBusActive,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            item {
                LiveStatusCard(
                    route = route,
                    bus = bus,
                    busLocation = busLocation,
                    isBusActive = isBusActive,
                    nextStopName = nextStopName,
                    etaMinutes = etaMinutes,
                    boardingEtaMinutes = boardingEtaMinutes,
                    assignedStop = stops.find { it.stopId == assignedStopId },
                    locationFreshness = locationFreshness,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            if (isStudentMode && onToggleAlert != null) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (alertEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                    contentDescription = null,
                                    tint = if (alertEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Approaching Stop Alert",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val selectedName = stops.find { it.stopId == assignedStopId }?.stopName
                                        ?: "Tap a stop below to select"
                                    Text(
                                        text = "Notify within 500m of $selectedName",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = alertEnabled,
                                onCheckedChange = { onToggleAlert() },
                                modifier = Modifier.testTag("proximity_alert_switch")
                            )
                        }
                    }
                }
            }

            item {
                StopProgressHeader(
                    stops = stops,
                    passedCount = passedStopIds.size,
                    isBusActive = isBusActive,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            itemsIndexed(stops, key = { idx, stop -> "${stop.stopId}_$idx" }) { index, stop ->
                val isPassed = passedStopIds.contains(stop.stopId)
                val isNext = isBusActive && stop.stopName.equals(nextStopName, ignoreCase = true)
                val isBoarding = stop.stopId == assignedStopId
                val stopEta = if (isBusActive && busLocation != null) {
                    if (isPassed) {
                        -2
                    } else {
                        LocationUtils.calculateRouteEtaMinutes(
                            busLat = busLocation.latitude,
                            busLon = busLocation.longitude,
                            targetStop = stop,
                            routeStops = stops,
                            speedKmh = busLocation.speed * 3.6f
                        )
                    }
                } else {
                    -1
                }

                StopRowItem(
                    index = index,
                    total = stops.size,
                    stop = stop,
                    isPassed = isPassed,
                    isNext = isNext,
                    isBoarding = isBoarding,
                    etaMinutes = stopEta,
                    selectable = isStudentMode && onSelectBoardingStop != null,
                    onClick = { onSelectBoardingStop?.invoke(stop) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun BusTrackingMap(
    route: Route,
    stops: List<Stop>,
    busLocation: LiveLocation?,
    passengerLocation: GeoPoint?,
    assignedStopId: String?,
    isBusActive: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val primaryColorInt = MaterialTheme.colorScheme.primary.toArgb()
    val tertiaryColorInt = MaterialTheme.colorScheme.tertiary.toArgb()
    val errorColorInt = MaterialTheme.colorScheme.error.toArgb()
    val secondaryColorInt = MaterialTheme.colorScheme.secondary.toArgb()

    val routePath = remember(route.routeId, stops) {
        KarachiRouteAssetLoader.loadGeoJsonPath(context, route.routeId, stops)
    }
    val routeGeoJson = remember(routePath, stops, assignedStopId) {
        buildRouteAndStopsGeoJson(routePath, stops, assignedStopId)
    }
    val liveGeoJson = remember(busLocation, isBusActive, passengerLocation, route.routeCode) {
        buildLiveMarkersGeoJson(
            busLocation = busLocation,
            isBusActive = isBusActive,
            passengerLocation = passengerLocation,
            routeLabel = route.routeCode.ifBlank { "Bus" }
        )
    }

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleLoadError by remember { mutableStateOf(false) }

    val mapView = remember(context) {
        MapLibre.getInstance(context.applicationContext)
        MapView(context).apply {
            onCreate(null)
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        mapView.addOnDidFailLoadingMapListener {
            styleLoadError = true
        }
        mapView.getMapAsync { map ->
            mapLibreMap = map
            map.uiSettings.isCompassEnabled = true
            map.uiSettings.isRotateGesturesEnabled = false

            val initialCenter = when {
                busLocation != null && isBusActive -> LatLng(busLocation.latitude, busLocation.longitude)
                stops.isNotEmpty() -> LatLng(stops.first().latitude, stops.first().longitude)
                else -> LatLng(KarachiLocations.DEFAULT_CENTER.latitude, KarachiLocations.DEFAULT_CENTER.longitude)
            }
            map.cameraPosition = CameraPosition.Builder()
                .target(initialCenter)
                .zoom(11.6)
                .build()

            map.setStyle(Style.Builder().fromUri(OPENFREEMAP_STYLE_URL)) { style ->
                styleLoadError = false
                LocationUtils.vectorToBitmap(context, R.drawable.ic_bus_marker, 84)?.let {
                    style.addImage(BUS_ICON_ID, it)
                }
                LocationUtils.vectorToBitmap(context, R.drawable.ic_college_marker, 72)?.let {
                    style.addImage(DEST_ICON_ID, it)
                }

                setupRouteAndLiveLayers(
                    style = style,
                    routeGeoJson = routeGeoJson,
                    liveGeoJson = liveGeoJson,
                    primaryColorInt = primaryColorInt,
                    secondaryColorInt = secondaryColorInt,
                    tertiaryColorInt = tertiaryColorInt,
                    errorColorInt = errorColorInt
                )

                fitRouteCameraBounds(map, stops, busLocation, isBusActive)
            }
        }
    }

    LaunchedEffect(mapLibreMap, routeGeoJson) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (style.isFullyLoaded) {
            style.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID)?.setGeoJson(routeGeoJson)
        }
    }

    LaunchedEffect(mapLibreMap, liveGeoJson) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (style.isFullyLoaded) {
            style.getSourceAs<GeoJsonSource>(LIVE_SOURCE_ID)?.setGeoJson(liveGeoJson)
        }
    }

    LaunchedEffect(mapLibreMap, route.routeId, stops) {
        val map = mapLibreMap ?: return@LaunchedEffect
        fitRouteCameraBounds(map, stops, busLocation, isBusActive)
    }

    Box(modifier = modifier.testTag("maplibre_tracking_map")) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )

        if (styleLoadError) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(10.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "OpenFreeMap tiles unavailable offline — showing GeoJSON corridor",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        if (stops.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                tonalElevation = 2.dp
            ) {
                Text(
                    text = "${stops.first().stopName} → ${stops.last().stopName}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .testTag("osm_attribution_badge"),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
        ) {
            Text(
                text = "OpenFreeMap • © OpenMapTiles • © OpenStreetMap",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

private fun setupRouteAndLiveLayers(
    style: Style,
    routeGeoJson: String,
    liveGeoJson: String,
    primaryColorInt: Int,
    secondaryColorInt: Int,
    tertiaryColorInt: Int,
    errorColorInt: Int
) {
    if (style.getSource(ROUTE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_SOURCE_ID, routeGeoJson))
    }
    if (style.getSource(LIVE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(LIVE_SOURCE_ID, liveGeoJson))
    }

    if (style.getLayer("karachi-route-line") == null) {
        style.addLayer(
            LineLayer("karachi-route-line", ROUTE_SOURCE_ID).apply {
                setFilter(Expression.eq(Expression.get("kind"), Expression.literal("route")))
                setProperties(
                    PropertyFactory.lineColor(primaryColorInt),
                    PropertyFactory.lineWidth(5f),
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
                )
            }
        )
    }

    if (style.getLayer("karachi-stops-regular") == null) {
        style.addLayer(
            CircleLayer("karachi-stops-regular", ROUTE_SOURCE_ID).apply {
                setFilter(Expression.eq(Expression.get("kind"), Expression.literal("stop")))
                setProperties(
                    PropertyFactory.circleRadius(5.5f),
                    PropertyFactory.circleColor(android.graphics.Color.WHITE),
                    PropertyFactory.circleStrokeWidth(2.5f),
                    PropertyFactory.circleStrokeColor(primaryColorInt)
                )
            }
        )
    }

    if (style.getLayer("karachi-stops-start") == null) {
        style.addLayer(
            CircleLayer("karachi-stops-start", ROUTE_SOURCE_ID).apply {
                setFilter(Expression.eq(Expression.get("kind"), Expression.literal("start")))
                setProperties(
                    PropertyFactory.circleRadius(7.5f),
                    PropertyFactory.circleColor(tertiaryColorInt),
                    PropertyFactory.circleStrokeWidth(2.5f),
                    PropertyFactory.circleStrokeColor(android.graphics.Color.WHITE)
                )
            }
        )
    }

    if (style.getLayer("karachi-stops-end") == null) {
        style.addLayer(
            CircleLayer("karachi-stops-end", ROUTE_SOURCE_ID).apply {
                setFilter(Expression.eq(Expression.get("kind"), Expression.literal("end")))
                setProperties(
                    PropertyFactory.circleRadius(7.5f),
                    PropertyFactory.circleColor(errorColorInt),
                    PropertyFactory.circleStrokeWidth(2.5f),
                    PropertyFactory.circleStrokeColor(android.graphics.Color.WHITE)
                )
            }
        )
    }

    if (style.getLayer("karachi-stops-boarding") == null) {
        style.addLayer(
            CircleLayer("karachi-stops-boarding", ROUTE_SOURCE_ID).apply {
                setFilter(Expression.eq(Expression.get("kind"), Expression.literal("boarding")))
                setProperties(
                    PropertyFactory.circleRadius(8.5f),
                    PropertyFactory.circleColor(secondaryColorInt),
                    PropertyFactory.circleStrokeWidth(3f),
                    PropertyFactory.circleStrokeColor(android.graphics.Color.WHITE)
                )
            }
        )
    }

    if (style.getLayer("karachi-stops-labels") == null) {
        style.addLayer(
            SymbolLayer("karachi-stops-labels", ROUTE_SOURCE_ID).apply {
                setFilter(Expression.neq(Expression.get("kind"), Expression.literal("route")))
                setProperties(
                    PropertyFactory.textField(Expression.get("title")),
                    PropertyFactory.textSize(10.5f),
                    PropertyFactory.textColor(android.graphics.Color.BLACK),
                    PropertyFactory.textHaloColor(android.graphics.Color.WHITE),
                    PropertyFactory.textHaloWidth(1.5f),
                    PropertyFactory.textOffset(arrayOf(0f, 1.3f)),
                    PropertyFactory.textAllowOverlap(false)
                )
            }
        )
    }

    if (style.getLayer("karachi-passenger-layer") == null) {
        style.addLayer(
            CircleLayer("karachi-passenger-layer", LIVE_SOURCE_ID).apply {
                setFilter(Expression.eq(Expression.get("kind"), Expression.literal("passenger")))
                setProperties(
                    PropertyFactory.circleRadius(8f),
                    PropertyFactory.circleColor(tertiaryColorInt),
                    PropertyFactory.circleStrokeWidth(3f),
                    PropertyFactory.circleStrokeColor(android.graphics.Color.WHITE)
                )
            }
        )
    }

    if (style.getLayer("karachi-bus-layer") == null) {
        style.addLayer(
            SymbolLayer("karachi-bus-layer", LIVE_SOURCE_ID).apply {
                setFilter(Expression.eq(Expression.get("kind"), Expression.literal("bus")))
                setProperties(
                    PropertyFactory.iconImage(BUS_ICON_ID),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                    PropertyFactory.iconSize(0.95f),
                    PropertyFactory.textField(Expression.get("title")),
                    PropertyFactory.textSize(11f),
                    PropertyFactory.textColor(primaryColorInt),
                    PropertyFactory.textHaloColor(android.graphics.Color.WHITE),
                    PropertyFactory.textHaloWidth(1.5f),
                    PropertyFactory.textOffset(arrayOf(0f, 1.8f))
                )
            }
        )
    }
}

private fun fitRouteCameraBounds(
    map: MapLibreMap,
    stops: List<Stop>,
    busLocation: LiveLocation?,
    isBusActive: Boolean
) {
    if (stops.size < 2) return
    try {
        val builder = LatLngBounds.Builder()
        stops.forEach { builder.include(LatLng(it.latitude, it.longitude)) }
        if (busLocation != null && isBusActive) {
            builder.include(LatLng(busLocation.latitude, busLocation.longitude))
        }
        map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 80))
    } catch (_: Exception) { }
}

private fun buildRouteAndStopsGeoJson(
    pathPoints: List<GeoPoint>,
    stops: List<Stop>,
    assignedStopId: String?
): String {
    val sb = StringBuilder("""{"type":"FeatureCollection","features":[""")
    var hasFeature = false
    if (pathPoints.size >= 2) {
        val coordsJson = pathPoints.joinToString(",") { "[${it.longitude},${it.latitude}]" }
        sb.append("""{"type":"Feature","properties":{"kind":"route"},"geometry":{"type":"LineString","coordinates":[$coordsJson]}}""")
        hasFeature = true
    }
    stops.sortedBy { it.order }.forEachIndexed { idx, stop ->
        if (hasFeature) sb.append(",")
        val kind = when {
            stop.stopId == assignedStopId -> "boarding"
            idx == 0 -> "start"
            idx == stops.lastIndex -> "end"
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

private fun buildLiveMarkersGeoJson(
    busLocation: LiveLocation?,
    isBusActive: Boolean,
    passengerLocation: GeoPoint?,
    routeLabel: String
): String {
    val features = mutableListOf<String>()
    if (passengerLocation != null) {
        features.add(
            """{"type":"Feature","properties":{"kind":"passenger","title":"You"},"geometry":{"type":"Point","coordinates":[${passengerLocation.longitude},${passengerLocation.latitude}]}}"""
        )
    }
    if (isBusActive && busLocation != null) {
        val safeTitle = "$routeLabel (${"%.0f".format(busLocation.speed * 3.6f)} km/h)".replace("\"", "\\\"")
        features.add(
            """{"type":"Feature","properties":{"kind":"bus","bearing":${busLocation.bearing},"title":"$safeTitle"},"geometry":{"type":"Point","coordinates":[${busLocation.longitude},${busLocation.latitude}]}}"""
        )
    }
    return """{"type":"FeatureCollection","features":[${features.joinToString(",")}]}"""
}

@Composable
private fun LiveStatusCard(
    route: Route,
    bus: Bus?,
    busLocation: LiveLocation?,
    isBusActive: Boolean,
    nextStopName: String,
    etaMinutes: Int,
    boardingEtaMinutes: Int?,
    assignedStop: Stop?,
    locationFreshness: LocationFreshness,
    modifier: Modifier = Modifier
) {
    val statusText = when {
        isBusActive && locationFreshness is LocationFreshness.Stale ->
            "Stale (${locationFreshness.minutesAgo}m ago)"
        isBusActive -> "Active"
        bus?.status.equals("active", ignoreCase = true) -> "Inactive (No Trip)"
        else -> "Offline"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.DirectionsBus,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = bus?.busNumber ?: "Unassigned Bus",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = bus?.busName ?: route.serviceType,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                AssistChip(
                    onClick = {},
                    label = { Text(statusText, style = MaterialTheme.typography.labelSmall) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricColumn(
                    icon = Icons.Default.LocationOn,
                    label = "Next Stop",
                    value = if (isBusActive && nextStopName.isNotBlank()) nextStopName else "Unavailable",
                    modifier = Modifier.weight(1f)
                )
                MetricColumn(
                    icon = Icons.Default.Schedule,
                    label = if (assignedStop != null) "ETA to ${assignedStop.stopName}" else "Next Stop ETA",
                    value = if (!isBusActive) "Unavailable"
                    else formatEta(boardingEtaMinutes ?: etaMinutes),
                    modifier = Modifier.weight(1f)
                )
                MetricColumn(
                    icon = Icons.Default.Speed,
                    label = "Speed",
                    value = if (isBusActive && busLocation != null) {
                        "${"%.0f".format(busLocation.speed * 3.6f)} km/h"
                    } else {
                        "0 km/h"
                    },
                    modifier = Modifier.weight(0.75f)
                )
            }
        }
    }
}

@Composable
private fun MetricColumn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(end = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StopProgressHeader(
    stops: List<Stop>,
    passedCount: Int,
    isBusActive: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Karachi Route Stops (${stops.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            if (isBusActive && stops.isNotEmpty()) {
                Text(
                    text = "$passedCount/${stops.size} passed",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun StopRowItem(
    index: Int,
    total: Int,
    stop: Stop,
    isPassed: Boolean,
    isNext: Boolean,
    isBoarding: Boolean,
    etaMinutes: Int,
    selectable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardColor = when {
        isBoarding -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        isNext -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (selectable) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isBoarding || isNext) 2.dp else 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isPassed -> MaterialTheme.colorScheme.outlineVariant
                            isNext -> MaterialTheme.colorScheme.tertiary
                            isBoarding -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        index == 0 -> Icons.Default.MyLocation
                        index == total - 1 -> Icons.Default.Flag
                        else -> Icons.Default.Place
                    },
                    contentDescription = null,
                    tint = if (isNext || isBoarding) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(15.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stop.stopName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isBoarding || isNext) FontWeight.Bold else FontWeight.Medium,
                    color = if (isPassed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                val badge = when {
                    isBoarding -> "Selected Boarding Stop"
                    isNext -> "Approaching Next"
                    index == 0 -> "Starting Point"
                    index == total - 1 -> "Destination"
                    selectable -> "Tap to set as boarding stop"
                    else -> "Stop #${index + 1}"
                }
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = formatEta(etaMinutes),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    etaMinutes == -2 -> MaterialTheme.colorScheme.onSurfaceVariant
                    etaMinutes >= 0 -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
