package com.sagrd.tasktally.presentation.gema.tienda

import com.sagrd.tasktally.domain.models.RecompensaGema

data class GemaTiendaUiState(
    val isLoading: Boolean = true,
    val recompensas: List<RecompensaGema> = emptyList(),
    val gemaName: String = "Gema",
    val puntosDisponibles: Int = 0,
    val processingRecompensaId: String? = null,
    val recompensaToCanjear: RecompensaGema? = null,
    val showConfirmDialog: Boolean = false,
    val userMessage: String? = null
)
