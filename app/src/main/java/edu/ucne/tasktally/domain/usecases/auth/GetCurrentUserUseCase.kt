package edu.ucne.tasktally.domain.usecases.auth

import edu.ucne.tasktally.domain.models.UserData
import edu.ucne.tasktally.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetCurrentUserUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    operator fun invoke(): Flow<UserData> = authRepository.getCurrentUser()
}
