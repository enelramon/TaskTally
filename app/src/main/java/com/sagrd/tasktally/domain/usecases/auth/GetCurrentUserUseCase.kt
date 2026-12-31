package com.sagrd.tasktally.domain.usecases.auth

import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetCurrentUserUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    operator fun invoke(): Flow<UserData> = authRepository.getCurrentUser()
}
