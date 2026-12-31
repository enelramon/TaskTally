package com.sagrd.tasktally.domain.usecases.gema

import com.sagrd.tasktally.domain.repository.GemaRepository
import javax.inject.Inject

class ObserveRechazoGemaUseCase @Inject constructor(private val repository: GemaRepository) {
    operator fun invoke() = repository.rechazo
    fun atendido() = repository.rechazoAtendido()
}
