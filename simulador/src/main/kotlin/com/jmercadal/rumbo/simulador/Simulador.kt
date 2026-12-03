package com.jmercadal.rumbo.simulador

import com.jmercadal.rumbo.core.Geo
import com.jmercadal.rumbo.core.GeoPoint
import com.jmercadal.rumbo.core.Track
import com.jmercadal.rumbo.core.grupo.GroupCode
import com.jmercadal.rumbo.gpx.GpxParser
import com.jmercadal.rumbo.grupo.GroupManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Mete en un grupo a varios pilotos de mentira que recorren un GPX, cada uno a su ritmo
 * y separados unos cientos de metros. Uno de ellos se queda «sin cobertura» a mitad para
 * ver cómo sale en gris.
 *
 *   simulador <código> <ruta.gpx> [pilotos] [segundos]
 */
fun main(args: Array<String>) = runBlocking {
    if (args.size < 2) {
        println("Uso: simulador <código> <ruta.gpx> [pilotos=4] [segundos=1800]")
        return@runBlocking
    }
    val code = GroupCode.normalize(args[0]) ?: error("Código no válido: ${args[0]}")
    val track = File(args[1]).inputStream().use { GpxParser.parse(it, File(args[1]).nameWithoutExtension) }
    val count = args.getOrNull(2)?.toIntOrNull()?.coerceIn(1, NAMES.size) ?: 4
    val seconds = args.getOrNull(3)?.toLongOrNull() ?: 1_800L

    val riders = List(count) { i ->
        Rider(
            name = NAMES[i],
            manager = GroupManager(myId = UUID.randomUUID().toString().take(12)),
            // Salen escalonados por el track y a velocidades parecidas.
            startMeters = 250.0 + i * 420.0,
            speedKmh = 24.0 + (i * 7) % 13,
            losesSignalAt = if (i == count - 1 && count > 2) 90L else null,
        )
    }
    riders.forEach { it.manager.join(code, it.name) }
    println("Grupo ${GroupCode.pretty(code)}: ${riders.joinToString { it.name }} en «${track.name}» (${(track.lengthMeters / 1000).roundToInt()} km)")

    // Esperar a que conecten antes de empezar a moverse.
    riders.forEach { r -> withTimeoutOrNull(30_000) { r.manager.state.first { it?.isConnected == true } } }
    println("Conectados: " + riders.joinToString { "${it.name}=${it.manager.state.value?.connectedServers ?: 0}" })

    val start = System.currentTimeMillis()
    var last = ""
    while (System.currentTimeMillis() - start < seconds * 1000) {
        val t = (System.currentTimeMillis() - start) / 1000.0
        riders.forEach { r ->
            if (r.losesSignalAt != null && t >= r.losesSignalAt) {
                if (!r.silent) {
                    r.silent = true
                    r.manager.leave(sayBye = false) // se corta la conexión sin despedirse
                    println("${r.name} se ha quedado sin cobertura")
                }
                return@forEach
            }
            val along = (r.startMeters + r.speedKmh / 3.6 * t) % track.lengthMeters
            val (p, bearing) = pointAt(track, along)
            r.manager.updateMyPosition(p, r.speedKmh.roundToInt(), bearing.roundToInt())
        }
        val summary = riders.joinToString(" · ") { r ->
            val seen = r.manager.state.value?.members?.size
            "${r.name} ve a ${seen ?: "-"}"
        }
        if (summary != last) {
            println(summary)
            last = summary
        }
        delay(1_000)
    }
    riders.forEach { if (!it.silent) it.manager.leave() }
    delay(1_500)
    println("Fin de la simulación")
}

private class Rider(
    val name: String,
    val manager: GroupManager,
    val startMeters: Double,
    val speedKmh: Double,
    val losesSignalAt: Long?,
) {
    var silent = false
}

/** Punto del track a [meters] del inicio y rumbo en ese tramo. */
private fun pointAt(track: Track, meters: Double): Pair<GeoPoint, Double> {
    val acc = track.cumulativeMeters
    var i = acc.indexOfFirst { it >= meters }.let { if (it <= 0) 1 else it }
    i = i.coerceIn(1, track.points.lastIndex)
    val a = track.points[i - 1]
    val b = track.points[i]
    val seg = (acc[i] - acc[i - 1]).coerceAtLeast(0.001)
    val f = ((meters - acc[i - 1]) / seg).coerceIn(0.0, 1.0)
    val p = GeoPoint(a.lat + (b.lat - a.lat) * f, a.lon + (b.lon - a.lon) * f)
    return p to Geo.bearing(a, b)
}

private val NAMES = listOf("Laura", "Marc", "Núria", "Pau", "Jordi", "Anna")
