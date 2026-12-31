package com.sagrd.tasktally.domain.usecases.auth

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RegisterResult
import com.sagrd.tasktally.domain.repository.AuthRepository
import javax.inject.Inject

class RegisterUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    private companion object {
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }

    suspend operator fun invoke(
        username: String,
        password: String,
        confirmPassword: String,
        email: String?,
        role: String
    ): Resource<RegisterResult> {
        if (username.isBlank()) {
            return Resource.Error("Username cannot be empty")
        }

        if (username.length < 3) {
            return Resource.Error("Username must be at least 3 characters long")
        }

        if (password.isBlank()) {
            return Resource.Error("Password cannot be empty")
        }

        if (password.length < 6) {
            return Resource.Error("Password must be at least 6 characters long")
        }

        if (password != confirmPassword) {
            return Resource.Error("Passwords do not match")
        }

        if (!email.isNullOrBlank() && !isValidEmail(email.trim())) {
            return Resource.Error("Invalid email format")
        }

        if (role.isBlank()) {
            return Resource.Error("Role is required")
        }

        if (role.lowercase() != "mentor" && role.lowercase() != "gema") {
            return Resource.Error("Role must be 'mentor' or 'gema'")
        }

        return authRepository.register(username.trim(), password, email?.trim(), role.lowercase())
    }

    private fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email)
}
