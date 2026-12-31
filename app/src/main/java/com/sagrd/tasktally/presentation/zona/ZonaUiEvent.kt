package com.sagrd.tasktally.presentation.zona

import com.sagrd.tasktally.domain.models.Gema

sealed interface ZonaUiEvent {
    data class LoadZona(val zonaId: String, val isMentor: Boolean) : ZonaUiEvent
    data class OnZonaNameChange(val name: String) : ZonaUiEvent
    data object StartEditingName : ZonaUiEvent
    data object SaveZonaName : ZonaUiEvent
    data object CancelEditingName : ZonaUiEvent
    data object Refresh : ZonaUiEvent
    data object ShowNuevaGema : ZonaUiEvent
    data class OnNuevaGemaNombreChange(val nombre: String) : ZonaUiEvent
    data object ConfirmarNuevaGema : ZonaUiEvent
    data object CancelarNuevaGema : ZonaUiEvent
    data class MostrarQr(val gemaId: String) : ZonaUiEvent
    data object CerrarQr : ZonaUiEvent
    data class Desvincular(val gemaId: String) : ZonaUiEvent
    data class PedirEliminarGema(val gema: Gema) : ZonaUiEvent
    data object ConfirmarEliminarGema : ZonaUiEvent
    data object CancelarEliminarGema : ZonaUiEvent
    data object UserMessageShown : ZonaUiEvent
}
