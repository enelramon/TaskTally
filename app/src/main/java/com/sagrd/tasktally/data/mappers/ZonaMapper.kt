package com.sagrd.tasktally.data.mappers

import com.sagrd.tasktally.data.local.entidades.ZonaEntity
import com.sagrd.tasktally.domain.models.Zona

fun ZonaEntity.toDomain(): Zona {
    return Zona(
        zonaId = zonaId.toString(),
        nombre = nombre,
        joinCode = joinCode,
        mentorId = mentorId,
        gemas = emptyList()
    )
}

fun Zona.toEntity(): ZonaEntity {
    return ZonaEntity(
        zonaId = zonaId.toIntOrNull() ?: 0,
        nombre = nombre,
        joinCode = joinCode,
        mentorId = mentorId
    )
}
