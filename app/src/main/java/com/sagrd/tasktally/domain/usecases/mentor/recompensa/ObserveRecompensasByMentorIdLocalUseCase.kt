package com.sagrd.tasktally.domain.usecases.mentor.recompensa

import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.repository.MentorRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveRecompensasByMentorIdLocalUseCase @Inject constructor(
    private val repo: MentorRepository
) {
    operator fun invoke(mentorId: Int): Flow<List<RecompensaMentor>> = repo.observeRecompensas()
}