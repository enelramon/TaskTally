package com.sagrd.tasktally.domain.usecases.gema

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.EstadoEjecucion
import com.sagrd.tasktally.domain.models.TareaGema
import com.sagrd.tasktally.domain.repository.GemaRepository
import javax.inject.Inject

class CompletarTareaUseCase @Inject constructor(private val repository: GemaRepository) {
    suspend operator fun invoke(zonaId: String, gemaId: String, tarea: TareaGema): Resource<Unit> {
        if (tarea.tomadaPor != null) return Resource.Error("${tarea.tomadaPor} ya tomó esta tarea.")
        if (tarea.estado == EstadoEjecucion.COMPLETADA) return Resource.Error("La tarea ya está completada.")
        return repository.completarTarea(zonaId, gemaId, tarea)
    }
}
