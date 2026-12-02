package com.jmercadal.rumbo.gpx

import com.jmercadal.rumbo.core.GeoPoint
import com.jmercadal.rumbo.core.Track
import com.jmercadal.rumbo.core.Waypoint
import org.xml.sax.Attributes
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.io.InputStream
import java.time.Instant
import java.time.OffsetDateTime
import javax.xml.parsers.SAXParserFactory

class GpxFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Lee GPX 1.0 y 1.1. Usa SAX (en streaming) para aguantar tracks de decenas de miles de puntos.
 *
 * - Puntos de track (`trkpt`) de todos los `trk`/`trkseg`, uno detrás de otro.
 * - Si no hay track, usa los puntos de ruta (`rtept`).
 * - Waypoints (`wpt`) aparte.
 */
object GpxParser {

    fun parse(input: InputStream, fallbackName: String): Track {
        val handler = Handler()
        try {
            val factory = SAXParserFactory.newInstance()
            factory.isNamespaceAware = true
            // Sin DOCTYPE: evita entidades externas en archivos que vienen de cualquier sitio.
            runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            factory.newSAXParser().parse(input, handler)
        } catch (e: SAXException) {
            throw GpxFormatException("El archivo no es un GPX válido", e)
        }
        if (!handler.sawGpxRoot) throw GpxFormatException("El archivo no es un GPX")
        val points = handler.trackPoints.ifEmpty { handler.routePoints }
        if (points.isEmpty() && handler.waypoints.isEmpty()) throw GpxFormatException("El GPX no tiene puntos")
        val name = handler.name?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackName
        return Track(name, points, handler.waypoints)
    }

    private class Handler : DefaultHandler() {
        val trackPoints = ArrayList<GeoPoint>()
        val routePoints = ArrayList<GeoPoint>()
        val waypoints = ArrayList<Waypoint>()
        var name: String? = null
        var sawGpxRoot = false

        private val text = StringBuilder()
        private val stack = ArrayDeque<String>()

        // Punto en curso
        private var pointTag: String? = null
        private var pointValid = false
        private var lat = 0.0
        private var lon = 0.0
        private var ele: Double? = null
        private var time: Long? = null
        private var pointName: String? = null

        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes) {
            val tag = tagName(localName, qName)
            if (stack.isEmpty() && tag == "gpx") sawGpxRoot = true
            stack.addLast(tag)
            text.setLength(0)
            if (pointTag == null && (tag == "trkpt" || tag == "rtept" || tag == "wpt")) {
                val la = attributes.getValue("lat")?.trim()?.toDoubleOrNull()
                val lo = attributes.getValue("lon")?.trim()?.toDoubleOrNull()
                pointTag = tag
                pointValid = la != null && lo != null && la in -90.0..90.0 && lo in -180.0..180.0
                lat = la ?: 0.0
                lon = lo ?: 0.0
                ele = null
                time = null
                pointName = null
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            text.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
            val tag = tagName(localName, qName)
            stack.removeLastOrNull()
            val parent = stack.lastOrNull()
            val value = text.toString().trim()
            text.setLength(0)

            val current = pointTag
            if (current != null && tag == current) {
                if (pointValid) {
                    val p = GeoPoint(lat, lon, ele, time)
                    when (tag) {
                        "trkpt" -> trackPoints.add(p)
                        "rtept" -> routePoints.add(p)
                        "wpt" -> waypoints.add(Waypoint(pointName?.takeIf { it.isNotEmpty() }, p))
                    }
                }
                pointTag = null
                return
            }
            when (tag) {
                "ele" -> if (current != null && parent == current) ele = value.toDoubleOrNull()
                "time" -> if (current != null && parent == current) time = parseTime(value)
                "name" -> when {
                    current != null -> if (parent == current) pointName = value
                    name == null && (parent == "metadata" || parent == "trk" || parent == "rte") -> name = value
                }
            }
        }

        private fun tagName(localName: String?, qName: String?): String =
            localName?.takeIf { it.isNotEmpty() } ?: qName.orEmpty().substringAfter(':')

        private fun parseTime(value: String): Long? =
            runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
                ?: runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()
    }
}
