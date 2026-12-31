package com.sagrd.tasktally.data.firebase.mapper

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.sagrd.tasktally.domain.models.Gema

object GemaFirestoreMapper {
    object Fields {
        const val NOMBRE = "nombre"
        const val DISPOSITIVO_UID = "dispositivoUid"
        const val PUNTOS_DISPONIBLES = "puntosDisponibles"
        const val PUNTOS_GASTADOS = "puntosGastados"
        const val ACTIVO = "activo"
        const val ULTIMA_OPERACION_TIPO = "ultimaOperacionTipo"
        const val ULTIMA_OPERACION_ID = "ultimaOperacionId"
        const val CREATED_AT = "createdAt"
        const val UPDATED_AT = "updatedAt"
    }

    fun toCreateMap(nombre: String): Map<String, Any?> = mapOf(
        Fields.NOMBRE to nombre,
        Fields.DISPOSITIVO_UID to null,
        Fields.PUNTOS_DISPONIBLES to 0,
        Fields.PUNTOS_GASTADOS to 0,
        Fields.ACTIVO to true,
        Fields.ULTIMA_OPERACION_TIPO to null,
        Fields.ULTIMA_OPERACION_ID to null,
        Fields.CREATED_AT to FieldValue.serverTimestamp(),
        Fields.UPDATED_AT to FieldValue.serverTimestamp()
    )

    fun fromSnapshot(snapshot: DocumentSnapshot, zonaId: String): Gema? {
        if (!snapshot.exists()) return null
        if (snapshot.getBoolean(Fields.ACTIVO) == false) return null
        val nombre = snapshot.getString(Fields.NOMBRE)?.takeIf { it.isNotBlank() } ?: return null
        return Gema(
            gemaId = snapshot.id,
            nombre = nombre,
            puntosActuales = (snapshot.getLong(Fields.PUNTOS_DISPONIBLES) ?: 0L).toInt(),
            zonaId = zonaId,
            vinculada = snapshot.getString(Fields.DISPOSITIVO_UID) != null
        )
    }
}
