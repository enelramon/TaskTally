package com.sagrd.tasktally.presentation.mentor.tareas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.mentor.tarea.CreateTareaMentorLocalUseCase
import com.sagrd.tasktally.domain.usecases.mentor.tarea.GetTareaMentorByIdLocalUseCase
import com.sagrd.tasktally.domain.usecases.mentor.tarea.UpdateTareaMentorLocalUseCase
import com.sagrd.tasktally.domain.usecases.sync.TriggerSyncUseCase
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
    private val createTareaMentorLocalUseCase: CreateTareaMentorLocalUseCase,
    private val getTareaByIdUseCase: GetTareaMentorByIdLocalUseCase,
    private val updateTareaMentorUseCase: UpdateTareaMentorLocalUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val triggerSyncUseCase: TriggerSyncUseCase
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
                val tarea = getTareaByIdUseCase(id)

                if (tarea != null) {
                    _state.update {
                        it.copy(
                            tareaId = tarea.tareaId,
                            titulo = tarea.titulo,
                            descripcion = tarea.descripcion,
                            puntos = tarea.puntos.toString(),
                            imgVector = tarea.nombreImgVector,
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
                val userData = getCurrentUserUseCase().first()
                val mentorId = userData.mentorId

                if (mentorId == null) {
                    _state.update {
                        it.copy(isLoading = false, userMessage = "No se encontró ID mentor")
                    }
                    return@launch
                }

                val st = _state.value

                if (st.isEditing && st.tareaId != null) {
                    updateTarea(st)
                } else {
                    createTarea(st)
                }
            } catch (e: Exception) {
                Timber.e(e, "onSave tarea falló")
                _state.update {
                    it.copy(
                        isLoading = false,
                        userMessage = e.message ?: "Error al guardar la tarea"
                    )
                }
            }
        }
    }

    private suspend fun createTarea(st: TareaUiState) {
        val tarea = TareaMentor(
            titulo = st.titulo.trim(),
            descripcion = st.descripcion.trim(),
            puntos = st.puntos.toInt(),
            nombreImgVector = st.imgVector,
            isPendingCreate = true,
            repetir = 1,
            dias = "Lun"
        )

        createTareaMentorLocalUseCase(tarea)
        triggerSyncUseCase()

        _state.update {
            it.copy(
                isLoading = false,
                userMessage = "Guardado localmente",
                navigateBack = true
            )
        }
    }

    private suspend fun updateTarea(st: TareaUiState) {
        val tareaId = st.tareaId ?: run {
            _state.update {
                it.copy(isLoading = false, userMessage = "No se encontró la tarea para actualizar")
            }
            return
        }

        val existingTarea = getTareaByIdUseCase(tareaId)
        if (existingTarea == null) {
            _state.update {
                it.copy(isLoading = false, userMessage = "No se encontró la tarea para actualizar")
            }
            return
        }

        val tarea = existingTarea.copy(
            titulo = st.titulo.trim(),
            descripcion = st.descripcion.trim(),
            puntos = st.puntos.toInt(),
            nombreImgVector = st.imgVector,
            isPendingUpdate = true,
            isPendingCreate = false
        )

        updateTareaMentorUseCase(tarea)
        triggerSyncUseCase()

        _state.update {
            it.copy(
                isLoading = false,
                userMessage = "Tarea actualizada",
                navigateBack = true
            )
        }
    }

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
