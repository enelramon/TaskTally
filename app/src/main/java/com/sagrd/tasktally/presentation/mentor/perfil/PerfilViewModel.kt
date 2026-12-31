package com.sagrd.tasktally.presentation.mentor.perfil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class PerfilViewModel @Inject constructor(
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(PerfilUiState())
    val state: StateFlow<PerfilUiState> = _state.asStateFlow()

    init {
        onEvent(PerfilUiEvent.LoadPerfil)
    }

    fun onEvent(event: PerfilUiEvent) {
        when (event) {
            PerfilUiEvent.LoadPerfil -> loadPerfilData()
            PerfilUiEvent.OnNavigateToZona ->
                _state.update { it.copy(navigateToZona = true) }
            PerfilUiEvent.OnLogout ->
                _state.update {
                    if (it.isGema) it.copy(confirmarSalida = true) else it.copy(shouldLogout = true)
                }
            PerfilUiEvent.ConfirmLogout ->
                _state.update { it.copy(confirmarSalida = false, shouldLogout = true) }
            PerfilUiEvent.DismissLogout ->
                _state.update { it.copy(confirmarSalida = false) }
            PerfilUiEvent.UserMessageShown ->
                _state.update { it.copy(userMessage = null) }
            PerfilUiEvent.NavigationHandled ->
                _state.update { it.copy(navigateToZona = false, shouldLogout = false) }
        }
    }

    private fun loadPerfilData() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            try {
                val userData = getCurrentUserUseCase().first()
                _state.update {
                    it.copy(
                        isLoading = false,
                        userName = userData.username ?: "Usuario",
                        totalPoints = userData.puntosDisponibles ?: 0,
                        isGema = userData.role == "gema"
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "loadPerfilData falló")
                _state.update {
                    it.copy(
                        isLoading = false,
                        userMessage = "No se pudo cargar el perfil"
                    )
                }
            }
        }
    }
}
