package com.jmercadal.rumbo.tracks

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jmercadal.rumbo.core.Format
import com.jmercadal.rumbo.data.TrackStore
import com.jmercadal.rumbo.ride.ActiveTrack
import com.jmercadal.rumbo.ride.RideSession
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TracksScreen(snackbar: SnackbarHostState, onFollow: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = RideSession.tracks

    val version by store.version.collectAsStateWithLifecycle()
    val active by RideSession.activeTrack.collectAsStateWithLifecycle()
    var entries by remember { mutableStateOf<List<TrackStore.Entry>?>(null) }
    var toDelete by remember { mutableStateOf<TrackStore.Entry?>(null) }

    LaunchedEffect(version) { entries = store.list() }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { store.import(context.contentResolver, uri) }
                .onSuccess { snackbar.showSnackbar("Importado: ${it.name}") }
                .onFailure { snackbar.showSnackbar("No se pudo importar: ${it.message}") }
        }
    }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tracks", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    // Muchos gestores de archivos no saben que .gpx es GPX: se acepta cualquier archivo y se valida al leerlo.
                    Button(onClick = { importer.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Filled.FileOpen, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Importar GPX")
                    }
                }
            }

            active?.let { a -> item { ActiveCard(a) } }

            val list = entries
            when {
                list == null -> item { CircularProgressIndicator() }
                list.isEmpty() -> item {
                    Text(
                        "Todavía no hay tracks. Importa un GPX, ábrelo desde el gestor de archivos o WhatsApp, o graba una ruta.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> items(list, key = { it.file.path }) { e ->
                    TrackRow(
                        entry = e,
                        isActive = active?.file == e.file,
                        onFollow = {
                            scope.launch {
                                runCatching { store.load(e.file) }
                                    .onSuccess {
                                        RideSession.follow(e.file, it)
                                        onFollow()
                                    }
                                    .onFailure { snackbar.showSnackbar("No se pudo abrir: ${it.message}") }
                            }
                        },
                        onShare = { share(context, e.file) },
                        onDelete = { toDelete = e },
                    )
                }
            }
        }
    }

    toDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("¿Borrar «${e.name}»?") },
            text = { Text("Se borra el GPX de la app. No se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    toDelete = null
                    if (active?.file == e.file) RideSession.stopFollowing()
                    scope.launch { store.delete(e.file) }
                }) { Text("Borrar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ActiveCard(active: ActiveTrack) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(14.dp)) {
            Text("Siguiendo", style = MaterialTheme.typography.labelLarge)
            Text(active.track.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                Format.distance(active.track.lengthMeters) + if (active.reversed) " · en sentido contrario" else "",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                OutlinedButton(onClick = RideSession::reverseActiveTrack) {
                    Icon(Icons.Filled.SwapVert, null)
                    Spacer(Modifier.width(4.dp))
                    Text("Invertir sentido")
                }
                OutlinedButton(onClick = RideSession::stopFollowing) {
                    Icon(Icons.Filled.Close, null)
                    Spacer(Modifier.width(4.dp))
                    Text("Dejar de seguir")
                }
            }
        }
    }
}

@Composable
private fun TrackRow(
    entry: TrackStore.Entry,
    isActive: Boolean,
    onFollow: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Card {
        Column(Modifier.padding(start = 14.dp, top = 12.dp, end = 6.dp, bottom = 8.dp)) {
            Text(entry.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    Format.distance(entry.lengthMeters),
                    entry.gainMeters.takeIf { it > 0 }?.let(Format::elevationGain),
                    DATE.format(Date(entry.modifiedMillis)),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                if (isActive) {
                    Text("Siguiendo", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                } else {
                    FilledTonalButton(onClick = onFollow) {
                        Icon(Icons.Filled.Navigation, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Seguir")
                    }
                    Spacer(Modifier.weight(1f))
                }
                IconButton(onClick = onShare) { Icon(Icons.Filled.Share, "Compartir GPX") }
                IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Borrar") }
            }
        }
    }
}

private val DATE = SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("es-ES"))

private fun share(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/gpx+xml")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(send, "Compartir GPX"))
    } catch (_: ActivityNotFoundException) {
        // No hay ninguna app para compartir: nada que hacer.
    }
}
