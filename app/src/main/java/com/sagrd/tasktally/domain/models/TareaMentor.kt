package com.sagrd.tasktally.domain.models

/** Definición de una tarea de la zona. `tareaId` vacío significa "todavía sin guardar". */
data class TareaMentor(
    val tareaId: String = "",
    val titulo: String,
    val descripcion: String = "",
    val puntos: Int,
    val alcance: AlcanceTarea = AlcanceTarea.CADA_GEMA,
    val periodicidad: PeriodicidadTarea = PeriodicidadTarea.DIARIA,
    val diasSemana: List<Int> = emptyList(),
    val nombreImgVector: String? = null,
    val activa: Boolean = true
)
