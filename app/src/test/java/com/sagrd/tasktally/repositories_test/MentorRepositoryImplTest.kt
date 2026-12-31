package com.sagrd.tasktally.repositories_test

import com.google.android.gms.tasks.OnFailureListener
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.sagrd.tasktally.data.repositories.MentorRepositoryImpl
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.models.TareaMentor
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MentorRepositoryImplTest {
    private val firestore = mockk<FirebaseFirestore>()
    private val zona = mockk<DocumentReference>()
    private val coleccion = mockk<CollectionReference>()
    private val documento = mockk<DocumentReference>()
    private val task = mockk<Task<Void>>(relaxed = true)
    private lateinit var repository: MentorRepositoryImpl

    @Before
    fun setup() {
        every { firestore.collection("zonas") } returns mockk { every { document("z") } returns zona }
        every { zona.collection(any()) } returns coleccion
        every { coleccion.document() } returns documento
        every { coleccion.document("id") } returns documento
        every { documento.set(any()) } returns task
        every { documento.update(any<Map<String, Any>>()) } returns task
        repository = MentorRepositoryImpl(firestore)
    }

    @Test
    fun `crear usa set con createdAt y editar usa update sin tocarlo`() = runTest {
        val creada = slot<Any>()
        val editada = slot<Map<String, Any>>()
        every { documento.set(capture(creada)) } returns task
        every { documento.update(capture(editada)) } returns task

        repository.saveTarea("z", TareaMentor(titulo = "Cama", puntos = 10))
        repository.saveTarea("z", TareaMentor(tareaId = "id", titulo = "Cama", puntos = 10))

        assertTrue((creada.captured as Map<*, *>).containsKey("createdAt"))
        assertFalse(editada.captured.containsKey("createdAt"))
    }

    @Test
    fun `eliminar es un borrado suave`() = runTest {
        val cambios = slot<Map<String, Any>>()
        every { documento.update(capture(cambios)) } returns task

        repository.deleteTarea("z", "id")
        assertEquals(false, cambios.captured["activa"])

        repository.deleteRecompensa("z", "id")
        assertEquals(false, cambios.captured["disponible"])
        verify(exactly = 0) { documento.delete() }
    }

    @Test
    fun `no espera al servidor y publica el rechazo posterior`() = runTest {
        val listener = slot<OnFailureListener>()
        every { task.addOnFailureListener(capture(listener)) } returns task

        val result = repository.saveRecompensa("z", RecompensaMentor(titulo = "Helado", precio = 30))
        assertTrue(result is Resource.Success)

        listener.captured.onFailure(RuntimeException("PERMISSION_DENIED"))
        assertEquals("No se pudo guardar la recompensa.", repository.rechazo.value)
    }
}
