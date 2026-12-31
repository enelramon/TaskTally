package com.sagrd.tasktally.data.remote

import com.sagrd.tasktally.data.remote.DTOs.auth.AssignRoleRequest
import com.sagrd.tasktally.data.remote.DTOs.auth.LoginRequest
import com.sagrd.tasktally.data.remote.DTOs.auth.LoginResponse
import com.sagrd.tasktally.data.remote.DTOs.auth.LogoutRequest
import com.sagrd.tasktally.data.remote.DTOs.auth.RefreshTokenRequest
import com.sagrd.tasktally.data.remote.DTOs.auth.RefreshTokenResponse
import com.sagrd.tasktally.data.remote.DTOs.auth.RegisterRequest
import com.sagrd.tasktally.data.remote.DTOs.auth.RegisterResponse
import com.sagrd.tasktally.data.remote.DTOs.auth.UserInfo
import javax.inject.Inject

class AuthRemoteDataSource @Inject constructor(
    private val authApi: AuthApi
) {
    suspend fun login(request: LoginRequest): Result<LoginResponse> =
        safeApiCall("auth.login") { authApi.login(request) }

    suspend fun register(request: RegisterRequest): Result<RegisterResponse> =
        safeApiCall("auth.register") { authApi.register(request) }

    suspend fun refreshToken(request: RefreshTokenRequest): Result<RefreshTokenResponse> =
        safeApiCall("auth.refreshToken") { authApi.refreshToken(request) }

    suspend fun logout(request: LogoutRequest): Result<Unit> =
        safeUnitApiCall("auth.logout") { authApi.logout(request) }

    suspend fun getCurrentUser(): Result<UserInfo> =
        safeApiCall("auth.getCurrentUser") { authApi.getCurrentUser() }

    suspend fun assignRole(request: AssignRoleRequest): Result<Unit> =
        safeUnitApiCall("auth.assignRole") { authApi.assignRole(request) }
}
