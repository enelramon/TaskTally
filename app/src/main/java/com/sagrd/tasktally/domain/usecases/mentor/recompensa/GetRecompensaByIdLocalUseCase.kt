package com.sagrd.tasktally.domain.usecases.mentor.recompensa

import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.repository.MentorRepository
import javax.inject.Inject

class GetRecompensaByIdLocalUseCase @Inject constructor(
    private val repo: MentorRepository
) {
    suspend operator fun invoke(id: String): RecompensaMentor? = repo.getRecompensaById(id)
}