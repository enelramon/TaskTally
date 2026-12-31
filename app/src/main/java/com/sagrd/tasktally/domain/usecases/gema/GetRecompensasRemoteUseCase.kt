package com.sagrd.tasktally.domain.usecases.gema

import com.sagrd.tasktally.domain.repository.GemaRepository
import javax.inject.Inject

class GetRecompensasRemoteUseCase @Inject constructor(
    private val repo: GemaRepository
) {
    suspend operator fun invoke(gemaId: Int) = repo.getRecompensasRemote(gemaId)
}
