package com.sagrd.tasktally.domain.usecases.gema.zona

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.repository.ZonaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class LeaveZoneRemoteUseCase @Inject constructor(
    private val zonaRepository: ZonaRepository
) {
    operator fun invoke(gemaId: Int): Flow<Resource<Unit>> = flow {
        if (gemaId <= 0) {
            emit(Resource.Error("ID de gema invalido"))
            return@flow
        }

        emit(Resource.Loading())
        emit(zonaRepository.leaveZone(gemaId))
    }
}
