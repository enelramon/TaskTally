package edu.ucne.tasktally.data.remote

import edu.ucne.tasktally.data.remote.DTOs.auth.AssignRoleRequest
import edu.ucne.tasktally.data.remote.DTOs.auth.LoginRequest
import edu.ucne.tasktally.data.remote.DTOs.auth.LoginResponse
import edu.ucne.tasktally.data.remote.DTOs.auth.LogoutRequest
import edu.ucne.tasktally.data.remote.DTOs.auth.RefreshTokenRequest
import edu.ucne.tasktally.data.remote.DTOs.auth.RefreshTokenResponse
import edu.ucne.tasktally.data.remote.DTOs.auth.RegisterRequest
import edu.ucne.tasktally.data.remote.DTOs.auth.RegisterResponse
import edu.ucne.tasktally.data.remote.DTOs.auth.UserInfo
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
