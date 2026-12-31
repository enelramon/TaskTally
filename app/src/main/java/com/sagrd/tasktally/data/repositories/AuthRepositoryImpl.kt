package com.sagrd.tasktally.data.repositories

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.sagrd.tasktally.data.firebase.CredentialStateClearer
import com.sagrd.tasktally.data.firebase.mapper.UsuarioFirestoreMapper
import com.sagrd.tasktally.data.firebase.mapper.UsuarioFirestoreModel
import com.sagrd.tasktally.data.firebase.mapper.ZonaFirestoreMapper
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.LoginResult
import com.sagrd.tasktally.domain.models.UserData
import com.sagrd.tasktally.domain.repository.AuthRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.mapNotNull
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.MetadataChanges
import com.sagrd.tasktally.data.firebase.FirestorePaths
import com.sagrd.tasktally.data.firebase.mapper.GemaFirestoreMapper
import com.sagrd.tasktally.data.firebase.observar
import com.sagrd.tasktally.domain.models.QrInvitationPayload
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val crashlytics: FirebaseCrashlytics,
    private val credentialStateClearer: CredentialStateClearer
) : AuthRepository {

    private fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            runCatching { crashlytics.setUserId(user?.uid ?: "") }
            trySend(user)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override fun isLoggedIn(): Flow<Boolean> =
        authStateFlow()
            .map { it != null }
            .distinctUntilChanged()

    override suspend fun signInWithGoogle(idToken: String): Resource<LoginResult> {
        val normalizedToken = idToken.trim()
        if (normalizedToken.isEmpty()) {
            return Resource.Error("Token de Google inválido.")
        }

        return try {
            val credential = GoogleAuthProvider.getCredential(normalizedToken, null)
            val user = auth.signInWithCredential(credential).await().user
                ?: return Resource.Error("No se pudo iniciar sesión con Firebase.")

            val usuario = ensureTutorProvisioned(user)
            runCatching { crashlytics.setUserId(user.uid) }

            Resource.Success(
                LoginResult(
                    userId = user.uid,
                    username = usuario.nombre,
                    role = ROLE_MENTOR
                )
            )
        } catch (e: Exception) {
            Timber.e(e, "Error al iniciar sesión con Google en Firebase")
            Resource.Error(mapFirebaseError(e))
        }
    }

    override suspend fun logout(): Resource<Unit> {
        return try {
            val flushed = runCatching {
                withTimeoutOrNull(PENDING_WRITES_TIMEOUT_MS) {
                    firestore.waitForPendingWrites().await()
                }
            }.getOrNull()
            if (flushed == null) {
                Timber.w("Timeout esperando escrituras pendientes antes del cierre de sesión")
            }
            auth.signOut()
            runCatching { crashlytics.setUserId("") }
            runCatching { credentialStateClearer.clear() }
            Resource.Success(Unit)
        } catch (e: Exception) {
            Timber.e(e, "Error al cerrar sesión")
            runCatching { auth.signOut() }
            runCatching { crashlytics.setUserId("") }
            runCatching { credentialStateClearer.clear() }
            Resource.Success(Unit)
        }
    }

    override fun getCurrentUser(): Flow<UserData> =
        authStateFlow().flatMapLatest { firebaseUser ->
            when {
                firebaseUser == null -> flowOf(UserData.EMPTY)
                !firebaseUser.isAnonymous -> observeTutorUserData(firebaseUser)
                else -> observeGemaUserData(firebaseUser)
            }
        }

    private fun observeTutorUserData(firebaseUser: FirebaseUser): Flow<UserData> = callbackFlow {
        val recoveryAttempted = AtomicBoolean(false)
        val usuarioRef = firestore.collection(COLLECTION_USUARIOS).document(firebaseUser.uid)

        val registration = usuarioRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Timber.w(error, "Error escuchando perfil de tutor %s", firebaseUser.uid)
                return@addSnapshotListener
            }

            if (snapshot != null && snapshot.exists()) {
                val model = UsuarioFirestoreMapper.fromSnapshot(snapshot)
                if (model != null) {
                    trySend(
                        UserData(
                            userId = firebaseUser.uid,
                            username = model.nombre,
                            email = firebaseUser.email,
                            role = ROLE_MENTOR,
                            mentorId = firebaseUser.uid,
                            gemaId = null,
                            zoneId = model.zonaId,
                            puntosTotales = null,
                            puntosDisponibles = null,
                            puntosGastados = null
                        )
                    )
                }
            } else if (snapshot != null && !snapshot.exists()) {
                trySend(
                    UserData(
                        userId = firebaseUser.uid,
                        username = UsuarioFirestoreMapper.normalizeTutorName(firebaseUser.displayName),
                        email = firebaseUser.email,
                        role = ROLE_MENTOR,
                        mentorId = firebaseUser.uid,
                        gemaId = null,
                        zoneId = null,
                        puntosTotales = null,
                        puntosDisponibles = null,
                        puntosGastados = null
                    )
                )
                if (recoveryAttempted.compareAndSet(false, true)) {
                    launch {
                        runCatching { ensureTutorProvisioned(firebaseUser) }
                            .onFailure {
                                Timber.w(it, "No se pudo completar el aprovisionamiento del tutor")
                            }
                    }
                }
            }
        }

        awaitClose { registration.remove() }
    }

    private fun observeGemaUserData(firebaseUser: FirebaseUser): Flow<UserData> {
        val uid = firebaseUser.uid
        val sinVinculo = UserData.EMPTY.copy(userId = uid, role = ROLE_GEMA)
        return firestore.collection(COLLECTION_VINCULOS).document(uid)
            .observar(MetadataChanges.INCLUDE)
            // Mientras el batch de vínculo no esté confirmado, las reglas aún niegan la lectura de la Gema.
            .filterNot { it.metadata.hasPendingWrites() }
            .map { it.getString(FIELD_ZONA_ID) to it.getString(FIELD_GEMA_ID) }
            .distinctUntilChanged()
            .flatMapLatest { (zonaId, gemaId) ->
                if (zonaId == null || gemaId == null) {
                    flowOf(sinVinculo)
                } else {
                    observeGemaVinculada(sinVinculo.copy(zoneId = zonaId, gemaId = gemaId), uid)
                }
            }
            .catch { Timber.w(it, "Error escuchando vínculo de Gema %s", uid) }
    }

    private fun observeGemaVinculada(base: UserData, uid: String): Flow<UserData> {
        val revocada = base.copy(zoneId = null, gemaId = null, vinculoRevocado = true)
        return firestore.collection(COLLECTION_ZONAS).document(base.zoneId.orEmpty())
            .collection(SUBCOLLECTION_GEMAS).document(base.gemaId.orEmpty())
            .observar()
            .mapNotNull { snapshot ->
                val autorizada = snapshot.getString(GemaFirestoreMapper.Fields.DISPOSITIVO_UID) == uid &&
                    snapshot.getBoolean(GemaFirestoreMapper.Fields.ACTIVO) == true
                when {
                    autorizada -> base.copy(
                        username = snapshot.getString(GemaFirestoreMapper.Fields.NOMBRE),
                        puntosDisponibles = snapshot.getLong(GemaFirestoreMapper.Fields.PUNTOS_DISPONIBLES)?.toInt() ?: 0,
                        puntosGastados = snapshot.getLong(GemaFirestoreMapper.Fields.PUNTOS_GASTADOS)?.toInt() ?: 0
                    )
                    // Un dato de caché puede estar atrasado: solo el servidor revoca.
                    snapshot.metadata.isFromCache -> null
                    else -> revocada
                }
            }
            .catch { error ->
                Timber.w(error, "Error escuchando la Gema vinculada")
                if (error.esPermisoDenegado()) emit(revocada)
            }
    }

    private fun Throwable.esPermisoDenegado() =
        this is FirebaseFirestoreException && code == FirebaseFirestoreException.Code.PERMISSION_DENIED

    override suspend fun linkGemaWithQr(payload: QrInvitationPayload): Resource<Unit> {
        return try {
            withTimeout(LINK_TIMEOUT_MS) {
                // Siempre un UID nuevo: un vínculo anterior no se puede reescribir.
                if (auth.currentUser != null) auth.signOut()
                val uid = auth.signInAnonymously().await().user?.uid
                    ?: error("Firebase no devolvió un usuario anónimo")
                val batch = firestore.batch()
                batch.set(
                    firestore.collection(COLLECTION_VINCULOS).document(uid),
                    mapOf(
                        FIELD_ZONA_ID to payload.zonaId,
                        FIELD_GEMA_ID to payload.gemaId,
                        "token" to payload.token,
                        GemaFirestoreMapper.Fields.CREATED_AT to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    firestore.collection(COLLECTION_ZONAS).document(payload.zonaId)
                        .collection(SUBCOLLECTION_GEMAS).document(payload.gemaId),
                    mapOf(
                        GemaFirestoreMapper.Fields.DISPOSITIVO_UID to uid,
                        GemaFirestoreMapper.Fields.UPDATED_AT to FieldValue.serverTimestamp()
                    )
                )
                batch.delete(firestore.collection(FirestorePaths.INVITACIONES).document(payload.token))
                batch.commit().await()
            }
            Resource.Success(Unit)
        } catch (e: TimeoutCancellationException) {
            Timber.w(e, "Tiempo agotado al vincular la Gema")
            auth.signOut()
            Resource.Error("Necesitas conexión a internet para vincular este teléfono.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "No se pudo vincular la Gema")
            auth.signOut()
            Resource.Error(
                if (e.esPermisoDenegado()) {
                    "La invitación venció o ya fue usada. Pide un QR nuevo."
                } else {
                    "No se pudo vincular este teléfono. Revisa tu conexión e intenta de nuevo."
                }
            )
        }
    }

    /**
     * Crea `usuarios/{uid}` y `zonas/{zonaId}` en un único batch atómico si el
     * documento del tutor aún no existe (primer ingreso o recuperación idempotente).
     */
    internal suspend fun ensureTutorProvisioned(user: FirebaseUser): UsuarioFirestoreModel {
        val usuarioRef = firestore.collection(COLLECTION_USUARIOS).document(user.uid)
        val snapshot = usuarioRef.get().await()
        val existing = UsuarioFirestoreMapper.fromSnapshot(snapshot)
        if (existing != null) {
            return existing
        }

        val nombre = UsuarioFirestoreMapper.normalizeTutorName(user.displayName)
        val zonaRef = firestore.collection(COLLECTION_ZONAS).document()
        val zonaId = zonaRef.id

        val batch = firestore.batch()
        batch.set(usuarioRef, UsuarioFirestoreMapper.toCreateMap(nombre = nombre, zonaId = zonaId))
        batch.set(
            zonaRef,
            ZonaFirestoreMapper.toCreateMap(
                nombre = ZonaFirestoreMapper.defaultZoneNameFor(nombre),
                mentorUid = user.uid
            )
        )
        batch.commit().await()

        return UsuarioFirestoreModel(
            uid = user.uid,
            nombre = nombre,
            zonaId = zonaId
        )
    }

    private fun mapFirebaseError(error: Throwable): String = when (error) {
        is FirebaseNetworkException ->
            "Sin conexión a internet. Verifica tu red e intenta de nuevo."
        is FirebaseAuthException ->
            "No se pudo autenticar con Google: ${error.localizedMessage ?: "intenta de nuevo"}"
        is FirebaseFirestoreException ->
            when (error.code) {
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Servicio temporalmente no disponible. Intenta de nuevo."
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "No tienes permisos para completar el acceso."
                else -> "Error al preparar tu zona: ${error.localizedMessage ?: "intenta de nuevo"}"
            }
        else -> "Error inesperado al iniciar sesión: ${error.localizedMessage ?: "intenta de nuevo"}"
    }

    private companion object {
        const val COLLECTION_USUARIOS = "usuarios"
        const val COLLECTION_ZONAS = "zonas"
        const val COLLECTION_VINCULOS = "vinculos"
        const val SUBCOLLECTION_GEMAS = "gemas"
        const val LINK_TIMEOUT_MS = 20_000L
        const val FIELD_ZONA_ID = "zonaId"
        const val FIELD_GEMA_ID = "gemaId"
        const val ROLE_MENTOR = "mentor"
        const val ROLE_GEMA = "gema"
        const val PENDING_WRITES_TIMEOUT_MS = 3_000L
    }
}
