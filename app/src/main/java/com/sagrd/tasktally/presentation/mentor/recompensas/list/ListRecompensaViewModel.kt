package com.sagrd.tasktally.presentation.mentor.recompensas.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.mentor.EliminarRecompensaUseCase
import com.sagrd.tasktally.domain.usecases.mentor.ObserveRechazoMentorUseCase
import com.sagrd.tasktally.domain.usecases.mentor.ObserveRecompensasUseCase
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
class ListRecompensaViewModel @Inject constructor(
    private val observarRecompensas: ObserveRecompensasUseCase,
    private val eliminarRecompensa: EliminarRecompensaUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val observeRechazo: ObserveRechazoMentorUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(ListRecompensaUiState())
    val state: StateFlow<ListRecompensaUiState> = _state.asStateFlow()

    private var zonaId = ""
    private var observeJob: Job? = null

    init {
        onEvent(ListRecompensaUiEvent.Load)
        viewModelScope.launch {
            observeRechazo().collect { mensaje ->
                if (mensaje != null) {
                    _state.update { it.copy(userMessage = mensaje) }
                    observeRechazo.atendido()
                }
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
                        observarRecompensas(zona).collect { recompensas ->
                            _state.update { it.copy(isLoading = false, recompensas = recompensas) }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.e(e, "No se pudieron cargar las recompensas")
                        _state.update {
                            it.copy(isLoading = false, userMessage = "No se pudieron cargar las recompensas.")
                        }
                    }
                }
        }
    }

    private fun confirmDelete() {
        val recompensa = _state.value.recompensaToDelete ?: return

        viewModelScope.launch {
            _state.update { it.copy(isDeleting = true) }
            val result = eliminarRecompensa(zonaId, recompensa.recompensaId)
            _state.update {
                it.copy(
                    isDeleting = false,
                    recompensaToDelete = null,
                    userMessage = if (result is Resource.Error) result.message else "Recompensa eliminada correctamente"
                )
            }
        }
    }
}
