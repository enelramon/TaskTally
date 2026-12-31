package com.sagrd.tasktally.data.repositories

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.sagrd.tasktally.data.firebase.mapper.GemaFirestoreMapper
import com.sagrd.tasktally.data.firebase.mapper.ZonaFirestoreMapper
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.Gema
import com.sagrd.tasktally.domain.models.Zona
import com.sagrd.tasktally.domain.repository.ZonaRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.sagrd.tasktally.data.firebase.FirestorePaths
import com.sagrd.tasktally.domain.models.QrInvitationPayload
import java.security.SecureRandom
import java.util.Base64
import java.util.Date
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

    override suspend fun createGema(zonaId: String, nombre: String): Resource<Unit> {
        if (zonaId.isBlank()) return Resource.Error("Identificador de zona inválido.")
        gemas(zonaId).document()
            .set(GemaFirestoreMapper.toCreateMap(nombre))
            .addOnFailureListener { Timber.w(it, "No se pudo crear la Gema") }
        return Resource.Success(Unit)
    }

    override suspend fun createInvitacionQr(zonaId: String, gemaId: String): Resource<QrInvitationPayload> {
        val token = nuevoToken()
        val expira = Timestamp(Date(System.currentTimeMillis() + VIGENCIA_INVITACION_MS))
        return try {
            withTimeout(TIMEOUT_SERVIDOR_MS) {
                firestore.collection(FirestorePaths.INVITACIONES).document(token)
                    .set(
                        mapOf(
                            "zonaId" to zonaId,
                            "gemaId" to gemaId,
                            "expiraEn" to expira,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }
            Resource.Success(QrInvitationPayload(zonaId, gemaId, token))
        } catch (e: TimeoutCancellationException) {
            Timber.w(e, "Sin respuesta al crear la invitación")
            Resource.Error("Necesitas conexión a internet para generar el QR.")
        } catch (e: FirebaseFirestoreException) {
            Timber.w(e, "No se pudo crear la invitación")
            Resource.Error("No se pudo generar el QR. Intenta de nuevo.")
        }
    }

    override suspend fun desvincularGema(zonaId: String, gemaId: String): Resource<Unit> =
        actualizarGema(zonaId, gemaId, mapOf(GemaFirestoreMapper.Fields.DISPOSITIVO_UID to null))

    override suspend fun desactivarGema(zonaId: String, gemaId: String): Resource<Unit> =
        actualizarGema(
            zonaId,
            gemaId,
            mapOf(
                GemaFirestoreMapper.Fields.ACTIVO to false,
                GemaFirestoreMapper.Fields.DISPOSITIVO_UID to null
            )
        )

    private fun actualizarGema(zonaId: String, gemaId: String, cambios: Map<String, Any?>): Resource<Unit> {
        if (zonaId.isBlank() || gemaId.isBlank()) return Resource.Error("Identificador inválido.")
        gemas(zonaId).document(gemaId)
            .update(cambios + (GemaFirestoreMapper.Fields.UPDATED_AT to FieldValue.serverTimestamp()))
            .addOnFailureListener { Timber.w(it, "No se pudo actualizar la Gema %s", gemaId) }
        return Resource.Success(Unit)
    }

    private fun gemas(zonaId: String) =
        firestore.collection(COLLECTION_ZONAS).document(zonaId).collection(SUBCOLLECTION_GEMAS)

    private fun nuevoToken(): String {
        val bytes = ByteArray(TOKEN_BYTES).also(SecureRandom()::nextBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private companion object {
        const val COLLECTION_ZONAS = "zonas"
        const val SUBCOLLECTION_GEMAS = "gemas"
        const val TOKEN_BYTES = 16
        const val TIMEOUT_SERVIDOR_MS = 15_000L
        // Un minuto menos que el máximo de las reglas, por si el reloj del teléfono va adelantado.
        const val VIGENCIA_INVITACION_MS = 14 * 60 * 1000L
    }
}
