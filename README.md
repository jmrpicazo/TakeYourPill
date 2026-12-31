# TakeYourPill (TomaClara)

Aplicación Android nativa (**Kotlin + Jetpack Compose + Material 3**) para el seguimiento diario de medicación, con **privacidad 100% local** (sin cuentas, sin nube, sin permiso de ubicación ni internet y sin sensor de luz ambiente).

## Características implementadas (MVP)
- **Hoy**: vista **Esfera** (anillo animado de 8 segmentos en `Canvas` con halo nocturno suave) y **Línea Temporal**, con confirmación rápida, posponer 15 min, omitir, tarjeta `Siguiente`/`Mañana` y banner compacto de alertas *warning* tras 15 min.
- **Botiquín**: alta inline de tratamientos y horarios, activar/pausar sincronizado con el día en curso y borrado seguro con **Deshacer** preservando el historial (`ON DELETE SET NULL`).
- **Historial**: calendario mensual (lunes a domingo) con indicadores de estado, revisión secuencial de alertas (*«La tomé»* como registro tardío / *«Ignorar alerta»*) y sin bloque de backups.
- **Ajustes** (en el orden estricto de `SPEC.md`):
  1. Apariencia y tema (`Automático` por franja horaria, `Día` y `Noche`, vista predeterminada).
  2. Copia de seguridad y sincronización (100% local, exportación `.CSV` anual, copia `.ZIP`, restauración local vía SAF con confirmación inline y nube desactivada).
  3. Permisos e integración (notificaciones, segundo plano, Android App Actions por voz y relanzar Onboarding).
  4. Visor desplegable en vivo de `config.json` con copia al portapapeles.
- **Onboarding** guiado de 4 pasos (privacidad local, permisos sin ubicación, datos de ejemplo o botiquín vacío, cierre).
- **Notificaciones, segundo plano y voz**: canales locales con acciones rápidas (`Confirmar toma` / `Posponer 15 min`), `WorkManager` periódico + `BootCompletedReceiver`, y **Android App Actions** (`shortcuts.xml`, deep link `takeyourpill://voice/log-dose`, desambiguación y confirmación antes de adelantar tomas futuras).

## Compilación y pruebas

```bash
# Ejecutar todos los tests unitarios, de integración Room, WorkManager y Compose UI
./gradlew testDebugUnitTest

# Verificar regresión visual de los 16 snapshots de Jetpack Compose (Roborazzi)
./gradlew verifyRoborazziDebug

# Generar el APK de depuración (app/build/outputs/apk/debug/app-debug.apk)
./gradlew assembleDebug
```

## Documentación de referencia
- [`docs/SPEC.md`](docs/SPEC.md): especificación funcional y técnica del MVP.
- [`docs/schema.sql`](docs/schema.sql): esquema SQLite / Room actualizado (4 tablas).
- [`docs/config.example.json`](docs/config.example.json): ejemplo de `config.json` actualizado.
- [`docs/index.html`](docs/index.html): mockup interactivo de referencia.
- [`docs/propuesta_visual_ui.jpg`](docs/propuesta_visual_ui.jpg): propuesta visual Día/Noche y Línea Temporal.
