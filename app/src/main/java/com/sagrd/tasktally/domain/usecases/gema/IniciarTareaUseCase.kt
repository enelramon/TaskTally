package com.sagrd.tasktally.domain.usecases.gema

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.EstadoEjecucion
import com.sagrd.tasktally.domain.models.TareaGema
import com.sagrd.tasktally.domain.repository.GemaRepository
import javax.inject.Inject

class IniciarTareaUseCase @Inject constructor(private val repository: GemaRepository) {
    suspend operator fun invoke(zonaId: String, gemaId: String, tarea: TareaGema): Resource<Unit> {
        if (tarea.tomadaPor != null) return Resource.Error("${tarea.tomadaPor} ya tomó esta tarea.")
        if (tarea.estado != EstadoEjecucion.PENDIENTE) return Resource.Error("La tarea ya fue iniciada.")
        return repository.iniciarTarea(zonaId, gemaId, tarea)
    }
}
