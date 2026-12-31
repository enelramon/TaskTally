package com.sagrd.tasktally.presentation.mentor.recompensas

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.mentor.GetRecompensaUseCase
import com.sagrd.tasktally.domain.usecases.mentor.GuardarRecompensaUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test

class RecompensaViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val guardar = mockk<GuardarRecompensaUseCase>()
    private val obtener = mockk<GetRecompensaUseCase>()

    private fun viewModel(): RecompensaViewModel {
        val usuario = mockk<GetCurrentUserUseCase> {
            every { this@mockk.invoke() } returns flowOf(UserData.EMPTY.copy(role = "mentor", zoneId = "z"))
        }
        return RecompensaViewModel(obtener, guardar, usuario)
    }

    @Test
    fun `editar guarda sobre el mismo id`() = runTest {
        coEvery { obtener("z", "r") } returns RecompensaMentor(recompensaId = "r", titulo = "Helado", precio = 30)
        val guardada = slot<RecompensaMentor>()
        coEvery { guardar("z", capture(guardada)) } returns Resource.Success(Unit)
        val vm = viewModel()

        vm.onEvent(RecompensaUiEvent.LoadForEdit("r"))
        vm.onEvent(RecompensaUiEvent.OnPrecioChange("40"))
        vm.onEvent(RecompensaUiEvent.Save)

        assertEquals("r", guardada.captured.recompensaId)
        assertEquals(40, guardada.captured.precio)
    }

    @Test
    fun `precio invalido marca el error`() = runTest {
        val vm = viewModel()

        vm.onEvent(RecompensaUiEvent.OnTituloChange("Helado"))
        vm.onEvent(RecompensaUiEvent.Save)

        assertNotNull(vm.state.value.precioError)
    }
}
