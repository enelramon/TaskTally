package com.sagrd.tasktally.presentation.mentor.tareas.list

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.mentor.EliminarTareaUseCase
import com.sagrd.tasktally.domain.usecases.mentor.ObserveRechazoMentorUseCase
import com.sagrd.tasktally.domain.usecases.mentor.ObserveTareasUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ListTareaViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val tarea = TareaMentor(tareaId = "t", titulo = "Cama", puntos = 10)
    private val eliminar = mockk<EliminarTareaUseCase>()
    private val rechazo = MutableStateFlow<String?>(null)

    private fun viewModel(): ListTareaViewModel {
        val usuario = mockk<GetCurrentUserUseCase> {
            every { this@mockk.invoke() } returns flowOf(
                UserData.EMPTY.copy(role = "mentor", zoneId = "z", username = "Ana")
            )
        }
        val observar = mockk<ObserveTareasUseCase> {
            every { this@mockk.invoke("z") } returns flowOf(listOf(tarea))
        }
        val observarRechazo = mockk<ObserveRechazoMentorUseCase>(relaxed = true) {
            every { this@mockk.invoke() } returns rechazo
        }
        return ListTareaViewModel(observar, eliminar, usuario, observarRechazo)
    }

    @Test
    fun `lista las tareas de la zona y elimina con confirmacion`() = runTest {
        coEvery { eliminar("z", "t") } returns Resource.Success(Unit)
        val vm = viewModel()
        assertEquals(listOf(tarea), vm.state.value.tareas)

        vm.onEvent(ListTareaUiEvent.ShowDeleteConfirmation(tarea))
        vm.onEvent(ListTareaUiEvent.ConfirmDelete)

        coVerify(exactly = 1) { eliminar("z", "t") }
        assertNull(vm.state.value.tareaToDelete)
    }

    @Test
    fun `un rechazo del servidor se muestra al tutor`() = runTest {
        val vm = viewModel()

        rechazo.value = "No se pudo guardar la tarea."

        assertEquals("No se pudo guardar la tarea.", vm.state.value.userMessage)
    }
}
