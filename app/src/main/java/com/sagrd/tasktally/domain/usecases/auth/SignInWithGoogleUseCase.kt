package com.sagrd.tasktally.domain.usecases.auth

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.LoginResult
import com.sagrd.tasktally.domain.repository.AuthRepository
import javax.inject.Inject

class SignInWithGoogleUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(idToken: String): Resource<LoginResult> {
        if (idToken.isBlank()) {
            return Resource.Error("Token de Google inválido.")
        }
        return authRepository.signInWithGoogle(idToken.trim())
    }
}
