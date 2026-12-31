package com.sagrd.tasktally.presentation.mentor.tareas.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.mentor.GetTareasRecompensasMentorRemoteUseCase
import com.sagrd.tasktally.domain.usecases.mentor.tarea.DeleteTareaMentorUseCase
import com.sagrd.tasktally.domain.usecases.mentor.tarea.ObserveTareasByMentorIdLocalUseCase
import com.sagrd.tasktally.domain.usecases.sync.TriggerSyncUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class ListTareaViewModel @Inject constructor(
    private val observeAllUseCaseRemote: GetTareasRecompensasMentorRemoteUseCase,
    private val observeTareasByMentorIdLocalUseCase: ObserveTareasByMentorIdLocalUseCase,
    private val deleteTareaMentorUseCase: DeleteTareaMentorUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val triggerSyncUseCase: TriggerSyncUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(ListTareaUiState())
    val state: StateFlow<ListTareaUiState> = _state.asStateFlow()

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            try {
                val userData = getCurrentUserUseCase().first()
                val username = userData.username ?: "Mentor"
                _state.update { it.copy(mentorName = username) }
                onEvent(ListTareaUiEvent.Load)
            } catch (e: Exception) {
                Timber.e(e, "loadInitialData falló")
                _state.update { it.copy(userMessage = "Error al cargar perfil de mentor") }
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
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            try {
                val userData = getCurrentUserUseCase().first()
                val mentorId = userData.mentorId?.toIntOrNull()

                if (mentorId == null) {
                    _state.update {
                        it.copy(isLoading = false, userMessage = "No se encontró ID mentor")
                    }
                    return@launch
                }

                when (val syncResult = observeAllUseCaseRemote(mentorId = mentorId)) {
                    is Resource.Error -> {
                        Timber.w("Sincronización remota de tareas falló: %s", syncResult.message)
                        _state.update {
                            it.copy(
                                userMessage = "No se pudo sincronizar. Mostrando datos locales."
                            )
                        }
                    }
                    is Resource.Success, is Resource.Loading -> Unit
                }

                observeTareasByMentorIdLocalUseCase(mentorId).collect { tareasMentor ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            tareas = tareasMentor
                        )
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "loadTareas falló")
                _state.update {
                    it.copy(
                        isLoading = false,
                        userMessage = e.message ?: "Error al cargar las tareas locales"
                    )
                }
            }
        }
    }

    private fun confirmDelete() {
        val tarea = _state.value.tareaToDelete ?: return

        viewModelScope.launch {
            _state.update { it.copy(isDeleting = true) }

            try {
                deleteTareaMentorUseCase(tarea)
                triggerSyncUseCase()
                _state.update {
                    it.copy(
                        isDeleting = false,
                        tareaToDelete = null,
                        userMessage = "Tarea eliminada correctamente"
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "confirmDelete tarea falló")
                _state.update {
                    it.copy(
                        isDeleting = false,
                        tareaToDelete = null,
                        userMessage = e.message ?: "Error al eliminar la tarea"
                    )
                }
            }
        }
    }
}
