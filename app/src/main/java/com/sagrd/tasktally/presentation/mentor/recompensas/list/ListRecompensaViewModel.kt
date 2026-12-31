package com.sagrd.tasktally.presentation.mentor.recompensas.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.mentor.GetTareasRecompensasMentorRemoteUseCase
import com.sagrd.tasktally.domain.usecases.mentor.recompensa.DeleteRecompensaMentorLocalUseCase
import com.sagrd.tasktally.domain.usecases.mentor.recompensa.ObserveRecompensasByMentorIdLocalUseCase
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
class ListRecompensaViewModel @Inject constructor(
    private val observeRecompensasByMentorIdUseCase: ObserveRecompensasByMentorIdLocalUseCase,
    private val deleteRecompensaMentorUseCase: DeleteRecompensaMentorLocalUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTareasRecompensasMentorRemoteUseCase: GetTareasRecompensasMentorRemoteUseCase,
    private val triggerSyncUseCase: TriggerSyncUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(ListRecompensaUiState())
    val state: StateFlow<ListRecompensaUiState> = _state.asStateFlow()

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            try {
                val userData = getCurrentUserUseCase().first()
                val username = userData.username ?: "Mentor"
                _state.update { it.copy(mentorName = username) }
                onEvent(ListRecompensaUiEvent.Load)
            } catch (e: Exception) {
                Timber.e(e, "loadInitialData recompensas falló")
                _state.update { it.copy(userMessage = "Error al cargar perfil de mentor") }
            }
        }
    }

    fun onEvent(event: ListRecompensaUiEvent) {
        when (event) {
            ListRecompensaUiEvent.Load -> loadRecompensas()
            ListRecompensaUiEvent.Refresh -> loadRecompensas()
            ListRecompensaUiEvent.CreateNew ->
                _state.update { it.copy(navigateToCreate = true) }
            is ListRecompensaUiEvent.Edit ->
                _state.update { it.copy(navigateToEditId = event.recompensa.recompensaId) }
            is ListRecompensaUiEvent.ShowDeleteConfirmation ->
                _state.update { it.copy(recompensaToDelete = event.recompensa) }
            ListRecompensaUiEvent.ConfirmDelete -> confirmDelete()
            ListRecompensaUiEvent.DismissDeleteConfirmation ->
                _state.update { it.copy(recompensaToDelete = null) }
            ListRecompensaUiEvent.UserMessageShown ->
                _state.update { it.copy(userMessage = null) }
            ListRecompensaUiEvent.NavigationHandled ->
                _state.update { it.copy(navigateToCreate = false, navigateToEditId = null) }
        }
    }

    private fun loadRecompensas() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            try {
                val userData = getCurrentUserUseCase().first()
                val mentorId = userData.mentorId?.toIntOrNull()

                if (mentorId == null) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            userMessage = "No se encontró el ID del mentor"
                        )
                    }
                    return@launch
                }

                when (val syncResult = getTareasRecompensasMentorRemoteUseCase(mentorId = mentorId)) {
                    is Resource.Error -> {
                        Timber.w("Sincronización remota de recompensas falló: %s", syncResult.message)
                        _state.update {
                            it.copy(
                                userMessage = "No se pudo sincronizar. Mostrando datos locales."
                            )
                        }
                    }
                    is Resource.Success, is Resource.Loading -> Unit
                }

                observeRecompensasByMentorIdUseCase(mentorId).collect { recompensasMentor ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            recompensas = recompensasMentor
                        )
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "loadRecompensas falló")
                _state.update {
                    it.copy(
                        isLoading = false,
                        userMessage = e.message ?: "Error al cargar las recompensas locales"
                    )
                }
            }
        }
    }

    private fun confirmDelete() {
        val recompensa = _state.value.recompensaToDelete ?: return

        viewModelScope.launch {
            _state.update { it.copy(isDeleting = true) }

            try {
                deleteRecompensaMentorUseCase(recompensa)
                triggerSyncUseCase()
                _state.update {
                    it.copy(
                        isDeleting = false,
                        recompensaToDelete = null,
                        userMessage = "Recompensa eliminada correctamente"
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "confirmDelete recompensa falló")
                _state.update {
                    it.copy(
                        isDeleting = false,
                        recompensaToDelete = null,
                        userMessage = e.message ?: "Error al eliminar la recompensa"
                    )
                }
            }
        }
    }
}
