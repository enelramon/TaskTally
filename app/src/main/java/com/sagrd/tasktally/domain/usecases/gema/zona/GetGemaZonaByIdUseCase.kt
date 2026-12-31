package com.sagrd.tasktally.domain.usecases.gema.zona

import com.sagrd.tasktally.domain.repository.GemaRepository
import javax.inject.Inject

class GetGemaZonaByIdUseCase @Inject constructor(
    private val repo: GemaRepository
) {
    suspend operator fun invoke(gemaId: Int, zoneId: Int) = repo.getZoneInfo(gemaId, zoneId)
}