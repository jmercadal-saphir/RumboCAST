package com.jmercadal.rumbo.core.grupo

import com.jmercadal.rumbo.core.GeoPoint

/** Un compañero del grupo tal como lo vemos nosotros. */
data class GroupMember(
    val id: String,
    val name: String,
    val colorIndex: Int,
    val position: GeoPoint?,
    val speedKmh: Int?,
    val bearing: Int?,
    /** Hora de su último mensaje según su reloj: solo sirve para ordenar sus mensajes. */
    val sentAtMillis: Long,
    /** Hora (de nuestro reloj) a la que oímos de él por última vez. */
    val heardAtMillis: Long,
) {
    fun secondsSinceHeard(nowMillis: Long): Long = ((nowMillis - heardAtMillis) / 1000).coerceAtLeast(0)

    /** Hace rato que no manda su posición (sin cobertura, móvil apagado...). */
    fun isStale(nowMillis: Long): Boolean = nowMillis - heardAtMillis > GroupRoster.STALE_AFTER_MS
}

/**
 * Los compañeros de un grupo a partir de los mensajes que llegan. No guarda estado de red:
 * solo decide qué mensaje vale (el más reciente de cada uno) y cuándo alguien se da por perdido.
 * Los mensajes pueden llegar repetidos (se escucha por dos servidores) o desordenados.
 */
class GroupRoster(private val myId: String) {

    private val members = LinkedHashMap<String, GroupMember>()

    /** Aplica un mensaje. Devuelve true si cambia algo de lo que se ve. */
    fun apply(message: GroupMessage, nowMillis: Long): Boolean {
        if (message.senderId == myId) return false
        val known = members[message.senderId]
        if (known != null && message.sentAtMillis <= known.sentAtMillis) return false
        when (message.type) {
            GroupMessage.Type.BYE -> return members.remove(message.senderId) != null
            GroupMessage.Type.HELLO, GroupMessage.Type.POSITION -> {
                val position = if (message.lat != null && message.lon != null) GeoPoint(message.lat, message.lon) else known?.position
                members[message.senderId] = GroupMember(
                    id = message.senderId,
                    name = message.name.ifBlank { "Piloto" },
                    colorIndex = known?.colorIndex ?: pickColor(message.senderId),
                    position = position,
                    speedKmh = if (message.type == GroupMessage.Type.POSITION) message.speedKmh else known?.speedKmh,
                    bearing = if (message.type == GroupMessage.Type.POSITION) message.bearing else known?.bearing,
                    sentAtMillis = message.sentAtMillis,
                    heardAtMillis = nowMillis,
                )
                return true
            }
        }
    }

    /** Quita a quien lleva demasiado sin dar señales. Devuelve true si ha quitado a alguien. */
    fun prune(nowMillis: Long): Boolean = members.values.removeAll { nowMillis - it.heardAtMillis > FORGET_AFTER_MS }

    /**
     * Color para alguien nuevo: el suyo de siempre si está libre y, si no, el siguiente libre,
     * para que no haya dos compañeros del mismo color en el mapa.
     */
    private fun pickColor(id: String): Int {
        val used = members.values.mapTo(HashSet()) { it.colorIndex }
        val preferred = colorFor(id)
        return (0 until COLORS).map { (preferred + it) % COLORS }.firstOrNull { it !in used } ?: preferred
    }

    fun isKnown(id: String): Boolean = members.containsKey(id)

    fun snapshot(): List<GroupMember> = members.values.toList()

    fun clear() = members.clear()

    companion object {
        /** Sin noticias en este tiempo → se pinta en gris como «sin señal». */
        const val STALE_AFTER_MS = 45_000L

        /** Sin noticias en este tiempo → desaparece de la lista. */
        const val FORGET_AFTER_MS = 30 * 60_000L

        /** Número de colores distintos para los compañeros (ver la paleta en la pantalla). */
        const val COLORS = 8

        /** Color preferido de cada miembro (si está libre, el mismo en todos los móviles). */
        fun colorFor(id: String): Int = Math.floorMod(id.hashCode(), COLORS)
    }
}
