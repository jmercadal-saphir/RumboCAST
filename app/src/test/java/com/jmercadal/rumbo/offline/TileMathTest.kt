package com.jmercadal.rumbo.offline

import com.jmercadal.rumbo.core.GeoBounds
import com.jmercadal.rumbo.core.GeoPoint
import com.jmercadal.rumbo.core.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TileMathTest {

    @Test
    fun `tesela conocida`() {
        // La misma tesela que se comprobó contra el servidor del IGN: z14, x 8018, y 6155.
        assertEquals(8018, TileMath.x(-3.82, 14))
        assertEquals(6155, TileMath.y(40.79, 14))
    }

    @Test
    fun `el mundo entero en zoom 0 y 1`() {
        val world = GeoBounds(85.0, -85.0, 179.9, -179.9)
        assertEquals(1L, TileMath.count(world, 0, 0))
        assertEquals(1L + 4L, TileMath.count(world, 0, 1))
    }

    @Test
    fun `los rectangulos que se solapan no cuentan doble`() {
        val b = GeoBounds(40.1, 40.0, -3.0, -3.1)
        assertEquals(TileMath.count(b, 8, 14), TileMath.count(listOf(b, b), 8, 14))
    }

    @Test
    fun `una descarga hasta el zoom z baja teselas de 256 px hasta el nivel z + 1`() {
        // Medido en el emulador: con detalle 15, MapLibre bajó las teselas de los niveles 9 a 16.
        val b = GeoBounds(41.5, 41.4, 2.2, 2.0)
        assertEquals(TileMath.count(b, 9, 16), TileMath.downloadCount(b, 8, 15))
        assertEquals(TileMath.count(listOf(b), 9, 16), TileMath.downloadCount(listOf(b), 8, 15))
    }

    @Test
    fun `pasillo de un track`() {
        val track = Track("recto", (0..100).map { GeoPoint(40.0, -3.0 + it * 0.001) }) // ~8,5 km
        val boxes = TileMath.corridor(track, widthMeters = 2000.0)
        assertTrue(boxes.size in 8..10)
        // Cubre los extremos con margen
        assertTrue(boxes.first().west < -3.0 && boxes.last().east > -2.9)
        assertTrue(boxes.all { it.north > 40.008 && it.south < 39.992 })
        // Un pasillo es mucho más pequeño que su rectángulo envolvente si el track es diagonal
        val diagonal = Track("diagonal", (0..100).map { GeoPoint(40.0 + it * 0.002, -3.0 + it * 0.002) })
        val corridor = TileMath.count(TileMath.corridor(diagonal, 2000.0), 8, 15)
        val envelope = TileMath.count(diagonal.bounds!!.expandedBy(1000.0), 8, 15)
        assertTrue("pasillo $corridor vs envolvente $envelope", corridor * 3 < envelope)
    }
}
