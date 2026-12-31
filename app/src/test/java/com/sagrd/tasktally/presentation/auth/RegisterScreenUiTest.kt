package com.sagrd.tasktally.presentation.auth

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
class RegisterScreenUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `paso 1 muestra seleccion de rol y emite OnRoleChange al tocar Mentor`() {
        val events = mutableListOf<RegisterUiEvent>()

        composeTestRule.setContent {
            TaskTallyTheme {
                RegisterContent(
                    uiState = RegisterUiState(role = ""),
                    snackbarHostState = remember { SnackbarHostState() },
                    onEvent = { events.add(it) },
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Selecciona tu Rol").assertIsDisplayed()
        composeTestRule.onNodeWithText("Gema").assertIsDisplayed()
        composeTestRule.onNodeWithText("Mentor").performClick()

        assertEquals(listOf<RegisterUiEvent>(RegisterUiEvent.OnRoleChange("mentor")), events)
    }

    @Test
    fun `paso 2 muestra formulario para Mentor y boton Volver regresa a seleccion de rol`() {
        val events = mutableListOf<RegisterUiEvent>()

        composeTestRule.setContent {
            TaskTallyTheme {
                RegisterContent(
                    uiState = RegisterUiState(role = "mentor"),
                    snackbarHostState = remember { SnackbarHostState() },
                    onEvent = { events.add(it) },
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Registro").assertIsDisplayed()
        composeTestRule.onNodeWithText("Mentor").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Volver").performClick()

        assertEquals(listOf<RegisterUiEvent>(RegisterUiEvent.OnRoleChange("")), events)
    }

    @Test
    fun `paso 1 boton Volver dispara onNavigateBack`() {
        var backClicked = false

        composeTestRule.setContent {
            TaskTallyTheme {
                RegisterContent(
                    uiState = RegisterUiState(role = ""),
                    snackbarHostState = remember { SnackbarHostState() },
                    onEvent = {},
                    onNavigateBack = { backClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Volver").performClick()

        assertTrue(backClicked)
    }
}
