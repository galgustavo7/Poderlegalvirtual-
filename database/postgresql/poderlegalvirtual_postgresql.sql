-- =====================================================================
-- PoderLegalVirtual — Esquema de Producción para PostgreSQL 17+
-- Optimizado para millones de expedientes, búsqueda Full-Text en español
-- (GIN + pg_trgm), particionado declarativo e idempotencia SHA-256.
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Usuarios y suscripciones (Capa API / Auth / Billing)
CREATE TABLE IF NOT EXISTS users (
  id BIGSERIAL PRIMARY KEY,
  email TEXT NOT NULL UNIQUE,
  full_name TEXT NOT NULL,
  password_hash TEXT NOT NULL,
  plan_tier TEXT NOT NULL DEFAULT 'free'
    CHECK (plan_tier IN ('free','pro','despacho','enterprise')),
  subscription_status TEXT NOT NULL DEFAULT 'active'
    CHECK (subscription_status IN ('active','past_due','canceled')),
  max_watch_rules INTEGER NOT NULL DEFAULT 25,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_users_plan_status
  ON users (plan_tier, subscription_status);

-- 2. Expedientes judiciales con columna tsvector generada e índice GIN
CREATE TABLE IF NOT EXISTS expedientes (
  id BIGSERIAL PRIMARY KEY,
  numero VARCHAR(64) NOT NULL UNIQUE,
  juzgado TEXT NOT NULL,
  entidad VARCHAR(80) NOT NULL,
  materia VARCHAR(60) NOT NULL,
  actor TEXT NOT NULL,
  demandado TEXT NOT NULL,
  estado VARCHAR(80) NOT NULL,
  ultimo_acuerdo TEXT NOT NULL,
  fecha_publicacion DATE NOT NULL,
  fuente_url TEXT NOT NULL,
  search_vector tsvector GENERATED ALWAYS AS (
    to_tsvector(
      'spanish',
      coalesce(numero, '') || ' ' ||
      coalesce(juzgado, '') || ' ' ||
      coalesce(actor, '') || ' ' ||
      coalesce(demandado, '') || ' ' ||
      coalesce(ultimo_acuerdo, '')
    )
  ) STORED,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_exp_materia_entidad_fecha
  ON expedientes (materia, entidad, fecha_publicacion DESC);

CREATE INDEX IF NOT EXISTS idx_exp_search_gin
  ON expedientes USING GIN (search_vector);

CREATE INDEX IF NOT EXISTS idx_exp_numero_trgm
  ON expedientes USING GIN (numero gin_trgm_ops);

-- 3. Acuerdos particionados declarativamente por fecha de publicación
CREATE TABLE IF NOT EXISTS acuerdos (
  id BIGSERIAL NOT NULL,
  expediente_id BIGINT NOT NULL REFERENCES expedientes (id) ON DELETE CASCADE,
  expediente_numero VARCHAR(64) NOT NULL,
  fecha_publicacion DATE NOT NULL,
  tipo VARCHAR(100) NOT NULL,
  sintesis TEXT NOT NULL,
  idempotency_key CHAR(64) NOT NULL,
  raw_payload JSONB,
  search_vector tsvector GENERATED ALWAYS AS (
    to_tsvector('spanish', coalesce(tipo, '') || ' ' || coalesce(sintesis, ''))
  ) STORED,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (id, fecha_publicacion),
  UNIQUE (idempotency_key, fecha_publicacion)
) PARTITION BY RANGE (fecha_publicacion);

CREATE TABLE IF NOT EXISTS acuerdos_2025 PARTITION OF acuerdos
  FOR VALUES FROM ('2025-01-01') TO ('2026-01-01');

CREATE TABLE IF NOT EXISTS acuerdos_2026 PARTITION OF acuerdos
  FOR VALUES FROM ('2026-01-01') TO ('2027-01-01');

CREATE TABLE IF NOT EXISTS acuerdos_2027 PARTITION OF acuerdos
  FOR VALUES FROM ('2027-01-01') TO ('2028-01-01');

CREATE TABLE IF NOT EXISTS acuerdos_default PARTITION OF acuerdos DEFAULT;

CREATE INDEX IF NOT EXISTS idx_acuerdos_exp_fecha
  ON acuerdos (expediente_id, fecha_publicacion DESC);

CREATE INDEX IF NOT EXISTS idx_acuerdos_numero
  ON acuerdos (expediente_numero);

CREATE INDEX IF NOT EXISTS idx_acuerdos_search_gin
  ON acuerdos USING GIN (search_vector);

-- 4. Reglas de monitoreo (Expediente exacto o Palabra clave)
CREATE TABLE IF NOT EXISTS watch_rules (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
  match_type TEXT NOT NULL CHECK (match_type IN ('EXPEDIENTE','PALABRA_CLAVE')),
  query_value TEXT NOT NULL,
  lawyer_email TEXT NOT NULL,
  channel TEXT NOT NULL DEFAULT 'SES_EMAIL'
    CHECK (channel IN ('SES_EMAIL','MAILGUN_EMAIL')),
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  match_count INTEGER NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (user_id, match_type, query_value)
);

CREATE INDEX IF NOT EXISTS idx_watch_active_lookup
  ON watch_rules (match_type, query_value)
  WHERE is_active = TRUE;

-- 5. Llaves maestras de idempotencia (garantía anti-duplicados)
CREATE TABLE IF NOT EXISTS idempotency_keys (
  id BIGSERIAL PRIMARY KEY,
  fingerprint CHAR(64) NOT NULL UNIQUE,
  scope TEXT NOT NULL
    CHECK (scope IN ('INGEST_ACUERDO','MATCH_RULE','SEND_EMAIL','BILLING_RECEIPT')),
  reference_id TEXT NOT NULL,
  hits_blocked INTEGER NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_idempotency_scope_date
  ON idempotency_keys (scope, created_at DESC);

-- 6. Bitácora de cruces detectados (matching -> notifications)
CREATE TABLE IF NOT EXISTS rule_matches (
  id BIGSERIAL PRIMARY KEY,
  watch_rule_id BIGINT NOT NULL REFERENCES watch_rules (id) ON DELETE CASCADE,
  expediente_id BIGINT NOT NULL REFERENCES expedientes (id) ON DELETE CASCADE,
  acuerdo_idempotency_key CHAR(64) NOT NULL,
  matched_reason TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (watch_rule_id, acuerdo_idempotency_key)
);

-- 7. Registro de correos enviados (SES / Mailgun)
CREATE TABLE IF NOT EXISTS alert_logs (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
  expediente_numero VARCHAR(64) NOT NULL,
  matched_rule TEXT NOT NULL,
  recipient_email TEXT NOT NULL,
  provider VARCHAR(40) NOT NULL,
  subject TEXT NOT NULL,
  idempotency_key CHAR(64) NOT NULL UNIQUE,
  delivery_status TEXT NOT NULL
    CHECK (delivery_status IN ('ENVIADO','DUPLICADO_BLOQUEADO','FALLIDO')),
  sent_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_alert_logs_user_date
  ON alert_logs (user_id, sent_at DESC);

-- 8. Cola de fallos (failed_jobs para Laravel Horizon / Supervisor)
CREATE TABLE IF NOT EXISTS failed_jobs (
  id BIGSERIAL PRIMARY KEY,
  uuid UUID NOT NULL UNIQUE,
  connection TEXT NOT NULL,
  queue VARCHAR(64) NOT NULL,
  payload JSONB NOT NULL,
  exception TEXT NOT NULL,
  idempotency_key CHAR(64),
  failed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_failed_jobs_queue
  ON failed_jobs (queue, failed_at DESC);

-- =====================================================================
-- CONSULTAS DE TRATAMIENTO Y CRUCE DE DATOS (EJEMPLOS EN PRODUCCIÓN)
-- =====================================================================

-- A) Ingesta idempotente segura ante reintentos de red
/*
WITH guard AS (
  INSERT INTO idempotency_keys (fingerprint, scope, reference_id)
  VALUES ($6, 'INGEST_ACUERDO', $2)
  ON CONFLICT (fingerprint) DO UPDATE
    SET hits_blocked = idempotency_keys.hits_blocked + 1
  RETURNING (xmax = 0) AS inserted_new
)
INSERT INTO acuerdos (
  expediente_id, expediente_numero, fecha_publicacion, tipo, sintesis, idempotency_key
)
SELECT $1, $2, $3, $4, $5, $6
FROM guard
WHERE guard.inserted_new = TRUE
ON CONFLICT (idempotency_key, fecha_publicacion) DO NOTHING;
*/

-- B) Cruce rápido usando índices GIN en español + eliminación de duplicados
/*
SELECT
  w.id AS watch_rule_id,
  w.lawyer_email,
  w.channel,
  a.expediente_id,
  a.expediente_numero,
  a.idempotency_key,
  encode(digest(w.id || '|' || a.idempotency_key || '|' || w.lawyer_email, 'sha256'), 'hex') AS email_idempotency_key
FROM acuerdos a
JOIN watch_rules w
  ON w.is_active = TRUE
 AND (
      (w.match_type = 'EXPEDIENTE' AND a.expediente_numero = w.query_value)
   OR (w.match_type = 'PALABRA_CLAVE' AND a.search_vector @@ websearch_to_tsquery('spanish', w.query_value))
 )
LEFT JOIN rule_matches rm
  ON rm.watch_rule_id = w.id
 AND rm.acuerdo_idempotency_key = a.idempotency_key
WHERE a.fecha_publicacion >= CURRENT_DATE - INTERVAL '1 day'
  AND rm.id IS NULL;
*/
