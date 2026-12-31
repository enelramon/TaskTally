package edu.ucne.tasktally.domain.usecases.mentor

import edu.ucne.tasktally.domain.common.Resource
import edu.ucne.tasktally.domain.repository.MentorRepository
import javax.inject.Inject

class GetTareasRecompensasMentorRemoteUseCase @Inject constructor(
    private val repo: MentorRepository
) {
    suspend operator fun invoke(mentorId: Int): Resource<Unit> {
        return try {
            when (val result = repo.getTareasRecompensasMentor(mentorId)) {
                is Resource.Success -> Resource.Success(Unit)
                is Resource.Error -> result
                is Resource.Loading -> Resource.Loading()
            }
        } catch (e: Exception) {
            Resource.Error("Error en sincronización: ${e.message}")
        }
    }
}
