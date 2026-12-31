package com.sagrd.tasktally.domain

import com.sagrd.tasktally.domain.models.AlcanceTarea
import com.sagrd.tasktally.domain.models.Ejecucion
import com.sagrd.tasktally.domain.models.EstadoEjecucion
import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.usecases.tarea.ConstruirTareasDelDia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ConstruirTareasDelDiaTest {
    private val hoy = LocalDate.parse("2025-03-10")
    private val periodo = hoy.toEpochDay()
    private val propia = TareaMentor(tareaId = "cama", titulo = "Cama", puntos = 10)
    private val compartida = TareaMentor(
        tareaId = "basura", titulo = "Basura", puntos = 20, alcance = AlcanceTarea.COMPARTIDA
    )

    private fun construir(vararg ejecuciones: Ejecucion) = ConstruirTareasDelDia(
        tareas = listOf(propia, compartida),
        ejecuciones = ejecuciones.toList(),
        nombresGemas = mapOf("luis" to "Luis"),
        gemaId = "ana",
        fecha = hoy
    ).associateBy { it.tareaId }

    @Test
    fun `la ejecucion de otra Gema no afecta una tarea de cada una`() {
        val tareas = construir(
            Ejecucion("cama_${periodo}_luis", "cama", periodo, "luis", EstadoEjecucion.COMPLETADA)
        )

        assertEquals(EstadoEjecucion.PENDIENTE, tareas.getValue("cama").estado)
        assertNull(tareas.getValue("cama").tomadaPor)
    }

    @Test
    fun `una compartida tomada por otra Gema muestra quien la tiene`() {
        val tareas = construir(
            Ejecucion("basura_$periodo", "basura", periodo, "luis", EstadoEjecucion.EN_PROGRESO)
        )

        assertEquals("Luis", tareas.getValue("basura").tomadaPor)
        assertEquals(EstadoEjecucion.EN_PROGRESO, tareas.getValue("basura").estado)
    }

    @Test
    fun `la ejecucion de un periodo anterior no cuenta hoy`() {
        val ayer = periodo - 1
        val tareas = construir(
            Ejecucion("cama_${ayer}_ana", "cama", ayer, "ana", EstadoEjecucion.COMPLETADA)
        )

        assertEquals(EstadoEjecucion.PENDIENTE, tareas.getValue("cama").estado)
    }
}
