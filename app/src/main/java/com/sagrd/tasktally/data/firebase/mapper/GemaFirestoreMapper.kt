package com.sagrd.tasktally.data.firebase.mapper

import com.google.firebase.firestore.DocumentSnapshot
import com.sagrd.tasktally.domain.models.Gema

object GemaFirestoreMapper {

    object Fields {
        const val NOMBRE = "nombre"
        const val DISPOSITIVO_UID = "dispositivoUid"
        const val PUNTOS_DISPONIBLES = "puntosDisponibles"
        const val PUNTOS_GASTADOS = "puntosGastados"
        const val ACTIVO = "activo"
        const val CREATED_AT = "createdAt"
        const val UPDATED_AT = "updatedAt"
    }

    fun fromSnapshot(snapshot: DocumentSnapshot, zonaId: String): Gema? {
        if (!snapshot.exists()) return null
        val activo = snapshot.getBoolean(Fields.ACTIVO) ?: true
        if (!activo) return null
        val nombre = snapshot.getString(Fields.NOMBRE)?.takeIf { it.isNotBlank() } ?: return null
        val puntosDisponibles = (snapshot.getLong(Fields.PUNTOS_DISPONIBLES) ?: 0L).toInt()
        return Gema(
            gemaId = snapshot.id,
            nombre = nombre,
            puntosActuales = puntosDisponibles,
            zonaId = zonaId,
            isPendingCreate = false,
            isPendingUpdate = snapshot.metadata.hasPendingWrites()
        )
    }
}
