# RumboCAST — notas para trabajar en el proyecto

- App Android nativa (Kotlin + Jetpack Compose + MapLibre). Solo Android, sin iOS.
- Todo en español: textos de la app, comentarios, commits, README.
- **Código propio desde cero.** No copiar, traducir ni adaptar código, recursos o nombres de EnduLink / motillOS (licencia propietaria de otra persona). Si hace falta una función que tenía EnduLink, se diseña de nuevo.

## Comandos (PowerShell, desde la raíz)

```powershell
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\jdk-17.0.21.1+2"   # si no está en el entorno
.\gradlew testDebugUnitTest
.\gradlew installDebug          # móvil por USB con depuración activada
.\gradlew assembleRelease       # firma con keystore.properties
```

## Arquitectura

- `core/` y `gpx/` son Kotlin puro: sin `android.*`, con tests en `app/src/test`. La lógica nueva va aquí siempre que se pueda.
- `RideSession` (objeto) es la única fuente de verdad del estado de la ruta; `RideService` le pasa las posiciones del GPS; las pantallas observan sus `StateFlow`.
- El mapa (`MapScreen`) está siempre compuesto debajo de las otras pestañas para no perder la cámara.
- Capas de mapa: `MapLayer` + `assets/styles/*.json`. Solo se permite offline en capas cuya licencia lo admita (IGN sí, OpenTopoMap/OSM no).

## Firma

La clave está fuera del repo (`%USERPROFILE%\.rumbo\`, ver `docs/firma.md`). Nunca añadir `.jks`, `keystore.properties` ni contraseñas al repositorio.
