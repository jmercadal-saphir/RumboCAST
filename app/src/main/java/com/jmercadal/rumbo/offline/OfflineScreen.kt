package com.jmercadal.rumbo.offline

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jmercadal.rumbo.core.Format
import com.jmercadal.rumbo.map.MapLayer
import com.jmercadal.rumbo.map.MapViewport
import com.jmercadal.rumbo.ride.RideSession

private enum class Area { VIEWPORT, CORRIDOR }

private const val MIN_ZOOM = 8
private const val WARN_TILES = 40_000L
private const val MAX_TILES = 150_000L

@Composable
fun OfflineScreen(snackbar: SnackbarHostState, modifier: Modifier = Modifier) {
    val repo = RideSession.offline
    LaunchedEffect(Unit) { repo.refresh() }

    val regions by repo.regions.collectAsStateWithLifecycle()
    val error by repo.lastError.collectAsStateWithLifecycle()
    val active by RideSession.activeTrack.collectAsStateWithLifecycle()
    val viewport by MapViewport.bounds.collectAsStateWithLifecycle()

    LaunchedEffect(error) { error?.let { snackbar.showSnackbar("Error en la descarga: $it") } }

    var layer by remember {
        mutableStateOf(MapLayer.fromId(RideSession.prefs.layerId).takeIf { it.allowsOffline } ?: MapLayer.IGN_MTN)
    }
    var area by remember { mutableStateOf(if (active != null) Area.CORRIDOR else Area.VIEWPORT) }
    var corridorKm by remember { mutableIntStateOf(2) }
    var maxZoom by remember { mutableIntStateOf(15) }
    var name by remember(area, active?.track) {
        mutableStateOf(if (area == Area.CORRIDOR) active?.track?.name.orEmpty() else "")
    }
    var toDelete by remember { mutableStateOf<OfflineRepository.Region?>(null) }

    val corridorBoxes = remember(active?.track, corridorKm) {
        active?.track?.let { TileMath.corridor(it, corridorKm * 1000.0) }.orEmpty()
    }
    val tiles: Long? = remember(area, viewport, corridorBoxes, maxZoom) {
        when (area) {
            Area.VIEWPORT -> viewport?.let { TileMath.count(it, MIN_ZOOM, maxZoom) }
            Area.CORRIDOR -> corridorBoxes.takeIf { it.isNotEmpty() }?.let { TileMath.count(it, MIN_ZOOM, maxZoom) }
        }
    }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Mapas offline", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Descarga el mapa antes de salir para tenerlo sin cobertura. " +
                        "Se pueden descargar las capas del IGN; OpenTopoMap solo funciona con conexión.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Nueva descarga", style = MaterialTheme.typography.titleMedium)

                        Label("Qué zona")
                        ChipRow {
                            FilterChip(
                                selected = area == Area.CORRIDOR,
                                onClick = { area = Area.CORRIDOR },
                                enabled = active != null,
                                label = { Text("Alrededor del track") },
                            )
                            FilterChip(
                                selected = area == Area.VIEWPORT,
                                onClick = { area = Area.VIEWPORT },
                                label = { Text("Lo que se ve en el mapa") },
                            )
                        }
                        when (area) {
                            Area.CORRIDOR -> if (active == null) {
                                Hint("Elige antes un track en la pestaña Tracks.")
                            } else {
                                Label("Ancho del pasillo")
                                ChipRow {
                                    listOf(1, 2, 5, 10).forEach { km ->
                                        FilterChip(selected = corridorKm == km, onClick = { corridorKm = km }, label = { Text("$km km") })
                                    }
                                }
                            }
                            Area.VIEWPORT -> if (viewport == null) Hint("Abre antes el mapa y encuadra la zona.")
                            else Hint("Se descarga lo que ahora mismo se ve en la pestaña Mapa.")
                        }

                        Label("Capa")
                        ChipRow {
                            MapLayer.entries.filter { it.allowsOffline }.forEach { l ->
                                FilterChip(selected = layer == l, onClick = { layer = l }, label = { Text(l.title) })
                            }
                        }

                        Label("Detalle máximo")
                        ChipRow {
                            listOf(13 to "Bajo", 14 to "Medio", 15 to "Pistas", 16 to "Máximo").forEach { (z, label) ->
                                FilterChip(selected = maxZoom == z, onClick = { maxZoom = z }, label = { Text("$label ($z)") })
                            }
                        }

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Nombre") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        tiles?.let { n ->
                            val mb = n * TileMath.AVERAGE_TILE_BYTES / 1_000_000
                            Text("≈ ${Format.count(n)} teselas · unos $mb MB", fontWeight = FontWeight.SemiBold)
                            when {
                                n > MAX_TILES -> Hint("Demasiado grande. Acerca el mapa, estrecha el pasillo o baja el detalle.", error = true)
                                n > WARN_TILES -> Hint("Es una descarga grande: mejor con Wi-Fi.")
                            }
                        }

                        Button(
                            onClick = {
                                val title = name.trim().ifEmpty { "Zona ${regions.size + 1}" }
                                when (area) {
                                    Area.VIEWPORT -> viewport?.let { repo.downloadArea(title, layer, it, MIN_ZOOM, maxZoom) }
                                    Area.CORRIDOR -> repo.downloadCorridor(title, layer, corridorBoxes, MIN_ZOOM, maxZoom)
                                }
                            },
                            enabled = tiles != null && tiles in 1..MAX_TILES,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Filled.CloudDownload, null)
                            Text("  Descargar")
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text("Descargados", style = MaterialTheme.typography.titleMedium)
                if (regions.isEmpty()) Hint("Todavía no hay mapas descargados.")
            }

            items(regions, key = { it.id }) { r ->
                RegionRow(
                    region = r,
                    onPause = { repo.pause(r.id) },
                    onResume = { repo.resume(r.id) },
                    onDelete = { toDelete = r },
                )
            }
        }
    }

    toDelete?.let { r ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("¿Borrar «${r.name}»?") },
            text = { Text("Se liberan ${r.bytes / 1_000_000} MB. Sin conexión ya no verás el mapa de esa zona.") },
            confirmButton = {
                TextButton(onClick = {
                    repo.delete(r.id)
                    toDelete = null
                }) { Text("Borrar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun RegionRow(
    region: OfflineRepository.Region,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit,
) {
    Card {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(region.name, fontWeight = FontWeight.SemiBold)
                    val state = when {
                        region.isComplete -> "Descargado"
                        region.isDownloading -> "Descargando…"
                        else -> "En pausa"
                    }
                    Text(
                        "${region.layer?.title ?: "?"} · $state · ${region.bytes / 1_000_000} MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!region.isComplete) {
                    if (region.isDownloading) {
                        IconButton(onClick = onPause) { Icon(Icons.Filled.Pause, "Pausar") }
                    } else {
                        IconButton(onClick = onResume) { Icon(Icons.Filled.PlayArrow, "Reanudar") }
                    }
                }
                IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Borrar") }
            }
            if (!region.isComplete && region.required > 0) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (region.completed.toFloat() / region.required).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "${Format.count(region.completed)} de ${Format.count(region.required)}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            region.error?.let { Hint(it, error = true) }
        }
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Hint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
