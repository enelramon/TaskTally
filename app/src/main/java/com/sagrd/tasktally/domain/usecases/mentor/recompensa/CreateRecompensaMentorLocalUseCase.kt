package com.sagrd.tasktally.domain.usecases.mentor.recompensa

import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.repository.MentorRepository
import javax.inject.Inject

class CreateRecompensaMentorLocalUseCase @Inject constructor(
    private val repo: MentorRepository
) {
    suspend operator fun invoke(recompensa: RecompensaMentor) {
        require(recompensa.titulo.isNotBlank()) { "El título de la recompensa es requerido" }
        require(recompensa.precio > 0) { "El precio de la recompensa debe ser mayor a cero" }
        repo.createRecompensaLocal(recompensa)
    }
}
