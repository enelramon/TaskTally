package edu.ucne.tasktally.data.repositories

import edu.ucne.tasktally.data.local.DAOs.ZonaDao
import edu.ucne.tasktally.data.local.DAOs.gema.GemaDao
import edu.ucne.tasktally.data.local.preferences.AuthPreferencesManager
import edu.ucne.tasktally.data.mappers.toDomain
import edu.ucne.tasktally.data.mappers.toEntity
import edu.ucne.tasktally.data.mappers.toRecompensaGemaDomain
import edu.ucne.tasktally.data.mappers.toRecompensaGemaEntity
import edu.ucne.tasktally.data.mappers.toTareaGemaDomain
import edu.ucne.tasktally.data.mappers.toTareaGemaEntity
import edu.ucne.tasktally.data.mappers.toZonaDomain
import edu.ucne.tasktally.data.remote.ApiException
import edu.ucne.tasktally.data.remote.DTOs.gema.recompensa.CanjearRecompensaRequest
import edu.ucne.tasktally.data.remote.DTOs.gema.tarea.UpdateTareaEstadoRequest
import edu.ucne.tasktally.data.remote.RemoteDataSource
import edu.ucne.tasktally.domain.common.Resource
import edu.ucne.tasktally.domain.models.RecompensaGema
import edu.ucne.tasktally.domain.models.SyncSummary
import edu.ucne.tasktally.domain.models.TareaGema
import edu.ucne.tasktally.domain.models.Zona
import edu.ucne.tasktally.domain.repository.GemaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class GemaRepositoryImpl @Inject constructor(
    private val gemaDao: GemaDao,
    private val zonaDao: ZonaDao,
    private val remoteDataSource: RemoteDataSource,
    private val authPreferencesManager: AuthPreferencesManager
) : GemaRepository {

    companion object {
        private const val ERROR_NULL_RESPONSE_BODY = "Response body is null"
    }

    override suspend fun getTareasRemote(gemaId: Int): Resource<List<TareaGema>> {
        return remoteDataSource.getTareasGema(gemaId).fold(
            onSuccess = { tareasResponse ->
                try {
                    gemaDao.eliminarTodasLasTareas()
                    tareasResponse.forEach { tareaDto ->
                        gemaDao.upsertTarea(tareaDto.toTareaGemaEntity())
                    }
                    val tareas = tareasResponse.map { it.toTareaGemaEntity().toTareaGemaDomain() }
                    Resource.Success(tareas)
                } catch (e: Exception) {
                    Resource.Error("Exception occurred: ${e.message}")
                }
            },
            onFailure = { error -> mapRemoteError(error) }
        )
    }

    //region Tareas
    override fun observeTareas(): Flow<List<TareaGema>> =
        gemaDao.observeTodasLasTareas().map { list ->
            list.map { it.toTareaGemaDomain() }
        }

    override suspend fun iniciarTareaGema(gemaId: Int, tareaId: String) {
        val tarea = gemaDao.obtenerTareaPorId(tareaId)
        if (tarea != null && tarea.estado.equals("completada", ignoreCase = true)) {
            return
        }
        gemaDao.iniciarTarea(tareaId)
    }

    override suspend fun completarTareaGema(gemaId: Int, tareaId: String) {
        val tarea = gemaDao.obtenerTareaPorId(tareaId) ?: return
        if (tarea.estado.equals("completada", ignoreCase = true)) {
            return
        }

        gemaDao.completarTarea(tareaId)

        val puntosDisponibles = authPreferencesManager.puntosDisponibles.first() ?: 0
        val newPuntosDisponibles = puntosDisponibles + tarea.puntos.coerceAtLeast(0)
        val puntosGastados = authPreferencesManager.puntosGastados.first() ?: 0

        authPreferencesManager.updatePuntos(newPuntosDisponibles, puntosGastados)
    }

    override suspend fun getRecompensasRemote(gemaId: Int): Resource<List<RecompensaGema>> {
        return remoteDataSource.getRecompensasGema(gemaId).fold(
            onSuccess = { recompensasResponse ->
                try {
                    gemaDao.eliminarTodasLasRecompensas()
                    recompensasResponse.forEach { recompensaDto ->
                        gemaDao.upsertRecompensa(recompensaDto.toRecompensaGemaEntity())
                    }
                    val recompensas = recompensasResponse.map {
                        it.toRecompensaGemaEntity().toRecompensaGemaDomain()
                    }
                    Resource.Success(recompensas)
                } catch (e: Exception) {
                    Resource.Error("Exception occurred: ${e.message}")
                }
            },
            onFailure = { error -> mapRemoteError(error) }
        )
    }
    //endregion

    //region Recompensas
    override fun observeRecompensas(): Flow<List<RecompensaGema>> =
        gemaDao.observeTodasLasRecompensas().map { list ->
            list.map { it.toRecompensaGemaDomain() }
        }

    override suspend fun canjearRecompensa(recompensaId: String, gemaId: Int): Resource<Unit> {
        val recompensa = gemaDao.obtenerRecompensaPorId(recompensaId)
            ?: return Resource.Error("Recompensa no encontrada")

        if (recompensa.canjeada) {
            return Resource.Error("Esta recompensa ya fue canjeada")
        }

        if (recompensa.precio <= 0) {
            return Resource.Error("El precio de la recompensa debe ser mayor a cero")
        }

        val puntosDisponibles = authPreferencesManager.puntosDisponibles.first() ?: 0
        val puntosGastados = authPreferencesManager.puntosGastados.first() ?: 0

        if (puntosDisponibles < recompensa.precio) {
            return Resource.Error(
                "No tienes suficientes puntos. Necesitas ${recompensa.precio} puntos y tienes $puntosDisponibles."
            )
        }

        val updatedRecompensa = recompensa.copy(
            canjeada = true,
            isPendingUpdate = true,
        )
        gemaDao.upsertRecompensa(updatedRecompensa)

        val newPuntosDisponibles = puntosDisponibles - recompensa.precio
        val newPuntosGastados = puntosGastados + recompensa.precio

        authPreferencesManager.updatePuntos(newPuntosDisponibles, newPuntosGastados)
        return Resource.Success(Unit)
    }
    //endregion

    override suspend fun getZoneInfo(gemaId: Int, zoneId: Int): Zona {
        return remoteDataSource.obtenerGemaInfoZona(gemaId, zoneId).fold(
            onSuccess = { zoneInfo ->
                val zona = zoneInfo.toZonaDomain()
                zonaDao.upsert(zona.toEntity())
                zona
            },
            onFailure = { getLocalZoneInfo(zoneId) }
        )
    }

    private suspend fun getLocalZoneInfo(zoneId: Int): Zona {
        return zonaDao.getById(zoneId)?.toDomain() ?: Zona(
            zonaId = "0",
            nombre = "",
            joinCode = "",
            mentorId = "",
            gemas = emptyList()
        )
    }

    override suspend fun postPendingEstadosTareas(gemaId: Int): Resource<SyncSummary> {
        return try {
            val pendingTareas = gemaDao.getPendingUpdateTareas()

            if (pendingTareas.isEmpty()) {
                return Resource.Success(SyncSummary(0, 0))
            }

            val updateRequests = pendingTareas.mapNotNull { tarea ->
                tarea.remoteId?.let { remoteId ->
                    UpdateTareaEstadoRequest(
                        tareaId = remoteId,
                        estado = tarea.estado
                    )
                }
            }

            if (updateRequests.isEmpty()) {
                return Resource.Success(SyncSummary(0, 0))
            }

            remoteDataSource.bulkUpdateEstadoTareas(gemaId, updateRequests).fold(
                onSuccess = { bulkResponse ->
                    pendingTareas.forEach { tarea ->
                        val updatedTarea = tarea.copy(isPendingUpdate = false)
                        gemaDao.upsertTarea(updatedTarea)
                    }

                    bulkResponse.results
                        .firstOrNull { it.success && it.puntosActuales != null }
                        ?.puntosActuales
                        ?.let { puntosActuales ->
                            val puntosGastados = authPreferencesManager.puntosGastados.first() ?: 0
                            authPreferencesManager.updatePuntos(
                                puntosDisponibles = puntosActuales,
                                puntosGastados = puntosGastados
                            )
                        }

                    Resource.Success(
                        SyncSummary(
                            successful = bulkResponse.successful,
                            failed = bulkResponse.failed
                        )
                    )
                },
                onFailure = { error -> mapRemoteError(error) }
            )
        } catch (e: Exception) {
            Resource.Error("Exception occurred: ${e.message}")
        }
    }

    override suspend fun postPendingCanjearRecompensas(gemaId: Int): Resource<Unit> {
        return try {
            val pendingRecompensas = gemaDao.getPendingUpdateRecompensas()

            if (pendingRecompensas.isEmpty()) {
                return Resource.Success(Unit)
            }

            for (recompensa in pendingRecompensas) {
                val remoteId = recompensa.remoteId ?: continue
                val canjearRequest = CanjearRecompensaRequest(
                    recompensaId = remoteId,
                    gemaId = gemaId
                )

                val result = remoteDataSource.canjearRecompensa(canjearRequest)
                result.fold(
                    onSuccess = { canjearResponse ->
                        val updatedRecompensa = recompensa.copy(isPendingUpdate = false)
                        gemaDao.upsertRecompensa(updatedRecompensa)

                        if (canjearResponse.puntosRestantes != null) {
                            val puntosGastados = authPreferencesManager.puntosGastados.first() ?: 0
                            authPreferencesManager.updatePuntos(
                                puntosDisponibles = canjearResponse.puntosRestantes,
                                puntosGastados = puntosGastados
                            )
                        }
                    },
                    onFailure = { error ->
                        return when (error) {
                            is ApiException.HttpError ->
                                Resource.Error("Failed to canjear recompensa: ${error.errorBody ?: error.httpMessage}")
                            is ApiException.EmptyBody -> Resource.Success(Unit)
                            else -> Resource.Error("Exception occurred: ${error.message}")
                        }
                    }
                )
            }
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Exception occurred: ${e.message}")
        }
    }

    private fun <T> mapRemoteError(error: Throwable): Resource<T> = when (error) {
        is ApiException.EmptyBody -> Resource.Error(ERROR_NULL_RESPONSE_BODY)
        is ApiException.HttpError -> Resource.Error("API call failed: ${error.errorBody ?: error.httpMessage}")
        else -> Resource.Error("Exception occurred: ${error.message}")
    }
}
