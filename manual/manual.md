# Antes de empezar

**RumboCAST** es una app de Android para rodar por pistas y caminos siguiendo un track GPX. Te enseña el mapa topográfico del IGN con tu posición, te avisa si te sales del track, guarda mapas para cuando no hay cobertura, graba tu ruta y, si vas en grupo, te deja ver dónde está cada compañero.

## Qué necesitas

- Un móvil **Android 8 o más nuevo** con GPS.
- **Datos** para ver el mapa, salvo en las zonas que hayas descargado antes (capítulo *Mapas offline*).
- Para la ruta en grupo, que **todos** tengan RumboCAST y datos.

## Instalar la app

1. Descarga el archivo `RumboCAST-x.y.z.apk` en el móvil.
2. Ábrelo. Si Android avisa de que la app viene de una fuente desconocida, permite instalar desde esa app (Chrome, Archivos…).
3. Las versiones nuevas se instalan encima de la anterior y conservan tus tracks y mapas.

## Los permisos

La primera vez que abres la app te pide dos permisos:

- **Ubicación**: elige **Mientras la app está en uso**. Sin este permiso no hay posición ni navegación.
- **Notificaciones**: para la notificación que se ve mientras navegas, grabas o vas en grupo. Esa notificación es la que deja que la app siga funcionando con la pantalla apagada.

![Permiso de ubicación: elige «Mientras la app está en uso».](shots/01-permiso.jpg)

> [!NOTE]
> Las capturas de este manual están hechas en un emulador, con una posición GPS simulada cerca de Sant Cugat del Vallès y un track de ejemplo por Collserola. Los compañeros del grupo también son simulados.

## Las cuatro pestañas

Abajo tienes siempre cuatro pestañas:

| Pestaña | Para qué sirve |
|---|---|
| **Mapa** | Tu posición, el track que sigues, tu grabación y tus compañeros. |
| **Tracks** | Tus tracks GPX: importarlos, seguirlos, compartirlos y borrarlos. |
| **Grupo** | Crear un grupo o unirte a uno para veros en el mapa. |
| **Offline** | Descargar mapas para usarlos sin cobertura. |

Puedes cambiar de pestaña cuando quieras: lo que está en marcha (navegación, grabación, grupo) sigue funcionando.

# El mapa

## Lo que ves

Tu posición es la **flecha azul** en un círculo blanco. La flecha apunta hacia donde te mueves.

Abajo hay un panel con tres datos: tu **velocidad** (km/h), tu **altitud** y la **precisión del GPS** (± metros). Debajo está el botón **Grabar ruta** (capítulo *Grabar una ruta*).

![El mapa con tu posición y el panel de datos.](shots/02-mapa.jpg)

Los botones redondos de la derecha:

- **Capas**: cambia el tipo de mapa.
- **Ver el track entero** (solo si sigues un track): encuadra el track completo.
- **Ver a todo el grupo** (solo si estás en un grupo): encuadra a todos tus compañeros y a ti.
- **Orientación**: alterna entre **norte arriba** (flecha hacia arriba) y **girando con la marcha** (el mapa gira para que lo que tienes delante quede arriba).

Para mover el mapa, arrástralo con un dedo. Para acercar o alejar, pellizca con dos dedos.

## Cambiar de capa

Pulsa **Capas** y elige el mapa:

| Capa | Qué es | Sin conexión |
|---|---|---|
| **Topográfico IGN** | Mapa MTN25/50: pistas, curvas de nivel, fuentes. El más útil para rodar. | Sí |
| **Callejero IGN** | Carreteras y pueblos, muy nítido. | Sí |
| **Ortofoto PNOA** | Foto aérea. | Sí |
| **OpenTopoMap** | Topográfico de todo el mundo. | **No**, solo con datos |

Las capas del IGN cubren solo España. Fuera de España, usa OpenTopoMap.

## Centrar el mapa

Funciona como en Google Maps. Mientras el mapa **te sigue**, tu flecha se queda en el centro. Si mueves el mapa con el dedo, deja de seguirte y aparece el botón naranja **Centrar**. Púlsalo para volver a tu posición.

![Capas del mapa.](shots/03-capas.jpg)

![Has movido el mapa: aparece «Centrar».](shots/04-centrar.jpg)

> [!TIP]
> Si estás siguiendo un track y no tocas el mapa durante **15 segundos**, vuelve a centrarse solo. Pasa lo mismo después de pulsar **Ver el track entero** o **Ver a todo el grupo**: echas un vistazo y, si no haces nada, el mapa vuelve a seguirte.

## El móvil en horizontal

La app funciona también con el móvil en horizontal, por ejemplo en un soporte de manillar apaisado. El mapa se queda donde estaba al girarlo.

# Tracks

Un **track** es el recorrido que quieres seguir, en un archivo **GPX**. Te lo puede pasar un compañero o lo puedes sacar de páginas como Wikiloc. Las rutas que grabas con la app también se guardan aquí.

## Importar un track

1. Ve a la pestaña **Tracks** y pulsa **Importar GPX**.
2. Elige el archivo `.gpx` en el selector de Android.

![Tracks sin ningún track todavía.](shots/05-tracks-vacio.jpg)

![Elige el archivo GPX.](shots/06-importar.jpg)

También puedes abrir un `.gpx` **directamente desde WhatsApp, el correo o el gestor de archivos**: tócalo, elige **RumboCAST** y se guarda en Tracks.

Cada track muestra su nombre, la **distancia**, el **desnivel positivo** y la fecha.

![El track importado, listo para seguirlo.](shots/07-track-cargado.jpg)

## Compartir y borrar

- **Compartir** (icono de los tres puntos unidos): manda el GPX por WhatsApp, correo, etc.
- **Borrar** (papelera): pide confirmación y borra el GPX de la app. No se puede deshacer.

Si borras el track que estás siguiendo, la navegación se para.

# Seguir un track

## Empezar

En **Tracks**, pulsa **Seguir** en el track que quieras. La app te lleva al mapa y te enseña el track entero:

- La línea **rosa** es el track.
- El punto **verde** es la salida y el **rojo**, la llegada.
- Los puntos **amarillos** son los puntos de paso (waypoints) del GPX, si los trae: una fuente, un cruce, un mirador…

A los 15 segundos, si no tocas nada, el mapa se centra en ti y te sigue.

![Al pulsar Seguir: el track entero.](shots/08-seguir.jpg)

![A los pocos segundos el mapa te sigue.](shots/09-siguiendo.jpg)

Mientras sigues un track, el panel cambia y te enseña:

- **Faltan**: lo que te queda hasta el final.
- **Hecho**: lo que llevas recorrido.
- **km/h**: tu velocidad.
- La **barra naranja**: lo que llevas del total.

La pantalla se queda **siempre encendida** mientras sigues un track.

## Si te sales del track

Si te alejas más de **60 metros** del track, el móvil **vibra y pita**, y en el panel aparece en rojo **FUERA DEL TRACK** con la distancia hasta él. Cuando vuelves (a menos de 35 m), te avisa otra vez y el mensaje desaparece.

![Te has salido: «FUERA DEL TRACK · a 304 m».](shots/10-fuera-de-ruta.jpg)

> [!NOTE]
> La app espera a tener varias lecturas seguidas antes de avisar, para que un salto puntual del GPS no te dé una falsa alarma.

## Hacerlo al revés o dejar de seguirlo

En **Tracks**, arriba, verás el track que sigues con dos botones:

- **Invertir sentido**: para hacer el track del final al principio.
- **Dejar de seguir**: termina la navegación.

# Grabar una ruta

## Empezar a grabar

En el mapa, pulsa **Grabar ruta**. La línea **cian** es lo que vas grabando. En el panel ves la distancia grabada y el tiempo, y el botón **Parar**.

Puedes grabar a la vez que sigues un track.

![Grabando mientras sigues un track.](shots/11-grabando.jpg)

La grabación sigue aunque apagues la pantalla o cambies de app. Si Android cierra RumboCAST por falta de memoria, al volver a abrirla la grabación sigue donde estaba.

## Terminar

Pulsa **Parar**. La app te pregunta qué hacer:

- **Guardar**: se guarda como GPX en **Tracks**, con la fecha y la hora como nombre.
- **Descartar**: la borra.
- **Seguir grabando**: vuelve atrás sin parar.

![¿Terminar la grabación?](shots/12-terminar.jpg)

![La ruta guardada en Tracks.](shots/13-tracks-guardado.jpg)

# Mapas offline

En el monte la cobertura falla. Descarga el mapa **antes de salir**, con Wi-Fi, y lo tendrás aunque no haya datos.

## Hacer una descarga

En la pestaña **Offline**, en **Nueva descarga**:

1. **Qué zona**:
   - **Alrededor del track**: un pasillo a lo largo del track que sigues. Elige el **ancho del pasillo** (1, 2, 5 o 10 km). Para usar esta opción, primero pulsa **Seguir** en el track.
   - **Lo que se ve en el mapa**: justo lo que tienes en la pantalla del mapa. Encuádralo antes.
2. **Capa**: Topográfico IGN, Callejero IGN u Ortofoto PNOA. OpenTopoMap no se puede descargar: su licencia no lo permite.
3. **Detalle máximo**: hasta qué zoom. **Pistas (15)** basta para ver caminos; **Máximo (16)** pesa unas cuatro veces más.
4. **Nombre**: opcional.
5. Mira la estimación (**teselas** y **MB**) y pulsa **Descargar**.

![Nueva descarga alrededor del track.](shots/14-offline.jpg)

![La descarga terminada, en «Descargados».](shots/15-descargado.jpg)

En **Descargados** ves cada zona con su capa, su estado y lo que ocupa. Mientras baja puedes **pausarla** y **reanudarla**. La papelera la borra.

> [!TIP]
> Si la estimación es muy grande, la app te recomienda Wi-Fi. Si es demasiado grande no te deja descargar: acerca el mapa, estrecha el pasillo o baja el detalle.

> [!IMPORTANT]
> Los mapas descargados solo se usan si en el mapa tienes puesta **la misma capa** que descargaste.

# Ruta en grupo

Con un grupo veis en el mapa dónde está cada uno, con su color y su nombre. Si alguien se queda sin cobertura, sale en **gris** en el último sitio donde se le vio.

## Crear un grupo

Lo hace uno solo; los demás se unen.

1. Ve a la pestaña **Grupo**.
2. Escribe **Tu nombre**: es el que verán los demás.
3. Pulsa **Crear grupo**.

La app te da un **código** de 8 letras y números (por ejemplo **4XTQ-UJN7**) y un **QR**. Pásalo a los demás: que escaneen el QR con su app o pulsa **Compartir** para mandarles el código por WhatsApp.

![Pantalla de Grupo: crear o unirte.](shots/23-unirme.jpg)

![Grupo creado: código, QR y Compartir.](shots/16-grupo-creado.jpg)

## Unirte a un grupo

1. En **Grupo**, escribe **Tu nombre**.
2. Escribe el **Código del grupo** (da igual con guion o sin él, en mayúsculas o minúsculas) y pulsa **Unirme**.
3. O pulsa **Escanear QR** y apunta al QR del móvil de quien creó el grupo.

> [!NOTE]
> La primera vez que pulsas **Escanear QR**, Android puede necesitar unos segundos para preparar el lector. Si no lo consigue (por ejemplo, sin datos), escribe el código a mano.

## Ver a tus compañeros

Arriba a la derecha, **Conectado** en verde indica que la app está conectada y enviando tu posición.

En **En el grupo** sale la lista de todos. De cada compañero ves la **distancia** a ti, su **velocidad** y **hace cuánto** llegó su última posición. El icono del mapa de cada fila te lleva a él en el mapa. **Ver a todos en el mapa** os encuadra a todos.

![La lista del grupo con cinco compañeros.](shots/17-grupo-miembros.jpg)

![Todos en el mapa, cada uno con su color y su nombre.](shots/18-grupo-mapa.jpg)

Cada compañero tiene **un color distinto** (hasta ocho) y su inicial. Tu posición sigue siendo la flecha azul. En el mapa, el botón **Ver a todo el grupo** también os encuadra a todos.

## Quien se queda sin señal

Si de un compañero no llega nada en **45 segundos** (se ha quedado sin cobertura, se le ha apagado el móvil…), pasa a **gris** con **sin señal**, en el último sitio donde se le vio. En la lista pone **Sin señal · visto por última vez hace…** y baja al final.

![En la lista: «Sin señal · visto por última vez hace 1 min».](shots/19-grupo-sin-senal.jpg)

![En el mapa: Jordi en gris donde se le vio.](shots/20-mapa-sin-senal.jpg)

Cuando vuelve a tener cobertura, recupera su color. Si pasan **30 minutos** sin noticias suyas, desaparece de la lista.

## Salir del grupo

Al final de la pantalla **Grupo**, pulsa **Salir del grupo** y confirma. Los demás dejan de verte en el momento. Puedes volver a entrar con el mismo código.

![¿Salir del grupo?](shots/22-salir.jpg)

Si cierras la app sin salir del grupo, al volver a abrirla vuelves a entrar sola en el mismo grupo.

## Privacidad

- Tu posición viaja **cifrada**. La clave sale del código del grupo, así que **solo la puede leer quien tiene el código**.
- La app usa dos servidores públicos a la vez para que la conexión sea más fiable. Esos servidores solo ven datos cifrados.
- No hay cuentas ni registro: solo el nombre que tú escribes.
- Comparte el código solo con tu grupo.

# Mientras ruedas

## La notificación

Mientras sigues un track, grabas o vas en grupo, verás una notificación de RumboCAST con un resumen: lo que **falta** del track (o **Fuera del track**), lo que llevas **grabado** y cuántos **compañeros** hay en el grupo, con cuántos se han quedado **sin señal**. Tócala para volver a la app.

![La notificación: falta, grupo y quién se ha quedado sin señal.](shots/21-notificacion.jpg)

Esa notificación es la que permite que la app siga funcionando con la pantalla apagada. No la quites de los ajustes de Android.

## Batería

El GPS gasta batería. En rutas largas:

- Lleva el móvil **cargando** en la moto si puedes.
- Descarga los mapas antes: bajar mapa con datos gasta más.
- Si solo quieres grabar, puedes apagar la pantalla: la grabación sigue.

# Problemas frecuentes

| Qué pasa | Qué hacer |
|---|---|
| No sale mi posición. | Comprueba que la ubicación del móvil está activada y que RumboCAST tiene permiso de **Ubicación**. Al aire libre el GPS tarda unos segundos en fijar. |
| El mapa sale en blanco. | No hay datos y esa zona no está descargada, o la capa elegida no es la que descargaste. Fuera de España, usa OpenTopoMap (necesita datos). |
| El mapa no me sigue. | Has movido el mapa: pulsa **Centrar**. |
| No puedo elegir **Alrededor del track** en Offline. | Primero pulsa **Seguir** en un track de la pestaña Tracks. |
| La grabación se para al apagar la pantalla. | Algunos móviles cierran las apps para ahorrar batería. En los ajustes de Android, busca RumboCAST → Batería y elige **Sin restricciones**. |
| En el grupo pone **Conectando…** todo el rato. | No tienes datos o la red bloquea la conexión (algunas Wi-Fi públicas). Prueba con datos móviles. |
| No veo a un compañero. | Comprobad que tenéis **el mismo código** y que los dos estáis **Conectado**. |
| **Escanear QR** no funciona. | Escribe el código a mano en **Código del grupo**. |
