package com.sagrd.tasktally.data.remote.interceptors

import com.sagrd.tasktally.data.local.preferences.AuthPreferencesManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class AuthInterceptorTest {

    private lateinit var authPreferencesManager: AuthPreferencesManager
    private lateinit var interceptor: AuthInterceptor

    @Before
    fun setup() {
        authPreferencesManager = mockk()
        interceptor = AuthInterceptor(authPreferencesManager)
    }

    private fun executeRequest(path: String): Request {
        val original = Request.Builder()
            .url("https://tasktallyapp.runasp.net$path")
            .build()
        val requestSlot = slot<Request>()
        val chain = mockk<Interceptor.Chain>()
        every { chain.request() } returns original
        every { chain.proceed(capture(requestSlot)) } answers {
            Response.Builder()
                .request(requestSlot.captured)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .build()
        }

        interceptor.intercept(chain)
        return requestSlot.captured
    }

    @Test
    fun `endpoints publicos de auth omiten cabecera Authorization`() {
        every { authPreferencesManager.accessToken } returns flowOf("secret-token")

        assertNull(executeRequest("/api/auth/login").header("Authorization"))
        assertNull(executeRequest("/api/auth/register").header("Authorization"))
        assertNull(executeRequest("/api/auth/refresh").header("Authorization"))
    }

    @Test
    fun `endpoints autenticados de auth y rutas con segmento auth reciben Bearer token`() {
        every { authPreferencesManager.accessToken } returns flowOf("secret-token")

        assertEquals("Bearer secret-token", executeRequest("/api/auth/me").header("Authorization"))
        assertEquals("Bearer secret-token", executeRequest("/api/auth/logout").header("Authorization"))
        assertEquals("Bearer secret-token", executeRequest("/api/authors").header("Authorization"))
        assertEquals("Bearer secret-token", executeRequest("/api/Gemas/1/tareas").header("Authorization"))
    }

    @Test
    fun `no agrega cabecera Authorization cuando token es null`() {
        every { authPreferencesManager.accessToken } returns flowOf(null)

        assertNull(executeRequest("/api/Gemas/1/tareas").header("Authorization"))
    }
}
