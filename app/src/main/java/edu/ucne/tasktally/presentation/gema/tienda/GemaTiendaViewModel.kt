package edu.ucne.tasktally.presentation.gema.tienda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.ucne.tasktally.domain.common.Resource
import edu.ucne.tasktally.domain.models.RecompensaGema
import edu.ucne.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import edu.ucne.tasktally.domain.usecases.gema.GetRecompensasRemoteUseCase
import edu.ucne.tasktally.domain.usecases.gema.tienda.CanjearRecompensaUseCase
import edu.ucne.tasktally.domain.usecases.gema.tienda.GetPuntosGemaUseCase
import edu.ucne.tasktally.domain.usecases.gema.tienda.GetRecompensasGemaUseCase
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
class GemaTiendaViewModel @Inject constructor(
    private val getRecompensasGemaUseCase: GetRecompensasGemaUseCase,
    private val getRecompensasRemoteUseCase: GetRecompensasRemoteUseCase,
    private val canjearRecompensaUseCase: CanjearRecompensaUseCase,
    private val getPuntosGemaUseCase: GetPuntosGemaUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val triggerSyncUseCase: TriggerSyncUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(GemaTiendaUiState())
    val uiState: StateFlow<GemaTiendaUiState> = _uiState.asStateFlow()

    private val _uiEffect = Channel<GemaTiendaUiEffect>(Channel.BUFFERED)
    val uiEffect = _uiEffect.receiveAsFlow()

    init {
        loadCurrentUser()
    }

    private fun loadCurrentUser() {
        viewModelScope.launch {
            getCurrentUserUseCase().collect { userData ->
                val gemaId = userData.gemaId
                val zoneId = userData.zoneId
                val gemaName = userData.username ?: "Gema"
                val puntosDisponibles = userData.puntosDisponibles ?: 0

                if (gemaId != null && gemaId != _uiState.value.gemaId) {
                    _uiState.update {
                        it.copy(
                            gemaId = gemaId,
                            zoneId = zoneId ?: 0,
                            gemaName = gemaName,
                            puntosDisponibles = puntosDisponibles
                        )
                    }
                    loadRecompensasFromRemote()
                } else if (gemaId == null) {
                    emitError(
                        "Usuario no tiene asignado un ID de gema. Contacte al administrador."
                    )
                } else {
                    _uiState.update {
                        it.copy(puntosDisponibles = puntosDisponibles)
                    }
                }
            }
        }
    }

    fun onEvent(event: GemaTiendaUiEvent) {
        when (event) {
            is GemaTiendaUiEvent.LoadRecompensas -> loadRecompensas()
            is GemaTiendaUiEvent.RefreshRecompensas -> loadRecompensasFromRemote()
            is GemaTiendaUiEvent.ShowCanjearConfirmation -> showCanjearConfirmation(event.recompensa)
            is GemaTiendaUiEvent.ConfirmCanjear -> confirmCanjear()
            is GemaTiendaUiEvent.DismissCanjearConfirmation -> dismissCanjearConfirmation()
        }
    }

    private fun loadPuntosDisponibles() {
        viewModelScope.launch {
            try {
                val puntos = getPuntosGemaUseCase(
                    gemaId = _uiState.value.gemaId,
                    zoneId = _uiState.value.zoneId
                )
                _uiState.update { it.copy(puntosDisponibles = puntos) }
            } catch (e: Exception) {
                Timber.e(e, "loadPuntosDisponibles falló")
            }
        }
    }

    private fun loadRecompensas() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val recompensas = getRecompensasGemaUseCase()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        recompensas = recompensas
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "loadRecompensas falló")
                _uiState.update { it.copy(isLoading = false) }
                emitError(e.message ?: "Error desconocido")
            }
        }
    }

    private fun loadRecompensasFromRemote() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val result = getRecompensasRemoteUseCase(_uiState.value.gemaId)

                when (result) {
                    is Resource.Success -> {
                        loadPuntosDisponibles()
                        loadRecompensas()
                    }
                    is Resource.Error -> {
                        Timber.w("Sincronización remota falló: %s", result.message)
                        emitError("No se pudo sincronizar. Mostrando datos locales.")
                        loadRecompensas()
                        loadPuntosDisponibles()
                    }
                    is Resource.Loading -> {
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "loadRecompensasFromRemote falló")
                emitError("Error al sincronizar. Mostrando datos locales.")
                loadRecompensas()
                loadPuntosDisponibles()
            }
        }
    }

    private fun showCanjearConfirmation(recompensa: RecompensaGema) {
        if (_uiState.value.puntosDisponibles < recompensa.precio) {
            emitError(
                "No tienes suficientes puntos. Necesitas ${recompensa.precio} puntos y tienes ${_uiState.value.puntosDisponibles}."
            )
            return
        }

        _uiState.update {
            it.copy(
                recompensaToCanjear = recompensa,
                showConfirmDialog = true
            )
        }
    }

    private fun confirmCanjear() {
        val recompensa = _uiState.value.recompensaToCanjear ?: return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    processingRecompensaId = recompensa.recompensaId,
                    showConfirmDialog = false
                )
            }

            try {
                when (val result = canjearRecompensaUseCase(
                    recompensaId = recompensa.recompensaId,
                    gemaId = _uiState.value.gemaId
                )) {
                    is Resource.Success -> {
                        triggerSyncUseCase()

                        _uiState.update {
                            it.copy(
                                processingRecompensaId = null,
                                recompensaToCanjear = null
                            )
                        }

                        _uiEffect.send(
                            GemaTiendaUiEffect.ShowSuccess(
                                "¡Has canjeado \"${recompensa.titulo}\" exitosamente!"
                            )
                        )

                        loadRecompensas()
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                processingRecompensaId = null,
                                recompensaToCanjear = null
                            )
                        }
                        emitError(result.message ?: "Error al canjear recompensa")
                    }
                    is Resource.Loading -> Unit
                }
            } catch (e: Exception) {
                Timber.e(e, "confirmCanjear falló")
                _uiState.update {
                    it.copy(
                        processingRecompensaId = null,
                        recompensaToCanjear = null
                    )
                }
                emitError("Error al canjear recompensa")
            }
        }
    }

    private fun dismissCanjearConfirmation() {
        _uiState.update {
            it.copy(
                recompensaToCanjear = null,
                showConfirmDialog = false
            )
        }
    }

    private fun emitError(message: String) {
        viewModelScope.launch {
            _uiEffect.send(GemaTiendaUiEffect.ShowError(message))
        }
    }
}
