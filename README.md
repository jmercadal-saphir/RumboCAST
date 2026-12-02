# RumboCAST

App Android de **navegación trail / enduro con tracks GPX**: mapa topográfico del IGN, seguir un track con aviso si te sales, mapas sin conexión y grabación de la ruta.

Solo Android. Se instala una vez y funciona para siempre: no caduca como las apps de iPhone instaladas sin App Store.

## Qué hace (v0.1)

| Función | Detalle |
|---|---|
| Mapa | Topográfico IGN (MTN25/50), Callejero IGN, Ortofoto PNOA y OpenTopoMap. Tu posición con flecha de rumbo; modo *centrado norte arriba* o *girando con la marcha*. |
| Tracks GPX | Importar desde la app, o abrir un `.gpx` desde el gestor de archivos, WhatsApp o el correo. Lista con distancia y desnivel; compartir y borrar. |
| Navegación | Seguir un track (o al revés): distancia hecha y restante, barra de progreso, **aviso con vibración y pitido al salirte** (> 60 m) y al volver. Pantalla siempre encendida. |
| Mapas offline | Descargar el **pasillo alrededor del track** (1–10 km de ancho) o la zona visible, eligiendo capa IGN y detalle. Calcula antes cuántas teselas y MB son. |
| Grabar ruta | Graba en segundo plano (con pantalla apagada) y guarda como GPX en Tracks. Si Android cierra la app, la grabación se recupera. |

## Instalar en el móvil

1. Descarga `RumboCAST-x.y.z.apk` de [Releases](https://github.com/jmercadal-saphir/RumboCAST/releases) (o del último build en *Actions → Android → Artifacts*).
2. Ábrelo en el móvil. Si Android avisa de *orígenes desconocidos*, permite instalar desde esa app (Chrome, Archivos…).
3. Al abrir RumboCAST, concede **Ubicación** y **Notificaciones**.

Las actualizaciones se instalan encima sin perder tracks ni mapas, **siempre que estén firmadas con la misma clave** (ver [docs/firma.md](docs/firma.md)).

## Compilar

Requisitos: JDK 17 y Android SDK 35 (`ANDROID_HOME` o `local.properties`).

```powershell
.\gradlew testDebugUnitTest      # tests
.\gradlew installDebug           # instalar la versión de pruebas en el móvil conectado por USB
.\gradlew assembleRelease        # APK firmada en app\build\outputs\apk\release\
```

La versión de pruebas (`debug`) se llama *RumboCAST* igualmente pero se instala aparte (`com.jmercadal.rumbocast.debug`), así que puede convivir con la buena.

**Publicar una versión:** subir una etiqueta `vX.Y.Z` (p. ej. `git tag v0.2.0 && git push origin v0.2.0`). GitHub Actions pasa los tests, compila, firma y crea la Release con la APK.

## Estructura

```
app/src/main/java/com/jmercadal/rumbo/
├── core/      ← geometría, Track, seguimiento de track, formatos (Kotlin puro, con tests)
├── gpx/       ← leer y escribir GPX 1.0 / 1.1
├── data/      ← tracks guardados en el móvil y ajustes
├── ride/      ← estado de la ruta, servicio de GPS en segundo plano, grabación, avisos
├── map/       ← pantalla del mapa (MapLibre), capas y dibujo del track
├── offline/   ← descargas de mapas y cálculo de teselas
├── tracks/    ← pantalla de tracks
└── ui/        ← tema y navegación entre pestañas
app/src/main/assets/styles/   ← estilos de mapa (una fuente ráster cada uno)
app/src/test/                 ← tests de la lógica (JUnit)
```

Tecnología: Kotlin, Jetpack Compose (Material 3), [MapLibre Native](https://maplibre.org/) para el mapa y los mapas offline, y Fused Location Provider de Google Play Services para el GPS.

## Mapas y licencias

| Capa | Fuente | Offline |
|---|---|---|
| Topográfico IGN | WMTS `mapa-raster`, capa MTN — © IGN, CC BY 4.0 | Sí |
| Callejero IGN | WMTS `ign-base` — © IGN, CC BY 4.0 | Sí |
| Ortofoto PNOA | WMTS `pnoa-ma` — © IGN, CC BY 4.0 | Sí |
| OpenTopoMap | `tile.opentopomap.org` — CC-BY-SA, datos © OpenStreetMap | **No**: su política prohíbe descargas masivas |

Las capas del IGN solo cubren España.

## Pendiente

- Enlace con la pantalla TFT de la moto.
- Perfil de altitud del track.
- Waypoints con nombre en el mapa.
- Avisos por voz.

## Origen

Proyecto escrito desde cero (diciembre 2026). No contiene código, recursos ni nombres de EnduLink / motillOS, cuya licencia no permite reutilizarlos.
