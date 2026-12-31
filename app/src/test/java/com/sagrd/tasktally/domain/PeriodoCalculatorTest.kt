package com.sagrd.tasktally.domain

import com.sagrd.tasktally.domain.models.AlcanceTarea
import com.sagrd.tasktally.domain.models.PeriodicidadTarea
import com.sagrd.tasktally.domain.usecases.tarea.PeriodoCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodoCalculatorTest {
    private fun dia(iso: String) = LocalDate.parse(iso)

    @Test
    fun `semanal usa el lunes, incluso en domingo y cruzando de anio`() {
        val lunes = dia("2024-12-30").toEpochDay()
        assertEquals(lunes, PeriodoCalculator.periodo(PeriodicidadTarea.SEMANAL, dia("2024-12-30")))
        assertEquals(lunes, PeriodoCalculator.periodo(PeriodicidadTarea.SEMANAL, dia("2025-01-05")))
    }

    @Test
    fun `mensual usa el dia 1 en anio bisiesto`() {
        assertEquals(
            dia("2024-02-01").toEpochDay(),
            PeriodoCalculator.periodo(PeriodicidadTarea.MENSUAL, dia("2024-02-29"))
        )
    }

    @Test
    fun `diaria usa el dia y una vez usa cero`() {
        assertEquals(dia("2025-03-10").toEpochDay(), PeriodoCalculator.periodo(PeriodicidadTarea.DIARIA, dia("2025-03-10")))
        assertEquals(0L, PeriodoCalculator.periodo(PeriodicidadTarea.UNA_VEZ, dia("2025-03-10")))
    }

    @Test
    fun `dias de semana solo aplica en los dias elegidos`() {
        val lunes = dia("2025-03-10")
        assertTrue(PeriodoCalculator.aplica(PeriodicidadTarea.DIAS_SEMANA, listOf(1), lunes))
        assertFalse(PeriodoCalculator.aplica(PeriodicidadTarea.DIAS_SEMANA, listOf(2), lunes))
        assertTrue(PeriodoCalculator.aplica(PeriodicidadTarea.DIARIA, emptyList(), lunes))
    }

    @Test
    fun `el id de ejecucion depende del alcance`() {
        assertEquals("t_5_g", PeriodoCalculator.ejecucionId(AlcanceTarea.CADA_GEMA, "t", 5, "g"))
        assertEquals("t_5", PeriodoCalculator.ejecucionId(AlcanceTarea.COMPARTIDA, "t", 5, "g"))
    }
}
