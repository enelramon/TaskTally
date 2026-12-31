package com.sagrd.tasktally.data.mappers

import com.sagrd.tasktally.data.local.entidades.mentor.RecompensaMentorEntity
import com.sagrd.tasktally.domain.models.RecompensaMentor

fun RecompensaMentorEntity.toRecompensaMentorDomain() = RecompensaMentor(
    recompensaId = recompensaId,
    remoteId = remoteId,

    titulo = titulo,
    descripcion = descripcion,
    precio = precio,
    isDisponible = isDisponible,
    nombreImgVector = nombreImgVector,

    isPendingCreate = isPendingCreate,
    isPendingUpdate = isPendingUpdate,
    isPendingDelete = isPendingDelete
)

fun RecompensaMentor.toRecompensaMentorEntity() = RecompensaMentorEntity(
    recompensaId = recompensaId,
    remoteId = remoteId,

    titulo = titulo,
    descripcion = descripcion,
    precio = precio,
    isDisponible = isDisponible,
    nombreImgVector = nombreImgVector,

    isPendingCreate = isPendingCreate,
    isPendingUpdate = isPendingUpdate,
    isPendingDelete = isPendingDelete
)
