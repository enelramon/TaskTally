package edu.ucne.tasktally.presentation.zona

/**
 * Efectos de una sola vez para la pantalla de acceso a zona.
 */
sealed interface ZoneAccessUiEffect {
    data class ShowMessage(val message: String) : ZoneAccessUiEffect
    data object ZoneAccessGranted : ZoneAccessUiEffect
}
