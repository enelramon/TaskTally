package com.sagrd.tasktally.domain.usecases.mentor.tarea

import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.repository.MentorRepository
import javax.inject.Inject

class DeleteTareaMentorUseCase @Inject constructor(
    private val repo: MentorRepository
) {
    suspend operator fun invoke(tarea: TareaMentor) =
        repo.deleteTareaLocal(tarea)
}