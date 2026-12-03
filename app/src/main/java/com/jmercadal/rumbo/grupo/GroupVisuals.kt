package com.jmercadal.rumbo.grupo

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.jmercadal.rumbo.core.grupo.GroupRoster

/**
 * Colores de los compañeros. Distintos del rosa del track, el cian de la grabación, el verde y
 * el rojo del inicio y el fin del track, el naranja de la app y el azul de tu flecha.
 */
object GroupColors {
    private val palette = listOf(
        0xFFA66CFF, // morado
        0xFFF1C40F, // amarillo
        0xFFFFFFFF, // blanco
        0xFFC6FF00, // lima
        0xFFC68642, // marrón
        0xFF1E8449, // verde oscuro (el claro es el inicio del track)
        0xFF5C6BC0, // índigo
        0xFFFF8FAB, // rosa claro
    ).map { it.toInt() }

    init {
        check(palette.size == GroupRoster.COLORS)
    }

    const val STALE = 0xFF8A9096.toInt()

    fun argb(index: Int): Int = palette[Math.floorMod(index, palette.size)]

    fun color(index: Int): Color = Color(argb(index))

    /** Negro o blanco, lo que se lea mejor encima de [argb]. */
    fun textOn(argb: Int): Int = if (android.graphics.Color.luminance(argb) > 0.35f) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
}

/** QR del código de un grupo, en blanco y negro, un píxel por módulo (escalar sin suavizar). */
fun qrImage(content: String): ImageBitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 1))
    val w = matrix.width
    val h = matrix.height
    val pixels = IntArray(w * h) { i -> if (matrix[i % w, i / w]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}
