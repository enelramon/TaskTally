package com.sagrd.tasktally.domain.models

data class RecompensaMentor(
    val recompensaId: String = "",
    val titulo: String,
    val descripcion: String = "",
    val precio: Int,
    val isDisponible: Boolean = true,
    val nombreImgVector: String? = null
)
