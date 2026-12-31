package com.sagrd.tasktally.presentation.gema.tienda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaGema
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.gema.CanjearRecompensaUseCase
import com.sagrd.tasktally.domain.usecases.gema.ObserveRechazoGemaUseCase
import com.sagrd.tasktally.domain.usecases.gema.ObserveRecompensasGemaUseCase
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
import kotlin.coroutines.cancellation.CancellationException

@HiltViewModel
class GemaTiendaViewModel @Inject constructor(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val observeRecompensas: ObserveRecompensasGemaUseCase,
    private val canjearRecompensa: CanjearRecompensaUseCase,
    private val observeRechazo: ObserveRechazoGemaUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(GemaTiendaUiState())
    val uiState: StateFlow<GemaTiendaUiState> = _uiState.asStateFlow()

    private var zonaId = ""
    private var gemaId = ""
    private var observeJob: Job? = null

    init {
        viewModelScope.launch {
            getCurrentUserUseCase().collect { user ->
                _uiState.update {
                    it.copy(
                        gemaName = user.username ?: it.gemaName,
                        puntosDisponibles = user.puntosDisponibles ?: it.puntosDisponibles
                    )
                }
                gemaId = user.gemaId.orEmpty()
            }
        }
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

    fun onEvent(event: GemaTiendaUiEvent) {
        when (event) {
            GemaTiendaUiEvent.RefreshRecompensas -> observar()
            is GemaTiendaUiEvent.ShowCanjearConfirmation -> _uiState.update {
                it.copy(recompensaToCanjear = event.recompensa, showConfirmDialog = true)
            }
            GemaTiendaUiEvent.ConfirmCanjear -> confirmCanjear()
            GemaTiendaUiEvent.DismissCanjearConfirmation -> _uiState.update {
                it.copy(recompensaToCanjear = null, showConfirmDialog = false)
            }
            GemaTiendaUiEvent.UserMessageShown -> _uiState.update { it.copy(userMessage = null) }
        }
    }

    private fun observar() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            getCurrentUserUseCase()
                .map { it.zoneId.orEmpty() }
                .distinctUntilChanged()
                .collectLatest { zona ->
                    zonaId = zona
                    if (zona.isBlank()) return@collectLatest
                    try {
                        observeRecompensas(zona).collect { recompensas ->
                            _uiState.update { it.copy(isLoading = false, recompensas = recompensas) }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.e(e, "No se pudo cargar la tienda")
                        _uiState.update {
                            it.copy(isLoading = false, userMessage = "No se pudo cargar la tienda.")
                        }
                    }
                }
        }
    }

    private fun confirmCanjear() {
        val recompensa: RecompensaGema = _uiState.value.recompensaToCanjear ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(processingRecompensaId = recompensa.recompensaId, showConfirmDialog = false)
            }
            val result = canjearRecompensa(zonaId, gemaId, recompensa, _uiState.value.puntosDisponibles)
            _uiState.update {
                it.copy(
                    processingRecompensaId = null,
                    recompensaToCanjear = null,
                    userMessage = if (result is Resource.Error) {
                        result.message
                    } else {
                        "¡Has canjeado \"${recompensa.titulo}\" exitosamente!"
                    }
                )
            }
        }
    }
}
