# Fit-Track_Fork

**Fit-Track_Fork** (`io.github.chicotjr5.fittrack.fork`) es una aplicación de seguimiento deportivo para Android 100 % libre, de código abierto y respetuosa con tu privacidad. Permite registrar, visualizar en mapa y analizar tus entrenamientos en exterior e interior — totalmente funcional sin conexión, sin anuncios y sin rastreadores.

> **Atribución al proyecto original (GPLv3):** Fit-Track_Fork es un fork comunitario independiente de [**FitoTrack**](https://codeberg.org/jannis/FitoTrack), creado y mantenido originalmente por **Jannis Scheibe** (`jannis@tadris.de`). Este proyecto no está afiliado ni respaldado por el autor original.

## Novedades en Fit-Track_Fork

Además de todas las funciones principales de FitoTrack, Fit-Track_Fork incorpora:

- **Barra de navegación inferior:** cambio instantáneo con un toque entre **Entrenamientos**, **Mapa global**, **Calendario** y **Estadísticas**.
- **Mapa global multiruta:** visualiza, filtra (por deporte y mes) e inspecciona todas tus rutas GPS simultáneamente sobre un único mapa interactivo de Mapsforge/OpenStreetMap con simplificación Ramer–Douglas–Peucker.
- **Calendario mensual de entrenamientos:** calendario mensual con código de colores y umbrales configurables de duración (corto / medio / largo), totales mensuales y salto directo al mapa o al detalle del entrenamiento.
- **Estadísticas e historial renovados:** tarjetas de resumen mejoradas, selector de Suma/Media y Velocidad/Ritmo, y filtrado ágil por deporte.
- **Interfaz modernizada:** diálogos, selectores de fecha/hora, exportación/compartición de archivos, importación GPX y descarga de mapas actualizados a Material 3 (Jetpack Compose).

## Capturas de pantalla

<table>
  <tr>
    <td align="center">
      <img src="images/Calendario.jpeg" width="260" alt="Calendario mensual de entrenamientos" /><br />
      <strong>Calendario</strong><br />
      Calendario mensual con código de colores según duración y totales del mes.
    </td>
    <td align="center">
      <img src="images/Estadisticas.jpeg" width="260" alt="Estadísticas renovadas" /><br />
      <strong>Estadísticas</strong><br />
      Resumen renovado con tarjetas, gráficas de historial y filtrado por deporte.
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="images/Mapas_General.jpeg" width="260" alt="Mapa global multiruta" /><br />
      <strong>Mapa general</strong><br />
      Vista global multiruta con todos tus recorridos GPS simultáneamente.
    </td>
    <td align="center">
      <img src="images/Mapas_ruta.jpeg" width="260" alt="Mapa con ruta seleccionada" /><br />
      <strong>Mapa con ruta seleccionada</strong><br />
      Inspección detallada de una ruta seleccionada sobre el mapa global.
    </td>
  </tr>
</table>

## Funciones principales

- **Registro de entrenamientos:** corre, monta en bicicleta, haz senderismo y registra decenas de actividades de interior o exterior con avisos por voz, entrenamiento por intervalos, sensores de frecuencia cardíaca Bluetooth LE y mapas offline Mapsforge.
- **100 % local y privada:** cero anuncios, cero telemetría, cero cuentas en la nube. Copias de seguridad automáticas locales e importación/exportación en formato GPX y de copia de seguridad.
- **Software libre y de código abierto:** bajo licencia GNU General Public License v3.0 (GPLv3), utilizando únicamente dependencias FOSS (sin Google Play Services).

## Compilación desde el código fuente

```bash
./gradlew testDebugUnitTest assembleRelease
```

*(Opcional)* Para habilitar la subida directa de trazas GPX a OpenStreetMap en tu propia compilación, registra gratis una aplicación OAuth 2.0 en `https://www.openstreetmap.org/oauth2/applications/new` con Redirect URI `fittrackfork://callback` (permisos `read_gpx` y `write_gpx`) y guarda `OSM_CLIENT_ID` y `OSM_CLIENT_SECRET` en `../keystore/osm.properties` o en `local.properties` (nunca subas secretos a `gradle.properties`).

## Contacto e incidencias

- **Repositorio del fork e incidencias:** [https://github.com/Chicotjr5/fit-track-fork](https://github.com/Chicotjr5/fit-track-fork)
- **Mantenedor del fork:** Chicotjr5 (`marchm3@proton.me`)
- **Proyecto original (Upstream):** [https://codeberg.org/jannis/FitoTrack](https://codeberg.org/jannis/FitoTrack)

## Licencia

- Código original de FitoTrack: Copyright (C) 2019–2026 Jannis Scheibe `<jannis@tadris.de>` y colaboradores.
- Adiciones y modificaciones de Fit-Track_Fork: Copyright (C) 2026 Chicotjr5 `<marchm3@proton.me>`.

Este programa es software libre: puedes redistribuirlo y/o modificarlo bajo los términos de la **GNU General Public License** publicada por la Free Software Foundation, ya sea la versión 3 de la Licencia, o (a tu elección) cualquier versión posterior. Consulta [LICENSE.txt](LICENSE.txt) para más detalles.
