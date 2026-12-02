# Clave de firma

Android solo instala una actualización encima de la app si está firmada con **la misma clave** que la versión instalada. Si se pierde la clave, la única salida es desinstalar RumboCAST (perdiendo tracks y mapas descargados) e instalar la nueva.

## Dónde está

En el PC donde se creó, fuera del repositorio:

```
C:\Users\jmercadal\.rumbo\
├── rumbo-release.jks              ← la clave
├── keystore.properties            ← ruta y contraseñas
└── rumbo-release.jks.base64.txt   ← la clave en texto, para el secreto de GitHub
```

`keystore.properties` está copiado también en la raíz del proyecto (ignorado por git) para que `.\gradlew assembleRelease` firme en local.

**Haz una copia de seguridad** de la carpeta `.rumbo` en un sitio privado (un USB, un gestor de contraseñas o tu nube personal). Nunca la subas al repositorio.

## Firmar en GitHub Actions

En el repositorio: *Settings → Secrets and variables → Actions → New repository secret*. Crea estos cuatro:

| Secreto | Valor |
|---|---|
| `RUMBO_KEYSTORE_BASE64` | Todo el contenido de `rumbo-release.jks.base64.txt` |
| `RUMBO_KEYSTORE_PASSWORD` | `storePassword` de `keystore.properties` |
| `RUMBO_KEY_ALIAS` | `rumbo` |
| `RUMBO_KEY_PASSWORD` | `keyPassword` de `keystore.properties` |

Sin ellos, Actions compila y pasa los tests igualmente, pero la APK sale sin firmar (no se puede instalar) y no se crea la Release.
