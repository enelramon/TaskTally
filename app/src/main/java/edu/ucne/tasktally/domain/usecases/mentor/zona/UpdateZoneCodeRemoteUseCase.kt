package edu.ucne.tasktally.domain.usecases.mentor.zona

import edu.ucne.tasktally.domain.common.Resource
import edu.ucne.tasktally.domain.repository.ZonaRepository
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
