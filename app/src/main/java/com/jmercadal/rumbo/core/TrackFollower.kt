package com.jmercadal.rumbo.core

/** Dónde estás respecto al track que sigues. */
data class TrackProgress(
    val doneMeters: Double,
    val remainingMeters: Double,
    /** Distancia de tu posición al punto más cercano del track. */
    val offTrackMeters: Double,
    val segmentIndex: Int,
)

/**
 * Sitúa posiciones sobre un track.
 *
 * Busca primero cerca del último tramo encontrado, para que en tracks que se cruzan o
 * repiten camino (ida y vuelta por la misma pista) no salte al tramo equivocado. Si
 * ahí no encuentra nada cercano, busca en todo el track.
 */
class TrackFollower(val track: Track) {

    private var lastSegment = -1

    fun locate(p: GeoPoint): TrackProgress? {
        val pts = track.points
        if (pts.isEmpty()) return null
        if (pts.size == 1) return TrackProgress(0.0, 0.0, Geo.distance(p, pts[0]), 0)

        val lastIndex = pts.size - 2
        var best: Candidate? = null
        if (lastSegment >= 0) {
            best = search(
                p,
                (lastSegment - WINDOW_BACK).coerceAtLeast(0),
                (lastSegment + WINDOW_AHEAD).coerceAtMost(lastIndex),
            )
        }
        if (best == null || best.distance > REACQUIRE_METERS) {
            val full = search(p, 0, lastIndex)
            if (best == null || full.distance < best.distance) best = full
        }
        lastSegment = best.index

        val cum = track.cumulativeMeters
        val done = cum[best.index] + best.fraction * (cum[best.index + 1] - cum[best.index])
        return TrackProgress(
            doneMeters = done,
            remainingMeters = (track.lengthMeters - done).coerceAtLeast(0.0),
            offTrackMeters = best.distance,
            segmentIndex = best.index,
        )
    }

    private class Candidate(val index: Int, val fraction: Double, val distance: Double)

    private fun search(p: GeoPoint, from: Int, to: Int): Candidate {
        val pts = track.points
        var bestIndex = from
        var bestFraction = 0.0
        var bestDistance = Double.MAX_VALUE
        for (i in from..to) {
            val pr = Geo.projectOnSegment(p, pts[i], pts[i + 1])
            if (pr.distanceMeters < bestDistance) {
                bestIndex = i
                bestFraction = pr.fraction
                bestDistance = pr.distanceMeters
            }
        }
        return Candidate(bestIndex, bestFraction, bestDistance)
    }

    companion object {
        const val WINDOW_BACK = 30
        const val WINDOW_AHEAD = 300
        const val REACQUIRE_METERS = 150.0
    }
}

/**
 * Decide cuándo estás fuera del track, con histéresis y varias lecturas seguidas
 * para no dar avisos por un salto puntual del GPS.
 */
class OffTrackDetector(
    private val enterMeters: Double = 60.0,
    private val exitMeters: Double = 35.0,
    private val confirmReadings: Int = 3,
) {
    enum class Event { LEFT, RETURNED }

    var isOffTrack = false
        private set

    private var streak = 0

    /** Devuelve un evento solo en el momento en que cambia el estado. */
    fun update(distanceMeters: Double): Event? {
        val crossing = if (isOffTrack) distanceMeters < exitMeters else distanceMeters > enterMeters
        if (!crossing) {
            streak = 0
            return null
        }
        streak++
        if (streak < confirmReadings) return null
        streak = 0
        isOffTrack = !isOffTrack
        return if (isOffTrack) Event.LEFT else Event.RETURNED
    }

    fun reset() {
        isOffTrack = false
        streak = 0
    }
}
