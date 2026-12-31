package com.sagrd.tasktally.presentation.gema.tareas

sealed interface GemaTareasUiEvent {
    data class IniciarTarea(val tareaId: String) : GemaTareasUiEvent
    data class CompletarTarea(val tareaId: String) : GemaTareasUiEvent
    data object RefreshTareas : GemaTareasUiEvent
    data object UserMessageShown : GemaTareasUiEvent
}
