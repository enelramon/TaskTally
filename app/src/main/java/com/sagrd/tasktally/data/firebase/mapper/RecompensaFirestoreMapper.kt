package com.sagrd.tasktally.data.firebase.mapper

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.sagrd.tasktally.domain.models.RecompensaGema
import com.sagrd.tasktally.domain.models.RecompensaMentor

object RecompensaFirestoreMapper {
    private const val DISPONIBLE = "disponible"

    fun toMap(recompensa: RecompensaMentor, esNueva: Boolean): Map<String, Any?> = buildMap {
        put("titulo", recompensa.titulo)
        put("descripcion", recompensa.descripcion)
        put("precio", recompensa.precio)
        put(DISPONIBLE, recompensa.isDisponible)
        put("imagen", recompensa.nombreImgVector)
        put("updatedAt", FieldValue.serverTimestamp())
        if (esNueva) put("createdAt", FieldValue.serverTimestamp())
    }

    fun toDeleteMap(): Map<String, Any> =
        mapOf(DISPONIBLE to false, "updatedAt" to FieldValue.serverTimestamp())

    fun fromSnapshot(snapshot: DocumentSnapshot): RecompensaMentor? {
        if (!snapshot.exists()) return null
        val titulo = snapshot.getString("titulo")?.takeIf { it.isNotBlank() } ?: return null
        val precio = snapshot.getLong("precio")?.toInt() ?: return null
        return RecompensaMentor(
            recompensaId = snapshot.id,
            titulo = titulo,
            descripcion = snapshot.getString("descripcion").orEmpty(),
            precio = precio,
            isDisponible = snapshot.getBoolean(DISPONIBLE) ?: true,
            nombreImgVector = snapshot.getString("imagen")
        )
    }

    fun toGema(recompensa: RecompensaMentor) = RecompensaGema(
        recompensaId = recompensa.recompensaId,
        titulo = recompensa.titulo,
        descripcion = recompensa.descripcion,
        precio = recompensa.precio,
        nombreImgVector = recompensa.nombreImgVector
    )
}
