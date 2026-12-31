package com.sagrd.tasktally.presentation.gema.tienda

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaGema
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.gema.GetRecompensasRemoteUseCase
import com.sagrd.tasktally.domain.usecases.gema.tienda.CanjearRecompensaUseCase
import com.sagrd.tasktally.domain.usecases.gema.tienda.GetPuntosGemaUseCase
import com.sagrd.tasktally.domain.usecases.gema.tienda.GetRecompensasGemaUseCase
import com.sagrd.tasktally.domain.usecases.sync.TriggerSyncUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GemaTiendaViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var getRecompensasGemaUseCase: GetRecompensasGemaUseCase
    private lateinit var getRecompensasRemoteUseCase: GetRecompensasRemoteUseCase
    private lateinit var canjearRecompensaUseCase: CanjearRecompensaUseCase
    private lateinit var getPuntosGemaUseCase: GetPuntosGemaUseCase
    private lateinit var getCurrentUserUseCase: GetCurrentUserUseCase
    private lateinit var triggerSyncUseCase: TriggerSyncUseCase

    private val gemaUser = UserData(
        userId = "1",
        username = "Sofia",
        email = null,
        role = "gema",
        mentorId = null,
        gemaId = "10",
        zoneId = "2",
        puntosTotales = null,
        puntosDisponibles = 100,
        puntosGastados = 20
    )

    private val cheapReward = RecompensaGema(
        recompensaId = "r1",
        titulo = "Helado",
        descripcion = "Helado de chocolate",
        precio = 50,
        transaccionId = null
    )
    private val expensiveReward = RecompensaGema(
        recompensaId = "r2",
        titulo = "Bicicleta",
        descripcion = "Bicicleta nueva",
        precio = 500,
        transaccionId = null
    )

    @Before
    fun setup() {
        getRecompensasGemaUseCase = mockk()
        getRecompensasRemoteUseCase = mockk()
        canjearRecompensaUseCase = mockk()
        getPuntosGemaUseCase = mockk()
        getCurrentUserUseCase = mockk()
        triggerSyncUseCase = mockk(relaxed = true)

        every { getCurrentUserUseCase() } returns flowOf(gemaUser)
        coEvery { getRecompensasRemoteUseCase(10) } returns Resource.Success(listOf(cheapReward, expensiveReward))
        coEvery { getRecompensasGemaUseCase() } returns listOf(cheapReward, expensiveReward)
        coEvery { getPuntosGemaUseCase(10, 2) } returns 100
    }

    private fun createViewModel(): GemaTiendaViewModel = GemaTiendaViewModel(
        getRecompensasGemaUseCase = getRecompensasGemaUseCase,
        getRecompensasRemoteUseCase = getRecompensasRemoteUseCase,
        canjearRecompensaUseCase = canjearRecompensaUseCase,
        getPuntosGemaUseCase = getPuntosGemaUseCase,
        getCurrentUserUseCase = getCurrentUserUseCase,
        triggerSyncUseCase = triggerSyncUseCase
    )

    @Test
    fun `showCanjearConfirmation actualiza userMessage cuando saldo es insuficiente`() = runTest {
        val vm = createViewModel()

        vm.onEvent(GemaTiendaUiEvent.ShowCanjearConfirmation(expensiveReward))

        assertFalse(vm.uiState.value.showConfirmDialog)
        assertNotNull(vm.uiState.value.userMessage)
        assertTrue(vm.uiState.value.userMessage.orEmpty().contains("No tienes suficientes puntos"))

        vm.onEvent(GemaTiendaUiEvent.UserMessageShown)
        assertNull(vm.uiState.value.userMessage)
    }

    @Test
    fun `confirmCanjear exitoso dispara TriggerSyncUseCase y expone mensaje de exito en state`() = runTest {
        coEvery { canjearRecompensaUseCase("r1", 10) } returns Resource.Success(Unit)
        val vm = createViewModel()

        vm.onEvent(GemaTiendaUiEvent.ShowCanjearConfirmation(cheapReward))
        vm.onEvent(GemaTiendaUiEvent.ConfirmCanjear)

        verify(exactly = 1) { triggerSyncUseCase() }
        assertNotNull(vm.uiState.value.userMessage)
        assertTrue(vm.uiState.value.userMessage.orEmpty().contains("exitosamente"))
    }

    @Test
    fun `confirmCanjear fallido expone error en state y no dispara sync`() = runTest {
        coEvery { canjearRecompensaUseCase("r1", 10) } returns Resource.Error("Ya fue canjeada")
        val vm = createViewModel()

        vm.onEvent(GemaTiendaUiEvent.ShowCanjearConfirmation(cheapReward))
        vm.onEvent(GemaTiendaUiEvent.ConfirmCanjear)

        verify(exactly = 0) { triggerSyncUseCase() }
        assertTrue(vm.uiState.value.userMessage == "Ya fue canjeada")
    }
}
