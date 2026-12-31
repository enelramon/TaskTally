package com.sagrd.tasktally.domain.repository

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.LoginResult
import com.sagrd.tasktally.domain.models.RegisterResult
import com.sagrd.tasktally.domain.models.UserData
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
