package edu.ucne.tasktally.domain.usecases.auth

import edu.ucne.tasktally.domain.common.Resource
import edu.ucne.tasktally.domain.repository.AuthRepository
import javax.inject.Inject

class LogoutUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(): Resource<Unit> = authRepository.logout()
}
