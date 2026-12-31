package com.sagrd.tasktally.presentation.mentor.perfil

sealed interface PerfilUiEvent {
    data object LoadPerfil : PerfilUiEvent
    data object OnNavigateToZona : PerfilUiEvent
    data object ConfirmLogout : PerfilUiEvent
    data object DismissLogout : PerfilUiEvent
    data object OnLogout : PerfilUiEvent
    data object UserMessageShown : PerfilUiEvent
    data object NavigationHandled : PerfilUiEvent
}
