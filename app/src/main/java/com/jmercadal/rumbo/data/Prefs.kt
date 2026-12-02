package com.jmercadal.rumbo.data

import android.content.Context
import androidx.core.content.edit

/** Ajustes que se recuerdan entre usos. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("rumbo", Context.MODE_PRIVATE)

    var layerId: String?
        get() = sp.getString("capa", null)
        set(value) = sp.edit { putString("capa", value) }

    var activeTrackPath: String?
        get() = sp.getString("track_activo", null)
        set(value) = sp.edit { putString("track_activo", value) }

    var activeTrackReversed: Boolean
        get() = sp.getBoolean("track_invertido", false)
        set(value) = sp.edit { putBoolean("track_invertido", value) }

    /** Mapa girando con la marcha (rumbo arriba) en vez de con el norte arriba. */
    var headingUp: Boolean
        get() = sp.getBoolean("rumbo_arriba", false)
        set(value) = sp.edit { putBoolean("rumbo_arriba", value) }

    var askedLocationOnce: Boolean
        get() = sp.getBoolean("pedido_permiso_ubicacion", false)
        set(value) = sp.edit { putBoolean("pedido_permiso_ubicacion", value) }
}
