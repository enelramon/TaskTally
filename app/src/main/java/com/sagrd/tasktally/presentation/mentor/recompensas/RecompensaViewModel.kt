package com.sagrd.tasktally.presentation.mentor.recompensas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.usecases.mentor.GetRecompensaUseCase
import com.sagrd.tasktally.domain.usecases.mentor.GuardarRecompensaUseCase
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
class RecompensaViewModel @Inject constructor(
    private val getRecompensa: GetRecompensaUseCase,
    private val guardarRecompensa: GuardarRecompensaUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(RecompensaUiState())
    val state: StateFlow<RecompensaUiState> = _state.asStateFlow()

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

    fun onEvent(event: RecompensaUiEvent) {
        when (event) {
            is RecompensaUiEvent.LoadForEdit -> loadRecompensaParaEdicion(event.recompensaId)
            is RecompensaUiEvent.OnTituloChange ->
                _state.update { it.copy(titulo = event.value, tituloError = null) }
            is RecompensaUiEvent.OnDescripcionChange ->
                _state.update { it.copy(descripcion = event.value) }
            is RecompensaUiEvent.OnPrecioChange ->
                _state.update { it.copy(precio = event.value, precioError = null) }
            RecompensaUiEvent.OnShowImagePicker ->
                _state.update { it.copy(showImagePicker = true) }
            RecompensaUiEvent.OnDismissImagePicker ->
                _state.update { it.copy(showImagePicker = false) }
            is RecompensaUiEvent.OnImageSelected ->
                _state.update { it.copy(imgVector = event.imageName, showImagePicker = false) }
            RecompensaUiEvent.Save -> onSave()
            RecompensaUiEvent.UserMessageShown ->
                _state.update { it.copy(userMessage = null) }
            RecompensaUiEvent.NavigationHandled ->
                _state.update { it.copy(navigateBack = false) }
        }
    }

    private fun loadRecompensaParaEdicion(id: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, isEditing = true) }

            try {
                val recompensa = getRecompensa(zonaId(), id)

                if (recompensa != null) {
                    _state.update {
                        it.copy(
                            recompensaId = recompensa.recompensaId,
                            titulo = recompensa.titulo,
                            descripcion = recompensa.descripcion,
                            precio = recompensa.precio.toString(),
                            imgVector = recompensa.nombreImgVector,
                            isLoading = false
                        )
                    }
                } else {
                    _state.update {
                        it.copy(isLoading = false, userMessage = "No se encontró la recompensa")
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "loadRecompensaParaEdicion falló")
                _state.update {
                    it.copy(
                        isLoading = false,
                        userMessage = e.message ?: "Error al cargar la recompensa"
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
                val recompensa = RecompensaMentor(
                    recompensaId = st.recompensaId.orEmpty(),
                    titulo = st.titulo,
                    descripcion = st.descripcion,
                    precio = st.precio.toInt(),
                    nombreImgVector = st.imgVector
                )
                when (val result = guardarRecompensa(zonaId(), recompensa)) {
                    is Resource.Error -> _state.update {
                        it.copy(isLoading = false, userMessage = result.message)
                    }
                    else -> _state.update {
                        it.copy(
                            isLoading = false,
                            userMessage = if (st.isEditing) "Recompensa actualizada" else "Recompensa guardada",
                            navigateBack = true
                        )
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "onSave recompensa falló")
                _state.update { it.copy(isLoading = false, userMessage = "Error al guardar la recompensa") }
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
        val precio = _state.value.precio.toIntOrNull()
        if (precio == null || precio <= 0) {
            _state.update { it.copy(precioError = "Precio inválido") }
            ok = false
        }
        return ok
    }
}
