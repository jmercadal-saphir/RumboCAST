package com.jmercadal.rumbo.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackFollowerTest {

    /** Track recto hacia el este de ~8,5 km con un punto cada ~85 m. */
    private val straight = Track("recto", (0..100).map { GeoPoint(40.0, -3.0 + it * 0.001) })

    @Test
    fun `progreso en mitad del track`() {
        val f = TrackFollower(straight)
        val p = f.locate(GeoPoint(40.0, -2.95))!!
        assertEquals(straight.lengthMeters / 2, p.doneMeters, 10.0)
        assertEquals(straight.lengthMeters / 2, p.remainingMeters, 10.0)
        assertEquals(0.0, p.offTrackMeters, 1.0)
    }

    @Test
    fun `distancia al track cuando te sales`() {
        val f = TrackFollower(straight)
        val p = f.locate(GeoPoint(40.001, -2.95))!! // ~111 m al norte
        assertEquals(111.0, p.offTrackMeters, 2.0)
    }

    @Test
    fun `ida y vuelta por el mismo camino no salta al tramo de vuelta`() {
        val ida = (0..50).map { GeoPoint(40.0, -3.0 + it * 0.001) }
        val vuelta = ida.reversed().drop(1).map { it.copy(lat = 40.00002) } // 2 m al lado
        val track = Track("ida y vuelta", ida + vuelta)
        val f = TrackFollower(track)
        // Avanzando por la ida, el progreso debe crecer de forma continua
        var last = -1.0
        for (i in 0..45 step 5) {
            val done = f.locate(GeoPoint(40.0, -3.0 + i * 0.001 + 0.0002))!!.doneMeters
            assertTrue("el progreso retrocedió en $i", done > last)
            assertTrue("saltó a la vuelta en $i", done < track.lengthMeters / 2)
            last = done
        }
    }

    @Test
    fun `track vacio no da progreso`() {
        assertNull(TrackFollower(Track("vacío", emptyList())).locate(GeoPoint(0.0, 0.0)))
    }

    @Test
    fun `aviso de fuera del track con varias lecturas e histeresis`() {
        val d = OffTrackDetector(enterMeters = 60.0, exitMeters = 35.0, confirmReadings = 3)
        assertNull(d.update(80.0))
        assertNull(d.update(80.0))
        assertEquals(OffTrackDetector.Event.LEFT, d.update(80.0))
        assertTrue(d.isOffTrack)
        // Entre 35 y 60 m sigues fuera (histéresis)
        repeat(5) { assertNull(d.update(50.0)) }
        assertNull(d.update(20.0))
        assertNull(d.update(20.0))
        assertEquals(OffTrackDetector.Event.RETURNED, d.update(20.0))
        assertFalse(d.isOffTrack)
    }

    @Test
    fun `un salto puntual del GPS no avisa`() {
        val d = OffTrackDetector(confirmReadings = 3)
        assertNull(d.update(200.0))
        assertNull(d.update(10.0))
        assertNull(d.update(200.0))
        assertFalse(d.isOffTrack)
    }

    @Test
    fun `invertir el track`() {
        val r = straight.reversed()
        assertEquals(straight.points.last(), r.points.first())
        assertEquals(straight.lengthMeters, r.lengthMeters, 0.001)
    }
}
