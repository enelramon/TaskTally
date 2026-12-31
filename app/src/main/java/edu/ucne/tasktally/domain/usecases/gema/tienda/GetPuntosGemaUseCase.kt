package edu.ucne.tasktally.domain.usecases.gema.tienda

import edu.ucne.tasktally.domain.repository.AuthRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class GetPuntosGemaUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(gemaId: Int, zoneId: Int): Int {
        return authRepository.getCurrentUser().first().puntosDisponibles ?: 0
    }
}
