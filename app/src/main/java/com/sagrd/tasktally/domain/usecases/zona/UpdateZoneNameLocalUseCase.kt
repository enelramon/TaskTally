package com.sagrd.tasktally.domain.usecases.zona

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.repository.ZonaRepository
import javax.inject.Inject

class UpdateZoneNameLocalUseCase @Inject constructor(
    private val repository: ZonaRepository
) {
    suspend operator fun invoke(zoneId: String, newName: String): Resource<Unit> {
        if (zoneId.isBlank()) {
            return Resource.Error("Identificador de zona inválido.")
        }
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            return Resource.Error("El nombre de la zona no puede estar vacío.")
        }
        return repository.updateZoneName(zoneId, trimmed)
    }
}
