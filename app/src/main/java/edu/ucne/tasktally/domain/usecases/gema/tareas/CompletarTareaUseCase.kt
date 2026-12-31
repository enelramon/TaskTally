package edu.ucne.tasktally.domain.usecases.gema.tareas

import edu.ucne.tasktally.domain.repository.GemaRepository
import javax.inject.Inject

class CompletarTareaUseCase @Inject constructor(
    private val repo: GemaRepository
) {
    suspend operator fun invoke(tareaId: String, gemaId: Int) {
        require(tareaId.isNotBlank()) { "ID de tarea inválido" }
        require(gemaId > 0) { "ID de gema inválido" }
        repo.completarTareaGema(gemaId, tareaId)
    }
}
