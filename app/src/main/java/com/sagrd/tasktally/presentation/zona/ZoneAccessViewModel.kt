package com.sagrd.tasktally.presentation.zona

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.gema.zona.JoinZoneRemoteUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class ZoneAccessViewModel @Inject constructor(
    private val joinZoneUseCase: JoinZoneRemoteUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(ZoneAccessUiState())
    val state: StateFlow<ZoneAccessUiState> = _state.asStateFlow()

    private var currentGemaId: Int? = null

    init {
        loadCurrentUser()
    }

    private fun loadCurrentUser() {
        viewModelScope.launch {
            getCurrentUserUseCase().collectLatest { userData ->
                currentGemaId = userData.gemaId?.toIntOrNull()
            }
        }
    }

    fun onEvent(event: ZoneAccessUiEvent) {
        when (event) {
            is ZoneAccessUiEvent.OnZoneCodeChange ->
                _state.update { it.copy(zoneCode = event.zoneCode.uppercase()) }
            ZoneAccessUiEvent.JoinZone -> joinZone()
            ZoneAccessUiEvent.UserMessageShown ->
                _state.update { it.copy(userMessage = null) }
            ZoneAccessUiEvent.ZoneAccessHandled ->
                _state.update { it.copy(hasZoneAccess = false) }
        }
    }

    private fun joinZone() {
        val gemaId = currentGemaId
        if (gemaId == null) {
            _state.update { it.copy(userMessage = "Error: No se pudo identificar el usuario") }
            return
        }

        val zoneCode = _state.value.zoneCode.trim()

        viewModelScope.launch {
            try {
                joinZoneUseCase(gemaId, zoneCode).collectLatest { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _state.update { it.copy(isLoading = true) }
                        }
                        is Resource.Success -> {
                            val zoneName = resource.data?.zoneName ?: "la zona"
                            _state.update {
                                it.copy(
                                    isLoading = false,
                                    zoneCode = "",
                                    hasZoneAccess = true,
                                    userMessage = "¡Te has unido a $zoneName exitosamente!"
                                )
                            }
                        }
                        is Resource.Error -> {
                            Timber.w("joinZone falló: %s", resource.message)
                            _state.update {
                                it.copy(
                                    isLoading = false,
                                    userMessage = resource.message ?: "Error al unirse a la zona"
                                )
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "joinZone falló")
                _state.update {
                    it.copy(
                        isLoading = false,
                        userMessage = "Error inesperado al unirse a la zona"
                    )
                }
            }
        }
    }
}
