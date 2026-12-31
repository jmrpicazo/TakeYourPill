# TakeYourPill (TomaClara)

Aplicación Android nativa (Kotlin + Jetpack Compose + Material 3) para el seguimiento diario de medicación, con **privacidad 100% local** (sin cuentas, sin nube, sin permisos de ubicación ni sensor de luz ambiente).

## Características del MVP
- **Hoy**: vista **Esfera** (anillo de 8 segmentos) y **Línea Temporal**, con confirmación rápida, posponer 15 min, omitir y alertas *warning* tras 15 minutos de margen.
- **Botiquín**: gestión de tratamientos y pautas horarias sincronizadas con el día en curso.
- **Historial**: calendario mensual (lunes a domingo) con indicadores de estado y resolución de alertas tardías.
- **Ajustes**: tema Día/Noche manual o automático por franja horaria, copias locales (`.ZIP` y exportación `.CSV` anual), permisos e integración y visor en vivo de `config.json`.
- **Onboarding** guiado de 4 pasos, feedback con **Deshacer** y soporte para **Android App Actions** (voz).

## Documentación
- [`docs/SPEC.md`](docs/SPEC.md): especificación funcional y técnica del MVP.
- [`docs/index.html`](docs/index.html): mockup interactivo de referencia.
- [`docs/propuesta_visual_ui.jpg`](docs/propuesta_visual_ui.jpg): propuesta visual Día/Noche y Línea Temporal.
