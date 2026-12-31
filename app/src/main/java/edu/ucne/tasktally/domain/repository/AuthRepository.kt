package edu.ucne.tasktally.domain.repository

import edu.ucne.tasktally.domain.common.Resource
import edu.ucne.tasktally.domain.models.LoginResult
import edu.ucne.tasktally.domain.models.RegisterResult
import edu.ucne.tasktally.domain.models.UserData
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun login(username: String, password: String): Resource<LoginResult>
    suspend fun register(
        username: String,
        password: String,
        email: String?,
        role: String
    ): Resource<RegisterResult>

    suspend fun logout(): Resource<Unit>
    fun isLoggedIn(): Flow<Boolean>
    fun getAccessToken(): Flow<String?>
    fun getCurrentUser(): Flow<UserData>
}
