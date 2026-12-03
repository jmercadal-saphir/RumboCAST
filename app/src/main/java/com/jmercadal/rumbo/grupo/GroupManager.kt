package com.jmercadal.rumbo.grupo

import com.jmercadal.rumbo.core.Geo
import com.jmercadal.rumbo.core.GeoPoint
import com.jmercadal.rumbo.core.grupo.GroupCipher
import com.jmercadal.rumbo.core.grupo.GroupMember
import com.jmercadal.rumbo.core.grupo.GroupMessage
import com.jmercadal.rumbo.core.grupo.GroupRoster
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** Lo que se ve de un grupo: código, conexión y compañeros. */
data class GroupState(
    val code: String,
    val myId: String,
    val myName: String,
    /** Servidores a los que está conectado ahora (0 = sin conexión). */
    val connectedServers: Int,
    val members: List<GroupMember>,
    /** Momento del último cambio, para que la pantalla refresque «hace X s». */
    val updatedAtMillis: Long,
) {
    val isConnected: Boolean get() = connectedServers > 0
}

/**
 * Un grupo en marcha: se conecta, manda mi posición cada pocos segundos y mantiene la lista
 * de compañeros. Kotlin puro: lo usan la app y el simulador de pruebas.
 *
 * Todo el estado se toca desde un único hilo lógico ([serial]); los avisos de Paho llegan
 * de sus hilos y se pasan a él.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GroupManager(
    private val myId: String,
    private val brokers: List<String> = GroupLink.DEFAULT_BROKERS,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val serial = Dispatchers.Default.limitedParallelism(1)
    private var scope: CoroutineScope? = null
    private var link: GroupLink? = null
    private var cipher: GroupCipher? = null
    private var roster = GroupRoster(myId)

    private var myName = ""
    private var myPosition: GeoPoint? = null
    private var mySpeedKmh: Int? = null
    private var myBearing: Int? = null
    private var lastSentAt = 0L
    private var lastSentPosition: GeoPoint? = null
    private var replyJob: Job? = null

    private val _state = MutableStateFlow<GroupState?>(null)
    val state: StateFlow<GroupState?> = _state.asStateFlow()

    /** Entra en un grupo (si ya estaba en otro, sale primero). */
    fun join(code: String, name: String) {
        leave(sayBye = true)
        myName = name.trim().take(GroupMessage.MAX_NAME).ifEmpty { "Piloto" }
        roster = GroupRoster(myId)
        _state.value = GroupState(code, myId, myName, 0, emptyList(), clock())
        val s = CoroutineScope(SupervisorJob() + serial).also { scope = it }
        s.launch {
            // La clave tarda unos cientos de ms en sacarse: fuera del hilo principal.
            val c = withContext(Dispatchers.Default) { GroupCipher(code) }
            cipher = c
            val l = GroupLink(
                scope = CoroutineScope(s.coroutineContext + Dispatchers.IO),
                topic = c.topic,
                brokers = brokers,
                onMessage = { bytes -> s.launch { onBytes(bytes) } },
                onConnectedCount = { n -> s.launch { onConnectedCount(n) } },
            )
            link = l
            l.start()
            tick()
        }
    }

    /** Sale del grupo. Avisa a los demás para que desaparezca de su lista enseguida. */
    fun leave(sayBye: Boolean = true) {
        val l = link
        val c = cipher
        if (sayBye && l != null && c != null) {
            runCatching { l.publish(c.encrypt(message(GroupMessage.Type.BYE).encode().toByteArray())) }
        }
        scope?.cancel()
        scope = null
        // Desconectar puede tardar un momento: en otro hilo, para no bloquear la pantalla.
        l?.let { Thread { it.stop() }.start() }
        link = null
        cipher = null
        _state.value = null
    }

    fun rename(name: String) {
        val s = scope ?: return
        s.launch {
            myName = name.trim().take(GroupMessage.MAX_NAME).ifEmpty { "Piloto" }
            publishPosition(force = true)
            publishState()
        }
    }

    /** Mi posición, desde el GPS (o desde el simulador). */
    fun updateMyPosition(point: GeoPoint, speedKmh: Int?, bearing: Int?) {
        val s = scope ?: return
        s.launch {
            val first = myPosition == null
            myPosition = point
            mySpeedKmh = speedKmh
            myBearing = bearing
            if (first) publishPosition(force = true)
        }
    }

    private suspend fun tick() {
        val s = scope ?: return
        while (s.isActive) {
            publishPosition(force = false)
            roster.prune(clock())
            publishState()
            delay(1_000)
        }
    }

    private fun onConnectedCount(n: Int) {
        val before = _state.value?.connectedServers ?: 0
        publishState(connected = n)
        if (n > before) {
            // Recién conectado: me presento y pido a los demás su posición.
            send(message(GroupMessage.Type.HELLO))
            publishPosition(force = true)
        }
    }

    private fun onBytes(bytes: ByteArray) {
        val c = cipher ?: return
        val text = c.decrypt(bytes)?.toString(Charsets.UTF_8) ?: return
        val msg = GroupMessage.decode(text) ?: return
        if (msg.senderId == myId) return
        val isNew = !roster.isKnown(msg.senderId)
        if (roster.apply(msg, clock())) publishState()
        if (msg.type == GroupMessage.Type.HELLO || (isNew && msg.type == GroupMessage.Type.POSITION)) replySoon()
    }

    /** Alguien acaba de entrar: le mando mi posición ya (con un pequeño margen para no ir todos a la vez). */
    private fun replySoon() {
        if (replyJob?.isActive == true) return
        replyJob = scope?.launch {
            delay(Random.nextLong(200, 1_200))
            publishPosition(force = true)
        }
    }

    private fun publishPosition(force: Boolean) {
        val p = myPosition ?: return
        val now = clock()
        val since = now - lastSentAt
        val moved = lastSentPosition?.let { Geo.distance(it, p) } ?: Double.MAX_VALUE
        val due = force || since >= HEARTBEAT_MS || (since >= MOVING_INTERVAL_MS && moved >= MIN_MOVE_M)
        if (!due) return
        if (send(message(GroupMessage.Type.POSITION))) {
            lastSentAt = now
            lastSentPosition = p
        }
    }

    private fun send(msg: GroupMessage): Boolean {
        val l = link ?: return false
        val c = cipher ?: return false
        if ((_state.value?.connectedServers ?: 0) == 0) return false
        l.publish(c.encrypt(msg.encode().toByteArray()))
        return true
    }

    private fun message(type: GroupMessage.Type): GroupMessage {
        val p = myPosition.takeIf { type == GroupMessage.Type.POSITION }
        return GroupMessage(
            type = type,
            senderId = myId,
            name = myName,
            lat = p?.lat,
            lon = p?.lon,
            speedKmh = mySpeedKmh.takeIf { p != null },
            bearing = myBearing.takeIf { p != null },
            sentAtMillis = clock(),
        )
    }

    private fun publishState(connected: Int? = null) {
        val current = _state.value ?: return
        _state.value = current.copy(
            myName = myName,
            connectedServers = connected ?: current.connectedServers,
            members = roster.snapshot(),
            updatedAtMillis = clock(),
        )
    }

    private companion object {
        /** En marcha: como mucho un mensaje cada 4 s, si me he movido al menos 15 m. */
        const val MOVING_INTERVAL_MS = 4_000L
        const val MIN_MOVE_M = 15.0

        /** Parado: un mensaje cada 20 s para seguir apareciendo como conectado. */
        const val HEARTBEAT_MS = 20_000L
    }
}
