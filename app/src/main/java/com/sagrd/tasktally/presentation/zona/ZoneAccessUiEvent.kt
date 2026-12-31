package com.sagrd.tasktally.presentation.zona

sealed interface ZoneAccessUiEvent {
    data class OnZoneCodeChange(val zoneCode: String) : ZoneAccessUiEvent
    data object JoinZone : ZoneAccessUiEvent
    data object UserMessageShown : ZoneAccessUiEvent
    data object ZoneAccessHandled : ZoneAccessUiEvent
}
