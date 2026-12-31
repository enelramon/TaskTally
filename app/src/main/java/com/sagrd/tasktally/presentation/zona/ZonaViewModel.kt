package com.sagrd.tasktally.presentation.zona

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.zona.CrearGemaUseCase
import com.sagrd.tasktally.domain.usecases.zona.CrearInvitacionQrUseCase
import com.sagrd.tasktally.domain.usecases.zona.DesactivarGemaUseCase
import com.sagrd.tasktally.domain.usecases.zona.DesvincularGemaUseCase
import com.sagrd.tasktally.domain.usecases.zona.ObserveZonaUseCase
import com.sagrd.tasktally.domain.usecases.zona.UpdateZoneNameLocalUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class ZonaViewModel @Inject constructor(
    private val observeZonaUseCase: ObserveZonaUseCase,
    private val updateZoneNameUseCase: UpdateZoneNameLocalUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val crearGema: CrearGemaUseCase,
    private val crearInvitacionQr: CrearInvitacionQrUseCase,
    private val desvincularGema: DesvincularGemaUseCase,
    private val desactivarGema: DesactivarGemaUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(ZonaUiState())
    val state: StateFlow<ZonaUiState> = _state.asStateFlow()

    private var observeJob: Job? = null

    fun onEvent(event: ZonaUiEvent) {
        when (event) {
            is ZonaUiEvent.LoadZona -> loadZona(event.zonaId, event.isMentor)
            is ZonaUiEvent.OnZonaNameChange ->
                _state.update { it.copy(zonaName = event.name) }
            ZonaUiEvent.StartEditingName ->
                _state.update {
                    it.copy(
                        isEditingName = true,
                        zonaName = it.zona?.nombre ?: ""
                    )
                }
            ZonaUiEvent.SaveZonaName -> saveZonaName()
            ZonaUiEvent.CancelEditingName ->
                _state.update {
                    it.copy(
                        isEditingName = false,
                        zonaName = ""
                    )
                }
            ZonaUiEvent.Refresh -> {
                val currentState = _state.value
                loadZona(currentState.currentZonaId.orEmpty(), currentState.isMentor)
            }
            ZonaUiEvent.ShowNuevaGema -> _state.update { it.copy(nuevaGemaNombre = "") }
            is ZonaUiEvent.OnNuevaGemaNombreChange ->
                _state.update { it.copy(nuevaGemaNombre = event.nombre) }
            ZonaUiEvent.CancelarNuevaGema -> _state.update { it.copy(nuevaGemaNombre = null) }
            ZonaUiEvent.ConfirmarNuevaGema -> enZona { zonaId ->
                val result = crearGema(zonaId, _state.value.nuevaGemaNombre.orEmpty())
                _state.update {
                    if (result is Resource.Error) it.copy(userMessage = result.message)
                    else it.copy(nuevaGemaNombre = null)
                }
            }
            is ZonaUiEvent.MostrarQr -> enZona { zonaId ->
                _state.update { it.copy(isLoading = true) }
                val result = crearInvitacionQr(zonaId, event.gemaId)
                _state.update {
                    if (result is Resource.Error) it.copy(isLoading = false, userMessage = result.message)
                    else it.copy(isLoading = false, invitacion = result.data)
                }
            }
            ZonaUiEvent.CerrarQr -> _state.update { it.copy(invitacion = null) }
            is ZonaUiEvent.Desvincular -> enZona { zonaId ->
                val result = desvincularGema(zonaId, event.gemaId)
                _state.update {
                    it.copy(userMessage = if (result is Resource.Error) result.message else "Teléfono desvinculado")
                }
            }
            is ZonaUiEvent.PedirEliminarGema -> _state.update { it.copy(gemaPorEliminar = event.gema) }
            ZonaUiEvent.CancelarEliminarGema -> _state.update { it.copy(gemaPorEliminar = null) }
            ZonaUiEvent.ConfirmarEliminarGema -> enZona { zonaId ->
                val gema = _state.value.gemaPorEliminar ?: return@enZona
                val result = desactivarGema(zonaId, gema.gemaId)
                _state.update {
                    it.copy(
                        gemaPorEliminar = null,
                        userMessage = if (result is Resource.Error) result.message else "Gema eliminada"
                    )
                }
            }
            ZonaUiEvent.UserMessageShown ->
                _state.update { it.copy(userMessage = null) }
        }
    }

    private fun enZona(accion: suspend (String) -> Unit) {
        val zonaId = _state.value.currentZonaId ?: return
        viewModelScope.launch { accion(zonaId) }
    }

    private fun loadZona(zonaId: String, isMentor: Boolean) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoading = true,
                    currentZonaId = zonaId.ifBlank { null },
                    isMentor = isMentor
                )
            }

            try {
                val resolvedZonaId = zonaId.ifBlank {
                    getCurrentUserUseCase().first().zoneId.orEmpty()
                }
                if (resolvedZonaId.isBlank()) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            zona = null,
                            gemas = emptyList(),
                            userMessage = "No tienes una zona asignada"
                        )
                    }
                    return@launch
                }

                _state.update { it.copy(currentZonaId = resolvedZonaId) }

                observeZonaUseCase(resolvedZonaId)
                    .catch { e ->
                        Timber.e(e, "loadZona falló")
                        _state.update {
                            it.copy(
                                isLoading = false,
                                userMessage = "Error al cargar la zona: ${e.message}"
                            )
                        }
                    }
                    .collectLatest { zona ->
                        _state.update {
                            it.copy(
                                zona = zona,
                                gemas = zona?.gemas ?: emptyList(),
                                invitacion = it.invitacion?.takeUnless { invitacion ->
                                    val antes = it.gemas.firstOrNull { g -> g.gemaId == invitacion.gemaId }
                                    val ahora = zona?.gemas?.firstOrNull { g -> g.gemaId == invitacion.gemaId }
                                    antes?.vinculada == false && ahora?.vinculada == true
                                },
                                isLoading = false
                            )
                        }
                    }
            } catch (e: Exception) {
                Timber.e(e, "loadZona falló")
                _state.update {
                    it.copy(
                        isLoading = false,
                        userMessage = "Error al cargar la zona: ${e.message}"
                    )
                }
            }
        }
    }

    private fun saveZonaName() = viewModelScope.launch {
        val currentState = _state.value
        val zona = currentState.zona
        val newName = currentState.zonaName.trim()

        if (zona == null || newName.isEmpty()) {
            _state.update { it.copy(userMessage = "Nombre de zona no válido") }
            return@launch
        }

        _state.update { it.copy(isLoading = true) }

        when (val result = updateZoneNameUseCase(zona.zonaId, newName)) {
            is Resource.Success -> {
                _state.update {
                    it.copy(
                        zona = zona.copy(nombre = newName),
                        isEditingName = false,
                        zonaName = "",
                        isLoading = false,
                        userMessage = "Nombre de zona actualizado"
                    )
                }
            }
            is Resource.Error -> {
                Timber.w("saveZonaName falló: %s", result.message)
                _state.update {
                    it.copy(
                        isLoading = false,
                        userMessage = result.message ?: "Error al actualizar el nombre"
                    )
                }
            }
            is Resource.Loading -> Unit
        }
    }
}
