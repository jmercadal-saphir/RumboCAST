package com.jmercadal.rumbo.ride

import android.content.ContentResolver
import android.content.Context
import android.location.Location
import android.net.Uri
import com.jmercadal.rumbo.core.GeoPoint
import com.jmercadal.rumbo.core.OffTrackDetector
import com.jmercadal.rumbo.core.Track
import com.jmercadal.rumbo.core.TrackFollower
import com.jmercadal.rumbo.data.Prefs
import com.jmercadal.rumbo.data.TrackStore
import com.jmercadal.rumbo.grupo.GroupManager
import com.jmercadal.rumbo.offline.OfflineRepository
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** El track que se está siguiendo, ya en el sentido elegido. */
data class ActiveTrack(val file: File?, val track: Track, val reversed: Boolean)

/** Datos de navegación para la pantalla y la notificación. */
data class NavState(
    val lengthMeters: Double,
    val doneMeters: Double,
    val remainingMeters: Double,
    val offTrackMeters: Double,
    val isOffTrack: Boolean,
)

/**
 * Estado de la salida en moto, compartido por la pantalla y el servicio de ubicación:
 * posición actual, track que se sigue, navegación y grabación.
 *
 * Vive lo mismo que el proceso de la app; se inicializa en [com.jmercadal.rumbo.RumboApp].
 */
object RideSession {

    private lateinit var appContext: Context
    lateinit var prefs: Prefs
        private set
    lateinit var tracks: TrackStore
        private set
    lateinit var recorder: Recorder
        private set

    /** Ruta en grupo: compañeros en el mapa. */
    lateinit var group: GroupManager
        private set
    val offline: OfflineRepository by lazy { OfflineRepository(appContext) }

    private lateinit var alerts: Alerts
    private val scope = MainScope()

    private val _location = MutableStateFlow<Location?>(null)
    val location: StateFlow<Location?> = _location.asStateFlow()

    private val _activeTrack = MutableStateFlow<ActiveTrack?>(null)
    val activeTrack: StateFlow<ActiveTrack?> = _activeTrack.asStateFlow()

    private val _nav = MutableStateFlow<NavState?>(null)
    val nav: StateFlow<NavState?> = _nav.asStateFlow()

    private var follower: TrackFollower? = null
    private val offTrack = OffTrackDetector()

    fun init(context: Context) {
        appContext = context.applicationContext
        prefs = Prefs(appContext)
        tracks = TrackStore(appContext)
        recorder = Recorder(File(appContext.filesDir, "grabacion"))
        alerts = Alerts(appContext)
        group = GroupManager(myId = prefs.riderId)
        restoreActiveTrack()
        prefs.groupCode?.let { group.join(it, prefs.riderName) }
    }

    /** Si hay que seguir recibiendo la posición con la app en segundo plano. */
    val needsLocationInBackground: Boolean
        get() = recorder.state.value.isRecording || _activeTrack.value != null || group.state.value != null

    fun onLocation(location: Location) {
        _location.value = location
        val p = GeoPoint(
            lat = location.latitude,
            lon = location.longitude,
            ele = if (location.hasAltitude()) location.altitude else null,
            timeMillis = location.time,
        )
        recorder.onLocation(
            p,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
            speedMps = if (location.hasSpeed()) location.speed else null,
        )
        sendToGroup(location)
        updateNav(p)
    }

    /** Empieza a seguir un track (en su sentido original). */
    fun follow(file: File?, track: Track) = setActive(file, track, reversed = false)

    fun reverseActiveTrack() {
        val a = _activeTrack.value ?: return
        setActive(a.file, a.track.reversed(), !a.reversed)
    }

    fun stopFollowing() {
        _activeTrack.value = null
        follower = null
        offTrack.reset()
        _nav.value = null
        prefs.activeTrackPath = null
        prefs.activeTrackReversed = false
    }

    /** Entra en un grupo y lo recuerda para la próxima vez. */
    fun joinGroup(code: String, name: String) {
        prefs.groupCode = code
        prefs.riderName = name.trim()
        group.join(code, name)
        _location.value?.let(::sendToGroup)
    }

    fun leaveGroup() {
        prefs.groupCode = null
        group.leave()
    }

    private fun sendToGroup(location: Location) {
        group.updateMyPosition(
            GeoPoint(location.latitude, location.longitude),
            speedKmh = if (location.hasSpeed()) (location.speed * 3.6f).roundToInt() else null,
            bearing = if (location.hasBearing()) location.bearing.roundToInt() else null,
        )
    }

    fun startRecording() = recorder.start()

    /** Para la grabación y la guarda como track. Devuelve null si era demasiado corta. */
    suspend fun stopRecording(): File? {
        val points = recorder.stop()
        if (points.size < 2) return null
        val start = points.first().timeMillis ?: System.currentTimeMillis()
        val name = "Ruta " + SimpleDateFormat("yyyy-MM-dd HH.mm", Locale.forLanguageTag("es-ES")).format(Date(start))
        return tracks.save(Track(name, points))
    }

    fun discardRecording() {
        recorder.stop()
    }

    /** Importa un GPX y lo deja como track activo. */
    suspend fun importAndFollow(resolver: ContentResolver, uri: Uri): TrackStore.Entry {
        val entry = tracks.import(resolver, uri)
        follow(entry.file, tracks.load(entry.file))
        return entry
    }

    private fun setActive(file: File?, orientedTrack: Track, reversed: Boolean) {
        _activeTrack.value = ActiveTrack(file, orientedTrack, reversed)
        follower = TrackFollower(orientedTrack)
        offTrack.reset()
        _nav.value = null
        prefs.activeTrackPath = file?.absolutePath
        prefs.activeTrackReversed = reversed
        _location.value?.let { updateNav(GeoPoint(it.latitude, it.longitude)) }
    }

    private fun updateNav(p: GeoPoint) {
        val f = follower ?: return
        val progress = f.locate(p) ?: return
        when (offTrack.update(progress.offTrackMeters)) {
            OffTrackDetector.Event.LEFT -> alerts.offTrack()
            OffTrackDetector.Event.RETURNED -> alerts.backOnTrack()
            null -> Unit
        }
        _nav.value = NavState(
            lengthMeters = f.track.lengthMeters,
            doneMeters = progress.doneMeters,
            remainingMeters = progress.remainingMeters,
            offTrackMeters = progress.offTrackMeters,
            isOffTrack = offTrack.isOffTrack,
        )
    }

    private fun restoreActiveTrack() {
        val path = prefs.activeTrackPath ?: return
        val reversed = prefs.activeTrackReversed
        scope.launch {
            runCatching { tracks.load(File(path)) }
                .onSuccess { t -> setActive(File(path), if (reversed) t.reversed() else t, reversed) }
                .onFailure { prefs.activeTrackPath = null }
        }
    }
}
