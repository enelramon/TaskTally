package edu.ucne.tasktally.presentation.gema.tareas

/**
 * Efectos de una sola vez para la pantalla de tareas de la Gema.
 * Se consumen una única vez (no sobreviven a recomposiciones ni rotaciones).
 */
sealed interface GemaTareasUiEffect {
    data class ShowError(val message: String) : GemaTareasUiEffect
}
