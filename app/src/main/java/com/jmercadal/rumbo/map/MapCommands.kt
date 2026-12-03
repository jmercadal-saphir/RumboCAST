package com.jmercadal.rumbo.map

import com.jmercadal.rumbo.core.GeoPoint
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Órdenes para mover el mapa desde otras pantallas (p. ej. «ver a este compañero»). */
object MapCommands {

    sealed interface Command {
        /** Llevar el mapa a un punto (deja de seguir tu posición). */
        data class FocusOn(val point: GeoPoint) : Command

        /** Encuadrar todos estos puntos. */
        data class ShowAll(val points: List<GeoPoint>) : Command
    }

    private val _commands = MutableSharedFlow<Command>(extraBufferCapacity = 4)
    val commands: SharedFlow<Command> = _commands.asSharedFlow()

    fun send(command: Command) {
        _commands.tryEmit(command)
    }
}
