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
    fun `muestra botones de Google y QR habilitados`() {
        var googleClicked = false
        val events = mutableListOf<LoginUiEvent>()

        composeTestRule.setContent {
            TaskTallyTheme {
                LoginContent(
                    uiState = LoginUiState(isLoading = false),
                    snackbarHostState = remember { SnackbarHostState() },
                    onEvent = { events.add(it) },
                    onGoogleSignInClick = { googleClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Bienvenido a TaskTally").assertIsDisplayed()
        val googleButton = composeTestRule.onNode(hasText("Continuar con Google") and hasClickAction())
        googleButton.assertIsEnabled()
        googleButton.performClick()
        assertTrue(googleClicked)

        val qrButton = composeTestRule.onNode(hasText("Soy Gema: escanear QR") and hasClickAction())
        qrButton.assertIsEnabled()
        qrButton.performClick()
        assertEquals(listOf<LoginUiEvent>(LoginUiEvent.ScanQrUnavailable), events)
    }

    @Test
    fun `deshabilita botones durante carga`() {
        composeTestRule.setContent {
            TaskTallyTheme {
                LoginContent(
                    uiState = LoginUiState(isLoading = true),
                    snackbarHostState = remember { SnackbarHostState() },
                    onEvent = {},
                    onGoogleSignInClick = {}
                )
            }
        }

        composeTestRule.onNode(hasText("Soy Gema: escanear QR") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun `muestra mensaje de error en SnackbarHost`() {
        composeTestRule.setContent {
            TaskTallyTheme {
                val snackbarHostState = remember { SnackbarHostState() }
                LaunchedEffect(Unit) {
                    snackbarHostState.showSnackbar("Inicio de sesión cancelado.")
                }
                LoginContent(
                    uiState = LoginUiState(),
                    snackbarHostState = snackbarHostState,
                    onEvent = {},
                    onGoogleSignInClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Inicio de sesión cancelado.").assertIsDisplayed()
    }
}
