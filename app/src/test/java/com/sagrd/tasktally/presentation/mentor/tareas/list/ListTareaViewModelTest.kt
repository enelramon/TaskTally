package com.sagrd.tasktally.presentation.mentor.tareas.list

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.mentor.GetTareasRecompensasMentorRemoteUseCase
import com.sagrd.tasktally.domain.usecases.mentor.tarea.DeleteTareaMentorUseCase
import com.sagrd.tasktally.domain.usecases.mentor.tarea.ObserveTareasByMentorIdLocalUseCase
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ListTareaViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var remoteUseCase: GetTareasRecompensasMentorRemoteUseCase
    private lateinit var observeLocalUseCase: ObserveTareasByMentorIdLocalUseCase
    private lateinit var deleteUseCase: DeleteTareaMentorUseCase
    private lateinit var getCurrentUserUseCase: GetCurrentUserUseCase
    private lateinit var triggerSyncUseCase: TriggerSyncUseCase

    private val mentorUser = UserData(
        userId = "1",
        username = "Luis",
        email = "luis@test.com",
        role = "mentor",
        mentorId = "5",
        gemaId = null,
        zoneId = "1",
        puntosTotales = null,
        puntosDisponibles = null,
        puntosGastados = null
    )

    private val sampleTarea = TareaMentor(
        tareaId = "t1",
        titulo = "Ordenar libros",
        descripcion = "Estante principal",
        puntos = 25,
        repetir = 1
    )

    @Before
    fun setup() {
        remoteUseCase = mockk()
        observeLocalUseCase = mockk()
        deleteUseCase = mockk()
        getCurrentUserUseCase = mockk()
        triggerSyncUseCase = mockk(relaxed = true)

        every { getCurrentUserUseCase() } returns flowOf(mentorUser)
        every { observeLocalUseCase(5) } returns flowOf(listOf(sampleTarea))
    }

    private fun createViewModel() = ListTareaViewModel(
        observeAllUseCaseRemote = remoteUseCase,
        observeTareasByMentorIdLocalUseCase = observeLocalUseCase,
        deleteTareaMentorUseCase = deleteUseCase,
        getCurrentUserUseCase = getCurrentUserUseCase,
        triggerSyncUseCase = triggerSyncUseCase
    )

    @Test
    fun `conserva tareas locales y expone userMessage cuando falla sincronizacion remota`() = runTest {
        coEvery { remoteUseCase(5) } returns Resource.Error("Sin conexión")

        val vm = createViewModel()

        assertEquals("Luis", vm.state.value.mentorName)
        assertEquals(1, vm.state.value.tareas.size)
        assertEquals("No se pudo sincronizar. Mostrando datos locales.", vm.state.value.userMessage)
    }

    @Test
    fun `confirmDelete elimina tarea y dispara TriggerSyncUseCase`() = runTest {
        coEvery { remoteUseCase(5) } returns Resource.Success(Unit)
        coEvery { deleteUseCase(sampleTarea) } just Runs

        val vm = createViewModel()
        vm.onEvent(ListTareaUiEvent.ShowDeleteConfirmation(sampleTarea))
        assertEquals(sampleTarea, vm.state.value.tareaToDelete)

        vm.onEvent(ListTareaUiEvent.ConfirmDelete)

        coVerify(exactly = 1) { deleteUseCase(sampleTarea) }
        verify(exactly = 1) { triggerSyncUseCase() }
        assertNull(vm.state.value.tareaToDelete)
        assertEquals("Tarea eliminada correctamente", vm.state.value.userMessage)
    }

    @Test
    fun `CreateNew y Edit actualizan banderas de navegacion y NavigationHandled las limpia`() = runTest {
        coEvery { remoteUseCase(5) } returns Resource.Success(Unit)

        val vm = createViewModel()
        vm.onEvent(ListTareaUiEvent.CreateNew)
        assertTrue(vm.state.value.navigateToCreate)

        vm.onEvent(ListTareaUiEvent.Edit(sampleTarea))
        assertEquals("t1", vm.state.value.navigateToEditId)

        vm.onEvent(ListTareaUiEvent.NavigationHandled)
        assertFalse(vm.state.value.navigateToCreate)
        assertNull(vm.state.value.navigateToEditId)
    }
}
