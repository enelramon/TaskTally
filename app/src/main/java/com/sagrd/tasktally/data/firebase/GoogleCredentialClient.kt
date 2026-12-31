package com.sagrd.tasktally.data.firebase

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.sagrd.tasktally.R

/**
 * Encapsula el uso de Credential Manager para obtener un `idToken` de Google
 * y para limpiar el estado de credenciales en el cierre de sesión.
 *
 * Debe construirse con un [Context] de `Activity` cuando se invoque
 * [getGoogleIdToken], ya que Credential Manager lo requiere para mostrar el
 * selector de cuentas.
 *
 * El Web Client ID se lee del recurso `default_web_client_id`, generado por el
 * plugin `google-services` a partir del cliente OAuth de tipo 3 en
 * `google-services.json`.
 */
class GoogleCredentialClient(
    private val context: Context,
    private val credentialManager: CredentialManager = CredentialManager.create(context),
) {

    /**
     * Lanza el flujo de Credential Manager y devuelve el `idToken` de Google.
     */
    suspend fun getGoogleIdToken(filterByAuthorizedAccounts: Boolean = false): Result<String> {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(filterByAuthorizedAccounts)
            .setServerClientId(context.getString(R.string.default_web_client_id))
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val response = credentialManager.getCredential(context, request)
            val credential = response.credential

            if (credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                Result.failure(IllegalStateException("Tipo de credencial inesperado: ${credential.type}"))
            } else {
                Result.success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            }
        } catch (e: NoCredentialException) {
            Result.failure(e)
        } catch (e: GetCredentialCancellationException) {
            Result.failure(e)
        } catch (e: GetCredentialException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Limpia el estado de credenciales para permitir cambiar de cuenta al reingresar. */
    suspend fun clearCredentialState(): Result<Unit> = runCatching {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
    }

    /** Traduce una excepción de Credential Manager a un mensaje en español para el usuario. */
    fun describeError(throwable: Throwable): String = when (throwable) {
        is GetCredentialCancellationException -> "Inicio de sesión cancelado."
        is NoCredentialException -> "No hay ninguna cuenta de Google disponible en este dispositivo."
        is GetCredentialException -> throwable.message ?: GENERIC_MESSAGE
        else -> throwable.message ?: GENERIC_MESSAGE
    }

    private companion object {
        const val GENERIC_MESSAGE = "No se pudo obtener la credencial de Google."
    }
}
