package com.sagrd.tasktally.presentation.zona

sealed interface ZonaUiEvent {
    data class LoadZona(val userId: String, val isMentor: Boolean) : ZonaUiEvent
    data class OnZonaNameChange(val name: String) : ZonaUiEvent
    data object StartEditingName : ZonaUiEvent
    data object SaveZonaName : ZonaUiEvent
    data object CancelEditingName : ZonaUiEvent
    data object GenerateNewJoinCode : ZonaUiEvent
    data object ShowJoinCodeDialog : ZonaUiEvent
    data object HideJoinCodeDialog : ZonaUiEvent
    data object Refresh : ZonaUiEvent
    data object UserMessageShown : ZonaUiEvent
}
