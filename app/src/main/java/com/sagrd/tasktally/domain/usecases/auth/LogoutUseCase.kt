package com.sagrd.tasktally.domain.usecases.auth

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.repository.AuthRepository
import javax.inject.Inject

class LogoutUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(): Resource<Unit> = authRepository.logout()
}
