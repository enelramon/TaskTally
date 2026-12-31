package edu.ucne.tasktally.presentation.zona

sealed interface ZoneAccessUiEvent {
    data class OnZoneCodeChange(val zoneCode: String) : ZoneAccessUiEvent
    data object JoinZone : ZoneAccessUiEvent
}
