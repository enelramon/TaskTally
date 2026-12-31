package com.sagrd.tasktally.presentation.gema.tareas

import com.sagrd.tasktally.domain.models.TareaGema

data class GemaTareasUiState(
    val isLoading: Boolean = false,
    val tareas: List<TareaGema> = emptyList(),
    val selectedDay: String? = null,
    val gemaId: Int = 0,
    val processingTaskId: String? = null,
    val userMessage: String? = null
)
