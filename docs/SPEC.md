# TomaClara — Especificación Técnica y Funcional (MVP)

## 1. Visión general
**TomaClara** es una aplicación móvil Android para el seguimiento de medicación. El objetivo del MVP es ofrecer una interfaz limpia, serena y sin fricciones, priorizando la **privacidad absoluta**: todos los datos se almacenan 100% en local, sin cuentas de usuario, sin servidores y sin rastreo.

## 2. Principios del MVP (Qué SÍ y qué NO entra)
- **Incluido:**
  - Almacenamiento 100% local (base de datos relacional + `config.json`).
  - Copias de seguridad manuales en formato `.ZIP` y exportación a `.CSV` anual (ej. `2026.csv`).
  - 3 vistas principales en la pantalla de inicio: **Esfera (Día)**, **Esfera (Noche)** y **Línea Temporal**.
  - Cambio de tema manual (`Día` / `Noche`) o automático basado únicamente en **umbral horario** (inicio de día y noche).
  - Gestión de alertas `warning` para tomas no confirmadas tras **15 minutos** de margen.
  - Notificaciones locales, ejecución en segundo plano y soporte básico para **Android App Actions** (voz).
  - Flujo de **Onboarding** de 4 pasos.
- **Excluido (iteraciones futuras):**
  - Cambio de tema mediante sensor de luz ambiente (lux) o efemérides solares por GPS/ubicación. **No se debe solicitar permiso de ubicación.**
  - Sincronización en la nube o cuentas de usuario (en Ajustes aparece un interruptor informativo desactivado).

---

## 3. Arquitectura y Modelo de Datos

### 3.1. Base de datos local (4 tablas)
Diseñar preferiblemente con SQLite / Room (en Kotlin) o Drift/SQLite (en Flutter):

1. **`treatments` (Tratamientos / Botiquín)**
   - `id` (PK)
   - `name` (TEXT, ej. "Ibuprofeno")
   - `dose` (TEXT, ej. "400 mg")
   - `note` (TEXT, ej. "Con comida")
   - `active` (BOOLEAN)
   - `created_at` (TIMESTAMP)

2. **`schedules` (Pautas horarias)**
   - `id` (PK)
   - `treatment_id` (FK -> `treatments.id`)
   - `time_hhmm` (TEXT, ej. "14:00")
   - `days_of_week` (TEXT/JSON, por defecto todos los días)
   - `active` (BOOLEAN)

3. **`dose_logs` (Registro histórico de tomas)**
   - `id` (PK)
   - `treatment_id` (FK -> `treatments.id`)
   - `schedule_id` (FK -> `schedules.id`, nullable)
   - `date_key` (TEXT, formato `YYYY-MM-DD`)
   - `scheduled_time` (TEXT, `HH:mm`)
   - `status` (ENUM: `pending`, `completed`, `warning`, `ignored`, `omitted`)
   - `is_late` (BOOLEAN, `true` si se registró tras el estado `warning`)
   - `registered_at` (TEXT, `HH:mm`, nullable)

4. **`backups` (Metadatos de copias locales)**
   - `id` (PK)
   - `created_at` (TIMESTAMP)
   - `type` (ENUM: `zip`, `csv`)
   - `file_name` (TEXT)
   - `status` (TEXT)

### 3.2. Archivo de configuración (`config.json`)
Se persiste localmente y refleja las preferencias del usuario:
```json
{
  "tema_modo": "auto",
  "inicio_modo_noche": "20:00",
  "inicio_modo_dia": "07:30",
  "vista_predeterminada": "sphere",
  "sincronizacion_nube": false,
  "permisos": {
    "notificaciones": true,
    "segundo_plano": true,
    "app_actions_voz": true
  }
}
```
- `tema_modo`: `"auto"` | `"day"` | `"night"`.
- `vista_predeterminada`: `"sphere"` | `"timeline"`.

### 3.3. Estrategia de copias de seguridad
- **Exportar CSV:** Genera `YYYY.csv` (ej. `2026.csv`) con columnas: `fecha,hora,medicamento,dosis,estado,registro_tardio`.
- **Crear copia .ZIP:** Empaqueta la base de datos local (o su volcado CSV/SQL) junto con `config.json`.
- **Restaurar copia:** Selector de archivos local (`.zip`, `.csv`, `.json`) con diálogo de confirmación explícita antes de sobrescribir datos.

---

## 4. Estructura de Pantallas y Navegación

La navegación principal usa una **barra inferior persistente** con 3 pestañas:
1. **Hoy**
2. **Botiquín**
3. **Historial** (muestra un badge numérico ámbar si existen tomas en estado `warning` sin resolver).

El acceso a **Ajustes** se realiza mediante un icono de engranaje en la cabecera (y cuenta con botón de volver `←`).

### 4.1. Hoy (Esfera y Línea Temporal)
- **Cabecera:** Título de fecha (ej. `Hoy, 30 dic`), selector tipo píldora para alternar entre **Esfera** y **Línea Temporal**, botón rápido de tema Día/Noche y engranaje de **Ajustes**.
- **Banner compacto de alertas (condicional):** Si hoy hay tomas en `warning`, aparece una tarjeta ámbar con el contador y el nombre/hora de la primera, con dos botones: `La tomé` y `Revisar` (abre Historial en el día de hoy).
- **Vista Esfera (anillo de 8 segmentos):**
  - El anillo tiene **siempre 8 franjas** (no 12 como un reloj) para mantener equilibrio visual y mostrar hitos de progreso diario sin ruido.
  - Los segmentos se reparten proporcionalmente entre las tomas del día y se colorean según su estado: verde (completada), ámbar (`warning`), gris pizarra (omitida/ignorada), azul petróleo/teal (toma activa/en foco) y gris neutro (pendiente).
  - En el centro: icono de pastilla, contador (`X de Y tomas`), nombre de la toma activa, dosis/hora, botón principal `Confirmar toma` y acciones secundarias `Posponer 15 min` y `Omitir`.
  - Debajo de la esfera: tarjeta `Siguiente` (o `Mañana` si ya se completó el día).
- **Vista Línea Temporal:**
  - Barra de progreso diario (`Progreso diario · X%`).
  - Lista vertical cronológica conectada por un riel con puntos de estado y tarjetas de toma interactivas.

### 4.2. Botiquín
- Botón principal `+ Añadir medicamento` que despliega un formulario inline (Nombre*, Dosis*, Hora*, Indicación).
- Lista de tratamientos con interruptor para activar/pausar y botón de eliminar.
- Añadir o eliminar tratamientos sincroniza inmediatamente las tomas pendientes de hoy.

### 4.3. Historial
> **Nota importante:** En esta pantalla **NO** debe aparecer ningún bloque de copia de seguridad ni exportación.
- **Banner superior de alertas (condicional):** Muestra el total de tomas sin confirmar acumuladas (ej. `5 tomas sin confirmar`) y botón `Revisar`, que navega secuencialmente entre los días con alertas y resalta la tarjeta correspondiente.
- **Calendario mensual:**
  - Semana comenzando en **Lunes** (`L M X J V S D`).
  - Flechas de mes anterior/siguiente y botón rápido `Hoy`.
  - Puntos de estado bajo cada día: verde (completa), ámbar (sin confirmar), gris (con omisiones), teal (hoy).
  - Leyenda inferior explicativa.
  - Los días futuros aparecen deshabilitados.
- **Detalle del día seleccionado:**
  - Lista cronológica de tomas del día.
  - Las tomas en `warning` muestran el borde izquierdo ámbar y dos acciones: `La tomé` (pasa a completada con etiqueta `Registro tardío`) e `Ignorar alerta` (pasa a `Alerta ignorada`).

### 4.4. Ajustes (Orden estricto de grupos)
Los grupos deben mostrarse exactamente en este orden:
1. **Apariencia y tema**
   - Control segmentado de 3 opciones: `Automático` | `Día` | `Noche`.
   - Subtítulo indicando el tema activo y el motivo (manual o según hora).
   - Selectores de hora: `Inicio de modo noche` y `Inicio de modo día`.
   - `Vista predeterminada`: `Esfera` | `Línea temporal`.
   - Nota explicativa del MVP sobre la ausencia de sensor de luz y ubicación.
2. **Copia de seguridad y sincronización**
   - Badge `100% local · Sin cuentas ni nube` y fecha de `Última copia`.
   - Botones: `Exportar 2026.csv`, `Crear copia .ZIP` y `Restaurar copia` (con confirmación inline).
   - Interruptor `Sincronización en la nube` desactivado (informativo).
3. **Permisos e integración**
   - Interruptores: `Notificaciones de toma`, `Ejecución en segundo plano` y `Android App Actions (voz)`.
   - Botón `Volver a ver introducción (Onboarding)`.
4. **Configuración JSON (`config.json`)**
   - Visor desplegable del JSON en vivo con botón `Copiar JSON`.

*(Nota: En desarrollo/pruebas se puede mantener una sección de "Hora simulada" como en el mockup `index.html`, eliminable o escondida en producción).*

### 4.5. Onboarding (4 pasos)
1. **Bienvenida:** Explicación breve de privacidad 100% local.
2. **Permisos esenciales:** Activación de notificaciones y segundo plano (sin ubicación).
3. **Carga inicial:** Elegir entre usar datos de ejemplo o empezar con el botiquín vacío.
4. **Cierre:** Confirmación de que todo está listo.

### 4.6. Feedback y deshacer
Toda acción de estado (confirmar, marcar tardía, ignorar, omitir, posponer, añadir/eliminar) debe mostrar un **Toast/Snackbar** breve con la opción **Deshacer**.

---

## 5. Integración con Voz (Android App Actions)
Para el comando **«registra la toma»** (sin especificar medicamento):
- **1 toma activa o en `warning`:** Se registra inmediatamente (como tardía si aplica) y se devuelve confirmación breve con opción de deshacer.
- **Varias tomas pendientes o en `warning`:** No adivinar; preguntar cuál registrar antes de guardar.
- **Ninguna toma activa (la siguiente es futura):** Pedir confirmación explícita antes de adelantarla.

---

## 6. Guía Visual y Paleta de Colores (Material You Sereno)
Tomar el archivo adjunto `index.html` como **referencia visual y de interacción exacta**.

| Token | Modo Día | Modo Noche | Uso |
| :--- | :--- | :--- | :--- |
| Fondo app | `#F6F7F3` | `#10171A` | Fondo principal |
| Tarjeta | `#FFFFFF` | `#182226` | Contenedores y cards |
| Sutil | `#EDF1EC` | `#202D32` | Fondos de inputs, pills |
| Texto principal | `#1A211E` | `#ECF2F0` | Títulos y cuerpo |
| Texto secundario | `#5B6660` | `#9BA9A4` | Metadatos y subtítulos |
| Borde | `#E0E5DF` | `#27353B` | Divisores y bordes |
| Verde (éxito) | `#2E9E6B` | `#3BC084` | Completada |
| Teal (primario) | `#2A7B9B` | `#47A3C7` | Toma activa, acentos |
| Ámbar (warning) | `#D97706` | `#F59E0B` | Sin confirmar |
| Gris (omitida) | `#64748B` | `#94A3B8` | Omitida / ignorada |