package com.sagrd.tasktally.presentation.gema.tienda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaGema
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.gema.GetRecompensasRemoteUseCase
import com.sagrd.tasktally.domain.usecases.gema.tienda.CanjearRecompensaUseCase
import com.sagrd.tasktally.domain.usecases.gema.tienda.GetPuntosGemaUseCase
import com.sagrd.tasktally.domain.usecases.gema.tienda.GetRecompensasGemaUseCase
import com.sagrd.tasktally.domain.usecases.sync.TriggerSyncUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    init {
        loadCurrentUser()
    }

    private fun loadCurrentUser() {
        viewModelScope.launch {
            getCurrentUserUseCase().collect { userData ->
                val gemaId = userData.gemaId?.toIntOrNull()
                val zoneId = userData.zoneId?.toIntOrNull()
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
                    _uiState.update {
                        it.copy(
                            userMessage = "Usuario no tiene asignado un ID de gema. Contacte al administrador."
                        )
                    }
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
            GemaTiendaUiEvent.LoadRecompensas -> loadRecompensas()
            GemaTiendaUiEvent.RefreshRecompensas -> loadRecompensasFromRemote()
            is GemaTiendaUiEvent.ShowCanjearConfirmation -> showCanjearConfirmation(event.recompensa)
            GemaTiendaUiEvent.ConfirmCanjear -> confirmCanjear()
            GemaTiendaUiEvent.DismissCanjearConfirmation -> dismissCanjearConfirmation()
            GemaTiendaUiEvent.UserMessageShown ->
                _uiState.update { it.copy(userMessage = null) }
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
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        userMessage = e.message ?: "Error desconocido"
                    )
                }
            }
        }
    }

    private fun loadRecompensasFromRemote() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                when (val result = getRecompensasRemoteUseCase(_uiState.value.gemaId)) {
                    is Resource.Success -> {
                        loadPuntosDisponibles()
                        loadRecompensas()
                    }
                    is Resource.Error -> {
                        Timber.w("Sincronización remota falló: %s", result.message)
                        _uiState.update {
                            it.copy(userMessage = "No se pudo sincronizar. Mostrando datos locales.")
                        }
                        loadRecompensas()
                        loadPuntosDisponibles()
                    }
                    is Resource.Loading -> Unit
                }
            } catch (e: Exception) {
                Timber.e(e, "loadRecompensasFromRemote falló")
                _uiState.update {
                    it.copy(userMessage = "Error al sincronizar. Mostrando datos locales.")
                }
                loadRecompensas()
                loadPuntosDisponibles()
            }
        }
    }

    private fun showCanjearConfirmation(recompensa: RecompensaGema) {
        if (_uiState.value.puntosDisponibles < recompensa.precio) {
            _uiState.update {
                it.copy(
                    userMessage = "No tienes suficientes puntos. Necesitas ${recompensa.precio} puntos y tienes ${it.puntosDisponibles}."
                )
            }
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
                                recompensaToCanjear = null,
                                userMessage = "¡Has canjeado \"${recompensa.titulo}\" exitosamente!"
                            )
                        }
                        loadRecompensas()
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                processingRecompensaId = null,
                                recompensaToCanjear = null,
                                userMessage = result.message ?: "Error al canjear recompensa"
                            )
                        }
                    }
                    is Resource.Loading -> Unit
                }
            } catch (e: Exception) {
                Timber.e(e, "confirmCanjear falló")
                _uiState.update {
                    it.copy(
                        processingRecompensaId = null,
                        recompensaToCanjear = null,
                        userMessage = "Error al canjear recompensa"
                    )
                }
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
}
