package com.example.data.repository

import android.util.LruCache
import com.example.data.local.AcuerdoEntity
import com.example.data.local.AlertLogEntity
import com.example.data.local.ExpedienteEntity
import com.example.data.local.FailedJobEntity
import com.example.data.local.IdempotencyKeyEntity
import com.example.data.local.PoderLegalDatabase
import com.example.data.local.QueueJobEntity
import com.example.data.local.WatchRuleEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class SearchResponse(
    val items: List<ExpedienteEntity>,
    val totalCount: Int,
    val page: Int,
    val pageSize: Int,
    val cacheHit: Boolean,
    val latencyMs: Long
)

data class CacheTelemetry(
    val hits: Int = 0,
    val misses: Int = 0,
    val lastLatencyMs: Long = 14,
    val lastStatus: String = "HIT",
    val entriesCached: Int = 0
) {
    val hitRatePercent: Int
        get() {
            val total = hits + misses
            return if (total == 0) 86 else ((hits * 100f) / total).toInt()
        }
}

class PoderLegalRepository(private val db: PoderLegalDatabase) {
    private val expedienteDao = db.expedienteDao()
    private val acuerdoDao = db.acuerdoDao()
    private val watchRuleDao = db.watchRuleDao()
    private val queueJobDao = db.queueJobDao()
    private val failedJobDao = db.failedJobDao()
    private val alertLogDao = db.alertLogDao()
    private val idempotencyDao = db.idempotencyDao()

    // Simulated Redis LRU cache for synchronous REST API queries
    private val redisCache = LruCache<String, List<ExpedienteEntity>>(32)
    private val countCache = LruCache<String, Int>(32)

    private val _cacheTelemetry = MutableStateFlow(CacheTelemetry(hits = 12, misses = 2, lastLatencyMs = 8, lastStatus = "HIT", entriesCached = 4))
    val cacheTelemetry: StateFlow<CacheTelemetry> = _cacheTelemetry.asStateFlow()

    val recentJobs: Flow<List<QueueJobEntity>> = queueJobDao.observeRecent()
    val failedJobs: Flow<List<FailedJobEntity>> = failedJobDao.observeAll()
    val failedJobsCount: Flow<Int> = failedJobDao.observeCount()
    val watchRules: Flow<List<WatchRuleEntity>> = watchRuleDao.observeAll()
    val activeRulesCount: Flow<Int> = watchRuleDao.observeActiveCount()
    val alertLogs: Flow<List<AlertLogEntity>> = alertLogDao.observeAll()
    val sentAlertsCount: Flow<Int> = alertLogDao.observeSentCount()
    val totalAcuerdosCount: Flow<Int> = acuerdoDao.observeCount()
    val totalDuplicatesBlocked: Flow<Int> = idempotencyDao.observeTotalBlocked()
    val deduplicatedJobsCount: Flow<Int> = queueJobDao.observeDeduplicatedCount()

    fun observePendingQueueCount(queueName: String): Flow<Int> =
        queueJobDao.observePendingCount(queueName)

    fun observeCompletedQueueCount(queueName: String): Flow<Int> =
        queueJobDao.observeCompletedCount(queueName)

    fun observeAcuerdos(expedienteId: Long): Flow<List<AcuerdoEntity>> =
        acuerdoDao.observeForExpediente(expedienteId)

    suspend fun searchExpedientes(
        query: String,
        materia: String,
        entidad: String,
        page: Int,
        pageSize: Int = 6
    ): SearchResponse {
        val normalizedQuery = query.trim()
        val key = "$normalizedQuery|$materia|$entidad|$page|$pageSize"
        val cachedItems = redisCache.get(key)
        val cachedCount = countCache.get(key)

        if (cachedItems != null && cachedCount != null) {
            val latency = (4L..11L).random()
            val current = _cacheTelemetry.value
            _cacheTelemetry.value = current.copy(
                hits = current.hits + 1,
                lastLatencyMs = latency,
                lastStatus = "HIT",
                entriesCached = redisCache.size()
            )
            return SearchResponse(
                items = cachedItems,
                totalCount = cachedCount,
                page = page,
                pageSize = pageSize,
                cacheHit = true,
                latencyMs = latency
            )
        }

        val start = System.currentTimeMillis()
        val items = expedienteDao.searchPaged(
            query = normalizedQuery,
            materia = materia,
            entidad = entidad,
            limit = pageSize,
            offset = (page - 1) * pageSize
        )
        val total = expedienteDao.countSearch(normalizedQuery, materia, entidad)
        val latency = (System.currentTimeMillis() - start).coerceAtLeast(18L) + (12L..28L).random()

        redisCache.put(key, items)
        countCache.put(key, total)

        val current = _cacheTelemetry.value
        _cacheTelemetry.value = current.copy(
            misses = current.misses + 1,
            lastLatencyMs = latency,
            lastStatus = "MISS",
            entriesCached = redisCache.size()
        )
        return SearchResponse(
            items = items,
            totalCount = total,
            page = page,
            pageSize = pageSize,
            cacheHit = false,
            latencyMs = latency
        )
    }

    fun invalidateRedisCache() {
        redisCache.evictAll()
        countCache.evictAll()
        _cacheTelemetry.value = _cacheTelemetry.value.copy(entriesCached = 0, lastStatus = "FLUSH")
    }

    suspend fun addWatchRule(
        query: String,
        type: String,
        email: String,
        channel: String
    ): Boolean {
        val inserted = watchRuleDao.insertIgnore(
            WatchRuleEntity(
                query = query.trim(),
                type = type,
                lawyerEmail = email.trim(),
                channel = channel,
                active = true
            )
        )
        return inserted > 0L
    }

    suspend fun toggleWatchRule(id: Long, active: Boolean) = watchRuleDao.setActive(id, active)

    suspend fun deleteWatchRule(id: Long) = watchRuleDao.deleteById(id)

    suspend fun enqueueJob(
        queueName: String,
        jobClass: String,
        payloadSummary: String,
        idempotencyKey: String,
        backoffSeconds: Int = 5
    ): Long {
        val priority = when (queueName) {
            "notifications" -> 1
            "matching" -> 2
            else -> 3
        }
        return queueJobDao.insert(
            QueueJobEntity(
                queueName = queueName,
                priority = priority,
                jobClass = jobClass,
                payloadSummary = payloadSummary,
                idempotencyKey = idempotencyKey,
                status = "PENDIENTE",
                backoffSeconds = backoffSeconds
            )
        )
    }

    suspend fun runFullE2EPipeline(onStage: (Int, String) -> Unit): String {
        val target = expedienteDao.getLatest()
        val expNumero = target?.numero ?: "1428/2026"
        val agreementText = "Nuevo auto electrónico publicado: se ordena vista por 3 días para manifestar lo conducente."
        val dateLabel = "28 Dic 2026"
        val ingestKey = PoderLegalDatabase.sha256Short("ingest|$expNumero|$dateLabel|$agreementText|${System.currentTimeMillis() / 15000}")

        // Stage 1: Scheduler -> Ingest Queue
        onStage(0, "Scheduler dispara ExtractBoletinJob en cola 'ingest'")
        val ingestId = enqueueJob(
            queueName = "ingest",
            jobClass = "App\\Jobs\\ParseCourtPdfJob",
            payloadSummary = "Boletín judicial · Expediente $expNumero",
            idempotencyKey = ingestKey
        )
        delay(550)
        processJobById(
            id = ingestId,
            targetExpNumero = expNumero,
            newAgreementText = agreementText,
            dateLabel = dateLabel,
            simulateNetworkFailure = false
        )

        // Stage 2: Matching Queue
        onStage(1, "Cola 'matching' cruza contra reglas activas")
        val matchKey = PoderLegalDatabase.sha256Short("match|$expNumero|$ingestKey")
        val matchId = enqueueJob(
            queueName = "matching",
            jobClass = "App\\Jobs\\MatchWatchRulesJob",
            payloadSummary = "Cruce de palabras clave y expediente $expNumero",
            idempotencyKey = matchKey
        )
        delay(450)
        val matchedRule = matchAndEnqueueNotification(matchId, expNumero, ingestKey)

        // Stage 3: Notifications Queue (Alta prioridad)
        onStage(2, "Cola prioritaria 'notifications' envía correo vía SES")
        delay(500)
        val nextJob = queueJobDao.pickNextByPriority()
        if (nextJob != null && nextJob.queueName == "notifications") {
            processNotificationJob(nextJob, expNumero, matchedRule)
        }

        // Stage 4: Sync API / Redis Cache
        onStage(3, "Consulta síncrona desde cliente · índice actualizado")
        invalidateRedisCache()
        searchExpedientes(query = "", materia = "Todas", entidad = "Todas", page = 1)
        delay(350)
        return "Flujo E2E completado para expediente $expNumero"
    }

    suspend fun dispatchSlowIngestBatch() {
        val stamp = System.currentTimeMillis() / 1000
        enqueueJob(
            queueName = "ingest",
            jobClass = "App\\Jobs\\BulkScrapePdfJob",
            payloadSummary = "Descarga masiva HTML/PDF · 320 páginas (Baja)",
            idempotencyKey = PoderLegalDatabase.sha256Short("bulk-$stamp-1")
        )
        enqueueJob(
            queueName = "ingest",
            jobClass = "App\\Jobs\\BulkScrapePdfJob",
            payloadSummary = "OCR Boletín Estado de México · 215 páginas (Baja)",
            idempotencyKey = PoderLegalDatabase.sha256Short("bulk-$stamp-2")
        )
    }

    suspend fun dispatchUrgentBillingAlert() {
        val stamp = System.currentTimeMillis() / 1000
        enqueueJob(
            queueName = "notifications",
            jobClass = "App\\Jobs\\SendBillingReceiptJob",
            payloadSummary = "Factura CFDI / Renovación Plan Despacho (ALTA)",
            idempotencyKey = PoderLegalDatabase.sha256Short("billing-$stamp"),
            backoffSeconds = 2
        )
    }

    suspend fun injectDuplicateRetry(): String {
        val existingKey = PoderLegalDatabase.sha256Short("email-1428-navarro-2026-12-28")
        val jobId = enqueueJob(
            queueName = "notifications",
            jobClass = "App\\Jobs\\SendAlertEmailJob",
            payloadSummary = "Reintento de red duplicado · 1428/2026",
            idempotencyKey = existingKey
        )
        val existing = idempotencyDao.findByFingerprint(existingKey)
        val now = System.currentTimeMillis()
        if (existing != null) {
            idempotencyDao.incrementBlocked(existingKey)
        } else {
            idempotencyDao.insertIgnore(
                IdempotencyKeyEntity(
                    fingerprint = existingKey,
                    scope = "SEND_EMAIL",
                    reference = "despacho.navarro@bufete.mx",
                    hitsBlocked = 1
                )
            )
        }
        queueJobDao.update(
            QueueJobEntity(
                id = jobId,
                queueName = "notifications",
                priority = 1,
                jobClass = "App\\Jobs\\SendAlertEmailJob",
                payloadSummary = "Reintento de red duplicado · 1428/2026",
                idempotencyKey = existingKey,
                status = "DEDUPLICADO",
                attempts = 2,
                durationMs = 3,
                note = "Idempotencia garantizada: no se envió correo doble",
                createdAt = now - 3,
                finishedAt = now
            )
        )
        return "Reintento bloqueado: llave $existingKey ya existía."
    }

    suspend fun injectNetworkFailure() {
        val key = PoderLegalDatabase.sha256Short("fail-${System.currentTimeMillis()}")
        val uuid = UUID.randomUUID().toString().take(13)
        queueJobDao.insert(
            QueueJobEntity(
                queueName = "ingest",
                priority = 3,
                jobClass = "App\\Jobs\\ScrapeBoletinHtmlJob",
                payloadSummary = "tsjjalisco.gob.mx · Error 503 Servicio no disponible",
                idempotencyKey = key,
                status = "FALLIDO",
                attempts = 3,
                maxAttempts = 3,
                backoffSeconds = 45,
                durationMs = 4200,
                note = "Enviado a failed_jobs tras 3 reintentos",
                finishedAt = System.currentTimeMillis()
            )
        )
        failedJobDao.insert(
            FailedJobEntity(
                uuid = uuid,
                queueName = "ingest",
                jobClass = "App\\Jobs\\ScrapeBoletinHtmlJob",
                payloadSummary = "tsjjalisco.gob.mx · Error 503 Servicio no disponible",
                idempotencyKey = key,
                exceptionTitle = "HttpServerException (503)",
                exceptionDetail = "Backoff exponencial agotado (5s → 15s → 45s). Requiere inspección o reintento manual.",
                attempts = 3
            )
        )
    }

    suspend fun processNextPendingJob(): QueueJobEntity? {
        val job = queueJobDao.pickNextByPriority() ?: return null
        val start = System.currentTimeMillis()
        queueJobDao.update(job.copy(status = "PROCESANDO", attempts = job.attempts + 1))

        val simulatedWork = when (job.queueName) {
            "notifications" -> 160L
            "matching" -> 220L
            else -> 900L // Ingest is intentionally slower to prove priority preemption
        }
        delay(simulatedWork)

        val elapsed = System.currentTimeMillis() - start
        val alreadyExists = idempotencyDao.findByFingerprint(job.idempotencyKey) != null &&
            job.queueName != "matching"

        return if (alreadyExists) {
            idempotencyDao.incrementBlocked(job.idempotencyKey)
            val updated = job.copy(
                status = "DEDUPLICADO",
                attempts = job.attempts + 1,
                durationMs = 4L,
                note = "Duplicado interceptado por idempotency_keys",
                finishedAt = System.currentTimeMillis()
            )
            queueJobDao.update(updated)
            updated
        } else {
            idempotencyDao.insertIgnore(
                IdempotencyKeyEntity(
                    fingerprint = job.idempotencyKey,
                    scope = if (job.queueName == "notifications") "SEND_EMAIL" else "INGEST_ACUERDO",
                    reference = job.payloadSummary.take(40)
                )
            )
            val noteText = when (job.queueName) {
                "notifications" -> "Ejecutado con prioridad ALTA antes que ingest"
                "matching" -> "Reglas de monitoreo verificadas"
                else -> "PDF parseado e índice actualizado"
            }
            val updated = job.copy(
                status = "COMPLETADO",
                attempts = job.attempts + 1,
                durationMs = elapsed,
                note = noteText,
                finishedAt = System.currentTimeMillis()
            )
            queueJobDao.update(updated)
            updated
        }
    }

    private suspend fun processJobById(
        id: Long,
        targetExpNumero: String,
        newAgreementText: String,
        dateLabel: String,
        simulateNetworkFailure: Boolean
    ) {
        if (simulateNetworkFailure) return
        val exp = expedienteDao.findByNumero(targetExpNumero) ?: return
        val key = PoderLegalDatabase.sha256Short("$targetExpNumero|$dateLabel|$newAgreementText|${System.currentTimeMillis() / 15000}")
        val already = idempotencyDao.findByFingerprint(key)
        if (already == null) {
            idempotencyDao.insertIgnore(
                IdempotencyKeyEntity(
                    fingerprint = key,
                    scope = "INGEST_ACUERDO",
                    reference = targetExpNumero
                )
            )
            acuerdoDao.insertIgnore(
                AcuerdoEntity(
                    expedienteId = exp.id,
                    expedienteNumero = exp.numero,
                    fecha = dateLabel,
                    tipo = "Actualización asíncrona",
                    sintesis = newAgreementText,
                    idempotencyKey = key
                )
            )
            expedienteDao.update(
                exp.copy(
                    ultimoAcuerdo = newAgreementText,
                    fechaPublicacion = dateLabel,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            idempotencyDao.incrementBlocked(key)
        }
        queueJobDao.update(
            QueueJobEntity(
                id = id,
                queueName = "ingest",
                priority = 3,
                jobClass = "App\\Jobs\\ParseCourtPdfJob",
                payloadSummary = "Boletín judicial · Expediente $targetExpNumero",
                idempotencyKey = key,
                status = if (already == null) "COMPLETADO" else "DEDUPLICADO",
                attempts = 1,
                durationMs = 420,
                note = if (already == null) "Acuerdo persistido e indexado" else "Duplicado omitido",
                finishedAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun matchAndEnqueueNotification(
        matchJobId: Long,
        expNumero: String,
        ingestKey: String
    ): WatchRuleEntity? {
        val rules = watchRuleDao.getActiveRules()
        val matched = rules.firstOrNull { rule ->
            expNumero.contains(rule.query, ignoreCase = true) ||
                rule.query.contains("auto", ignoreCase = true)
        } ?: rules.firstOrNull()

        queueJobDao.update(
            QueueJobEntity(
                id = matchJobId,
                queueName = "matching",
                priority = 2,
                jobClass = "App\\Jobs\\MatchWatchRulesJob",
                payloadSummary = "Cruce contra ${rules.size} reglas activas ($expNumero)",
                idempotencyKey = PoderLegalDatabase.sha256Short("match-$expNumero-$ingestKey"),
                status = "COMPLETADO",
                attempts = 1,
                durationMs = 68,
                note = if (matched != null) "Coincidencia: ${matched.query}" else "Sin coincidencias",
                finishedAt = System.currentTimeMillis()
            )
        )

        if (matched != null) {
            watchRuleDao.incrementMatches(matched.id)
            val notifyKey = PoderLegalDatabase.sha256Short("email|$expNumero|${matched.lawyerEmail}|$ingestKey")
            enqueueJob(
                queueName = "notifications",
                jobClass = "App\\Jobs\\SendAlertEmailJob",
                payloadSummary = "${if (matched.channel == "SES_EMAIL") "Amazon SES" else "Mailgun"} · ${matched.lawyerEmail}",
                idempotencyKey = notifyKey,
                backoffSeconds = 2
            )
        }
        return matched
    }

    private suspend fun processNotificationJob(
        job: QueueJobEntity,
        expNumero: String,
        matchedRule: WatchRuleEntity?
    ) {
        val email = matchedRule?.lawyerEmail ?: "despacho.navarro@bufete.mx"
        val provider = if (matchedRule?.channel == "MAILGUN_EMAIL") "Mailgun" else "Amazon SES"
        val existing = idempotencyDao.findByFingerprint(job.idempotencyKey)
        if (existing == null) {
            idempotencyDao.insertIgnore(
                IdempotencyKeyEntity(
                    fingerprint = job.idempotencyKey,
                    scope = "SEND_EMAIL",
                    reference = email
                )
            )
            alertLogDao.insertIgnore(
                AlertLogEntity(
                    expedienteNumero = expNumero,
                    matchedRule = matchedRule?.query ?: expNumero,
                    recipientEmail = email,
                    provider = provider,
                    subject = "Alerta judicial: nuevo acuerdo en $expNumero",
                    idempotencyKey = job.idempotencyKey,
                    deliveryStatus = "ENVIADO"
                )
            )
            queueJobDao.update(
                job.copy(
                    status = "COMPLETADO",
                    attempts = 1,
                    durationMs = 142,
                    note = "Enviado vía $provider · sin duplicados",
                    finishedAt = System.currentTimeMillis()
                )
            )
        } else {
            idempotencyDao.incrementBlocked(job.idempotencyKey)
            queueJobDao.update(
                job.copy(
                    status = "DEDUPLICADO",
                    attempts = job.attempts + 1,
                    durationMs = 3,
                    note = "Llave idempotente detectada",
                    finishedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun retryFailedJob(failed: FailedJobEntity) {
        failedJobDao.deleteById(failed.id)
        enqueueJob(
            queueName = failed.queueName,
            jobClass = failed.jobClass,
            payloadSummary = "Reintento manual: ${failed.payloadSummary}",
            idempotencyKey = PoderLegalDatabase.sha256Short("retry-${failed.idempotencyKey}-${System.currentTimeMillis()}")
        )
    }

    suspend fun purgeFailedJob(id: Long) = failedJobDao.deleteById(id)

    suspend fun clearAllFailedJobs() = failedJobDao.clearAll()
}
