package com.sagrd.tasktally.domain.models

data class Zona(
    val zonaId: String = "",
    val nombre: String,
    val mentorId: String,
    val gemas: List<Gema> = emptyList()
)
