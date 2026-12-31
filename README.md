# Take Your Pill

Aplicación Android nativa (**Kotlin + Jetpack Compose + Material 3**) para el seguimiento diario de medicación, con diseño **«Calma Botánica · Accesible»** y **privacidad local** (todos tus tratamientos, horarios, tomas e imágenes se guardan exclusivamente en el dispositivo; sin cuentas, sin nube, sin permiso de ubicación y sin sensor de luz ambiente).

## Características implementadas (`v1.3.0`)
- **Hoy**: vista **Esfera** (anillo animado de 8 segmentos en `Canvas` con dial cerámico `234 dp`, foto local del medicamento cuando está disponible y halo nocturno suave) y **Línea Temporal**, con confirmación rápida, píldoras táctiles `Posponer 15 min` y `Omitir`, tarjeta `Siguiente`/`Mañana` y banner compacto de alertas *warning* tras 15 min.
- **Botiquín + CIMA (AEMPS) + Escáner de envases**:
  - **N tomas al día por medicamento** con ruleta de cuartos de hora (`00–23` / `00, 15, 30, 45`), `+ Añadir hora`, atajos `Cada 12 h` y `Cada 8 h`, y reconciliación segura de horarios al editar.
  - **Dosis estructurada** (`Cantidad *` + desplegable `Unidad *`: `mg`, `g`, `ml`, `mcg`, `UI`, `comprimido`, `cápsula`, `sobre`, `gotas`, `pulsaciones`) y metadatos **Principio activo**, **Laboratorio**, **Formato** y **Código Nacional** (`Room v3` con migraciones `1 → 2 → 3`).
  - **Escáner de códigos de barras farmacéuticos españoles** (`CameraX` + `ML Kit Barcode Scanning` on-device) compatible con **EAN-13 (`847000...`)** y **GS1 DataMatrix 2D (NTIN y AI `712`)**, además de búsqueda manual en **CIMA (AEMPS)** por nombre o Código Nacional.
  - **Selector de miniaturas CIMA**: muestra todas las imágenes oficiales del medicamento (**«Caja»** preseleccionada por defecto si existe, **«Pastilla»**, etc.), además de **«Foto propia»** (galería) y **«Sin foto»**. Solo la foto elegida se guarda localmente en `filesDir/med_images/` para uso 100% offline.
  - Borrado seguro con **pop-up de confirmación** (`Sí` / `No`) + **Deshacer**, preservando el historial (`ON DELETE SET NULL`).
- **Historial**: calendario mensual (lunes a domingo) con indicadores de estado, revisión secuencial de alertas (*«La tomé»* como registro tardío / *«Ignorar alerta»*), borrado de registros erróneos mediante gesto **deslizar a la izquierda** (botón rojo **Borrar** + **pop-up de confirmación** + **Deshacer**) y sin bloque de backups.
- **Ajustes** (3 grupos):
  1. **Apariencia y tema**: `Automático` por franja horaria, `Día` y `Noche`, vista predeterminada y **Tamaño de texto** (`Normal` / `Grande` / `Muy grande`).
  2. **Copia de seguridad y sincronización**: 100% local, exportación `.CSV` anual, copia `.ZIP` (`takeyourpill_backup_*.zip`), restauración local vía SAF con confirmación inline y nube desactivada.
  3. **Permisos e integración**: notificaciones, segundo plano, Android App Actions por voz, **Cámara (escáner de cajas)**, **Probar comando de voz**, **Fijar acceso directo en inicio**, guía de 3 pasos para Google Assistant y relanzar Onboarding.
- **Onboarding** guiado de 4 pasos (privacidad local, permisos de notificaciones, segundo plano, voz Gemini/Asistente y cámara opcional sin ubicación, datos de ejemplo o botiquín vacío, cierre).
- **Notificaciones, segundo plano y voz**: canales locales con icono monocromo `ic_stat_pill` y acciones rápidas (`Confirmar toma` / `Posponer 15 min`), `WorkManager` periódico + `BootCompletedReceiver`, y **Android App Actions** + accesos directos dinámicos (`androidx.core:core-google-shortcuts`).
- **Iconografía**: Android Adaptive Icon 3D de cápsula mitad azul zafiro / mitad rojo rubí (guiño a Matrix) en densidades `mdpi`–`xxxhdpi` + capa monocromo Material You.

## Compilación y pruebas

```bash
# Ejecutar todos los tests unitarios, parser español, CIMA, migración Room v3 y Compose UI
./gradlew testDebugUnitTest

# Verificar regresión visual de los snapshots de Jetpack Compose (Roborazzi)
./gradlew verifyRoborazziDebug

# Generar el APK de depuración (app/build/outputs/apk/debug/app-debug.apk)
./gradlew assembleDebug
```

## Documentación de referencia
- [`docs/SPEC.md`](docs/SPEC.md): especificación funcional y técnica actualizada (`v1.3.0`).
- [`docs/schema.sql`](docs/schema.sql): esquema SQLite / Room `v3` (4 tablas con metadatos CIMA y foto local).
- [`docs/config.example.json`](docs/config.example.json): ejemplo de `config.json` actualizado (con `escala_texto` y permiso `camara`).
- [`docs/index.html`](docs/index.html): mockup interactivo base de referencia.
- [`docs/propuesta_visual_ui.jpg`](docs/propuesta_visual_ui.jpg): propuesta visual inicial Día/Noche y Línea Temporal.
