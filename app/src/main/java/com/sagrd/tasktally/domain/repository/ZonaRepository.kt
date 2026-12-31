package com.sagrd.tasktally.domain.repository

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.JoinZoneResult
import com.sagrd.tasktally.domain.models.Zona
import kotlinx.coroutines.flow.Flow

interface ZonaRepository {
    fun observeZonas(): Flow<List<Zona>>
    suspend fun getZona(id: Int?): Zona?
    suspend fun getZonaByMentor(mentorId: String): Zona?
    suspend fun getZonaByJoinCode(joinCode: String): Zona?
    suspend fun upsert(zona: Zona): Int
    suspend fun delete(zona: Zona)
    suspend fun deleteById(id: Int)

    suspend fun updateZoneName(zoneId: Int, newName: String)
    suspend fun updateZoneCode(zoneId: Int, newJoinCode: String)

    suspend fun getZoneInfoMentor(mentorId: Int, zoneId: Int): Resource<Zona>
    suspend fun getZoneInfoGema(gemaId: Int, zoneId: Int): Resource<Zona>
    suspend fun joinZone(gemaId: Int, zoneCode: String): Resource<JoinZoneResult>
    suspend fun leaveZone(gemaId: Int): Resource<Unit>
    suspend fun updateZoneCodeRemote(zoneId: Int, mentorId: Int): Resource<String>
}
