package com.sagrd.tasktally.domain.usecases.zona

import com.sagrd.tasktally.domain.repository.ZonaRepository
import javax.inject.Inject

class UpdateZoneNameLocalUseCase @Inject constructor(
    private val repository: ZonaRepository
) {
    suspend operator fun invoke(zoneId: Int, newName: String) {
        require(newName.isNotBlank()) { "El nombre de la zona no puede estar vacío" }
        repository.updateZoneName(zoneId, newName.trim())
    }
}
