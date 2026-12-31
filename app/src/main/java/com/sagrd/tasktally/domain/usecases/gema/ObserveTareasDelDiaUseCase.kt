package com.sagrd.tasktally.domain.usecases.gema

import com.sagrd.tasktally.domain.repository.GemaRepository
import java.time.LocalDate
import javax.inject.Inject

class ObserveTareasDelDiaUseCase @Inject constructor(private val repository: GemaRepository) {
    operator fun invoke(zonaId: String, gemaId: String, fecha: LocalDate = LocalDate.now()) =
        repository.observeTareasDelDia(zonaId, gemaId, fecha)
}
