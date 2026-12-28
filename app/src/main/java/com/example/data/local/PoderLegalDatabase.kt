package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.security.MessageDigest

@Database(
    entities = [
        ExpedienteEntity::class,
        AcuerdoEntity::class,
        WatchRuleEntity::class,
        QueueJobEntity::class,
        FailedJobEntity::class,
        AlertLogEntity::class,
        IdempotencyKeyEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PoderLegalDatabase : RoomDatabase() {
    abstract fun expedienteDao(): ExpedienteDao
    abstract fun acuerdoDao(): AcuerdoDao
    abstract fun watchRuleDao(): WatchRuleDao
    abstract fun queueJobDao(): QueueJobDao
    abstract fun failedJobDao(): FailedJobDao
    abstract fun alertLogDao(): AlertLogDao
    abstract fun idempotencyDao(): IdempotencyDao

    companion object {
        @Volatile
        private var INSTANCE: PoderLegalDatabase? = null

        private val seedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun sha256Short(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            return digest.joinToString("") { "%02x".format(it) }.take(16)
        }

        fun getInstance(context: Context): PoderLegalDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    PoderLegalDatabase::class.java,
                    "poder_legal_virtual.db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            seedScope.launch {
                                INSTANCE?.let { prepopulate(it) }
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                // Ensure seeded if DB existed empty
                seedScope.launch {
                    if (instance.expedienteDao().countAll() == 0) {
                        prepopulate(instance)
                    }
                }
                instance
            }
        }

        private suspend fun prepopulate(db: PoderLegalDatabase) {
            val now = System.currentTimeMillis()
            val seedCases = listOf(
                ExpedienteEntity(
                    numero = "1428/2026",
                    juzgado = "Juzgado 14° Civil de la CDMX",
                    entidad = "CDMX",
                    materia = "Civil",
                    actor = "Inmobiliaria Reforma Norte S.A.",
                    demandado = "Constructora Valle Central",
                    estado = "En instrucción",
                    ultimoAcuerdo = "Se admite prueba pericial contable y se fija audiencia para el 14 de enero.",
                    fechaPublicacion = "28 Dic 2026",
                    fuenteUrl = "boletin.pjcdmx.gob.mx/lista/2026-12-28",
                    updatedAt = now - 1000L * 60 * 18
                ),
                ExpedienteEntity(
                    numero = "0892/2026",
                    juzgado = "Juzgado 3° Mercantil de Jalisco",
                    entidad = "Jalisco",
                    materia = "Mercantil",
                    actor = "Financiera Occidente S.A.P.I.",
                    demandado = "Logística Tapatía S. de R.L.",
                    estado = "Sentencia dictada",
                    ultimoAcuerdo = "Auto que ordena requerimiento de pago en ejecución de pagaré mercantil.",
                    fechaPublicacion = "28 Dic 2026",
                    fuenteUrl = "cjj.gob.mx/boletin/mercantil-03",
                    updatedAt = now - 1000L * 60 * 42
                ),
                ExpedienteEntity(
                    numero = "2104/2026",
                    juzgado = "Tribunal Laboral Federal Región Norte",
                    entidad = "Nuevo León",
                    materia = "Laboral",
                    actor = "Sindicato Industrial de Regiomontana",
                    demandado = "Aceros del Noreste S.A.",
                    estado = "Audiencia preliminar",
                    ultimoAcuerdo = "Se tiene por contestada la demanda y se corre traslado a la parte actora.",
                    fechaPublicacion = "27 Dic 2026",
                    fuenteUrl = "pjf.gob.mx/laboral/nl/2026-12-27",
                    updatedAt = now - 1000L * 60 * 95
                ),
                ExpedienteEntity(
                    numero = "0457/2026",
                    juzgado = "Juzgado 2° de Distrito en Amparo CDMX",
                    entidad = "CDMX",
                    materia = "Amparo",
                    actor = "Energía Limpia del Bajío S.A.",
                    demandado = "Comisión Reguladora de Infraestructura",
                    estado = "Suspensión definitiva",
                    ultimoAcuerdo = "Se concede suspensión definitiva previa exhibición de garantía bilateral.",
                    fechaPublicacion = "27 Dic 2026",
                    fuenteUrl = "sise.cjf.gob.mx/amparo/0457-2026",
                    updatedAt = now - 1000L * 60 * 140
                ),
                ExpedienteEntity(
                    numero = "3115/2025",
                    juzgado = "Juzgado 7° Civil de Puebla",
                    entidad = "Puebla",
                    materia = "Civil",
                    actor = "María Elena Domínguez Vega",
                    demandado = "Banco Regional del Sur",
                    estado = "Alegatos",
                    ultimoAcuerdo = "Concluido el periodo probatorio; se abre plazo de cinco días para alegatos.",
                    fechaPublicacion = "26 Dic 2026",
                    fuenteUrl = "pjpuebla.gob.mx/listas/civil-07",
                    updatedAt = now - 1000L * 60 * 240
                ),
                ExpedienteEntity(
                    numero = "1179/2026",
                    juzgado = "Juzgado de Control Oral EdoMéx",
                    entidad = "Estado de México",
                    materia = "Penal",
                    actor = "Ministerio Público Adscrito",
                    demandado = "Causa Reservada MP-1179",
                    estado = "Vinculación a proceso",
                    ultimoAcuerdo = "Se ratifican medidas cautelares de presentación periódica y cierre complementario.",
                    fechaPublicacion = "26 Dic 2026",
                    fuenteUrl = "pjedomex.gob.mx/penal/control-toluca",
                    updatedAt = now - 1000L * 60 * 320
                ),
                ExpedienteEntity(
                    numero = "0614/2026",
                    juzgado = "Juzgado 9° Mercantil de la CDMX",
                    entidad = "CDMX",
                    materia = "Mercantil",
                    actor = "Arrendadora Tecnológica MX",
                    demandado = "Grupo Editorial Metropolitano",
                    estado = "Ejecución",
                    ultimoAcuerdo = "Gírese exhorto electrónico al Registro Público para anotación preventiva.",
                    fechaPublicacion = "25 Dic 2026",
                    fuenteUrl = "boletin.pjcdmx.gob.mx/mercantil/09",
                    updatedAt = now - 1000L * 60 * 500
                ),
                ExpedienteEntity(
                    numero = "1833/2026",
                    juzgado = "Juzgado 1° Familiar de Nuevo León",
                    entidad = "Nuevo León",
                    materia = "Civil",
                    actor = "Roberto Salinas Morales",
                    demandado = "Patricia Herrera Luna",
                    estado = "En instrucción",
                    ultimoAcuerdo = "Se aprueba convenio parcial de convivencia supervisada y pensión provisional.",
                    fechaPublicacion = "24 Dic 2026",
                    fuenteUrl = "pjenl.gob.mx/boletin/familiar-01",
                    updatedAt = now - 1000L * 60 * 780
                ),
                ExpedienteEntity(
                    numero = "0921/2026",
                    juzgado = "Juzgado 4° de Distrito Jalisco",
                    entidad = "Jalisco",
                    materia = "Amparo",
                    actor = "Comercializadora Pacífico Verde",
                    demandado = "Autoridad Aduanera Manzanillo",
                    estado = "En revisión",
                    ultimoAcuerdo = "Se tiene por interpuesto recurso de revisión fiscal; remítase al Tribunal Colegiado.",
                    fechaPublicacion = "23 Dic 2026",
                    fuenteUrl = "sise.cjf.gob.mx/amparo/0921-2026",
                    updatedAt = now - 1000L * 60 * 960
                ),
                ExpedienteEntity(
                    numero = "2740/2026",
                    juzgado = "Tribunal Laboral Local EdoMéx",
                    entidad = "Estado de México",
                    materia = "Laboral",
                    actor = "Carlos Alberto Méndez Ortiz",
                    demandado = "Distribuidora Nacional del Centro",
                    estado = "Conciliación",
                    ultimoAcuerdo = "Se reprograma audiencia de juicio por exhibición de constancia de incapacidad.",
                    fechaPublicacion = "22 Dic 2026",
                    fuenteUrl = "pjedomex.gob.mx/laboral/naucalpan",
                    updatedAt = now - 1000L * 60 * 1240
                ),
                ExpedienteEntity(
                    numero = "0508/2026",
                    juzgado = "Juzgado 5° Mercantil de Puebla",
                    entidad = "Puebla",
                    materia = "Mercantil",
                    actor = "Proveedora Automotriz Angelópolis",
                    demandado = "Sistemas de Ensamble Oriental",
                    estado = "En instrucción",
                    ultimoAcuerdo = "Agréguese informe bancario rendido en cumplimiento de requerimiento judicial.",
                    fechaPublicacion = "21 Dic 2026",
                    fuenteUrl = "pjpuebla.gob.mx/listas/mercantil-05",
                    updatedAt = now - 1000L * 60 * 1500
                ),
                ExpedienteEntity(
                    numero = "1690/2026",
                    juzgado = "Juzgado 11° Civil de Jalisco",
                    entidad = "Jalisco",
                    materia = "Civil",
                    actor = "Desarrolladora Lago Dorado S.A.",
                    demandado = "Estudio Arquitectónico Zapopan",
                    estado = "Sentencia dictada",
                    ultimoAcuerdo = "Se publica resolución definitiva absolviendo de daños morales y condenando costas.",
                    fechaPublicacion = "20 Dic 2026",
                    fuenteUrl = "cjj.gob.mx/boletin/civil-11",
                    updatedAt = now - 1000L * 60 * 1820
                )
            )

            seedCases.forEach { caseEntity ->
                val id = db.expedienteDao().insert(caseEntity)
                val finalId = if (id > 0) id else db.expedienteDao().findByNumero(caseEntity.numero)?.id ?: 0L
                if (finalId > 0) {
                    val key1 = sha256Short("${caseEntity.numero}|${caseEntity.fechaPublicacion}|${caseEntity.ultimoAcuerdo}")
                    db.acuerdoDao().insertIgnore(
                        AcuerdoEntity(
                            expedienteId = finalId,
                            expedienteNumero = caseEntity.numero,
                            fecha = caseEntity.fechaPublicacion,
                            tipo = "Acuerdo de publicación",
                            sintesis = caseEntity.ultimoAcuerdo,
                            idempotencyKey = key1,
                            createdAt = caseEntity.updatedAt
                        )
                    )
                    db.idempotencyDao().insertIgnore(
                        IdempotencyKeyEntity(
                            fingerprint = key1,
                            scope = "INGEST_ACUERDO",
                            reference = caseEntity.numero
                        )
                    )
                    val prevKey = sha256Short("${caseEntity.numero}|prev|admision")
                    db.acuerdoDao().insertIgnore(
                        AcuerdoEntity(
                            expedienteId = finalId,
                            expedienteNumero = caseEntity.numero,
                            fecha = "10 Dic 2026",
                            tipo = "Auto de radicación",
                            sintesis = "Se radica expediente en el libro de gobierno y se ordena notificación personal.",
                            idempotencyKey = prevKey,
                            createdAt = caseEntity.updatedAt - 1000L * 60 * 60 * 48
                        )
                    )
                }
            }

            // Seed Watch Rules
            db.watchRuleDao().insertIgnore(
                WatchRuleEntity(
                    query = "1428/2026",
                    type = "EXPEDIENTE",
                    lawyerEmail = "despacho.navarro@bufete.mx",
                    channel = "SES_EMAIL",
                    active = true,
                    matchCount = 2
                )
            )
            db.watchRuleDao().insertIgnore(
                WatchRuleEntity(
                    query = "suspensión definitiva",
                    type = "PALABRA_CLAVE",
                    lawyerEmail = "amparos@legalcorp.mx",
                    channel = "MAILGUN_EMAIL",
                    active = true,
                    matchCount = 1
                )
            )
            db.watchRuleDao().insertIgnore(
                WatchRuleEntity(
                    query = "0892/2026",
                    type = "EXPEDIENTE",
                    lawyerEmail = "cobranza@occidente.mx",
                    channel = "SES_EMAIL",
                    active = true,
                    matchCount = 1
                )
            )

            // Seed Completed Jobs & One Deduplicated Example
            val seedJobs = listOf(
                QueueJobEntity(
                    queueName = "ingest",
                    priority = 3,
                    jobClass = "App\\Jobs\\ParseCourtPdfJob",
                    payloadSummary = "PJCDMX Boletín 28-Dic · 148 acuerdos",
                    idempotencyKey = sha256Short("ingest-cdmx-2026-12-28"),
                    status = "COMPLETADO",
                    attempts = 1,
                    durationMs = 2840,
                    note = "Parseado e indexado en Meilisearch",
                    createdAt = now - 1000L * 60 * 30,
                    finishedAt = now - 1000L * 60 * 29
                ),
                QueueJobEntity(
                    queueName = "matching",
                    priority = 2,
                    jobClass = "App\\Jobs\\MatchWatchRulesJob",
                    payloadSummary = "Cruce contra 3 reglas activas (1428/2026)",
                    idempotencyKey = sha256Short("match-1428-2026-12-28"),
                    status = "COMPLETADO",
                    attempts = 1,
                    durationMs = 112,
                    note = "1 coincidencia detectada",
                    createdAt = now - 1000L * 60 * 28,
                    finishedAt = now - 1000L * 60 * 28
                ),
                QueueJobEntity(
                    queueName = "notifications",
                    priority = 1,
                    jobClass = "App\\Jobs\\SendAlertEmailJob",
                    payloadSummary = "SES · despacho.navarro@bufete.mx (1428/2026)",
                    idempotencyKey = sha256Short("email-1428-navarro-2026-12-28"),
                    status = "COMPLETADO",
                    attempts = 1,
                    durationMs = 185,
                    note = "Prioridad ALTA · No bloqueado por ingest",
                    createdAt = now - 1000L * 60 * 27,
                    finishedAt = now - 1000L * 60 * 27
                ),
                QueueJobEntity(
                    queueName = "notifications",
                    priority = 1,
                    jobClass = "App\\Jobs\\SendAlertEmailJob",
                    payloadSummary = "Reintento de red · 1428/2026",
                    idempotencyKey = sha256Short("email-1428-navarro-2026-12-28"),
                    status = "DEDUPLICADO",
                    attempts = 2,
                    durationMs = 4,
                    note = "Bloqueado por llave de idempotencia",
                    createdAt = now - 1000L * 60 * 26,
                    finishedAt = now - 1000L * 60 * 26
                )
            )
            seedJobs.forEach { db.queueJobDao().insert(it) }

            // Seed one failed job for immediate dead-letter inspection
            db.failedJobDao().insert(
                FailedJobEntity(
                    uuid = "f8c4-a92e-41b0",
                    queueName = "ingest",
                    jobClass = "App\\Jobs\\ScrapeBoletinHtmlJob",
                    payloadSummary = "pjpuebla.gob.mx/boletin · timeout HTTP 504",
                    idempotencyKey = sha256Short("ingest-puebla-timeout"),
                    exceptionTitle = "ConnectionTimeoutException",
                    exceptionDetail = "El servidor del tribunal tardó >30s tras 3 reintentos con backoff (5s, 15s, 45s).",
                    attempts = 3,
                    failedAt = now - 1000L * 60 * 14
                )
            )

            // Seed Alert Logs
            val alertKey1 = sha256Short("email-1428-navarro-2026-12-28")
            db.alertLogDao().insertIgnore(
                AlertLogEntity(
                    expedienteNumero = "1428/2026",
                    matchedRule = "1428/2026",
                    recipientEmail = "despacho.navarro@bufete.mx",
                    provider = "Amazon SES",
                    subject = "Nuevo acuerdo en expediente 1428/2026",
                    idempotencyKey = alertKey1,
                    deliveryStatus = "ENVIADO",
                    sentAt = now - 1000L * 60 * 27
                )
            )
            db.idempotencyDao().insertIgnore(
                IdempotencyKeyEntity(
                    fingerprint = alertKey1,
                    scope = "SEND_EMAIL",
                    reference = "despacho.navarro@bufete.mx",
                    hitsBlocked = 1
                )
            )
            val alertKey2 = sha256Short("email-0457-legalcorp-2026-12-27")
            db.alertLogDao().insertIgnore(
                AlertLogEntity(
                    expedienteNumero = "0457/2026",
                    matchedRule = "suspensión definitiva",
                    recipientEmail = "amparos@legalcorp.mx",
                    provider = "Mailgun",
                    subject = "Coincidencia: suspensión definitiva (0457/2026)",
                    idempotencyKey = alertKey2,
                    deliveryStatus = "ENVIADO",
                    sentAt = now - 1000L * 60 * 120
                )
            )
            db.idempotencyDao().insertIgnore(
                IdempotencyKeyEntity(
                    fingerprint = alertKey2,
                    scope = "SEND_EMAIL",
                    reference = "amparos@legalcorp.mx",
                    hitsBlocked = 0
                )
            )
        }
    }
}
