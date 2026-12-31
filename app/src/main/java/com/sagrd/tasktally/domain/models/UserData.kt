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
) {
    companion object {
        val EMPTY = UserData(
            userId = null,
            username = null,
            email = null,
            role = null,
            mentorId = null,
            gemaId = null,
            zoneId = null,
            puntosTotales = null,
            puntosDisponibles = null,
            puntosGastados = null
        )
    }
}
