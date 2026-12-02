package com.jmercadal.rumbo.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoTest {

    @Test
    fun `distancia Madrid - Barcelona`() {
        val madrid = GeoPoint(40.4168, -3.7038)
        val barcelona = GeoPoint(41.3874, 2.1686)
        assertEquals(505_000.0, Geo.distance(madrid, barcelona), 3_000.0)
    }

    @Test
    fun `rumbo a los cuatro puntos cardinales`() {
        val o = GeoPoint(40.0, -3.0)
        assertEquals(0.0, Geo.bearing(o, GeoPoint(40.1, -3.0)), 0.5)
        assertEquals(90.0, Geo.bearing(o, GeoPoint(40.0, -2.9)), 0.5)
        assertEquals(180.0, Geo.bearing(o, GeoPoint(39.9, -3.0)), 0.5)
        assertEquals(270.0, Geo.bearing(o, GeoPoint(40.0, -3.1)), 0.5)
    }

    @Test
    fun `proyeccion sobre un segmento`() {
        val a = GeoPoint(40.0, -3.0)
        val b = GeoPoint(40.0, -2.99) // ~850 m hacia el este
        val p = GeoPoint(40.0009, -2.995) // ~100 m al norte del punto medio
        val pr = Geo.projectOnSegment(p, a, b)
        assertEquals(0.5, pr.fraction, 0.01)
        assertEquals(100.0, pr.distanceMeters, 2.0)
    }

    @Test
    fun `proyeccion fuera del segmento se queda en el extremo`() {
        val a = GeoPoint(40.0, -3.0)
        val b = GeoPoint(40.0, -2.99)
        val pr = Geo.projectOnSegment(GeoPoint(40.0, -3.01), a, b)
        assertEquals(0.0, pr.fraction, 1e-9)
        assertEquals(Geo.distance(a, GeoPoint(40.0, -3.01)), pr.distanceMeters, 1.0)
    }

    @Test
    fun `rectangulo agrandado`() {
        val b = GeoBounds(north = 40.0, south = 40.0, east = -3.0, west = -3.0).expandedBy(1000.0)
        assertEquals(2000.0, Geo.distance(b.north, -3.0, b.south, -3.0), 5.0)
        assertEquals(2000.0, Geo.distance(40.0, b.west, 40.0, b.east), 5.0)
        assertNull(GeoBounds.of(emptyList()))
    }

    @Test
    fun `desnivel positivo ignora el ruido`() {
        val pts = listOf(100.0, 101.0, 99.0, 102.0, 110.0, 108.0, 120.0).map { GeoPoint(0.0, 0.0, it) }
        // 100 → 110 (+10), 110 → 120 (+10); los ±2 m no cuentan
        assertEquals(20.0, Track.elevationGain(pts), 0.01)
    }

    @Test
    fun `formato de distancias y tiempos`() {
        assertEquals("850 m", Format.distance(850.0))
        assertEquals("12,4 km", Format.distance(12_400.0))
        assertEquals("150 km", Format.distance(150_000.0))
        assertEquals("1:05:09", Format.clock(3_909_000))
        assertEquals("12:30", Format.clock(750_000))
        assertTrue(Format.count(12_345).contains("12"))
    }
}
