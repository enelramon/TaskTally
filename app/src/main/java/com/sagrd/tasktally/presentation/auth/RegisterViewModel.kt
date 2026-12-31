package com.sagrd.tasktally.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.usecases.auth.RegisterUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
            RegisterUiEvent.UserMessageShown ->
                _uiState.update { it.copy(userMessage = null) }
            RegisterUiEvent.NavigationHandled ->
                _uiState.value = RegisterUiState()
        }
    }

    private fun submitRegister() {
        val currentState = _uiState.value
        if (currentState.isLoading) return

        _uiState.update { it.copy(isLoading = true, userMessage = null) }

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
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                registrationSuccess = true
                            )
                        }
                    }
                    is Resource.Error -> {
                        Timber.w("Registro rechazado: %s", result.message)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                userMessage = result.message ?: "No se pudo completar el registro"
                            )
                        }
                    }
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "submitRegister falló")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        userMessage = "Error inesperado al registrarse"
                    )
                }
            }
        }
    }
}
