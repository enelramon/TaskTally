package com.sagrd.tasktally.repositories_test

import android.app.Application
import app.cash.turbine.test
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.EventListener
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SnapshotMetadata
import com.sagrd.tasktally.data.firebase.mapper.GemaFirestoreMapper
import com.sagrd.tasktally.data.firebase.mapper.ZonaFirestoreMapper
import com.sagrd.tasktally.data.repositories.ZonaRepositoryImpl
import com.sagrd.tasktally.domain.common.Resource
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ZonaRepositoryImplTest {

    private lateinit var firestore: FirebaseFirestore
    private lateinit var zonasCollection: CollectionReference
    private lateinit var zonaDocRef: DocumentReference
    private lateinit var gemasCollection: CollectionReference
    private lateinit var repository: ZonaRepositoryImpl

    @Before
    fun setup() {
        firestore = mockk(relaxed = true)
        zonasCollection = mockk(relaxed = true)
        zonaDocRef = mockk(relaxed = true)
        gemasCollection = mockk(relaxed = true)

        every { firestore.collection("zonas") } returns zonasCollection
        every { zonasCollection.document(any()) } returns zonaDocRef
        every { zonaDocRef.collection("gemas") } returns gemasCollection

        repository = ZonaRepositoryImpl(firestore)
    }

    @Test
    fun `observeZona emite zona con solo gemas activas y null si no existe`() = runTest {
        val zonaListener = slot<EventListener<DocumentSnapshot>>()
        val gemasListener = slot<EventListener<QuerySnapshot>>()
        val registration = mockk<ListenerRegistration>(relaxed = true)
        val metadata = mockk<SnapshotMetadata> { every { hasPendingWrites() } returns false }

        val zonaSnap = mockk<DocumentSnapshot> {
            every { exists() } returns true
            every { id } returns "zona-1"
            every { getString(ZonaFirestoreMapper.Fields.NOMBRE) } returns "Familia Pérez"
            every { getString(ZonaFirestoreMapper.Fields.MENTOR_UID) } returns "uid-mentor"
        }
        val activeGema = mockk<DocumentSnapshot> {
            every { exists() } returns true
            every { id } returns "g1"
            every { getBoolean(GemaFirestoreMapper.Fields.ACTIVO) } returns true
            every { getString(GemaFirestoreMapper.Fields.NOMBRE) } returns "Sofía"
            every { getLong(GemaFirestoreMapper.Fields.PUNTOS_DISPONIBLES) } returns 90L
            every { this@mockk.metadata } returns metadata
        }
        val inactiveGema = mockk<DocumentSnapshot> {
            every { exists() } returns true
            every { id } returns "g2"
            every { getBoolean(GemaFirestoreMapper.Fields.ACTIVO) } returns false
        }
        val gemasQuerySnap = mockk<QuerySnapshot> {
            every { documents } returns listOf(activeGema, inactiveGema)
        }

        every { zonaDocRef.addSnapshotListener(capture(zonaListener)) } answers {
            zonaListener.captured.onEvent(zonaSnap, null)
            registration
        }
        every { gemasCollection.addSnapshotListener(capture(gemasListener)) } answers {
            gemasListener.captured.onEvent(gemasQuerySnap, null)
            registration
        }

        repository.observeZona("zona-1").test {
            val zona = awaitItem()
            assertNotNull(zona)
            assertEquals("zona-1", zona?.zonaId)
            assertEquals("Familia Pérez", zona?.nombre)
            assertEquals(1, zona?.gemas?.size)
            assertEquals("Sofía", zona?.gemas?.first()?.nombre)
            assertEquals(90, zona?.gemas?.first()?.puntosActuales)

            val missingSnap = mockk<DocumentSnapshot> { every { exists() } returns false }
            zonaListener.captured.onEvent(missingSnap, null)
            assertNull(awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `getZona retorna Success, Error si no existe y Error si Firestore falla`() = runTest {
        val metadata = mockk<SnapshotMetadata> { every { hasPendingWrites() } returns false }
        val zonaSnap = mockk<DocumentSnapshot> {
            every { exists() } returns true
            every { id } returns "zona-1"
            every { getString(ZonaFirestoreMapper.Fields.NOMBRE) } returns "Mi Casa"
            every { getString(ZonaFirestoreMapper.Fields.MENTOR_UID) } returns "uid-1"
        }
        val gemaDoc = mockk<DocumentSnapshot> {
            every { exists() } returns true
            every { id } returns "g1"
            every { getBoolean(GemaFirestoreMapper.Fields.ACTIVO) } returns true
            every { getString(GemaFirestoreMapper.Fields.NOMBRE) } returns "Mateo"
            every { getLong(GemaFirestoreMapper.Fields.PUNTOS_DISPONIBLES) } returns 20L
            every { this@mockk.metadata } returns metadata
        }
        val gemasQuerySnap = mockk<QuerySnapshot> {
            every { documents } returns listOf(gemaDoc)
        }
        every { zonaDocRef.get() } returns Tasks.forResult(zonaSnap)
        every { gemasCollection.get() } returns Tasks.forResult(gemasQuerySnap)

        val ok = repository.getZona("zona-1")
        assertTrue(ok is Resource.Success)
        assertEquals("Mi Casa", (ok as Resource.Success).data?.nombre)
        assertEquals(1, ok.data?.gemas?.size)

        val missingSnap = mockk<DocumentSnapshot> { every { exists() } returns false }
        every { zonaDocRef.get() } returns Tasks.forResult(missingSnap)
        val missing = repository.getZona("zona-inexistente")
        assertTrue(missing is Resource.Error)

        val deniedError = FirebaseFirestoreException(
            "Denied",
            FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
        every { zonaDocRef.get() } returns Tasks.forException(deniedError)
        val denied = repository.getZona("zona-ajena")
        assertTrue(denied is Resource.Error)
        assertEquals("No tienes permiso para acceder a esta zona.", denied.message)
    }

    @Test
    fun `updateZoneName actualiza nombre y updatedAt sin await y rechaza vacios`() = runTest {
        val updateTask = mockk<Task<Void>>(relaxed = true)
        every { updateTask.addOnFailureListener(any()) } returns updateTask
        val mapSlot = slot<Map<String, Any>>()
        every { zonaDocRef.update(capture(mapSlot)) } returns updateTask

        val blankResult = repository.updateZoneName("zona-1", "   ")
        assertTrue(blankResult is Resource.Error)

        val okResult = repository.updateZoneName("zona-1", "  Nuevo Nombre  ")
        assertTrue(okResult is Resource.Success)
        assertEquals(setOf("nombre", "updatedAt"), mapSlot.captured.keys)
        assertEquals("Nuevo Nombre", mapSlot.captured["nombre"])
        verify(exactly = 1) { updateTask.addOnFailureListener(any()) }
    }
}
