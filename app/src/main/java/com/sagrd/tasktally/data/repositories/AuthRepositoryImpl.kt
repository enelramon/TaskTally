package com.sagrd.tasktally.data.repositories

import com.sagrd.tasktally.data.local.preferences.AuthPreferencesManager
import com.sagrd.tasktally.data.remote.ApiException
import com.sagrd.tasktally.data.remote.AuthRemoteDataSource
import com.sagrd.tasktally.data.remote.DTOs.auth.AssignRoleRequest
import com.sagrd.tasktally.data.remote.DTOs.auth.LoginRequest
import com.sagrd.tasktally.data.remote.DTOs.auth.LogoutRequest
import com.sagrd.tasktally.data.remote.DTOs.auth.RefreshTokenRequest
import com.sagrd.tasktally.data.remote.DTOs.auth.RefreshTokenResponse
import com.sagrd.tasktally.data.remote.DTOs.auth.RegisterRequest
import com.sagrd.tasktally.data.remote.DTOs.auth.UserInfo
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.LoginResult
import com.sagrd.tasktally.domain.models.RegisterResult
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val remoteDataSource: AuthRemoteDataSource,
    private val authPreferencesManager: AuthPreferencesManager
) : AuthRepository {

    override suspend fun login(username: String, password: String): Resource<LoginResult> {
        return remoteDataSource.login(LoginRequest(username, password)).fold(
            onSuccess = { loginResponse ->
                if (loginResponse.success && loginResponse.token != null && loginResponse.user != null) {
                    try {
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
                                userId = loginResponse.user.userId.toString(),
                                username = loginResponse.user.userName,
                                role = loginResponse.user.role
                            )
                        )
                    } catch (e: Exception) {
                        Resource.Error("Unexpected error: ${e.message}")
                    }
                } else {
                    Resource.Error(loginResponse.message ?: "Login failed")
                }
            },
            onFailure = { error -> mapAuthError(error) }
        )
    }

    override suspend fun register(
        username: String,
        password: String,
        email: String?,
        role: String
    ): Resource<RegisterResult> {
        return remoteDataSource.register(RegisterRequest(username, password, email, role)).fold(
            onSuccess = { registerResponse ->
                if (registerResponse.success) {
                    Resource.Success(
                        RegisterResult(
                            message = registerResponse.message,
                            userId = registerResponse.userId?.toString(),
                            role = registerResponse.role,
                            zoneId = registerResponse.zoneId?.toString(),
                            zoneName = registerResponse.zoneName,
                            joinCode = registerResponse.joinCode
                        )
                    )
                } else {
                    Resource.Error(registerResponse.message ?: "Registration failed")
                }
            },
            onFailure = { error -> mapAuthError(error) }
        )
    }

    suspend fun refreshToken(): Resource<RefreshTokenResponse> {
        val refreshToken = try {
            authPreferencesManager.refreshToken.first()
        } catch (e: Exception) {
            return Resource.Error("Unexpected error: ${e.message}")
        }
        if (refreshToken.isNullOrEmpty()) {
            return Resource.Error("No refresh token available")
        }

        return remoteDataSource.refreshToken(RefreshTokenRequest(refreshToken)).fold(
            onSuccess = { refreshResponse ->
                if (refreshResponse.success && refreshResponse.token != null) {
                    try {
                        authPreferencesManager.updateTokens(
                            accessToken = refreshResponse.token,
                            refreshToken = refreshResponse.refreshToken ?: refreshToken,
                            expiresAt = refreshResponse.expiresAt
                        )
                        Resource.Success(refreshResponse)
                    } catch (e: Exception) {
                        Resource.Error("Unexpected error: ${e.message}")
                    }
                } else {
                    Resource.Error("Token refresh failed")
                }
            },
            onFailure = { error -> mapAuthError(error) }
        )
    }

    override suspend fun logout(): Resource<Unit> {
        return try {
            val refreshToken = authPreferencesManager.refreshToken.first()
            if (!refreshToken.isNullOrEmpty()) {
                remoteDataSource.logout(LogoutRequest(refreshToken))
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
                userId = userBasic.first?.toString(),
                username = userBasic.second,
                email = userBasic.third,
                role = userRole[0] as String?,
                mentorId = (userRole[1] as Int?)?.toString(),
                gemaId = (userRole[2] as Int?)?.toString(),
                zoneId = (userRole[3] as Int?)?.toString(),
                puntosTotales = null,
                puntosDisponibles = puntos[0] as Int?,
                puntosGastados = puntos[1] as Int?
            )
        }
    }

    suspend fun getCurrentUserFromApi(): Resource<UserInfo> {
        return remoteDataSource.getCurrentUser().fold(
            onSuccess = { Resource.Success(it) },
            onFailure = { error ->
                when (error) {
                    is ApiException.NetworkError -> Resource.Error(
                        error.message ?: "No se pudo conectar con el servidor. Verifica tu conexión."
                    )
                    is ApiException.HttpError -> Resource.Error("No se pudo obtener el perfil: ${error.httpMessage}")
                    is ApiException.EmptyBody -> Resource.Error(error.message ?: "Respuesta vacía del servidor.")
                    else -> Resource.Error("Error inesperado: ${error.message ?: "intenta de nuevo"}")
                }
            }
        )
    }

    suspend fun assignRole(userId: Int, role: String): Resource<Unit> {
        return remoteDataSource.assignRole(AssignRoleRequest(userId, role)).fold(
            onSuccess = { Resource.Success(Unit) },
            onFailure = { error ->
                when (error) {
                    is ApiException.NetworkError -> Resource.Error(
                        error.message ?: "No se pudo conectar con el servidor. Verifica tu conexión."
                    )
                    is ApiException.HttpError -> Resource.Error("No se pudo asignar el rol: ${error.httpMessage}")
                    else -> Resource.Error("Error inesperado: ${error.message ?: "intenta de nuevo"}")
                }
            }
        )
    }

    private fun <T> mapAuthError(error: Throwable): Resource<T> = when (error) {
        is ApiException.NetworkError -> Resource.Error(
            error.message ?: "No se pudo conectar con el servidor. Verifica tu conexión."
        )
        is ApiException.HttpError -> Resource.Error(
            when (error.code) {
                401 -> "Usuario o contraseña incorrectos."
                403 -> "No tienes permiso para realizar esta acción."
                404 -> "Servicio no disponible. Intenta más tarde."
                in 500..599 -> "Error del servidor. Intenta más tarde."
                else -> "Error de conexión (${error.code}): ${error.httpMessage}"
            }
        )
        is ApiException.EmptyBody -> Resource.Error(error.message ?: "Respuesta vacía del servidor.")
        else -> Resource.Error("Error inesperado: ${error.message ?: "intenta de nuevo"}")
    }
}
