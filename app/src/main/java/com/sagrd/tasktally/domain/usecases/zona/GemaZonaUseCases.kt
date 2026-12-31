package com.sagrd.tasktally.domain.usecases.zona

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.repository.ZonaRepository
import javax.inject.Inject

class CrearGemaUseCase @Inject constructor(private val repository: ZonaRepository) {
    suspend operator fun invoke(zonaId: String, nombre: String): Resource<Unit> {
        val limpio = nombre.trim()
        if (limpio.isEmpty() || limpio.length > 80) {
            return Resource.Error("El nombre debe tener entre 1 y 80 caracteres.")
        }
        return repository.createGema(zonaId, limpio)
    }
}

class CrearInvitacionQrUseCase @Inject constructor(private val repository: ZonaRepository) {
    suspend operator fun invoke(zonaId: String, gemaId: String) =
        repository.createInvitacionQr(zonaId, gemaId)
}

class DesvincularGemaUseCase @Inject constructor(private val repository: ZonaRepository) {
    suspend operator fun invoke(zonaId: String, gemaId: String) =
        repository.desvincularGema(zonaId, gemaId)
}

class DesactivarGemaUseCase @Inject constructor(private val repository: ZonaRepository) {
    suspend operator fun invoke(zonaId: String, gemaId: String) =
        repository.desactivarGema(zonaId, gemaId)
}
