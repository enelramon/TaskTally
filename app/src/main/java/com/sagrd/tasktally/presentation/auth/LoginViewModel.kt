package com.sagrd.tasktally.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.usecases.auth.GetAuthStatusUseCase
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.auth.LogoutUseCase
import com.sagrd.tasktally.domain.usecases.auth.SignInWithGoogleUseCase
import com.sagrd.tasktally.domain.usecases.gema.CheckGemaZoneAccessUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val getAuthStatusUseCase: GetAuthStatusUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val checkGemaZoneAccessUseCase: CheckGemaZoneAccessUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    init {
        observeAuthSession()
    }

    private fun observeAuthSession() {
        viewModelScope.launch {
            getAuthStatusUseCase().collectLatest { loggedIn ->
                _isLoggedIn.value = loggedIn
                if (loggedIn) {
                    getCurrentUserUseCase().collectLatest { userData ->
                        val userUiState = UserUiState(
                            userId = userData.userId ?: "",
                            username = userData.username ?: "",
                            email = userData.email ?: "",
                            role = userData.role ?: "",
                            mentorId = userData.mentorId,
                            gemaId = userData.gemaId,
                            zoneId = userData.zoneId
                        )

                        _uiState.update { it.copy(currentUser = userUiState) }

                        if (userUiState.role == "gema" && !userUiState.zoneId.isNullOrBlank()) {
                            checkZoneAccess(userUiState.zoneId)
                        } else if (userUiState.role == "mentor") {
                            _uiState.update { it.copy(hasZoneAccess = true) }
                        } else {
                            _uiState.update { it.copy(hasZoneAccess = false) }
                        }
                    }
                } else {
                    _uiState.update { it.copy(currentUser = null, hasZoneAccess = false) }
                }
            }
        }
    }

    fun onEvent(event: LoginUiEvent) {
        when (event) {
            is LoginUiEvent.GoogleIdTokenObtained -> signInWithGoogle(event.idToken)
            is LoginUiEvent.CredentialRequestFailed ->
                _uiState.update { it.copy(isLoading = false, userMessage = event.message) }
            LoginUiEvent.ScanQrUnavailable ->
                _uiState.update {
                    it.copy(userMessage = "El escáner QR para Gemas estará disponible en el siguiente paso.")
                }
            LoginUiEvent.Logout -> logout()
            LoginUiEvent.RefreshZoneAccess -> refreshZoneAccess()
            LoginUiEvent.UserMessageShown ->
                _uiState.update { it.copy(userMessage = null) }
        }
    }

    private fun signInWithGoogle(idToken: String) {
        val currentState = _uiState.value
        if (currentState.isLoading) return

        _uiState.update { it.copy(isLoading = true, userMessage = null) }

        viewModelScope.launch {
            try {
                when (val result = signInWithGoogleUseCase(idToken)) {
                    is Resource.Success -> {
                        _uiState.update { it.copy(isLoading = false) }
                    }
                    is Resource.Error -> {
                        Timber.w("Inicio de sesión con Google rechazado: %s", result.message)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                userMessage = result.message ?: "No se pudo iniciar sesión con Google."
                            )
                        }
                    }
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "signInWithGoogle falló")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        userMessage = "Error inesperado al iniciar sesión."
                    )
                }
            }
        }
    }

    private fun logout() {
        viewModelScope.launch {
            try {
                logoutUseCase()
            } catch (e: Exception) {
                Timber.e(e, "logout falló")
            } finally {
                _uiState.value = LoginUiState()
            }
        }
    }

    private suspend fun checkZoneAccess(zoneId: String) {
        when (val result = checkGemaZoneAccessUseCase(zoneId)) {
            is Resource.Success -> {
                _uiState.update { it.copy(hasZoneAccess = result.data ?: false) }
            }
            is Resource.Error -> {
                Timber.w("Verificación de zona falló: %s", result.message)
                _uiState.update {
                    it.copy(
                        hasZoneAccess = false,
                        userMessage = result.message ?: "Error al verificar acceso a la zona"
                    )
                }
            }
            is Resource.Loading -> Unit
        }
    }

    private fun refreshZoneAccess() {
        viewModelScope.launch {
            try {
                val currentUser = _uiState.value.currentUser
                if (currentUser?.role == "gema") {
                    val userData = getCurrentUserUseCase().first()
                    val zoneId = userData.zoneId
                    if (!zoneId.isNullOrBlank()) {
                        checkZoneAccess(zoneId)
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "refreshZoneAccess falló")
                _uiState.update {
                    it.copy(userMessage = "No se pudo actualizar el acceso a la zona")
                }
            }
        }
    }
}
