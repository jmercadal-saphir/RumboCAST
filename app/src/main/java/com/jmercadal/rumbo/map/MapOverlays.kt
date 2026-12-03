package com.jmercadal.rumbo.map

import com.jmercadal.rumbo.core.GeoPoint
import com.jmercadal.rumbo.core.Track
import com.jmercadal.rumbo.core.grupo.GroupMember
import com.jmercadal.rumbo.grupo.GroupColors
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconAnchor
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconOffset
import org.maplibre.android.style.layers.PropertyFactory.symbolSortKey
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Track, grabación y waypoints dibujados encima del mapa base. */
internal object MapOverlays {

    private const val SRC_TRACK = "rumbo-track"
    private const val SRC_START = "rumbo-inicio"
    private const val SRC_END = "rumbo-fin"
    private const val SRC_WAYPOINTS = "rumbo-waypoints"
    private const val SRC_RECORDING = "rumbo-grabacion"
    private const val SRC_GROUP = "rumbo-grupo"
    private const val ICON_PREFIX = "grupo-"

    const val TRACK_COLOR = "#FF2FB3"
    const val RECORDING_COLOR = "#35C9D6"

    fun install(style: Style) {
        listOf(SRC_TRACK, SRC_START, SRC_END, SRC_WAYPOINTS, SRC_RECORDING, SRC_GROUP).forEach { id ->
            if (style.getSource(id) == null) style.addSource(GeoJsonSource(id, empty()))
        }
        style.addLayer(
            LineLayer("rumbo-track-borde", SRC_TRACK).withProperties(
                lineColor("#000000"), lineWidth(9f), lineOpacity(0.5f),
                lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
        style.addLayer(
            LineLayer("rumbo-track-linea", SRC_TRACK).withProperties(
                lineColor(TRACK_COLOR), lineWidth(5.5f),
                lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
        style.addLayer(
            LineLayer("rumbo-grabacion-linea", SRC_RECORDING).withProperties(
                lineColor(RECORDING_COLOR), lineWidth(4f), lineOpacity(0.95f),
                lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
        style.addLayer(circles("rumbo-waypoints-puntos", SRC_WAYPOINTS, "#FFD23F", 6f))
        style.addLayer(circles("rumbo-inicio-punto", SRC_START, "#2ECC71", 8f))
        style.addLayer(circles("rumbo-fin-punto", SRC_END, "#FF4D4D", 8f))
        style.addLayer(
            SymbolLayer("rumbo-grupo-miembros", SRC_GROUP).withProperties(
                iconImage(get("icono")),
                iconAllowOverlap(true),
                iconIgnorePlacement(true),
                iconAnchor(Property.ICON_ANCHOR_TOP),
                iconOffset(arrayOf(0f, -GroupMarkers.CIRCLE_RADIUS_DP)),
                symbolSortKey(get("orden")),
            ),
        )
    }

    /**
     * Compañeros del grupo. Cada uno lleva su dibujo (color, inicial y nombre), que se
     * añade al estilo la primera vez que hace falta y se reutiliza mientras no cambie.
     */
    fun setGroup(style: Style, members: List<GroupMember>, nowMillis: Long, density: Float) {
        if (!style.isFullyLoaded) return
        val features = members.mapNotNull { m ->
            val p = m.position ?: return@mapNotNull null
            val stale = m.isStale(nowMillis)
            val color = if (stale) GroupColors.STALE else GroupColors.argb(m.colorIndex)
            val icon = ICON_PREFIX + Integer.toHexString((m.id + m.name + color + stale).hashCode())
            if (style.getImage(icon) == null) style.addImage(icon, GroupMarkers.bitmap(m.name, color, stale, density))
            Feature.fromGeometry(point(p)).apply {
                addStringProperty("icono", icon)
                // Los que tienen señal, por encima de los que no.
                addNumberProperty("orden", if (stale) 0 else 1)
            }
        }
        source(style, SRC_GROUP)?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    fun setTrack(style: Style, track: Track?) {
        if (!style.isFullyLoaded) return
        val pts = track?.points.orEmpty()
        source(style, SRC_TRACK)?.setGeoJson(line(pts))
        source(style, SRC_START)?.setGeoJson(pointOrEmpty(pts.firstOrNull()))
        source(style, SRC_END)?.setGeoJson(pointOrEmpty(pts.lastOrNull()))
        source(style, SRC_WAYPOINTS)?.setGeoJson(
            FeatureCollection.fromFeatures(track?.waypoints.orEmpty().map { Feature.fromGeometry(point(it.point)) }),
        )
    }

    fun setRecording(style: Style, points: List<GeoPoint>) {
        if (!style.isFullyLoaded) return
        source(style, SRC_RECORDING)?.setGeoJson(line(points))
    }

    private fun circles(id: String, source: String, color: String, radius: Float) =
        CircleLayer(id, source).withProperties(
            circleColor(color), circleRadius(radius),
            circleStrokeColor("#000000"), circleStrokeWidth(2f),
        )

    private fun source(style: Style, id: String) = style.getSourceAs<GeoJsonSource>(id)

    private fun empty() = FeatureCollection.fromFeatures(emptyList<Feature>())

    private fun point(p: GeoPoint) = Point.fromLngLat(p.lon, p.lat)

    private fun pointOrEmpty(p: GeoPoint?) =
        if (p == null) empty() else FeatureCollection.fromFeature(Feature.fromGeometry(point(p)))

    private fun line(points: List<GeoPoint>): FeatureCollection =
        if (points.size < 2) empty()
        else FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(points.map(::point))))
}
