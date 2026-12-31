package com.sagrd.tasktally.presentation.zona

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.JoinZoneResult
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.gema.zona.JoinZoneRemoteUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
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
class ZoneAccessViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var joinZoneUseCase: JoinZoneRemoteUseCase
    private lateinit var getCurrentUserUseCase: GetCurrentUserUseCase

    private val gemaUser = UserData(
        userId = "2",
        username = "Sofia",
        email = null,
        role = "gema",
        mentorId = null,
        gemaId = "15",
        zoneId = null,
        puntosTotales = null,
        puntosDisponibles = 0,
        puntosGastados = 0
    )

    @Before
    fun setup() {
        joinZoneUseCase = mockk()
        getCurrentUserUseCase = mockk()
        every { getCurrentUserUseCase() } returns flowOf(gemaUser)
    }

    @Test
    fun `onZoneCodeChange normaliza a mayusculas y joinZone exitoso activa hasZoneAccess`() = runTest {
        every { joinZoneUseCase(15, "FAM123") } returns flowOf(
            Resource.Loading(),
            Resource.Success(JoinZoneResult(zoneId = "9", zoneName = "Familia Sol"))
        )

        val vm = ZoneAccessViewModel(joinZoneUseCase, getCurrentUserUseCase)
        vm.onEvent(ZoneAccessUiEvent.OnZoneCodeChange("fam123"))
        assertEquals("FAM123", vm.state.value.zoneCode)

        vm.onEvent(ZoneAccessUiEvent.JoinZone)

        assertTrue(vm.state.value.hasZoneAccess)
        assertEquals("", vm.state.value.zoneCode)
        assertTrue(vm.state.value.userMessage.orEmpty().contains("Familia Sol"))

        vm.onEvent(ZoneAccessUiEvent.ZoneAccessHandled)
        assertFalse(vm.state.value.hasZoneAccess)
    }

    @Test
    fun `joinZone fallido expone error en userMessage y UserMessageShown lo limpia`() = runTest {
        every { joinZoneUseCase(15, "BAD000") } returns flowOf(
            Resource.Error("Código inválido")
        )

        val vm = ZoneAccessViewModel(joinZoneUseCase, getCurrentUserUseCase)
        vm.onEvent(ZoneAccessUiEvent.OnZoneCodeChange("bad000"))
        vm.onEvent(ZoneAccessUiEvent.JoinZone)

        assertFalse(vm.state.value.hasZoneAccess)
        assertEquals("Código inválido", vm.state.value.userMessage)

        vm.onEvent(ZoneAccessUiEvent.UserMessageShown)
        assertNull(vm.state.value.userMessage)
    }
}
