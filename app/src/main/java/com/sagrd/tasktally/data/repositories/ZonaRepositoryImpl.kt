package com.sagrd.tasktally.data.repositories

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.sagrd.tasktally.data.firebase.mapper.GemaFirestoreMapper
import com.sagrd.tasktally.data.firebase.mapper.ZonaFirestoreMapper
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.Gema
import com.sagrd.tasktally.domain.models.JoinZoneResult
import com.sagrd.tasktally.domain.models.Zona
import com.sagrd.tasktally.domain.repository.ZonaRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ZonaRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : ZonaRepository {

    override fun observeZona(zonaId: String): Flow<Zona?> {
        if (zonaId.isBlank()) return flowOf(null)
        return combine(
            observeZonaDocument(zonaId),
            observeGemas(zonaId)
        ) { zonaBase, gemas ->
            zonaBase?.copy(gemas = gemas)
        }
    }

    private fun observeZonaDocument(zonaId: String): Flow<Zona?> = callbackFlow {
        val docRef = firestore.collection(COLLECTION_ZONAS).document(zonaId)
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Timber.w(error, "Error escuchando zona %s", zonaId)
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                trySend(null)
            } else {
                trySend(ZonaFirestoreMapper.fromSnapshot(snapshot))
            }
        }
        awaitClose { registration.remove() }
    }

    private fun observeGemas(zonaId: String): Flow<List<Gema>> = callbackFlow {
        val gemasRef = firestore
            .collection(COLLECTION_ZONAS)
            .document(zonaId)
            .collection(SUBCOLLECTION_GEMAS)

        val registration = gemasRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Timber.w(error, "Error escuchando gemas de zona %s", zonaId)
                return@addSnapshotListener
            }
            val gemas = snapshot?.documents
                ?.mapNotNull { GemaFirestoreMapper.fromSnapshot(it, zonaId) }
                ?: emptyList()
            trySend(gemas)
        }
        awaitClose { registration.remove() }
    }

    override suspend fun getZona(zonaId: String): Resource<Zona> {
        if (zonaId.isBlank()) {
            return Resource.Error("Identificador de zona inválido.")
        }
        return try {
            val zonaRef = firestore.collection(COLLECTION_ZONAS).document(zonaId)
            val zonaSnap = zonaRef.get().await()
            if (!zonaSnap.exists()) {
                return Resource.Error("No se encontró la zona.")
            }
            val gemasSnap = zonaRef.collection(SUBCOLLECTION_GEMAS).get().await()
            val gemas = gemasSnap.documents.mapNotNull { GemaFirestoreMapper.fromSnapshot(it, zonaId) }
            val zona = ZonaFirestoreMapper.fromSnapshot(zonaSnap, gemas)
                ?: return Resource.Error("Datos de zona incompletos.")
            Resource.Success(zona)
        } catch (e: FirebaseFirestoreException) {
            Timber.w(e, "Error obteniendo zona %s", zonaId)
            Resource.Error(
                when (e.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED -> "No tienes permiso para acceder a esta zona."
                    FirebaseFirestoreException.Code.UNAVAILABLE -> "Sin conexión con Firestore."
                    else -> "No se pudo cargar la zona: ${e.localizedMessage ?: "intenta de nuevo"}"
                }
            )
        } catch (e: Exception) {
            Timber.e(e, "Error inesperado obteniendo zona %s", zonaId)
            Resource.Error("Error inesperado al cargar la zona.")
        }
    }

    override suspend fun updateZoneName(zonaId: String, newName: String): Resource<Unit> {
        if (zonaId.isBlank()) {
            return Resource.Error("Identificador de zona inválido.")
        }
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            return Resource.Error("El nombre de la zona no puede estar vacío.")
        }

        // Escritura offline-first: no hacer .await() bloqueante.
        firestore.collection(COLLECTION_ZONAS)
            .document(zonaId)
            .update(ZonaFirestoreMapper.toUpdateNameMap(trimmed))
            .addOnFailureListener { error ->
                Timber.w(error, "No se pudo actualizar el nombre de la zona %s", zonaId)
            }

        return Resource.Success(Unit)
    }

    override suspend fun joinZone(gemaId: Int, zoneCode: String): Resource<JoinZoneResult> =
        Resource.Error(QR_MIGRATION_MESSAGE)

    override suspend fun leaveZone(gemaId: Int): Resource<Unit> =
        Resource.Error(QR_MIGRATION_MESSAGE)

    private companion object {
        const val COLLECTION_ZONAS = "zonas"
        const val SUBCOLLECTION_GEMAS = "gemas"
        const val QR_MIGRATION_MESSAGE = "La vinculación de Gemas se realiza mediante código QR."
    }
}
