package com.jmercadal.rumbo.gpx

import com.jmercadal.rumbo.core.GeoPoint
import com.jmercadal.rumbo.core.Track
import com.jmercadal.rumbo.core.Waypoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class GpxTest {

    private fun parse(xml: String, fallback: String = "archivo") = GpxParser.parse(xml.byteInputStream(), fallback)

    @Test
    fun `lee track con varios segmentos, altitud, hora y waypoints`() {
        val t = parse(
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="x" xmlns="http://www.topografix.com/GPX/1/1">
              <metadata><name>Pistas de Teruel</name></metadata>
              <wpt lat="40.5" lon="-1.1"><ele>900</ele><name>Fuente</name></wpt>
              <trk>
                <name>Otro nombre</name>
                <trkseg>
                  <trkpt lat="40.0" lon="-1.0"><ele>1000.5</ele><time>2026-11-28T09:00:00Z</time></trkpt>
                  <trkpt lat="40.001" lon="-1.0"><ele>1002</ele></trkpt>
                </trkseg>
                <trkseg>
                  <trkpt lat="40.002" lon="-1.0" />
                </trkseg>
              </trk>
            </gpx>
            """.trimIndent(),
        )
        assertEquals("Pistas de Teruel", t.name)
        assertEquals(3, t.points.size)
        assertEquals(1000.5, t.points[0].ele!!, 1e-9)
        assertEquals(1_795_856_400_000L, t.points[0].timeMillis)
        assertNull(t.points[2].ele)
        assertEquals(1, t.waypoints.size)
        assertEquals("Fuente", t.waypoints[0].name)
        assertEquals(222.0, t.lengthMeters, 2.0)
    }

    @Test
    fun `GPX 1_0 con prefijo y solo ruta`() {
        val t = parse(
            """
            <g:gpx xmlns:g="http://www.topografix.com/GPX/1/0" version="1.0">
              <g:rte><g:name>Ruta</g:name>
                <g:rtept lat="41" lon="2"/><g:rtept lat="41.01" lon="2"/>
              </g:rte>
            </g:gpx>
            """.trimIndent(),
        )
        assertEquals("Ruta", t.name)
        assertEquals(2, t.points.size)
    }

    @Test
    fun `sin nombre usa el del archivo y descarta puntos rotos`() {
        val t = parse(
            """<gpx><trk><trkseg><trkpt lat="40" lon="-3"/><trkpt lat="abc" lon="-3"/><trkpt lat="40.1" lon="-3"/></trkseg></trk></gpx>""",
            fallback = "mi-ruta",
        )
        assertEquals("mi-ruta", t.name)
        assertEquals(2, t.points.size)
    }

    @Test
    fun `hora con zona horaria`() {
        val t = parse("""<gpx><trk><trkseg><trkpt lat="40" lon="-3"><time>2026-11-28T10:00:00+01:00</time></trkpt></trkseg></trk></gpx>""")
        assertEquals(1_795_856_400_000L, t.points[0].timeMillis)
    }

    @Test
    fun `rechaza lo que no es GPX`() {
        assertThrows(GpxFormatException::class.java) { parse("esto no es xml") }
        assertThrows(GpxFormatException::class.java) { parse("<kml><Placemark/></kml>") }
        assertThrows(GpxFormatException::class.java) { parse("<gpx><trk/></gpx>") }
    }

    @Test
    fun `escribir y volver a leer da lo mismo`() {
        val original = Track(
            name = "Ruta <Moncayo> & \"amigos\"",
            points = listOf(
                GeoPoint(41.7869, -1.8361, 1200.4, 1_795_856_400_000L),
                GeoPoint(41.7870, -1.8360, null, null),
            ),
            waypoints = listOf(Waypoint("Refugio", GeoPoint(41.79, -1.84, 1500.0))),
        )
        val copy = parse(GpxWriter.toXml(original))
        assertEquals(original.name, copy.name)
        assertEquals(original.points.size, copy.points.size)
        assertEquals(original.points[0].lat, copy.points[0].lat, 1e-7)
        assertEquals(original.points[0].ele!!, copy.points[0].ele!!, 0.05)
        assertEquals(original.points[0].timeMillis, copy.points[0].timeMillis)
        assertNull(copy.points[1].ele)
        assertEquals("Refugio", copy.waypoints.single().name)
    }
}
