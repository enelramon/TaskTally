package com.sagrd.tasktally.presentation.auth

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.LoginResult
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetAuthStatusUseCase
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.auth.LogoutUseCase
import com.sagrd.tasktally.domain.usecases.auth.SignInWithGoogleUseCase
import com.sagrd.tasktally.domain.repository.QrScannerClient
import com.sagrd.tasktally.domain.usecases.auth.LinkGemaWithQrUseCase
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
class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var signInWithGoogleUseCase: SignInWithGoogleUseCase
    private lateinit var logoutUseCase: LogoutUseCase
    private lateinit var getAuthStatusUseCase: GetAuthStatusUseCase
    private lateinit var getCurrentUserUseCase: GetCurrentUserUseCase
    private lateinit var linkGemaWithQrUseCase: LinkGemaWithQrUseCase
    private lateinit var qrScannerClient: QrScannerClient

    @Before
    fun setup() {
        signInWithGoogleUseCase = mockk()
        logoutUseCase = mockk()
        getAuthStatusUseCase = mockk()
        getCurrentUserUseCase = mockk()
        linkGemaWithQrUseCase = mockk()
        qrScannerClient = mockk()

        every { getAuthStatusUseCase() } returns flowOf(false)
    }

    private fun createViewModel(): LoginViewModel = LoginViewModel(
        signInWithGoogleUseCase = signInWithGoogleUseCase,
        logoutUseCase = logoutUseCase,
        getAuthStatusUseCase = getAuthStatusUseCase,
        getCurrentUserUseCase = getCurrentUserUseCase,
        linkGemaWithQrUseCase = linkGemaWithQrUseCase,
        qrScannerClient = qrScannerClient
    )

    @Test
    fun `GoogleIdTokenObtained fallido expone userMessage y se limpia con UserMessageShown`() = runTest {
        coEvery { signInWithGoogleUseCase("bad-token") } returns Resource.Error("Error de red")
        val vm = createViewModel()

        vm.onEvent(LoginUiEvent.GoogleIdTokenObtained("bad-token"))

        assertFalse(vm.uiState.value.isLoading)
        assertEquals("Error de red", vm.uiState.value.userMessage)

        vm.onEvent(LoginUiEvent.UserMessageShown)
        assertNull(vm.uiState.value.userMessage)
    }

    @Test
    fun `GoogleIdTokenObtained exitoso detiene carga sin error`() = runTest {
        coEvery { signInWithGoogleUseCase("good-token") } returns Resource.Success(
            LoginResult(userId = "uid-1", username = "Tutor", role = "mentor")
        )
        val vm = createViewModel()

        vm.onEvent(LoginUiEvent.GoogleIdTokenObtained("good-token"))

        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.userMessage)
        coVerify(exactly = 1) { signInWithGoogleUseCase("good-token") }
    }

    @Test
    fun `CredentialRequestFailed muestra mensaje en state`() = runTest {
        val vm = createViewModel()

        vm.onEvent(LoginUiEvent.CredentialRequestFailed("Inicio de sesión cancelado."))

        assertFalse(vm.uiState.value.isLoading)
        assertEquals("Inicio de sesión cancelado.", vm.uiState.value.userMessage)
    }

    @Test
    fun `sesion persistente de tutor deja la sesion lista y conserva zoneId`() = runTest {
        every { getAuthStatusUseCase() } returns flowOf(true)
        every { getCurrentUserUseCase() } returns flowOf(
            UserData(
                userId = "uid-1",
                username = "Enel",
                email = "enel@test.com",
                role = "mentor",
                mentorId = "uid-1",
                gemaId = null,
                zoneId = "zona-9",
                puntosTotales = null,
                puntosDisponibles = null,
                puntosGastados = null
            )
        )
        val vm = createViewModel()

        assertTrue(vm.isLoggedIn.value)
        assertTrue(vm.uiState.value.currentUser?.sesionLista == true)
        assertEquals("zona-9", vm.uiState.value.currentUser?.zoneId)
    }

    @Test
    fun `logout limpia estado e invoca logoutUseCase`() = runTest {
        coEvery { logoutUseCase() } returns Resource.Success(Unit)
        val vm = createViewModel()

        vm.onEvent(LoginUiEvent.Logout)

        assertNull(vm.uiState.value.currentUser)
        coVerify(exactly = 1) { logoutUseCase() }
    }

    @Test
    fun `ScanQr vincula con el texto leido y muestra el error del vinculo`() = runTest {
        coEvery { qrScannerClient.scanQrCode() } returns Result.success("texto")
        coEvery { linkGemaWithQrUseCase("texto") } returns Resource.Error("Invitación vencida")
        val vm = createViewModel()

        vm.onEvent(LoginUiEvent.ScanQr)

        assertEquals("Invitación vencida", vm.uiState.value.userMessage)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `ScanQr cancelado no intenta vincular`() = runTest {
        coEvery { qrScannerClient.scanQrCode() } returns Result.success(null)
        val vm = createViewModel()

        vm.onEvent(LoginUiEvent.ScanQr)

        assertNull(vm.uiState.value.userMessage)
        coVerify(exactly = 0) { linkGemaWithQrUseCase(any()) }
    }

    @Test
    fun `vinculo revocado cierra la sesion y explica el motivo`() = runTest {
        every { getAuthStatusUseCase() } returns flowOf(true)
        every { getCurrentUserUseCase() } returns flowOf(
            UserData.EMPTY.copy(userId = "u", role = "gema", vinculoRevocado = true)
        )
        coEvery { logoutUseCase() } returns Resource.Success(Unit)

        val vm = createViewModel()

        assertEquals(
            "Este teléfono fue desvinculado. Pide un QR nuevo a tu tutor.",
            vm.uiState.value.userMessage
        )
        coVerify(exactly = 1) { logoutUseCase() }
    }
}
