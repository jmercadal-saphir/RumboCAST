package com.jmercadal.rumbo.core

import java.util.Locale
import kotlin.math.roundToInt

/** Textos para mostrar en pantalla, en español. */
object Format {
    private val es: Locale = Locale.forLanguageTag("es-ES")

    fun distance(meters: Double): String = when {
        meters < 1000 -> "${meters.roundToInt()} m"
        meters < 100_000 -> String.format(es, "%.1f km", meters / 1000)
        else -> "${(meters / 1000).roundToInt()} km"
    }

    fun speedKmh(metersPerSecond: Float): String = (metersPerSecond * 3.6f).roundToInt().toString()

    /** Duración como 1:05:09 o 12:30. */
    fun clock(millis: Long): String {
        val total = (millis / 1000).coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(es, "%d:%02d:%02d", h, m, s) else String.format(es, "%d:%02d", m, s)
    }

    fun elevationGain(meters: Double): String = "+${meters.roundToInt()} m"

    /** Número con separador de miles: 12.345 */
    fun count(n: Long): String = String.format(es, "%,d", n)

    /** «hace 12 s», «hace 3 min», «hace 2 h». */
    fun ago(seconds: Long): String = when {
        seconds < 60 -> "hace $seconds s"
        seconds < 3600 -> "hace ${seconds / 60} min"
        else -> "hace ${seconds / 3600} h"
    }

    /** Resumen de un grupo para la notificación: «Grupo · 3 compañeros (1 sin señal)». */
    fun groupSummary(members: Int, silent: Int, connected: Boolean): String {
        val base = when {
            !connected -> return "Grupo · sin conexión"
            members == 0 -> return "Grupo · esperando compañeros"
            members == 1 -> "Grupo · 1 compañero"
            else -> "Grupo · $members compañeros"
        }
        return if (silent > 0) "$base ($silent sin señal)" else base
    }
}
