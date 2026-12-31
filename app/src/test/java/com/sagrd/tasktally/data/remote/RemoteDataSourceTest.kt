package com.sagrd.tasktally.data.remote

import com.sagrd.tasktally.data.remote.DTOs.auth.LoginRequest
import com.sagrd.tasktally.data.remote.DTOs.auth.LogoutRequest
import com.sagrd.tasktally.data.remote.DTOs.gema.zone.JoinZoneResponse
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class RemoteDataSourceTest {

    private lateinit var api: TaskTallyApi
    private lateinit var authApi: AuthApi
    private lateinit var remoteDataSource: RemoteDataSource
    private lateinit var authRemoteDataSource: AuthRemoteDataSource

    @Before
    fun setup() {
        api = mockk()
        authApi = mockk()
        remoteDataSource = RemoteDataSource(api)
        authRemoteDataSource = AuthRemoteDataSource(authApi)
    }

    @Test
    fun `joinZone retorna Success cuando API responde con campos requeridos`() = runTest {
        val dto = JoinZoneResponse(
            zoneId = 7,
            zoneName = "Familia"
        )
        coEvery { api.joinZone(any()) } returns Response.success(dto)

        val result = remoteDataSource.joinZone(1, "ABC123")

        assertTrue(result.isSuccess)
        assertEquals(7, result.getOrNull()?.zoneId)
    }

    @Test
    fun `joinZone retorna Failure cuando faltan campos requeridos`() = runTest {
        val dto = JoinZoneResponse(
            zoneId = null,
            zoneName = null
        )
        coEvery { api.joinZone(any()) } returns Response.success(dto)

        val result = remoteDataSource.joinZone(1, "ABC123")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun `getTareasGema retorna ApiException EmptyBody cuando body es null`() = runTest {
        coEvery { api.getTareasGema(1) } returns Response.success(null)

        val result = remoteDataSource.getTareasGema(1)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ApiException.EmptyBody)
    }

    @Test
    fun `getTareasGema retorna ApiException HttpError en respuesta 500`() = runTest {
        coEvery { api.getTareasGema(1) } returns Response.error(
            500,
            "Internal Error".toResponseBody("text/plain".toMediaTypeOrNull())
        )

        val result = remoteDataSource.getTareasGema(1)

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull() as ApiException.HttpError
        assertEquals(500, error.code)
    }

    @Test
    fun `getTareasGema retorna ApiException NetworkError ante IOException`() = runTest {
        coEvery { api.getTareasGema(1) } throws IOException("Sin conexión")

        val result = remoteDataSource.getTareasGema(1)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ApiException.NetworkError)
    }

    @Test
    fun `leaveZone retorna Success con Response Unit 200`() = runTest {
        coEvery { api.leaveZone(any()) } returns Response.success(Unit)

        val result = remoteDataSource.leaveZone(1)

        assertTrue(result.isSuccess)
    }

    @Test
    fun `authRemoteDataSource login retorna NetworkError ante IOException`() = runTest {
        coEvery { authApi.login(any()) } throws IOException("Timeout")

        val result = authRemoteDataSource.login(LoginRequest("user", "pass123"))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ApiException.NetworkError)
    }

    @Test
    fun `authRemoteDataSource logout retorna HttpError ante 401`() = runTest {
        coEvery { authApi.logout(any()) } returns Response.error(
            401,
            "Unauthorized".toResponseBody("text/plain".toMediaTypeOrNull())
        )

        val result = authRemoteDataSource.logout(LogoutRequest("refresh"))

        assertTrue(result.isFailure)
        assertEquals(401, (result.exceptionOrNull() as ApiException.HttpError).code)
    }

    @Test
    fun `authRemoteDataSource login traduce SocketTimeoutException a mensaje en espanol`() = runTest {
        coEvery { authApi.login(any()) } throws SocketTimeoutException("timeout")

        val result = authRemoteDataSource.login(LoginRequest("user", "pass123"))

        assertTrue(result.isFailure)
        assertEquals("Tiempo de espera agotado. Intenta de nuevo.", result.exceptionOrNull()?.message)
    }

    @Test
    fun `authRemoteDataSource login traduce UnknownHostException a mensaje en espanol`() = runTest {
        coEvery { authApi.login(any()) } throws UnknownHostException("Unable to resolve host")

        val result = authRemoteDataSource.login(LoginRequest("user", "pass123"))

        assertTrue(result.isFailure)
        assertEquals("Sin conexión a internet. Verifica tu red.", result.exceptionOrNull()?.message)
    }

    @Test
    fun `authRemoteDataSource login traduce SocketException Connection reset a mensaje en espanol`() = runTest {
        coEvery { authApi.login(any()) } throws SocketException("Connection reset")

        val result = authRemoteDataSource.login(LoginRequest("user", "pass123"))

        assertTrue(result.isFailure)
        assertEquals("No se pudo conectar con el servidor. Verifica tu conexión.", result.exceptionOrNull()?.message)
    }
}
