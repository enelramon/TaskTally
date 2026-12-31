package com.sagrd.tasktally.data.remote.interceptors

import com.sagrd.tasktally.data.local.preferences.AuthPreferencesManager
import com.sagrd.tasktally.data.remote.AuthApi
import com.sagrd.tasktally.data.remote.DTOs.auth.RefreshTokenResponse
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Response as RetrofitResponse

class TokenAuthenticatorTest {

    private lateinit var authPreferencesManager: AuthPreferencesManager
    private lateinit var authApi: AuthApi
    private lateinit var authenticator: TokenAuthenticator

    @Before
    fun setup() {
        authPreferencesManager = mockk(relaxed = true)
        authApi = mockk()
        authenticator = TokenAuthenticator(authPreferencesManager, authApi)
    }

    private fun buildResponse(code: Int, prior: Response? = null): Response {
        val request = Request.Builder()
            .url("https://tasktallyapp.runasp.net/api/Gemas/1/tareas")
            .build()
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Status $code")
            .priorResponse(prior)
            .build()
    }

    @Test
    fun `refresca token y reintenta peticion ante 401 exitoso`() {
        every { authPreferencesManager.refreshToken } returns flowOf("old-refresh")
        coEvery { authApi.refreshToken(any()) } returns RetrofitResponse.success(
            RefreshTokenResponse(
                success = true,
                token = "new-access",
                refreshToken = "new-refresh",
                expiresAt = "2027-01-01T00:00:00"
            )
        )
        coEvery { authPreferencesManager.updateTokens(any(), any(), any()) } just Runs

        val newRequest = authenticator.authenticate(null, buildResponse(401))

        assertNotNull(newRequest)
        assertEquals("Bearer new-access", newRequest?.header("Authorization"))
        coVerify(exactly = 1) {
            authPreferencesManager.updateTokens("new-access", "new-refresh", "2027-01-01T00:00:00")
        }
    }

    @Test
    fun `limpia sesion y retorna null cuando no hay refreshToken`() {
        every { authPreferencesManager.refreshToken } returns flowOf(null)

        val result = authenticator.authenticate(null, buildResponse(401))

        assertNull(result)
        coVerify(exactly = 1) { authPreferencesManager.clearAuthData() }
        coVerify(exactly = 0) { authApi.refreshToken(any()) }
    }

    @Test
    fun `limpia sesion y retorna null cuando refresh responde error HTTP`() {
        every { authPreferencesManager.refreshToken } returns flowOf("old-refresh")
        coEvery { authApi.refreshToken(any()) } returns RetrofitResponse.error(
            401,
            "Expired".toResponseBody("text/plain".toMediaTypeOrNull())
        )

        val result = authenticator.authenticate(null, buildResponse(401))

        assertNull(result)
        coVerify(exactly = 1) { authPreferencesManager.clearAuthData() }
    }

    @Test
    fun `corta bucle al alcanzar limite de reintentos 401`() {
        val firstResponse = buildResponse(401)
        val secondResponse = buildResponse(401, prior = firstResponse)

        val result = authenticator.authenticate(null, secondResponse)

        assertNull(result)
        coVerify(exactly = 1) { authPreferencesManager.clearAuthData() }
        coVerify(exactly = 0) { authApi.refreshToken(any()) }
    }

    @Test
    fun `ignora respuestas que no son 401`() {
        val result = authenticator.authenticate(null, buildResponse(403))

        assertNull(result)
        coVerify(exactly = 0) { authApi.refreshToken(any()) }
        coVerify(exactly = 0) { authPreferencesManager.clearAuthData() }
    }
}
