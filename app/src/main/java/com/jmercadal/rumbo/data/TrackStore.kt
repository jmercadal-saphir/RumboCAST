package com.jmercadal.rumbo.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.jmercadal.rumbo.core.Track
import com.jmercadal.rumbo.gpx.GpxParser
import com.jmercadal.rumbo.gpx.GpxWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/** Los GPX guardados en la app (importados y grabados), en `files/tracks/`. */
class TrackStore(context: Context) {

    data class Entry(
        val file: File,
        val name: String,
        val lengthMeters: Double,
        val gainMeters: Double,
        val pointCount: Int,
        val modifiedMillis: Long,
    )

    val dir: File = File(context.filesDir, "tracks").apply { mkdirs() }

    /** Cambia cada vez que se añade o borra un track, para refrescar las listas. */
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    private val cache = ConcurrentHashMap<String, Entry>()

    suspend fun list(): List<Entry> = withContext(Dispatchers.IO) {
        dir.listFiles { f -> f.isFile && f.extension.equals("gpx", ignoreCase = true) }
            .orEmpty()
            .mapNotNull { f ->
                cache[f.path]?.takeIf { it.modifiedMillis == f.lastModified() }
                    ?: runCatching { summarize(f, parse(f)) }.getOrNull()?.also { cache[f.path] = it }
            }
            .sortedByDescending { it.modifiedMillis }
    }

    suspend fun load(file: File): Track = withContext(Dispatchers.IO) { parse(file) }

    /** Copia un GPX de fuera a la app. Antes lo lee entero para comprobar que es válido. */
    suspend fun import(resolver: ContentResolver, uri: Uri): Entry = withContext(Dispatchers.IO) {
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("No se pudo abrir el archivo")
        val fallback = displayName(resolver, uri)?.substringBeforeLast('.') ?: "Track"
        val track = GpxParser.parse(ByteArrayInputStream(bytes), fallback)
        val file = uniqueFile(track.name)
        file.writeBytes(bytes)
        summarize(file, track).also {
            cache[file.path] = it
            _version.value++
        }
    }

    suspend fun save(track: Track): File = withContext(Dispatchers.IO) {
        val file = uniqueFile(track.name)
        file.bufferedWriter().use { GpxWriter.write(track, it) }
        _version.value++
        file
    }

    suspend fun delete(file: File) = withContext(Dispatchers.IO) {
        cache.remove(file.path)
        file.delete()
        _version.value++
    }

    private fun parse(file: File): Track =
        file.inputStream().buffered().use { GpxParser.parse(it, file.nameWithoutExtension) }

    private fun summarize(file: File, track: Track) = Entry(
        file = file,
        name = track.name,
        lengthMeters = track.lengthMeters,
        gainMeters = track.elevationGainMeters,
        pointCount = track.points.size,
        modifiedMillis = file.lastModified(),
    )

    private fun uniqueFile(name: String): File {
        val base = name.replace(INVALID_CHARS, "_").trim().take(80).ifBlank { "track" }
        var f = File(dir, "$base.gpx")
        var i = 2
        while (f.exists()) {
            f = File(dir, "$base ($i).gpx")
            i++
        }
        return f
    }

    private fun displayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment

    private companion object {
        val INVALID_CHARS = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")
    }
}
