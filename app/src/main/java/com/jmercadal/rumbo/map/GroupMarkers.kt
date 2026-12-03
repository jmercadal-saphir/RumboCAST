package com.jmercadal.rumbo.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.jmercadal.rumbo.grupo.GroupColors

/**
 * Dibujo de un compañero en el mapa: un círculo de su color con la inicial y, debajo,
 * una etiqueta con el nombre. Se dibuja aquí (y no con texto de MapLibre) porque los
 * estilos ráster del mapa no traen tipografías.
 *
 * El centro del círculo queda a [CIRCLE_RADIUS_DP] del borde superior: el mapa lo
 * ancla arriba y lo sube ese radio para que el círculo quede justo en su posición.
 */
internal object GroupMarkers {

    const val CIRCLE_RADIUS_DP = 15f

    fun bitmap(name: String, colorArgb: Int, stale: Boolean, density: Float): Bitmap {
        val r = CIRCLE_RADIUS_DP * density
        val border = 3f * density
        val label = if (stale) "$name · sin señal" else name

        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 13f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val padH = 7f * density
        val padV = 3f * density
        val gap = 3f * density
        val labelW = text.measureText(label) + padH * 2
        val labelH = text.textSize + padV * 2
        val width = maxOf(labelW, 2 * r + 2 * border).toInt() + 2
        val height = (2 * r + border + gap + labelH).toInt() + 2
        val cx = width / 2f
        val cy = r + border / 2

        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // Círculo con borde oscuro y blanco para que se vea sobre cualquier mapa.
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorArgb }
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = border
            color = 0xFF111111.toInt()
        }
        c.drawCircle(cx, cy, r, fill)
        c.drawCircle(cx, cy, r, ring)

        val initial = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        val initialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GroupColors.textOn(colorArgb)
            textSize = 16f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText(initial, cx, cy - (initialPaint.descent() + initialPaint.ascent()) / 2, initialPaint)

        // Etiqueta con el nombre.
        val top = 2 * r + border + gap
        val rect = RectF(cx - labelW / 2, top, cx + labelW / 2, top + labelH)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (stale) 0xCC5A4A20.toInt() else 0xCC111111.toInt() }
        c.drawRoundRect(rect, labelH / 2, labelH / 2, bg)
        c.drawText(label, rect.left + padH, rect.bottom - padV - text.descent(), text)
        return bmp
    }
}
