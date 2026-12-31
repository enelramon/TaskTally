package com.sagrd.tasktally.presentation.gema.tareas

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.TareaGema
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.gema.GetTareasRemoteUseCase
import com.sagrd.tasktally.domain.usecases.gema.tareas.CompletarTareaUseCase
import com.sagrd.tasktally.domain.usecases.gema.tareas.GetTareasGemaUseCase
import com.sagrd.tasktally.domain.usecases.gema.tareas.IniciarTareaUseCase
import com.sagrd.tasktally.domain.usecases.sync.TriggerSyncUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GemaTareasViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var getTareasUseCase: GetTareasGemaUseCase
    private lateinit var iniciarTareaUseCase: IniciarTareaUseCase
    private lateinit var completarTareaUseCase: CompletarTareaUseCase
    private lateinit var getCurrentUserUseCase: GetCurrentUserUseCase
    private lateinit var triggerSyncUseCase: TriggerSyncUseCase
    private lateinit var getTareasRemoteUseCase: GetTareasRemoteUseCase

    private val sampleUser = UserData(
        userId = "1",
        username = "gema1",
        email = "gema@test.com",
        role = "gema",
        mentorId = null,
        gemaId = "10",
        zoneId = "5",
        puntosTotales = null,
        puntosDisponibles = 100,
        puntosGastados = 0
    )

    private val sampleTasks = listOf(
        TareaGema(
            tareaId = "t1",
            titulo = "Limpiar cuarto",
            descripcion = "Ordenar escritorio y cama",
            puntos = 30,
            estado = "pendiente"
        )
    )

    @Before
    fun setup() {
        getTareasUseCase = mockk()
        iniciarTareaUseCase = mockk(relaxed = true)
        completarTareaUseCase = mockk(relaxed = true)
        getCurrentUserUseCase = mockk()
        triggerSyncUseCase = mockk(relaxed = true)
        getTareasRemoteUseCase = mockk()
    }

    private fun createViewModel(): GemaTareasViewModel = GemaTareasViewModel(
        getTareasUseCase = getTareasUseCase,
        iniciarTareaUseCase = iniciarTareaUseCase,
        completarTareaUseCase = completarTareaUseCase,
        getCurrentUserUseCase = getCurrentUserUseCase,
        triggerSyncUseCase = triggerSyncUseCase,
        getTareasRemoteUseCase = getTareasRemoteUseCase
    )

    @Test
    fun `carga tareas locales tras sincronizacion remota exitosa`() = runTest {
        every { getCurrentUserUseCase() } returns flowOf(sampleUser)
        coEvery { getTareasRemoteUseCase(10) } returns Resource.Success(sampleTasks)
        coEvery { getTareasUseCase(10, null) } returns sampleTasks

        val vm = createViewModel()

        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.userMessage)
        assertEquals(1, vm.uiState.value.tareas.size)
        assertEquals("t1", vm.uiState.value.tareas[0].tareaId)
    }

    @Test
    fun `expone userMessage en UiState y conserva tareas locales cuando falla sincronizacion remota`() = runTest {
        every { getCurrentUserUseCase() } returns flowOf(sampleUser)
        coEvery { getTareasRemoteUseCase(10) } returns Resource.Error("Sin conexión")
        coEvery { getTareasUseCase(10, null) } returns sampleTasks

        val vm = createViewModel()

        assertNotNull(vm.uiState.value.userMessage)
        assertEquals(1, vm.uiState.value.tareas.size)

        vm.onEvent(GemaTareasUiEvent.UserMessageShown)
        assertNull(vm.uiState.value.userMessage)
    }

    @Test
    fun `iniciarTarea invoca useCase y dispara TriggerSyncUseCase`() = runTest {
        every { getCurrentUserUseCase() } returns flowOf(sampleUser)
        coEvery { getTareasRemoteUseCase(10) } returns Resource.Success(sampleTasks)
        coEvery { getTareasUseCase(10, null) } returns sampleTasks
        coEvery { iniciarTareaUseCase("t1", 10) } just Runs

        val vm = createViewModel()
        vm.onEvent(GemaTareasUiEvent.IniciarTarea("t1"))

        coVerify(exactly = 1) { iniciarTareaUseCase("t1", 10) }
        verify(exactly = 1) { triggerSyncUseCase() }
    }

    @Test
    fun `filterByDay actualiza selectedDay y recarga tareas filtradas`() = runTest {
        every { getCurrentUserUseCase() } returns flowOf(sampleUser)
        coEvery { getTareasRemoteUseCase(10) } returns Resource.Success(sampleTasks)
        coEvery { getTareasUseCase(10, null) } returns sampleTasks
        coEvery { getTareasUseCase(10, "2026-12-30") } returns emptyList()

        val vm = createViewModel()
        vm.onEvent(GemaTareasUiEvent.FilterByDay("2026-12-30"))

        assertEquals("2026-12-30", vm.uiState.value.selectedDay)
        assertTrue(vm.uiState.value.tareas.isEmpty())
    }
}
