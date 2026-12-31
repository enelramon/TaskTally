package com.sagrd.tasktally.data.firebase.mapper

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue

data class UsuarioFirestoreModel(
    val uid: String,
    val nombre: String,
    val zonaId: String,
    val isPendingSync: Boolean = false
)

object UsuarioFirestoreMapper {

    object Fields {
        const val NOMBRE = "nombre"
        const val ZONA_ID = "zonaId"
        const val CREATED_AT = "createdAt"
        const val UPDATED_AT = "updatedAt"
    }

    const val MAX_NOMBRE_LENGTH = 100
    const val DEFAULT_TUTOR_NAME = "Tutor"

    fun normalizeTutorName(raw: String?): String =
        raw?.trim()?.take(MAX_NOMBRE_LENGTH)?.ifEmpty { DEFAULT_TUTOR_NAME } ?: DEFAULT_TUTOR_NAME

    fun toCreateMap(nombre: String, zonaId: String): Map<String, Any> = mapOf(
        Fields.NOMBRE to normalizeTutorName(nombre),
        Fields.ZONA_ID to zonaId,
        Fields.CREATED_AT to FieldValue.serverTimestamp(),
        Fields.UPDATED_AT to FieldValue.serverTimestamp()
    )

    fun fromSnapshot(snapshot: DocumentSnapshot): UsuarioFirestoreModel? {
        if (!snapshot.exists()) return null
        val nombre = snapshot.getString(Fields.NOMBRE)?.takeIf { it.isNotBlank() } ?: return null
        val zonaId = snapshot.getString(Fields.ZONA_ID)?.takeIf { it.isNotBlank() } ?: return null
        return UsuarioFirestoreModel(
            uid = snapshot.id,
            nombre = nombre,
            zonaId = zonaId,
            isPendingSync = snapshot.metadata.hasPendingWrites()
        )
    }
}
