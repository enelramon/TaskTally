package com.sagrd.tasktally.domain.usecases.gema.tienda

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.repository.GemaRepository
import javax.inject.Inject

class CanjearRecompensaUseCase @Inject constructor(
    private val repo: GemaRepository
) {
    suspend operator fun invoke(recompensaId: String, gemaId: Int): Resource<Unit> {
        if (recompensaId.isBlank()) {
            return Resource.Error("ID de recompensa inválido")
        }
        if (gemaId <= 0) {
            return Resource.Error("ID de gema inválido")
        }
        return repo.canjearRecompensa(recompensaId, gemaId)
    }
}
