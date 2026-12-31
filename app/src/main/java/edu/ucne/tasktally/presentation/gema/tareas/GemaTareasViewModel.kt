package edu.ucne.tasktally.presentation.gema.tareas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.ucne.tasktally.domain.common.Resource
import edu.ucne.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import edu.ucne.tasktally.domain.usecases.gema.GetTareasRemoteUseCase
import edu.ucne.tasktally.domain.usecases.gema.tareas.CompletarTareaUseCase
import edu.ucne.tasktally.domain.usecases.gema.tareas.GetTareasGemaUseCase
import edu.ucne.tasktally.domain.usecases.gema.tareas.IniciarTareaUseCase
import edu.ucne.tasktally.domain.usecases.sync.TriggerSyncUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class GemaTareasViewModel @Inject constructor(
    private val getTareasUseCase: GetTareasGemaUseCase,
    private val iniciarTareaUseCase: IniciarTareaUseCase,
    private val completarTareaUseCase: CompletarTareaUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val triggerSyncUseCase: TriggerSyncUseCase,
    private val getTareasRemoteUseCase: GetTareasRemoteUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(GemaTareasUiState())
    val uiState: StateFlow<GemaTareasUiState> = _uiState.asStateFlow()

    private val _uiEffect = Channel<GemaTareasUiEffect>(Channel.BUFFERED)
    val uiEffect = _uiEffect.receiveAsFlow()

    init {
        loadCurrentUser()
    }

    private fun loadCurrentUser() {
        viewModelScope.launch {
            getCurrentUserUseCase().collect { userData ->
                val gemaId = userData.gemaId
                if (gemaId != null && gemaId != _uiState.value.gemaId) {
                    _uiState.update { it.copy(gemaId = gemaId) }
                    // Primero intentar cargar desde la API
                    loadTareasFromRemote()
                } else if (gemaId == null) {
                    emitError(
                        "Usuario no tiene asignado un ID de gema. Contacte al administrador."
                    )
                }
            }
        }
    }

    fun onEvent(event: GemaTareasUiEvent) {
        when (event) {
            is GemaTareasUiEvent.LoadTareas -> loadTareas()
            is GemaTareasUiEvent.IniciarTarea -> iniciarTarea(event.tareaId)
            is GemaTareasUiEvent.CompletarTarea -> completarTarea(event.tareaId)
            is GemaTareasUiEvent.FilterByDay -> filterByDay(event.dia)
            is GemaTareasUiEvent.RefreshTareas -> refreshTareas()
        }
    }

    private fun loadTareas() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val tareas = getTareasUseCase(
                    gemaId = _uiState.value.gemaId,
                    dia = _uiState.value.selectedDay
                )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        tareas = tareas
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "loadTareas falló")
                _uiState.update { it.copy(isLoading = false) }
                emitError(e.message ?: "Error desconocido")
            }
        }
    }

    private fun loadTareasFromRemote() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val result = getTareasRemoteUseCase(_uiState.value.gemaId)

                when (result) {
                    is Resource.Success -> {
                        loadTareas()
                    }
                    is Resource.Error -> {
                        Timber.w("Sincronización remota falló: %s", result.message)
                        emitError(
                            "No se pudo sincronizar con el servidor. Mostrando datos locales."
                        )
                        loadTareas()
                    }
                    is Resource.Loading -> {
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "loadTareasFromRemote falló")
                emitError("Error al sincronizar. Mostrando datos locales.")
                loadTareas()
            }
        }
    }

    private fun iniciarTarea(tareaId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(processingTaskId = tareaId) }
            try {
                iniciarTareaUseCase(tareaId, _uiState.value.gemaId)
                triggerSyncUseCase()
                loadTareas()
            } catch (e: Exception) {
                Timber.e(e, "iniciarTarea falló")
                emitError("Error al iniciar tarea")
            } finally {
                _uiState.update { it.copy(processingTaskId = null) }
            }
        }
    }

    private fun completarTarea(tareaId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(processingTaskId = tareaId) }
            try {
                completarTareaUseCase(tareaId, _uiState.value.gemaId)
                triggerSyncUseCase()
                loadTareas()
            } catch (e: Exception) {
                Timber.e(e, "completarTarea falló")
                emitError("Error al completar tarea")
            } finally {
                _uiState.update { it.copy(processingTaskId = null) }
            }
        }
    }

    private fun filterByDay(dia: String?) {
        _uiState.update { it.copy(selectedDay = dia) }
        loadTareas()
    }

    private fun refreshTareas() {
        loadTareas()
    }

    private fun emitError(message: String) {
        viewModelScope.launch {
            _uiEffect.send(GemaTareasUiEffect.ShowError(message))
        }
    }
}
