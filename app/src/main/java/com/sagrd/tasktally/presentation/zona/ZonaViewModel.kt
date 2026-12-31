package com.sagrd.tasktally.presentation.zona

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.gema.zona.GetGemaZonaByIdUseCase
import com.sagrd.tasktally.domain.usecases.mentor.zona.GetMentorZonaByIdUseCase
import com.sagrd.tasktally.domain.usecases.mentor.zona.UpdateZoneCodeRemoteUseCase
import com.sagrd.tasktally.domain.usecases.zona.UpdateZoneNameLocalUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class ZonaViewModel @Inject constructor(
    private val getMentorZonaByIdUseCase: GetMentorZonaByIdUseCase,
    private val getGemaZonaByIdUseCase: GetGemaZonaByIdUseCase,
    private val updateZoneNameUseCase: UpdateZoneNameLocalUseCase,
    private val updateZoneCodeUseCase: UpdateZoneCodeRemoteUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(ZonaUiState())
    val state: StateFlow<ZonaUiState> = _state.asStateFlow()

    fun onEvent(event: ZonaUiEvent) {
        when (event) {
            is ZonaUiEvent.LoadZona -> loadZona(event.userId, event.isMentor)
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
            ZonaUiEvent.GenerateNewJoinCode -> generateNewJoinCode()
            ZonaUiEvent.ShowJoinCodeDialog ->
                _state.update { it.copy(showJoinCodeDialog = true) }
            ZonaUiEvent.HideJoinCodeDialog ->
                _state.update { it.copy(showJoinCodeDialog = false) }
            ZonaUiEvent.Refresh -> {
                val currentState = _state.value
                if (currentState.currentUserId != null) {
                    loadZona(currentState.currentUserId, currentState.isMentor)
                }
            }
            ZonaUiEvent.UserMessageShown ->
                _state.update { it.copy(userMessage = null) }
        }
    }

    private fun loadZona(userId: String, isMentor: Boolean) = viewModelScope.launch {
        _state.update {
            it.copy(
                isLoading = true,
                currentUserId = userId,
                isMentor = isMentor
            )
        }

        try {
            if (isMentor) {
                val mentorId = userId.toIntOrNull()
                if (mentorId == null) {
                    _state.update { it.copy(isLoading = false, userMessage = "ID de mentor inválido") }
                    return@launch
                }

                val userData = getCurrentUserUseCase().first()
                val zoneId = userData.zoneId?.toIntOrNull()

                if (zoneId == null || zoneId <= 0) {
                    _state.update { it.copy(isLoading = false, userMessage = "No tienes una zona asignada") }
                    return@launch
                }

                val zona = getMentorZonaByIdUseCase(mentorId, zoneId)
                _state.update {
                    it.copy(
                        zona = zona,
                        gemas = zona?.gemas ?: emptyList(),
                        isLoading = false
                    )
                }
            } else {
                val gemaId = userId.toIntOrNull()
                if (gemaId == null) {
                    _state.update { it.copy(isLoading = false, userMessage = "ID de gema inválido") }
                    return@launch
                }

                val userData = getCurrentUserUseCase().first()
                val zoneId = userData.zoneId?.toIntOrNull()

                if (zoneId == null || zoneId <= 0) {
                    _state.update { it.copy(isLoading = false, userMessage = "No tienes una zona asignada") }
                    return@launch
                }

                val zona = getGemaZonaByIdUseCase(gemaId, zoneId)
                _state.update {
                    it.copy(
                        zona = zona,
                        gemas = zona?.gemas ?: emptyList(),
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

    private fun saveZonaName() = viewModelScope.launch {
        val currentState = _state.value
        val zona = currentState.zona
        val newName = currentState.zonaName.trim()
        val zoneId = zona?.zonaId?.toIntOrNull()

        if (zona == null || newName.isEmpty() || zoneId == null) {
            _state.update { it.copy(userMessage = "Nombre de zona no válido") }
            return@launch
        }

        _state.update { it.copy(isLoading = true) }

        try {
            updateZoneNameUseCase(zoneId, newName)
            val updatedZona = zona.copy(nombre = newName)
            _state.update {
                it.copy(
                    zona = updatedZona,
                    isEditingName = false,
                    zonaName = "",
                    isLoading = false,
                    userMessage = "Nombre de zona actualizado"
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "saveZonaName falló")
            _state.update {
                it.copy(
                    isLoading = false,
                    userMessage = "Error al actualizar el nombre: ${e.message}"
                )
            }
        }
    }

    private fun generateNewJoinCode() = viewModelScope.launch {
        val currentState = _state.value
        val zona = currentState.zona
        val mentorId = currentState.currentUserId?.toIntOrNull()
        val zonaIdInt = zona?.zonaId?.toIntOrNull()

        if (zona == null || mentorId == null || zonaIdInt == null || zonaIdInt == 0) {
            _state.update { it.copy(userMessage = "No hay zona disponible") }
            return@launch
        }

        _state.update { it.copy(isLoading = true) }

        try {
            when (val result = updateZoneCodeUseCase(zonaIdInt, mentorId)) {
                is Resource.Success -> {
                    loadZona(currentState.currentUserId, currentState.isMentor)
                    _state.update {
                        it.copy(
                            isLoading = false,
                            userMessage = "Código de acceso actualizado"
                        )
                    }
                }
                is Resource.Error -> {
                    Timber.w("generateNewJoinCode falló: %s", result.message)
                    _state.update {
                        it.copy(
                            isLoading = false,
                            userMessage = result.message ?: "Error al generar nuevo código"
                        )
                    }
                }
                is Resource.Loading -> Unit
            }
        } catch (e: Exception) {
            Timber.e(e, "generateNewJoinCode falló")
            _state.update {
                it.copy(
                    isLoading = false,
                    userMessage = "Error al generar nuevo código: ${e.message}"
                )
            }
        }
    }
}
