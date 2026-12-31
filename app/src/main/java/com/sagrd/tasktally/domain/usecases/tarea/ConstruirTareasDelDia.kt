package com.sagrd.tasktally.domain.usecases.tarea

import com.sagrd.tasktally.domain.models.Ejecucion
import com.sagrd.tasktally.domain.models.EstadoEjecucion
import com.sagrd.tasktally.domain.models.TareaGema
import com.sagrd.tasktally.domain.models.TareaMentor
import java.time.LocalDate

/** Cruza las definiciones de tareas con las ejecuciones para saber qué ve una Gema hoy. */
object ConstruirTareasDelDia {

    operator fun invoke(
        tareas: List<TareaMentor>,
        ejecuciones: List<Ejecucion>,
        nombresGemas: Map<String, String>,
        gemaId: String,
        fecha: LocalDate
    ): List<TareaGema> {
        val porId = ejecuciones.associateBy { it.ejecucionId }
        return tareas
            .filter { it.activa && PeriodoCalculator.aplica(it.periodicidad, it.diasSemana, fecha) }
            .map { tarea ->
                val periodo = PeriodoCalculator.periodo(tarea.periodicidad, fecha)
                val ejecucion = porId[
                    PeriodoCalculator.ejecucionId(tarea.alcance, tarea.tareaId, periodo, gemaId)
                ]
                TareaGema(
                    tareaId = tarea.tareaId,
                    titulo = tarea.titulo,
                    descripcion = tarea.descripcion,
                    puntos = tarea.puntos,
                    estado = ejecucion?.estado ?: EstadoEjecucion.PENDIENTE,
                    alcance = tarea.alcance,
                    periodo = periodo,
                    nombreImgVector = tarea.nombreImgVector,
                    tomadaPor = ejecucion?.takeIf { it.gemaId != gemaId }
                        ?.let { nombresGemas[it.gemaId] ?: "otra Gema" }
                )
            }
            .sortedWith(compareBy({ it.estado == EstadoEjecucion.COMPLETADA }, { it.titulo.lowercase() }))
    }
}
