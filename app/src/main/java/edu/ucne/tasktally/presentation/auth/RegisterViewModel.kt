package edu.ucne.tasktally.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.ucne.tasktally.domain.common.Resource
import edu.ucne.tasktally.domain.usecases.auth.RegisterUseCase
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
class RegisterViewModel @Inject constructor(
    private val registerUseCase: RegisterUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    private val _uiEffect = Channel<RegisterUiEffect>(Channel.BUFFERED)
    val uiEffect = _uiEffect.receiveAsFlow()

    fun onEvent(event: RegisterUiEvent) {
        when (event) {
            is RegisterUiEvent.OnUsernameChange ->
                _uiState.update { it.copy(username = event.value) }
            is RegisterUiEvent.OnEmailChange ->
                _uiState.update { it.copy(email = event.value) }
            is RegisterUiEvent.OnPasswordChange ->
                _uiState.update { it.copy(password = event.value) }
            is RegisterUiEvent.OnConfirmPasswordChange ->
                _uiState.update { it.copy(confirmPassword = event.value) }
            is RegisterUiEvent.OnRoleChange ->
                _uiState.update { it.copy(role = event.role) }
            RegisterUiEvent.SubmitRegister -> submitRegister()
        }
    }

    private fun submitRegister() {
        val currentState = _uiState.value
        if (currentState.isLoading) return

        _uiState.update { it.copy(isLoading = true) }

        viewModelScope.launch {
            try {
                when (val result = registerUseCase(
                    currentState.username,
                    currentState.password,
                    currentState.confirmPassword,
                    currentState.email.takeIf { it.isNotBlank() },
                    currentState.role
                )) {
                    is Resource.Success -> {
                        val message = result.data?.message
                            ?: "Registro exitoso. Inicia sesión con tus credenciales."
                        _uiState.value = RegisterUiState()
                        _uiEffect.send(RegisterUiEffect.RegisterSuccess(message))
                    }
                    is Resource.Error -> {
                        Timber.w("Registro rechazado: %s", result.message)
                        _uiState.update { it.copy(isLoading = false) }
                        _uiEffect.send(
                            RegisterUiEffect.ShowError(
                                result.message ?: "No se pudo completar el registro"
                            )
                        )
                    }
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "submitRegister falló")
                _uiState.update { it.copy(isLoading = false) }
                _uiEffect.send(RegisterUiEffect.ShowError("Error inesperado al registrarse"))
            }
        }
    }
}
