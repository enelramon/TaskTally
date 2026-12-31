package com.sagrd.tasktally.domain.repository

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.models.TareaMentor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface MentorRepository {
    fun observeTareas(zonaId: String): Flow<List<TareaMentor>>
    suspend fun getTarea(zonaId: String, tareaId: String): TareaMentor?
    suspend fun saveTarea(zonaId: String, tarea: TareaMentor): Resource<Unit>
    suspend fun deleteTarea(zonaId: String, tareaId: String): Resource<Unit>

    fun observeRecompensas(zonaId: String): Flow<List<RecompensaMentor>>
    suspend fun getRecompensa(zonaId: String, recompensaId: String): RecompensaMentor?
    suspend fun saveRecompensa(zonaId: String, recompensa: RecompensaMentor): Resource<Unit>
    suspend fun deleteRecompensa(zonaId: String, recompensaId: String): Resource<Unit>

    /** Último cambio rechazado por el servidor (las escrituras no esperan respuesta). */
    val rechazo: StateFlow<String?>
    fun rechazoAtendido()
}
