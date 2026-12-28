package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AcuerdoEntity
import com.example.data.local.AlertLogEntity
import com.example.data.local.ExpedienteEntity
import com.example.data.local.FailedJobEntity
import com.example.data.local.PoderLegalDatabase
import com.example.data.local.QueueJobEntity
import com.example.data.local.WatchRuleEntity
import com.example.data.repository.CacheTelemetry
import com.example.data.repository.PoderLegalRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val route: String) {
    HOME("inicio"),
    CASES("expedientes"),
    QUEUES("colas"),
    RULES("reglas")
}

data class QueueSummary(
    val queueName: String,
    val label: String,
    val priorityLabel: String,
    val pendingCount: Int,
    val completedCount: Int,
    val description: String
)

data class SearchUiState(
    val query: String = "",
    val selectedMateria: String = "Todas",
    val selectedEntidad: String = "Todas",
    val currentPage: Int = 1,
    val pageSize: Int = 6,
    val totalCount: Int = 0,
    val items: List<ExpedienteEntity> = emptyList(),
    val lastCacheHit: Boolean = true,
    val lastLatencyMs: Long = 8,
    val isLoading: Boolean = false
)

data class PipelineUiState(
    val isRunning: Boolean = false,
    val activeStage: Int = -1, // 0..3 while running, 4 when done
    val stageMessage: String = "Listo para ejecutar el flujo completo de punta a punta.",
    val lastEventBanner: String? = null
)

class PoderLegalViewModel(application: Application) : AndroidViewModel(application) {
    private val db = PoderLegalDatabase.getInstance(application)
    val repository = PoderLegalRepository(db)

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _showBlueprint = MutableStateFlow(false)
    val showBlueprint: StateFlow<Boolean> = _showBlueprint.asStateFlow()

    private val _showSqlSchemas = MutableStateFlow(false)
    val showSqlSchemas: StateFlow<Boolean> = _showSqlSchemas.asStateFlow()

    private val _pipelineState = MutableStateFlow(PipelineUiState())
    val pipelineState: StateFlow<PipelineUiState> = _pipelineState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _selectedExpediente = MutableStateFlow<ExpedienteEntity?>(null)
    val selectedExpediente: StateFlow<ExpedienteEntity?> = _selectedExpediente.asStateFlow()

    private val _selectedAcuerdos = MutableStateFlow<List<AcuerdoEntity>>(emptyList())
    val selectedAcuerdos: StateFlow<List<AcuerdoEntity>> = _selectedAcuerdos.asStateFlow()

    private val _workerActive = MutableStateFlow(false)
    val workerActive: StateFlow<Boolean> = _workerActive.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var acuerdosObserverJob: Job? = null
    private var workerLoopJob: Job? = null

    val cacheTelemetry: StateFlow<CacheTelemetry> = repository.cacheTelemetry

    val recentJobs: StateFlow<List<QueueJobEntity>> = repository.recentJobs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val failedJobs: StateFlow<List<FailedJobEntity>> = repository.failedJobs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val failedJobsCount: StateFlow<Int> = repository.failedJobsCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val watchRules: StateFlow<List<WatchRuleEntity>> = repository.watchRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeRulesCount: StateFlow<Int> = repository.activeRulesCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val alertLogs: StateFlow<List<AlertLogEntity>> = repository.alertLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sentAlertsCount: StateFlow<Int> = repository.sentAlertsCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalAcuerdosCount: StateFlow<Int> = repository.totalAcuerdosCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalDuplicatesBlocked: StateFlow<Int> = combine(
        repository.totalDuplicatesBlocked,
        repository.deduplicatedJobsCount
    ) { keyHits, jobDedup -> maxOf(keyHits, jobDedup) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1)

    val queueSummaries: StateFlow<List<QueueSummary>> = combine(
        repository.observePendingQueueCount("notifications"),
        repository.observeCompletedQueueCount("notifications"),
        repository.observePendingQueueCount("matching"),
        repository.observeCompletedQueueCount("matching"),
        repository.observePendingQueueCount("ingest"),
        repository.observeCompletedQueueCount("ingest")
    ) { values: Array<Int> ->
        listOf(
            QueueSummary(
                queueName = "notifications",
                label = "notifications",
                priorityLabel = "ALTA",
                pendingCount = values[0],
                completedCount = values[1],
                description = "Alertas SES/Mailgun y correos de facturación"
            ),
            QueueSummary(
                queueName = "matching",
                label = "matching",
                priorityLabel = "MEDIA",
                pendingCount = values[2],
                completedCount = values[3],
                description = "Cruce de acuerdos contra reglas de abogados"
            ),
            QueueSummary(
                queueName = "ingest",
                label = "ingest",
                priorityLabel = "BAJA",
                pendingCount = values[4],
                completedCount = values[5],
                description = "Descarga y parseo pesado de PDFs y HTMLs"
            )
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshSearch(page = 1)
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun setBlueprintVisible(visible: Boolean) {
        _showBlueprint.value = visible
    }

    fun setSqlSchemasVisible(visible: Boolean) {
        _showSqlSchemas.value = visible
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchState.value = _searchState.value.copy(query = query)
        refreshSearch(page = 1)
    }

    fun selectMateria(materia: String) {
        _searchState.value = _searchState.value.copy(selectedMateria = materia)
        refreshSearch(page = 1)
    }

    fun selectEntidad(entidad: String) {
        _searchState.value = _searchState.value.copy(selectedEntidad = entidad)
        refreshSearch(page = 1)
    }

    fun clearSearchFilters() {
        _searchState.value = _searchState.value.copy(
            query = "",
            selectedMateria = "Todas",
            selectedEntidad = "Todas"
        )
        refreshSearch(page = 1)
    }

    fun goToPage(page: Int) {
        val totalPages = ((_searchState.value.totalCount - 1) / _searchState.value.pageSize) + 1
        val safePage = page.coerceIn(1, totalPages.coerceAtLeast(1))
        refreshSearch(page = safePage)
    }

    fun repeatCachedQuery() {
        refreshSearch(page = _searchState.value.currentPage)
    }

    fun flushRedisCache() {
        repository.invalidateRedisCache()
        _snackbarMessage.value = "Caché Redis vaciado. La próxima búsqueda leerá del índice."
        refreshSearch(page = _searchState.value.currentPage)
    }

    private fun refreshSearch(page: Int) {
        val current = _searchState.value
        _searchState.value = current.copy(isLoading = true, currentPage = page)
        viewModelScope.launch {
            // Brief retry guard in case initial prepopulation just finished
            var res = repository.searchExpedientes(
                query = current.query,
                materia = current.selectedMateria,
                entidad = current.selectedEntidad,
                page = page,
                pageSize = current.pageSize
            )
            if (res.totalCount == 0 && current.query.isBlank() &&
                current.selectedMateria == "Todas" && current.selectedEntidad == "Todas"
            ) {
                delay(250)
                repository.invalidateRedisCache()
                res = repository.searchExpedientes(
                    query = "",
                    materia = "Todas",
                    entidad = "Todas",
                    page = 1,
                    pageSize = current.pageSize
                )
            }
            _searchState.value = _searchState.value.copy(
                items = res.items,
                totalCount = res.totalCount,
                currentPage = res.page,
                lastCacheHit = res.cacheHit,
                lastLatencyMs = res.latencyMs,
                isLoading = false
            )
        }
    }

    fun openExpedienteDetail(expediente: ExpedienteEntity) {
        _selectedExpediente.value = expediente
        acuerdosObserverJob?.cancel()
        acuerdosObserverJob = viewModelScope.launch {
            repository.observeAcuerdos(expediente.id).collect { list ->
                _selectedAcuerdos.value = list
            }
        }
    }

    fun closeExpedienteDetail() {
        acuerdosObserverJob?.cancel()
        _selectedExpediente.value = null
        _selectedAcuerdos.value = emptyList()
    }

    fun watchExpedienteQuick(numero: String) {
        viewModelScope.launch {
            val added = repository.addWatchRule(
                query = numero,
                type = "EXPEDIENTE",
                email = "despacho.navarro@bufete.mx",
                channel = "SES_EMAIL"
            )
            _snackbarMessage.value = if (added) {
                "Expediente $numero agregado a monitoreo activo."
            } else {
                "El expediente $numero ya cuenta con una regla activa."
            }
        }
    }

    fun addWatchRule(query: String, type: String, email: String, channel: String) {
        if (query.isBlank() || email.isBlank()) {
            _snackbarMessage.value = "Completa el criterio y el correo de destino."
            return
        }
        viewModelScope.launch {
            val added = repository.addWatchRule(query, type, email, channel)
            _snackbarMessage.value = if (added) {
                "Regla '$query' registrada para cruce asíncrono."
            } else {
                "Ya existe una regla idéntica para '$query'."
            }
        }
    }

    fun toggleWatchRule(id: Long, active: Boolean) {
        viewModelScope.launch { repository.toggleWatchRule(id, active) }
    }

    fun deleteWatchRule(id: Long) {
        viewModelScope.launch {
            repository.deleteWatchRule(id)
            _snackbarMessage.value = "Regla eliminada del motor matching."
        }
    }

    fun runFullPipeline() {
        if (_pipelineState.value.isRunning) return
        viewModelScope.launch {
            _pipelineState.value = PipelineUiState(
                isRunning = true,
                activeStage = 0,
                stageMessage = "Iniciando pipeline asíncrono..."
            )
            val result = repository.runFullE2EPipeline { stage, message ->
                _pipelineState.value = PipelineUiState(
                    isRunning = true,
                    activeStage = stage,
                    stageMessage = message
                )
            }
            _pipelineState.value = PipelineUiState(
                isRunning = false,
                activeStage = 4,
                stageMessage = result,
                lastEventBanner = result
            )
            refreshSearch(page = 1)
            _snackbarMessage.value = result
        }
    }

    fun dispatchSlowBatch() {
        viewModelScope.launch {
            repository.dispatchSlowIngestBatch()
            _snackbarMessage.value = "2 trabajos lentos encolados en 'ingest' (Baja prioridad)."
            startPriorityWorkerIfNeeded()
        }
    }

    fun dispatchUrgentAlert() {
        viewModelScope.launch {
            repository.dispatchUrgentBillingAlert()
            _snackbarMessage.value = "Alerta urgente encolada en 'notifications' — ¡tomará turno primero!"
            startPriorityWorkerIfNeeded()
        }
    }

    fun injectDuplicateRetry() {
        viewModelScope.launch {
            val msg = repository.injectDuplicateRetry()
            _snackbarMessage.value = msg
        }
    }

    fun injectNetworkFailure() {
        viewModelScope.launch {
            repository.injectNetworkFailure()
            _snackbarMessage.value = "Error HTTP 503 registrado en failed_jobs tras backoff."
        }
    }

    fun processQueueNow() {
        startPriorityWorkerIfNeeded()
    }

    private fun startPriorityWorkerIfNeeded() {
        if (workerLoopJob?.isActive == true) return
        workerLoopJob = viewModelScope.launch {
            _workerActive.value = true
            try {
                while (true) {
                    val processed = repository.processNextPendingJob() ?: break
                    if (processed.queueName == "notifications" && processed.status == "COMPLETADO") {
                        _snackbarMessage.value = "Prioridad ALTA despachada: ${processed.payloadSummary.take(38)}"
                    }
                }
            } finally {
                _workerActive.value = false
            }
        }
    }

    fun retryFailedJob(failed: FailedJobEntity) {
        viewModelScope.launch {
            repository.retryFailedJob(failed)
            _snackbarMessage.value = "Job reencolado en '${failed.queueName}' con nueva llave de intento."
            startPriorityWorkerIfNeeded()
        }
    }

    fun purgeFailedJob(id: Long) {
        viewModelScope.launch {
            repository.purgeFailedJob(id)
            _snackbarMessage.value = "Registro eliminado de failed_jobs."
        }
    }

    fun clearAllFailedJobs() {
        viewModelScope.launch {
            repository.clearAllFailedJobs()
            _snackbarMessage.value = "Cola failed_jobs purgada."
        }
    }
}
