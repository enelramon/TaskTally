package com.sagrd.tasktally.presentation.mentor.perfil

import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PerfilViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `init carga nombre y puntos del usuario actual`() = runTest {
        val getCurrentUserUseCase = mockk<GetCurrentUserUseCase>()
        every { getCurrentUserUseCase() } returns flowOf(
            UserData(
                userId = "1",
                username = "Ana",
                email = "ana@test.com",
                role = "gema",
                mentorId = null,
                gemaId = "4",
                zoneId = "2",
                puntosTotales = 200,
                puntosDisponibles = 150,
                puntosGastados = 50
            )
        )

        val vm = PerfilViewModel(getCurrentUserUseCase)

        assertFalse(vm.state.value.isLoading)
        assertEquals("Ana", vm.state.value.userName)
        assertEquals(150, vm.state.value.totalPoints)
        assertNull(vm.state.value.userMessage)
    }

    @Test
    fun `eventos de navegacion actualizan banderas y NavigationHandled las limpia`() = runTest {
        val getCurrentUserUseCase = mockk<GetCurrentUserUseCase>()
        every { getCurrentUserUseCase() } returns flowOf(
            UserData("1", "Ana", null, "mentor", "2", null, "1", null, null, null)
        )

        val vm = PerfilViewModel(getCurrentUserUseCase)
        vm.onEvent(PerfilUiEvent.OnNavigateToZona)
        assertTrue(vm.state.value.navigateToZona)

        vm.onEvent(PerfilUiEvent.OnLogout)
        assertTrue(vm.state.value.shouldLogout)

        vm.onEvent(PerfilUiEvent.NavigationHandled)
        assertFalse(vm.state.value.navigateToZona)
        assertFalse(vm.state.value.shouldLogout)
    }

    @Test
    fun `error al cargar perfil expone userMessage en state`() = runTest {
        val getCurrentUserUseCase = mockk<GetCurrentUserUseCase>()
        every { getCurrentUserUseCase() } returns flow { throw IllegalStateException("fallo") }

        val vm = PerfilViewModel(getCurrentUserUseCase)

        assertFalse(vm.state.value.isLoading)
        assertEquals("No se pudo cargar el perfil", vm.state.value.userMessage)

        vm.onEvent(PerfilUiEvent.UserMessageShown)
        assertNull(vm.state.value.userMessage)
    }
}
