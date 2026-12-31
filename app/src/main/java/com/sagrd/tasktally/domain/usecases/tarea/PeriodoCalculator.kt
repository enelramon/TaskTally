package com.sagrd.tasktally.domain.usecases.tarea

import com.sagrd.tasktally.domain.models.AlcanceTarea
import com.sagrd.tasktally.domain.models.PeriodicidadTarea
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Calcula en qué periodo cae una tarea; lógica pura sin Android ni Firebase. */
object PeriodoCalculator {

    fun periodo(periodicidad: PeriodicidadTarea, fecha: LocalDate): Long = when (periodicidad) {
        PeriodicidadTarea.DIARIA, PeriodicidadTarea.DIAS_SEMANA -> fecha.toEpochDay()
        PeriodicidadTarea.SEMANAL ->
            fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        PeriodicidadTarea.MENSUAL -> fecha.withDayOfMonth(1).toEpochDay()
        PeriodicidadTarea.UNA_VEZ -> 0L
    }

    fun aplica(periodicidad: PeriodicidadTarea, diasSemana: List<Int>, fecha: LocalDate): Boolean =
        periodicidad != PeriodicidadTarea.DIAS_SEMANA || fecha.dayOfWeek.value in diasSemana

    /** Valores de `periodo` que pueden estar vigentes en `fecha`. */
    fun periodosVigentes(fecha: LocalDate): List<Long> =
        PeriodicidadTarea.entries.map { periodo(it, fecha) }.distinct()

    fun ejecucionId(alcance: AlcanceTarea, tareaId: String, periodo: Long, gemaId: String): String =
        when (alcance) {
            AlcanceTarea.CADA_GEMA -> "${tareaId}_${periodo}_$gemaId"
            AlcanceTarea.COMPARTIDA -> "${tareaId}_$periodo"
        }
}
