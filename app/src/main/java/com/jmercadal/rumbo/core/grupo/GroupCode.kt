package com.jmercadal.rumbo.core.grupo

import java.security.SecureRandom

/**
 * Código de un grupo: 8 caracteres de un alfabeto sin letras que se confundan
 * (sin 0/O, 1/I/L). Se enseña partido en dos, «K7PX-M2QD», y se acepta escrito
 * de cualquier manera: minúsculas, con espacios, guiones o con el prefijo del QR.
 */
object GroupCode {

    const val LENGTH = 8
    private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

    /** Contenido del QR: el código con un prefijo para reconocerlo. */
    const val QR_PREFIX = "rumbocast:grupo:"

    private val random = SecureRandom()

    fun generate(): String = buildString(LENGTH) {
        repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }

    /**
     * Lo que ha escrito o escaneado la persona → código limpio, o null si no lo es.
     * Se pasa a mayúsculas y se quitan separadores; un carácter fuera del alfabeto lo invalida.
     */
    fun normalize(input: String): String? {
        val clean = input.trim().removePrefix(QR_PREFIX).uppercase()
            .filterNot { it == '-' || it == ' ' || it == '_' }
        if (clean.length != LENGTH) return null
        return if (clean.all { it in ALPHABET }) clean else null
    }

    /** «K7PXM2QD» → «K7PX-M2QD». */
    fun pretty(code: String): String =
        if (code.length == LENGTH) code.substring(0, 4) + "-" + code.substring(4) else code

    fun qrContent(code: String): String = QR_PREFIX + code
}
