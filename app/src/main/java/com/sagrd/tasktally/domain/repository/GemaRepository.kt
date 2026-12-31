package com.sagrd.tasktally.domain.repository

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaGema
import com.sagrd.tasktally.domain.models.TareaGema
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

interface GemaRepository {
    fun observeTareasDelDia(zonaId: String, gemaId: String, fecha: LocalDate): Flow<List<TareaGema>>
    suspend fun iniciarTarea(zonaId: String, gemaId: String, tarea: TareaGema): Resource<Unit>
    suspend fun completarTarea(zonaId: String, gemaId: String, tarea: TareaGema): Resource<Unit>
    fun observeRecompensas(zonaId: String): Flow<List<RecompensaGema>>
    suspend fun canjearRecompensa(zonaId: String, gemaId: String, recompensa: RecompensaGema): Resource<Unit>

    /** Último cambio rechazado por el servidor al sincronizar. */
    val rechazo: StateFlow<String?>
    fun rechazoAtendido()
}
