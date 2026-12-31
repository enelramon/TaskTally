package com.sagrd.tasktally.data.remote

import com.sagrd.tasktally.data.remote.DTOs.gema.recompensa.CanjearRecompensaRequest
import com.sagrd.tasktally.data.remote.DTOs.gema.recompensa.CanjearRecompensaResponse
import com.sagrd.tasktally.data.remote.DTOs.gema.recompensa.RecompensasGemaResponse
import com.sagrd.tasktally.data.remote.DTOs.gema.tarea.BulkUpdateTareasResponse
import com.sagrd.tasktally.data.remote.DTOs.gema.tarea.TareasGemaResponse
import com.sagrd.tasktally.data.remote.DTOs.gema.tarea.UpdateTareaEstadoRequest
import com.sagrd.tasktally.data.remote.DTOs.gema.zone.JoinZoneRequest
import com.sagrd.tasktally.data.remote.DTOs.gema.zone.JoinZoneResponse
import com.sagrd.tasktally.data.remote.DTOs.gema.zone.LeaveZoneRequest
import com.sagrd.tasktally.data.remote.DTOs.gema.zone.ZoneInfoGemaResponse
import com.sagrd.tasktally.data.remote.DTOs.mentor.MentorTareasRecompensasResponse
import com.sagrd.tasktally.data.remote.DTOs.mentor.recompensa.BulkRecompensasRequest
import com.sagrd.tasktally.data.remote.DTOs.mentor.recompensa.BulkRecompensasResponse
import com.sagrd.tasktally.data.remote.DTOs.mentor.tareas.BulkTareasRequest
import com.sagrd.tasktally.data.remote.DTOs.mentor.tareas.BulkTareasResponse
import com.sagrd.tasktally.data.remote.DTOs.mentor.zone.UpdateZoneCodeResponse
import com.sagrd.tasktally.data.remote.DTOs.mentor.zone.UpdateZoneRequest
import com.sagrd.tasktally.data.remote.DTOs.mentor.zone.UpdateZoneResponse
import com.sagrd.tasktally.data.remote.DTOs.mentor.zone.ZoneInfoMentorResponse
import timber.log.Timber
import javax.inject.Inject

class RemoteDataSource @Inject constructor(
    private val api: TaskTallyApi
) {
    //region Gema
    suspend fun joinZone(gemaId: Int, zoneCode: String): Result<JoinZoneResponse> {
        return safeApiCall("joinZone") {
            api.joinZone(JoinZoneRequest(gemaId = gemaId, zoneCode = zoneCode))
        }.fold(
            onSuccess = { body ->
                if (body.zoneId == null || body.zoneName == null) {
                    Timber.e("joinZone: respuesta sin campos requeridos")
                    Result.failure(IllegalStateException("Join zone response missing required fields"))
                } else {
                    Timber.d("Gema ingresó correctamente a zona (ID: %d)", body.zoneId)
                    Result.success(body)
                }
            },
            onFailure = { Result.failure(it) }
        )
    }

    suspend fun leaveZone(gemaId: Int): Result<Unit> =
        safeUnitApiCall("leaveZone") {
            api.leaveZone(LeaveZoneRequest(gemaId = gemaId))
        }

    suspend fun getTareasGema(gemaId: Int): Result<List<TareasGemaResponse>> =
        safeApiCall("getTareasGema") {
            api.getTareasGema(gemaId)
        }

    suspend fun getRecompensasGema(gemaId: Int): Result<List<RecompensasGemaResponse>> =
        safeApiCall("getRecompensasGema") {
            api.getRecompensasGema(gemaId)
        }

    suspend fun bulkUpdateEstadoTareas(
        gemaId: Int,
        requests: List<UpdateTareaEstadoRequest>
    ): Result<BulkUpdateTareasResponse> =
        safeApiCall("bulkUpdateEstadoTareas") {
            api.bulkUpdateEstadoTareas(gemaId, requests)
        }

    suspend fun canjearRecompensa(
        request: CanjearRecompensaRequest
    ): Result<CanjearRecompensaResponse> =
        safeApiCall("canjearRecompensa") {
            api.canjearRecompensa(request)
        }

    suspend fun obtenerGemaInfoZona(gemaId: Int, zoneId: Int): Result<ZoneInfoGemaResponse> =
        safeApiCall("obtenerGemaInfoZona") {
            api.obtenerGemaInfoZona(gemaId, zoneId)
        }
    //endregion

    //region Mentor
    suspend fun getTareasRecompensasMentor(
        mentorId: Int
    ): Result<MentorTareasRecompensasResponse> =
        safeApiCall("getTareasRecompensasMentor") {
            api.getTareasRecompensasMentor(mentorId)
        }

    suspend fun bulkTareas(request: BulkTareasRequest): Result<BulkTareasResponse> =
        safeApiCall("bulkTareas") {
            api.bulkTareas(request)
        }

    suspend fun bulkRecompensas(request: BulkRecompensasRequest): Result<BulkRecompensasResponse> =
        safeApiCall("bulkRecompensas") {
            api.bulkRecompensas(request)
        }

    suspend fun updateZoneCode(mentorId: Int): Result<UpdateZoneCodeResponse> =
        safeApiCall("updateZoneCode") {
            api.updateZoneCode(mentorId)
        }

    suspend fun updateZoneName(mentorId: Int, zoneName: String): Result<UpdateZoneResponse> =
        safeApiCall("updateZoneName") {
            api.updateZoneName(mentorId, UpdateZoneRequest(zoneName))
        }

    suspend fun obtenerMentorInfoZona(mentorId: Int, zoneId: Int): Result<ZoneInfoMentorResponse> =
        safeApiCall("obtenerMentorInfoZona") {
            api.obtenerMentorInfoZona(mentorId, zoneId)
        }
    //endregion
}
