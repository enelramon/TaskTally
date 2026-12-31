package edu.ucne.tasktally.presentation.auth

/**
 * Efectos de una sola vez para la pantalla de registro.
 */
sealed interface RegisterUiEffect {
    data class ShowError(val message: String) : RegisterUiEffect
    data class RegisterSuccess(val message: String) : RegisterUiEffect
}
