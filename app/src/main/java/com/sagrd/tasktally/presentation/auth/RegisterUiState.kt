package com.sagrd.tasktally.presentation.auth

data class RegisterUiState(
    val username: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val email: String = "",
    val role: String = "",
    val isLoading: Boolean = false,
    val userMessage: String? = null,
    val registrationSuccess: Boolean = false
)
