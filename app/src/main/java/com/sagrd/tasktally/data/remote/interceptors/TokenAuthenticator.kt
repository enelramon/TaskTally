package com.sagrd.tasktally.data.remote.interceptors

import com.sagrd.tasktally.data.local.preferences.AuthPreferencesManager
import com.sagrd.tasktally.data.remote.AuthApi
import com.sagrd.tasktally.data.remote.DTOs.auth.RefreshTokenRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TokenAuthenticator @Inject constructor(
    private val authPreferencesManager: AuthPreferencesManager,
    private val authApi: AuthApi
) : Authenticator {

    private companion object {
        const val MAX_AUTH_RETRIES = 2
    }

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.code != 401) return null

        if (responseCount(response) >= MAX_AUTH_RETRIES) {
            Timber.w("Límite de reintentos 401 alcanzado; limpiando sesión")
            runBlocking { authPreferencesManager.clearAuthData() }
            return null
        }

        return runBlocking {
            try {
                val refreshToken = authPreferencesManager.refreshToken.first()
                if (refreshToken.isNullOrEmpty()) {
                    authPreferencesManager.clearAuthData()
                    return@runBlocking null
                }

                val refreshResponse = authApi.refreshToken(RefreshTokenRequest(refreshToken))
                val refreshData = refreshResponse.body()
                if (refreshResponse.isSuccessful && refreshData != null) {
                    val newToken = refreshData.token
                    if (refreshData.success && newToken != null) {
                        authPreferencesManager.updateTokens(
                            accessToken = newToken,
                            refreshToken = refreshData.refreshToken ?: refreshToken,
                            expiresAt = refreshData.expiresAt
                        )

                        response.request.newBuilder()
                            .header("Authorization", "Bearer $newToken")
                            .build()
                    } else {
                        authPreferencesManager.clearAuthData()
                        null
                    }
                } else {
                    authPreferencesManager.clearAuthData()
                    null
                }
            } catch (e: Exception) {
                Timber.e(e, "Error refrescando token de acceso")
                authPreferencesManager.clearAuthData()
                null
            }
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}