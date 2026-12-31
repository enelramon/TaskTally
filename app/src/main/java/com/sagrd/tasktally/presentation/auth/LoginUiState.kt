package com.sagrd.tasktally.presentation.auth

data class LoginUiState(
    val isLoading: Boolean = false,
    val userMessage: String? = null,
    val currentUser: UserUiState? = null
)

data class UserUiState(
    val userId: String,
    val username: String,
    val email: String,
    val role: String = "",
    val mentorId: String? = null,
    val gemaId: String? = null,
    val zoneId: String? = null
) {
    /** Una Gema anónima solo tiene sesión utilizable cuando su vínculo ya existe. */
    val sesionLista: Boolean
        get() = role == "mentor" || (role == "gema" && !gemaId.isNullOrBlank())
}
