package edu.ucne.tasktally.presentation.gema.tienda

/**
 * Efectos de una sola vez para la pantalla de tienda de la Gema.
 * Se consumen una única vez (no sobreviven a recomposiciones ni rotaciones).
 */
sealed interface GemaTiendaUiEffect {
    data class ShowError(val message: String) : GemaTiendaUiEffect
    data class ShowSuccess(val message: String) : GemaTiendaUiEffect
}
