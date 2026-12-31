package com.sagrd.tasktally.data.repositories

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.sagrd.tasktally.data.firebase.FirestorePaths
import com.sagrd.tasktally.data.firebase.mapper.RecompensaFirestoreMapper
import com.sagrd.tasktally.data.firebase.mapper.TareaFirestoreMapper
import com.sagrd.tasktally.data.firebase.observar
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.repository.MentorRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MentorRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : MentorRepository {

    private val _rechazo = MutableStateFlow<String?>(null)
    override val rechazo: StateFlow<String?> = _rechazo.asStateFlow()

    override fun rechazoAtendido() {
        _rechazo.value = null
    }

    override fun observeTareas(zonaId: String): Flow<List<TareaMentor>> =
        coleccion(zonaId, FirestorePaths.TAREAS)
            .whereEqualTo("activa", true)
            .observar()
            .map { query ->
                query.documents.mapNotNull(TareaFirestoreMapper::fromSnapshot)
                    .sortedBy { it.titulo.lowercase() }
            }

    override suspend fun getTarea(zonaId: String, tareaId: String): TareaMentor? =
        TareaFirestoreMapper.fromSnapshot(
            coleccion(zonaId, FirestorePaths.TAREAS).document(tareaId).get().await()
        )

    override suspend fun saveTarea(zonaId: String, tarea: TareaMentor): Resource<Unit> {
        val coleccion = coleccion(zonaId, FirestorePaths.TAREAS)
        return escribir("No se pudo guardar la tarea.") {
            if (tarea.tareaId.isBlank()) {
                coleccion.document().set(TareaFirestoreMapper.toMap(tarea, esNueva = true))
            } else {
                coleccion.document(tarea.tareaId).update(TareaFirestoreMapper.toMap(tarea, esNueva = false))
            }
        }
    }

    override suspend fun deleteTarea(zonaId: String, tareaId: String): Resource<Unit> =
        escribir("No se pudo eliminar la tarea.") {
            coleccion(zonaId, FirestorePaths.TAREAS).document(tareaId)
                .update(TareaFirestoreMapper.toDeleteMap())
        }

    override fun observeRecompensas(zonaId: String): Flow<List<RecompensaMentor>> =
        coleccion(zonaId, FirestorePaths.RECOMPENSAS)
            .whereEqualTo("disponible", true)
            .observar()
            .map { query ->
                query.documents.mapNotNull(RecompensaFirestoreMapper::fromSnapshot)
                    .sortedBy { it.precio }
            }

    override suspend fun getRecompensa(zonaId: String, recompensaId: String): RecompensaMentor? =
        RecompensaFirestoreMapper.fromSnapshot(
            coleccion(zonaId, FirestorePaths.RECOMPENSAS).document(recompensaId).get().await()
        )

    override suspend fun saveRecompensa(zonaId: String, recompensa: RecompensaMentor): Resource<Unit> {
        val coleccion = coleccion(zonaId, FirestorePaths.RECOMPENSAS)
        return escribir("No se pudo guardar la recompensa.") {
            if (recompensa.recompensaId.isBlank()) {
                coleccion.document().set(RecompensaFirestoreMapper.toMap(recompensa, esNueva = true))
            } else {
                coleccion.document(recompensa.recompensaId)
                    .update(RecompensaFirestoreMapper.toMap(recompensa, esNueva = false))
            }
        }
    }

    override suspend fun deleteRecompensa(zonaId: String, recompensaId: String): Resource<Unit> =
        escribir("No se pudo eliminar la recompensa.") {
            coleccion(zonaId, FirestorePaths.RECOMPENSAS).document(recompensaId)
                .update(RecompensaFirestoreMapper.toDeleteMap())
        }

    private fun coleccion(zonaId: String, nombre: String): CollectionReference =
        firestore.collection(FirestorePaths.ZONAS).document(zonaId).collection(nombre)

    /** Escritura offline-first: no espera al servidor; un rechazo posterior llega por [rechazo]. */
    private fun escribir(mensaje: String, operacion: () -> Task<Void>): Resource<Unit> = try {
        operacion().addOnFailureListener { error ->
            Timber.w(error, "Escritura rechazada: %s", mensaje)
            _rechazo.value = mensaje
        }
        Resource.Success(Unit)
    } catch (e: Exception) {
        Timber.e(e, mensaje)
        Resource.Error(mensaje)
    }
}
