package com.sagrd.tasktally.presentation.zona

import com.sagrd.tasktally.domain.models.Gema
import com.sagrd.tasktally.domain.models.Zona

data class ZonaUiState(
    val isLoading: Boolean = false,
    val userMessage: String? = null,
    val zona: Zona? = null,
    val gemas: List<Gema> = emptyList(),
    val zonaName: String = "",
    val isEditingName: Boolean = false,
    val showJoinCodeDialog: Boolean = false,
    val isMentor: Boolean = false,
    val currentUserId: String? = null
)
