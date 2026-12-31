package com.sagrd.tasktally.domain.usecases.gema.tienda

import com.sagrd.tasktally.domain.models.RecompensaGema
import com.sagrd.tasktally.domain.repository.GemaRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class GetRecompensasGemaUseCase @Inject constructor(
    private val repo: GemaRepository
) {
    suspend operator fun invoke(): List<RecompensaGema> {
        return repo.observeRecompensas().first().filter { !it.canjeada }
    }
}