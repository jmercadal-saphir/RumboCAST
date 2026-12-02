package com.jmercadal.rumbo.gpx

import com.jmercadal.rumbo.core.GeoPoint
import com.jmercadal.rumbo.core.Track
import java.io.StringWriter
import java.io.Writer
import java.time.Instant
import java.util.Locale

/** Escribe un [Track] como GPX 1.1 (un `trk` con un `trkseg`, más los waypoints). */
object GpxWriter {

    fun write(track: Track, out: Writer, creator: String = "RumboCAST") {
        out.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        out.write("<gpx version=\"1.1\" creator=\"${escape(creator)}\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
        out.write("  <metadata><name>${escape(track.name)}</name></metadata>\n")
        for (w in track.waypoints) {
            out.write("  <wpt ${coords(w.point)}>")
            details(w.point, out)
            w.name?.let { out.write("<name>${escape(it)}</name>") }
            out.write("</wpt>\n")
        }
        out.write("  <trk>\n    <name>${escape(track.name)}</name>\n    <trkseg>\n")
        for (p in track.points) {
            out.write("      <trkpt ${coords(p)}>")
            details(p, out)
            out.write("</trkpt>\n")
        }
        out.write("    </trkseg>\n  </trk>\n</gpx>\n")
        out.flush()
    }

    fun toXml(track: Track): String = StringWriter().also { write(track, it) }.toString()

    private fun coords(p: GeoPoint) =
        String.format(Locale.ROOT, "lat=\"%.7f\" lon=\"%.7f\"", p.lat, p.lon)

    private fun details(p: GeoPoint, out: Writer) {
        p.ele?.let { out.write(String.format(Locale.ROOT, "<ele>%.1f</ele>", it)) }
        p.timeMillis?.let { out.write("<time>${Instant.ofEpochMilli(it)}</time>") }
    }

    private fun escape(s: String): String = buildString(s.length) {
        for (c in s) when (c) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&apos;")
            else -> if (c < ' ' && c != '\t' && c != '\n' && c != '\r') Unit else append(c)
        }
    }
}
