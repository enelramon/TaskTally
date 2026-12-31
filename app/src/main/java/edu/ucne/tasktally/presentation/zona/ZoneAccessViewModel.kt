package edu.ucne.tasktally.presentation.zona

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.ucne.tasktally.domain.common.Resource
import edu.ucne.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import edu.ucne.tasktally.domain.usecases.gema.zona.JoinZoneRemoteUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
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

    private val _uiEffect = Channel<ZoneAccessUiEffect>(Channel.BUFFERED)
    val uiEffect = _uiEffect.receiveAsFlow()

    private var currentGemaId: Int? = null

    init {
        loadCurrentUser()
    }

    private fun loadCurrentUser() {
        viewModelScope.launch {
            getCurrentUserUseCase().collectLatest { userData ->
                currentGemaId = userData.gemaId
            }
        }
    }

    fun onEvent(event: ZoneAccessUiEvent) {
        when (event) {
            is ZoneAccessUiEvent.OnZoneCodeChange ->
                _state.update { it.copy(zoneCode = event.zoneCode.uppercase()) }
            ZoneAccessUiEvent.JoinZone -> joinZone()
        }
    }

    private fun joinZone() {
        val gemaId = currentGemaId
        if (gemaId == null) {
            emitEffect(ZoneAccessUiEffect.ShowMessage("Error: No se pudo identificar el usuario"))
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
                                    zoneCode = ""
                                )
                            }
                            _uiEffect.send(
                                ZoneAccessUiEffect.ShowMessage("¡Te has unido a $zoneName exitosamente!")
                            )
                            _uiEffect.send(ZoneAccessUiEffect.ZoneAccessGranted)
                        }
                        is Resource.Error -> {
                            Timber.w("joinZone falló: %s", resource.message)
                            _state.update { it.copy(isLoading = false) }
                            _uiEffect.send(
                                ZoneAccessUiEffect.ShowMessage(
                                    resource.message ?: "Error al unirse a la zona"
                                )
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "joinZone falló")
                _state.update { it.copy(isLoading = false) }
                emitEffect(ZoneAccessUiEffect.ShowMessage("Error inesperado al unirse a la zona"))
            }
        }
    }

    private fun emitEffect(effect: ZoneAccessUiEffect) {
        viewModelScope.launch {
            _uiEffect.send(effect)
        }
    }
}
