package com.sagrd.tasktally.presentation.mentor.tareas

import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.mentor.tarea.CreateTareaMentorLocalUseCase
import com.sagrd.tasktally.domain.usecases.mentor.tarea.GetTareaMentorByIdLocalUseCase
import com.sagrd.tasktally.domain.usecases.mentor.tarea.UpdateTareaMentorLocalUseCase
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
class TareaViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var createTareaUseCase: CreateTareaMentorLocalUseCase
    private lateinit var getTareaByIdUseCase: GetTareaMentorByIdLocalUseCase
    private lateinit var updateTareaUseCase: UpdateTareaMentorLocalUseCase
    private lateinit var getCurrentUserUseCase: GetCurrentUserUseCase
    private lateinit var triggerSyncUseCase: TriggerSyncUseCase

    private val mentorUser = UserData(
        userId = "1",
        username = "Esthiber",
        email = "mentor@test.com",
        role = "mentor",
        mentorId = "3",
        gemaId = null,
        zoneId = "1",
        puntosTotales = null,
        puntosDisponibles = null,
        puntosGastados = null
    )

    @Before
    fun setup() {
        createTareaUseCase = mockk(relaxed = true)
        getTareaByIdUseCase = mockk()
        updateTareaUseCase = mockk(relaxed = true)
        getCurrentUserUseCase = mockk()
        triggerSyncUseCase = mockk(relaxed = true)

        every { getCurrentUserUseCase() } returns flowOf(mentorUser)
    }

    private fun createViewModel(): TareaViewModel = TareaViewModel(
        createTareaMentorLocalUseCase = createTareaUseCase,
        getTareaByIdUseCase = getTareaByIdUseCase,
        updateTareaMentorUseCase = updateTareaUseCase,
        getCurrentUserUseCase = getCurrentUserUseCase,
        triggerSyncUseCase = triggerSyncUseCase
    )

    @Test
    fun `save con campos invalidos marca errores y no guarda`() = runTest {
        val vm = createViewModel()

        vm.onEvent(TareaUiEvent.OnTituloChange(""))
        vm.onEvent(TareaUiEvent.OnPuntosChange("0"))
        vm.onEvent(TareaUiEvent.Save)

        assertNotNull(vm.state.value.tituloError)
        assertNotNull(vm.state.value.puntosError)
        coVerify(exactly = 0) { createTareaUseCase(any()) }
    }

    @Test
    fun `save valido crea tarea, dispara sync y marca userMessage y navigateBack en state`() = runTest {
        coEvery { createTareaUseCase(any()) } just Runs
        val vm = createViewModel()

        vm.onEvent(TareaUiEvent.OnTituloChange("Lavar platos"))
        vm.onEvent(TareaUiEvent.OnDescripcionChange("Después de cenar"))
        vm.onEvent(TareaUiEvent.OnPuntosChange("40"))
        vm.onEvent(TareaUiEvent.Save)

        coVerify(exactly = 1) { createTareaUseCase(match { it.titulo == "Lavar platos" && it.puntos == 40 }) }
        verify(exactly = 1) { triggerSyncUseCase() }
        assertEquals("Guardado localmente", vm.state.value.userMessage)
        assertTrue(vm.state.value.navigateBack)

        vm.onEvent(TareaUiEvent.UserMessageShown)
        vm.onEvent(TareaUiEvent.NavigationHandled)
        assertNull(vm.state.value.userMessage)
        assertFalse(vm.state.value.navigateBack)
    }

    @Test
    fun `loadForEdit carga datos de la tarea existente`() = runTest {
        coEvery { getTareaByIdUseCase("t-99") } returns TareaMentor(
            tareaId = "t-99",
            titulo = "Estudiar",
            descripcion = "30 minutos",
            puntos = 50,
            dias = "Lun",
            repetir = 1,
            nombreImgVector = "img25_notebook"
        )
        val vm = createViewModel()

        vm.onEvent(TareaUiEvent.LoadForEdit("t-99"))

        assertTrue(vm.state.value.isEditing)
        assertEquals("Estudiar", vm.state.value.titulo)
        assertEquals("50", vm.state.value.puntos)
    }
}
