package com.sagrd.tasktally.domain.usecases.mentor

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.PeriodicidadTarea
import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.repository.MentorRepository
import javax.inject.Inject

class ObserveTareasUseCase @Inject constructor(private val repository: MentorRepository) {
    operator fun invoke(zonaId: String) = repository.observeTareas(zonaId)
}

class GetTareaUseCase @Inject constructor(private val repository: MentorRepository) {
    suspend operator fun invoke(zonaId: String, tareaId: String) = repository.getTarea(zonaId, tareaId)
}

class GuardarTareaUseCase @Inject constructor(private val repository: MentorRepository) {
    suspend operator fun invoke(zonaId: String, tarea: TareaMentor): Resource<Unit> {
        val titulo = tarea.titulo.trim()
        return when {
            titulo.isEmpty() || titulo.length > 100 -> Resource.Error("El título debe tener entre 1 y 100 caracteres.")
            tarea.descripcion.length > 500 -> Resource.Error("La descripción admite hasta 500 caracteres.")
            tarea.puntos !in 1..10_000 -> Resource.Error("Los puntos deben estar entre 1 y 10000.")
            tarea.periodicidad == PeriodicidadTarea.DIAS_SEMANA && tarea.diasSemana.isEmpty() ->
                Resource.Error("Elige al menos un día de la semana.")
            else -> repository.saveTarea(
                zonaId,
                tarea.copy(
                    titulo = titulo,
                    descripcion = tarea.descripcion.trim(),
                    diasSemana = if (tarea.periodicidad == PeriodicidadTarea.DIAS_SEMANA) {
                        tarea.diasSemana.filter { it in 1..7 }.distinct().sorted()
                    } else {
                        emptyList()
                    }
                )
            )
        }
    }
}

class EliminarTareaUseCase @Inject constructor(private val repository: MentorRepository) {
    suspend operator fun invoke(zonaId: String, tareaId: String) = repository.deleteTarea(zonaId, tareaId)
}
