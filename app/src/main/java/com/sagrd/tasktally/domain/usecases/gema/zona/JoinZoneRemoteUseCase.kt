package com.sagrd.tasktally.domain.usecases.gema.zona

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.JoinZoneResult
import com.sagrd.tasktally.domain.repository.ZonaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class JoinZoneRemoteUseCase @Inject constructor(
    private val zonaRepository: ZonaRepository
) {
    operator fun invoke(gemaId: Int, zoneCode: String): Flow<Resource<JoinZoneResult>> = flow {
        if (gemaId <= 0) {
            emit(Resource.Error("ID de gema inválido"))
            return@flow
        }

        val normalizedCode = zoneCode.trim().uppercase()
        if (normalizedCode.isBlank()) {
            emit(Resource.Error("El código de zona no puede estar vacío"))
            return@flow
        }

        if (normalizedCode.length < 3) {
            emit(Resource.Error("El código de zona debe tener al menos 3 caracteres"))
            return@flow
        }

        emit(Resource.Loading())
        emit(zonaRepository.joinZone(gemaId, normalizedCode))
    }
}
