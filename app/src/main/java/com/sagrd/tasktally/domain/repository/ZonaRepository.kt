package com.sagrd.tasktally.domain.repository

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.JoinZoneResult
import com.sagrd.tasktally.domain.models.Zona
import kotlinx.coroutines.flow.Flow

interface ZonaRepository {
    fun observeZona(zonaId: String): Flow<Zona?>
    suspend fun getZona(zonaId: String): Resource<Zona>
    suspend fun updateZoneName(zonaId: String, newName: String): Resource<Unit>

    // Temporal hasta Fase 4 (cuando se retire ZoneAccessScreen)
    suspend fun joinZone(gemaId: Int, zoneCode: String): Resource<JoinZoneResult>
    suspend fun leaveZone(gemaId: Int): Resource<Unit>
}
