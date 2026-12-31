package com.sagrd.tasktally.domain.usecases.mentor.tarea

import com.sagrd.tasktally.domain.repository.MentorRepository
import javax.inject.Inject

class ObserveTareasByMentorIdLocalUseCase @Inject constructor(
    private val repo: MentorRepository
)  {
    operator fun invoke(mentorId: Int) = repo.observeTareas()
}

