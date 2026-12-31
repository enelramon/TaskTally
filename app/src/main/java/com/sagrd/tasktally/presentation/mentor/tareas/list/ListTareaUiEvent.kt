package com.sagrd.tasktally.presentation.mentor.tareas.list

import com.sagrd.tasktally.domain.models.TareaMentor

sealed interface ListTareaUiEvent {
    data object Load : ListTareaUiEvent
    data object Refresh : ListTareaUiEvent
    data object CreateNew : ListTareaUiEvent
    data class Edit(val tarea: TareaMentor) : ListTareaUiEvent
    data class ShowDeleteConfirmation(val tarea: TareaMentor) : ListTareaUiEvent
    data object ConfirmDelete : ListTareaUiEvent
    data object DismissDeleteConfirmation : ListTareaUiEvent
    data object UserMessageShown : ListTareaUiEvent
    data object NavigationHandled : ListTareaUiEvent
}
