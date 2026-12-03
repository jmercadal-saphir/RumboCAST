package com.jmercadal.rumbo.core.grupo

import com.jmercadal.rumbo.core.Format
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupCodeTest {

    @Test
    fun `genera códigos válidos y distintos`() {
        val codes = List(200) { GroupCode.generate() }
        codes.forEach { assertEquals(it, GroupCode.normalize(it)) }
        assertTrue(codes.toSet().size > 195)
    }

    @Test
    fun `acepta el código escrito de cualquier manera`() {
        assertEquals("K7PXM2QD", GroupCode.normalize("k7px-m2qd"))
        assertEquals("K7PXM2QD", GroupCode.normalize("  K7PX M2QD "))
        assertEquals("K7PXM2QD", GroupCode.normalize("rumbocast:grupo:K7PXM2QD"))
        assertEquals("K7PX-M2QD", GroupCode.pretty("K7PXM2QD"))
    }

    @Test
    fun `rechaza lo que no es un código`() {
        assertNull(GroupCode.normalize(""))
        assertNull(GroupCode.normalize("K7PXM2Q"))
        assertNull(GroupCode.normalize("K7PXM2QDX"))
        assertNull(GroupCode.normalize("K7PXM2Q0")) // el 0 no está en el alfabeto
        assertNull(GroupCode.normalize("https://ejemplo.com"))
    }
}

class GroupCipherTest {

    @Test
    fun `cifra y descifra con el mismo código`() {
        val plain = "RC1|P|abc|Laura|41.4|2.1|20|90|1".toByteArray()
        val a = GroupCipher("K7PXM2QD")
        val b = GroupCipher("K7PXM2QD")
        val sealed = a.encrypt(plain)
        assertArrayEquals(plain, b.decrypt(sealed))
        assertEquals(a.topic, b.topic)
    }

    @Test
    fun `otro grupo no lo puede leer y el canal no revela el código`() {
        val sealed = GroupCipher("K7PXM2QD").encrypt("hola".toByteArray())
        val other = GroupCipher("K7PXM2QE")
        assertNull(other.decrypt(sealed))
        assertNotEquals(GroupCipher("K7PXM2QD").topic, other.topic)
        assertFalse(GroupCipher("K7PXM2QD").topic.contains("K7PX"))
    }

    @Test
    fun `un mensaje manipulado o basura se descarta`() {
        val c = GroupCipher("K7PXM2QD")
        val sealed = c.encrypt("hola".toByteArray())
        sealed[sealed.size - 1] = (sealed[sealed.size - 1] + 1).toByte()
        assertNull(c.decrypt(sealed))
        assertNull(c.decrypt(ByteArray(3)))
        assertNull(c.decrypt("texto en claro cualquiera de prueba".toByteArray()))
    }

    @Test
    fun `cada mensaje sale distinto aunque el texto sea igual`() {
        val c = GroupCipher("K7PXM2QD")
        assertFalse(c.encrypt("x".toByteArray()).contentEquals(c.encrypt("x".toByteArray())))
    }
}

class GroupMessageTest {

    @Test
    fun `ida y vuelta con nombres raros`() {
        val m = GroupMessage(GroupMessage.Type.POSITION, "id1", "Núria | «la rápida» 🏍", 41.123456, 2.654321, 37, 270, 1_700_000_000_000)
        assertEquals(m, GroupMessage.decode(m.encode()))
    }

    @Test
    fun `hola y adiós sin posición`() {
        val hello = GroupMessage(GroupMessage.Type.HELLO, "id1", "Pau", sentAtMillis = 5)
        assertEquals(hello, GroupMessage.decode(hello.encode()))
        val bye = GroupMessage(GroupMessage.Type.BYE, "id1", "Pau", sentAtMillis = 6)
        assertEquals(bye, GroupMessage.decode(bye.encode()))
    }

    @Test
    fun `descarta mensajes mal formados`() {
        assertNull(GroupMessage.decode(""))
        assertNull(GroupMessage.decode("RC2|P|id|n|1|2|3|4|5"))
        assertNull(GroupMessage.decode("RC1|P|id|n|||3|4|5")) // posición sin coordenadas
        assertNull(GroupMessage.decode("RC1|P|id|n|95|2|3|4|5")) // latitud imposible
        assertNull(GroupMessage.decode("RC1|X|id|n|1|2|3|4|5"))
    }
}

class GroupRosterTest {

    private fun pos(id: String, t: Long, lat: Double = 41.0, name: String = "N$id") =
        GroupMessage(GroupMessage.Type.POSITION, id, name, lat, 2.0, 20, 0, t)

    @Test
    fun `ignora mis propios mensajes, repetidos y atrasados`() {
        val r = GroupRoster("yo")
        assertFalse(r.apply(pos("yo", 1), 0))
        assertTrue(r.apply(pos("a", 10, lat = 41.0), 0))
        assertFalse(r.apply(pos("a", 10, lat = 41.0), 0)) // el mismo, por el otro servidor
        assertFalse(r.apply(pos("a", 5, lat = 40.0), 0)) // uno viejo que llega tarde
        assertEquals(41.0, r.snapshot().single().position!!.lat, 0.0)
        assertTrue(r.apply(pos("a", 11, lat = 41.5), 0))
        assertEquals(41.5, r.snapshot().single().position!!.lat, 0.0)
    }

    @Test
    fun `quien se despide desaparece`() {
        val r = GroupRoster("yo")
        r.apply(pos("a", 1), 0)
        r.apply(pos("b", 1), 0)
        assertTrue(r.apply(GroupMessage(GroupMessage.Type.BYE, "a", "Na", sentAtMillis = 2), 0))
        assertEquals(listOf("b"), r.snapshot().map { it.id })
    }

    @Test
    fun `sin señal en gris y después se olvida`() {
        val r = GroupRoster("yo")
        r.apply(pos("a", 1), nowMillis = 0)
        val m = r.snapshot().single()
        assertFalse(m.isStale(GroupRoster.STALE_AFTER_MS))
        assertTrue(m.isStale(GroupRoster.STALE_AFTER_MS + 1))
        assertFalse(r.prune(GroupRoster.FORGET_AFTER_MS))
        assertTrue(r.prune(GroupRoster.FORGET_AFTER_MS + 1))
        assertTrue(r.snapshot().isEmpty())
    }

    @Test
    fun `el hola conserva la última posición conocida`() {
        val r = GroupRoster("yo")
        r.apply(pos("a", 1, lat = 41.2), 0)
        r.apply(GroupMessage(GroupMessage.Type.HELLO, "a", "Na", sentAtMillis = 2), 0)
        assertEquals(41.2, r.snapshot().single().position!!.lat, 0.0)
    }

    @Test
    fun `hasta ocho compañeros, todos de distinto color, y cada uno conserva el suyo`() {
        val r = GroupRoster("yo")
        repeat(GroupRoster.COLORS) { r.apply(pos("p$it", 1), 0) }
        val colors = r.snapshot().associate { it.id to it.colorIndex }
        assertEquals(GroupRoster.COLORS, colors.values.toSet().size)
        r.apply(pos("p3", 2), 0)
        assertEquals(colors, r.snapshot().associate { it.id to it.colorIndex })
    }

    @Test
    fun `el color es estable y está en la paleta`() {
        repeat(50) {
            val id = "id$it"
            val c = GroupRoster.colorFor(id)
            assertTrue(c in 0 until GroupRoster.COLORS)
            assertEquals(c, GroupRoster.colorFor(id))
        }
    }
}

class GroupSummaryTest {

    @Test
    fun `la notificación dice cuántos hay y cuántos se han quedado sin señal`() {
        assertEquals("Grupo · sin conexión", Format.groupSummary(3, 1, connected = false))
        assertEquals("Grupo · esperando compañeros", Format.groupSummary(0, 0, connected = true))
        assertEquals("Grupo · 1 compañero", Format.groupSummary(1, 0, connected = true))
        assertEquals("Grupo · 5 compañeros", Format.groupSummary(5, 0, connected = true))
        assertEquals("Grupo · 5 compañeros (1 sin señal)", Format.groupSummary(5, 1, connected = true))
    }
}
