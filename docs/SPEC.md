# Take Your Pill — Especificación Técnica y Funcional (`v1.3.2`)

> **Última actualización:** `v1.3.2` (`versionCode = 8`, Room schema `v3`) — alineada al 100% con el código fusionado en `main`.

## 1. Visión general
**Take Your Pill** es una aplicación Android nativa (**Kotlin + Jetpack Compose + Material 3**) para el seguimiento diario de medicación. Su diseño **«Calma Botánica · Accesible»** ofrece una interfaz cálida, legible y cómoda para personas mayores, priorizando la **privacidad absoluta**: todos los tratamientos, pautas, historial e imágenes guardadas se almacenan 100% en local, sin cuentas de usuario, sin servidores propios, sin sincronización en la nube, sin ubicación y sin rastreo. La conectividad se limita exclusivamente a consultas de lectura bajo demanda al catálogo público oficial **CIMA (AEMPS)** al dar de alta medicamentos.

## 2. Principios de producto (Qué SÍ y qué NO entra)
- **Incluido:**
  - Almacenamiento 100% local (base de datos **Room v3**, archivo interno `config.json` y fotos optimizadas en `filesDir/med_images/`), con `android:allowBackup="false"`.
  - Copias de seguridad manuales en formato `.ZIP` (`takeyourpill_backup_YYYYMMDD_HHmm.zip`) y exportación `.CSV` anual (`YYYY.csv`), además de restauración local vía SAF con confirmación inline (retrocompatible con copias anteriores).
  - 3 vistas principales en la pantalla **Hoy**: **Esfera (Día)**, **Esfera (Noche)** y **Línea Temporal**, mostrando la foto local del medicamento en la esfera cuando está disponible.
  - Cambio de tema manual (`Día` / `Noche`) o automático basado únicamente en **umbral horario** (inicio de día y noche), más selector de **Tamaño de texto** (`Normal` / `Grande` / `Muy grande`).
  - Gestión de alertas `warning` para tomas no confirmadas tras **15 minutos** de margen.
  - Gestión avanzada de **Botiquín**:
    - **N tomas al día por medicamento** mediante ruleta horaria de 15 en 15 min (`00–23` / `00, 15, 30, 45`), botón `+ Añadir hora`, atajos de 1 toque (`Cada 12 h`, `Cada 8 h`) y lista editable de horarios.
    - **Dosis estructurada** (`Cantidad *` numérica + desplegable `Unidad *`: `mg`, `g`, `ml`, `mcg`, `UI`, `comprimido`, `cápsula`, `sobre`, `gotas`, `pulsaciones`).
    - **Metadatos enriquecidos**: `Principio activo`, `Laboratorio`, `Formato`, `Código Nacional (CN)` e **imagen local** del medicamento.
    - **Integración oficial con CIMA (AEMPS)** y **escáner de envases españoles**:
      - Escaneo en tiempo real on-device (`CameraX` + `ML Kit Barcode Scanning`) de **EAN-13 farmacéutico (`847000<CN6><control>`)** y **GS1 DataMatrix 2D** (tanto **NTIN** en AI `(01) 0847000<CN6><control>` como GTIN de fabricante + AI español `(712)<CN7>`).
      - Búsqueda manual en CIMA por nombre comercial/principio activo o por Código Nacional (`672723` / `672723.2`).
      - **Selector de miniaturas CIMA** en el formulario: muestra todas las imágenes oficiales del medicamento etiquetadas como **«Caja»** (`materialas`) y **«Pastilla»** (`formafarmac`), preseleccionando **«Caja»** por defecto (o la primera foto si no hay caja), junto a **«Foto propia»** (galería) y **«Sin foto»**. Al guardar, descarga y almacena localmente solo la foto elegida para funcionar 100% offline.
  - Gestión de **Historial** mensual (lunes a domingo) con revisión secuencial de alertas y borrado de registros erróneos mediante gesto **deslizar a la izquierda** + confirmación.
  - Pop-up de verificación obligatorio (`«¿Está usted seguro que desea eliminar?»` · **Sí** / **No**) antes de cualquier borrado en Botiquín o Historial, más **Deshacer** en toast.
  - Notificaciones locales con acciones rápidas (`Confirmar toma` / `Posponer 15 min`), ejecución en segundo plano (`WorkManager` + `BootCompletedReceiver`) e integración con **Android App Actions** y **accesos directos dinámicos / fijables** (`androidx.core:core-google-shortcuts`).
  - Flujo de **Onboarding** de 4 pasos incluyendo permisos de **Notificaciones**, **Segundo plano**, **Voz (Gemini / Asistente)** y **Cámara (opcional)**.
  - **Android Adaptive Icon** moderno con arte 3D de cápsula mitad azul zafiro y mitad rojo rubí (guiño a Matrix), capa monocromo Material You e icono de barra de notificaciones dedicado.
- **Excluido (invariantes de privacidad):**
  - **Sin cuentas de usuario, sin servidores propios ni sincronización en la nube** (`sincronizacion_nube` se fuerza siempre a `false`; en Ajustes aparece un interruptor informativo desactivado).
  - **Sin envío de datos personales a internet**: el permiso `INTERNET` se usa estrictamente en modo lectura para consultar `https://cima.aemps.es/cima/rest/` (y descargar la miniatura oficial elegida). Nunca se transmiten tratamientos, horarios, tomas ni identificadores del usuario.
  - **Sin permiso de ubicación** (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`) ni efemérides solares por GPS.
  - **Sin sensor de luz ambiente (lux)**.
  - **Permiso `CAMERA` opcional** (`android:required="false"`), solicitado solo en tiempo de ejecución si el usuario activa la cámara o pulsa **Escanear caja**.

---

## 3. Arquitectura y Modelo de Datos

### 3.1. Base de datos local Room (`v3`, 4 tablas)
Implementada en `TakeYourPillDatabase` (`takeyourpill.db`, esquemas exportados en `app/schemas/.../1.json`, `2.json` y `3.json`, con migraciones seguras `MIGRATION_1_2` y `MIGRATION_2_3` que preservan todos los datos existentes):

1. **`treatments` (Tratamientos / Botiquín)**
   - `id` (`INTEGER`, PK autoincremental)
   - `name` (`TEXT NOT NULL`, ej. `"Vitamina D"`)
   - `active_ingredient` (`TEXT NOT NULL DEFAULT ''`, ej. `"Colecalciferol"` — añadido en `1 → 2`)
   - `dose` (`TEXT NOT NULL`, ej. `"1000 UI"`)
   - `note` (`TEXT NOT NULL DEFAULT ''`, ej. `"Con el desayuno"`)
   - `national_code` (`TEXT NOT NULL DEFAULT ''`, Código Nacional español de 6 dígitos — añadido en `2 → 3`)
   - `manufacturer` (`TEXT NOT NULL DEFAULT ''`, laboratorio titular — añadido en `2 → 3`)
   - `pharmaceutical_form` (`TEXT NOT NULL DEFAULT ''`, forma farmacéutica — añadido en `2 → 3`)
   - `image_local_path` (`TEXT NOT NULL DEFAULT ''`, ruta local en `filesDir/med_images/` — añadido en `2 → 3`)
   - `active` (`INTEGER NOT NULL DEFAULT 1`)
   - `created_at` (`INTEGER NOT NULL`, timestamp epoch ms)

2. **`schedules` (Pautas horarias — relación `1:N` con `treatments`)**
   - `id` (`INTEGER`, PK autoincremental)
   - `treatment_id` (`INTEGER NOT NULL`, FK -> `treatments.id` `ON DELETE CASCADE`)
   - `time_hhmm` (`TEXT NOT NULL`, formato `"HH:mm"`, pasos de 15 min en la UI; un tratamiento puede tener 1 o N filas activas)
   - `days_of_week` (`TEXT NOT NULL DEFAULT '1111111'`, máscara L-D)
   - `active` (`INTEGER NOT NULL DEFAULT 1`)

3. **`dose_logs` (Registro histórico de tomas)**
   - `id` (`INTEGER`, PK autoincremental)
   - `treatment_id` (`INTEGER`, FK -> `treatments.id` `ON DELETE SET NULL`, preserva historial si se elimina el medicamento)
   - `schedule_id` (`INTEGER`, FK -> `schedules.id` `ON DELETE SET NULL`)
   - `date_key` (`TEXT NOT NULL`, formato `"YYYY-MM-DD"`)
   - `scheduled_time` (`TEXT NOT NULL`, formato `"HH:mm"`)
   - `treatment_name` (`TEXT NOT NULL`, desnormalizado para auditoría y CSV)
   - `dose` (`TEXT NOT NULL`)
   - `note` (`TEXT NOT NULL DEFAULT ''`)
   - `status` (`TEXT NOT NULL`: `pending`, `completed`, `warning`, `ignored`, `omitted`)
   - `is_late` (`INTEGER NOT NULL DEFAULT 0`, `1` si se confirmó tras el estado `warning`)
   - `registered_at` (`TEXT`, formato `"HH:mm"`, nullable)

4. **`backups` (Metadatos de copias locales)**
   - `id` (`INTEGER`, PK autoincremental)
   - `created_at` (`INTEGER NOT NULL`)
   - `type` (`TEXT NOT NULL`: `zip` | `csv`)
   - `file_name` (`TEXT NOT NULL`)
   - `status` (`TEXT NOT NULL`)

### 3.2. Archivo de configuración interno (`config.json`)
Se persiste localmente en el almacenamiento privado de la app (`ConfigStore`, no editable desde Ajustes) y se incluye dentro de las copias `.ZIP`:
```json
{
  "schema_version": "1.0.0",
  "tema_modo": "auto",
  "inicio_modo_noche": "20:00",
  "inicio_modo_dia": "07:30",
  "vista_predeterminada": "sphere",
  "escala_texto": "normal",
  "margen_alerta_min": 15,
  "posponer_min": 15,
  "sincronizacion_nube": false,
  "ultima_copia": null,
  "onboarding_completado": false,
  "permisos": {
    "notificaciones": true,
    "segundo_plano": true,
    "app_actions_voz": true,
    "camara": false
  }
}
```
- `tema_modo`: `"auto"` | `"day"` | `"night"`.
- `vista_predeterminada`: `"sphere"` | `"timeline"`.
- `escala_texto`: `"normal"` (`1.0×`) | `"large"` (`1.12×`) | `"extra_large"` (`1.24×`).
- `sincronizacion_nube`: siempre `false`.

### 3.3. Estrategia de copias de seguridad
- **Exportar CSV:** Genera `YYYY.csv` (ej. `2026.csv`) con columnas `fecha,hora,medicamento,dosis,estado,registro_tardio`.
- **Crear copia .ZIP:** Genera `takeyourpill_backup_YYYYMMDD_HHmm.zip` empaquetando `config.json`, `database_snapshot.json` (incluyendo los metadatos `activeIngredient`, `nationalCode`, `manufacturer`, `pharmaceuticalForm` e `imageLocalPath` con defaults `""` para retrocompatibilidad con copias antiguas) y `YYYY.csv`.
- **Restaurar copia:** Selector de archivos local (SAF para `.zip`, `.csv`, `.json`) con tarjeta de confirmación explícita inline antes de sobrescribir datos.

---

## 4. Estructura de Pantallas y Navegación

La navegación principal usa una **barra inferior persistente** con 3 pestañas en este orden:
1. **Hoy**
2. **Registro** (entre Hoy y Botiquín; muestra un badge numérico ámbar si existen tomas en estado `warning` sin resolver).
3. **Botiquín**

La cabecera superior muestra la marca **Take Your Pill** en `Hoy` y `Botiquín`, el título de la sección (`Registro`, `Botiquín`, `Ajustes` o fecha de `Hoy`) y el acceso a **Ajustes** mediante el icono de engranaje (con botón de volver `←`).

### 4.1. Hoy (Esfera y Línea Temporal)
- **Cabecera:** Marca `Take Your Pill`, título de fecha (ej. `Hoy, 30 dic`), selector tipo píldora para alternar entre **Esfera** y **Línea Temporal**, botón rápido de tema Día/Noche y engranaje de **Ajustes**.
- **Banner compacto de alertas (condicional):** Si hoy hay tomas en `warning`, aparece una tarjeta ámbar cálido con el contador y el nombre/hora de la primera, con dos botones: `La tomé` y `Revisar` (abre **Registro** en el día de hoy).
- **Vista Esfera (anillo de 8 segmentos + dial cerámico):**
  - El anillo tiene **siempre 8 franjas** (nunca 12) con halo luminoso suave en modo noche.
  - Los segmentos se reparten proporcionalmente entre las tomas del día según su estado: verde (completada), ámbar (`warning`), gris pizarra (omitida/ignorada), azul petróleo/teal (toma activa/en foco) y gris neutro (pendiente).
  - En el interior: dial cerámico elevado (`234 dp`) con cabecera compacta (miniatura circular local del medicamento o icono + contador `X de Y tomas`), **cápsula protagonista de la hora programada** (`23 sp` negrita tabular con icono de reloj), nombre del medicamento, dosis y estado/acción:
    - **Toma futura (`ahora < hora programada`, desbloqueo exacto al minuto):** no se muestra botón `Confirmar toma`; en su lugar aparece una cápsula informativa con el tiempo restante (`En 45 min`, `En 1 h 6 min`) y un ticker al cambio de minuto desbloquea los controles automáticamente al llegar la hora exacta.
    - **Toma en hora o en `warning` (`ahora >= hora programada`):** botón principal `Confirmar toma`.
  - Debajo del anillo: píldoras táctiles `Posponer 15 min` y `Omitir`, **ambas desactivadas** mientras la toma enfocada sea futura y habilitadas al alcanzar la hora exacta.
  - Debajo de las acciones: tarjeta `Siguiente` (o `Mañana` si ya se completó el día).
- **Vista Línea Temporal:**
  - Barra de progreso diario (`Progreso diario · X%`).
  - Lista vertical cronológica conectada por un riel con puntos de estado y tarjetas `DoseCard` con la **hora destacada (`17 sp` negrita con reloj)**. Las tomas futuras muestran el badge **`Programada`** sin botón `Confirmar` hasta llegar a su hora exacta.

### 4.2. Botiquín
- Botón principal `+ Añadir medicamento` que despliega un formulario inline (`Nuevo medicamento` / `Editar medicamento`).
- **Barra de asistencia CIMA (AEMPS)** al inicio del formulario:
  - **`Escanear caja`**: solicita permiso `CAMERA` si aún no está concedido y abre `BarcodeScannerOverlay` (CameraX + ML Kit on-device) compatible con EAN-13 `847000...` y GS1 DataMatrix 2D (NTIN / AI `712`), linterna y acceso directo a búsqueda manual.
  - **`Buscar en CIMA`**: abre el buscador inline por nombre comercial o Código Nacional (`672723` / `672723.2`), mostrando resultados oficiales con laboratorio, dosis y nº de fotos disponibles.
  - Al escanear o elegir un resultado, se autorellenan Nombre, Principio activo, Cantidad, Unidad, Laboratorio, Formato y Código Nacional, y se cargan las miniaturas oficiales de CIMA.
- **Campos del formulario:**
  - **Nombre \*** (texto)
  - **Principio activo** (texto opcional, ej. `Colecalciferol`)
  - **Cantidad \*** (numérico decimal) + **Unidad \*** (desplegable: `mg`, `g`, `ml`, `mcg`, `UI`, `comprimido`, `cápsula`, `sobre`, `gotas`, `pulsaciones`)
  - **Laboratorio** y **Formato** (texto opcional, autorellenables desde CIMA)
  - **Horarios diarios (N tomas al día)** — **Ruleta numérica de cuartos de hora (`QuarterHourTimeWheelPicker`)**: tambores verticales con snap táctil para **Horas (`00`–`23`)** y **Minutos (`00`, `15`, `30`, `45`)** + chips rápidos **`+ Añadir hora`**, **`Cada 12 h`** y **`Cada 8 h`**, y fila de horarios seleccionados con borrado individual. **No existe campo de texto libre para la hora.**
  - **Imagen del medicamento**: tira horizontal de miniaturas clicables (`68×68 dp`) con todas las fotos de CIMA etiquetadas (**«Caja»** preseleccionada por defecto si existe, **«Pastilla»**, etc.), además de **«Foto propia»** (`PickVisualMedia` de galería) y **«Sin foto»**. Al guardar se descarga y almacena localmente solo la imagen seleccionada en `filesDir/med_images/` (JPEG <= `512 px`).
  - **Indicación** (texto opcional, ej. `En ayunas`)
- **Tarjetas del listado:**
  - Miniatura circular de foto local si el medicamento tiene imagen (o medallón circular pastel con icono de medicación).
  - Nombre en negrita, línea de **`Principio activo: <valor>`**, laboratorio (cuando está informado) y subtítulo `dosis · horarios (ej. 08:00 · 16:00 · 00:00) · indicación`.
  - Controles por medicamento: interruptor **Activar/Pausar**, botón **Editar** (lápiz) y botón **Eliminar** (papelera).
- Añadir, editar horarios, activar/pausar o eliminar tratamientos reconcilia inmediatamente las tomas `PENDING` de hoy sin alterar tomas ya completadas ni alertas existentes.
- Al pulsar **Eliminar** siempre se solicita confirmación previa en pop-up (ver §4.6), preservando las tomas históricas mediante `ON DELETE SET NULL`.

### 4.3. Historial
> **Nota importante:** En esta pantalla **NO** debe aparecer ningún bloque de copia de seguridad ni exportación.
- **Banner superior de alertas (condicional):** Muestra el total de tomas sin confirmar acumuladas (ej. `5 tomas sin confirmar`) y botón `Revisar`, que navega secuencialmente entre los días con alertas y resalta la tarjeta correspondiente.
- **Calendario mensual:**
  - Semana comenzando en **Lunes** (`L M X J V S D`), celdas táctiles de `48 dp` de altura.
  - Flechas de mes anterior/siguiente y botón rápido `Hoy`.
  - Puntos de estado bajo cada día: verde (completa), ámbar (sin confirmar), gris (con omisiones), teal (hoy) y leyenda inferior explicativa.
  - Los días futuros aparecen deshabilitados.
- **Detalle del día seleccionado:**
  - Encabezado con fecha larga en español e indicación sutil *«Desliza un registro a la izquierda para borrarlo»*.
  - Lista cronológica de tomas del día. Las tomas en `warning` muestran el borde izquierdo ámbar y dos acciones: `La tomé` (pasa a completada con etiqueta `Registro tardío`) e `Ignorar alerta` (pasa a `Alerta ignorada`).
  - **Borrado de registros erróneos:** Deslizar cualquier tarjeta de registro hacia la izquierda revela un botón rojo redondeado con icono de papelera (**Borrar**). Al pulsar **Borrar**, se abre el pop-up de verificación obligatorio (§4.6) antes de eliminar el registro de `dose_logs`.

### 4.4. Ajustes (3 grupos en orden estricto)
Los grupos deben mostrarse exactamente en este orden (la antigua sección de visor JSON fue retirada de Ajustes):
1. **Apariencia y tema**
   - Control segmentado de 3 opciones: `Automático` | `Día` | `Noche`, con subtítulo del motivo activo.
   - Selectores de hora: `Inicio de modo noche` y `Inicio de modo día`.
   - `Vista predeterminada`: `Esfera` | `Línea temporal`.
   - **`Tamaño de texto`**: control segmentado `Normal` | `Grande` | `Muy grande` (escala tipográfica inmediata `1.0×` / `1.12×` / `1.24×` persistida en `escala_texto`).
   - Nota explicativa sobre la ausencia de sensor de luz y ubicación.
2. **Copia de seguridad y sincronización**
   - Badge `100% local · Sin cuentas ni nube` y fecha de `Última copia`.
   - Botones: `Exportar YYYY.csv`, `Crear copia .ZIP` y `Restaurar copia` (con confirmación inline).
   - Interruptor `Sincronización en la nube` desactivado (informativo).
3. **Permisos e integración**
   - Interruptores: `Notificaciones de toma`, `Ejecución en segundo plano`, `Android App Actions (voz)` y `Cámara (escáner de cajas)`.
   - Botón **«Probar comando de voz»** (ejecuta el flujo de registro por voz directamente).
   - Botón **«Fijar acceso directo en inicio»** (invoca `requestPinShortcut` para crear un acceso directo de 1 toque en el escritorio).
   - Tarjeta guía en 3 pasos: *Cómo activar «Ok Google, registra la toma»* (funciona también en instalaciones sideloaded sin Google Play Store).
   - Botón `Volver a ver introducción (Onboarding)`.

### 4.5. Onboarding (4 pasos)
1. **Bienvenida:** `Bienvenido a Take Your Pill` — explicación breve de privacidad local.
2. **Permisos esenciales:** Activación de **Notificaciones**, **Segundo plano**, **Voz (Gemini / Asistente)** y **Cámara (opcional)** (sin ubicación).
3. **Carga inicial:** Elegir entre usar datos de ejemplo (4 tratamientos con principio activo e historial de 42 días) o empezar con el botiquín vacío.
4. **Cierre:** Confirmación de que todo está listo.

### 4.6. Confirmación de borrado y Deshacer
- **Pop-up obligatorio de verificación:** Cualquier acción de borrado tanto en **Botiquín** como en **Historial** muestra un diálogo modal **«Confirmar eliminación»** con el texto **«¿Está usted seguro que desea eliminar?»**, el detalle del medicamento o registro (`Medicamento: <nombre>` / `Registro: <nombre> · <hora>`) y los botones táctiles **«No»** (cancela sin cambios) y **«Sí»** (en rojo, confirma el borrado).
- **Red de seguridad Deshacer:** Toda acción de estado, edición o borrado confirmado muestra un **Toast/Snackbar** breve con la opción **Deshacer**.

---

## 5. Integración con Voz (Android App Actions y Accesos Directos)
- **Registro de capacidades y accesos directos:**
  - Estático en `res/xml/shortcuts.xml` (`actions.intent.CREATE_THING`, deep link `takeyourpill://voice/log-dose`).
  - Dinámico mediante `androidx.core:core-google-shortcuts` (`VoiceShortcutManager`, ID `dynamic_log_dose`), sincronizado al iniciar la app y al alternar el interruptor de voz, reportando uso (`reportShortcutUsed`) cada vez que se registra una toma para aparecer en *Google → Ajustes → Asistente → Accesos directos* incluso en APKs sideloaded.
  - Acceso directo fijable en pantalla de inicio (`ShortcutManagerCompat.requestPinShortcut`).
- **Reglas de resolución del comando «registra la toma»** (`VoiceDoseHandler`):
  - **1 toma activa o en `warning`:** Se registra inmediatamente (como tardía si aplica) y se muestra confirmación con opción de deshacer.
  - **Varias tomas pendientes o en `warning`:** No adivinar; mostrar diálogo de desambiguación con lista desplazable antes de guardar.
  - **Ninguna toma activa (la siguiente es futura):** Pedir confirmación explícita antes de adelantarla.

---

## 6. Guía Visual, Accesibilidad e Iconografía («Calma Botánica · Accesible»)

### 6.1. Paleta de colores (Día y Noche)
| Token | Modo Día | Modo Noche | Uso |
| :--- | :--- | :--- | :--- |
| Fondo superior / inferior | `#F7F5EF` → `#EEF2EC` | `#0C1418` → `#122026` | Degradado vertical de pantalla |
| Tarjeta | `#FFFFFF` | `#172328` | Contenedores y cards |
| Dial cerámico | `#FCFBF8` (borde `#E7E5DC`) | `#152228` (borde `#263941`) | Interior de la esfera |
| Sutil | `#ECEFE9` | `#1F2E34` | Inputs, ruleta horaria, pills |
| Texto principal | `#17201C` | `#F0F5F3` | Títulos y cuerpo (WCAG AA) |
| Texto secundario | `#4B5751` | `#A6B5B0` | Metadatos y subtítulos |
| Borde | `#DFE4DD` | `#273940` | Divisores y bordes |
| Verde (éxito) | `#239463` | `#3CC285` | Toma completada |
| Teal (primario) | `#1E6F91` | `#47A7CC` | Toma activa, acentos, principio activo |
| Ámbar (`warning`) | `#C96B05` (fondo `#FEF2CC`) | `#F5A31A` | Toma sin confirmar |
| Gris (omitida) | `#5A6A80` | `#9FB0C4` | Omitida / ignorada |
| Rojo destructivo | `#D93F3F` | `#D93F3F` | Borrado en Historial y confirmación |

### 6.2. Accesibilidad para personas mayores
- Escala de texto configurable en Ajustes (`Normal` `1.0×`, `Grande` `1.12×`, `Muy grande` `1.24×`, con tope combinado de `1.6×`) aplicada al árbol de Compose mediante `LocalDensity`.
- Numerales tabulares (`fontFeatureSettings = "tnum"`) en horas, contadores y calendario.
- Áreas táctiles generosas: botones `46–52 dp`, interruptores `50×30 dp`, celdas de calendario `48 dp`, ruleta horaria de `44 dp` por fila con selección directa al toque y snap suave, miniaturas de foto de `68×68 dp`, más respuesta háptica en acciones clave.

### 6.3. Iconografía de la aplicación
- **Adaptive Icon (`mipmap-anydpi-v26/ic_launcher.xml` y `ic_launcher_round.xml`)**:
  - Arte 3D minimalista con guiño a Matrix: cápsula diagonal en vidrio/cerámica partida por un anillo metálico en **azul zafiro** (mitad inferior izquierda) y **rojo rubí** (mitad superior derecha) con reflejos cáusticos sutiles sobre fondo radial obsidiana (`#0B141A`).
  - Exportado en todas las densidades (`mdpi`, `hdpi`, `xhdpi`, `xxhdpi`, `xxxhdpi`), enmarcado en la zona segura de `66 dp` / `108 dp` con degradado suave en `foreground` para parallax limpio.
- **Icono monocromo Material You (`drawable/ic_launcher_monochrome.xml`)**: cápsula diagonal bitono en vector puro blanco para launchers temáticos Android 13+.
- **Icono de notificaciones (`drawable/ic_stat_pill.xml`)**: silueta monocromo blanca `24×24 dp` para la barra de estado en `DoseNotificationHelper`.

---

## 7. Historial de versiones
| Versión | `versionCode` | Cambios principales |
| :--- | :---: | :--- |
| `1.0.0` | `1` | MVP completo (Hoy Esfera/Timeline, Botiquín, Historial, Ajustes, Backups ZIP/CSV, Notificaciones, App Actions, Onboarding). |
| `1.1.0` | `2` | Rediseño «Calma Botánica · Accesible», `Tamaño de texto` (`escala_texto`), accesos directos dinámicos (`core-google-shortcuts`), acceso directo fijable y guía de voz en Ajustes. |
| `1.2.0` | `3` | Renombrado a **Take Your Pill**, eliminación de la sección JSON en Ajustes, ruleta horaria `00–23` / `00-15-30-45`, campo **Principio activo** (`Room v2` + `MIGRATION_1_2`), edición de medicamentos en Botiquín y borrado deslizando a la izquierda en Historial. |
| `1.2.1` | `4` | Pop-up obligatorio de confirmación (`«¿Está usted seguro que desea eliminar?»` · **Sí** / **No**) en cualquier borrado de Botiquín e Historial. |
| `1.2.2` | `5` | Nuevo **Adaptive Icon** artístico 3D de cápsula azul/roja (guiño Matrix), densidades `mdpi`–`xxxhdpi`, capa monocromo Material You e icono de notificaciones `ic_stat_pill`. |
| `1.3.0` | `6` | **N tomas al día** por medicamento (`+ Añadir hora`, `Cada 12 h`, `Cada 8 h`), dosis estructurada (`Cantidad` + `Unidad`), **Room `v3` (`MIGRATION_2_3`)** con metadatos y foto local, **integración oficial CIMA (AEMPS)** en lectura, **escáner de códigos EAN-13 y GS1 DataMatrix 2D** (CameraX + ML Kit on-device), selector de miniaturas **Caja / Pastilla / Foto propia / Sin foto**, y permisos de **Voz (Gemini / Asistente)** y **Cámara (opcional)** en Onboarding y Ajustes. |
| `1.3.1` | `7` | **Alarmas exactas con `AlarmManager`** (`DoseAlarmScheduler` + `DoseAlarmReceiver`) resistentes a Doze para cada toma y alerta `+15 min`, rollover diario a las `00:01`, reprogramación automática tras cada alta/edición/posposición/reinicio, solicitud automática del permiso runtime `POST_NOTIFICATIONS` en Android 13+, aviso de bloqueo del sistema y botón **«Probar notificación»** en Ajustes. |
| `1.3.2` | `8` | Barra inferior reordenada (**Hoy · Registro · Botiquín**) renombrando *Historial* a **Registro**, protagonismo visual de la hora programada en Esfera (`23 sp` tabular) y Lista (`17 sp`), bloqueo estricto de confirmación en tomas futuras hasta la hora exacta (con cuenta atrás, botones `Posponer 15 min` y `Omitir` desactivados, badge `Programada` en lista y refresco automático al cambio de minuto). |