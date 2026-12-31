package com.sagrd.tasktally.domain.usecases.gema

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaGema
import com.sagrd.tasktally.domain.repository.GemaRepository
import javax.inject.Inject

class CanjearRecompensaUseCase @Inject constructor(private val repository: GemaRepository) {
    suspend operator fun invoke(
        zonaId: String,
        gemaId: String,
        recompensa: RecompensaGema,
        saldo: Int
    ): Resource<Unit> {
        if (recompensa.precio <= 0) return Resource.Error("El precio de la recompensa no es válido.")
        if (saldo < recompensa.precio) {
            return Resource.Error(
                "No tienes suficientes puntos. Necesitas ${recompensa.precio} y tienes $saldo."
            )
        }
        return repository.canjearRecompensa(zonaId, gemaId, recompensa)
    }
}
