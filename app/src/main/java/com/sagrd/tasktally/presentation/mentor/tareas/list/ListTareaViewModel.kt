package com.sagrd.tasktally.presentation.mentor.tareas.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.mentor.EliminarTareaUseCase
import com.sagrd.tasktally.domain.usecases.mentor.ObserveRechazoMentorUseCase
import com.sagrd.tasktally.domain.usecases.mentor.ObserveTareasUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import com.sagrd.tasktally.domain.common.Resource
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.coroutines.cancellation.CancellationException

@HiltViewModel
class ListTareaViewModel @Inject constructor(
    private val observarTareas: ObserveTareasUseCase,
    private val eliminarTarea: EliminarTareaUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val observeRechazo: ObserveRechazoMentorUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(ListTareaUiState())
    val state: StateFlow<ListTareaUiState> = _state.asStateFlow()

    private var zonaId = ""
    private var observeJob: Job? = null

    init {
        onEvent(ListTareaUiEvent.Load)
        viewModelScope.launch {
            observeRechazo().collect { mensaje ->
                if (mensaje != null) {
                    _state.update { it.copy(userMessage = mensaje) }
                    observeRechazo.atendido()
                }
            }
        }
    }

    fun onEvent(event: ListTareaUiEvent) {
        when (event) {
            ListTareaUiEvent.Load -> loadTareas()
            ListTareaUiEvent.Refresh -> loadTareas()
            ListTareaUiEvent.CreateNew ->
                _state.update { it.copy(navigateToCreate = true) }
            is ListTareaUiEvent.Edit ->
                _state.update { it.copy(navigateToEditId = event.tarea.tareaId) }
            is ListTareaUiEvent.ShowDeleteConfirmation ->
                _state.update { it.copy(tareaToDelete = event.tarea) }
            ListTareaUiEvent.ConfirmDelete -> confirmDelete()
            ListTareaUiEvent.DismissDeleteConfirmation ->
                _state.update { it.copy(tareaToDelete = null) }
            ListTareaUiEvent.UserMessageShown ->
                _state.update { it.copy(userMessage = null) }
            ListTareaUiEvent.NavigationHandled ->
                _state.update { it.copy(navigateToCreate = false, navigateToEditId = null) }
        }
    }

    private fun loadTareas() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            getCurrentUserUseCase()
                .map { (it.username ?: "Mentor") to it.zoneId.orEmpty() }
                .distinctUntilChanged()
                .collectLatest { (nombre, zona) ->
                    zonaId = zona
                    _state.update { it.copy(mentorName = nombre) }
                    if (zona.isBlank()) {
                        _state.update { it.copy(isLoading = false) }
                        return@collectLatest
                    }
                    try {
                        observarTareas(zona).collect { tareas ->
                            _state.update { it.copy(isLoading = false, tareas = tareas) }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.e(e, "No se pudieron cargar las tareas")
                        _state.update {
                            it.copy(isLoading = false, userMessage = "No se pudieron cargar las tareas.")
                        }
                    }
                }
        }
    }

    private fun confirmDelete() {
        val tarea = _state.value.tareaToDelete ?: return

        viewModelScope.launch {
            _state.update { it.copy(isDeleting = true) }
            val result = eliminarTarea(zonaId, tarea.tareaId)
            _state.update {
                it.copy(
                    isDeleting = false,
                    tareaToDelete = null,
                    userMessage = if (result is Resource.Error) result.message else "Tarea eliminada correctamente"
                )
            }
        }
    }
}
