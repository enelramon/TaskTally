package com.sagrd.tasktally.presentation.auth

sealed interface LoginUiEvent {
    data class OnUsernameChange(val value: String) : LoginUiEvent
    data class OnPasswordChange(val value: String) : LoginUiEvent
    data object SubmitLogin : LoginUiEvent
    data object Logout : LoginUiEvent
    data object RefreshZoneAccess : LoginUiEvent
    data object UserMessageShown : LoginUiEvent
}
