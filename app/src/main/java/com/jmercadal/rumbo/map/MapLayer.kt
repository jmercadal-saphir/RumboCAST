package com.jmercadal.rumbo.map

import com.jmercadal.rumbo.core.GeoBounds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.maplibre.android.maps.MapLibreMap

/**
 * Capas de mapa. Los estilos están en `assets/styles/`.
 *
 * Solo las del IGN se pueden descargar para usar sin conexión: su licencia (CC BY 4.0)
 * lo permite. OpenTopoMap prohíbe las descargas masivas, así que solo se usa en línea.
 */
enum class MapLayer(
    val id: String,
    val title: String,
    val subtitle: String,
    /** Ruta del estilo dentro de los assets. */
    val styleAssetPath: String,
    val allowsOffline: Boolean,
    val maxZoom: Int,
) {
    IGN_MTN("ign_mtn", "Topográfico IGN", "MTN25/50: pistas, curvas de nivel, fuentes", "styles/ign_mtn.json", true, 17),
    IGN_BASE("ign_base", "Callejero IGN", "IGN Base: carreteras y pueblos, muy nítido", "styles/ign_base.json", true, 19),
    PNOA("pnoa", "Ortofoto PNOA", "Foto aérea del IGN", "styles/pnoa.json", true, 19),
    OPENTOPOMAP("otm", "OpenTopoMap", "Topográfico mundial (solo con conexión)", "styles/opentopomap.json", false, 17),
    ;

    val styleUri: String get() = "asset://$styleAssetPath"

    companion object {
        val DEFAULT = IGN_MTN
        fun fromId(id: String?): MapLayer = entries.firstOrNull { it.id == id } ?: DEFAULT
        fun fromIdOrNull(id: String?): MapLayer? = entries.firstOrNull { it.id == id }
    }
}

/** Lo que se ve ahora en el mapa, para ofrecer "descargar esta zona". */
object MapViewport {
    private val _bounds = MutableStateFlow<GeoBounds?>(null)
    val bounds: StateFlow<GeoBounds?> = _bounds.asStateFlow()

    fun update(map: MapLibreMap) {
        val b = map.projection.visibleRegion.latLngBounds
        _bounds.value = GeoBounds(
            north = b.latitudeNorth,
            south = b.latitudeSouth,
            east = b.longitudeEast,
            west = b.longitudeWest,
        )
    }
}
