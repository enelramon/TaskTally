package edu.ucne.tasktally.data.remote

import retrofit2.HttpException
import retrofit2.Response
import timber.log.Timber
import java.io.IOException

sealed class ApiException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class EmptyBody : ApiException("Response body is null")
    class HttpError(
        val code: Int,
        val httpMessage: String,
        val errorBody: String?
    ) : ApiException(
        if (!errorBody.isNullOrBlank()) "HTTP $code: $errorBody"
        else "HTTP $code: $httpMessage"
    )

    class NetworkError(cause: IOException) : ApiException(
        cause.message ?: "Error de red",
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
