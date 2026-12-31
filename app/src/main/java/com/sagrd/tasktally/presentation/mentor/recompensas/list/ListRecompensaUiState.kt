package com.sagrd.tasktally.presentation.mentor.recompensas.list

import com.sagrd.tasktally.domain.models.RecompensaMentor

data class ListRecompensaUiState(
    val isLoading: Boolean = false,
    val recompensas: List<RecompensaMentor> = emptyList(),
    val mentorName: String = "Mentor",
    val userMessage: String? = null,
    val navigateToCreate: Boolean = false,
    val navigateToEditId: String? = null,
    val recompensaToDelete: RecompensaMentor? = null,
    val isDeleting: Boolean = false
)
