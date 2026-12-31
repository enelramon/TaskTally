package com.sagrd.tasktally.domain.usecases.mentor

import com.sagrd.tasktally.domain.repository.MentorRepository
import javax.inject.Inject

class ObserveRechazoMentorUseCase @Inject constructor(private val repository: MentorRepository) {
    operator fun invoke() = repository.rechazo
    fun atendido() = repository.rechazoAtendido()
}
