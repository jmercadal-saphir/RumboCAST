package com.jmercadal.rumbo.grupo

import android.content.Intent
import android.location.Location
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.jmercadal.rumbo.core.Format
import com.jmercadal.rumbo.core.Geo
import com.jmercadal.rumbo.core.GeoPoint
import com.jmercadal.rumbo.core.grupo.GroupCode
import com.jmercadal.rumbo.core.grupo.GroupMember
import com.jmercadal.rumbo.core.grupo.GroupMessage
import com.jmercadal.rumbo.map.MapCommands
import com.jmercadal.rumbo.ride.RideSession
import kotlinx.coroutines.launch

/** Pestaña Grupo: crear o unirse a un grupo, y ver quién hay y dónde está. */
@Composable
fun GroupScreen(snackbar: SnackbarHostState, onShowMap: () -> Unit) {
    val state by RideSession.group.state.collectAsStateWithLifecycle()
    val location by RideSession.location.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val s = state
        if (s == null) JoinContent(snackbar) else GroupContent(s, location, onShowMap)
    }
}

@Composable
private fun JoinContent(snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(RideSession.prefs.riderName) }
    var code by rememberSaveable { mutableStateOf("") }
    val scanner = remember {
        GmsBarcodeScanning.getClient(context, GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build())
    }
    // El lector de QR es un módulo de Google Play Services que se descarga la primera vez:
    // se pide ya, para que esté listo cuando se pulse «Escanear QR».
    LaunchedEffect(Unit) {
        runCatching { ModuleInstall.getClient(context).installModules(ModuleInstallRequest.newBuilder().addApi(scanner).build()) }
    }

    fun join(raw: String) {
        val clean = GroupCode.normalize(raw)
        when {
            name.isBlank() -> scope.launch { snackbar.showSnackbar("Escribe tu nombre: es como te verán los demás") }
            clean == null -> scope.launch { snackbar.showSnackbar("El código tiene 8 letras y números, como K7PX-M2QD") }
            else -> RideSession.joinGroup(clean, name)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Ruta en grupo", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Comparte tu posición con tus compañeros mientras rodáis. Veréis a todos en el mapa con su nombre, " +
                "y quién se ha quedado sin señal y dónde se le vio por última vez.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(GroupMessage.MAX_NAME) },
            label = { Text("Tu nombre") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Crear un grupo", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "Te damos un código y un QR para que se unan los demás.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = { join(GroupCode.generate()) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Groups, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Crear grupo")
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Unirme a un grupo", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.take(20) },
                    label = { Text("Código del grupo") },
                    placeholder = { Text("K7PX-M2QD") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { join(code) }),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { join(code) }, modifier = Modifier.weight(1f)) { Text("Unirme") }
                    OutlinedButton(
                        onClick = {
                            scanner.startScan()
                                .addOnSuccessListener { barcode ->
                                    val scanned = barcode.rawValue.orEmpty()
                                    if (GroupCode.normalize(scanned) != null) {
                                        code = GroupCode.pretty(GroupCode.normalize(scanned)!!)
                                        join(scanned)
                                    } else {
                                        scope.launch { snackbar.showSnackbar("Ese QR no es de un grupo de RumboCAST") }
                                    }
                                }
                                .addOnFailureListener {
                                    scope.launch {
                                        snackbar.showSnackbar("El lector de QR todavía se está descargando (Google Play Services). Prueba en un momento o escribe el código.")
                                    }
                                }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Escanear QR")
                    }
                }
            }
        }

        PrivacyNote()
    }
}

@Composable
private fun GroupContent(state: GroupState, location: Location?, onShowMap: () -> Unit) {
    val context = LocalContext.current
    var confirmLeave by remember { mutableStateOf(false) }
    val now = state.updatedAtMillis
    val me = location?.let { GeoPoint(it.latitude, it.longitude) }
    val members = state.members.sortedWith(
        compareBy<GroupMember> { it.isStale(now) }.thenBy { m ->
            if (me != null && m.position != null) Geo.distance(me, m.position!!) else Double.MAX_VALUE
        },
    )

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Grupo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    GroupCode.pretty(state.code),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                )
            }
            ConnectionChip(state.connectedServers)
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                val qr = remember(state.code) { qrImage(GroupCode.qrContent(state.code)) }
                Image(
                    bitmap = qr,
                    contentDescription = "QR del grupo",
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.size(132.dp).background(Color.White, RoundedCornerShape(8.dp)).padding(6.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Para que se unan: que escaneen el QR o escriban el código en Grupo → Unirme.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(onClick = {
                        val text = "Únete a mi grupo en RumboCAST: pestaña Grupo → Unirme, código ${GroupCode.pretty(state.code)}"
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                        context.startActivity(Intent.createChooser(send, "Compartir código del grupo"))
                    }) {
                        Icon(Icons.Filled.Share, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Compartir")
                    }
                }
            }
        }

        Text("En el grupo (${members.size + 1})", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column {
                MemberRow(
                    initial = state.myName.firstOrNull()?.uppercaseChar() ?: '?',
                    color = Color(0xFF4A90FF),
                    title = "${state.myName} (tú)",
                    subtitle = if (me != null) "Tu flecha azul en el mapa" else "Esperando al GPS…",
                    onClick = if (me != null) ({ MapCommands.send(MapCommands.Command.FocusOn(me)); onShowMap() }) else null,
                )
                members.forEach { m ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    val stale = m.isStale(now)
                    MemberRow(
                        initial = m.name.firstOrNull()?.uppercaseChar() ?: '?',
                        color = if (stale) Color(GroupColors.STALE) else GroupColors.color(m.colorIndex),
                        title = m.name,
                        subtitle = memberSubtitle(m, me, now),
                        warning = stale,
                        onClick = m.position?.let { p -> { MapCommands.send(MapCommands.Command.FocusOn(p)); onShowMap() } },
                    )
                }
            }
        }
        if (members.isEmpty()) {
            Text(
                if (state.isConnected) "Todavía no hay nadie más. Comparte el código con tus compañeros."
                else "Conectando… Si no tienes cobertura, se conectará solo cuando vuelva.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Button(
            onClick = {
                val points = listOfNotNull(me) + members.mapNotNull { it.position }
                if (points.isNotEmpty()) MapCommands.send(MapCommands.Command.ShowAll(points))
                onShowMap()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.Map, null)
            Spacer(Modifier.width(8.dp))
            Text("Ver a todos en el mapa")
        }
        TextButton(onClick = { confirmLeave = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Salir del grupo", color = MaterialTheme.colorScheme.error)
        }
        PrivacyNote()
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("¿Salir del grupo?") },
            text = { Text("Dejarás de ver a tus compañeros y ellos a ti. Puedes volver a entrar con el mismo código.") },
            confirmButton = {
                Button(onClick = {
                    confirmLeave = false
                    RideSession.leaveGroup()
                }) { Text("Salir") }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Cancelar") } },
        )
    }
}

private fun memberSubtitle(m: GroupMember, me: GeoPoint?, now: Long): String {
    val ago = Format.ago(m.secondsSinceHeard(now))
    if (m.isStale(now)) return "Sin señal · visto por última vez $ago"
    return buildList {
        if (me != null && m.position != null) add("a ${Format.distance(Geo.distance(me, m.position!!))}")
        m.speedKmh?.let { add("$it km/h") }
        add(ago)
    }.joinToString(" · ")
}

@Composable
private fun MemberRow(
    initial: Char,
    color: Color,
    title: String,
    subtitle: String,
    warning: Boolean = false,
    onClick: (() -> Unit)?,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Text(initial.toString(), color = Color(GroupColors.textOn(color.toArgb())), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (warning) Color(0xFFFFB74D) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onClick != null) {
            Icon(Icons.Filled.Map, contentDescription = "Ver en el mapa", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun ConnectionChip(servers: Int) {
    val (color, text) = if (servers > 0) Color(0xFF2ECC71) to "Conectado" else Color(0xFFFFB74D) to "Conectando…"
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(color, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun PrivacyNote() {
    Row(verticalAlignment = Alignment.Top) {
        Icon(Icons.Filled.Lock, null, Modifier.size(16.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(
            "Tu posición viaja cifrada y solo la ve quien tiene el código. Hace falta cobertura de datos; " +
                "sin ella, los demás te verán en gris donde se te vio por última vez.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
