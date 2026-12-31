package com.sagrd.tasktally.domain.models

data class Gema(
    val gemaId: String,
    val nombre: String,
    val puntosActuales: Int = 0,
    val zonaId: String? = null,
    /** `true` cuando hay un teléfono vinculado. */
    val vinculada: Boolean = false
)
