package com.sagrd.tasktally.presentation.auth

sealed interface RegisterUiEvent {
    data class OnUsernameChange(val value: String) : RegisterUiEvent
    data class OnEmailChange(val value: String) : RegisterUiEvent
    data class OnPasswordChange(val value: String) : RegisterUiEvent
    data class OnConfirmPasswordChange(val value: String) : RegisterUiEvent
    data class OnRoleChange(val role: String) : RegisterUiEvent
    data object SubmitRegister : RegisterUiEvent
    data object UserMessageShown : RegisterUiEvent
    data object NavigationHandled : RegisterUiEvent
}
