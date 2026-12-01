package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint as AndroidPaint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.example.domain.ActivityRecord
import com.example.domain.AutoPauseCalibration
import com.example.domain.ElevationPoint
import com.example.domain.Formatters
import com.example.domain.MapEnginePreference
import com.example.domain.MapVisualStyle
import com.example.domain.SportType
import com.example.domain.SyncStatus
import com.example.domain.TrackPoint
import com.example.domain.UnitSystem
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.AmberCautionSoft
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.CyanPulseSoft
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.ElectricVoltSoft
import com.example.ui.theme.EmeraldLock
import com.example.ui.theme.ForgeEmber
import com.example.ui.theme.ForgeEmberSoft
import com.example.ui.theme.ForgedSlate
import com.example.ui.theme.ObsidianCarbon
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker as OsmMarker
import org.osmdroid.views.overlay.Polyline as OsmPolyline
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

fun sportColor(sportType: SportType): Color = when (sportType) {
    SportType.RUNNING -> ForgeEmber
    SportType.CYCLING -> ElectricVolt
    SportType.WALKING -> CyanPulse
}

fun sportSoftColor(sportType: SportType): Color = when (sportType) {
    SportType.RUNNING -> ForgeEmberSoft
    SportType.CYCLING -> ElectricVoltSoft
    SportType.WALKING -> CyanPulseSoft
}

fun sportIcon(sportType: SportType): ImageVector = when (sportType) {
    SportType.RUNNING -> Icons.AutoMirrored.Filled.DirectionsRun
    SportType.CYCLING -> Icons.Filled.DirectionsBike
    SportType.WALKING -> Icons.AutoMirrored.Filled.DirectionsWalk
}

@Composable
fun SportBadge(sportType: SportType, modifier: Modifier = Modifier) {
    val accent = sportColor(sportType)
    val bg = sportSoftColor(sportType)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = sportIcon(sportType),
            contentDescription = sportType.displayName,
            tint = accent,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = sportType.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
    }
}

@Composable
fun AutoPauseCalibrationBanner(
    calibration: AutoPauseCalibration?,
    enabled: Boolean,
    unitSystem: UnitSystem,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val thresholdStr = calibration?.let { Formatters.formatSpeed(it.thresholdMps, unitSystem) } ?: "--"
    val sourceText = when {
        !enabled -> "Auto-pause disabled"
        calibration == null -> "Calibrating speed threshold…"
        calibration.isManualOverride -> "Manual threshold override"
        calibration.isAdaptiveFromLastTwo ->
            "Calibrated from last 2 ${calibration.sportType.displayName.lowercase()} workouts (${(calibration.sensitivityRatio * 100).roundToInt()}%)"
        else -> "Baseline default (${calibration.basedOnActivityCount}/2 workouts recorded)"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .border(1.dp, SteelBorder, RoundedCornerShape(14.dp)),
        color = SteelSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (enabled) AmberCautionSoft else ForgedSlate),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PauseCircle,
                    contentDescription = "Auto-pause threshold",
                    tint = if (enabled) AmberCaution else SlateMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (enabled) "Auto-Pause below $thresholdStr" else "Auto-Pause Off",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = sourceText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onClick != null) {
                Text(
                    text = "Tune",
                    style = MaterialTheme.typography.labelLarge,
                    color = ForgeEmber
                )
            }
        }
    }
}

@Composable
fun ActivitySummaryCard(
    activity: ActivityRecord,
    unitSystem: UnitSystem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateStr = remember(activity.startTimeMs) {
        SimpleDateFormat("MMM d • HH:mm", Locale.US).format(Date(activity.startTimeMs))
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("activity_card_${activity.activityId}")
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = ForgedSlate),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SportBadge(activity.sportType)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (activity.syncStatus == SyncStatus.SYNCED) {
                            Icons.Filled.CloudDone
                        } else {
                            Icons.Filled.CloudQueue
                        },
                        contentDescription = activity.syncStatus.name,
                        tint = if (activity.syncStatus == SyncStatus.SYNCED) EmeraldLock else AmberCaution,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = activity.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricMiniBlock(
                    label = "Distance",
                    value = Formatters.formatDistance(activity.distanceMeters, unitSystem)
                )
                MetricMiniBlock(
                    label = "Moving Time",
                    value = Formatters.formatDuration(activity.movingDurationMs)
                )
                MetricMiniBlock(
                    label = if (activity.sportType == SportType.CYCLING) "Avg Speed" else "Avg Pace",
                    value = Formatters.formatPrimaryRate(activity.avgSpeedMps, activity.sportType, unitSystem)
                )
            }
        }
    }
}

@Composable
fun MetricMiniBlock(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
    }
}

fun hasConfiguredMapsKey(): Boolean {
    val key = BuildConfig.MAPS_API_KEY
    return key.isNotBlank() && key != "YOUR_GOOGLE_MAPS_API_KEY"
}

@Composable
fun PaceForgeMapView(
    points: List<TrackPoint>,
    currentLocation: TrackPoint?,
    mapStyle: MapVisualStyle,
    sportType: SportType,
    mapEngine: MapEnginePreference = MapEnginePreference.AUTO,
    isMyLocationEnabled: Boolean = false,
    showStartEndPins: Boolean = true,
    onMapClick: ((LatLng) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val keysReady = remember { hasConfiguredMapsKey() }
    val useGoogleMaps = when (mapEngine) {
        MapEnginePreference.GOOGLE_MAPS -> keysReady
        MapEnginePreference.OPENSTREETMAP -> false
        MapEnginePreference.AUTO -> keysReady
    }

    if (useGoogleMaps) {
        GooglePaceForgeMap(
            points = points,
            currentLocation = currentLocation,
            mapStyle = mapStyle,
            sportType = sportType,
            isMyLocationEnabled = isMyLocationEnabled,
            showStartEndPins = showStartEndPins,
            onMapClick = onMapClick,
            modifier = modifier
        )
    } else {
        OpenStreetPaceForgeMap(
            points = points,
            currentLocation = currentLocation,
            mapStyle = mapStyle,
            sportType = sportType,
            showStartEndPins = showStartEndPins,
            googleRequestedWithoutKey = (mapEngine == MapEnginePreference.GOOGLE_MAPS && !keysReady),
            onMapClick = onMapClick,
            modifier = modifier
        )
    }
}

@Composable
private fun GooglePaceForgeMap(
    points: List<TrackPoint>,
    currentLocation: TrackPoint?,
    mapStyle: MapVisualStyle,
    sportType: SportType,
    isMyLocationEnabled: Boolean,
    showStartEndPins: Boolean,
    onMapClick: ((LatLng) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val defaultTarget = currentLocation?.let { LatLng(it.latitude, it.longitude) }
        ?: points.lastOrNull()?.let { LatLng(it.latitude, it.longitude) }
        ?: LatLng(37.7749, -122.4194)

    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultTarget, 15f)
    }

    LaunchedEffect(points.size, currentLocation) {
        if (points.size >= 2 && onMapClick == null) {
            val boundsBuilder = LatLngBounds.builder()
            points.forEach { boundsBuilder.include(LatLng(it.latitude, it.longitude)) }
            runCatching {
                cameraState.animate(CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), 72))
            }
        } else if (currentLocation != null) {
            runCatching {
                cameraState.animate(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(currentLocation.latitude, currentLocation.longitude),
                        16f
                    )
                )
            }
        }
    }

    val darkStyleOptions = remember(context) {
        runCatching {
            MapStyleOptions.loadRawResourceStyle(context, R.raw.map_style_dark)
        }.getOrNull()
    }

    val properties = remember(mapStyle, isMyLocationEnabled, darkStyleOptions) {
        MapProperties(
            isMyLocationEnabled = isMyLocationEnabled,
            mapType = when (mapStyle) {
                MapVisualStyle.SATELLITE -> MapType.HYBRID
                MapVisualStyle.TERRAIN -> MapType.TERRAIN
                MapVisualStyle.NORMAL, MapVisualStyle.DARK_ATHLETIC -> MapType.NORMAL
            },
            mapStyleOptions = if (mapStyle == MapVisualStyle.DARK_ATHLETIC) darkStyleOptions else null
        )
    }

    val uiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = true,
            compassEnabled = true,
            myLocationButtonEnabled = isMyLocationEnabled
        )
    }

    GoogleMap(
        modifier = modifier.clip(RoundedCornerShape(18.dp)),
        cameraPositionState = cameraState,
        properties = properties,
        uiSettings = uiSettings,
        onMapClick = { latLng -> onMapClick?.invoke(latLng) }
    ) {
        if (points.size >= 2) {
            Polyline(
                points = points.map { LatLng(it.latitude, it.longitude) },
                color = sportColor(sportType),
                width = 11f
            )
        }
        if (showStartEndPins && points.isNotEmpty()) {
            val first = points.first()
            Marker(
                state = MarkerState(position = LatLng(first.latitude, first.longitude)),
                title = "Start",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)
            )
            if (points.size >= 2) {
                val last = points.last()
                Marker(
                    state = MarkerState(position = LatLng(last.latitude, last.longitude)),
                    title = if (onMapClick != null) "Waypoint ${points.size}" else "Finish",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE)
                )
            }
        }
    }
}

@Composable
private fun OpenStreetPaceForgeMap(
    points: List<TrackPoint>,
    currentLocation: TrackPoint?,
    mapStyle: MapVisualStyle,
    sportType: SportType,
    showStartEndPins: Boolean,
    googleRequestedWithoutKey: Boolean,
    onMapClick: ((LatLng) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnMapClick by rememberUpdatedState(onMapClick)
    val routeColorArgb = sportColor(sportType).toArgb()

    // Configure osmdroid cache strictly in internal cacheDir (no external storage permissions needed)
    remember(context) {
        val appCtx = context.applicationContext
        val baseDir = File(appCtx.cacheDir, "osmdroid")
        val tileCacheDir = File(baseDir, "tile")
        tileCacheDir.mkdirs()
        val cfg = Configuration.getInstance()
        cfg.osmdroidBasePath = baseDir
        cfg.osmdroidTileCache = tileCacheDir
        cfg.userAgentValue = appCtx.packageName
        cfg.load(appCtx, appCtx.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE))
        true
    }

    val startIcon = remember(context) { createCircleMarkerDrawable(context, EmeraldLock.toArgb(), 30) }
    val endIcon = remember(context) { createCircleMarkerDrawable(context, ForgeEmber.toArgb(), 30) }
    val liveIcon = remember(context) { createCircleMarkerDrawable(context, CyanPulse.toArgb(), 34) }
    val lastCameraSignature = remember { mutableStateOf("") }

    val mapView = remember(context) {
        MapView(context).apply {
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
            isTilesScaledToDpi = true
            controller.setZoom(15.0)
            val fallbackPoint = currentLocation?.let { GeoPoint(it.latitude, it.longitude) }
                ?: points.lastOrNull()?.let { GeoPoint(it.latitude, it.longitude) }
                ?: GeoPoint(37.7749, -122.4194)
            controller.setCenter(fallbackPoint)
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, SteelBorder, RoundedCornerShape(18.dp))
    ) {
        AndroidView(
            factory = { mapView },
            update = { mv ->
                val targetTileSource = when (mapStyle) {
                    MapVisualStyle.TERRAIN, MapVisualStyle.SATELLITE -> TileSourceFactory.OpenTopo
                    MapVisualStyle.NORMAL, MapVisualStyle.DARK_ATHLETIC -> TileSourceFactory.MAPNIK
                }
                if (mv.tileProvider.tileSource.name() != targetTileSource.name()) {
                    mv.setTileSource(targetTileSource)
                }
                mv.overlayManager.tilesOverlay.setColorFilter(
                    if (mapStyle == MapVisualStyle.DARK_ATHLETIC) TilesOverlay.INVERT_COLORS else null
                )

                mv.overlays.clear()

                if (currentOnMapClick != null) {
                    mv.overlays.add(
                        MapEventsOverlay(object : MapEventsReceiver {
                            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                                currentOnMapClick?.invoke(LatLng(p.latitude, p.longitude))
                                return true
                            }

                            override fun longPressHelper(p: GeoPoint): Boolean = false
                        })
                    )
                }

                if (points.size >= 2) {
                    val polyline = OsmPolyline(mv).apply {
                        setPoints(points.map { GeoPoint(it.latitude, it.longitude) })
                        outlinePaint.color = routeColorArgb
                        outlinePaint.strokeWidth = 10f
                        outlinePaint.strokeCap = AndroidPaint.Cap.ROUND
                        outlinePaint.strokeJoin = AndroidPaint.Join.ROUND
                    }
                    mv.overlays.add(polyline)
                }

                if (showStartEndPins && points.isNotEmpty()) {
                    val first = points.first()
                    mv.overlays.add(
                        OsmMarker(mv).apply {
                            position = GeoPoint(first.latitude, first.longitude)
                            title = "Start"
                            icon = startIcon
                            setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_CENTER)
                        }
                    )
                    if (points.size >= 2) {
                        val last = points.last()
                        mv.overlays.add(
                            OsmMarker(mv).apply {
                                position = GeoPoint(last.latitude, last.longitude)
                                title = if (currentOnMapClick != null) "Waypoint ${points.size}" else "Finish"
                                icon = endIcon
                                setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_CENTER)
                            }
                        )
                    }
                }

                if (currentLocation != null) {
                    mv.overlays.add(
                        OsmMarker(mv).apply {
                            position = GeoPoint(currentLocation.latitude, currentLocation.longitude)
                            title = "Current Location"
                            icon = liveIcon
                            setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_CENTER)
                        }
                    )
                }

                val camSig = when {
                    points.size >= 2 && currentOnMapClick == null ->
                        "route:${points.size}:${points.first().latitude}:${points.last().longitude}"
                    currentLocation != null ->
                        "loc:${currentLocation.latitude}:${currentLocation.longitude}"
                    else -> ""
                }
                if (camSig.isNotBlank() && camSig != lastCameraSignature.value) {
                    lastCameraSignature.value = camSig
                    if (points.size >= 2 && currentOnMapClick == null) {
                        val bbox = BoundingBox.fromGeoPoints(points.map { GeoPoint(it.latitude, it.longitude) })
                        mv.post {
                            runCatching { mv.zoomToBoundingBox(bbox, true, 72) }
                        }
                    } else if (currentLocation != null) {
                        mv.controller.animateTo(GeoPoint(currentLocation.latitude, currentLocation.longitude))
                        if (mv.zoomLevelDouble < 14.5) {
                            mv.controller.setZoom(16.0)
                        }
                    }
                }

                mv.invalidate()
            },
            modifier = Modifier.fillMaxSize()
        )

        Surface(
            color = ObsidianCarbon.copy(alpha = 0.78f),
            shape = RoundedCornerShape(50),
            border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
        ) {
            Text(
                text = if (googleRequestedWithoutKey) {
                    "OSM active (set MAPS_API_KEY in Secrets for Google Maps)"
                } else {
                    "OpenStreetMap"
                },
                style = MaterialTheme.typography.labelSmall,
                color = CyanPulse,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        Surface(
            color = ObsidianCarbon.copy(alpha = 0.72f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
        ) {
            Text(
                text = stringResource(R.string.osm_attribution),
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

private fun createCircleMarkerDrawable(
    context: Context,
    fillColorArgb: Int,
    sizePx: Int
): BitmapDrawable {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
    val r = sizePx / 2f
    paint.color = android.graphics.Color.WHITE
    canvas.drawCircle(r, r, r - 1f, paint)
    paint.color = fillColorArgb
    canvas.drawCircle(r, r, r * 0.72f, paint)
    return BitmapDrawable(context.resources, bmp)
}

@Composable
fun RouteMiniTraceCanvas(
    points: List<TrackPoint>,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val minLat = points.minOf { it.latitude }
        val maxLat = points.maxOf { it.latitude }
        val minLng = points.minOf { it.longitude }
        val maxLng = points.maxOf { it.longitude }
        val latSpan = (maxLat - minLat).coerceAtLeast(1e-5)
        val lngSpan = (maxLng - minLng).coerceAtLeast(1e-5)
        val pad = 12f
        val w = size.width - pad * 2
        val h = size.height - pad * 2

        val path = Path()
        points.forEachIndexed { idx, p ->
            val x = pad + ((p.longitude - minLng) / lngSpan).toFloat() * w
            val y = pad + (1f - ((p.latitude - minLat) / latSpan).toFloat()) * h
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun ElevationProfileCanvas(
    profile: List<ElevationPoint>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (profile.size < 2) return@Canvas
        val minE = profile.minOf { it.elevationMeters }
        val maxE = profile.maxOf { it.elevationMeters }
        val spanE = (maxE - minE).coerceAtLeast(2.0)
        val maxD = profile.maxOf { it.distanceMeters }.coerceAtLeast(1.0)
        val pad = 10f
        val w = size.width - pad * 2
        val h = size.height - pad * 2

        val linePath = Path()
        val fillPath = Path()
        profile.forEachIndexed { idx, pt ->
            val x = pad + (pt.distanceMeters / maxD).toFloat() * w
            val y = pad + (1f - ((pt.elevationMeters - minE) / spanE).toFloat()) * h
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(pad + w, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(accentColor.copy(alpha = 0.35f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun WeeklyVolumeBarChart(
    values: List<Pair<String, Float>>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val maxVal = values.maxOf { it.second }.coerceAtLeast(1f)
        val slotW = size.width / values.size
        val barW = (slotW * 0.56f).coerceAtMost(42f)
        values.forEachIndexed { idx, (_, value) ->
            val ratio = (value / maxVal).coerceIn(0f, 1f)
            val barH = (size.height - 16f) * ratio
            val x = idx * slotW + (slotW - barW) / 2f
            val y = size.height - barH
            drawRoundRect(
                color = SteelBorder,
                topLeft = Offset(x, 8f),
                size = androidx.compose.ui.geometry.Size(barW, size.height - 8f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
            )
            if (barH > 2f) {
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(x, y),
                    size = androidx.compose.ui.geometry.Size(barW, barH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
                )
            }
        }
    }
}
