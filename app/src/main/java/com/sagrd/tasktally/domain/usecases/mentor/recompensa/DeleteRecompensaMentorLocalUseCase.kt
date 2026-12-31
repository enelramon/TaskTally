package com.sagrd.tasktally.domain.usecases.mentor.recompensa

import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.repository.MentorRepository
import javax.inject.Inject

class DeleteRecompensaMentorLocalUseCase @Inject constructor(
    private val repo: MentorRepository
) {
    suspend operator fun invoke(recompensa: RecompensaMentor) =
        repo.deleteRecompensaLocal(recompensa)
}


