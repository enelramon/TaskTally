package com.sagrd.tasktally.presentation.gema.tienda

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sagrd.tasktally.domain.models.RecompensaGema
import com.sagrd.tasktally.ui.theme.TaskTallyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = Application::class)
class GemaTiendaScreenUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleReward = RecompensaGema(
        recompensaId = "r1",
        titulo = "Helado artesanal",
        descripcion = "Sabor favorito",
        precio = 50,
        transaccionId = null
    )

    @Test
    fun `muestra dialogo de confirmacion de canje y emite ConfirmCanjear`() {
        val events = mutableListOf<GemaTiendaUiEvent>()

        composeTestRule.setContent {
            TaskTallyTheme {
                GemaTiendaContent(
                    uiState = GemaTiendaUiState(
                        isLoading = false,
                        gemaName = "Sofia",
                        puntosDisponibles = 120,
                        recompensas = listOf(sampleReward),
                        showConfirmDialog = true,
                        recompensaToCanjear = sampleReward
                    ),
                    snackbarHostState = remember { SnackbarHostState() },
                    onEvent = { events.add(it) }
                )
            }
        }

        composeTestRule.onNodeWithText("Canjear recompensa").assertIsDisplayed()
        composeTestRule.onNodeWithText("Costo: 50 puntos").assertIsDisplayed()
        composeTestRule.onNodeWithText("Puntos después: 70").assertIsDisplayed()

        composeTestRule.onNode(hasText("Canjear") and hasAnyAncestor(isDialog())).performClick()

        assertEquals(listOf<GemaTiendaUiEvent>(GemaTiendaUiEvent.ConfirmCanjear), events)
    }

    @Test
    fun `cancelar dialogo de canje emite DismissCanjearConfirmation`() {
        val events = mutableListOf<GemaTiendaUiEvent>()

        composeTestRule.setContent {
            TaskTallyTheme {
                GemaTiendaContent(
                    uiState = GemaTiendaUiState(
                        isLoading = false,
                        gemaName = "Sofia",
                        puntosDisponibles = 120,
                        recompensas = listOf(sampleReward),
                        showConfirmDialog = true,
                        recompensaToCanjear = sampleReward
                    ),
                    snackbarHostState = remember { SnackbarHostState() },
                    onEvent = { events.add(it) }
                )
            }
        }

        composeTestRule.onNodeWithText("Cancelar").performClick()

        assertEquals(listOf<GemaTiendaUiEvent>(GemaTiendaUiEvent.DismissCanjearConfirmation), events)
    }
}
