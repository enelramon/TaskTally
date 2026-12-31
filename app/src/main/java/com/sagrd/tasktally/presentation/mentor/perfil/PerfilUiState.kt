package com.sagrd.tasktally.presentation.mentor.perfil

data class PerfilUiState(
    val isLoading: Boolean = true,
    val userName: String = "",
    val completedTasks: Int = 0,
    val currentStreak: Int = 0,
    val totalPoints: Int = 0,
    val userMessage: String? = null,
    val navigateToZona: Boolean = false,
    val shouldLogout: Boolean = false,
    val isGema: Boolean = false,
    val confirmarSalida: Boolean = false
)
