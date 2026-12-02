package com.jmercadal.rumbo.ride

import com.jmercadal.rumbo.core.Geo
import com.jmercadal.rumbo.core.GeoPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileWriter

/**
 * Graba el recorrido. Cada punto se añade también a un archivo en disco, así que si
 * Android cierra la app a mitad de ruta, la grabación se recupera al volver a abrirla.
 */
class Recorder(
    private val dir: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    data class State(
        val isRecording: Boolean = false,
        val points: List<GeoPoint> = emptyList(),
        val distanceMeters: Double = 0.0,
        val startedAtMillis: Long? = null,
        val movingMillis: Long = 0,
    )

    private val file = File(dir, "en-curso.csv")
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var lastFixTime: Long? = null

    init {
        recover()
    }

    @Synchronized
    fun start() {
        if (_state.value.isRecording) return
        dir.mkdirs()
        val now = clock()
        file.writeText("start,$now\n")
        lastFixTime = null
        _state.value = State(isRecording = true, startedAtMillis = now)
    }

    /** Añade una posición si se está grabando y es lo bastante buena. */
    @Synchronized
    fun onLocation(point: GeoPoint, accuracyMeters: Float?, speedMps: Float?) {
        val s = _state.value
        if (!s.isRecording) return
        if (accuracyMeters != null && accuracyMeters > MAX_ACCURACY_M) return

        val t = point.timeMillis ?: clock()
        var moving = s.movingMillis
        lastFixTime?.let { prev ->
            val dt = t - prev
            if (dt in 1..MAX_GAP_MS && (speedMps ?: 0f) >= MOVING_SPEED_MPS) moving += dt
        }
        lastFixTime = t

        val p = point.copy(timeMillis = t)
        val last = s.points.lastOrNull()
        if (last == null) {
            append(p)
            _state.value = s.copy(points = listOf(p), movingMillis = moving)
            return
        }
        val d = Geo.distance(last, p)
        // Con el GPS quieto la posición "baila": solo se añade si te has movido más que el error.
        val minStep = maxOf(MIN_STEP_M, (accuracyMeters ?: 0f).toDouble())
        if (d < minStep) {
            if (moving != s.movingMillis) _state.value = s.copy(movingMillis = moving)
            return
        }
        append(p)
        _state.value = s.copy(points = s.points + p, distanceMeters = s.distanceMeters + d, movingMillis = moving)
    }

    /** Termina la grabación y devuelve los puntos. Borra el archivo temporal. */
    @Synchronized
    fun stop(): List<GeoPoint> {
        val points = _state.value.points
        _state.value = State()
        lastFixTime = null
        file.delete()
        return points
    }

    private fun append(p: GeoPoint) {
        FileWriter(file, true).use { it.write("${p.lat},${p.lon},${p.ele ?: ""},${p.timeMillis ?: ""}\n") }
    }

    private fun recover() {
        if (!file.exists()) return
        runCatching {
            var started: Long? = null
            val points = ArrayList<GeoPoint>()
            var distance = 0.0
            file.forEachLine { line ->
                val parts = line.split(',')
                if (parts[0] == "start") {
                    started = parts.getOrNull(1)?.toLongOrNull()
                } else if (parts.size >= 4) {
                    val lat = parts[0].toDoubleOrNull() ?: return@forEachLine
                    val lon = parts[1].toDoubleOrNull() ?: return@forEachLine
                    val p = GeoPoint(lat, lon, parts[2].toDoubleOrNull(), parts[3].toLongOrNull())
                    points.lastOrNull()?.let { distance += Geo.distance(it, p) }
                    points.add(p)
                }
            }
            _state.value = State(
                isRecording = true,
                points = points,
                distanceMeters = distance,
                startedAtMillis = started ?: points.firstOrNull()?.timeMillis ?: clock(),
            )
        }.onFailure { file.delete() }
    }

    companion object {
        const val MAX_ACCURACY_M = 30f
        const val MIN_STEP_M = 5.0
        const val MOVING_SPEED_MPS = 1.0f
        const val MAX_GAP_MS = 30_000L
    }
}
