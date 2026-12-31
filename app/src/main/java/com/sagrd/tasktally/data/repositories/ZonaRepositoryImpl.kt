package com.sagrd.tasktally.data.repositories

import com.sagrd.tasktally.data.local.DAOs.ZonaDao
import com.sagrd.tasktally.data.mappers.toDomain
import com.sagrd.tasktally.data.mappers.toEntity
import com.sagrd.tasktally.data.mappers.toZonaDomain
import com.sagrd.tasktally.data.remote.ApiException
import com.sagrd.tasktally.data.remote.RemoteDataSource
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.JoinZoneResult
import com.sagrd.tasktally.domain.models.Zona
import com.sagrd.tasktally.domain.repository.ZonaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ZonaRepositoryImpl @Inject constructor(
    private val dao: ZonaDao,
    private val remoteDataSource: RemoteDataSource
) : ZonaRepository {

    override fun observeZonas(): Flow<List<Zona>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getZona(id: Int?): Zona? =
        dao.getById(id)?.toDomain()

    override suspend fun getZonaByMentor(mentorId: String): Zona? =
        dao.getByMentorId(mentorId)?.toDomain()

    override suspend fun getZonaByJoinCode(joinCode: String): Zona? =
        dao.getByJoinCode(joinCode)?.toDomain()

    override suspend fun upsert(zona: Zona): Int {
        dao.upsert(zona.toEntity())
        return zona.zonaId.toIntOrNull() ?: 0
    }

    override suspend fun delete(zona: Zona) {
        dao.delete(zona.toEntity())
    }

    override suspend fun deleteById(id: Int) {
        dao.deleteById(id)
    }

    override suspend fun updateZoneCode(zoneId: Int, newJoinCode: String) {
        dao.updateJoinCode(zoneId, newJoinCode)
    }

    override suspend fun updateZoneName(zoneId: Int, newName: String) {
        dao.updateZoneName(zoneId, newName)
    }

    override suspend fun getZoneInfoMentor(mentorId: Int, zoneId: Int): Resource<Zona> {
        return remoteDataSource.obtenerMentorInfoZona(mentorId, zoneId).fold(
            onSuccess = { Resource.Success(it.toZonaDomain()) },
            onFailure = { error -> mapZonaError(error) }
        )
    }

    override suspend fun getZoneInfoGema(gemaId: Int, zoneId: Int): Resource<Zona> {
        return remoteDataSource.obtenerGemaInfoZona(gemaId, zoneId).fold(
            onSuccess = { Resource.Success(it.toZonaDomain()) },
            onFailure = { error -> mapZonaError(error) }
        )
    }

    override suspend fun joinZone(gemaId: Int, zoneCode: String): Resource<JoinZoneResult> {
        return remoteDataSource.joinZone(gemaId, zoneCode).fold(
            onSuccess = { response ->
                val zoneId = response.zoneId
                val zoneName = response.zoneName
                if (zoneId != null && zoneName != null) {
                    Resource.Success(JoinZoneResult(zoneId = zoneId.toString(), zoneName = zoneName))
                } else {
                    Resource.Error("Respuesta incompleta del servidor al unirse a la zona")
                }
            },
            onFailure = { e ->
                val errorMessage = when {
                    e is ApiException.HttpError && e.code == 404 -> "Zona no encontrada. Verifica el código"
                    e is ApiException.HttpError && e.code == 409 -> "Ya perteneces a esta zona"
                    e is ApiException.HttpError && e.code == 403 -> "No tienes permisos para unirte a esta zona"
                    e is ApiException.HttpError && e.code == 400 -> "Código de zona inválido"
                    e is ApiException.NetworkError -> "Error de conexión. Verifica tu internet"
                    e.message?.contains("404") == true -> "Zona no encontrada. Verifica el código"
                    e.message?.contains("409") == true -> "Ya perteneces a esta zona"
                    e.message?.contains("403") == true -> "No tienes permisos para unirte a esta zona"
                    e.message?.contains("400") == true -> "Código de zona inválido"
                    else -> e.message ?: "Error desconocido al unirse a la zona"
                }
                Resource.Error(errorMessage)
            }
        )
    }

    override suspend fun leaveZone(gemaId: Int): Resource<Unit> {
        return remoteDataSource.leaveZone(gemaId).fold(
            onSuccess = { Resource.Success(Unit) },
            onFailure = { e ->
                val errorMessage = when {
                    e is ApiException.HttpError && e.code == 404 -> "No se encontro la zona actual"
                    e is ApiException.HttpError && e.code == 400 -> "No perteneces a ninguna zona"
                    e is ApiException.NetworkError -> "Error de conexion. Verifica tu internet"
                    else -> e.message ?: "Error desconocido al salir de la zona"
                }
                Resource.Error(errorMessage)
            }
        )
    }

    override suspend fun updateZoneCodeRemote(zoneId: Int, mentorId: Int): Resource<String> {
        return remoteDataSource.updateZoneCode(mentorId).fold(
            onSuccess = { response ->
                dao.updateJoinCode(zoneId, response.zoneCode)
                Resource.Success(response.zoneCode)
            },
            onFailure = { error ->
                Resource.Error(error.message ?: "Error al actualizar código de zona")
            }
        )
    }

    private fun <T> mapZonaError(error: Throwable): Resource<T> = when (error) {
        is ApiException.EmptyBody -> Resource.Error("Respuesta vacía del servidor")
        is ApiException.HttpError -> Resource.Error("HTTP ${error.code}: ${error.httpMessage}")
        else -> Resource.Error("Error de red: ${error.localizedMessage ?: "Ocurrió un error desconocido"}")
    }
}
