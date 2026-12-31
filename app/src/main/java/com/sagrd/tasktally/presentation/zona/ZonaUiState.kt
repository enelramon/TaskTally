package com.sagrd.tasktally.presentation.zona

import com.sagrd.tasktally.domain.models.Gema
import com.sagrd.tasktally.domain.models.QrInvitationPayload
import com.sagrd.tasktally.domain.models.Zona

data class ZonaUiState(
    val isLoading: Boolean = false,
    val userMessage: String? = null,
    val zona: Zona? = null,
    val gemas: List<Gema> = emptyList(),
    val zonaName: String = "",
    val isEditingName: Boolean = false,
    val isMentor: Boolean = false,
    val currentZonaId: String? = null,
    val nuevaGemaNombre: String? = null,
    /** Invitación que se está mostrando como QR. */
    val invitacion: QrInvitationPayload? = null,
    val gemaPorEliminar: Gema? = null
)
