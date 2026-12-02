package com.jmercadal.rumbo.ride

import com.jmercadal.rumbo.core.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecorderTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private var now = 1_000_000L
    private fun recorder() = Recorder(tmp.root) { now }

    /** Punto a [meters] al norte del origen, en el instante [t] segundos. */
    private fun at(meters: Double, t: Long) = GeoPoint(40.0 + meters / 111_195.0, -3.0, 700.0, t * 1000)

    @Test
    fun `no graba si no se ha empezado`() {
        val r = recorder()
        r.onLocation(at(0.0, 1), 5f, 10f)
        assertTrue(r.state.value.points.isEmpty())
    }

    @Test
    fun `graba distancia y descarta el baile del GPS parado`() {
        val r = recorder()
        r.start()
        r.onLocation(at(0.0, 1), 5f, 0f)
        r.onLocation(at(2.0, 2), 5f, 0f) // parado: 2 m de baile, se ignora
        r.onLocation(at(100.0, 12), 5f, 10f)
        r.onLocation(at(200.0, 22), 5f, 10f)
        val s = r.state.value
        assertEquals(3, s.points.size)
        assertEquals(200.0, s.distanceMeters, 1.0)
        assertEquals(20_000L, s.movingMillis)
    }

    @Test
    fun `descarta posiciones poco precisas`() {
        val r = recorder()
        r.start()
        r.onLocation(at(0.0, 1), 80f, 10f)
        assertTrue(r.state.value.points.isEmpty())
    }

    @Test
    fun `recupera la grabacion si la app se cierra`() {
        val r = recorder()
        r.start()
        r.onLocation(at(0.0, 1), 5f, 10f)
        r.onLocation(at(500.0, 60), 5f, 10f)

        val reopened = recorder()
        val s = reopened.state.value
        assertTrue(s.isRecording)
        assertEquals(2, s.points.size)
        assertEquals(500.0, s.distanceMeters, 1.0)
        assertEquals(1_000_000L, s.startedAtMillis)
    }

    @Test
    fun `parar devuelve los puntos y limpia`() {
        val r = recorder()
        r.start()
        r.onLocation(at(0.0, 1), 5f, 10f)
        r.onLocation(at(50.0, 5), 5f, 10f)
        assertEquals(2, r.stop().size)
        assertFalse(r.state.value.isRecording)
        assertFalse(recorder().state.value.isRecording)
    }
}
