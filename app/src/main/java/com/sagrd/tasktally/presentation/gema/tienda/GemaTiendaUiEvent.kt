package com.sagrd.tasktally.presentation.gema.tienda

import com.sagrd.tasktally.domain.models.RecompensaGema

sealed interface GemaTiendaUiEvent {
    data object LoadRecompensas : GemaTiendaUiEvent
    data object RefreshRecompensas : GemaTiendaUiEvent
    data class ShowCanjearConfirmation(val recompensa: RecompensaGema) : GemaTiendaUiEvent
    data object ConfirmCanjear : GemaTiendaUiEvent
    data object DismissCanjearConfirmation : GemaTiendaUiEvent
    data object UserMessageShown : GemaTiendaUiEvent
}
