package edu.ucne.tasktally.presentation.zona

/**
 * Efectos de una sola vez para la pantalla de gestión/visualización de zona.
 */
sealed interface ZonaUiEffect {
    data class ShowMessage(val message: String) : ZonaUiEffect
}
