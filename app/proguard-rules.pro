# Reglas de R8 para la build release.
# MapLibre y Play Services traen sus propias reglas (consumer rules); aquí solo lo específico de Rumbo.

# Paho MQTT (grupos): carga el módulo de red con ServiceLoader y el registro con Class.forName.
-keep class org.eclipse.paho.client.mqttv3.** { *; }
-dontwarn org.eclipse.paho.client.mqttv3.**
