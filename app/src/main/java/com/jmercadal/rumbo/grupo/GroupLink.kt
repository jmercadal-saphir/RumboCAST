package com.jmercadal.rumbo.grupo

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.security.SecureRandom

/**
 * Conexión de un grupo con los servidores MQTT públicos. Se conecta a **todos** a la vez:
 * se publica en todos y se escucha de todos, así que si uno se cae el grupo sigue funcionando
 * por el otro (los mensajes repetidos los descarta [com.jmercadal.rumbo.core.grupo.GroupRoster]).
 *
 * Los servidores solo ven bytes cifrados en un canal con nombre de resumen SHA-256.
 * Kotlin puro (sin Android): lo usa también el simulador de pruebas.
 */
class GroupLink(
    private val scope: CoroutineScope,
    private val topic: String,
    private val brokers: List<String> = DEFAULT_BROKERS,
    private val onMessage: (ByteArray) -> Unit,
    private val onConnectedCount: (Int) -> Unit,
) {
    private val clients = mutableListOf<MqttAsyncClient>()
    private val connected = mutableSetOf<String>()
    private val retries = mutableListOf<Job>()
    @Volatile private var stopped = false

    fun start() {
        brokers.forEach { uri ->
            val client = MqttAsyncClient(uri, newClientId(), MemoryPersistence())
            client.setCallback(object : MqttCallbackExtended {
                override fun connectComplete(reconnect: Boolean, serverURI: String) {
                    runCatching { client.subscribe(topic, 0) }
                    setConnected(uri, true)
                }

                override fun connectionLost(cause: Throwable?) = setConnected(uri, false)

                override fun messageArrived(topic: String, message: MqttMessage) = onMessage(message.payload)

                override fun deliveryComplete(token: org.eclipse.paho.client.mqttv3.IMqttDeliveryToken?) = Unit
            })
            clients += client
            retries += scope.launch { connectUntilDone(client) }
        }
    }

    /** Manda a todos los servidores conectados. Sin conexión, el mensaje se pierde (el siguiente ya irá). */
    fun publish(payload: ByteArray) {
        clients.forEach { c ->
            if (c.isConnected) runCatching { c.publish(topic, payload, 0, false) }
        }
    }

    fun stop() {
        stopped = true
        retries.forEach { it.cancel() }
        clients.forEach { c ->
            runCatching { if (c.isConnected) c.disconnect(500).waitForCompletion(1_000) }
            runCatching { c.close(true) }
        }
        clients.clear()
        synchronized(connected) { connected.clear() }
        onConnectedCount(0)
    }

    /**
     * Paho reconecta solo una vez que la primera conexión ha ido bien; hasta entonces
     * (sin cobertura al entrar en el grupo, servidor caído...) se reintenta aquí, cada vez más espaciado.
     */
    private suspend fun connectUntilDone(client: MqttAsyncClient) {
        var wait = 2_000L
        while (scope.isActive && !stopped) {
            val ok = runCatching { client.connect(options(), null, NoopListener).waitForCompletion(CONNECT_TIMEOUT_MS) }.isSuccess
            if (ok && client.isConnected) return
            delay(wait)
            wait = (wait * 2).coerceAtMost(60_000L)
        }
    }

    private fun options() = MqttConnectOptions().apply {
        isCleanSession = true
        isAutomaticReconnect = true
        maxReconnectDelay = 30_000
        keepAliveInterval = 30
        connectionTimeout = 10
    }

    private fun setConnected(uri: String, value: Boolean) {
        val n = synchronized(connected) {
            if (value) connected += uri else connected -= uri
            connected.size
        }
        if (!stopped) onConnectedCount(n)
    }

    private object NoopListener : IMqttActionListener {
        override fun onSuccess(asyncActionToken: IMqttToken?) = Unit
        override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) = Unit
    }

    companion object {
        /** Servidores MQTT públicos y gratuitos, por TLS. */
        val DEFAULT_BROKERS = listOf(
            "ssl://broker.hivemq.com:8883",
            "ssl://broker.emqx.io:8883",
        )

        private const val CONNECT_TIMEOUT_MS = 15_000L
        private val random = SecureRandom()

        /** Identificador de conexión aleatorio (≤ 23 caracteres, como pide MQTT 3.1). */
        private fun newClientId(): String = "rc" + ByteArray(8).also(random::nextBytes).joinToString("") { "%02x".format(it) }
    }
}
