package com.sagrd.tasktally.domain.usecases.mentor.tarea

import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.repository.MentorRepository
import javax.inject.Inject

class CreateTareaMentorLocalUseCase @Inject constructor(
    private val repo: MentorRepository
) {
    suspend operator fun invoke(tarea: TareaMentor) {
        require(tarea.titulo.isNotBlank()) { "El título de la tarea es requerido" }
        require(tarea.puntos > 0) { "Los puntos de la tarea deben ser mayores a cero" }
        repo.createTareaLocal(tarea)
    }
}
