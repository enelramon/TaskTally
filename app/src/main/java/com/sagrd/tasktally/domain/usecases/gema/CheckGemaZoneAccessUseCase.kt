package com.sagrd.tasktally.domain.usecases.gema

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.repository.ZonaRepository
import javax.inject.Inject

class CheckGemaZoneAccessUseCase @Inject constructor(
    private val zonaRepository: ZonaRepository
) {
    suspend operator fun invoke(zoneId: String): Resource<Boolean> {
        if (zoneId.isBlank()) return Resource.Success(false)
        return when (val result = zonaRepository.getZona(zoneId)) {
            is Resource.Success -> Resource.Success(result.data != null)
            is Resource.Error -> Resource.Error(result.message ?: "Error al verificar acceso a la zona")
            is Resource.Loading -> Resource.Loading()
        }
    }
}
