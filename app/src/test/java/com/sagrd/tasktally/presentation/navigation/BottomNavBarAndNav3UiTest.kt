package com.sagrd.tasktally.presentation.navigation

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.sagrd.tasktally.presentation.auth.LoginContent
import com.sagrd.tasktally.presentation.auth.LoginUiState
import com.sagrd.tasktally.presentation.auth.RegisterContent
import com.sagrd.tasktally.presentation.auth.RegisterUiState
import com.sagrd.tasktally.presentation.componentes.BottomNavBar.BottomNavBar
import com.sagrd.tasktally.ui.theme.TaskTallyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = Application::class)
class BottomNavBarAndNav3UiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `BottomNavBar para Mentor navega a MentorTareas, MentorTienda y MentorPerfil`() {
        val navigated = mutableListOf<Screen>()

        composeTestRule.setContent {
            TaskTallyTheme {
                BottomNavBar(
                    currentScreen = Screen.MentorTareas,
                    onNavigate = { navigated.add(it) },
                    isMentor = true
                )
            }
        }

        composeTestRule.onNodeWithText("Tienda").performClick()
        composeTestRule.onNodeWithText("Perfil").performClick()
        composeTestRule.onNodeWithText("Tareas").performClick()

        assertEquals(
            listOf<Screen>(Screen.MentorTienda, Screen.MentorPerfil, Screen.MentorTareas),
            navigated
        )
    }

    @Test
    fun `BottomNavBar para Gema navega a Tareas, Tienda y Perfil`() {
        val navigated = mutableListOf<Screen>()

        composeTestRule.setContent {
            TaskTallyTheme {
                BottomNavBar(
                    currentScreen = Screen.Tareas,
                    onNavigate = { navigated.add(it) },
                    isMentor = false
                )
            }
        }

        composeTestRule.onNodeWithText("Tienda").performClick()
        composeTestRule.onNodeWithText("Perfil").performClick()
        composeTestRule.onNodeWithText("Tareas").performClick()

        assertEquals(
            listOf<Screen>(Screen.Tienda, Screen.Perfil, Screen.Tareas),
            navigated
        )
    }

    @Test
    fun `NavDisplay navega de Login a Register y regresa con TaskTallyNavigator`() {
        composeTestRule.setContent {
            TaskTallyTheme {
                val backStack = rememberNavBackStack(Screen.Login)
                val navigator = remember(backStack) { TaskTallyNavigator(backStack) }

                NavDisplay(
                    backStack = backStack,
                    onBack = { navigator.goBack() },
                    entryProvider = entryProvider {
                        entry<Screen.Login> {
                            LoginContent(
                                uiState = LoginUiState(),
                                snackbarHostState = remember { SnackbarHostState() },
                                onEvent = {},
                                onNavigateToRegister = { navigator.navigate(Screen.Register) }
                            )
                        }
                        entry<Screen.Register> {
                            RegisterContent(
                                uiState = RegisterUiState(),
                                snackbarHostState = remember { SnackbarHostState() },
                                onEvent = {},
                                onNavigateBack = { navigator.goBack() }
                            )
                        }
                        entry<Screen.EditTarea> { key ->
                            Text("Editando tarea ${key.tareaId}")
                        }
                    }
                )
            }
        }

        composeTestRule.onNodeWithText("Bienvenido a TaskTally").assertIsDisplayed()

        composeTestRule.onNodeWithText("Regístrate").performClick()
        composeTestRule.onNodeWithText("Selecciona tu Rol").assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Volver").performClick()
        composeTestRule.onNodeWithText("Bienvenido a TaskTally").assertIsDisplayed()
    }
}
