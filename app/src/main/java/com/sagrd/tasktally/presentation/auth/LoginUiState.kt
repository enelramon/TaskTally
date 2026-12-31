package com.sagrd.tasktally.presentation.auth

data class LoginUiState(
    val isLoading: Boolean = false,
    val userMessage: String? = null,
    val currentUser: UserUiState? = null,
    val hasZoneAccess: Boolean = false
)

data class UserUiState(
    val userId: String,
    val username: String,
    val email: String,
    val role: String = "",
    val mentorId: String? = null,
    val gemaId: String? = null,
    val zoneId: String? = null
)
