package com.jmercadal.rumbo.data

import android.content.Context
import androidx.core.content.edit
import java.util.UUID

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

    /** Grupo en el que estás (para volver a entrar solo al abrir la app). */
    var groupCode: String?
        get() = sp.getString("grupo_codigo", null)
        set(value) = sp.edit { putString("grupo_codigo", value) }

    /** Tu nombre en los grupos. */
    var riderName: String
        get() = sp.getString("nombre_piloto", "").orEmpty()
        set(value) = sp.edit { putString("nombre_piloto", value) }

    /** Identificador aleatorio de este móvil en los grupos (no sale nada personal). */
    val riderId: String
        get() = sp.getString("id_piloto", null) ?: UUID.randomUUID().toString().replace("-", "").take(16).also {
            sp.edit { putString("id_piloto", it) }
        }

    var askedLocationOnce: Boolean
        get() = sp.getBoolean("pedido_permiso_ubicacion", false)
        set(value) = sp.edit { putBoolean("pedido_permiso_ubicacion", value) }
}
