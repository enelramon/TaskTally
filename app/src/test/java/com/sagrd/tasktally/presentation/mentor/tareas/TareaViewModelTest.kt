package com.sagrd.tasktally.presentation.mentor.tareas

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.AlcanceTarea
import com.sagrd.tasktally.domain.models.PeriodicidadTarea
import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.mentor.GetTareaUseCase
import com.sagrd.tasktally.domain.usecases.mentor.GuardarTareaUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TareaViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val guardar = mockk<GuardarTareaUseCase>()
    private val obtener = mockk<GetTareaUseCase>()

    private fun viewModel(): TareaViewModel {
        val usuario = mockk<GetCurrentUserUseCase> {
            every { this@mockk.invoke() } returns flowOf(
                UserData.EMPTY.copy(role = "mentor", zoneId = "z", username = "Ana")
            )
        }
        return TareaViewModel(guardar, obtener, usuario)
    }

    @Test
    fun `una tarea nueva es diaria y de cada Gema por defecto`() = runTest {
        val guardada = slot<TareaMentor>()
        coEvery { guardar("z", capture(guardada)) } returns Resource.Success(Unit)
        val vm = viewModel()

        vm.onEvent(TareaUiEvent.OnTituloChange("Cama"))
        vm.onEvent(TareaUiEvent.OnPuntosChange("10"))
        vm.onEvent(TareaUiEvent.Save)

        assertEquals(PeriodicidadTarea.DIARIA, guardada.captured.periodicidad)
        assertEquals(AlcanceTarea.CADA_GEMA, guardada.captured.alcance)
        assertTrue(vm.state.value.navigateBack)
    }

    @Test
    fun `editar conserva periodicidad, dias y alcance`() = runTest {
        coEvery { obtener("z", "t") } returns TareaMentor(
            tareaId = "t", titulo = "Basura", puntos = 5, alcance = AlcanceTarea.COMPARTIDA,
            periodicidad = PeriodicidadTarea.DIAS_SEMANA, diasSemana = listOf(1, 3)
        )
        val guardada = slot<TareaMentor>()
        coEvery { guardar("z", capture(guardada)) } returns Resource.Success(Unit)
        val vm = viewModel()

        vm.onEvent(TareaUiEvent.LoadForEdit("t"))
        vm.onEvent(TareaUiEvent.OnDiaToggle(3))
        vm.onEvent(TareaUiEvent.Save)

        assertEquals("t", guardada.captured.tareaId)
        assertEquals(listOf(1), guardada.captured.diasSemana)
        assertEquals(AlcanceTarea.COMPARTIDA, guardada.captured.alcance)
    }

    @Test
    fun `titulo vacio no guarda`() = runTest {
        val vm = viewModel()

        vm.onEvent(TareaUiEvent.Save)

        assertNotNull(vm.state.value.tituloError)
        coVerify(exactly = 0) { guardar(any(), any()) }
    }
}
