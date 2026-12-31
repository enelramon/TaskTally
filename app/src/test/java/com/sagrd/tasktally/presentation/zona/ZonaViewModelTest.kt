package com.sagrd.tasktally.presentation.zona

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.Gema
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.models.Zona
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.zona.ObserveZonaUseCase
import com.sagrd.tasktally.domain.usecases.zona.UpdateZoneNameLocalUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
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
class ZonaViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var observeZonaUseCase: ObserveZonaUseCase
    private lateinit var updateZoneNameUseCase: UpdateZoneNameLocalUseCase
    private lateinit var getCurrentUserUseCase: GetCurrentUserUseCase
    private lateinit var viewModel: ZonaViewModel

    private val mentorUser = UserData(
        userId = "uid-mentor",
        username = "Carlos",
        email = "carlos@test.com",
        role = "mentor",
        mentorId = "uid-mentor",
        gemaId = null,
        zoneId = "zona-abc",
        puntosTotales = null,
        puntosDisponibles = null,
        puntosGastados = null
    )

    private val sampleZona = Zona(
        zonaId = "zona-abc",
        nombre = "Familia Pérez",
        mentorId = "uid-mentor",
        gemas = listOf(Gema(gemaId = "g1", nombre = "Sofía", puntosActuales = 50))
    )

    @Before
    fun setup() {
        observeZonaUseCase = mockk()
        updateZoneNameUseCase = mockk()
        getCurrentUserUseCase = mockk()
        every { getCurrentUserUseCase() } returns flowOf(mentorUser)

        viewModel = ZonaViewModel(
            observeZonaUseCase = observeZonaUseCase,
            updateZoneNameUseCase = updateZoneNameUseCase,
            getCurrentUserUseCase = getCurrentUserUseCase,
            crearGema = mockk(),
            crearInvitacionQr = mockk(),
            desvincularGema = mockk(),
            desactivarGema = mockk()
        )
    }

    @Test
    fun `loadZona observa zona de Firestore con ID String`() = runTest {
        every { observeZonaUseCase("zona-abc") } returns flowOf(sampleZona)

        viewModel.onEvent(ZonaUiEvent.LoadZona("zona-abc", isMentor = true))

        assertFalse(viewModel.state.value.isLoading)
        assertEquals("Familia Pérez", viewModel.state.value.zona?.nombre)
        assertEquals(1, viewModel.state.value.gemas.size)
        assertNull(viewModel.state.value.userMessage)
    }

    @Test
    fun `loadZona resuelve zonaId desde usuario actual cuando llega vacio`() = runTest {
        every { observeZonaUseCase("zona-abc") } returns flowOf(sampleZona)

        viewModel.onEvent(ZonaUiEvent.LoadZona("", isMentor = true))

        assertEquals("zona-abc", viewModel.state.value.currentZonaId)
        assertEquals("Familia Pérez", viewModel.state.value.zona?.nombre)
    }

    @Test
    fun `saveZonaName actualiza nombre en Firestore y muestra mensaje`() = runTest {
        every { observeZonaUseCase("zona-abc") } returns flowOf(sampleZona)
        coEvery { updateZoneNameUseCase("zona-abc", "Casa Nueva") } returns Resource.Success(Unit)

        viewModel.onEvent(ZonaUiEvent.LoadZona("zona-abc", isMentor = true))
        viewModel.onEvent(ZonaUiEvent.StartEditingName)
        assertTrue(viewModel.state.value.isEditingName)

        viewModel.onEvent(ZonaUiEvent.OnZonaNameChange("Casa Nueva"))
        viewModel.onEvent(ZonaUiEvent.SaveZonaName)

        coVerify(exactly = 1) { updateZoneNameUseCase("zona-abc", "Casa Nueva") }
        assertEquals("Casa Nueva", viewModel.state.value.zona?.nombre)
        assertFalse(viewModel.state.value.isEditingName)
        assertEquals("Nombre de zona actualizado", viewModel.state.value.userMessage)
    }
}
