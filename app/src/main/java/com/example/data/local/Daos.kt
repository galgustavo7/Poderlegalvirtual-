package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpedienteDao {
    @Query("SELECT * FROM expedientes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ExpedienteEntity>>

    @Query(
        """
        SELECT * FROM expedientes
        WHERE (:query = '' OR numero LIKE '%' || :query || '%'
               OR actor LIKE '%' || :query || '%'
               OR demandado LIKE '%' || :query || '%'
               OR juzgado LIKE '%' || :query || '%'
               OR ultimoAcuerdo LIKE '%' || :query || '%')
          AND (:materia = 'Todas' OR materia = :materia)
          AND (:entidad = 'Todas' OR entidad = :entidad)
        ORDER BY updatedAt DESC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun searchPaged(
        query: String,
        materia: String,
        entidad: String,
        limit: Int,
        offset: Int
    ): List<ExpedienteEntity>

    @Query(
        """
        SELECT COUNT(*) FROM expedientes
        WHERE (:query = '' OR numero LIKE '%' || :query || '%'
               OR actor LIKE '%' || :query || '%'
               OR demandado LIKE '%' || :query || '%'
               OR juzgado LIKE '%' || :query || '%'
               OR ultimoAcuerdo LIKE '%' || :query || '%')
          AND (:materia = 'Todas' OR materia = :materia)
          AND (:entidad = 'Todas' OR entidad = :entidad)
        """
    )
    suspend fun countSearch(query: String, materia: String, entidad: String): Int

    @Query("SELECT * FROM expedientes WHERE numero = :numero LIMIT 1")
    suspend fun findByNumero(numero: String): ExpedienteEntity?

    @Query("SELECT * FROM expedientes ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatest(): ExpedienteEntity?

    @Query("SELECT COUNT(*) FROM expedientes")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(expediente: ExpedienteEntity): Long

    @Update
    suspend fun update(expediente: ExpedienteEntity)
}

@Dao
interface AcuerdoDao {
    @Query("SELECT * FROM acuerdos WHERE expedienteId = :expedienteId ORDER BY createdAt DESC")
    fun observeForExpediente(expedienteId: Long): Flow<List<AcuerdoEntity>>

    @Query("SELECT COUNT(*) FROM acuerdos")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM acuerdos WHERE idempotencyKey = :key")
    suspend fun countByIdempotencyKey(key: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(acuerdo: AcuerdoEntity): Long
}

@Dao
interface WatchRuleDao {
    @Query("SELECT * FROM watch_rules ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<WatchRuleEntity>>

    @Query("SELECT * FROM watch_rules WHERE active = 1")
    suspend fun getActiveRules(): List<WatchRuleEntity>

    @Query("SELECT COUNT(*) FROM watch_rules WHERE active = 1")
    fun observeActiveCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(rule: WatchRuleEntity): Long

    @Query("UPDATE watch_rules SET active = :active WHERE id = :id")
    suspend fun setActive(id: Long, active: Boolean)

    @Query("UPDATE watch_rules SET matchCount = matchCount + 1 WHERE id = :id")
    suspend fun incrementMatches(id: Long)

    @Query("DELETE FROM watch_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface QueueJobDao {
    @Query("SELECT * FROM queue_jobs ORDER BY id DESC LIMIT 80")
    fun observeRecent(): Flow<List<QueueJobEntity>>

    @Query("SELECT * FROM queue_jobs WHERE status = 'PENDIENTE' ORDER BY priority ASC, id ASC LIMIT 1")
    suspend fun pickNextByPriority(): QueueJobEntity?

    @Query("SELECT COUNT(*) FROM queue_jobs WHERE queueName = :queueName AND status IN ('PENDIENTE', 'PROCESANDO')")
    fun observePendingCount(queueName: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM queue_jobs WHERE queueName = :queueName AND status = 'COMPLETADO'")
    fun observeCompletedCount(queueName: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM queue_jobs WHERE status = 'DEDUPLICADO'")
    fun observeDeduplicatedCount(): Flow<Int>

    @Insert
    suspend fun insert(job: QueueJobEntity): Long

    @Update
    suspend fun update(job: QueueJobEntity)
}

@Dao
interface FailedJobDao {
    @Query("SELECT * FROM failed_jobs ORDER BY failedAt DESC")
    fun observeAll(): Flow<List<FailedJobEntity>>

    @Query("SELECT COUNT(*) FROM failed_jobs")
    fun observeCount(): Flow<Int>

    @Insert
    suspend fun insert(job: FailedJobEntity): Long

    @Query("DELETE FROM failed_jobs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM failed_jobs")
    suspend fun clearAll()
}

@Dao
interface AlertLogDao {
    @Query("SELECT * FROM alert_logs ORDER BY sentAt DESC LIMIT 50")
    fun observeAll(): Flow<List<AlertLogEntity>>

    @Query("SELECT COUNT(*) FROM alert_logs WHERE deliveryStatus = 'ENVIADO'")
    fun observeSentCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM alert_logs WHERE idempotencyKey = :key")
    suspend fun countByIdempotencyKey(key: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(alert: AlertLogEntity): Long
}

@Dao
interface IdempotencyDao {
    @Query("SELECT * FROM idempotency_keys WHERE fingerprint = :fingerprint LIMIT 1")
    suspend fun findByFingerprint(fingerprint: String): IdempotencyKeyEntity?

    @Query("SELECT COALESCE(SUM(hitsBlocked), 0) FROM idempotency_keys")
    fun observeTotalBlocked(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entry: IdempotencyKeyEntity): Long

    @Query("UPDATE idempotency_keys SET hitsBlocked = hitsBlocked + 1 WHERE fingerprint = :fingerprint")
    suspend fun incrementBlocked(fingerprint: String)
}
