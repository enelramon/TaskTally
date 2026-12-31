package com.sagrd.tasktally.presentation.auth

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RegisterResult
import com.sagrd.tasktally.domain.usecases.auth.RegisterUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var registerUseCase: RegisterUseCase
    private lateinit var viewModel: RegisterViewModel

    @Before
    fun setup() {
        registerUseCase = mockk()
        viewModel = RegisterViewModel(registerUseCase)
    }

    @Test
    fun `submitRegister exitoso activa registrationSuccess y NavigationHandled reinicia estado`() = runTest {
        coEvery {
            registerUseCase("mentor1", "secret123", "secret123", "m@test.com", "mentor")
        } returns Resource.Success(RegisterResult(message = "OK", userId = "1", role = "mentor"))

        viewModel.onEvent(RegisterUiEvent.OnRoleChange("mentor"))
        viewModel.onEvent(RegisterUiEvent.OnUsernameChange("mentor1"))
        viewModel.onEvent(RegisterUiEvent.OnEmailChange("m@test.com"))
        viewModel.onEvent(RegisterUiEvent.OnPasswordChange("secret123"))
        viewModel.onEvent(RegisterUiEvent.OnConfirmPasswordChange("secret123"))
        viewModel.onEvent(RegisterUiEvent.SubmitRegister)

        assertTrue(viewModel.uiState.value.registrationSuccess)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.userMessage)

        viewModel.onEvent(RegisterUiEvent.NavigationHandled)
        assertFalse(viewModel.uiState.value.registrationSuccess)
        assertEquals("", viewModel.uiState.value.username)
        assertEquals("", viewModel.uiState.value.role)
    }

    @Test
    fun `submitRegister fallido expone userMessage y UserMessageShown lo limpia`() = runTest {
        coEvery {
            registerUseCase("gema1", "123", "456", null, "gema")
        } returns Resource.Error("Las contraseñas no coinciden")

        viewModel.onEvent(RegisterUiEvent.OnRoleChange("gema"))
        viewModel.onEvent(RegisterUiEvent.OnUsernameChange("gema1"))
        viewModel.onEvent(RegisterUiEvent.OnPasswordChange("123"))
        viewModel.onEvent(RegisterUiEvent.OnConfirmPasswordChange("456"))
        viewModel.onEvent(RegisterUiEvent.SubmitRegister)

        assertFalse(viewModel.uiState.value.registrationSuccess)
        assertEquals("Las contraseñas no coinciden", viewModel.uiState.value.userMessage)

        viewModel.onEvent(RegisterUiEvent.UserMessageShown)
        assertNull(viewModel.uiState.value.userMessage)
    }
}
