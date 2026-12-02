package com.jmercadal.rumbo.core

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Punto geográfico en grados WGS84. Altitud en metros y hora en milisegundos UNIX, si se conocen. */
data class GeoPoint(
    val lat: Double,
    val lon: Double,
    val ele: Double? = null,
    val timeMillis: Long? = null,
)

/** Proyección de un punto sobre un segmento: [fraction] entre 0 y 1 desde el inicio, y distancia en metros. */
data class SegmentProjection(val fraction: Double, val distanceMeters: Double)

/** Rectángulo geográfico en grados. No contempla cruzar el antimeridiano (no hace falta en España). */
data class GeoBounds(val north: Double, val south: Double, val east: Double, val west: Double) {

    val center: GeoPoint get() = GeoPoint((north + south) / 2, (east + west) / 2)

    /** El mismo rectángulo agrandado [meters] por cada lado. */
    fun expandedBy(meters: Double): GeoBounds {
        val dLat = Math.toDegrees(meters / Geo.EARTH_RADIUS_M)
        val midLat = Math.toRadians((north + south) / 2)
        val dLon = dLat / cos(midLat).coerceAtLeast(0.01)
        return GeoBounds(
            north = (north + dLat).coerceAtMost(MAX_LAT),
            south = (south - dLat).coerceAtLeast(-MAX_LAT),
            east = (east + dLon).coerceAtMost(180.0),
            west = (west - dLon).coerceAtLeast(-180.0),
        )
    }

    companion object {
        /** Límite de latitud de la proyección Web Mercator. */
        const val MAX_LAT = 85.0511

        fun of(points: Iterable<GeoPoint>): GeoBounds? {
            var n = -90.0
            var s = 90.0
            var e = -180.0
            var w = 180.0
            var any = false
            for (p in points) {
                any = true
                if (p.lat > n) n = p.lat
                if (p.lat < s) s = p.lat
                if (p.lon > e) e = p.lon
                if (p.lon < w) w = p.lon
            }
            return if (any) GeoBounds(n, s, e, w) else null
        }
    }
}

object Geo {
    const val EARTH_RADIUS_M = 6_371_008.8
    private const val METERS_PER_DEGREE = EARTH_RADIUS_M * PI / 180.0

    fun distance(a: GeoPoint, b: GeoPoint): Double = distance(a.lat, a.lon, b.lat, b.lon)

    /** Distancia por la superficie terrestre (haversine), en metros. */
    fun distance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = rad(lat2 - lat1)
        val dLon = rad(lon2 - lon1)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(rad(lat1)) * cos(rad(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_M * asin(min(1.0, sqrt(h)))
    }

    /** Rumbo inicial de [from] a [to], en grados de 0 a 360 (0 = norte, 90 = este). */
    fun bearing(from: GeoPoint, to: GeoPoint): Double {
        val f1 = rad(from.lat)
        val f2 = rad(to.lat)
        val dl = rad(to.lon - from.lon)
        val y = sin(dl) * cos(f2)
        val x = cos(f1) * sin(f2) - sin(f1) * cos(f2) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    /**
     * Proyecta [p] sobre el segmento [a]-[b] con una aproximación plana local,
     * suficiente para segmentos de un track (metros o pocos kilómetros).
     */
    fun projectOnSegment(p: GeoPoint, a: GeoPoint, b: GeoPoint): SegmentProjection {
        val cosLat = cos(rad(p.lat))
        val ax = (a.lon - p.lon) * cosLat * METERS_PER_DEGREE
        val ay = (a.lat - p.lat) * METERS_PER_DEGREE
        val bx = (b.lon - p.lon) * cosLat * METERS_PER_DEGREE
        val by = (b.lat - p.lat) * METERS_PER_DEGREE
        val dx = bx - ax
        val dy = by - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
        return SegmentProjection(t, hypot(ax + t * dx, ay + t * dy))
    }

    private fun rad(deg: Double) = deg * PI / 180.0
}
