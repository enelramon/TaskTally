package com.sagrd.tasktally.presentation.mentor.recompensas.list

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.usecases.auth.GetCurrentUserUseCase
import com.sagrd.tasktally.domain.usecases.mentor.EliminarRecompensaUseCase
import com.sagrd.tasktally.domain.usecases.mentor.ObserveRechazoMentorUseCase
import com.sagrd.tasktally.domain.usecases.mentor.ObserveRecompensasUseCase
import com.sagrd.tasktally.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ListRecompensaViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `lista las recompensas y muestra el error al eliminar`() = runTest {
        val helado = RecompensaMentor(recompensaId = "r", titulo = "Helado", precio = 30)
        val usuario = mockk<GetCurrentUserUseCase> {
            every { this@mockk.invoke() } returns flowOf(UserData.EMPTY.copy(role = "mentor", zoneId = "z"))
        }
        val observar = mockk<ObserveRecompensasUseCase> {
            every { this@mockk.invoke("z") } returns flowOf(listOf(helado))
        }
        val eliminar = mockk<EliminarRecompensaUseCase>()
        coEvery { eliminar("z", "r") } returns Resource.Error("No se pudo eliminar la recompensa.")
        val rechazo = mockk<ObserveRechazoMentorUseCase>(relaxed = true) {
            every { this@mockk.invoke() } returns MutableStateFlow(null)
        }
        val vm = ListRecompensaViewModel(observar, eliminar, usuario, rechazo)
        assertEquals(listOf(helado), vm.state.value.recompensas)

        vm.onEvent(ListRecompensaUiEvent.ShowDeleteConfirmation(helado))
        vm.onEvent(ListRecompensaUiEvent.ConfirmDelete)

        assertEquals("No se pudo eliminar la recompensa.", vm.state.value.userMessage)
    }
}
