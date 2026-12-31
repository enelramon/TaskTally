package com.sagrd.tasktally.domain.models

/** Una tarea tal como la ve una Gema en el periodo actual. */
data class TareaGema(
    val tareaId: String,
    val titulo: String,
    val descripcion: String = "",
    val puntos: Int,
    val estado: EstadoEjecucion = EstadoEjecucion.PENDIENTE,
    val alcance: AlcanceTarea = AlcanceTarea.CADA_GEMA,
    val periodo: Long = 0,
    val nombreImgVector: String? = null,
    /** Nombre de la otra Gema que tomó una tarea compartida; `null` si está libre o es propia. */
    val tomadaPor: String? = null
)
