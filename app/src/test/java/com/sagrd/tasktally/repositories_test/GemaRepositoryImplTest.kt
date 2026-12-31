package com.sagrd.tasktally.repositories_test

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch
import com.sagrd.tasktally.data.repositories.GemaRepositoryImpl
import com.sagrd.tasktally.domain.models.AlcanceTarea
import com.sagrd.tasktally.domain.models.RecompensaGema
import com.sagrd.tasktally.domain.models.TareaGema
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class GemaRepositoryImplTest {
    private val firestore = mockk<FirebaseFirestore>()
    private val batch = mockk<WriteBatch>(relaxed = true)
    private val zona = mockk<DocumentReference>()
    private val gema = mockk<DocumentReference>()
    private val ejecucion = mockk<DocumentReference>()
    private val canje = mockk<DocumentReference>()
    private val commit = mockk<Task<Void>>(relaxed = true)
    private lateinit var repository: GemaRepositoryImpl

    @Before
    fun setup() {
        every { firestore.collection("zonas") } returns mockk { every { document("z") } returns zona }
        every { zona.collection("gemas") } returns mockk { every { document("g") } returns gema }
        every { zona.collection("ejecuciones") } returns mockk<CollectionReference> {
            every { document(any()) } returns ejecucion
        }
        every { zona.collection("canjes") } returns mockk { every { document() } returns canje }
        every { ejecucion.id } returns "t_7_g"
        every { canje.id } returns "canje1"
        every { firestore.batch() } returns batch
        every { batch.commit() } returns commit
        repository = GemaRepositoryImpl(firestore)
    }

    private val tarea = TareaGema(tareaId = "t", titulo = "Cama", puntos = 10, periodo = 7)

    @Test
    fun `completar escribe ejecucion y saldo en un solo batch sin esperar`() = runTest {
        val cambios = slot<Map<String, Any>>()
        every { batch.update(gema, capture(cambios)) } returns batch

        repository.completarTarea("z", "g", tarea)

        verify(exactly = 1) { batch.set(ejecucion, any<Any>()) }
        assertEquals("completar", cambios.captured["ultimaOperacionTipo"])
        assertEquals("t_7_g", cambios.captured["ultimaOperacionId"])
        verify(exactly = 1) { batch.commit() }
    }

    @Test
    fun `canjear apunta la gema al canje creado`() = runTest {
        val cambios = slot<Map<String, Any>>()
        every { batch.update(gema, capture(cambios)) } returns batch

        repository.canjearRecompensa("z", "g", RecompensaGema("r", "Helado", precio = 30))

        verify(exactly = 1) { batch.set(canje, any<Any>()) }
        assertEquals("canje", cambios.captured["ultimaOperacionTipo"])
        assertEquals("canje1", cambios.captured["ultimaOperacionId"])
    }

    @Test
    fun `un rechazo del servidor queda disponible hasta atenderlo`() = runTest {
        val listener = slot<com.google.android.gms.tasks.OnFailureListener>()
        every { commit.addOnFailureListener(capture(listener)) } returns commit

        repository.completarTarea("z", "g", tarea.copy(alcance = AlcanceTarea.COMPARTIDA))
        listener.captured.onFailure(RuntimeException("PERMISSION_DENIED"))

        assertEquals("Otra Gema ya tomó la tarea \"Cama\".", repository.rechazo.value)
        repository.rechazoAtendido()
        assertEquals(null, repository.rechazo.value)
    }
}
