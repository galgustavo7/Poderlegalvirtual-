package com.example.data.local

object SqlSchemas {
    val mySqlScript: String = """
-- PoderLegalVirtual · MySQL 8.4+
-- Particionado anual + FULLTEXT + Idempotencia SHA-256

CREATE DATABASE IF NOT EXISTS poderlegalvirtual
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE poderlegalvirtual;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  email VARCHAR(190) NOT NULL,
  full_name VARCHAR(160) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  plan_tier ENUM('free','pro','despacho','enterprise') DEFAULT 'free',
  subscription_status ENUM('active','past_due','canceled') DEFAULT 'active',
  PRIMARY KEY (id),
  UNIQUE KEY uq_users_email (email)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS expedientes (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  numero VARCHAR(64) NOT NULL,
  juzgado VARCHAR(220) NOT NULL,
  entidad VARCHAR(80) NOT NULL,
  materia VARCHAR(60) NOT NULL,
  actor VARCHAR(255) NOT NULL,
  demandado VARCHAR(255) NOT NULL,
  estado VARCHAR(80) NOT NULL,
  ultimo_acuerdo TEXT NOT NULL,
  fecha_publicacion DATE NOT NULL,
  fuente_url VARCHAR(500) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_expedientes_numero (numero),
  KEY idx_exp_materia_entidad (materia, entidad, fecha_publicacion),
  FULLTEXT KEY ft_exp_busqueda (numero, juzgado, actor, demandado, ultimo_acuerdo)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS acuerdos (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  expediente_id BIGINT UNSIGNED NOT NULL,
  expediente_numero VARCHAR(64) NOT NULL,
  fecha_publicacion DATE NOT NULL,
  tipo VARCHAR(100) NOT NULL,
  sintesis TEXT NOT NULL,
  idempotency_key CHAR(64) NOT NULL,
  raw_payload JSON NULL,
  PRIMARY KEY (id, fecha_publicacion),
  UNIQUE KEY uq_acuerdos_idemp_fecha (idempotency_key, fecha_publicacion),
  KEY idx_acuerdos_exp_fecha (expediente_id, fecha_publicacion),
  FULLTEXT KEY ft_acuerdos_sintesis (tipo, sintesis)
) ENGINE=InnoDB
PARTITION BY RANGE (YEAR(fecha_publicacion)) (
  PARTITION p2025 VALUES LESS THAN (2026),
  PARTITION p2026 VALUES LESS THAN (2027),
  PARTITION p2027 VALUES LESS THAN (2028),
  PARTITION pmax  VALUES LESS THAN MAXVALUE
);

CREATE TABLE IF NOT EXISTS watch_rules (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  match_type ENUM('EXPEDIENTE','PALABRA_CLAVE') NOT NULL,
  query_value VARCHAR(190) NOT NULL,
  lawyer_email VARCHAR(190) NOT NULL,
  channel ENUM('SES_EMAIL','MAILGUN_EMAIL') DEFAULT 'SES_EMAIL',
  is_active TINYINT(1) DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uq_watch_user_rule (user_id, match_type, query_value),
  KEY idx_watch_active (is_active, match_type, query_value)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS idempotency_keys (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  fingerprint CHAR(64) NOT NULL,
  scope ENUM('INGEST_ACUERDO','MATCH_RULE','SEND_EMAIL','BILLING_RECEIPT') NOT NULL,
  reference_id VARCHAR(190) NOT NULL,
  hits_blocked INT UNSIGNED DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uq_idempotency_fingerprint (fingerprint)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS rule_matches (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  watch_rule_id BIGINT UNSIGNED NOT NULL,
  expediente_id BIGINT UNSIGNED NOT NULL,
  acuerdo_idempotency_key CHAR(64) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_match_dedup (watch_rule_id, acuerdo_idempotency_key)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS alert_logs (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  expediente_numero VARCHAR(64) NOT NULL,
  recipient_email VARCHAR(190) NOT NULL,
  provider VARCHAR(40) NOT NULL,
  idempotency_key CHAR(64) NOT NULL,
  delivery_status ENUM('ENVIADO','DUPLICADO_BLOQUEADO','FALLIDO') NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_alert_idempotency (idempotency_key)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS failed_jobs (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  uuid VARCHAR(64) NOT NULL,
  queue VARCHAR(64) NOT NULL,
  payload LONGTEXT NOT NULL,
  exception LONGTEXT NOT NULL,
  failed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uq_failed_uuid (uuid),
  KEY idx_failed_queue (queue, failed_at)
) ENGINE=InnoDB;
    """.trimIndent()

    val postgreSqlScript: String = """
-- PoderLegalVirtual · PostgreSQL 17+
-- Particionado declarativo + GIN español (tsvector) + pg_trgm

CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE IF NOT EXISTS users (
  id BIGSERIAL PRIMARY KEY,
  email TEXT NOT NULL UNIQUE,
  full_name TEXT NOT NULL,
  password_hash TEXT NOT NULL,
  plan_tier TEXT NOT NULL DEFAULT 'free'
    CHECK (plan_tier IN ('free','pro','despacho','enterprise')),
  subscription_status TEXT NOT NULL DEFAULT 'active'
);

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
  search_vector tsvector GENERATED ALWAYS AS (
    to_tsvector('spanish',
      coalesce(numero,'') || ' ' || coalesce(juzgado,'') || ' ' ||
      coalesce(actor,'') || ' ' || coalesce(demandado,'') || ' ' ||
      coalesce(ultimo_acuerdo,'')
    )
  ) STORED
);
CREATE INDEX IF NOT EXISTS idx_exp_gin ON expedientes USING GIN (search_vector);
CREATE INDEX IF NOT EXISTS idx_exp_trgm ON expedientes USING GIN (numero gin_trgm_ops);

CREATE TABLE IF NOT EXISTS acuerdos (
  id BIGSERIAL NOT NULL,
  expediente_id BIGINT NOT NULL REFERENCES expedientes(id) ON DELETE CASCADE,
  expediente_numero VARCHAR(64) NOT NULL,
  fecha_publicacion DATE NOT NULL,
  tipo VARCHAR(100) NOT NULL,
  sintesis TEXT NOT NULL,
  idempotency_key CHAR(64) NOT NULL,
  raw_payload JSONB,
  search_vector tsvector GENERATED ALWAYS AS (
    to_tsvector('spanish', coalesce(tipo,'') || ' ' || coalesce(sintesis,''))
  ) STORED,
  PRIMARY KEY (id, fecha_publicacion),
  UNIQUE (idempotency_key, fecha_publicacion)
) PARTITION BY RANGE (fecha_publicacion);

CREATE TABLE IF NOT EXISTS acuerdos_2026 PARTITION OF acuerdos
  FOR VALUES FROM ('2026-01-01') TO ('2027-01-01');
CREATE TABLE IF NOT EXISTS acuerdos_2027 PARTITION OF acuerdos
  FOR VALUES FROM ('2027-01-01') TO ('2028-01-01');
CREATE INDEX IF NOT EXISTS idx_acuerdos_gin ON acuerdos USING GIN (search_vector);

CREATE TABLE IF NOT EXISTS watch_rules (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  match_type TEXT CHECK (match_type IN ('EXPEDIENTE','PALABRA_CLAVE')),
  query_value TEXT NOT NULL,
  lawyer_email TEXT NOT NULL,
  channel TEXT DEFAULT 'SES_EMAIL',
  is_active BOOLEAN DEFAULT TRUE,
  UNIQUE (user_id, match_type, query_value)
);
CREATE INDEX IF NOT EXISTS idx_watch_active
  ON watch_rules (match_type, query_value) WHERE is_active = TRUE;

CREATE TABLE IF NOT EXISTS idempotency_keys (
  id BIGSERIAL PRIMARY KEY,
  fingerprint CHAR(64) NOT NULL UNIQUE,
  scope TEXT NOT NULL,
  reference_id TEXT NOT NULL,
  hits_blocked INTEGER DEFAULT 0
);

CREATE TABLE IF NOT EXISTS rule_matches (
  id BIGSERIAL PRIMARY KEY,
  watch_rule_id BIGINT REFERENCES watch_rules(id) ON DELETE CASCADE,
  expediente_id BIGINT REFERENCES expedientes(id) ON DELETE CASCADE,
  acuerdo_idempotency_key CHAR(64) NOT NULL,
  UNIQUE (watch_rule_id, acuerdo_idempotency_key)
);

CREATE TABLE IF NOT EXISTS alert_logs (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT REFERENCES users(id) ON DELETE CASCADE,
  expediente_numero VARCHAR(64) NOT NULL,
  recipient_email TEXT NOT NULL,
  provider VARCHAR(40) NOT NULL,
  idempotency_key CHAR(64) NOT NULL UNIQUE,
  delivery_status TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS failed_jobs (
  id BIGSERIAL PRIMARY KEY,
  uuid UUID NOT NULL UNIQUE,
  queue VARCHAR(64) NOT NULL,
  payload JSONB NOT NULL,
  exception TEXT NOT NULL,
  failed_at TIMESTAMPTZ DEFAULT NOW()
);
    """.trimIndent()

    val crossMatchQueries: String = """
-- CRUCE DE DATOS (PostgreSQL 17 · Cola matching -> notifications)
SELECT
  w.id AS watch_rule_id,
  w.lawyer_email,
  w.channel,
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

-- CRUCE DE DATOS (MySQL 8.4 · FULLTEXT NATURAL LANGUAGE)
SELECT
  w.id AS watch_rule_id,
  w.lawyer_email,
  a.expediente_numero,
  SHA2(CONCAT(w.id, '|', a.idempotency_key, '|', w.lawyer_email), 256) AS email_idempotency_key
FROM acuerdos a
INNER JOIN watch_rules w
  ON w.is_active = 1
 AND (
      (w.match_type = 'EXPEDIENTE' AND a.expediente_numero = w.query_value)
   OR (w.match_type = 'PALABRA_CLAVE' AND MATCH(a.tipo, a.sintesis) AGAINST (w.query_value IN NATURAL LANGUAGE MODE))
 )
LEFT JOIN rule_matches rm
  ON rm.watch_rule_id = w.id
 AND rm.acuerdo_idempotency_key = a.idempotency_key
WHERE a.fecha_publicacion >= CURDATE() - INTERVAL 1 DAY
  AND rm.id IS NULL;

-- Estrategia recomendada:
-- • PostgreSQL 17: ideal para cruce analítico masivo (GIN + pg_trgm + JSONB)
-- • MySQL 8.4: excelente para lectura/escritura OLTP de API y facturación
-- Ambos comparten fingerprint SHA-256 para evitar duplicados en reintentos.
    """.trimIndent()
}
