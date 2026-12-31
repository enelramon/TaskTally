package com.sagrd.tasktally.repositories_test

import android.app.Application
import app.cash.turbine.test
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.EventListener
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SnapshotMetadata
import com.google.firebase.firestore.WriteBatch
import com.sagrd.tasktally.data.firebase.CredentialStateClearer
import com.sagrd.tasktally.data.firebase.mapper.UsuarioFirestoreMapper
import com.sagrd.tasktally.data.repositories.AuthRepositoryImpl
import com.sagrd.tasktally.domain.common.Resource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AuthRepositoryTest {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var crashlytics: FirebaseCrashlytics
    private lateinit var credentialStateClearer: CredentialStateClearer
    private lateinit var repository: AuthRepositoryImpl

    private lateinit var usuariosCollection: CollectionReference
    private lateinit var zonasCollection: CollectionReference
    private lateinit var usuarioDocRef: DocumentReference
    private lateinit var zonaDocRef: DocumentReference
    private lateinit var batch: WriteBatch
    private lateinit var authCredential: AuthCredential

    @Before
    fun setup() {
        mockkStatic(GoogleAuthProvider::class)
        authCredential = mockk(relaxed = true)
        every { GoogleAuthProvider.getCredential(any(), any()) } returns authCredential

        auth = mockk(relaxed = true)
        firestore = mockk(relaxed = true)
        crashlytics = mockk(relaxed = true)
        credentialStateClearer = mockk(relaxed = true)
        coEvery { credentialStateClearer.clear() } returns Result.success(Unit)

        usuariosCollection = mockk(relaxed = true)
        zonasCollection = mockk(relaxed = true)
        usuarioDocRef = mockk(relaxed = true)
        zonaDocRef = mockk(relaxed = true)
        batch = mockk(relaxed = true)

        every { firestore.collection("usuarios") } returns usuariosCollection
        every { firestore.collection("zonas") } returns zonasCollection
        every { usuariosCollection.document(any()) } returns usuarioDocRef
        every { zonasCollection.document() } returns zonaDocRef
        every { zonaDocRef.id } returns "zona-gen-1"
        every { firestore.batch() } returns batch
        every { batch.set(any(), any()) } returns batch
        every { batch.commit() } returns Tasks.forResult(null)

        repository = AuthRepositoryImpl(
            auth = auth,
            firestore = firestore,
            crashlytics = crashlytics,
            credentialStateClearer = credentialStateClearer
        )
    }

    @After
    fun tearDown() {
        unmockkStatic(GoogleAuthProvider::class)
    }

    @Test
    fun `primer login con Google crea usuario y zona en batch atomico`() = runTest {
        val firebaseUser = mockk<FirebaseUser> {
            every { uid } returns "uid-tutor-1"
            every { displayName } returns "Enel Almonte"
            every { email } returns "enel@test.com"
        }
        val authResult = mockk<AuthResult> { every { user } returns firebaseUser }
        val emptySnapshot = mockk<DocumentSnapshot> { every { exists() } returns false }

        every { auth.signInWithCredential(authCredential) } returns Tasks.forResult(authResult)
        every { usuarioDocRef.get() } returns Tasks.forResult(emptySnapshot)

        val result = repository.signInWithGoogle("valid-id-token")

        assertTrue(result is Resource.Success)
        val data = (result as Resource.Success).data!!
        assertEquals("uid-tutor-1", data.userId)
        assertEquals("Enel Almonte", data.username)
        assertEquals("mentor", data.role)

        verify(exactly = 1) { batch.set(usuarioDocRef, any()) }
        verify(exactly = 1) { batch.set(zonaDocRef, any()) }
        verify(exactly = 1) { batch.commit() }
        verify { crashlytics.setUserId("uid-tutor-1") }
    }

    @Test
    fun `login de tutor existente no crea nuevo batch y conserva nombre guardado`() = runTest {
        val firebaseUser = mockk<FirebaseUser> {
            every { uid } returns "uid-tutor-2"
            every { displayName } returns "Otro Nombre"
        }
        val authResult = mockk<AuthResult> { every { user } returns firebaseUser }
        val metadata = mockk<SnapshotMetadata> { every { hasPendingWrites() } returns false }
        val existingSnapshot = mockk<DocumentSnapshot> {
            every { exists() } returns true
            every { id } returns "uid-tutor-2"
            every { getString(UsuarioFirestoreMapper.Fields.NOMBRE) } returns "Nombre Guardado"
            every { getString(UsuarioFirestoreMapper.Fields.ZONA_ID) } returns "zona-existente"
            every { this@mockk.metadata } returns metadata
        }

        every { auth.signInWithCredential(authCredential) } returns Tasks.forResult(authResult)
        every { usuarioDocRef.get() } returns Tasks.forResult(existingSnapshot)

        val result = repository.signInWithGoogle("valid-id-token")

        assertTrue(result is Resource.Success)
        assertEquals("Nombre Guardado", (result as Resource.Success).data?.username)
        verify(exactly = 0) { firestore.batch() }
    }

    @Test
    fun `displayName vacio usa Tutor como respaldo al aprovisionar`() = runTest {
        val firebaseUser = mockk<FirebaseUser> {
            every { uid } returns "uid-tutor-3"
            every { displayName } returns "   "
        }
        val authResult = mockk<AuthResult> { every { user } returns firebaseUser }
        val emptySnapshot = mockk<DocumentSnapshot> { every { exists() } returns false }

        every { auth.signInWithCredential(authCredential) } returns Tasks.forResult(authResult)
        every { usuarioDocRef.get() } returns Tasks.forResult(emptySnapshot)

        val result = repository.signInWithGoogle("valid-id-token")

        assertTrue(result is Resource.Success)
        assertEquals("Tutor", (result as Resource.Success).data?.username)
    }

    @Test
    fun `signInWithGoogle devuelve Error cuando el batch de aprovisionamiento falla`() = runTest {
        val firebaseUser = mockk<FirebaseUser> {
            every { uid } returns "uid-tutor-4"
            every { displayName } returns "Tutor"
        }
        val authResult = mockk<AuthResult> { every { user } returns firebaseUser }
        val emptySnapshot = mockk<DocumentSnapshot> { every { exists() } returns false }
        val fsError = FirebaseFirestoreException(
            "Unavailable",
            FirebaseFirestoreException.Code.UNAVAILABLE
        )

        every { auth.signInWithCredential(authCredential) } returns Tasks.forResult(authResult)
        every { usuarioDocRef.get() } returns Tasks.forResult(emptySnapshot)
        every { batch.commit() } returns Tasks.forException(fsError)

        val result = repository.signInWithGoogle("valid-id-token")

        assertTrue(result is Resource.Error)
        assertEquals("Servicio temporalmente no disponible. Intenta de nuevo.", result.message)
    }

    @Test
    fun `isLoggedIn y getCurrentUser reaccionan a cambios de FirebaseAuth`() = runTest {
        val listenerSlot = slot<FirebaseAuth.AuthStateListener>()
        val registration = mockk<ListenerRegistration>(relaxed = true)
        val userListenerSlot = slot<EventListener<DocumentSnapshot>>()
        val firebaseUser = mockk<FirebaseUser> {
            every { uid } returns "uid-live"
            every { isAnonymous } returns false
            every { email } returns "live@test.com"
            every { displayName } returns "Live Tutor"
        }
        val metadata = mockk<SnapshotMetadata> { every { hasPendingWrites() } returns false }
        val snap = mockk<DocumentSnapshot> {
            every { exists() } returns true
            every { id } returns "uid-live"
            every { getString(UsuarioFirestoreMapper.Fields.NOMBRE) } returns "Live Tutor"
            every { getString(UsuarioFirestoreMapper.Fields.ZONA_ID) } returns "zona-live"
            every { this@mockk.metadata } returns metadata
        }

        every { auth.addAuthStateListener(capture(listenerSlot)) } answers {
            every { auth.currentUser } returns null
            listenerSlot.captured.onAuthStateChanged(auth)
        }
        every { usuarioDocRef.addSnapshotListener(capture(userListenerSlot)) } answers {
            userListenerSlot.captured.onEvent(snap, null)
            registration
        }

        repository.isLoggedIn().test {
            assertFalse(awaitItem())
            every { auth.currentUser } returns firebaseUser
            listenerSlot.captured.onAuthStateChanged(auth)
            assertTrue(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        repository.getCurrentUser().test {
            val empty = awaitItem()
            assertEquals(null, empty.userId)
            every { auth.currentUser } returns firebaseUser
            listenerSlot.captured.onAuthStateChanged(auth)
            val logged = awaitItem()
            assertEquals("uid-live", logged.userId)
            assertEquals("Live Tutor", logged.username)
            assertEquals("mentor", logged.role)
            assertEquals("zona-live", logged.zoneId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `logout espera escrituras pendientes limpia Crashlytics y credenciales sin terminate`() = runTest {
        every { firestore.waitForPendingWrites() } returns Tasks.forResult(null)

        val result = repository.logout()

        assertTrue(result is Resource.Success)
        verify(exactly = 1) { firestore.waitForPendingWrites() }
        verify(exactly = 1) { auth.signOut() }
        verify(exactly = 1) { crashlytics.setUserId("") }
        coVerify(exactly = 1) { credentialStateClearer.clear() }
        verify(exactly = 0) { firestore.terminate() }
        verify(exactly = 0) { firestore.clearPersistence() }
    }
}
