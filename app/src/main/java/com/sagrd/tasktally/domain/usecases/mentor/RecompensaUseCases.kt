package com.sagrd.tasktally.domain.usecases.mentor

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.repository.MentorRepository
import javax.inject.Inject

class ObserveRecompensasUseCase @Inject constructor(private val repository: MentorRepository) {
    operator fun invoke(zonaId: String) = repository.observeRecompensas(zonaId)
}

class GetRecompensaUseCase @Inject constructor(private val repository: MentorRepository) {
    suspend operator fun invoke(zonaId: String, recompensaId: String) =
        repository.getRecompensa(zonaId, recompensaId)
}

class GuardarRecompensaUseCase @Inject constructor(private val repository: MentorRepository) {
    suspend operator fun invoke(zonaId: String, recompensa: RecompensaMentor): Resource<Unit> {
        val titulo = recompensa.titulo.trim()
        return when {
            titulo.isEmpty() || titulo.length > 100 -> Resource.Error("El título debe tener entre 1 y 100 caracteres.")
            recompensa.descripcion.length > 500 -> Resource.Error("La descripción admite hasta 500 caracteres.")
            recompensa.precio !in 1..100_000 -> Resource.Error("El precio debe estar entre 1 y 100000.")
            else -> repository.saveRecompensa(
                zonaId,
                recompensa.copy(titulo = titulo, descripcion = recompensa.descripcion.trim())
            )
        }
    }
}

class EliminarRecompensaUseCase @Inject constructor(private val repository: MentorRepository) {
    suspend operator fun invoke(zonaId: String, recompensaId: String) =
        repository.deleteRecompensa(zonaId, recompensaId)
}
