package com.jmercadal.rumbo.map

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.view.Gravity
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationSearching
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jmercadal.rumbo.core.Format
import com.jmercadal.rumbo.core.Track
import com.jmercadal.rumbo.ride.NavState
import com.jmercadal.rumbo.ride.Recorder
import com.jmercadal.rumbo.ride.RideSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.OnCameraTrackingChangedListener
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/** Cómo se mueve el mapa con tu posición. */
enum class FollowMode { FREE, NORTH_UP, HEADING_UP }

@Composable
fun MapScreen(
    hasLocationPermission: Boolean,
    onRequestPermission: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    val mapView = remember { MapView(context).also { it.onCreate(null) } }
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var layer by remember { mutableStateOf(MapLayer.fromId(RideSession.prefs.layerId)) }
    var follow by remember { mutableStateOf(FollowMode.NORTH_UP) }
    var showLayers by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }
    var trackingListenerAdded by remember { mutableStateOf(false) }
    var lastFitted by remember { mutableStateOf<Track?>(null) }

    val location by RideSession.location.collectAsStateWithLifecycle()
    val active by RideSession.activeTrack.collectAsStateWithLifecycle()
    val nav by RideSession.nav.collectAsStateWithLifecycle()
    val rec by RideSession.recorder.state.collectAsStateWithLifecycle()

    // Preparar el mapa una sola vez.
    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            m.uiSettings.apply {
                isCompassEnabled = true
                compassGravity = Gravity.TOP or Gravity.START
                setCompassMargins(dp(context, 16), dp(context, 16), 0, 0)
                isTiltGesturesEnabled = false
                isLogoEnabled = false
                attributionGravity = Gravity.BOTTOM or Gravity.START
            }
            m.setMinZoomPreference(4.0)
            m.cameraPosition = CameraPosition.Builder().target(LatLng(40.2, -3.7)).zoom(5.6).build()
            m.addOnCameraIdleListener { MapViewport.update(m) }
            map = m
        }
    }

    // Capa base. Al cambiarla, MapLibre borra lo dibujado encima y hay que volver a ponerlo.
    LaunchedEffect(map, layer) {
        val m = map ?: return@LaunchedEffect
        style = null
        m.setMaxZoomPreference(layer.maxZoom + 2.0)
        m.setStyle(Style.Builder().fromUri(layer.styleUri)) { loaded ->
            MapOverlays.install(loaded)
            style = loaded
        }
    }

    // Tu posición en el mapa.
    LaunchedEffect(style, hasLocationPermission) {
        val m = map
        val st = style
        if (m == null || st == null || !hasLocationPermission) return@LaunchedEffect
        activateLocation(context, m, st)
        if (!trackingListenerAdded) {
            trackingListenerAdded = true
            m.locationComponent.addOnCameraTrackingChangedListener(object : OnCameraTrackingChangedListener {
                override fun onCameraTrackingDismissed() {
                    follow = FollowMode.FREE
                }

                override fun onCameraTrackingChanged(currentMode: Int) = Unit
            })
        }
        RideSession.location.value?.let { m.locationComponent.forceLocationUpdate(it) }
        applyFollow(m, follow)
    }

    LaunchedEffect(location, style) {
        val m = map ?: return@LaunchedEffect
        val l = location ?: return@LaunchedEffect
        val lc = m.locationComponent
        if (lc.isLocationComponentActivated && lc.isLocationComponentEnabled) lc.forceLocationUpdate(l)
    }

    LaunchedEffect(follow) { map?.let { applyFollow(it, follow) } }

    // Track y grabación encima del mapa.
    LaunchedEffect(style, active) { style?.let { MapOverlays.setTrack(it, active?.track) } }
    LaunchedEffect(style, rec.points.size) { style?.let { MapOverlays.setRecording(it, rec.points) } }

    // Al elegir un track nuevo, encuadrarlo entero.
    LaunchedEffect(map, active) {
        val m = map ?: return@LaunchedEffect
        val t = active?.track ?: return@LaunchedEffect
        if (t !== lastFitted) {
            lastFitted = t
            follow = FollowMode.FREE
            fitTrack(m, t)
        }
    }

    Box(modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MapButton(Icons.Filled.Layers, "Capas del mapa") { showLayers = true }
            active?.let { a ->
                MapButton(Icons.Filled.ZoomOutMap, "Ver el track entero") {
                    map?.let {
                        follow = FollowMode.FREE
                        fitTrack(it, a.track)
                    }
                }
            }
            val (icon, label) = when (follow) {
                FollowMode.FREE -> Icons.Filled.LocationSearching to "Centrar en mi posición"
                FollowMode.NORTH_UP -> Icons.Filled.MyLocation to "Centrado con el norte arriba. Pulsa para girar con la marcha"
                FollowMode.HEADING_UP -> Icons.Filled.Navigation to "Girando con la marcha. Pulsa para norte arriba"
            }
            MapButton(icon, label, highlighted = follow != FollowMode.FREE) {
                if (!hasLocationPermission) {
                    onRequestPermission()
                } else {
                    follow = when (follow) {
                        FollowMode.FREE -> FollowMode.NORTH_UP
                        FollowMode.NORTH_UP -> FollowMode.HEADING_UP
                        FollowMode.HEADING_UP -> FollowMode.NORTH_UP
                    }
                }
            }
        }

        if (!hasLocationPermission) {
            PermissionCard(onRequestPermission, Modifier.align(Alignment.TopCenter).padding(top = 76.dp, start = 16.dp, end = 80.dp))
        }

        RidePanel(
            nav = nav,
            rec = rec,
            location = location,
            onStartRecording = {
                if (hasLocationPermission) RideSession.startRecording() else onRequestPermission()
            },
            onStopRecording = { confirmStop = true },
            modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
        )
    }

    if (showLayers) {
        LayerDialog(
            current = layer,
            onSelect = {
                layer = it
                RideSession.prefs.layerId = it.id
                showLayers = false
            },
            onDismiss = { showLayers = false },
        )
    }

    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("¿Terminar la grabación?") },
            text = { Text("${Format.distance(rec.distanceMeters)} grabados. Se guardará en Tracks como GPX.") },
            confirmButton = {
                Button(onClick = {
                    confirmStop = false
                    scope.launch {
                        val file = RideSession.stopRecording()
                        snackbar.showSnackbar(
                            if (file != null) "Ruta guardada en Tracks" else "Grabación demasiado corta: no se ha guardado",
                        )
                    }
                }) { Text("Guardar") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        confirmStop = false
                        RideSession.discardRecording()
                    }) { Text("Descartar", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { confirmStop = false }) { Text("Seguir grabando") }
                }
            },
        )
    }
}

@SuppressLint("MissingPermission") // solo se llama con el permiso concedido
private fun activateLocation(context: Context, map: MapLibreMap, style: Style) {
    val lc = map.locationComponent
    lc.activateLocationComponent(
        LocationComponentActivationOptions.builder(context, style)
            .useDefaultLocationEngine(false)
            .build(),
    )
    lc.isLocationComponentEnabled = true
    lc.renderMode = RenderMode.GPS
}

private fun applyFollow(map: MapLibreMap, mode: FollowMode) {
    val lc = map.locationComponent
    if (!lc.isLocationComponentActivated) return
    when (mode) {
        FollowMode.FREE -> lc.cameraMode = CameraMode.NONE
        FollowMode.NORTH_UP -> {
            map.moveCamera(CameraUpdateFactory.bearingTo(0.0))
            lc.cameraMode = CameraMode.TRACKING
        }
        FollowMode.HEADING_UP -> lc.cameraMode = CameraMode.TRACKING_GPS
    }
    if (mode != FollowMode.FREE && map.cameraPosition.zoom < 13.0) lc.zoomWhileTracking(15.0)
}

private fun fitTrack(map: MapLibreMap, track: Track) {
    val b = track.bounds ?: return
    val pad = 0.0005
    val bounds = LatLngBounds.from(b.north + pad, b.east + pad, b.south - pad, b.west - pad)
    map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 160))
}

private fun dp(context: Context, value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

@Composable
private fun MapButton(icon: ImageVector, description: String, highlighted: Boolean = false, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        contentColor = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        shadowElevation = 6.dp,
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
            Icon(icon, contentDescription = description, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun PermissionCard(onRequestPermission: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f))) {
        Column(Modifier.padding(14.dp)) {
            Text("RumboCAST necesita tu ubicación", fontWeight = FontWeight.Bold)
            Text(
                "Para mostrarte en el mapa, seguir el track y grabar la ruta.",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = onRequestPermission) { Text("Permitir ubicación") }
        }
    }
}

@Composable
private fun RidePanel(
    nav: NavState?,
    rec: Recorder.State,
    location: Location?,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val now by produceState(System.currentTimeMillis(), rec.isRecording) {
        while (rec.isRecording) {
            value = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val speed = location?.takeIf { it.hasSpeed() }?.let { Format.speedKmh(it.speed) } ?: "–"

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shadowElevation = 8.dp,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (nav != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("Faltan", Format.distance(nav.remainingMeters))
                    Stat("Hecho", Format.distance(nav.doneMeters))
                    Stat("km/h", speed)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { if (nav.lengthMeters > 0) (nav.doneMeters / nav.lengthMeters).toFloat() else 0f },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                )
                if (nav.isOffTrack) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "FUERA DEL TRACK · a ${Format.distance(nav.offTrackMeters)}",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("km/h", speed)
                    location?.takeIf { it.hasAltitude() }?.let { Stat("Altitud", "${it.altitude.toInt()} m") }
                    location?.takeIf { it.hasAccuracy() }?.let { Stat("Precisión GPS", "±${it.accuracy.toInt()} m") }
                }
            }

            Spacer(Modifier.height(10.dp))
            if (rec.isRecording) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.FiberManualRecord, null, tint = Color(0xFFFF4D4D), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${Format.distance(rec.distanceMeters)}  ·  ${Format.clock(now - (rec.startedAtMillis ?: now))}",
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = onStopRecording,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Filled.Stop, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Parar")
                    }
                }
            } else {
                OutlinedButton(onClick = onStartRecording, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.FiberManualRecord, null, tint = Color(0xFFFF4D4D))
                    Spacer(Modifier.width(6.dp))
                    Text("Grabar ruta")
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LayerDialog(current: MapLayer, onSelect: (MapLayer) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Capa del mapa") },
        text = {
            Column {
                MapLayer.entries.forEach { l ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = l == current, role = Role.RadioButton, onClick = { onSelect(l) })
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = l == current, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(l.title, fontWeight = FontWeight.SemiBold)
                            Text(l.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}
