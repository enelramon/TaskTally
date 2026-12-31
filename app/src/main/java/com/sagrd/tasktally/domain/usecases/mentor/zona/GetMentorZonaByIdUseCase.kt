package com.sagrd.tasktally.domain.usecases.mentor.zona

import com.sagrd.tasktally.domain.repository.MentorRepository
import javax.inject.Inject

class GetMentorZonaByIdUseCase @Inject constructor(
    private val repo: MentorRepository
) {
    suspend operator fun invoke(mentorId: Int, zoneId: Int) = repo.getZoneInfo(mentorId, zoneId)
}