package com.jmercadal.rumbo.offline

import android.content.Context
import com.jmercadal.rumbo.core.GeoBounds
import com.jmercadal.rumbo.map.MapLayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineGeometryRegionDefinition
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionDefinition
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import org.maplibre.geojson.MultiPolygon
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

/**
 * Zonas de mapa descargadas, guardadas por MapLibre en su base de datos interna.
 * Una vez descargada, el mapa usa esas teselas aunque no haya cobertura.
 * Todas las llamadas son desde el hilo principal (MapLibre responde también en él).
 */
class OfflineRepository(private val context: Context) {

    data class Region(
        val id: Long,
        val name: String,
        val layer: MapLayer?,
        val completed: Long = 0,
        val required: Long = 0,
        val bytes: Long = 0,
        val isComplete: Boolean = false,
        val isDownloading: Boolean = false,
        val error: String? = null,
    )

    private val manager: OfflineManager by lazy { OfflineManager.getInstance(context) }
    private val handles = LinkedHashMap<Long, OfflineRegion>()

    private val _regions = MutableStateFlow<List<Region>>(emptyList())
    val regions: StateFlow<List<Region>> = _regions.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun refresh() {
        manager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(offlineRegions: Array<OfflineRegion>?) {
                offlineRegions?.forEach(::watch)
            }

            override fun onError(error: String) {
                _lastError.value = error
            }
        })
    }

    fun downloadArea(name: String, layer: MapLayer, bounds: GeoBounds, minZoom: Int, maxZoom: Int) {
        val definition = OfflineTilePyramidRegionDefinition(
            offlineStyleUri(layer),
            LatLngBounds.from(bounds.north, bounds.east, bounds.south, bounds.west),
            minZoom.toDouble(),
            maxZoom.toDouble(),
            context.resources.displayMetrics.density,
        )
        create(name, layer, definition)
    }

    fun downloadCorridor(name: String, layer: MapLayer, boxes: List<GeoBounds>, minZoom: Int, maxZoom: Int) {
        val polygons = boxes.map { b ->
            Polygon.fromLngLats(
                listOf(
                    listOf(
                        Point.fromLngLat(b.west, b.south),
                        Point.fromLngLat(b.east, b.south),
                        Point.fromLngLat(b.east, b.north),
                        Point.fromLngLat(b.west, b.north),
                        Point.fromLngLat(b.west, b.south),
                    ),
                ),
            )
        }
        val definition = OfflineGeometryRegionDefinition(
            offlineStyleUri(layer),
            MultiPolygon.fromPolygons(polygons),
            minZoom.toDouble(),
            maxZoom.toDouble(),
            context.resources.displayMetrics.density,
        )
        create(name, layer, definition)
    }

    fun pause(id: Long) {
        handles[id]?.setDownloadState(OfflineRegion.STATE_INACTIVE)
        update(id) { it.copy(isDownloading = false) }
    }

    fun resume(id: Long) {
        handles[id]?.setDownloadState(OfflineRegion.STATE_ACTIVE)
        update(id) { it.copy(isDownloading = true, error = null) }
    }

    fun delete(id: Long) {
        val region = handles[id] ?: return
        region.setDownloadState(OfflineRegion.STATE_INACTIVE)
        region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
            override fun onDelete() {
                handles.remove(id)
                _regions.value = _regions.value.filterNot { it.id == id }
            }

            override fun onError(error: String) {
                _lastError.value = error
            }
        })
    }

    /**
     * El descargador de MapLibre solo pide los estilos por HTTP: no entiende `asset://` ni `file://`
     * (el mapa sí). Así que se mete el estilo en su base de datos con una URL que nunca se resuelve
     * (dominio `.invalid`) y se le pasa esa URL. Las URL de las teselas son las mismas que usa el mapa,
     * así que el mapa aprovecha las teselas descargadas aunque cargue el estilo desde los assets.
     */
    private fun offlineStyleUri(layer: MapLayer): String {
        val url = "$OFFLINE_STYLE_BASE/${layer.id}.json"
        val json = context.assets.open(layer.styleAssetPath).use { it.readBytes() }
        val nowSeconds = System.currentTimeMillis() / 1000
        manager.putResourceWithUrl(url, json, nowSeconds, nowSeconds + TEN_YEARS_SECONDS, "", false)
        return url
    }

    private fun create(name: String, layer: MapLayer, definition: OfflineRegionDefinition) {
        val metadata = JSONObject().put("nombre", name).put("capa", layer.id).toString().toByteArray()
        manager.createOfflineRegion(definition, metadata, object : OfflineManager.CreateOfflineRegionCallback {
            override fun onCreate(offlineRegion: OfflineRegion) {
                watch(offlineRegion)
                resume(offlineRegion.id)
            }

            override fun onError(error: String) {
                _lastError.value = error
            }
        })
    }

    private fun watch(region: OfflineRegion) {
        if (handles.containsKey(region.id)) return
        handles[region.id] = region
        val meta = runCatching { JSONObject(String(region.metadata)) }.getOrNull()
        _regions.value = _regions.value + Region(
            id = region.id,
            name = meta?.optString("nombre").orEmpty().ifEmpty { "Zona ${region.id}" },
            layer = MapLayer.fromIdOrNull(meta?.optString("capa")),
        )
        region.setObserver(object : OfflineRegion.OfflineRegionObserver {
            override fun onStatusChanged(status: OfflineRegionStatus) {
                apply(region.id, status)
                if (status.isComplete) region.setDownloadState(OfflineRegion.STATE_INACTIVE)
            }

            override fun onError(error: OfflineRegionError) {
                update(region.id) { it.copy(error = error.message) }
            }

            override fun mapboxTileCountLimitExceeded(limit: Long) {
                update(region.id) { it.copy(error = "Demasiadas teselas (límite $limit)", isDownloading = false) }
            }
        })
        region.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
            override fun onStatus(status: OfflineRegionStatus?) {
                status?.let { apply(region.id, it) }
            }

            override fun onError(error: String?) = Unit
        })
    }

    private fun apply(id: Long, status: OfflineRegionStatus) = update(id) {
        it.copy(
            completed = status.completedResourceCount,
            required = status.requiredResourceCount,
            bytes = status.completedResourceSize,
            isComplete = status.isComplete,
            isDownloading = status.downloadState == OfflineRegion.STATE_ACTIVE && !status.isComplete,
            error = if (status.isComplete) null else it.error,
        )
    }

    private fun update(id: Long, change: (Region) -> Region) {
        _regions.value = _regions.value.map { if (it.id == id) change(it) else it }
    }
}

/** Base de las URL con que se guardan los estilos para el descargador (no se resuelve nunca). */
private const val OFFLINE_STYLE_BASE = "https://estilos.rumbocast.invalid"
private const val TEN_YEARS_SECONDS = 10L * 365 * 24 * 3600
