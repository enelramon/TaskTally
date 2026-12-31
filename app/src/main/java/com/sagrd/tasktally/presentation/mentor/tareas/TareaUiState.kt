package com.sagrd.tasktally.presentation.mentor.tareas

data class TareaUiState(
    val isLoading: Boolean = false,
    val userMessage: String? = null,
    val tareaId: String? = null,
    val isEditing: Boolean = false,
    val titulo: String = "",
    val descripcion: String = "",
    val puntos: String = "",
    val imgVector: String? = null,
    val showImagePicker: Boolean = false,
    val tituloError: String? = null,
    val puntosError: String? = null,
    val mentorName: String = "Mentor",
    val navigateBack: Boolean = false
)
