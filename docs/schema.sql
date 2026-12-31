-- =============================================================================
-- Take Your Pill — Esquema de base de datos local (SQLite / Room)
-- Alineado con SPEC.md y la versión 3 del esquema Room (MVP local + CIMA)
-- =============================================================================

PRAGMA foreign_keys = ON;

-- 1. Tratamientos / Botiquín
CREATE TABLE IF NOT EXISTS treatments (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    active_ingredient TEXT NOT NULL DEFAULT '',
    national_code TEXT NOT NULL DEFAULT '',
    manufacturer TEXT NOT NULL DEFAULT '',
    pharmaceutical_form TEXT NOT NULL DEFAULT '',
    image_local_path TEXT NOT NULL DEFAULT '',
    dose TEXT NOT NULL,
    note TEXT NOT NULL DEFAULT '',
    active INTEGER NOT NULL DEFAULT 1,
    created_at INTEGER NOT NULL
);

-- 2. Pautas horarias recurrentes asociadas a un tratamiento
CREATE TABLE IF NOT EXISTS schedules (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    treatment_id INTEGER NOT NULL,
    time_hhmm TEXT NOT NULL,                -- formato 'HH:mm' (24h)
    days_of_week TEXT NOT NULL DEFAULT '1111111', -- máscara L-D ('1111111' = todos los días)
    active INTEGER NOT NULL DEFAULT 1,
    FOREIGN KEY (treatment_id) REFERENCES treatments(id) ON DELETE CASCADE
);

-- 3. Registro histórico de tomas (desnormaliza nombre/dosis/nota para auditoría y CSV rápido)
CREATE TABLE IF NOT EXISTS dose_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    treatment_id INTEGER,
    schedule_id INTEGER,
    date_key TEXT NOT NULL,                 -- formato 'YYYY-MM-DD'
    scheduled_time TEXT NOT NULL,           -- formato 'HH:mm'
    treatment_name TEXT NOT NULL,
    dose TEXT NOT NULL,
    note TEXT NOT NULL DEFAULT '',
    status TEXT NOT NULL CHECK (
        status IN ('pending', 'completed', 'warning', 'ignored', 'omitted')
    ),
    is_late INTEGER NOT NULL DEFAULT 0,     -- 1 si se confirmó tras pasar a estado warning (>15 min)
    registered_at TEXT,                     -- formato 'HH:mm' opcional del momento de confirmación
    FOREIGN KEY (treatment_id) REFERENCES treatments(id) ON DELETE SET NULL,
    FOREIGN KEY (schedule_id) REFERENCES schedules(id) ON DELETE SET NULL
);

-- 4. Metadatos de copias de seguridad locales (.ZIP y .CSV anual)
CREATE TABLE IF NOT EXISTS backups (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    created_at INTEGER NOT NULL,
    type TEXT NOT NULL CHECK (type IN ('zip', 'csv')),
    file_name TEXT NOT NULL,
    status TEXT NOT NULL
);

-- Índices para la pantalla Hoy, el calendario de Historial y la exportación CSV anual
CREATE INDEX IF NOT EXISTS idx_schedules_treatment ON schedules(treatment_id);
CREATE INDEX IF NOT EXISTS idx_dose_logs_treatment ON dose_logs(treatment_id);
CREATE INDEX IF NOT EXISTS idx_dose_logs_schedule ON dose_logs(schedule_id);
CREATE INDEX IF NOT EXISTS idx_dose_logs_date_key ON dose_logs(date_key);
CREATE INDEX IF NOT EXISTS idx_dose_logs_status ON dose_logs(status);
