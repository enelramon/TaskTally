package edu.ucne.tasktally.presentation.mentor.recompensas.list

import edu.ucne.tasktally.domain.common.Resource
import edu.ucne.tasktally.domain.models.RecompensaMentor
import edu.ucne.tasktally.domain.models.UserData
import edu.ucne.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import edu.ucne.tasktally.domain.usecases.mentor.GetTareasRecompensasMentorRemoteUseCase
import edu.ucne.tasktally.domain.usecases.mentor.recompensa.DeleteRecompensaMentorLocalUseCase
import edu.ucne.tasktally.domain.usecases.mentor.recompensa.ObserveRecompensasByMentorIdLocalUseCase
import edu.ucne.tasktally.domain.usecases.sync.TriggerSyncUseCase
import edu.ucne.tasktally.util.MainDispatcherRule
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
class ListRecompensaViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var observeLocalUseCase: ObserveRecompensasByMentorIdLocalUseCase
    private lateinit var deleteUseCase: DeleteRecompensaMentorLocalUseCase
    private lateinit var getCurrentUserUseCase: GetCurrentUserUseCase
    private lateinit var remoteUseCase: GetTareasRecompensasMentorRemoteUseCase
    private lateinit var triggerSyncUseCase: TriggerSyncUseCase

    private val mentorUser = UserData(
        userId = "1",
        username = "Elena",
        email = "elena@test.com",
        role = "mentor",
        mentorId = "8",
        gemaId = null,
        zoneId = "3",
        puntosTotales = null,
        puntosDisponibles = null,
        puntosGastados = null
    )

    private val sampleRecompensa = RecompensaMentor(
        recompensaId = "r1",
        titulo = "Pizza",
        descripcion = "Noche de pizza",
        precio = 60
    )

    @Before
    fun setup() {
        observeLocalUseCase = mockk()
        deleteUseCase = mockk()
        getCurrentUserUseCase = mockk()
        remoteUseCase = mockk()
        triggerSyncUseCase = mockk(relaxed = true)

        every { getCurrentUserUseCase() } returns flowOf(mentorUser)
        every { observeLocalUseCase(8) } returns flowOf(listOf(sampleRecompensa))
    }

    private fun createViewModel() = ListRecompensaViewModel(
        observeRecompensasByMentorIdUseCase = observeLocalUseCase,
        deleteRecompensaMentorUseCase = deleteUseCase,
        getCurrentUserUseCase = getCurrentUserUseCase,
        getTareasRecompensasMentorRemoteUseCase = remoteUseCase,
        triggerSyncUseCase = triggerSyncUseCase
    )

    @Test
    fun `conserva recompensas locales y expone userMessage cuando falla sincronizacion`() = runTest {
        coEvery { remoteUseCase(8) } returns Resource.Error("Sin conexión")

        val vm = createViewModel()

        assertEquals("Elena", vm.state.value.mentorName)
        assertEquals(1, vm.state.value.recompensas.size)
        assertEquals("No se pudo sincronizar. Mostrando datos locales.", vm.state.value.userMessage)
    }

    @Test
    fun `confirmDelete elimina recompensa y dispara TriggerSyncUseCase`() = runTest {
        coEvery { remoteUseCase(8) } returns Resource.Success(Unit)
        coEvery { deleteUseCase(sampleRecompensa) } just Runs

        val vm = createViewModel()
        vm.onEvent(ListRecompensaUiEvent.ShowDeleteConfirmation(sampleRecompensa))
        assertEquals(sampleRecompensa, vm.state.value.recompensaToDelete)

        vm.onEvent(ListRecompensaUiEvent.ConfirmDelete)

        coVerify(exactly = 1) { deleteUseCase(sampleRecompensa) }
        verify(exactly = 1) { triggerSyncUseCase() }
        assertNull(vm.state.value.recompensaToDelete)
        assertEquals("Recompensa eliminada correctamente", vm.state.value.userMessage)
    }

    @Test
    fun `CreateNew y Edit actualizan banderas de navegacion y NavigationHandled las limpia`() = runTest {
        coEvery { remoteUseCase(8) } returns Resource.Success(Unit)

        val vm = createViewModel()
        vm.onEvent(ListRecompensaUiEvent.CreateNew)
        assertTrue(vm.state.value.navigateToCreate)

        vm.onEvent(ListRecompensaUiEvent.Edit(sampleRecompensa))
        assertEquals("r1", vm.state.value.navigateToEditId)

        vm.onEvent(ListRecompensaUiEvent.NavigationHandled)
        assertFalse(vm.state.value.navigateToCreate)
        assertNull(vm.state.value.navigateToEditId)
    }
}
