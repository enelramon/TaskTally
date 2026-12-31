package com.sagrd.tasktally.domain.repository

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.LoginResult
import com.sagrd.tasktally.domain.models.UserData
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun signInWithGoogle(idToken: String): Resource<LoginResult>
    suspend fun logout(): Resource<Unit>
    fun isLoggedIn(): Flow<Boolean>
    fun getCurrentUser(): Flow<UserData>
}
