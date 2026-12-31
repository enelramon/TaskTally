package com.sagrd.tasktally.presentation.mentor.tareas.list

import com.sagrd.tasktally.domain.models.TareaMentor

data class ListTareaUiState(
    val isLoading: Boolean = false,
    val tareas: List<TareaMentor> = emptyList(),
    val mentorName: String = "Mentor",
    val userMessage: String? = null,
    val navigateToCreate: Boolean = false,
    val navigateToEditId: String? = null,
    val tareaToDelete: TareaMentor? = null,
    val isDeleting: Boolean = false
)
