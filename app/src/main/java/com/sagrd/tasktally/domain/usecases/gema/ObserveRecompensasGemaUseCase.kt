package com.sagrd.tasktally.domain.usecases.gema

import com.sagrd.tasktally.domain.repository.GemaRepository
import javax.inject.Inject

class ObserveRecompensasGemaUseCase @Inject constructor(private val repository: GemaRepository) {
    operator fun invoke(zonaId: String) = repository.observeRecompensas(zonaId)
}
