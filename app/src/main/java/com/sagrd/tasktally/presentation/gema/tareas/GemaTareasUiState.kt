package com.sagrd.tasktally.presentation.gema.tareas

import com.sagrd.tasktally.domain.models.TareaGema

data class GemaTareasUiState(
    val isLoading: Boolean = true,
    val tareas: List<TareaGema> = emptyList(),
    val processingTaskId: String? = null,
    val userMessage: String? = null
)
