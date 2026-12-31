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
    val puntosGastados: Int?,
    /** El teléfono de la Gema dejó de estar autorizado (desvinculado o Gema desactivada). */
    val vinculoRevocado: Boolean = false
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
