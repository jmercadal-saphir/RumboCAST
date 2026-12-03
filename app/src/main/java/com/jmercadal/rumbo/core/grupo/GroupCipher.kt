package com.jmercadal.rumbo.core.grupo

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cifrado de extremo a extremo de un grupo. Todo sale del código del grupo:
 *
 * - la clave AES-256 (PBKDF2-HMAC-SHA256), así que solo quien tiene el código lee los mensajes;
 * - el canal del servidor, un resumen SHA-256 del código, así que el servidor no ve el código.
 *
 * Cada mensaje: 1 byte de versión + 12 bytes de IV aleatorio + texto cifrado con AES-GCM.
 */
class GroupCipher(code: String) {

    private val key = SecretKeySpec(deriveKey(code), "AES")
    private val random = SecureRandom()

    /** Canal MQTT del grupo. */
    val topic: String = TOPIC_PREFIX + sha256Hex("rumbocast-canal|$code").take(32)

    fun encrypt(plain: ByteArray): ByteArray {
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(AAD)
        val body = cipher.doFinal(plain)
        return byteArrayOf(VERSION) + iv + body
    }

    /** null si no es de este grupo, está manipulado o es de una versión que no se entiende. */
    fun decrypt(message: ByteArray): ByteArray? {
        if (message.size < 1 + IV_BYTES + TAG_BITS / 8 || message[0] != VERSION) return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, message, 1, IV_BYTES))
            cipher.updateAAD(AAD)
            cipher.doFinal(message, 1 + IV_BYTES, message.size - 1 - IV_BYTES)
        } catch (e: AEADBadTagException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private companion object {
        const val TOPIC_PREFIX = "rumbocast/g/"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val VERSION: Byte = 1
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val PBKDF2_ITERATIONS = 20_000
        val AAD = "rumbocast-grupo-v1".toByteArray()
        val SALT = "rumbocast-grupo-sal-v1".toByteArray()

        fun deriveKey(code: String): ByteArray {
            val spec = PBEKeySpec(code.toCharArray(), SALT, PBKDF2_ITERATIONS, 256)
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        }

        fun sha256Hex(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
