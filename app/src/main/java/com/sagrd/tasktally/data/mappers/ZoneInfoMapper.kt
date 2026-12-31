package com.sagrd.tasktally.data.mappers

import com.sagrd.tasktally.data.remote.DTOs.gema.zone.GemaInfoDto
import com.sagrd.tasktally.data.remote.DTOs.gema.zone.ZoneInfoGemaResponse
import com.sagrd.tasktally.data.remote.DTOs.mentor.zone.ZoneInfoMentorResponse
import com.sagrd.tasktally.domain.models.Gema
import com.sagrd.tasktally.domain.models.Zona

fun ZoneInfoMentorResponse.toZonaDomain(): Zona {
    return Zona(
        zonaId = zoneId.toString(),
        nombre = zoneName,
        joinCode = joinCode,
        mentorId = "",
        gemas = gemas.map { it.toGemaDomain() }
    )
}

fun ZoneInfoGemaResponse.toZonaDomain(): Zona {
    return Zona(
        zonaId = zoneId.toString(),
        nombre = zoneName,
        joinCode = "",
        mentorId = "",
        gemas = gemas.map { it.toGemaDomain() }
    )
}

fun GemaInfoDto.toGemaDomain(): Gema {
    return Gema(
        gemaId = gemaId.toString(),
        remoteId = gemaId,
        nombre = nombre,
        apellido = null,
        fechaNacimiento = null,
        puntosActuales = puntosActuales,
        zonaId = null,
        isPendingCreate = false,
        isPendingUpdate = false,
        isPendingDelete = false
    )
}
