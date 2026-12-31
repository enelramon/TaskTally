package com.sagrd.tasktally.domain.models

data class RecompensaGema(
    val recompensaId: String,
    val titulo: String,
    val descripcion: String = "",
    val precio: Int,
    val nombreImgVector: String? = null
)
