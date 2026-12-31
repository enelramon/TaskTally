package com.sagrd.tasktally.data.firebase.mapper

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.SnapshotMetadata
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseMappersTest {

    @Test
    fun `UsuarioFirestoreMapper toCreateMap respeta campos exactos y normaliza nombre`() {
        val map = UsuarioFirestoreMapper.toCreateMap("   ", "zona-1")
        assertEquals(
            setOf("nombre", "zonaId", "createdAt", "updatedAt"),
            map.keys
        )
        assertEquals("Tutor", map["nombre"])
        assertEquals("zona-1", map["zonaId"])

        val longName = "A".repeat(150)
        val longMap = UsuarioFirestoreMapper.toCreateMap(longName, "zona-2")
        assertEquals(100, (longMap["nombre"] as String).length)
    }

    @Test
    fun `UsuarioFirestoreMapper fromSnapshot mapea modelo y hasPendingWrites`() {
        val metadata = mockk<SnapshotMetadata> { every { hasPendingWrites() } returns true }
        val snap = mockk<DocumentSnapshot> {
            every { exists() } returns true
            every { id } returns "uid-1"
            every { getString(UsuarioFirestoreMapper.Fields.NOMBRE) } returns "Enel"
            every { getString(UsuarioFirestoreMapper.Fields.ZONA_ID) } returns "zona-abc"
            every { this@mockk.metadata } returns metadata
        }

        val model = UsuarioFirestoreMapper.fromSnapshot(snap)
        assertNotNull(model)
        assertEquals("uid-1", model?.uid)
        assertEquals("Enel", model?.nombre)
        assertEquals("zona-abc", model?.zonaId)
        assertTrue(model?.isPendingSync == true)
    }

    @Test
    fun `ZonaFirestoreMapper toCreateMap y toUpdateNameMap respetan esquema`() {
        val createMap = ZonaFirestoreMapper.toCreateMap("  Zona Casa  ", "uid-mentor")
        assertEquals(
            setOf("nombre", "mentorUid", "schemaVersion", "createdAt", "updatedAt"),
            createMap.keys
        )
        assertEquals("Zona Casa", createMap["nombre"])
        assertEquals("uid-mentor", createMap["mentorUid"])
        assertEquals(1, createMap["schemaVersion"])

        val updateMap = ZonaFirestoreMapper.toUpdateNameMap("  Nueva Zona  ")
        assertEquals(setOf("nombre", "updatedAt"), updateMap.keys)
        assertEquals("Nueva Zona", updateMap["nombre"])
        assertEquals("Zona de Tutor", ZonaFirestoreMapper.defaultZoneNameFor("  "))
    }

    @Test
    fun `GemaFirestoreMapper filtra gemas inactivas y mapea puntosDisponibles`() {
        val metadata = mockk<SnapshotMetadata> { every { hasPendingWrites() } returns false }
        val inactive = mockk<DocumentSnapshot> {
            every { exists() } returns true
            every { getBoolean(GemaFirestoreMapper.Fields.ACTIVO) } returns false
        }
        assertNull(GemaFirestoreMapper.fromSnapshot(inactive, "zona-1"))

        val active = mockk<DocumentSnapshot> {
            every { exists() } returns true
            every { id } returns "gema-1"
            every { getBoolean(GemaFirestoreMapper.Fields.ACTIVO) } returns true
            every { getString(GemaFirestoreMapper.Fields.NOMBRE) } returns "Sofía"
            every { getString(GemaFirestoreMapper.Fields.DISPOSITIVO_UID) } returns null
            every { getLong(GemaFirestoreMapper.Fields.PUNTOS_DISPONIBLES) } returns 45L
            every { this@mockk.metadata } returns metadata
        }
        val gema = GemaFirestoreMapper.fromSnapshot(active, "zona-1")
        assertNotNull(gema)
        assertEquals("gema-1", gema?.gemaId)
        assertEquals("Sofía", gema?.nombre)
        assertEquals(45, gema?.puntosActuales)
        assertEquals("zona-1", gema?.zonaId)
        assertFalse(gema?.vinculada == true)
    }
}
