package com.sagrd.tasktally.presentation.auth

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.LoginResult
import com.sagrd.tasktally.domain.usecases.auth.GetAuthStatusUseCase
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.auth.LoginUseCase
import com.sagrd.tasktally.domain.usecases.auth.LogoutUseCase
import com.sagrd.tasktally.domain.usecases.gema.CheckGemaZoneAccessUseCase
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var loginUseCase: LoginUseCase
    private lateinit var logoutUseCase: LogoutUseCase
    private lateinit var getAuthStatusUseCase: GetAuthStatusUseCase
    private lateinit var getCurrentUserUseCase: GetCurrentUserUseCase
    private lateinit var checkGemaZoneAccessUseCase: CheckGemaZoneAccessUseCase

    @Before
    fun setup() {
        loginUseCase = mockk()
        logoutUseCase = mockk()
        getAuthStatusUseCase = mockk()
        getCurrentUserUseCase = mockk()
        checkGemaZoneAccessUseCase = mockk()

        every { getAuthStatusUseCase() } returns flowOf(false)
    }

    private fun createViewModel(): LoginViewModel = LoginViewModel(
        loginUseCase = loginUseCase,
        logoutUseCase = logoutUseCase,
        getAuthStatusUseCase = getAuthStatusUseCase,
        getCurrentUserUseCase = getCurrentUserUseCase,
        checkGemaZoneAccessUseCase = checkGemaZoneAccessUseCase
    )

    @Test
    fun `submitLogin fallido expone userMessage en state y se limpia con UserMessageShown`() = runTest {
        coEvery { loginUseCase("mentor1", "badpass") } returns Resource.Error("Credenciales inválidas")
        val vm = createViewModel()

        vm.onEvent(LoginUiEvent.OnUsernameChange("mentor1"))
        vm.onEvent(LoginUiEvent.OnPasswordChange("badpass"))
        vm.onEvent(LoginUiEvent.SubmitLogin)

        assertFalse(vm.uiState.value.isLoading)
        assertEquals("Credenciales inválidas", vm.uiState.value.userMessage)

        vm.onEvent(LoginUiEvent.UserMessageShown)
        assertNull(vm.uiState.value.userMessage)
    }

    @Test
    fun `submitLogin exitoso detiene carga sin error`() = runTest {
        coEvery { loginUseCase("mentor1", "secret123") } returns Resource.Success(
            LoginResult(userId = "1", username = "mentor1", role = "mentor")
        )
        val vm = createViewModel()

        vm.onEvent(LoginUiEvent.OnUsernameChange("mentor1"))
        vm.onEvent(LoginUiEvent.OnPasswordChange("secret123"))
        vm.onEvent(LoginUiEvent.SubmitLogin)

        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.userMessage)
        coVerify(exactly = 1) { loginUseCase("mentor1", "secret123") }
    }

    @Test
    fun `logout limpia estado e invoca logoutUseCase`() = runTest {
        coEvery { logoutUseCase() } returns Resource.Success(Unit)
        val vm = createViewModel()

        vm.onEvent(LoginUiEvent.OnUsernameChange("mentor1"))
        vm.onEvent(LoginUiEvent.Logout)

        assertEquals("", vm.uiState.value.username)
        coVerify(exactly = 1) { logoutUseCase() }
    }
}
