package com.sagrd.tasktally.presentation.mentor.tareas

import com.sagrd.tasktally.domain.models.AlcanceTarea
import com.sagrd.tasktally.domain.models.PeriodicidadTarea

sealed interface TareaUiEvent {
    data class LoadForEdit(val tareaId: String) : TareaUiEvent
    data class OnTituloChange(val value: String) : TareaUiEvent
    data class OnDescripcionChange(val value: String) : TareaUiEvent
    data class OnPuntosChange(val value: String) : TareaUiEvent
    data class OnImageSelected(val imageName: String) : TareaUiEvent
    data object OnShowImagePicker : TareaUiEvent
    data object OnDismissImagePicker : TareaUiEvent
    data class OnPeriodicidadChange(val value: PeriodicidadTarea) : TareaUiEvent
    data class OnDiaToggle(val dia: Int) : TareaUiEvent
    data class OnAlcanceChange(val value: AlcanceTarea) : TareaUiEvent
    data object Save : TareaUiEvent
    data object UserMessageShown : TareaUiEvent
    data object NavigationHandled : TareaUiEvent
}
