package com.sagrd.tasktally.presentation.gema.tareas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.TareaGema
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.gema.CompletarTareaUseCase
import com.sagrd.tasktally.domain.usecases.gema.IniciarTareaUseCase
import com.sagrd.tasktally.domain.usecases.gema.ObserveRechazoGemaUseCase
import com.sagrd.tasktally.domain.usecases.gema.ObserveTareasDelDiaUseCase
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class GemaTareasViewModel @Inject constructor(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val observeTareasDelDia: ObserveTareasDelDiaUseCase,
    private val iniciarTarea: IniciarTareaUseCase,
    private val completarTarea: CompletarTareaUseCase,
    private val observeRechazo: ObserveRechazoGemaUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(GemaTareasUiState())
    val uiState: StateFlow<GemaTareasUiState> = _uiState.asStateFlow()

    private var zonaId = ""
    private var gemaId = ""
    private var observeJob: Job? = null

    init {
        observar()
        viewModelScope.launch {
            observeRechazo().collect { mensaje ->
                if (mensaje != null) {
                    _uiState.update { it.copy(userMessage = mensaje) }
                    observeRechazo.atendido()
                }
            }
        }
    }

    fun onEvent(event: GemaTareasUiEvent) {
        when (event) {
            is GemaTareasUiEvent.IniciarTarea ->
                actuar(event.tareaId) { iniciarTarea(zonaId, gemaId, it) }
            is GemaTareasUiEvent.CompletarTarea ->
                actuar(event.tareaId) { completarTarea(zonaId, gemaId, it) }
            // Volver a suscribirse recalcula el periodo si cambió el día.
            GemaTareasUiEvent.RefreshTareas -> observar()
            GemaTareasUiEvent.UserMessageShown -> _uiState.update { it.copy(userMessage = null) }
        }
    }

    private fun observar() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            getCurrentUserUseCase()
                .map { it.zoneId.orEmpty() to it.gemaId.orEmpty() }
                .distinctUntilChanged()
                .collectLatest { (zona, gema) ->
                    zonaId = zona
                    gemaId = gema
                    if (zona.isBlank() || gema.isBlank()) return@collectLatest
                    try {
                        observeTareasDelDia(zona, gema).collect { tareas ->
                            _uiState.update { it.copy(isLoading = false, tareas = tareas) }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.e(e, "No se pudieron cargar las tareas")
                        _uiState.update {
                            it.copy(isLoading = false, userMessage = "No se pudieron cargar las tareas.")
                        }
                    }
                }
        }
    }

    private fun actuar(tareaId: String, accion: suspend (TareaGema) -> Resource<Unit>) {
        val tarea = _uiState.value.tareas.firstOrNull { it.tareaId == tareaId } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(processingTaskId = tareaId) }
            val error = (accion(tarea) as? Resource.Error)?.message
            _uiState.update { it.copy(processingTaskId = null, userMessage = error ?: it.userMessage) }
        }
    }
}
