package edu.ucne.tasktally.domain.models

data class UserData(
    val userId: Int?,
    val username: String?,
    val email: String?,
    val role: String?,
    val mentorId: Int?,
    val gemaId: Int?,
    val zoneId: Int?,
    val puntosTotales: Int?,
    val puntosDisponibles: Int?,
    val puntosGastados: Int?
)
