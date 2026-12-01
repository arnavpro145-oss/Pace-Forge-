package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.domain.ActivityRecord
import com.example.domain.Formatters
import com.example.domain.GeoMath
import com.example.domain.LiveTrackingState
import com.example.domain.MapVisualStyle
import com.example.domain.SavedRoute
import com.example.domain.SportType
import com.example.domain.TrackPoint
import com.example.domain.UnitSystem
import com.example.domain.UserProfile
import com.example.ui.components.ElevationProfileCanvas
import com.example.ui.components.PaceForgeMapView
import com.example.ui.components.SportBadge
import com.example.ui.components.sportColor
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ForgeEmber
import com.example.ui.theme.ForgedSlate
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SteelBorder

@Composable
fun MapsScreen(
    profile: UserProfile?,
    settings: AppSettings,
    routes: List<SavedRoute>,
    activities: List<ActivityRecord>,
    liveState: LiveTrackingState,
    onSetMapStyle: (MapVisualStyle) -> Unit,
    onSaveCustomRoute: (String, SportType, List<TrackPoint>, String?) -> Unit,
    onToggleFavorite: (SavedRoute) -> Unit,
    onDeleteRoute: (String) -> Unit,
    onOpenActivity: (String) -> Unit
) {
    val unitSystem = profile?.unitSystem ?: UnitSystem.METRIC
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Saved & History, 1 = Route Builder
    var favoritesOnly by remember { mutableStateOf(false) }
    var previewRoute by remember(routes) { mutableStateOf(routes.firstOrNull()) }

    // Route Builder state
    val builderPoints = remember { mutableStateListOf<TrackPoint>() }
    var builderSport by remember { mutableStateOf(profile?.preferredActivity ?: SportType.RUNNING) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var routeNameInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ForgedSlate,
            contentColor = ForgeEmber
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Routes & History") },
                modifier = Modifier.testTag("maps_tab_history")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Create Route") },
                modifier = Modifier.testTag("maps_tab_builder")
            )
        }

        // Configurable Map Visual Style Bar
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MapVisualStyle.entries) { style ->
                FilterChip(
                    selected = settings.mapStyle == style,
                    onClick = { onSetMapStyle(style) },
                    label = { Text(style.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ForgeEmber.copy(alpha = 0.25f),
                        selectedLabelColor = ForgeEmber
                    ),
                    modifier = Modifier.testTag("map_style_${style.name.lowercase()}")
                )
            }
        }

        if (selectedTab == 0) {
            val filteredRoutes = remember(routes, favoritesOnly) {
                if (favoritesOnly) routes.filter { it.favorite } else routes
            }
            val activePreview = previewRoute ?: filteredRoutes.firstOrNull()
            val previewPoints = activePreview?.waypoints ?: activities.firstOrNull()?.trackPoints.orEmpty()
            val previewSport = activePreview?.sportType ?: activities.firstOrNull()?.sportType ?: SportType.RUNNING

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    PaceForgeMapView(
                        points = previewPoints,
                        currentLocation = liveState.currentLocation,
                        mapStyle = settings.mapStyle,
                        sportType = previewSport,
                        mapEngine = settings.mapEngine,
                        showStartEndPins = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    )
                }

                if (activePreview != null && activePreview.elevationProfile.size >= 2) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "Elevation Profile — ${activePreview.name}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(8.dp))
                                ElevationProfileCanvas(
                                    profile = activePreview.elevationProfile,
                                    accentColor = sportColor(activePreview.sportType),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(86.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Saved Routes (${filteredRoutes.size})", style = MaterialTheme.typography.titleLarge)
                        FilterChip(
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                            label = { Text("Favorites") },
                            leadingIcon = {
                                Icon(
                                    if (favoritesOnly) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("routes_favorites_filter")
                        )
                    }
                }

                if (filteredRoutes.isEmpty()) {
                    item {
                        Surface(
                            color = ForgedSlate,
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text("No saved routes yet", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Switch to Create Route to tap waypoints on the map, or save any recorded activity as a route.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SlateMuted
                                )
                            }
                        }
                    }
                } else {
                    items(filteredRoutes, key = { it.routeId }) { route ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { previewRoute = route },
                            colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (activePreview?.routeId == route.routeId) sportColor(route.sportType) else SteelBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    SportBadge(route.sportType)
                                    Spacer(Modifier.height(6.dp))
                                    Text(route.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${Formatters.formatDistance(route.distanceMeters, unitSystem)} • ${route.waypoints.size} pts",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SlateMuted
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleFavorite(route) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (route.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = "Toggle favorite",
                                        tint = if (route.favorite) ForgeEmber else SlateMuted
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteRoute(route.routeId) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete route", tint = CrimsonAlert)
                                }
                            }
                        }
                    }
                }

                if (activities.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("Recorded Activity Routes", style = MaterialTheme.typography.titleLarge)
                    }
                    items(activities.take(8), key = { "hist_${it.activityId}" }) { act ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenActivity(act.activityId) },
                            colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(act.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${act.sportType.displayName} • ${Formatters.formatDistance(act.distanceMeters, unitSystem)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SlateMuted
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        onSaveCustomRoute(act.title, act.sportType, act.trackPoints, act.activityId)
                                    },
                                    enabled = act.trackPoints.size >= 2
                                ) {
                                    Text("Save Route", color = CyanPulse)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Route Builder Tab
            val builtDist = GeoMath.totalDistanceMeters(builderPoints)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SportType.entries.forEach { sp ->
                        FilterChip(
                            selected = builderSport == sp,
                            onClick = { builderSport = sp },
                            label = { Text(sp.displayName) }
                        )
                    }
                }

                Surface(
                    color = ForgedSlate,
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AddLocationAlt, contentDescription = null, tint = CyanPulse)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Tap map to add waypoints (${builderPoints.size})",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Text(
                            text = Formatters.formatDistance(builtDist, unitSystem),
                            style = MaterialTheme.typography.titleMedium,
                            color = sportColor(builderSport)
                        )
                    }
                }

                PaceForgeMapView(
                    points = builderPoints.toList(),
                    currentLocation = liveState.currentLocation,
                    mapStyle = settings.mapStyle,
                    sportType = builderSport,
                    mapEngine = settings.mapEngine,
                    showStartEndPins = true,
                    onMapClick = { latLng ->
                        builderPoints.add(
                            TrackPoint(
                                latitude = latLng.latitude,
                                longitude = latLng.longitude,
                                timestampMs = System.currentTimeMillis()
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { if (builderPoints.isNotEmpty()) builderPoints.removeAt(builderPoints.lastIndex) },
                        enabled = builderPoints.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Undo")
                    }
                    OutlinedButton(
                        onClick = { builderPoints.clear() },
                        enabled = builderPoints.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                    Button(
                        onClick = {
                            routeNameInput = "${builderSport.displayName} Route"
                            showSaveDialog = true
                        },
                        enabled = builderPoints.size >= 2,
                        colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber, contentColor = Color.White),
                        modifier = Modifier.weight(1.2f).height(48.dp).testTag("save_built_route_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = ForgedSlate,
            title = { Text("Save Custom Route") },
            text = {
                OutlinedTextField(
                    value = routeNameInput,
                    onValueChange = { routeNameInput = it },
                    label = { Text("Route Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomRoute(routeNameInput, builderSport, builderPoints.toList(), null)
                        builderPoints.clear()
                        showSaveDialog = false
                        selectedTab = 0
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber, contentColor = Color.White)
                ) {
                    Text("Save Route")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}
