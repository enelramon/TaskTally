package com.sagrd.tasktally.data.firebase.mapper

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.sagrd.tasktally.domain.models.Gema
import com.sagrd.tasktally.domain.models.Zona

object ZonaFirestoreMapper {

    object Fields {
        const val NOMBRE = "nombre"
        const val MENTOR_UID = "mentorUid"
        const val SCHEMA_VERSION = "schemaVersion"
        const val CREATED_AT = "createdAt"
        const val UPDATED_AT = "updatedAt"
    }

    const val CURRENT_SCHEMA_VERSION = 1
    const val MAX_NOMBRE_LENGTH = 100

    fun defaultZoneNameFor(tutorName: String): String =
        "Zona de ${UsuarioFirestoreMapper.normalizeTutorName(tutorName)}".take(MAX_NOMBRE_LENGTH)

    fun toCreateMap(nombre: String, mentorUid: String): Map<String, Any> = mapOf(
        Fields.NOMBRE to nombre.trim().take(MAX_NOMBRE_LENGTH),
        Fields.MENTOR_UID to mentorUid,
        Fields.SCHEMA_VERSION to CURRENT_SCHEMA_VERSION,
        Fields.CREATED_AT to FieldValue.serverTimestamp(),
        Fields.UPDATED_AT to FieldValue.serverTimestamp()
    )

    fun toUpdateNameMap(nombre: String): Map<String, Any> = mapOf(
        Fields.NOMBRE to nombre.trim().take(MAX_NOMBRE_LENGTH),
        Fields.UPDATED_AT to FieldValue.serverTimestamp()
    )

    fun fromSnapshot(snapshot: DocumentSnapshot, gemas: List<Gema> = emptyList()): Zona? {
        if (!snapshot.exists()) return null
        val nombre = snapshot.getString(Fields.NOMBRE)?.takeIf { it.isNotBlank() } ?: return null
        val mentorUid = snapshot.getString(Fields.MENTOR_UID)?.takeIf { it.isNotBlank() } ?: return null
        return Zona(
            zonaId = snapshot.id,
            nombre = nombre,
            joinCode = "",
            mentorId = mentorUid,
            gemas = gemas
        )
    }
}
