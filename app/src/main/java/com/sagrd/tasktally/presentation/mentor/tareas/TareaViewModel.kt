package com.sagrd.tasktally.presentation.mentor.tareas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.usecases.mentor.GetTareaUseCase
import com.sagrd.tasktally.domain.usecases.mentor.GuardarTareaUseCase
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class TareaViewModel @Inject constructor(
    private val guardarTarea: GuardarTareaUseCase,
    private val getTarea: GetTareaUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(TareaUiState())
    val state: StateFlow<TareaUiState> = _state.asStateFlow()

    init {
        loadMentorName()
    }

    private fun loadMentorName() {
        viewModelScope.launch {
            try {
                val userData = getCurrentUserUseCase().first()
                val username = userData.username ?: "Mentor"
                _state.update { it.copy(mentorName = username) }
            } catch (e: Exception) {
                Timber.e(e, "loadMentorName falló")
            }
        }
    }

    fun onEvent(event: TareaUiEvent) {
        when (event) {
            is TareaUiEvent.LoadForEdit -> loadTareaParaEdicion(event.tareaId)
            is TareaUiEvent.OnTituloChange ->
                _state.update { it.copy(titulo = event.value, tituloError = null) }
            is TareaUiEvent.OnDescripcionChange ->
                _state.update { it.copy(descripcion = event.value) }
            is TareaUiEvent.OnPuntosChange ->
                _state.update { it.copy(puntos = event.value, puntosError = null) }
            TareaUiEvent.OnShowImagePicker ->
                _state.update { it.copy(showImagePicker = true) }
            TareaUiEvent.OnDismissImagePicker ->
                _state.update { it.copy(showImagePicker = false) }
            is TareaUiEvent.OnImageSelected ->
                _state.update { it.copy(imgVector = event.imageName, showImagePicker = false) }
            is TareaUiEvent.OnPeriodicidadChange ->
                _state.update { it.copy(periodicidad = event.value) }
            is TareaUiEvent.OnDiaToggle -> _state.update {
                val dias = if (event.dia in it.diasSemana) it.diasSemana - event.dia else it.diasSemana + event.dia
                it.copy(diasSemana = dias)
            }
            is TareaUiEvent.OnAlcanceChange ->
                _state.update { it.copy(alcance = event.value) }
            TareaUiEvent.Save -> onSave()
            TareaUiEvent.UserMessageShown ->
                _state.update { it.copy(userMessage = null) }
            TareaUiEvent.NavigationHandled ->
                _state.update { it.copy(navigateBack = false) }
        }
    }

    private fun loadTareaParaEdicion(id: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, isEditing = true) }

            try {
                val tarea = getTarea(zonaId(), id)

                if (tarea != null) {
                    _state.update {
                        it.copy(
                            tareaId = tarea.tareaId,
                            titulo = tarea.titulo,
                            descripcion = tarea.descripcion,
                            puntos = tarea.puntos.toString(),
                            imgVector = tarea.nombreImgVector,
                            periodicidad = tarea.periodicidad,
                            diasSemana = tarea.diasSemana.toSet(),
                            alcance = tarea.alcance,
                            isLoading = false
                        )
                    }
                } else {
                    _state.update {
                        it.copy(isLoading = false, userMessage = "No se encontró la tarea")
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "loadTareaParaEdicion falló")
                _state.update {
                    it.copy(
                        isLoading = false,
                        userMessage = e.message ?: "Error al cargar la tarea"
                    )
                }
            }
        }
    }

    private fun onSave() {
        if (!validarCampos()) return

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, userMessage = null) }
            try {
                val st = _state.value
                val tarea = TareaMentor(
                    tareaId = st.tareaId.orEmpty(),
                    titulo = st.titulo,
                    descripcion = st.descripcion,
                    puntos = st.puntos.toInt(),
                    alcance = st.alcance,
                    periodicidad = st.periodicidad,
                    diasSemana = st.diasSemana.toList(),
                    nombreImgVector = st.imgVector
                )
                when (val result = guardarTarea(zonaId(), tarea)) {
                    is Resource.Error -> _state.update {
                        it.copy(isLoading = false, userMessage = result.message)
                    }
                    else -> _state.update {
                        it.copy(
                            isLoading = false,
                            userMessage = if (st.isEditing) "Tarea actualizada" else "Tarea guardada",
                            navigateBack = true
                        )
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "onSave tarea falló")
                _state.update { it.copy(isLoading = false, userMessage = "Error al guardar la tarea") }
            }
        }
    }

    private suspend fun zonaId(): String =
        getCurrentUserUseCase().first().zoneId?.takeIf { it.isNotBlank() }
            ?: error("El tutor todavía no tiene una zona")

    private fun validarCampos(): Boolean {
        var ok = true
        if (_state.value.titulo.isBlank()) {
            _state.update { it.copy(tituloError = "El título es requerido") }
            ok = false
        }
        val puntos = _state.value.puntos.toIntOrNull()
        if (puntos == null || puntos <= 0) {
            _state.update { it.copy(puntosError = "Puntos inválidos") }
            ok = false
        }
        return ok
    }
}
