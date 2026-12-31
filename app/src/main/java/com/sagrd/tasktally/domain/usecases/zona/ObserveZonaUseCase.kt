package com.sagrd.tasktally.domain.usecases.zona

import com.sagrd.tasktally.domain.models.Zona
import com.sagrd.tasktally.domain.repository.ZonaRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveZonaUseCase @Inject constructor(
    private val repository: ZonaRepository
) {
    operator fun invoke(zonaId: String): Flow<Zona?> = repository.observeZona(zonaId)
}
