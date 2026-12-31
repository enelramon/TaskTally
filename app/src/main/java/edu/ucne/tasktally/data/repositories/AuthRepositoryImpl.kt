package edu.ucne.tasktally.data.repositories

import edu.ucne.tasktally.data.local.preferences.AuthPreferencesManager
import edu.ucne.tasktally.data.remote.AuthApi
import edu.ucne.tasktally.data.remote.DTOs.auth.AssignRoleRequest
import edu.ucne.tasktally.data.remote.DTOs.auth.LoginRequest
import edu.ucne.tasktally.data.remote.DTOs.auth.LogoutRequest
import edu.ucne.tasktally.data.remote.DTOs.auth.RefreshTokenRequest
import edu.ucne.tasktally.data.remote.DTOs.auth.RefreshTokenResponse
import edu.ucne.tasktally.data.remote.DTOs.auth.RegisterRequest
import edu.ucne.tasktally.data.remote.DTOs.auth.UserInfo
import edu.ucne.tasktally.domain.common.Resource
import edu.ucne.tasktally.domain.models.LoginResult
import edu.ucne.tasktally.domain.models.RegisterResult
import edu.ucne.tasktally.domain.models.UserData
import edu.ucne.tasktally.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val authApi: AuthApi,
    private val authPreferencesManager: AuthPreferencesManager
) : AuthRepository {

    override suspend fun login(username: String, password: String): Resource<LoginResult> {
        return try {
            val response = authApi.login(LoginRequest(username, password))
            val loginResponse = response.body()
            if (response.isSuccessful && loginResponse != null) {
                if (loginResponse.success && loginResponse.token != null && loginResponse.user != null) {
                    authPreferencesManager.saveAuthData(
                        accessToken = loginResponse.token,
                        refreshToken = loginResponse.refreshToken ?: "",
                        userId = loginResponse.user.userId,
                        username = loginResponse.user.userName,
                        email = loginResponse.user.email,
                        expiresAt = loginResponse.expiresAt,
                        role = loginResponse.user.role,
                        mentorId = loginResponse.user.mentorId,
                        gemaId = loginResponse.user.gemaId,
                        zoneId = loginResponse.user.zoneId,
                        puntosDisponibles = loginResponse.user.puntosDisponibles,
                        puntosGastados = loginResponse.user.puntosGastados
                    )
                    Resource.Success(
                        LoginResult(
                            message = loginResponse.message,
                            userId = loginResponse.user.userId,
                            username = loginResponse.user.userName,
                            role = loginResponse.user.role
                        )
                    )
                } else {
                    Resource.Error(loginResponse.message ?: "Login failed")
                }
            } else {
                Resource.Error("Network error: ${response.message()}")
            }
        } catch (e: Exception) {
            Resource.Error("Unexpected error: ${e.message}")
        }
    }

    override suspend fun register(
        username: String,
        password: String,
        email: String?,
        role: String
    ): Resource<RegisterResult> {
        return try {
            val response = authApi.register(RegisterRequest(username, password, email, role))
            val registerResponse = response.body()
            if (response.isSuccessful && registerResponse != null) {
                if (registerResponse.success) {
                    Resource.Success(
                        RegisterResult(
                            message = registerResponse.message,
                            userId = registerResponse.userId,
                            role = registerResponse.role,
                            zoneId = registerResponse.zoneId,
                            zoneName = registerResponse.zoneName,
                            joinCode = registerResponse.joinCode
                        )
                    )
                } else {
                    Resource.Error(registerResponse.message ?: "Registration failed")
                }
            } else {
                Resource.Error("Network error: ${response.message()}")
            }
        } catch (e: Exception) {
            Resource.Error("Unexpected error: ${e.message}")
        }
    }

    suspend fun refreshToken(): Resource<RefreshTokenResponse> {
        return try {
            val refreshToken = authPreferencesManager.refreshToken.first()
            if (refreshToken.isNullOrEmpty()) {
                return Resource.Error("No refresh token available")
            }

            val response = authApi.refreshToken(RefreshTokenRequest(refreshToken))
            val refreshResponse = response.body()
            if (response.isSuccessful && refreshResponse != null) {
                if (refreshResponse.success && refreshResponse.token != null) {
                    authPreferencesManager.updateTokens(
                        accessToken = refreshResponse.token,
                        refreshToken = refreshResponse.refreshToken ?: refreshToken,
                        expiresAt = refreshResponse.expiresAt
                    )
                    Resource.Success(refreshResponse)
                } else {
                    Resource.Error("Token refresh failed")
                }
            } else {
                Resource.Error("Network error: ${response.message()}")
            }
        } catch (e: Exception) {
            Resource.Error("Unexpected error: ${e.message}")
        }
    }

    override suspend fun logout(): Resource<Unit> {
        return try {
            val refreshToken = authPreferencesManager.refreshToken.first()
            if (!refreshToken.isNullOrEmpty()) {
                authApi.logout(LogoutRequest(refreshToken))
            }

            authPreferencesManager.clearAuthData()
            Resource.Success(Unit)
        } catch (e: Exception) {
            authPreferencesManager.clearAuthData()
            Resource.Success(Unit)
        }
    }

    override fun isLoggedIn(): Flow<Boolean> = authPreferencesManager.isLoggedIn

    override fun getAccessToken(): Flow<String?> = authPreferencesManager.accessToken

    override fun getCurrentUser(): Flow<UserData> {
        return combine(
            combine(
                authPreferencesManager.userId,
                authPreferencesManager.username,
                authPreferencesManager.email
            ) { userId, username, email -> Triple(userId, username, email) },
            combine(
                authPreferencesManager.role,
                authPreferencesManager.mentorId,
                authPreferencesManager.gemaId,
                authPreferencesManager.zoneId
            ) { role, mentorId, gemaId, zoneId ->
                listOf(role, mentorId, gemaId, zoneId)
            },
            combine(
                authPreferencesManager.puntosDisponibles,
                authPreferencesManager.puntosGastados
            ) { puntosDisponibles, puntosGastados ->
                listOf(puntosDisponibles, puntosGastados)
            }
        ) { userBasic, userRole, puntos ->
            UserData(
                userId = userBasic.first,
                username = userBasic.second,
                email = userBasic.third,
                role = userRole[0] as String?,
                mentorId = userRole[1] as Int?,
                gemaId = userRole[2] as Int?,
                zoneId = userRole[3] as Int?,
                puntosTotales = null,
                puntosDisponibles = puntos[0] as Int?,
                puntosGastados = puntos[1] as Int?
            )
        }
    }

    suspend fun getCurrentUserFromApi(): Resource<UserInfo> {
        return try {
            val response = authApi.getCurrentUser()
            val userInfo = response.body()
            if (response.isSuccessful && userInfo != null) {
                Resource.Success(userInfo)
            } else {
                Resource.Error("Failed to get user info: ${response.message()}")
            }
        } catch (e: Exception) {
            Resource.Error("Unexpected error: ${e.message}")
        }
    }

    suspend fun assignRole(userId: Int, role: String): Resource<Unit> {
        return try {
            val response = authApi.assignRole(AssignRoleRequest(userId, role))
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error("Failed to assign role: ${response.message()}")
            }
        } catch (e: Exception) {
            Resource.Error("Unexpected error: ${e.message}")
        }
    }
}
