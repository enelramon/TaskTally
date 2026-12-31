package com.sagrd.tasktally.data.remote.interceptors

import com.sagrd.tasktally.data.local.preferences.AuthPreferencesManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthInterceptor @Inject constructor(
    private val authPreferencesManager: AuthPreferencesManager
) : Interceptor {

    private companion object {
        // Endpoints públicos que no deben enviar el token de acceso.
        // El resto de rutas de /api/auth (logout, me, assign-role) sí lo requieren.
        val UNAUTHENTICATED_PATHS = listOf(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/refresh",
        )
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        val path = originalRequest.url.encodedPath
        if (UNAUTHENTICATED_PATHS.any { path.equals(it, ignoreCase = true) }) {
            return chain.proceed(originalRequest)
        }

        val token = runBlocking {
            authPreferencesManager.accessToken.first()
        }

        val authenticatedRequest = if (token != null) {
            originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            originalRequest
        }
        return chain.proceed(authenticatedRequest)
    }
}