package com.sagrd.tasktally.domain.usecases.zona

import com.sagrd.tasktally.domain.models.Zona
import com.sagrd.tasktally.domain.repository.ZonaRepository
import javax.inject.Inject

class UpsertZonaLocalUseCase @Inject constructor(
    private val repository: ZonaRepository
) {
    suspend operator fun invoke(zona: Zona) = repository.upsert(zona)
}
