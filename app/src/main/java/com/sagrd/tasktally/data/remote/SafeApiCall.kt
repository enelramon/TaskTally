package com.sagrd.tasktally.data.remote

import retrofit2.HttpException
import retrofit2.Response
import timber.log.Timber
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

sealed class ApiException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class EmptyBody : ApiException("Respuesta vacía del servidor. Intenta de nuevo.")
    class HttpError(
        val code: Int,
        val httpMessage: String,
        val errorBody: String?
    ) : ApiException(
        if (!errorBody.isNullOrBlank()) "HTTP $code: $errorBody"
        else "HTTP $code: $httpMessage"
    )

    class NetworkError(cause: IOException) : ApiException(
        when (cause) {
            is SocketTimeoutException -> "Tiempo de espera agotado. Intenta de nuevo."
            is UnknownHostException -> "Sin conexión a internet. Verifica tu red."
            is ConnectException -> "No se pudo conectar con el servidor. Intenta más tarde."
            is SSLException -> "Error de conexión segura con el servidor. Intenta más tarde."
            else -> "No se pudo conectar con el servidor. Verifica tu conexión."
        },
        cause
    )
}

internal suspend fun <T> safeApiCall(
    operation: String,
    call: suspend () -> Response<T>
): Result<T> {
    return try {
        val response = call()
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null) {
                Result.success(body)
            } else {
                Timber.e("%s: cuerpo de respuesta vacío", operation)
                Result.failure(ApiException.EmptyBody())
            }
        } else {
            val errorBody = response.errorBody()?.string()
            Timber.e("%s falló: HTTP %d - %s", operation, response.code(), response.message())
            Result.failure(
                ApiException.HttpError(
                    code = response.code(),
                    httpMessage = response.message(),
                    errorBody = errorBody
                )
            )
        }
    } catch (e: HttpException) {
        Timber.e(e, "%s: HttpException %d", operation, e.code())
        Result.failure(ApiException.HttpError(e.code(), e.message(), null))
    } catch (e: IOException) {
        Timber.e(e, "%s: error de red", operation)
        Result.failure(ApiException.NetworkError(e))
    } catch (e: Exception) {
        Timber.e(e, "%s: error inesperado", operation)
        Result.failure(e)
    }
}

internal suspend fun safeUnitApiCall(
    operation: String,
    call: suspend () -> Response<Unit>
): Result<Unit> {
    return try {
        val response = call()
        if (response.isSuccessful) {
            Result.success(Unit)
        } else {
            val errorBody = response.errorBody()?.string()
            Timber.e("%s falló: HTTP %d - %s", operation, response.code(), response.message())
            Result.failure(
                ApiException.HttpError(
                    code = response.code(),
                    httpMessage = response.message(),
                    errorBody = errorBody
                )
            )
        }
    } catch (e: HttpException) {
        Timber.e(e, "%s: HttpException %d", operation, e.code())
        Result.failure(ApiException.HttpError(e.code(), e.message(), null))
    } catch (e: IOException) {
        Timber.e(e, "%s: error de red", operation)
        Result.failure(ApiException.NetworkError(e))
    } catch (e: Exception) {
        Timber.e(e, "%s: error inesperado", operation)
        Result.failure(e)
    }
}
