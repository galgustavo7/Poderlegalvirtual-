-- =====================================================================
-- PoderLegalVirtual — Esquema de Producción para MySQL 8.4+
-- Tratamiento masivo de expedientes, acuerdos, cruce de reglas,
-- colas prioritarias e idempotencia (SHA-256).
-- =====================================================================

CREATE DATABASE IF NOT EXISTS poderlegalvirtual
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE poderlegalvirtual;

-- 1. Usuarios y suscripciones (Capa API / Auth / Billing)
CREATE TABLE IF NOT EXISTS users (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  email VARCHAR(190) NOT NULL,
  full_name VARCHAR(160) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  plan_tier ENUM('free','pro','despacho','enterprise') NOT NULL DEFAULT 'free',
  subscription_status ENUM('active','past_due','canceled') NOT NULL DEFAULT 'active',
  max_watch_rules INT UNSIGNED NOT NULL DEFAULT 25,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uq_users_email (email),
  KEY idx_users_plan_status (plan_tier, subscription_status)
) ENGINE=InnoDB;

-- 2. Expedientes judiciales (índice compuesto + FULLTEXT)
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
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uq_expedientes_numero (numero),
  KEY idx_exp_materia_entidad_fecha (materia, entidad, fecha_publicacion),
  KEY idx_exp_estado (estado),
  FULLTEXT KEY ft_exp_busqueda (numero, juzgado, actor, demandado, ultimo_acuerdo)
) ENGINE=InnoDB;

-- 3. Acuerdos publicados (particionado por año de publicación)
-- Nota: en MySQL la columna de partición debe formar parte de PRIMARY / UNIQUE KEY.
CREATE TABLE IF NOT EXISTS acuerdos (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  expediente_id BIGINT UNSIGNED NOT NULL,
  expediente_numero VARCHAR(64) NOT NULL,
  fecha_publicacion DATE NOT NULL,
  tipo VARCHAR(100) NOT NULL,
  sintesis TEXT NOT NULL,
  idempotency_key CHAR(64) NOT NULL,
  raw_payload JSON NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id, fecha_publicacion),
  UNIQUE KEY uq_acuerdos_idemp_fecha (idempotency_key, fecha_publicacion),
  KEY idx_acuerdos_exp_fecha (expediente_id, fecha_publicacion),
  KEY idx_acuerdos_numero (expediente_numero),
  FULLTEXT KEY ft_acuerdos_sintesis (tipo, sintesis)
) ENGINE=InnoDB
PARTITION BY RANGE (YEAR(fecha_publicacion)) (
  PARTITION p2024 VALUES LESS THAN (2025),
  PARTITION p2025 VALUES LESS THAN (2026),
  PARTITION p2026 VALUES LESS THAN (2027),
  PARTITION p2027 VALUES LESS THAN (2028),
  PARTITION pmax  VALUES LESS THAN MAXVALUE
);

-- 4. Reglas de monitoreo para cruce automático (cola matching)
CREATE TABLE IF NOT EXISTS watch_rules (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  match_type ENUM('EXPEDIENTE','PALABRA_CLAVE') NOT NULL,
  query_value VARCHAR(190) NOT NULL,
  lawyer_email VARCHAR(190) NOT NULL,
  channel ENUM('SES_EMAIL','MAILGUN_EMAIL') NOT NULL DEFAULT 'SES_EMAIL',
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  match_count INT UNSIGNED NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uq_watch_user_rule (user_id, match_type, query_value),
  KEY idx_watch_active_type (is_active, match_type, query_value),
  CONSTRAINT fk_watch_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 5. Registro maestro de idempotencia (evita duplicados en reintentos)
CREATE TABLE IF NOT EXISTS idempotency_keys (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  fingerprint CHAR(64) NOT NULL,
  scope ENUM('INGEST_ACUERDO','MATCH_RULE','SEND_EMAIL','BILLING_RECEIPT') NOT NULL,
  reference_id VARCHAR(190) NOT NULL,
  hits_blocked INT UNSIGNED NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uq_idempotency_fingerprint (fingerprint),
  KEY idx_idempotency_scope (scope, created_at)
) ENGINE=InnoDB;

-- 6. Bitácora de coincidencias (resultado del cruce de datos)
CREATE TABLE IF NOT EXISTS rule_matches (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  watch_rule_id BIGINT UNSIGNED NOT NULL,
  expediente_id BIGINT UNSIGNED NOT NULL,
  acuerdo_idempotency_key CHAR(64) NOT NULL,
  matched_reason VARCHAR(120) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uq_match_dedup (watch_rule_id, acuerdo_idempotency_key),
  KEY idx_match_exp (expediente_id),
  CONSTRAINT fk_match_rule FOREIGN KEY (watch_rule_id) REFERENCES watch_rules (id) ON DELETE CASCADE,
  CONSTRAINT fk_match_exp FOREIGN KEY (expediente_id) REFERENCES expedientes (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 7. Alertas enviadas vía proveedor externo (SES / Mailgun)
CREATE TABLE IF NOT EXISTS alert_logs (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  expediente_numero VARCHAR(64) NOT NULL,
  matched_rule VARCHAR(190) NOT NULL,
  recipient_email VARCHAR(190) NOT NULL,
  provider VARCHAR(40) NOT NULL,
  subject VARCHAR(255) NOT NULL,
  idempotency_key CHAR(64) NOT NULL,
  delivery_status ENUM('ENVIADO','DUPLICADO_BLOQUEADO','FALLIDO') NOT NULL,
  sent_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uq_alert_idempotency (idempotency_key),
  KEY idx_alert_user_date (user_id, sent_at),
  CONSTRAINT fk_alert_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 8. Colas de auditoría y failed_jobs (compatible con Laravel Horizon / Supervisor)
CREATE TABLE IF NOT EXISTS failed_jobs (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  uuid VARCHAR(64) NOT NULL,
  connection TEXT NOT NULL,
  queue VARCHAR(64) NOT NULL,
  payload LONGTEXT NOT NULL,
  exception LONGTEXT NOT NULL,
  idempotency_key CHAR(64) NULL,
  failed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uq_failed_jobs_uuid (uuid),
  KEY idx_failed_jobs_queue (queue, failed_at)
) ENGINE=InnoDB;

-- =====================================================================
-- CONSULTAS DE TRATAMIENTO Y CRUCE DE DATOS (EJEMPLOS EN PRODUCCIÓN)
-- =====================================================================

-- A) Ingesta idempotente de un nuevo acuerdo (sin duplicados en reintentos)
-- Parámetros en app/worker: :exp_id, :exp_num, :fecha, :tipo, :sintesis, :hash_sha256
/*
INSERT IGNORE INTO idempotency_keys (fingerprint, scope, reference_id)
VALUES (:hash_sha256, 'INGEST_ACUERDO', :exp_num);

INSERT IGNORE INTO acuerdos (
  expediente_id, expediente_numero, fecha_publicacion, tipo, sintesis, idempotency_key
) VALUES (
  :exp_id, :exp_num, :fecha, :tipo, :sintesis, :hash_sha256
);
*/

-- B) Cruce masivo: nuevos acuerdos vs. reglas activas por EXPEDIENTE o PALABRA_CLAVE
/*
SELECT
  w.id AS watch_rule_id,
  w.lawyer_email,
  w.channel,
  a.expediente_id,
  a.expediente_numero,
  a.idempotency_key,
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
*/
