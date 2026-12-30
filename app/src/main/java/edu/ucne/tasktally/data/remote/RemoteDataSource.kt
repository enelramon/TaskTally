package edu.ucne.tasktally.data.remote

import timber.log.Timber
import edu.ucne.tasktally.data.remote.DTOs.gema.zone.JoinZoneRequest
import edu.ucne.tasktally.data.remote.DTOs.gema.zone.JoinZoneResponse
import edu.ucne.tasktally.data.remote.DTOs.gema.zone.LeaveZoneRequest
import edu.ucne.tasktally.data.remote.DTOs.mentor.zone.UpdateZoneCodeResponse
import javax.inject.Inject

class RemoteDataSource @Inject constructor(
    private val api: TaskTallyApi
) {
    suspend fun joinZone(gemaId: Int, zoneCode: String): JoinZoneResponse {
        try {
            val request = JoinZoneRequest(
                gemaId = gemaId,
                zoneCode = zoneCode
            )
            val response = api.joinZone(request)

            if (!response.isSuccessful) {
                Timber.e("Error ingresando a zona: %d - %s", response.code(), response.message())
                throw Exception("Error al ingresar a Zona: ${response.message()}")
            }

            val joinZoneResponse = response.body()
            if (joinZoneResponse == null) {
                Timber.e("Join zone response body is null")
                throw Exception("Join zone response body is null")
            }

            if (joinZoneResponse.zoneId == null || joinZoneResponse.zoneName == null) {
                Timber.e("Join zone response missing required fields")
                throw Exception("Join zone response missing required fields")
            }

            Timber.d("Se ingresó correctamente a la zona (ID: %d)", joinZoneResponse.zoneId)
            return joinZoneResponse
        } catch (e: Exception) {
            Timber.e(e, "Excepción intentando ingresar a zona")
            throw e
        }
    }

    suspend fun leaveZone(gemaId: Int) {
        try {
            val request = LeaveZoneRequest(gemaId = gemaId)
            val response = api.leaveZone(request)

            if (!response.isSuccessful) {
                Timber.e("Error saliendo de zona: %d - %s", response.code(), response.message())
                throw Exception("Error al salir de Zona: ${response.message()}")
            }

            Timber.d("Se salió correctamente de la zona para gema ID: %d", gemaId)
        } catch (e: Exception) {
            Timber.e(e, "Excepción intentando salir de zona")
            throw e
        }
    }

    suspend fun updateZoneCode(mentorId: Int): UpdateZoneCodeResponse {
        try {
            val response = api.updateZoneCode(mentorId)

            if (!response.isSuccessful) {
                Timber.e("Error actualizando código de zona: %d - %s", response.code(), response.message())
                throw Exception("Error al actualizar codigo de zona: ${response.message()}")
            }

            val updateZoneCodeResponse = response.body()
            if (updateZoneCodeResponse == null) {
                Timber.e("Update zone code response body is null")
                throw Exception("Update zone code response body is null")
            }

            Timber.d("Código de zona actualizado correctamente para mentor ID: %d", mentorId)
            return updateZoneCodeResponse
        } catch (e: Exception) {
            Timber.e(e, "Excepción intentando actualizar código de zona")
            throw e
        }
    }
}