package com.jmercadal.rumbo.core.grupo

import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

/**
 * Lo que se mandan los miembros de un grupo (ya descifrado). Texto de una línea:
 *
 *     RC1|tipo|id|nombre|lat|lon|km/h|rumbo|hora
 *
 * - P: mi posición (se repite cada pocos segundos).
 * - H: acabo de entrar: que todos manden su posición ya, sin esperar a la siguiente.
 * - B: me voy del grupo (también es el «último aviso» del servidor si se corta la conexión).
 *
 * El nombre va codificado como en una URL para que una «|» no rompa el formato.
 */
data class GroupMessage(
    val type: Type,
    val senderId: String,
    val name: String,
    val lat: Double? = null,
    val lon: Double? = null,
    val speedKmh: Int? = null,
    val bearing: Int? = null,
    val sentAtMillis: Long,
) {
    enum class Type(val tag: String) { POSITION("P"), HELLO("H"), BYE("B") }

    fun encode(): String = listOf(
        MAGIC,
        type.tag,
        senderId,
        URLEncoder.encode(name, "UTF-8"),
        lat?.let { "%.6f".format(Locale.ROOT, it) }.orEmpty(),
        lon?.let { "%.6f".format(Locale.ROOT, it) }.orEmpty(),
        speedKmh?.toString().orEmpty(),
        bearing?.toString().orEmpty(),
        sentAtMillis.toString(),
    ).joinToString(SEP)

    companion object {
        private const val MAGIC = "RC1"
        private const val SEP = "|"
        const val MAX_NAME = 24

        /** null si no es un mensaje válido. */
        fun decode(text: String): GroupMessage? {
            val f = text.split(SEP)
            if (f.size != 9 || f[0] != MAGIC) return null
            val type = Type.entries.firstOrNull { it.tag == f[1] } ?: return null
            val id = f[2].takeIf { it.isNotBlank() && it.length <= 40 } ?: return null
            val name = runCatching { URLDecoder.decode(f[3], "UTF-8") }.getOrNull()?.take(MAX_NAME) ?: return null
            val lat = f[4].toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
            val lon = f[5].toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
            if (type == Type.POSITION && (lat == null || lon == null)) return null
            return GroupMessage(
                type = type,
                senderId = id,
                name = name,
                lat = lat,
                lon = lon,
                speedKmh = f[6].toIntOrNull(),
                bearing = f[7].toIntOrNull(),
                sentAtMillis = f[8].toLongOrNull() ?: return null,
            )
        }
    }
}
