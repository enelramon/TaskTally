package com.sagrd.tasktally.presentation.mentor.tareas

import com.sagrd.tasktally.domain.models.AlcanceTarea
import com.sagrd.tasktally.domain.models.PeriodicidadTarea

data class TareaUiState(
    val isLoading: Boolean = false,
    val userMessage: String? = null,
    val tareaId: String? = null,
    val isEditing: Boolean = false,
    val titulo: String = "",
    val descripcion: String = "",
    val puntos: String = "",
    val periodicidad: PeriodicidadTarea = PeriodicidadTarea.DIARIA,
    val diasSemana: Set<Int> = emptySet(),
    val alcance: AlcanceTarea = AlcanceTarea.CADA_GEMA,
    val imgVector: String? = null,
    val showImagePicker: Boolean = false,
    val tituloError: String? = null,
    val puntosError: String? = null,
    val mentorName: String = "Mentor",
    val navigateBack: Boolean = false
)
