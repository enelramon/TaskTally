package com.sagrd.tasktally.presentation.gema.tareas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.gema.GetTareasRemoteUseCase
import com.sagrd.tasktally.domain.usecases.gema.tareas.CompletarTareaUseCase
import com.sagrd.tasktally.domain.usecases.gema.tareas.GetTareasGemaUseCase
import com.sagrd.tasktally.domain.usecases.gema.tareas.IniciarTareaUseCase
import com.sagrd.tasktally.domain.usecases.sync.TriggerSyncUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    init {
        loadCurrentUser()
    }

    private fun loadCurrentUser() {
        viewModelScope.launch {
            getCurrentUserUseCase().collect { userData ->
                val gemaId = userData.gemaId?.toIntOrNull()
                if (gemaId != null && gemaId != _uiState.value.gemaId) {
                    _uiState.update { it.copy(gemaId = gemaId) }
                    loadTareasFromRemote()
                } else if (gemaId == null) {
                    _uiState.update {
                        it.copy(
                            userMessage = "Usuario no tiene asignado un ID de gema. Contacte al administrador."
                        )
                    }
                }
            }
        }
    }

    fun onEvent(event: GemaTareasUiEvent) {
        when (event) {
            GemaTareasUiEvent.LoadTareas -> loadTareas()
            is GemaTareasUiEvent.IniciarTarea -> iniciarTarea(event.tareaId)
            is GemaTareasUiEvent.CompletarTarea -> completarTarea(event.tareaId)
            is GemaTareasUiEvent.FilterByDay -> filterByDay(event.dia)
            GemaTareasUiEvent.RefreshTareas -> refreshTareas()
            GemaTareasUiEvent.UserMessageShown ->
                _uiState.update { it.copy(userMessage = null) }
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
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        userMessage = e.message ?: "Error desconocido"
                    )
                }
            }
        }
    }

    private fun loadTareasFromRemote() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                when (val result = getTareasRemoteUseCase(_uiState.value.gemaId)) {
                    is Resource.Success -> loadTareas()
                    is Resource.Error -> {
                        Timber.w("Sincronización remota falló: %s", result.message)
                        _uiState.update {
                            it.copy(
                                userMessage = "No se pudo sincronizar con el servidor. Mostrando datos locales."
                            )
                        }
                        loadTareas()
                    }
                    is Resource.Loading -> Unit
                }
            } catch (e: Exception) {
                Timber.e(e, "loadTareasFromRemote falló")
                _uiState.update {
                    it.copy(userMessage = "Error al sincronizar. Mostrando datos locales.")
                }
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
                _uiState.update { it.copy(userMessage = "Error al iniciar tarea") }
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
                _uiState.update { it.copy(userMessage = "Error al completar tarea") }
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
}
