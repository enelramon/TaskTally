package com.sagrd.tasktally.presentation.auth

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sagrd.tasktally.ui.theme.TaskTallyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = Application::class)
class LoginScreenUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `boton Iniciar Sesion inicia deshabilitado cuando campos estan vacios`() {
        composeTestRule.setContent {
            TaskTallyTheme {
                LoginContent(
                    uiState = LoginUiState(username = "", password = ""),
                    snackbarHostState = remember { SnackbarHostState() },
                    onEvent = {},
                    onNavigateToRegister = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Bienvenido a TaskTally").assertIsDisplayed()
        composeTestRule.onNode(hasText("Iniciar Sesión") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun `al llenar campos boton Iniciar Sesion emite SubmitLogin y Registrate navega`() {
        val events = mutableListOf<LoginUiEvent>()
        var registerClicked = false

        composeTestRule.setContent {
            TaskTallyTheme {
                LoginContent(
                    uiState = LoginUiState(username = "mentor1", password = "secret123"),
                    snackbarHostState = remember { SnackbarHostState() },
                    onEvent = { events.add(it) },
                    onNavigateToRegister = { registerClicked = true }
                )
            }
        }

        val submitButton = composeTestRule.onNode(hasText("Iniciar Sesión") and hasClickAction())
        submitButton.assertIsEnabled()
        submitButton.performClick()

        assertEquals(listOf<LoginUiEvent>(LoginUiEvent.SubmitLogin), events)

        composeTestRule.onNodeWithText("Regístrate").performClick()
        assertTrue(registerClicked)
    }

    @Test
    fun `muestra mensaje de error en SnackbarHost`() {
        composeTestRule.setContent {
            TaskTallyTheme {
                val snackbarHostState = remember { SnackbarHostState() }
                LaunchedEffect(Unit) {
                    snackbarHostState.showSnackbar("Usuario o contraseña incorrectos.")
                }
                LoginContent(
                    uiState = LoginUiState(username = "mentor1", password = "bad"),
                    snackbarHostState = snackbarHostState,
                    onEvent = {},
                    onNavigateToRegister = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Usuario o contraseña incorrectos.").assertIsDisplayed()
    }
}
