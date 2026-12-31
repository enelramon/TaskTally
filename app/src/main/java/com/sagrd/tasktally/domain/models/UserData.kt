package com.sagrd.tasktally.domain.models

data class UserData(
    val userId: String?,
    val username: String?,
    val email: String?,
    val role: String?,
    val mentorId: String?,
    val gemaId: String?,
    val zoneId: String?,
    val puntosTotales: Int?,
    val puntosDisponibles: Int?,
    val puntosGastados: Int?
)
