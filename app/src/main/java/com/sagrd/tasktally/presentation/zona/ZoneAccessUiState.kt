package com.sagrd.tasktally.presentation.zona

data class ZoneAccessUiState(
    val isLoading: Boolean = false,
    val zoneCode: String = "",
    val userMessage: String? = null,
    val hasZoneAccess: Boolean = false
)
