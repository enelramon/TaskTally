package com.sagrd.tasktally.domain

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.EstadoEjecucion
import com.sagrd.tasktally.domain.models.PeriodicidadTarea
import com.sagrd.tasktally.domain.models.RecompensaGema
import com.sagrd.tasktally.domain.models.TareaGema
import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.repository.GemaRepository
import com.sagrd.tasktally.domain.repository.MentorRepository
import com.sagrd.tasktally.domain.usecases.gema.CanjearRecompensaUseCase
import com.sagrd.tasktally.domain.usecases.gema.CompletarTareaUseCase
import com.sagrd.tasktally.domain.usecases.mentor.GuardarTareaUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglasDeNegocioTest {
    private val gemaRepository = mockk<GemaRepository>()
    private val mentorRepository = mockk<MentorRepository>()

    @Test
    fun `canjear sin saldo no llega al repositorio`() = runTest {
        val helado = RecompensaGema("r", "Helado", precio = 30)

        val result = CanjearRecompensaUseCase(gemaRepository)("z", "g", helado, saldo = 29)

        assertTrue(result is Resource.Error)
        coVerify(exactly = 0) { gemaRepository.canjearRecompensa(any(), any(), any()) }
    }

    @Test
    fun `no se completa dos veces ni la tarea tomada por otra Gema`() = runTest {
        val completar = CompletarTareaUseCase(gemaRepository)
        val base = TareaGema(tareaId = "t", titulo = "Cama", puntos = 10)

        assertTrue(completar("z", "g", base.copy(estado = EstadoEjecucion.COMPLETADA)) is Resource.Error)
        assertTrue(completar("z", "g", base.copy(tomadaPor = "Luis")) is Resource.Error)
        coVerify(exactly = 0) { gemaRepository.completarTarea(any(), any(), any()) }
    }

    @Test
    fun `guardar tarea valida y descarta dias si no aplica`() = runTest {
        val guardar = GuardarTareaUseCase(mentorRepository)
        val guardada = slot<TareaMentor>()
        coEvery { mentorRepository.saveTarea("z", capture(guardada)) } returns Resource.Success(Unit)

        assertTrue(guardar("z", TareaMentor(titulo = " ", puntos = 1)) is Resource.Error)
        assertTrue(
            guardar("z", TareaMentor(titulo = "a", puntos = 1, periodicidad = PeriodicidadTarea.DIAS_SEMANA))
                is Resource.Error
        )
        guardar("z", TareaMentor(titulo = " Cama ", puntos = 5, diasSemana = listOf(1)))

        assertEquals("Cama", guardada.captured.titulo)
        assertEquals(emptyList<Int>(), guardada.captured.diasSemana)
    }
}
