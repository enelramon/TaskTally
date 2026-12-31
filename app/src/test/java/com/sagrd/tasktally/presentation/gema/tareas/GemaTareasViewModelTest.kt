package com.sagrd.tasktally.presentation.gema.tareas

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.TareaGema
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.gema.CompletarTareaUseCase
import com.sagrd.tasktally.domain.usecases.gema.IniciarTareaUseCase
import com.sagrd.tasktally.domain.usecases.gema.ObserveRechazoGemaUseCase
import com.sagrd.tasktally.domain.usecases.gema.ObserveTareasDelDiaUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GemaTareasViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val tarea = TareaGema(tareaId = "t", titulo = "Cama", puntos = 10)
    private val rechazo = MutableStateFlow<String?>(null)
    private val usuario = mockk<GetCurrentUserUseCase>()
    private val observar = mockk<ObserveTareasDelDiaUseCase>()
    private val completar = mockk<CompletarTareaUseCase>()
    private val observarRechazo = mockk<ObserveRechazoGemaUseCase>(relaxed = true)

    private fun viewModel(): GemaTareasViewModel {
        every { usuario() } returns flowOf(
            UserData.EMPTY.copy(role = "gema", gemaId = "g", zoneId = "z")
        )
        every { observar("z", "g", any()) } returns flowOf(listOf(tarea))
        every { observarRechazo() } returns rechazo
        return GemaTareasViewModel(usuario, observar, mockk<IniciarTareaUseCase>(), completar, observarRechazo)
    }

    @Test
    fun `muestra las tareas de la Gema vinculada`() = runTest {
        assertEquals(listOf(tarea), viewModel().uiState.value.tareas)
    }

    @Test
    fun `un error al completar se muestra como mensaje`() = runTest {
        coEvery { completar("z", "g", tarea) } returns Resource.Error("Ya está completada")
        val vm = viewModel()

        vm.onEvent(GemaTareasUiEvent.CompletarTarea("t"))

        assertEquals("Ya está completada", vm.uiState.value.userMessage)
    }

    @Test
    fun `un rechazo al sincronizar llega a la pantalla y se marca atendido`() = runTest {
        val vm = viewModel()

        rechazo.value = "Otra Gema ya tomó la tarea"

        assertEquals("Otra Gema ya tomó la tarea", vm.uiState.value.userMessage)
        verify { observarRechazo.atendido() }
    }
}
