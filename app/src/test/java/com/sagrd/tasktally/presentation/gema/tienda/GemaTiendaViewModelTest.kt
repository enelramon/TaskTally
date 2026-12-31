package com.sagrd.tasktally.presentation.gema.tienda

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaGema
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.gema.CanjearRecompensaUseCase
import com.sagrd.tasktally.domain.usecases.gema.ObserveRechazoGemaUseCase
import com.sagrd.tasktally.domain.usecases.gema.ObserveRecompensasGemaUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GemaTiendaViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val helado = RecompensaGema("r", "Helado", precio = 30)
    private val usuario = MutableStateFlow(
        UserData.EMPTY.copy(role = "gema", gemaId = "g", zoneId = "z", username = "Ana", puntosDisponibles = 50)
    )
    private val canjear = mockk<CanjearRecompensaUseCase>()

    private fun viewModel(): GemaTiendaViewModel {
        val getUser = mockk<GetCurrentUserUseCase> { every { this@mockk.invoke() } returns usuario }
        val observar = mockk<ObserveRecompensasGemaUseCase> {
            every { this@mockk.invoke("z") } returns flowOf(listOf(helado))
        }
        val rechazo = mockk<ObserveRechazoGemaUseCase>(relaxed = true) {
            every { this@mockk.invoke() } returns MutableStateFlow(null)
        }
        return GemaTiendaViewModel(getUser, observar, canjear, rechazo)
    }

    @Test
    fun `muestra recompensas y sigue el saldo en vivo`() = runTest {
        val vm = viewModel()
        assertEquals(listOf(helado), vm.uiState.value.recompensas)
        assertEquals(50, vm.uiState.value.puntosDisponibles)

        usuario.value = usuario.value.copy(puntosDisponibles = 20)

        assertEquals(20, vm.uiState.value.puntosDisponibles)
    }

    @Test
    fun `canjear confirma, envia el saldo y permite repetir`() = runTest {
        coEvery { canjear("z", "g", helado, 50) } returns Resource.Success(Unit)
        val vm = viewModel()

        repeat(2) {
            vm.onEvent(GemaTiendaUiEvent.ShowCanjearConfirmation(helado))
            assertTrue(vm.uiState.value.showConfirmDialog)
            vm.onEvent(GemaTiendaUiEvent.ConfirmCanjear)
        }

        coVerify(exactly = 2) { canjear("z", "g", helado, 50) }
        assertFalse(vm.uiState.value.showConfirmDialog)
        assertNull(vm.uiState.value.processingRecompensaId)
    }
}
