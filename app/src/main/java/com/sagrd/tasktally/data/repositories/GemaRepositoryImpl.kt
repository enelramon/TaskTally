package com.sagrd.tasktally.data.repositories

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch
import com.sagrd.tasktally.data.firebase.FirestorePaths
import com.sagrd.tasktally.data.firebase.mapper.EjecucionFirestoreMapper
import com.sagrd.tasktally.data.firebase.mapper.GemaFirestoreMapper
import com.sagrd.tasktally.data.firebase.mapper.RecompensaFirestoreMapper
import com.sagrd.tasktally.data.firebase.mapper.TareaFirestoreMapper
import com.sagrd.tasktally.data.firebase.observar
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.AlcanceTarea
import com.sagrd.tasktally.domain.models.EstadoEjecucion
import com.sagrd.tasktally.domain.models.RecompensaGema
import com.sagrd.tasktally.domain.models.TareaGema
import com.sagrd.tasktally.domain.repository.GemaRepository
import com.sagrd.tasktally.domain.usecases.tarea.ConstruirTareasDelDia
import com.sagrd.tasktally.domain.usecases.tarea.PeriodoCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import timber.log.Timber
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GemaRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : GemaRepository {

    private val _rechazo = MutableStateFlow<String?>(null)
    override val rechazo: StateFlow<String?> = _rechazo.asStateFlow()

    override fun rechazoAtendido() {
        _rechazo.value = null
    }

    override fun observeTareasDelDia(
        zonaId: String,
        gemaId: String,
        fecha: LocalDate
    ): Flow<List<TareaGema>> {
        val zona = zona(zonaId)
        return combine(
            zona.collection(FirestorePaths.TAREAS).whereEqualTo("activa", true).observar(),
            zona.collection(FirestorePaths.EJECUCIONES)
                .whereIn("periodo", PeriodoCalculator.periodosVigentes(fecha))
                .observar(),
            zona.collection(FirestorePaths.GEMAS).observar()
        ) { tareas, ejecuciones, gemas ->
            ConstruirTareasDelDia(
                tareas = tareas.documents.mapNotNull(TareaFirestoreMapper::fromSnapshot),
                ejecuciones = ejecuciones.documents.mapNotNull(EjecucionFirestoreMapper::fromSnapshot),
                nombresGemas = gemas.documents
                    .mapNotNull { GemaFirestoreMapper.fromSnapshot(it, zonaId) }
                    .associate { it.gemaId to it.nombre },
                gemaId = gemaId,
                fecha = fecha
            )
        }
    }

    override suspend fun iniciarTarea(zonaId: String, gemaId: String, tarea: TareaGema): Resource<Unit> =
        enviar(mensajeRechazo(tarea)) { batch ->
            batch.set(
                ejecucionRef(zonaId, gemaId, tarea),
                ejecucionMap(gemaId, tarea, EstadoEjecucion.EN_PROGRESO)
            )
        }

    override suspend fun completarTarea(zonaId: String, gemaId: String, tarea: TareaGema): Resource<Unit> {
        val ejecucion = ejecucionRef(zonaId, gemaId, tarea)
        return enviar(mensajeRechazo(tarea)) { batch ->
            batch.set(ejecucion, ejecucionMap(gemaId, tarea, EstadoEjecucion.COMPLETADA))
            batch.update(
                gemaRef(zonaId, gemaId),
                mapOf(
                    GemaFirestoreMapper.Fields.PUNTOS_DISPONIBLES to FieldValue.increment(tarea.puntos.toLong()),
                    GemaFirestoreMapper.Fields.ULTIMA_OPERACION_TIPO to "completar",
                    GemaFirestoreMapper.Fields.ULTIMA_OPERACION_ID to ejecucion.id,
                    GemaFirestoreMapper.Fields.UPDATED_AT to FieldValue.serverTimestamp()
                )
            )
        }
    }

    override fun observeRecompensas(zonaId: String): Flow<List<RecompensaGema>> =
        zona(zonaId).collection(FirestorePaths.RECOMPENSAS)
            .whereEqualTo("disponible", true)
            .observar()
            .map { query ->
                query.documents.mapNotNull(RecompensaFirestoreMapper::fromSnapshot)
                    .sortedBy { it.precio }
                    .map(RecompensaFirestoreMapper::toGema)
            }

    override suspend fun canjearRecompensa(
        zonaId: String,
        gemaId: String,
        recompensa: RecompensaGema
    ): Resource<Unit> {
        val canje = zona(zonaId).collection(FirestorePaths.CANJES).document()
        return enviar("No se pudo canjear \"${recompensa.titulo}\". Revisa tu saldo.") { batch ->
            batch.set(
                canje,
                mapOf(
                    "gemaId" to gemaId,
                    "recompensaId" to recompensa.recompensaId,
                    "precio" to recompensa.precio,
                    "fecha" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                gemaRef(zonaId, gemaId),
                mapOf(
                    GemaFirestoreMapper.Fields.PUNTOS_DISPONIBLES to FieldValue.increment(-recompensa.precio.toLong()),
                    GemaFirestoreMapper.Fields.PUNTOS_GASTADOS to FieldValue.increment(recompensa.precio.toLong()),
                    GemaFirestoreMapper.Fields.ULTIMA_OPERACION_TIPO to "canje",
                    GemaFirestoreMapper.Fields.ULTIMA_OPERACION_ID to canje.id,
                    GemaFirestoreMapper.Fields.UPDATED_AT to FieldValue.serverTimestamp()
                )
            )
        }
    }

    private fun zona(zonaId: String): DocumentReference =
        firestore.collection(FirestorePaths.ZONAS).document(zonaId)

    private fun gemaRef(zonaId: String, gemaId: String) =
        zona(zonaId).collection(FirestorePaths.GEMAS).document(gemaId)

    private fun ejecucionRef(zonaId: String, gemaId: String, tarea: TareaGema) =
        zona(zonaId).collection(FirestorePaths.EJECUCIONES).document(
            PeriodoCalculator.ejecucionId(tarea.alcance, tarea.tareaId, tarea.periodo, gemaId)
        )

    private fun ejecucionMap(gemaId: String, tarea: TareaGema, estado: EstadoEjecucion) =
        EjecucionFirestoreMapper.toMap(tarea.tareaId, tarea.periodo, gemaId, estado, tarea.puntos)

    private fun mensajeRechazo(tarea: TareaGema): String =
        if (tarea.alcance == AlcanceTarea.COMPARTIDA) {
            "Otra Gema ya tomó la tarea \"${tarea.titulo}\"."
        } else {
            "No se pudo guardar la tarea \"${tarea.titulo}\"."
        }

    /** No espera al servidor: offline el batch queda en cola y un rechazo llega por [rechazo]. */
    private fun enviar(mensajeRechazo: String, preparar: (WriteBatch) -> Unit): Resource<Unit> = try {
        val batch = firestore.batch()
        preparar(batch)
        batch.commit().addOnFailureListener { error ->
            Timber.w(error, "Batch rechazado")
            _rechazo.value = mensajeRechazo
        }
        Resource.Success(Unit)
    } catch (e: Exception) {
        Timber.e(e, "No se pudo preparar el batch")
        Resource.Error("No se pudo guardar el cambio.")
    }
}
