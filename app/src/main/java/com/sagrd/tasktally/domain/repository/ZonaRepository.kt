package com.sagrd.tasktally.domain.repository

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.QrInvitationPayload
import com.sagrd.tasktally.domain.models.Zona
import kotlinx.coroutines.flow.Flow

interface ZonaRepository {
    fun observeZona(zonaId: String): Flow<Zona?>
    suspend fun updateZoneName(zonaId: String, newName: String): Resource<Unit>
    suspend fun createGema(zonaId: String, nombre: String): Resource<Unit>
    /** Requiere conexión: el QR solo sirve si la invitación ya está en el servidor. */
    suspend fun createInvitacionQr(zonaId: String, gemaId: String): Resource<QrInvitationPayload>
    suspend fun desvincularGema(zonaId: String, gemaId: String): Resource<Unit>
    suspend fun desactivarGema(zonaId: String, gemaId: String): Resource<Unit>
}
