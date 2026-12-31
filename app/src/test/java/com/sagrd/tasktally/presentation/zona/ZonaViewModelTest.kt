package com.sagrd.tasktally.presentation.zona

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.models.Zona
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.gema.zona.GetGemaZonaByIdUseCase
import com.sagrd.tasktally.domain.usecases.mentor.zona.GetMentorZonaByIdUseCase
import com.sagrd.tasktally.domain.usecases.mentor.zona.UpdateZoneCodeRemoteUseCase
import com.sagrd.tasktally.domain.usecases.zona.UpdateZoneNameLocalUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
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

    private lateinit var getMentorZonaByIdUseCase: GetMentorZonaByIdUseCase
    private lateinit var getGemaZonaByIdUseCase: GetGemaZonaByIdUseCase
    private lateinit var updateZoneNameUseCase: UpdateZoneNameLocalUseCase
    private lateinit var updateZoneCodeUseCase: UpdateZoneCodeRemoteUseCase
    private lateinit var getCurrentUserUseCase: GetCurrentUserUseCase
    private lateinit var viewModel: ZonaViewModel

    private val mentorUser = UserData(
        userId = "1",
        username = "Carlos",
        email = "carlos@test.com",
        role = "mentor",
        mentorId = "7",
        gemaId = null,
        zoneId = "3",
        puntosTotales = null,
        puntosDisponibles = null,
        puntosGastados = null
    )

    private val sampleZona = Zona(
        zonaId = "3",
        nombre = "Familia Pérez",
        joinCode = "ABC123",
        mentorId = "7",
        gemas = emptyList()
    )

    @Before
    fun setup() {
        getMentorZonaByIdUseCase = mockk()
        getGemaZonaByIdUseCase = mockk()
        updateZoneNameUseCase = mockk()
        updateZoneCodeUseCase = mockk()
        getCurrentUserUseCase = mockk()
        every { getCurrentUserUseCase() } returns flowOf(mentorUser)

        viewModel = ZonaViewModel(
            getMentorZonaByIdUseCase = getMentorZonaByIdUseCase,
            getGemaZonaByIdUseCase = getGemaZonaByIdUseCase,
            updateZoneNameUseCase = updateZoneNameUseCase,
            updateZoneCodeUseCase = updateZoneCodeUseCase,
            getCurrentUserUseCase = getCurrentUserUseCase
        )
    }

    @Test
    fun `loadZona carga zona de mentor correctamente`() = runTest {
        coEvery { getMentorZonaByIdUseCase(7, 3) } returns sampleZona

        viewModel.onEvent(ZonaUiEvent.LoadZona("7", isMentor = true))

        assertFalse(viewModel.state.value.isLoading)
        assertEquals("Familia Pérez", viewModel.state.value.zona?.nombre)
        assertNull(viewModel.state.value.userMessage)
    }

    @Test
    fun `saveZonaName actualiza nombre localmente y muestra mensaje`() = runTest {
        coEvery { getMentorZonaByIdUseCase(7, 3) } returns sampleZona
        coEvery { updateZoneNameUseCase(3, "Casa Nueva") } just Runs

        viewModel.onEvent(ZonaUiEvent.LoadZona("7", isMentor = true))
        viewModel.onEvent(ZonaUiEvent.StartEditingName)
        assertTrue(viewModel.state.value.isEditingName)

        viewModel.onEvent(ZonaUiEvent.OnZonaNameChange("Casa Nueva"))
        viewModel.onEvent(ZonaUiEvent.SaveZonaName)

        coVerify(exactly = 1) { updateZoneNameUseCase(3, "Casa Nueva") }
        assertEquals("Casa Nueva", viewModel.state.value.zona?.nombre)
        assertFalse(viewModel.state.value.isEditingName)
        assertEquals("Nombre de zona actualizado", viewModel.state.value.userMessage)
    }

    @Test
    fun `generateNewJoinCode actualiza codigo cuando API responde Success`() = runTest {
        coEvery { getMentorZonaByIdUseCase(7, 3) } returns sampleZona
        coEvery { updateZoneCodeUseCase(3, 7) } returns Resource.Success("XYZ999")

        viewModel.onEvent(ZonaUiEvent.LoadZona("7", isMentor = true))
        viewModel.onEvent(ZonaUiEvent.GenerateNewJoinCode)

        coVerify(exactly = 1) { updateZoneCodeUseCase(3, 7) }
        assertEquals("Código de acceso actualizado", viewModel.state.value.userMessage)
    }
}
