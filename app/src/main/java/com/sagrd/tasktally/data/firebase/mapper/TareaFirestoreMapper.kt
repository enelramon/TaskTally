package com.sagrd.tasktally.data.firebase.mapper

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.sagrd.tasktally.domain.models.AlcanceTarea
import com.sagrd.tasktally.domain.models.Ejecucion
import com.sagrd.tasktally.domain.models.EstadoEjecucion
import com.sagrd.tasktally.domain.models.PeriodicidadTarea
import com.sagrd.tasktally.domain.models.TareaMentor

object TareaFirestoreMapper {
    private const val ACTIVA = "activa"

    fun toMap(tarea: TareaMentor, esNueva: Boolean): Map<String, Any?> = buildMap {
        put("titulo", tarea.titulo)
        put("descripcion", tarea.descripcion)
        put("puntos", tarea.puntos)
        put("alcance", tarea.alcance.raw)
        put("periodicidad", tarea.periodicidad.raw)
        put("diasSemana", tarea.diasSemana)
        put(ACTIVA, tarea.activa)
        put("imagen", tarea.nombreImgVector)
        put("updatedAt", FieldValue.serverTimestamp())
        if (esNueva) put("createdAt", FieldValue.serverTimestamp())
    }

    fun toDeleteMap(): Map<String, Any> =
        mapOf(ACTIVA to false, "updatedAt" to FieldValue.serverTimestamp())

    fun fromSnapshot(snapshot: DocumentSnapshot): TareaMentor? {
        if (!snapshot.exists()) return null
        val titulo = snapshot.getString("titulo")?.takeIf { it.isNotBlank() } ?: return null
        val puntos = snapshot.getLong("puntos")?.toInt() ?: return null
        return TareaMentor(
            tareaId = snapshot.id,
            titulo = titulo,
            descripcion = snapshot.getString("descripcion").orEmpty(),
            puntos = puntos,
            alcance = AlcanceTarea.from(snapshot.getString("alcance")),
            periodicidad = PeriodicidadTarea.from(snapshot.getString("periodicidad")),
            diasSemana = (snapshot.get("diasSemana") as? List<*>)
                ?.mapNotNull { (it as? Number)?.toInt() }
                .orEmpty(),
            nombreImgVector = snapshot.getString("imagen"),
            activa = snapshot.getBoolean(ACTIVA) ?: true
        )
    }
}

object EjecucionFirestoreMapper {
    fun toMap(
        tareaId: String,
        periodo: Long,
        gemaId: String,
        estado: EstadoEjecucion,
        puntos: Int
    ): Map<String, Any> = mapOf(
        "tareaId" to tareaId,
        "periodo" to periodo,
        "gemaId" to gemaId,
        "estado" to estado.raw,
        "puntos" to puntos,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun fromSnapshot(snapshot: DocumentSnapshot): Ejecucion? {
        if (!snapshot.exists()) return null
        return Ejecucion(
            ejecucionId = snapshot.id,
            tareaId = snapshot.getString("tareaId") ?: return null,
            periodo = snapshot.getLong("periodo") ?: return null,
            gemaId = snapshot.getString("gemaId") ?: return null,
            estado = EstadoEjecucion.from(snapshot.getString("estado"))
        )
    }
}
