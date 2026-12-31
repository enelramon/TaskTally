package edu.ucne.tasktally.data.repositories

import edu.ucne.tasktally.data.local.DAOs.ZonaDao
import edu.ucne.tasktally.data.mappers.toDomain
import edu.ucne.tasktally.data.mappers.toEntity
import edu.ucne.tasktally.data.mappers.toZonaDomain
import edu.ucne.tasktally.data.remote.RemoteDataSource
import edu.ucne.tasktally.data.remote.TaskTallyApi
import edu.ucne.tasktally.domain.common.Resource
import edu.ucne.tasktally.domain.models.JoinZoneResult
import edu.ucne.tasktally.domain.models.Zona
import edu.ucne.tasktally.domain.repository.ZonaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject

class ZonaRepositoryImpl @Inject constructor(
    private val dao: ZonaDao,
    private val api: TaskTallyApi,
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
        return zona.zonaId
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
        return try {
            val response = api.obtenerMentorInfoZona(mentorId, zoneId)
            if (response.isSuccessful) {
                response.body()?.let { zoneInfo ->
                    Resource.Success(zoneInfo.toZonaDomain())
                } ?: Resource.Error("Respuesta vacía del servidor")
            } else {
                Timber.e("Error getting mentor zone info: %d %s", response.code(), response.message())
                Resource.Error("HTTP ${response.code()}: ${response.message()}")
            }
        } catch (e: Exception) {
            Timber.e(e, "Exception getting mentor zone info")
            Resource.Error("Error de red: ${e.localizedMessage ?: "Ocurrió un error desconocido"}")
        }
    }

    override suspend fun getZoneInfoGema(gemaId: Int, zoneId: Int): Resource<Zona> {
        return try {
            val response = api.obtenerGemaInfoZona(gemaId, zoneId)
            if (response.isSuccessful) {
                response.body()?.let { zoneInfo ->
                    Resource.Success(zoneInfo.toZonaDomain())
                } ?: Resource.Error("Respuesta vacía del servidor")
            } else {
                Timber.e("Error getting gema zone info: %d %s", response.code(), response.message())
                Resource.Error("HTTP ${response.code()}: ${response.message()}")
            }
        } catch (e: Exception) {
            Timber.e(e, "Exception getting gema zone info")
            Resource.Error("Error de red: ${e.localizedMessage ?: "Ocurrió un error desconocido"}")
        }
    }

    override suspend fun joinZone(gemaId: Int, zoneCode: String): Resource<JoinZoneResult> {
        return try {
            val response = remoteDataSource.joinZone(gemaId, zoneCode)
            val zoneId = response.zoneId
            val zoneName = response.zoneName
            if (zoneId != null && zoneName != null) {
                Resource.Success(JoinZoneResult(zoneId = zoneId, zoneName = zoneName))
            } else {
                Resource.Error("Respuesta incompleta del servidor al unirse a la zona")
            }
        } catch (e: Exception) {
            Timber.e(e, "Error al unirse a la zona")
            val errorMessage = when {
                e.message?.contains("404") == true -> "Zona no encontrada. Verifica el código"
                e.message?.contains("409") == true -> "Ya perteneces a esta zona"
                e.message?.contains("403") == true -> "No tienes permisos para unirte a esta zona"
                e.message?.contains("400") == true -> "Código de zona inválido"
                e.message?.contains("network", ignoreCase = true) == true -> "Error de conexión. Verifica tu internet"
                else -> e.message ?: "Error desconocido al unirse a la zona"
            }
            Resource.Error(errorMessage)
        }
    }

    override suspend fun leaveZone(gemaId: Int): Resource<Unit> {
        return try {
            remoteDataSource.leaveZone(gemaId)
            Resource.Success(Unit)
        } catch (e: Exception) {
            Timber.e(e, "Error al salir de la zona")
            val errorMessage = when {
                e.message?.contains("404") == true -> "No se encontro la zona actual"
                e.message?.contains("400") == true -> "No perteneces a ninguna zona"
                e.message?.contains("network", ignoreCase = true) == true -> "Error de conexion. Verifica tu internet"
                else -> e.message ?: "Error desconocido al salir de la zona"
            }
            Resource.Error(errorMessage)
        }
    }

    override suspend fun updateZoneCodeRemote(zoneId: Int, mentorId: Int): Resource<String> {
        return try {
            val response = remoteDataSource.updateZoneCode(mentorId)
            dao.updateJoinCode(zoneId, response.zoneCode)
            Resource.Success(response.zoneCode)
        } catch (e: Exception) {
            Timber.e(e, "Error al actualizar código de zona")
            Resource.Error(e.message ?: "Error al actualizar código de zona")
        }
    }
}
