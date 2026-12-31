package com.sagrd.tasktally.domain.models

data class Ejecucion(
    val ejecucionId: String,
    val tareaId: String,
    val periodo: Long,
    val gemaId: String,
    val estado: EstadoEjecucion
)
