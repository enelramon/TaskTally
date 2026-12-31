package edu.ucne.tasktally.presentation.auth

/**
 * Efectos de una sola vez para la pantalla de inicio de sesión.
 */
sealed interface LoginUiEffect {
    data class ShowError(val message: String) : LoginUiEffect
}
