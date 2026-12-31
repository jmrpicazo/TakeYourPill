# Take Your Pill

Aplicación Android nativa (**Kotlin + Jetpack Compose + Material 3**) para el seguimiento diario de medicación, con diseño **«Calma Botánica · Accesible»** y **privacidad 100% local** (sin cuentas, sin nube, sin permiso de ubicación ni internet y sin sensor de luz ambiente).

## Características implementadas (`v1.2.2`)
- **Hoy**: vista **Esfera** (anillo animado de 8 segmentos en `Canvas` con dial cerámico `234 dp` y halo nocturno suave) y **Línea Temporal**, con confirmación rápida, píldoras táctiles `Posponer 15 min` y `Omitir`, tarjeta `Siguiente`/`Mañana` y banner compacto de alertas *warning* tras 15 min.
- **Botiquín**: alta y **edición** inline de medicamentos con campo **Principio activo** (`Room v2` con migración `1 → 2`), **selector numérico de ruleta** para horas (`00–23`) y minutos (`00`, `15`, `30`, `45`), activar/pausar sincronizado con hoy y borrado seguro con **pop-up de confirmación** (`Sí` / `No`) + **Deshacer** preservando el historial (`ON DELETE SET NULL`).
- **Historial**: calendario mensual (lunes a domingo) con indicadores de estado, revisión secuencial de alertas (*«La tomé»* como registro tardío / *«Ignorar alerta»*), borrado de registros erróneos mediante gesto **deslizar a la izquierda** (botón rojo **Borrar** + **pop-up de confirmación** + **Deshacer**) y sin bloque de backups.
- **Ajustes** (3 grupos):
  1. **Apariencia y tema**: `Automático` por franja horaria, `Día` y `Noche`, vista predeterminada y **Tamaño de texto** (`Normal` / `Grande` / `Muy grande`).
  2. **Copia de seguridad y sincronización**: 100% local, exportación `.CSV` anual, copia `.ZIP` (`takeyourpill_backup_*.zip`), restauración local vía SAF con confirmación inline y nube desactivada.
  3. **Permisos e integración**: notificaciones, segundo plano, Android App Actions por voz, **Probar comando de voz**, **Fijar acceso directo en inicio**, guía de 3 pasos para Google Assistant y relanzar Onboarding.
- **Onboarding** guiado de 4 pasos (privacidad local, permisos sin ubicación, datos de ejemplo con principios activos o botiquín vacío, cierre).
- **Notificaciones, segundo plano y voz**: canales locales con icono monocromo `ic_stat_pill` y acciones rápidas (`Confirmar toma` / `Posponer 15 min`), `WorkManager` periódico + `BootCompletedReceiver`, y **Android App Actions** + accesos directos dinámicos (`androidx.core:core-google-shortcuts`).
- **Iconografía**: Android Adaptive Icon 3D de cápsula mitad azul zafiro / mitad rojo rubí (guiño a Matrix) en densidades `mdpi`–`xxxhdpi` + capa monocromo Material You.

## Compilación y pruebas

```bash
# Ejecutar todos los tests unitarios, migración Room, WorkManager y Compose UI (39 tests)
./gradlew testDebugUnitTest

# Verificar regresión visual de los 18 snapshots de Jetpack Compose (Roborazzi)
./gradlew verifyRoborazziDebug

# Generar el APK de depuración (app/build/outputs/apk/debug/app-debug.apk)
./gradlew assembleDebug
```

## Documentación de referencia
- [`docs/SPEC.md`](docs/SPEC.md): especificación funcional y técnica actualizada (`v1.2.2`).
- [`docs/schema.sql`](docs/schema.sql): esquema SQLite / Room `v2` (4 tablas con `active_ingredient`).
- [`docs/config.example.json`](docs/config.example.json): ejemplo de `config.json` actualizado (con `escala_texto`).
- [`docs/index.html`](docs/index.html): mockup interactivo base de referencia.
- [`docs/propuesta_visual_ui.jpg`](docs/propuesta_visual_ui.jpg): propuesta visual inicial Día/Noche y Línea Temporal.
