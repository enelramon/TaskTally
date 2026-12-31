package com.sagrd.tasktally.domain.usecases.mentor.zona

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.repository.ZonaRepository
import javax.inject.Inject

class UpdateZoneCodeRemoteUseCase @Inject constructor(
    private val repository: ZonaRepository
) {
    suspend operator fun invoke(zoneId: Int, mentorId: Int): Resource<String> {
        if (zoneId <= 0 || mentorId <= 0) {
            return Resource.Error("Identificadores de zona o mentor inválidos")
        }
        return repository.updateZoneCodeRemote(zoneId, mentorId)
    }
}
