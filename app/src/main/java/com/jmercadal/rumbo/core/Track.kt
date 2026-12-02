package com.jmercadal.rumbo.core

/** Punto con nombre de un GPX (fuente, cruce, gasolinera...). */
data class Waypoint(val name: String?, val point: GeoPoint)

/** Un track ya cargado: la línea a seguir y sus waypoints. Inmutable. */
class Track(
    val name: String,
    val points: List<GeoPoint>,
    val waypoints: List<Waypoint> = emptyList(),
) {
    /** Distancia acumulada desde el inicio hasta cada punto, en metros. */
    val cumulativeMeters: DoubleArray = DoubleArray(points.size).also { acc ->
        for (i in 1 until points.size) acc[i] = acc[i - 1] + Geo.distance(points[i - 1], points[i])
    }

    val lengthMeters: Double get() = if (cumulativeMeters.isEmpty()) 0.0 else cumulativeMeters.last()

    val bounds: GeoBounds? by lazy { GeoBounds.of(points + waypoints.map { it.point }) }

    val elevationGainMeters: Double by lazy { elevationGain(points) }

    /** El mismo track recorrido en sentido contrario. */
    fun reversed(): Track = Track(name, points.asReversed().toList(), waypoints)

    companion object {
        /** Variaciones menores que esto se consideran ruido del GPS o del barómetro. */
        private const val ELEVATION_NOISE_M = 3.0

        /** Desnivel positivo acumulado, ignorando el ruido con histéresis. */
        fun elevationGain(points: List<GeoPoint>): Double {
            var gain = 0.0
            var ref: Double? = null
            for (p in points) {
                val e = p.ele ?: continue
                val r = ref
                when {
                    r == null -> ref = e
                    e >= r + ELEVATION_NOISE_M -> {
                        gain += e - r
                        ref = e
                    }
                    e <= r - ELEVATION_NOISE_M -> ref = e
                }
            }
            return gain
        }
    }
}
