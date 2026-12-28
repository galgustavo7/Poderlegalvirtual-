package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "expedientes",
    indices = [
        Index(value = ["numero"], unique = true),
        Index(value = ["materia"]),
        Index(value = ["entidad"]),
        Index(value = ["updatedAt"])
    ]
)
data class ExpedienteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val numero: String,
    val juzgado: String,
    val entidad: String,
    val materia: String,
    val actor: String,
    val demandado: String,
    val estado: String,
    val ultimoAcuerdo: String,
    val fechaPublicacion: String,
    val fuenteUrl: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "acuerdos",
    indices = [
        Index(value = ["expedienteId"]),
        Index(value = ["idempotencyKey"], unique = true)
    ]
)
data class AcuerdoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expedienteId: Long,
    val expedienteNumero: String,
    val fecha: String,
    val tipo: String,
    val sintesis: String,
    val idempotencyKey: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "watch_rules",
    indices = [Index(value = ["query"], unique = true)]
)
data class WatchRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val type: String, // "EXPEDIENTE" | "PALABRA_CLAVE"
    val lawyerEmail: String,
    val channel: String, // "SES_EMAIL" | "MAILGUN_EMAIL"
    val active: Boolean = true,
    val matchCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "queue_jobs",
    indices = [
        Index(value = ["queueName"]),
        Index(value = ["status"]),
        Index(value = ["idempotencyKey"])
    ]
)
data class QueueJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val queueName: String, // "notifications" | "matching" | "ingest"
    val priority: Int, // 1 = Alta, 2 = Media, 3 = Baja
    val jobClass: String,
    val payloadSummary: String,
    val idempotencyKey: String,
    val status: String, // "PENDIENTE" | "PROCESANDO" | "COMPLETADO" | "DEDUPLICADO" | "FALLIDO"
    val attempts: Int = 0,
    val maxAttempts: Int = 3,
    val backoffSeconds: Int = 5,
    val durationMs: Long = 0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null
)

@Entity(
    tableName = "failed_jobs",
    indices = [Index(value = ["queueName"])]
)
data class FailedJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String,
    val queueName: String,
    val jobClass: String,
    val payloadSummary: String,
    val idempotencyKey: String,
    val exceptionTitle: String,
    val exceptionDetail: String,
    val attempts: Int,
    val failedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "alert_logs",
    indices = [Index(value = ["idempotencyKey"], unique = true)]
)
data class AlertLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expedienteNumero: String,
    val matchedRule: String,
    val recipientEmail: String,
    val provider: String, // "Amazon SES" | "Mailgun"
    val subject: String,
    val idempotencyKey: String,
    val deliveryStatus: String, // "ENVIADO" | "DUPLICADO_BLOQUEADO"
    val sentAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "idempotency_keys",
    indices = [Index(value = ["fingerprint"], unique = true)]
)
data class IdempotencyKeyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fingerprint: String,
    val scope: String, // "INGEST_ACUERDO" | "SEND_EMAIL"
    val reference: String,
    val hitsBlocked: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
