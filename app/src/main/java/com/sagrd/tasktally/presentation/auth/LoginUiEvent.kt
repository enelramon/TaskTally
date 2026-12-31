package com.sagrd.tasktally.presentation.auth

sealed interface LoginUiEvent {
    data class GoogleIdTokenObtained(val idToken: String) : LoginUiEvent
    data class CredentialRequestFailed(val message: String) : LoginUiEvent
    data object ScanQr : LoginUiEvent
    data object Logout : LoginUiEvent
    data object UserMessageShown : LoginUiEvent
}
