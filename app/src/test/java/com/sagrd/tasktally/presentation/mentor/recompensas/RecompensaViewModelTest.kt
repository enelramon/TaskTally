package com.sagrd.tasktally.presentation.mentor.recompensas

import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.mentor.recompensa.CreateRecompensaMentorLocalUseCase
import com.sagrd.tasktally.domain.usecases.mentor.recompensa.GetRecompensaByIdLocalUseCase
import com.sagrd.tasktally.domain.usecases.mentor.recompensa.UpdateRecompensaMentorUseCase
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
class RecompensaViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var getByIdUseCase: GetRecompensaByIdLocalUseCase
    private lateinit var createUseCase: CreateRecompensaMentorLocalUseCase
    private lateinit var updateUseCase: UpdateRecompensaMentorUseCase
    private lateinit var getCurrentUserUseCase: GetCurrentUserUseCase
    private lateinit var triggerSyncUseCase: TriggerSyncUseCase

    private val mentorUser = UserData(
        userId = "1",
        username = "María",
        email = "maria@test.com",
        role = "mentor",
        mentorId = "4",
        gemaId = null,
        zoneId = "2",
        puntosTotales = null,
        puntosDisponibles = null,
        puntosGastados = null
    )

    @Before
    fun setup() {
        getByIdUseCase = mockk()
        createUseCase = mockk()
        updateUseCase = mockk()
        getCurrentUserUseCase = mockk()
        triggerSyncUseCase = mockk(relaxed = true)
        every { getCurrentUserUseCase() } returns flowOf(mentorUser)
    }

    private fun createViewModel() = RecompensaViewModel(
        getRecompensaByIdLocalUseCase = getByIdUseCase,
        createRecompensaMentorLocalUseCase = createUseCase,
        updateRecompensaMentorUseCase = updateUseCase,
        getCurrentUserUseCase = getCurrentUserUseCase,
        triggerSyncUseCase = triggerSyncUseCase
    )

    @Test
    fun `save valida campos vacios y precio invalido sin persistir`() = runTest {
        val vm = createViewModel()
        vm.onEvent(RecompensaUiEvent.OnTituloChange(""))
        vm.onEvent(RecompensaUiEvent.OnPrecioChange("0"))
        vm.onEvent(RecompensaUiEvent.Save)

        assertNotNull(vm.state.value.tituloError)
        assertNotNull(vm.state.value.precioError)
        coVerify(exactly = 0) { createUseCase(any()) }
    }

    @Test
    fun `save crea recompensa localmente, dispara sync y activa navigateBack`() = runTest {
        coEvery { createUseCase(any()) } just Runs
        val vm = createViewModel()

        vm.onEvent(RecompensaUiEvent.OnTituloChange("Cine en familia"))
        vm.onEvent(RecompensaUiEvent.OnDescripcionChange("Una película el viernes"))
        vm.onEvent(RecompensaUiEvent.OnPrecioChange("80"))
        vm.onEvent(RecompensaUiEvent.Save)

        coVerify(exactly = 1) { createUseCase(any()) }
        verify(exactly = 1) { triggerSyncUseCase() }
        assertTrue(vm.state.value.navigateBack)
        assertEquals("Guardado localmente", vm.state.value.userMessage)

        vm.onEvent(RecompensaUiEvent.NavigationHandled)
        assertFalse(vm.state.value.navigateBack)
    }

    @Test
    fun `loadForEdit carga recompensa y save invoca updateRecompensaMentorUseCase`() = runTest {
        val existing = RecompensaMentor(
            recompensaId = "r1",
            titulo = "Helado",
            descripcion = "Vainilla",
            precio = 40
        )
        coEvery { getByIdUseCase("r1") } returns existing
        coEvery { updateUseCase(any()) } just Runs

        val vm = createViewModel()
        vm.onEvent(RecompensaUiEvent.LoadForEdit("r1"))
        assertEquals("Helado", vm.state.value.titulo)
        assertTrue(vm.state.value.isEditing)

        vm.onEvent(RecompensaUiEvent.OnPrecioChange("45"))
        vm.onEvent(RecompensaUiEvent.Save)

        coVerify(exactly = 1) { updateUseCase(match { it.recompensaId == "r1" && it.precio == 45 }) }
        verify(exactly = 1) { triggerSyncUseCase() }
        assertTrue(vm.state.value.navigateBack)

        vm.onEvent(RecompensaUiEvent.UserMessageShown)
        assertNull(vm.state.value.userMessage)
    }
}
