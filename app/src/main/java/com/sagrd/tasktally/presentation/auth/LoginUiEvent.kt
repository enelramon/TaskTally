package com.sagrd.tasktally.presentation.auth

sealed interface LoginUiEvent {
    data class GoogleIdTokenObtained(val idToken: String) : LoginUiEvent
    data class CredentialRequestFailed(val message: String) : LoginUiEvent
    data object ScanQrUnavailable : LoginUiEvent
    data object Logout : LoginUiEvent
    data object RefreshZoneAccess : LoginUiEvent
    data object UserMessageShown : LoginUiEvent
}
