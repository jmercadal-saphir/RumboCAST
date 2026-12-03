package com.jmercadal.rumbo.offline

import com.jmercadal.rumbo.core.GeoBounds
import com.jmercadal.rumbo.core.Track
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/** Cálculos de teselas Web Mercator (las de 256 px que sirven el IGN y OpenTopoMap). */
object TileMath {

    fun x(lon: Double, zoom: Int): Int {
        val n = 1 shl zoom
        return floor((lon + 180.0) / 360.0 * n).toInt().coerceIn(0, n - 1)
    }

    fun y(lat: Double, zoom: Int): Int {
        val n = 1 shl zoom
        val r = Math.toRadians(lat.coerceIn(-GeoBounds.MAX_LAT, GeoBounds.MAX_LAT))
        return floor((1.0 - ln(tan(r) + 1.0 / cos(r)) / PI) / 2.0 * n).toInt().coerceIn(0, n - 1)
    }

    /** Teselas que cubren un rectángulo entre dos niveles de zoom (ambos incluidos). */
    fun count(bounds: GeoBounds, minZoom: Int, maxZoom: Int): Long =
        (minZoom..maxZoom).sumOf { z ->
            val cols = x(bounds.east, z) - x(bounds.west, z) + 1
            val rows = y(bounds.south, z) - y(bounds.north, z) + 1
            cols.toLong() * rows.toLong()
        }

    /** Teselas que cubren varios rectángulos que se solapan, sin contar dos veces las comunes. */
    fun count(boxes: List<GeoBounds>, minZoom: Int, maxZoom: Int): Long {
        var total = 0L
        for (z in minZoom..maxZoom) {
            val seen = HashSet<Long>()
            for (b in boxes) {
                for (tx in x(b.west, z)..x(b.east, z)) {
                    for (ty in y(b.north, z)..y(b.south, z)) {
                        seen.add((tx.toLong() shl 32) or ty.toLong())
                    }
                }
            }
            total += seen.size
        }
        return total
    }

    /**
     * Pasillo alrededor de un track: rectángulos de unos [chunkMeters] de track,
     * agrandados [widthMeters]/2 por cada lado.
     */
    fun corridor(track: Track, widthMeters: Double, chunkMeters: Double = 1000.0): List<GeoBounds> {
        val pts = track.points
        if (pts.isEmpty()) return emptyList()
        val half = widthMeters / 2
        if (pts.size == 1) return listOfNotNull(GeoBounds.of(pts)?.expandedBy(half))
        val boxes = ArrayList<GeoBounds>()
        val cum = track.cumulativeMeters
        var start = 0
        for (i in 1 until pts.size) {
            if (cum[i] - cum[start] >= chunkMeters || i == pts.size - 1) {
                GeoBounds.of(pts.subList(start, i + 1))?.let { boxes.add(it.expandedBy(half)) }
                start = i
            }
        }
        return boxes
    }

    /**
     * MapLibre trabaja con teselas de 512 px: para pintar el mapa a zoom z con teselas de 256 px
     * (las del IGN y OpenTopoMap) usa las del nivel z + 1. Por eso una descarga offline hasta el
     * zoom z del mapa baja teselas hasta el nivel z + 1, el que más pesa.
     */
    const val RASTER_ZOOM_OFFSET = 1

    /** Teselas que bajará una descarga offline de un rectángulo entre dos zooms del mapa. */
    fun downloadCount(bounds: GeoBounds, minZoom: Int, maxZoom: Int): Long =
        count(bounds, minZoom + RASTER_ZOOM_OFFSET, maxZoom + RASTER_ZOOM_OFFSET)

    /** Teselas que bajará una descarga offline de varios rectángulos entre dos zooms del mapa. */
    fun downloadCount(boxes: List<GeoBounds>, minZoom: Int, maxZoom: Int): Long =
        count(boxes, minZoom + RASTER_ZOOM_OFFSET, maxZoom + RASTER_ZOOM_OFFSET)

    /** Tamaño medio aproximado de una tesela del IGN (JPEG/PNG 256 px; medido: unos 21 KB). */
    const val AVERAGE_TILE_BYTES = 25_000L
}
